// A constraint on a proposed read, never a tool selector. Keep the user's
// original turns intact. No stored notes, assistant text, or past tool results.
const digits=s=>s.replace(/[၀-၉]/gu,c=>String(c.charCodeAt(0)-0x1040));
const clean=s=>digits(s.normalize("NFKC")).replace(/[\s\u200b၊။?!,]+/gu,"").toLowerCase();
const valid=d=>/^\d{4}-\d{2}-\d{2}$/.test(d)&&!d.startsWith("0000")&&
 Number.isFinite(Date.parse(d))&&new Date(d).toISOString().slice(0,10)===d;
const months=["ဇန်နဝါရီ","ဖေဖော်ဝါရီ","မတ်","ဧပြီ","မေ","ဇွန်","ဇူလိုင်","သြဂုတ်","စက်တင်ဘာ","အောက်တိုဘာ","နိုဝင်ဘာ","ဒီဇင်ဘာ"];
const pad=n=>String(n).padStart(2,"0");

function period(text){
 const raw=digits(text.normalize("NFKC"));
 const dates=[...raw.matchAll(/(?<!\d)(\d{4})-(\d{1,2})-(\d{1,2})(?!\d)/g)]
  .map(([,y,m,d])=>y+"-"+pad(m)+"-"+pad(d));
 if(dates.length===1&&valid(dates[0]))return {start:dates[0],end:dates[0]};
 if(dates.length===2&&dates.every(valid)&&dates[0]<=dates[1]&&/(?:ကနေ|မှ|အထိ|\bto\b|–)/iu.test(raw))
  return {start:dates[0],end:dates[1]};
 if(dates.length)return null;
 const q=clean(text),year=q.match(/(?<!\d)\d{4}(?!\d)/g);
 if(year?.length!==1)return null;
 const found=months.flatMap((name,i)=>q.includes(year[0]+name)||q.includes(year[0]+"ခုနှစ်"+name)||q.includes(name+year[0])?[i+1]:[]);
 if(found.length!==1)return null;
 const prefix=year[0]+"-"+pad(found[0])+"-";
 const days=[...q.matchAll(/(?<!\d)(\d{1,2})ရက်/gu)].map(m=>prefix+pad(m[1]));
 if(days.length===1&&valid(days[0])&&!/(?:ကနေ|အထိ)/u.test(q))return {start:days[0],end:days[0]};
 if(!days.length&&/တစ်လလုံး|တလလုံး/u.test(q)&&valid(prefix+"01")){
  const last=new Date(Date.parse(prefix+"01")+32*86400000);
  last.setUTCDate(0);
  return {start:prefix+"01",end:last.toISOString().slice(0,10)};
 }
 return null;
}

