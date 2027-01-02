// Independent checks on a model proposal. No assistant prose, notes, clock or
// generated arguments can fill a missing user field or authorize a read.
const clean=s=>s.normalize("NFC").trim();
const digits=s=>s.replace(/[၀-၉]/gu,c=>String(c.charCodeAt(0)-0x1040));
const same=(a,b)=>Boolean(a&&b)&&clean(a)===clean(b);
const monthNames="ဇန်နဝါရီ ဖေဖော်ဝါရီ မတ် ဧပြီ မေ ဇွန် ဇူလိုင် ဩဂုတ် စက်တင်ဘာ အောက်တိုဘာ နိုဝင်ဘာ ဒီဇင်ဘာ".split(" ");
const namedDate=new RegExp("(\\d{4})\\s*(?:ခုနှစ်)?\\s*("+monthNames.join("|")+")\\s*(?:လ)?\\s*(\\d{1,2})(?!\\d)","gu");
const dayFirst=new RegExp("(?<!\\d)(\\d{1,2})\\s*(?:ရက်)?\\s*("+monthNames.join("|")+")\\s*(?:လ)?\\s*(\\d{4})(?!\\d)","gu");
const rateLabel=/(?:အဖွင့်)?(?:ပေါက်ကြေး(?:နှုန်း)?|နှုန်း|rate)(?:ကို|က)?\s*[:=၊]?\s*/iu;
export const cancelledTurn=text=>/^(?:(?:တော်ပြီ|တော့|အခု|ဒါဆို|အဲဒါ|အဲ့ဒါ|ဘာမှ|အရင်ဟာ|ဆက်)*(?:မ(?:လုပ်|ရှာ|စစ်)(?:တော့)?(?:ဘူး|(?:ပါ)?နဲ့)(?:တော့)?|ရပ်(?:လိုက်|ပေး)?ပါ|ပယ်ဖျက်(?:လိုက်|ပေး)?ပါ|cancel|stop)(?:နော်|ကွာ)?[၊။.!]*)+$/iu.test(text.replace(/\s+/gu,""));
const amended=s=>s.replace(/^.*?မဟုတ်(?:ဘူး|ပါဘူး|ပါ)?[၊။,\s]*/u,"");
function unambiguous(s){
 const value=s?.trim();
 return value&&!/(?:နဲ့|သို့မဟုတ်|နှင့်|၊|[“”"။?]|ဒိုင်အသစ်|ပေါက်ကြေး|^(?:အဖွင့်|နာမည်|အမည်|တစ်ယောက်|တယောက်|[0-9၀-၉]+)$)/u.test(value)?value:null;
}
function nameFrom(text,create){
 const s=clean(text).split(/[။!]/u).findLast(x=>/ဒိုင်|နာမည်|အမည်/u.test(x))?.trim()
  .replace(/^(?:ဒါဆို|အခု|ငါ့|ကျွန်မ|ကျွန်တော့်|app\s*ထဲမှာ|ကျေးဇူးပြုပြီး|အဲဒါဆို|\s)+/iu,"")??"";
 const quoted=[...s.matchAll(/[“"‘]([^”"’]+)[”"’]/gu)];
 if(quoted.length)return quoted.length===1?quoted[0][1].trim():null;
 // Never backtrack through a field label to manufacture a missing name.
 const labelled=s.match(/(?:^|[၊,\s]|ဒိုင်)(?:နာမည်|အမည်)(?:က|ကို|[:=])\s*([^၊,]+?)(?=\s*(?:[၊,]|(?:အဖွင့်)?ပေါက်ကြေး|နှုန်း|ဖွင့်ပေး|$))/u);
 if(labelled)return unambiguous(labelled[1]);
 if(create&&/^ဒိုင်\s*အသစ်/u.test(s)){
  const rest=s.replace(/^ဒိုင်\s*အသစ်\s*(?:တစ်ယောက်|တယောက်)?\s*(?:နာမည်|အမည်)?\s*/u,"");
  const field=rest.split(/(?:အဖွင့်\s*)?ပေါက်ကြေး|နှုန်း|ဖွင့်|ဖန်တီး|သိမ်း|ထည့်|လုပ်ပေး|[၊,]/u,1)[0].trim();
  return unambiguous(field.replace(/(?:ဆိုတဲ့)?(?:နာမည်|အမည်)နဲ့$/u,""));
 }
 const before=s.match(/^(.+?)(?:ဆိုတဲ့\s*(?:ဒိုင်|နာမည်|အမည်)|(?:နာမည်|အမည်)နဲ့|ဒိုင်\s*(?:ရဲ့|၏|အောက်|အသစ်|မှာ))/u);
 if(before)return unambiguous(before[1].replace(/^ဒိုင်(?:\s*အသစ်\s*|\s+)/u,""));
 if(create)return null;
 const after=/^ဒိုင်\s*(?:နာမည်|အမည်)?(.+?)(?=ရှိ|တကယ်|ရဲ့|၏|အောက်|ပေါက်ကြေး)/u;
 return unambiguous(s.match(after)?.[1]);
}
// Read a whole-number literal only at a rate field boundary. This never
// rewrites the conversation, names, model arguments or other ledger amounts.
const units=["","တစ်","နှစ်","သုံး","လေး","ငါး","ခြောက်","ခုနစ်","ရှစ်","ကိုး"];
function rateLiteral(text){
 const numeral=text.match(/^[1-9]\d{0,18}(?!\d)/u)?.[0];
 if(numeral)return {value:numeral,rest:text.slice(numeral.length).trimStart()};
 let rest=text,value=0;
 const take=word=>{
  if(!rest.startsWith(word))return false;
  rest=rest.slice(word.length).trimStart();
  return true;
 };
 const unit=()=>units.findIndex(word=>word&&take(word));
 let n=unit();
 if(n>0&&take("ရာ")){
  value=n*100;
  const linked=take("့");
  n=unit();
  if(linked&&n<0&&!rest.startsWith("ဆ"))return null;
 }
 const joined=take("ဆယ့်");
 if(joined||take("ဆယ်")){
  value+=(n>0?n:1)*10;
  n=unit();
  if(joined&&n<1)return null;
 }
 value+=Math.max(n,0);
 return value?{value:String(value),rest}:null;
}
// A clarification may contain a corrected value. Match the whole field:
// an alternative, fractional amount, refusal or extra quantity is not evidence.
function replyRate(text){
 const s=digits(clean(text));
 const label=s.match(rateLabel);
 const field=label?.index===0?s.slice(label[0].length):s;
 let number=rateLiteral(field);
 if(number?.rest.startsWith("မဟုတ်")){
  number=rateLiteral(number.rest.replace(/^မဟုတ်(?:ပါဘူး|ဘူး|ပါ)?[၊။,\s]*/u,""));
 }
 if(!number)return null;
 let rest=number.rest;
 for(const particle of ["ပဲ","လို့","နဲ့","ထား","လိုက်","ပေး","မယ်","ပါ","ကွာ","နော်"]){
  if(rest.startsWith(particle))rest=rest.slice(particle.length).trimStart();
 }
 return /^[။!]*$/u.test(rest)?number.value:null;
}
export function rateReply(text){
 return replyRate(text)!==null;
}
function rateFrom(text,short){
 if(short)return replyRate(text);
 const s=digits(clean(text));
 const split=s.split(rateLabel);
 if((split.length>2&&!s.includes("မဟုတ်"))||/%|ရာခိုင်/u.test(s))return null;
 const value=amended(split.at(-1)).trim();
 if(split.length===1&&!s.includes("မဟုတ်")){
  const m=s.match(/(?:^|\s)([1-9]\d{0,18})\s*(?:ထား|နဲ့)/u);
  return m&&!/\d/u.test(s.replace(m[0],""))?m[1]:null;
 }
 const amount=rateLiteral(value);
 if(!amount||/\d|ရာခိုင်/u.test(amount.rest))return null;
 // A word amount must end before a clear particle or the end of the field.
 // Don't truncate a larger number or use one of two conflicting rates.
 if(/^[.,]|ဆယ်|ဆယ့်|သို့မဟုတ်|ဒါမှမဟုတ်/u.test(amount.rest))return null;
 if(!/^\d/u.test(value)&&amount.rest&&!/^(?:[၊။!]|ပါ|ပဲ|နဲ့|ထား|ဖြင့်|ဖွင့်|သတ်မှတ်|လုပ်|တန်းသိမ်း)/u.test(amount.rest))return null;
 return amount.value;
}
function scopeFrom(text,anchor){
 const q=digits(clean(text)).replace(/သြဂုတ်/gu,"ဩဂုတ်").replace(/[“"‘][^”"’]+[”"’]/gu,"");
 // Parse only explicit calendar values. An unlinked pair (or one bad
 // date) stays ambiguous. Do not pick the first value or expand a range.
 const spans=[];
 function add(match,y,m,d){
  const day=[y,String(+m).padStart(2,"0"),String(+d).padStart(2,"0")].join("-");
  const date=new Date(day+"T00:00:00Z");
  spans.push({start:match.index,end:match.index+match[0].length,
   day:Number.isFinite(+date)&&date.toISOString().slice(0,10)===day?day:null});
 }
 for(const m of q.matchAll(/(?<!\d)(\d{4})[-./](\d{1,2})[-./](\d{1,2})(?!\d)/gu))add(m,m[1],m[2],m[3]);
 for(const m of q.matchAll(/(?<!\d)(\d{1,2})[-./](\d{1,2})[-./](\d{4})(?!\d)/gu))add(m,m[3],m[2],m[1]);
 for(const m of q.matchAll(namedDate))add(m,m[1],monthNames.indexOf(m[2])+1,m[3]);
 for(const m of q.matchAll(dayFirst))add(m,m[3],monthNames.indexOf(m[2])+1,m[1]);
 for(const m of q.matchAll(/ဒီနေ့|ယနေ့|မနေ့က?|မနက်ဖြန်/gu)){
  const offset=m[0]==="မနက်ဖြန်"?1:m[0].startsWith("မနေ့")?-1:0;
  spans.push({start:m.index,end:m.index+m[0].length,
    day:anchor?new Date(Date.parse(anchor+"T00:00:00Z")+offset*86400000).toISOString().slice(0,10):null});
 }
 spans.sort((a,b)=>a.start-b.start);
 const linked=spans.every((s,i)=>s.day&&(i===0||s.start>=spans[i-1].end&&
   ["နဲ့","နှင့်","နှင့်","၊",",","and"].includes(q.slice(spans[i-1].end,s.start).trim().toLowerCase())));
 const days=linked?[...new Set(spans.map(s=>s.day))]:[];
 const am=/မနက်(?!ဖြန်)|နံနက်|\bAM\b/iu.test(q),pm=/ညနေ|ညပွဲ|\bPM\b/iu.test(q);
 return {date:days.length===1?days[0]:null,dates:days,session:am===pm?null:am?"MORNING":"EVENING"};
}
// A short correction may replace just the session or the date. Resolve an
// inherited relative day against the original user turn, even across midnight.
export function drawReply(text){
 const q=digits(clean(text)).replace(/\s+/gu,"");
 return /^(?:(?:မနက်|ညနေ)(?:ပွဲ)?မဟုတ်(?:ဘူး|ပါဘူး)?[၊။,]*)?(?:(?:မနက်|ညနေ|နံနက်)(?:ပွဲ)?|ဒီနေ့|မနေ့က?|ယနေ့|မနက်ဖြန်|\d{4}-\d{1,2}-\d{1,2})(?:ပါ|အတွက်|ပဲ)?[။!]*$/u.test(q);
}
// Reuse at most the immediately linked clarification pair. The original
// request must qualify independently and assistant text supplies no values.
export function nameReply(messages){
 const question=messages.at(-2)?.content??"",reply=clean(messages.at(-1).content);
 if(!/(?:နာမည်|အမည်).{0,16}(?:ပြော|ဘာ|ဘယ်)/u.test(question)||
    /(?:မလုပ်|ပယ်ဖျက်|မလို|ရပ်|မဖွင့်|မဟုတ်|မင်္ဂလာ|ကျေးဇူး|ပေးပါ|ထိုးသား|ဒိုင်|ပွဲ|စစ်|မေး|cancel|stop)/iu.test(reply))return null;
 const m=reply.match(/^(?:(?:နာမည်|အမည်)(?:က|ကို)?\s*)?[“"‘]?([\p{L}\p{M}\p{N} ]{1,50}?)[”"’]?(?:ပါ|လို့ထားပါ)?[။!]*$/u);
 return unambiguous(m?.[1]);
}
export function evidence(messages,days,hint){
 const q=messages.at(-1).content,prior=messages.at(-3)?.content;
 if(hint==="create"){
  const short=prior&&rateReply(q),source=short?prior:q;
  if(/ထိုးသား/u.test(source)&&!source.split(/[။!]/u).some(part=>part.includes("ဒိုင်")&&!part.includes("ထိုးသား")&&rateLabel.test(part)))return {customer:true,hasParentLabel:source.includes("ဒိုင်"),hasCommission:commission(source)!==null};
  if(short&&!/ဒိုင်/u.test(prior)&&messages.length>=5&&nameReply(messages.slice(0,-2)))
   return {name:nameReply(messages.slice(0,-2)),rate:rateFrom(q,true)};
  const name=prior&&!short&&!/ဒိုင်/u.test(q)&&nameReply(messages);
  if(name)return {name,rate:rateFrom(prior,false)};
  return {name:nameFrom(source,true),rate:rateFrom(q,short)};
 }
 if(hint==="members"||hint==="rate"||hint==="identity"){
  const turns=hint==="rate"&&prior&&drawReply(q)?(messages.length>=5&&drawReply(prior)?2:1):0;
  const pronoun=hint==="members"&&/သူ့အောက်|အဲဒီဒိုင်|အဲ့ဒီဒိုင်/u.test(q.replace(/\s+/gu,""));
  const source=pronoun?prior:messages.at(-1-2*turns)?.content;
  const name=source&&!cancelledTurn(source)&&(!pronoun||/ဒိုင်/u.test(source)&&!/ထိုးသား/u.test(source))?nameFrom(source,false):null;
  if(hint!=="rate")return {name,source};
  const scope=scopeFrom(source,days.at(-1-turns));
  for(let i=turns-1;i>=0;i--){
   const correction=amended(messages.at(-1-2*i).content).trim();
   const replacement=scopeFrom(correction,days.at(-1-i));
   if(/^(?:မနက်(?!ဖြန်)|ညနေ|နံနက်)/u.test(correction))scope.session=replacement.session;
   else {scope.date=replacement.date;scope.dates=replacement.dates;}
  }
  return {name,source,...scope};
 }
 return null;
}
// A proposed field is checked where it occurs. Do not assume the first
// words in a sentence are the name, or search the assistant's previous text.
export function namedSpan(source,name){
 if(!source||!name)return false;
 const q=clean(source),n=clean(name);
 for(const [,value] of q.matchAll(/[“"‘]([^”"’]+)[”"’]/gu)){
  if(same(value,n))return true;
 }
 const plain=q.replace(/[“"‘][^”"’]+[”"’]/gu," ");
 if(!unambiguous(n)||["ဒိုင်","ထိုးသား","ဒိုင်အသစ်","ထိုးသားအသစ်","ကော်မရှင်"].includes(n))return false;
 for(let i=plain.indexOf(n);i>=0;i=plain.indexOf(n,i+1)){
  const left=plain.slice(0,i),right=plain.slice(i+n.length);
  if((!left||/[\s၊။,:=]$/u.test(left)||
      /(?:ဒိုင်|ထိုးသား|အမည်က|နာမည်က|အောက်မှာ)$/u.test(left))&&
     (!right||/^(?:[\s၊။,!?]|ဆိုတဲ့|နာမည်|အမည်|ဒိုင်|ထိုးသား|ရဲ့|၏|ကို|နဲ့|ရှိ|အောက်|အတွက်|ပါ။)/u.test(right)))return true;
 }
 return false;
}

// A rejection of saving does not cancel a request for an unsaved preview.
const refusal=text=>/(?:မ(?:လုပ်|ဖွင့်|သွင်း|ထည့်|ဖန်တီး)(?:ပေး)?(?:တော့)?(?:ပါ)?(?:နဲ့|ဘူး|သေး)|ဥပမာ|ဘယ်လို|ရှင်းပြ|\b(?:example|cancel|do not|how to)\b)/iu.test(clean(text));
function commission(text){
 // Decimal string arithmetic, never float rounding. Require units or a
 // commission label. Multiple unreconciled values require clarification.
 const terms=[...digits(text).matchAll(/(?<![\d.,+\-])(?:(ကော်မရှင်|commission)\s*[:=]?\s*)?(\d{1,3})(?:\.(\d{1,2}))?(?![\d.])\s*(%|ရာခိုင်နှုန်း)?/giu)]
  .filter(m=>m[1]||m[4]);
 if(terms.length!==1)return null;
 const [, ,whole,fraction=""]=terms[0];
 return Number(whole)*100+Number(fraction.padEnd(2,"0"));
}
export function parentFor(identities,id){
 return identities.find(x=>x.result.kind==="agent"&&x.result.matches[0].id===id)?.result.matches[0];
}
export function checkCreate(a,messages,days,identities,exchange=[]){
 const q=messages.at(-1).content,prior=messages.at(-3)?.content;
 if(refusal(q))return {error:true};
 if(a.kind==="customer"){
  const parent=parentFor(identities,a.agentId);
  let source=q;
  // A fresh proposal must bind both names and one commission to user turns
  // in this exchange. A parent lookup in an earlier task supplies no fields.
  if(exchange.length&&parent&&!namedSpan(q,a.name)){
   const [origin,...answers]=exchange;
   if(!namedSpan(origin,a.name)||exchange.some(refusal)||
      answers.some(text=>!namedSpan(text,parent.name)&&commission(text)===null)||
      exchange.some(text=>text.includes("ဒိုင်")&&!namedSpan(text,parent.name)))return {error:true};
   source=exchange.join("\n");
  }
  if(refusal(source)||!parent||!namedSpan(source,parent.name)||!namedSpan(source,a.name)||
     same(parent.name,a.name))return {error:true};
  // A role suffix adjacent to a supplied name is additional evidence.
  // Do not allow two genuine, user-provided names to swap roles.
  const compact=clean(source).replace(/[“”"‘’\s]/gu,"");
  const followedBy=(name,role)=>["","ဆိုတဲ့"].some(join=>
    compact.includes(clean(name).replace(/\s/gu,"")+join+role));
  if(followedBy(a.name,"ဒိုင်အောက်")||followedBy(parent.name,"ထိုးသားအသစ်"))return {error:true};
  const points=commission(source);
  if(points===null)return {ask:"ထိုးသားရဲ့ ကော်မရှင် ဘယ်နှရာခိုင်နှုန်းထားမလဲရှင့်။"};
  if(points!==a.commissionBasisPoints)return {error:true};
  return {error:false};
 }
 const terms=evidence(messages,days,"create");
 const origin=prior&&rateReply(q)?prior:q;
 if(terms.customer||refusal(origin))return {error:true};
 const explicit=terms.name&&[...clean(origin).matchAll(/[“"‘]([^”"’]+)[”"’]/gu)].some(m=>same(m[1],terms.name));
 const exactName=same(a.name,terms.name)||!explicit&&namedSpan(origin,a.name);
 if(!terms.rate||!exactName&&!terms.name){
  if(!terms.name&&!terms.rate&&!exactName)return {error:true};
  return {ask:missingAgent({...terms,name:exactName?a.name:terms.name})};
 }
 return {error:!exactName||a.rate!==terms.rate};
}
export function missingAgent(expected){
 if(expected.customer){
  if(!expected.hasParentLabel&&!expected.hasCommission)return "ဘယ်ဒိုင်အောက်မှာ ဖွင့်ပေးရမလဲရှင့်။ ကော်မရှင် ဘယ်နှရာခိုင်နှုန်းထားမလဲရှင့်။";
  if(!expected.hasParentLabel)return "ဘယ်ဒိုင်အောက်မှာ ဖွင့်ပေးရမလဲရှင့်။";
  if(!expected.hasCommission)return "ထိုးသားရဲ့ ကော်မရှင် ဘယ်နှရာခိုင်နှုန်းထားမလဲရှင့်။";
  return "ထိုးသားအတွက် အကြိုစစ်ဆေးချက် မရသေးပါဘူးရှင့်။ မသိမ်းရသေးပါဘူး။";
 }
 if(!expected.name&&!expected.rate)return "ဒိုင်နာမည်နဲ့ အဖွင့်ပေါက်ကြေးကို ပြောပေးပါနော်။";
 if(!expected.name)return "ဒိုင်နာမည်အတိအကျကို ပြောပေးပါနော်။";
 if(!expected.rate)return "အဖွင့်ပေါက်ကြေး ဘယ်လောက်ထားမလဲရှင့်။";
 return "ဒိုင်အသစ်အတွက် အကြိုစစ်ဆေးချက် မရသေးပါဘူးရှင့်။ မသိမ်းရသေးပါဘူး။";
}
export function readClarification(hint,expected){
 if(!expected.name)return "ဒိုင်နာမည်အတိအကျကို ပြောပေးပါနော်။";
 if(hint==="rate"){
  if(!expected.dates?.length&&!expected.date)return "ဘယ်ရက်အတွက်လဲရှင့်။ ရက်၊ လ၊ နှစ် ပြောပေးပါနော်။";
  if(!expected.session)return "မနက်ပွဲလား၊ ညနေပွဲလားရှင့်။";
  return "မေးထားတဲ့ ဒိုင်နဲ့ပွဲအတွက် နှုန်းကို အတည်မပြုနိုင်သေးပါဘူးရှင့်။";
 }
 return "ဒီဒိုင်အောက်က ထိုးသားအရေအတွက်ကို အတည်မပြုနိုင်သေးပါဘူးရှင့်။";
}
