import {agentDelta,comparisonAdvice} from "./agent-followup.mjs";
// A constraint on a proposed read, never a tool selector. Keep the user's
// original turns intact. No stored notes, assistant text, or past tool results.
const digits=s=>s.replace(/[၀-၉]/gu,c=>String(c.charCodeAt(0)-0x1040));
const clean=s=>digits(s.normalize("NFKC")).replace(/[\s\u200b၊။?!,]+/gu,"").toLowerCase();
const valid=d=>/^\d{4}-\d{2}-\d{2}$/.test(d)&&!d.startsWith("0000")&&
 Number.isFinite(Date.parse(d))&&new Date(d).toISOString().slice(0,10)===d;
const months=["ဇန်နဝါရီ","ဖေဖော်ဝါရီ","မတ်","ဧပြီ","မေ","ဇွန်","ဇူလိုင်","သြဂုတ်","စက်တင်ဘာ","အောက်တိုဘာ","နိုဝင်ဘာ","ဒီဇင်ဘာ"];
const pad=n=>String(n).padStart(2,"0");

// v16 dates are calendar labels captured by the phone for each user turn.
// UTC arithmetic here moves whole dates, never the Worker's or active draw's clock.
const relativeTokens=/မနေ့တစ်နေ့က|မနေ့တနေ့က|မနေ့က|တစ်နေ့က|တနေ့က|တစ်မြန်နေ့က|တမြန်နေ့က|လွန်ခဲ့တဲ့2ရက်က|ပြီးခဲ့တဲ့အပတ်|ပြီးခဲ့တဲ့အပါတ်|ပြီးခဲ့တဲ့တစ်ပတ်/gu;
export function validReadDays(days,messages,allAnchors=false){
 const users=messages.filter(m=>m.role==="user");
 return Array.isArray(days)&&days.length===users.length&&days.every((day,i)=>day===null||
  (typeof day==="string"&&valid(day)&&(allAnchors||!!clean(users[i].content).match(relativeTokens))));
}