// Only standalone changes can reach back across adjacent turns. A new
// complete request, a digression or a question about the UI ends the chain.
const sessionTokens=/မနက်(?:ပိုင်း)?(?:အကြိမ်|ပွဲ)?|ညနေ(?:ပိုင်း)?(?:အကြိမ်|ပွဲ)?|နှစ်(?:ကြိမ်|ပွဲ)လုံး|နှစ်ခုလုံး|morning|evening/gu;
const sessionOf=s=>/^(?:မနက်|morning)/u.test(s)?"MORNING":/^(?:ညနေ|evening)/u.test(s)?"EVENING":"BOTH";
const correction=/မဟုတ်(?:ဘူး|ပါဘူး|ဘဲ|ပဲ|ပါ)?|အစားထိုး|အစား|instead/gu;
// A separately labelled replacement updates just one field. Do not insert
// names into system instructions. Refer to their user-turn positions instead.
function change(text){
 if(text.length>320)return null;
 const label=text.trim().match(/^(?:အဲ\s*|ဒါဆို\s*)?(ဒိုင်|ထိုးသား)\s*(?:[“"][^”"\n]+[”"]|#[0-9၀-၉]+)\s*(?:ကို|ပါ|ပဲ|နဲ့|ကော|ရော|ပြောင်းပေး|ကိုပြောတာ|ပါနော်|[။?၊\s])*$/u);
 if(label){
  const field=label[1]==="ဒိုင်"?"agent":"customer";
  return {field,value:person(text,field)};
 }
 let q=clean(text);
 if(!q||q.length>128)return null;
 // Strip only discourse particles and an explicit instruction to keep the date.
 // Unconsumed words leave the whole request to the normal conversation path.
 q=q.replace(/^(?:အဲဒါ|အဲ့ဒါ|အဲဒီဟာ|အဲ့ဒီဟာ)/u,"").replace(/^(?:ရက်|ရက်စွဲ)မပြောင်း(?:ဘူး|ဘဲ)/u,"");
 const iso=q.match(/^(ဒါဆို|အဲဒီ|အဲ့ဒီ|အဲမဟုတ်ဘူး)?(\d{4}-\d{1,2}-\d{1,2})/u);
 const day=q.match(/^(?:ဒါဆို|အဲဒီ|အဲ့ဒီ)?(\d{1,2})ရက်(?:နေ့)?/u);
 if(iso||day)q=q.slice((iso||day)[0].length);
 const tokens=q.match(sessionTokens)??[];
 if(!tokens.length&&!iso&&!day)return null;
 const rest=q.replace(sessionTokens,"").replace(correction,"")
  .replace(/ဒါဆို|အဲဒီ|အဲ့ဒီ|အဲ|အဲ့|ဆိုရင်|ချည်း|တစ်ပွဲ|တစ်ကြိမ်|ပဲယူ|ပဲ|တွေပဲ|တွေ|တော့|ကော|ရော|ကို|နဲ့|ပါ|ရှင့်|နော်|ပြောတာ|ကြည့်ချင်တာ|ကြည့်|စစ်|ပြ|ပေး|အတွက်|တုန်းက|ကွာ|ဟုတ်|မှာ|သာ|လေး|လေ|ပွဲ|only|please/gu,"");
 if(rest)return null;
 const sides=q.split(correction);
 let session=tokens.length?sessionOf(tokens[0]):null;
 if(sides.length>1){
  const replacement=sides.at(-1).match(sessionTokens)??[];
  session=sides.length===2&&replacement.length===1?sessionOf(replacement[0]):"UNCLEAR";
 }else if(tokens.length>1){
  session=/မနက်(?:ပွဲ)?ရောညနေ(?:ပွဲ)?ပါ/u.test(q)||/နှစ်(?:ပွဲ|ကြိမ်)လုံး/u.test(q)?"BOTH":"UNCLEAR";
 }
 return {session,day:day?.[1],iso:iso?.[2]};
}

// Match labelled exact selectors only. Never extract a name from prose or
// infer a historical owner from a customer's current parent.
function person(text,kind){
 const marker=kind==="agent"?"ဒိုင်":"ထိုးသား";
 if(text.split(marker).length!==2)return null;
 const re=new RegExp(marker+'\\s*(?:[:=]\\s*)?(?:[“"]([^”"\\n]+)[”"]|#([0-9၀-၉]+))','gu');
 const matches=[...text.matchAll(re)];
 if(!matches.length){
  // A plain name needs explicit boundaries on both sides. Never fuzzy-match.
  const tail=text.split(marker)[1].trimStart();
  // ကို may itself be part of a name. Require a boundary after a
  // postposition. Never split the middle of a name into a shorter lookup.
  const plain=tail.match(/^([^\s၊။“”"#]+?)(?:\s*(?:နဲ့|ရဲ့|အတွက်|အောက်က|အောက်မှာ)(?=\s|ထိုးသား|ဒိုင်|[၊။]|$)|\s+ကို(?=\s|$)|\s+(?:ထိုးသား|ဒိုင်|[0-9၀-၉]|မနက်|ညနေ|မှာ)|[၊။]|$)/u);
  if(plain&&!/^(?:မသိ|တစ်|ဘယ်|အကုန်|အားလုံး|နဲ့|ရဲ့|အောက်|ကို$|မရှိ|ကော်မရှင်|အရေအတွက်|စာရင်း|ရှင်းတမ်း|ထိုးသား|ဒိုင်|အတွက်)/u.test(plain[1]))
   return {name:plain[1]};
  return null;
 }
 if(matches.length!==1)return null;
 return matches[0][1]?{name:matches[0][1]}:{id:digits(matches[0][2])};
}

export function readFollowup(messages){
 const users=messages.filter(m=>m.role==="user").map(m=>m.content);
 const changes=[];
 let i=users.length-1;
 for(;i>=0;i--){
  const delta=change(users[i]);
  if(!delta)break;
  changes.unshift({...delta,at:i+1});
 }
 if(!changes.length)return null;
 const source=users[i]??"";
 // Keep how-to follow-ups with the ordinary knowledge planner.
 if(/ဘယ်လို|ဘယ်နား|ဘယ်မှာ|ဘာကွာ|ခလုတ်|ဆက်တင်|ဖွင့်ရင်|ပိတ်ချိန်|ရွေးပေး|သွင်း|သိမ်း|ဖျက်|နှုန်း|အတိတ်ရလဒ်|အကြောင်းပြောင်း|မစစ်|မကြည့်/u.test(source))return null;
 const anchor=/(?:ဒိုင်|ထိုးသား|ပေါက်ဂဏန်း|ထွက်ဂဏန်း|ရှင်းတမ်း|စာရင်း|ထိုးငွေ|ထိုးကြေး|statement|summary|draw)/iu.test(source);
 if(!anchor&&changes.every(d=>d.field))return null;
 // A short reply after a screen/help question is not a ledger correction.
 if(/အမြန်စာရင်း|ထီပေါက်စဉ်|ဘယ်ခလုတ်|ဘယ်ကနေဝင်|အသုံးပြုပုံ|သုံးနည်း|quick entry/iu.test(source))return null;
 const base=anchor?source:"";
 const selectors={agent:person(base,"agent"),customer:person(base,"customer")};
 const changed={};
 const facts=base.replace(/[“"][^”"\n]+[”"]/gu,"");
 let range=period(facts);
 const initial=clean(facts).match(sessionTokens)??[];
 let session=initial.length===1?sessionOf(initial[0]):null;
 for(const delta of changes){
  if(delta.field){
   selectors[delta.field]=delta.value;
   changed[delta.field]=delta.at;
  }
  if(delta.iso)range=period(delta.iso);
  if(delta.day){
   const month=range?.start.slice(0,7);
   const day=month+"-"+pad(delta.day);
   range=month&&month===range.end.slice(0,7)&&valid(day)?{start:day,end:day}:null;
  }
  if(delta.session)session=delta.session;
 }
 return {turn:anchor?i+1:null,range,session,...selectors,changed,
  hasAgent:!!changed.agent||base.includes("ဒိုင်"),hasCustomer:!!changed.customer||base.includes("ထိုးသား")};
}

export function followupAdvice(f){
 if(!f)return "";
 const people=[f.hasAgent&&!f.agent?"agent":null,f.hasCustomer&&!f.customer?"customer":null].filter(Boolean);
 const clarify=people.length?" Ask for an exact "+people.join(" and ")+" name or ID.":"";
 const date=f.range?f.range.start+" through "+f.range.end:"unresolved dates";
 const origin=f.turn?"user turn "+f.turn:"no linked user request";
 const replacements=Object.entries(f.changed).map(([kind,n])=>" Replace "+kind+" from user turn "+n+".").join("");
 return clarify+replacements+" Active chat read clarification ("+origin+", "+date+", "+(f.session??"session unspecified")+"). Use only the linked user request and its corrections. Change only what the user changed. Recheck the exact people in this request. Never use an assistant guess, memory or the current parent as a substitute. Ask briefly in Burmese for unresolved scope before reading. No new permission or write.";
}

function confirmed(steps,kind,selector){
 if(!selector)return null;
 const ids=new Set();
 for(const step of steps){
  const r=step.result;
  const results=r?.scope==="compound_read"&&r.status==="ok"?r.steps.map(s=>s.result):[r];
  for(const hit of results){
   if(hit?.status!=="ok"||hit.kind!==kind||!["directory_identity","session_summary"].includes(hit.scope)||hit.matchCount!==1)continue;
   const row=hit.matches[0];
   if(selector.id===row.id||selector.name===row.name)ids.add(row.id);
  }
 }
 return ids.size===1?[...ids][0]:null;
}

function personMatches(f,kind,target,steps){
 const expected=f[kind];
 if(!expected)return false;
 if(target.name!==undefined&&expected.name!==undefined)return target.name===expected.name;
 return typeof target.id==="string"&&target.id===(expected.id??confirmed(steps,kind,expected));
}

const identityError="read_identity_unclear",timeError="read_draw_unclear";
function checkRead(f,scope,a,steps){
 if(scope==="directory_identity"){
  if(!f.range||f.session==="UNCLEAR")return timeError;
  if(!f.turn)return identityError;
  const selector=f[a.kind];
  if(a.agentId!==undefined||!selector||!personMatches(f,a.kind,a,steps))return identityError;
  return null;
 }
 if(!["customer_statement","draw_result","session_summary"].includes(scope))return null;
 if(!f.turn||!f.range||f.session==="UNCLEAR")return timeError;
 if(scope==="customer_statement"){
  if(a.start!==f.range.start||a.end!==f.range.end||(a.session??"BOTH")!==(f.session??"BOTH"))return timeError;
  if(!personMatches(f,"agent",{id:a.agentId},steps)||!personMatches(f,"customer",{id:a.customerId},steps))return identityError;
 }else{
  if(f.range.start!==f.range.end||a.date!==f.range.start||a.session!==f.session)return timeError;
  if(scope==="session_summary"){
   // A customer-only summary must not replace a recorded-agent statement.
   if(a.agentId!==undefined||(f.hasCustomer&&f.hasAgent)||!personMatches(f,a.kind,a,steps))return identityError;
  }
 }
 return null;
}

// This gate can veto a conflicting read. It never supplies tool arguments,
// resolves an ID, dispatches a tool or overrides normal grant verification.
export function followupConflict(f,scope,action,steps=[]){
 if(!f)return null;
 if(["directory_profile","entry_mutation","entry_draft","entry_batch","entry_candidates"].includes(scope))return "read_context_only";
 if(scope==="compound_read"){
  const scopes={read_saved_draw:"draw_result",read_directory_identity:"directory_identity",read_session_summary:"session_summary"};
  for(const step of action.steps){
   const error=checkRead(f,scopes[step.tool],step.args,steps);
   if(error)return error;
  }
  return null;
 }
 return checkRead(f,scope,action,steps);
}