function relativePeriod(text,day,statement){
 const q=clean(text),matches=q.match(relativeTokens);
 if(!matches)return period(text);
 // "တစ်နေ့က" can also mean "the other day". Do not pick a day silently.
 if(!day||matches.length!==1||/ကနေ|အထိ/u.test(q)||/မနေ့တ|^တ(?:စ်)?နေ့က/u.test(matches[0])||
    /ဒီနေ့|ဒီအပတ်|မနက်ဖြန်|မဟုတ်|အစား|\d{4}|\d+ရက်|\d+လပိုင်း/u.test(q.replace(relativeTokens,"")))return null;
 const anchor=new Date(day);
 const move=n=>new Date(anchor.getTime()+n*86400000).toISOString().slice(0,10);
 const week=matches[0].startsWith("ပြီးခဲ့တဲ့");
 if(week&&(!statement||/တနင်္လာ|အင်္ဂါ|ဗုဒ္ဓဟူး|ကြာသပတေး|သောကြာ|စနေ|တနင်္ဂနွေ/u.test(q)))return null;
 const offset=week?-7-(anchor.getUTCDay()+6)%7:matches[0]==="မနေ့က"?-1:-2;
 const start=move(offset),end=week?move(offset+4):start;
 return valid(start)&&valid(end)?{start,end}:null;
}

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
function change(text,enhanced){
 if(text.length>320)return null;
 const label=text.trim().match(/^(?:အဲ\s*|ဒါဆို\s*)?(ဒိုင်|ထိုးသား)\s*(?:[“"][^”"\n]+[”"]|#[0-9၀-၉]+)\s*(?:ကို|ပါ|ပဲ|နဲ့|ကော|ရော|ပြောင်းပေး|ကိုပြောတာ|ပါနော်|[။?၊\s])*$/u);
 if(label){
  const field=label[1]==="ဒိုင်"?"agent":"customer";
  return {field,value:person(text,field),replace:text.includes("ပြောင်းပေး")};
 }
 let q=clean(text);
 if(!q||q.length>128)return null;
 // Strip only discourse particles and an explicit instruction to keep the date.
 // Unconsumed words leave the whole request to the normal conversation path.
 q=q.replace(/^(?:အဲဒါ|အဲ့ဒါ|အဲဒီဟာ|အဲ့ဒီဟာ)/u,"").replace(/^(?:ရက်|ရက်စွဲ)မပြောင်း(?:ဘူး|ဘဲ)/u,"");
 if(enhanced&&/^(?:#\d+|ပထမ(?:လူ|တစ်ယောက်)?|ဒုတိယ(?:လူ|တစ်ယောက်)?|တတိယ(?:လူ|တစ်ယောက်)?)(?:ပါ|ပဲ|ကို|လေ|နော်|ကိုပြောတာ)*$/u.test(q))
  return {unlabelled:true};
 const relative=enhanced?q.match(relativeTokens)?.[0]:null;
 if(relative&&q.startsWith(relative))q=q.slice(relative.length);
 else if(relative)return null;
 const iso=q.match(/^(ဒါဆို|အဲဒီ|အဲ့ဒီ|အဲမဟုတ်ဘူး)?(\d{4}-\d{1,2}-\d{1,2})/u);
 const day=q.match(/^(?:ဒါဆို|အဲဒီ|အဲ့ဒီ)?(\d{1,2})ရက်(?:နေ့)?/u);
 if(iso||day)q=q.slice((iso||day)[0].length);
 const tokens=q.match(sessionTokens)??[];
 if(!tokens.length&&!iso&&!day&&!relative)return null;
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
 return {session,day:day?.[1],iso:iso?.[2],relative};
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

export function readFollowup(messages,readDays,reportEnabled=false){
 const enhanced=!!readDays;
 const users=messages.filter(m=>m.role==="user").map(m=>m.content);
 const changes=[];
 let i=users.length-1;
 for(;i>=0;i--){
  const delta=change(users[i],enhanced)??(reportEnabled&&agentDelta(users[i]));
  if(!delta)break;
  changes.unshift({...delta,at:i+1});
 }
 if(!changes.length&&!enhanced)return null;
 const source=users[i]??"";
 // Keep how-to follow-ups with the ordinary knowledge planner.
 if(/ဘယ်လို|ဘယ်နား|ဘယ်မှာ|ဘာကွာ|ခလုတ်|ဆက်တင်|ဖွင့်ရင်|ပိတ်ချိန်|ရွေးပေး|သွင်း|သိမ်း|ဖျက်|နှုန်း|အတိတ်ရလဒ်|အကြောင်းပြောင်း|မစစ်|မကြည့်/u.test(source))return null;
 const anchor=/(?:ဒိုင်|ထိုးသား|ပေါက်ဂဏန်း|ထွက်ဂဏန်း|ရှင်းတမ်း|စာရင်း|ထိုးငွေ|ထိုးကြေး|statement|summary|draw)/iu.test(source);
 if(!enhanced&&!anchor&&changes.every(d=>d.field))return null;
 // A short reply after a screen/help question is not a ledger correction.
 if(/အမြန်စာရင်း|ထီပေါက်စဉ်|ဘယ်ခလုတ်|ဘယ်ကနေဝင်|အသုံးပြုပုံ|သုံးနည်း|quick entry/iu.test(source))return null;
 const base=anchor?source:"";
 // A possessive immediately before the report label is also a boundary.
 const agentText=reportEnabled?base.replace(/ရဲ့(?=စာရင်း|အစီရင်ခံစာ|အသားတင်ကော်မရှင်)/gu,"ရဲ့ "):base;
 const selectors={agent:person(base.includes("“")||base.includes('"')?base:agentText,"agent"),customer:person(base,"customer")};
 const changed={};
 const facts=base.replace(/[“"][^”"\n]+[”"]/gu,"");
 let statement=/ရှင်းတမ်း|statement/iu.test(facts);
 // Only constrain a proposed read. Never infer an agent from a customer,
 // supply a missing range or silently expand a request to all agents.
 const compact=clean(facts);
 const otherTask=/ပြင်|ပယ်ဖျက်|ပို့|ထုတ်နည်း|ဆိုတာ|ဖွင့်|ပိတ်|သတ်မှတ်|ထည့်|ပြောင်း|အသစ်|ရေးပေး|မလုပ်|မပြပါ|မစစ်|မကြည့်/u;
 const excluded=/ထိုးသား|ဒိုင်အားလုံး|ဒိုင်အကုန်|ဒိုင်တိုင်း|မဖတ်|မပြနဲ့|မပြတော့|မကြည့်|မလို|မဟုတ်|အစား|မထုတ်|မပေး|မယူ|နှိုင်းယှဉ်|export|jpeg/iu;
 const single=reportEnabled&&enhanced&&(selectors.agent||changes.some(d=>d.field==="agent"))&&
  facts.includes("ဒိုင်")&&!otherTask.test(compact)&&!excluded.test(compact);
 const review=single&&/အသားတင်ကော်မရှင်|ပြန်ပေးကော်မရှင်|ကော်မရှင်ပြန်ပေး|netcommission|rebate/iu.test(compact);
 const report=single&&(/အစီရင်ခံစာ|ရှင်းတမ်း|report|statement/iu.test(compact)||
  !/နဲ့|နှင့်|နှင့်|အားလုံး|အကုန်|လုံးစုံ/u.test(compact)&&/စာရင်း(?:ကို)?(?:ပြ|ကြည့်|ကြည့်|စစ်)(?:ပေး)?(?:ပါ)?(?:ဦး|ဦး|နော်|ကွာ)?$/u.test(compact));
 let view=review?"COMMISSION":report?"REPORT":null;
 // Only constrain explicit read topics. Let the model handle unrelated dialogue.
 const explicitStatement=statement&&(selectors.agent||selectors.customer||/[0-9၀-၉]/u.test(facts));
 if(!changes.length&&(!anchor||!(view||explicitStatement||clean(facts).match(relativeTokens))||
    otherTask.test(facts)))return null;
 let range=enhanced?relativePeriod(facts,readDays[i],statement||view):period(facts);
 let unlabelled=false;
 const initial=clean(facts).match(sessionTokens)??[];
 let session=initial.length===1?sessionOf(initial[0]):null;
 if(enhanced&&initial.length>1)session=/နှစ်(?:ကြိမ်|ပွဲ)လုံး|မနက်(?:ပွဲ)?ရောညနေ(?:ပွဲ)?ပါ/u.test(clean(facts))?"BOTH":"UNCLEAR";
 for(const delta of changes){
  if(delta.view||delta.peer||delta.choice||delta.statement||delta.swap){
   // A short edit cannot start a report, select a parent from a customer,
   // carry a third agent, or silently pick one side for a statement.
   if(!view||!selectors.agent)return null;
   if(delta.view){view=delta.view;changed.view=delta.at;}
   if(delta.peer){
    if(selectors.peer)return null;
    selectors.peer=delta.peer;
    changed.peer=delta.at;
   }
   if(delta.choice){
    const matches=["agent","peer"].filter(k=>selectors[k]?.name===delta.choice.selectedName);
    if(matches.length!==1)return null;
    selectors[matches[0]]=delta.choice;
    changed[matches[0]]=delta.at;
    unlabelled=false;
   }
   if(delta.statement){
    if(selectors.peer)return null;
    statement=true;
    view=null;
    delete changed.view;
   }
  }
  if(delta.unlabelled)unlabelled=true;
  if(delta.field){
   if(selectors.peer){
    if(delta.field!=="agent"||!delta.replace){unlabelled=true;continue;}
    delete selectors.peer;
    delete changed.peer;
   }
   if(view&&delta.field==="customer")return null;
   unlabelled=false;
   const prior=selectors[delta.field];
   const name=prior?.name??prior?.selectedName;
   selectors[delta.field]=enhanced&&name&&delta.value?.id&&!delta.replace?
    {...delta.value,selectedName:name}:delta.value;
   changed[delta.field]=delta.at;
  }
  if(delta.iso)range=period(delta.iso);
  if(delta.relative)range=delta.iso||delta.day?null:relativePeriod(delta.relative,readDays[delta.at-1],statement||view);
  if(delta.day){
   const month=range?.start.slice(0,7);
   const day=month+"-"+pad(delta.day);
   range=month&&month===range.end.slice(0,7)&&valid(day)?{start:day,end:day}:null;
  }
  if(delta.session)session=delta.session;
 }
 return {turn:anchor?i+1:null,range,session,...selectors,changed,unlabelled,view,statement:enhanced&&statement&&!view,enhanced,
  hasAgent:!!changed.agent||base.includes("ဒိုင်"),hasCustomer:!!changed.customer||base.includes("ထိုးသား")};
}

export function followupAdvice(f){
 if(!f)return "";
 const people=[f.hasAgent&&!f.agent?"agent":null,f.hasCustomer&&!f.customer?"customer":null].filter(Boolean);
 if(f.statement){
  for(const key of ["agent","customer"])if(!f[key]&&!people.includes(key))people.push(key);
 }
 const clarify=people.length?" Ask for an exact "+people.join(" and ")+" name or ID.":"";
 const date=f.range?f.range.start+" through "+f.range.end:"unresolved dates";
 const origin=f.turn?"user turn "+f.turn:"no linked user request";
 const replacements=Object.entries(f.changed).filter(([key])=>key!=="peer").map(([kind,n])=>" Replace "+kind+" from user turn "+n+".").join("");
 const selection=f.enhanced?" State concrete dates. For duplicates ask for the role and ID (ဒိုင် #… or ထိုးသား #…). Check the selected ID against the original name. Never use list order. If dates are unclear ask for YYYY-MM-DD.":"";
 const blocked=f.unlabelled&&f.peer?" Ask which agent with both name and labelled ID before reading.":f.unlabelled?" The selection has no role. Ask for a labelled ID before any read.":"";
 const agentHint=f.peer?" Compare two distinct agents in "+f.view+" only. The second agent comes from user turn "+f.changed.peer+". Resolve both exact identities afresh before either report. If ambiguous ask for ဒိုင် <name> #ID. Read each separately with identical dates, session and view. Do not use earlier amounts.":f.view?" User requested the single agent view "+f.view+". Do not ask for a customer.":"";
 return clarify+selection+blocked+replacements+agentHint+" Active chat read clarification ("+origin+", "+date+", "+(f.session??"session unspecified")+"). Use only the linked user request and its corrections. Change only what the user changed. Recheck the exact people in this request. Never use an assistant guess, memory or the current parent as a substitute. Ask briefly in Burmese for unresolved scope before reading. No new permission or write.";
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
   if(selector.id===row.id&&selector.selectedName&&selector.selectedName!==row.name)return null;
   if(selector.id===row.id||selector.name===row.name)ids.add(row.id);
  }
 }
 return ids.size===1?[...ids][0]:null;
}

function pairIds(f,steps){
 const ids=[f.agent,f.peer].map(s=>confirmed(steps,"agent",s));
 return ids.every(Boolean)&&ids[0]!==ids[1]?ids:null;
}

export function comparisonEvidence(f,steps,identities){
 return f?.peer?comparisonAdvice(f,steps,pairIds(f,identities)):"";
}

function personMatches(f,kind,target,steps,expected=f[kind]){
 if(!expected)return false;
 if(target.name!==undefined&&expected.name!==undefined)return target.name===expected.name;
 return typeof target.id==="string"&&target.id===(expected.id??confirmed(steps,kind,expected));
}

const identityError="read_identity_unclear",timeError="read_draw_unclear";
function checkRead(f,scope,a,steps){
 if(scope==="agent_report"){
  if(!f.turn||!f.view||f.view!==a.view||f.hasCustomer||f.unlabelled||!f.agent||!f.range||
     a.start!==f.range.start||a.end!==f.range.end||(a.session??"BOTH")!==(f.session??"BOTH")||
     (f.peer?!pairIds(f,steps)?.includes(a.agentId):confirmed(steps,"agent",f.agent)!==a.agentId))return "agent_report_unclear";
  return null;
 }
 if(f.view&&["session_summary","customer_statement","agents","customers","both","draw_result"].includes(scope))return "agent_report_unclear";
 if(f.unlabelled&&["directory_identity","customer_statement","draw_result","session_summary"].includes(scope))return identityError;
 if(scope==="directory_identity"){
  if(!f.range||f.session==="UNCLEAR")return timeError;
  if(!f.turn)return identityError;
  if(f.peer&&a.kind==="agent"&&a.agentId===undefined&&personMatches(f,"agent",a,steps,f.peer))return null;
  const selector=f[a.kind];
  if(a.agentId!==undefined||!selector||!personMatches(f,a.kind,a,steps))return identityError;
  return null;
 }
 if(!["customer_statement","draw_result","session_summary"].includes(scope))return null;
 if(!f.turn||!f.range||f.session==="UNCLEAR")return timeError;
 if(scope==="customer_statement"){
  if(a.start!==f.range.start||a.end!==f.range.end||(a.session??"BOTH")!==(f.session??"BOTH"))return timeError;
  for(const kind of ["customer","agent"]){
   if(f[kind]?.selectedName&&confirmed(steps,kind,f[kind])!==a[kind+"Id"])return identityError;
  }
  if(!personMatches(f,"agent",{id:a.agentId},steps)||!personMatches(f,"customer",{id:a.customerId},steps))return identityError;
 }else{
  if(f.range.start!==f.range.end||a.date!==f.range.start||a.session!==f.session)return timeError;
  if(scope==="session_summary"){
   // A customer-only summary must not replace a recorded-agent statement.
   if(f.statement||a.agentId!==undefined||(f.hasCustomer&&f.hasAgent))return identityError;
   if(f[a.kind]?.selectedName&&confirmed(steps,a.kind,f[a.kind])!==a.id)return identityError;
   if(!personMatches(f,a.kind,a,steps))return identityError;
  }
 }
 return null;
}

// This gate can veto a conflicting read. It never supplies tool arguments,
// resolves an ID, dispatches a tool or overrides normal grant verification.
export function followupConflict(f,scope,action,steps=[]){
 if(!f)return scope==="agent_report"?"agent_report_unclear":null;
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
