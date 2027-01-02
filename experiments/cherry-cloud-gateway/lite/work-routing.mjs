import {rateReply,drawReply,nameReply,cancelledTurn,evidence} from "./intent-evidence.mjs";
// Hints for provider preference and simple receipt formatting only. They never construct a tool
// action, supply a missing argument, authorize a read or approve a write.
const compact=s=>s.normalize("NFKC").toLowerCase().replace(/\s+/gu,"");
const explain=/(?:ဘယ်လို|ရှင်းပြ|ဘာလဲ|သင်ပေး|မလုပ်|မလို|မဟုတ်|မ(?:ဖွင့်|ဖွင့်|ဖန်တီး|ထည့်|သွင်း|ပြင်|သိမ်း|ဖျက်|စစ်|ရှာ)(?:ပေး)?(?:ပါ)?(?:နဲ့|သေး)|မေးချင်|ဥပမာ|လုပ်လက်စမှတ်စု|နောက်ခံအချက်အလက်|howto|explain|donot|cancel)/u;
const create=/(?:ဒိုင်|ထိုးသား)(?:အသစ်|တစ်ယောက်|တယောက်)|(?:အသစ်|အသစ်တစ်ယောက်)(?:ဒိုင်|ထိုးသား)/u;
const request=/(?:ဖွင့်|ဖွင့်|ဖန်တီး|ထည့်|ထည့်|လုပ်|သွင်း|ပြုလုပ်|တည်ဆောက်|သိမ်း|ပြင်ဆင်)(?:ဖို့|ရန်|ပေး|ပါ|မယ်|လိုက်|ချင်)/u;
const rates=/(?:ပေါက်ကြေး|ပေါက်စျေး|ပေါက်ဈေး|payoutrate)/u;
const profileRead=/(?:စစ်|ရှာ|ပြော|ဘယ်လောက်|ကြည့်|ကြည့်|ကြည့်ပေး|ပြပေး|ပြပါ|နှုန်းက)/u;
const changes=/(?:ပြောင်း|ပြင်ပေး|သတ်မှတ်ပေး|ဖျက်|အသစ်ဖွင့်|သိမ်းပေး|တိုးပေး|လျှော့ပေး)/u;
const mixed=/(?:ပြီးတော့|ထပ်ပြီး|တစ်ခါတည်း.*(?:ထိုးသား|ထိုးကြေး)|ဘောင်ချာ|အရှုံး|အနိုင်|အရောင်း|အစီရင်ခံ|smartimport|viber|messenger|စာရင်းရှင်း|နှိုင်းယှဉ်.*ဒိုင်)/u;
const creation=q=>create.test(q)&&request.test(q)&&!explain.test(q)&&!mixed.test(q);
export function workHint(messages) {
 const q=compact(messages.at(-1).content);
 const prior=messages.at(-3),reply=messages.at(-2);
 const agentRequest=m=>m?.role==="user"&&creation(compact(m.content))&&!/ထိုးသား/u.test(m.content);
 if(reply?.role==="assistant"){
  if(agentRequest(prior)&&nameReply(messages))return "create";
  if(/(?:ပေါက်ကြေး|နှုန်း|rate)/iu.test(reply.content)&&rateReply(q)&&
     (agentRequest(prior)||agentRequest(messages.at(-5))&&nameReply(messages.slice(0,-2))))return "create";
 }
 if(prior?.role==="user"&&reply?.role==="assistant"&&drawReply(q)){
  const origin=drawReply(prior.content)?messages.at(-5):prior;
  if(origin?.role==="user"&&workHint([origin])==="rate")return "rate";
 }
 // An explicit numeric replacement is a correction, not a negation of the task.
 const corrected=q.replace(/[၀-၉0-9]+မဟုတ်(?:ပါဘူး|ဘူး|ပါ)?[၊။,]*(?=[၀-၉0-9])/gu,"");
 if(corrected!==q&&creation(corrected)&&rates.test(q)&&!q.includes("ထိုးသား"))return "create";
 if(explain.test(q)||mixed.test(q))return "";
 if(/အောက်/u.test(q)&&/ထိုးသား(?:တွေ)?(?:ဘယ်နှ(?:ယောက်|ဦး)|အရေအတွက်)/u.test(q)&&
    !/(?:ပွဲ|ရက်|ထိုးကြေး|သွင်း|စာရင်း|နာမည်|အမည်|ကော်မရှင်|ပြောင်း|ဖွင့်|ဖျက်)/u.test(q))return "members";
 if(creation(q))return "create";
 if(reply?.role==="assistant"&&prior?.role==="user"&&creation(compact(prior.content))&&
   /(?:ပေါက်ကြေး|ကော်မရှင်|rate|commission)/iu.test(reply.content)&&
   /^(?:(?:အဖွင့်)?ပေါက်ကြေး(?:နှုန်း)?|ကော်မရှင်|rate)?[0-9၀-၉]{1,18}(?:[.][0-9၀-၉]{1,2})?%?(?:ပါ|ပဲ|နဲ့|ထား|ထားမယ်|ထားပေး|ထားပေးပါ|ထားလိုက်)(?:ကွာ|နော်|ပါ)?[။!]*$|^[0-9၀-၉]{1,18}%?[။!]*$/u.test(q))return "create";
 if(!/(?:နဲ့|နှင့်|နဲ့အတူ).{1,32}ဒိုင်(?:ရဲ့|၏)/u.test(q)&&/ဒိုင်/u.test(q)&&rates.test(q)&&profileRead.test(q)&&!changes.test(q)&&!/(?:ထိုးသား|ကော်မရှင်|ဘယ်နှ|စာရင်းပေါင်း|စုစုပေါင်း|နှိုင်းယှဉ်|နှစ်ပွဲ|ပွဲနှစ်ပွဲ|မနက်(?!ဖြန်).*ညနေ|ညနေ.*မနက်(?!ဖြန်))/u.test(q))return "rate";
 if(/(?:ဒိုင်|ထိုးသား)/u.test(q)&&/(?:ဘယ်နှ(?:ယောက်|ဦး)|အရေအတွက်)/u.test(q)&&
    !/(?:ပွဲ|ရက်|အောက်|ထိုးငွေ|ထိုးကြေး|ပေါက်ကြေး|ဖွင့်|ပြင်ဆင်|ဖျက်|အများဆုံး)/u.test(q))return "count";
 // A single named agent's existence is a fresh directory check. It does
 // not establish when that record was created or who confirmed it.
 if(q.split("ဒိုင်").length===2&&/(?:ဆိုတဲ့ဒိုင်|ဒိုင်နာမည်|ဒိုင်အမည်|ဒိုင်[“"‘])/u.test(q)&&
   /(?:ရှိမရှိ|ရှိ(?:နေ)?(?:ပြီ|သေး|ပြီးသား)?လား|ရှိသလား)/u.test(q)&&
   !rates.test(q)&&!changes.test(q)&&!/(?:ထိုးသား|ပွဲ|ရက်|ထိုးကြေး|ငွေ|ဖွင့်|ဖွင့်|ကော်မရှင်|စာရင်းသွင်း|စာရင်းပြ|ထည့်|ပြင်|သိမ်း|အသစ်|ဘယ်တုန်း|ဘယ်သူ|ဖန်တီး|နဲ့|နှင့်)/u.test(q))return "identity";
 return "";
}
export const identityClarification="ဒိုင်နာမည်အတိအကျကို ပြောပေးပါနော်။ ဖုန်းထဲမှာ ရှိမရှိ ထပ်စစ်ပေးပါမယ်။";
export function countOnly(text){
 const q=compact(text);
 if(!/^(?:အခု)?(?:ငါ့|ကျွန်တော့်|ကျွန်မ)?(?:appထဲမှာ)?(?:ဒိုင်|ထိုးသား)(?:နဲ့|၊|နှင့်)?(?:ဒိုင်|ထိုးသား)?(?:ဘယ်နှ(?:ယောက်|ဦး)|အရေအတွက်)(?:ရှိလဲ|ရှိသလဲ|ရှိပါသလဲ|ပြောပေးပါ|စစ်ပေးပါ|ပြပါ)?[။?]*$/u.test(q))return "";
 return q.includes("ဒိုင်")?(q.includes("ထိုးသား")?"both":"agents"):"customers";
}
export function readyAnswer(hint,r,question="") {
 if(!hint||!r)return "";
 if(hint==="count"&&r.scope===countOnly(question)&&r.scope){
  if(r.status!=="ok")return "ဖုန်းထဲက စာရင်းကို ဖတ်မရသေးလို့ အရေအတွက် အတည်မပြုနိုင်သေးပါဘူးရှင့်။";
  return [r.agents!==undefined?"ဒိုင် "+r.agents+" ယောက်":"",r.customers!==undefined?"ထိုးသား "+r.customers+" ယောက်":""].filter(Boolean).join("၊ ")+" ရှိပါတယ်ရှင့်။";
 }
 if((hint==="identity"||(hint==="rate"||hint==="members")&&(r.status!=="ok"||r.kind==="agent"&&r.matchCount!==1))&&r.scope==="directory_identity"&&(r.status!=="ok"||r.kind==="agent")){
  if(r.status!=="ok")return "ဖုန်းထဲက ဒိုင်စာရင်းကို ဖတ်မရသေးလို့ ရှိမရှိ အတည်မပြုနိုင်သေးပါဘူးရှင့်။";
  if(r.matchCount===0)return "ဒီနာမည်နဲ့ အတိအကျကိုက်ညီတဲ့ ဒိုင်ကို မတွေ့ပါဘူးရှင့်။ နာမည်ကို ပြန်စစ်ပေးပါနော်။";
  if(r.matchCount>1)return "နာမည်တူ ဒိုင် "+r.matchCount+" ယောက် တွေ့ပါတယ်ရှင့်။ ဘယ်ဒိုင်လဲဆိုတာ ID နဲ့ ပြောပေးပါနော်။";
  const agent=r.matches[0];
  return "ဒိုင်စာရင်းထဲမှာ “"+agent.name+"” (ID "+agent.id+") ကို တွေ့ပါတယ်ရှင့်။";
 }
 if(hint==="create"&&r.scope==="directory_profile"&&r.status==="ok"&&r.state==="rejected"&&r.issue==="duplicate_name")
  return "ဒီနာမည်နဲ့ စာရင်းရှိပြီးသားပါရှင့်။ အသစ်မသိမ်းထားပါဘူး။ နာမည်ကို ပြန်စစ်ပေးပါနော်။";
 if(hint==="rate"&&r.scope==="dashboard_detail"&&r.status==="unavailable")return "ဒီပွဲအတွက် ဖုန်းထဲက နှုန်းကို ဖတ်မရသေးပါဘူးရှင့်။";
 if(hint==="members"&&r.scope==="dashboard_detail"&&r.action?.view==="CUSTOMER_LIST")return r.status==="ok"&&r.action.view==="CUSTOMER_LIST"?
  "ဒီဒိုင်အောက်မှာ ထိုးသား "+r.totalCount+" ယောက် ရှိပါတယ်ရှင့်။":"ထိုးသားအရေအတွက်ကို အတည်မပြုနိုင်သေးပါဘူးရှင့်။";
 if(hint==="create"&&r.scope==="directory_profile"&&(r.status!=="ok"||r.state==="rejected"))
  return "အကြိုစစ်ဆေးချက် မအောင်မြင်ပါဘူးရှင့်။ အချက်အလက်တွေ ပြန်စစ်ပေးပါနော်။ မသိမ်းရသေးပါဘူး။";
 if(r.status!=="ok")return "";
 if(hint==="create"&&r.scope==="directory_profile"&&r.state==="ready"&&r.action.operation==="create")
  return "အကြိုစစ်ဆေးချက် အဆင်သင့်ဖြစ်ပါပြီရှင့်။ မသိမ်းရသေးပါဘူး။ ဖုန်းမှာ အချက်အလက်တွေ စစ်ပြီး မှန်မှသာ အတည်ပြုပေးပါနော်။";
 if(hint==="rate"&&r.scope==="dashboard_detail"&&r.action.view==="AGENT_PROFILE"){
  const {date,session}=r.action;
  return r.agentName+"\n\n| ပေါက်ကြေး | နှုန်း |\n| --- | --- |\n| မူလနှုန်း | "+r.profileRate+" |\n| "+date+" "+(session==="MORNING"?"မနက်ပွဲ":"ညနေပွဲ")+" | "+(r.payoutRate??"အတည်မပြုနိုင်သေးပါ")+" |";
 }
 if(hint==="count"&&r.scope==="both"&&r.agents===0&&r.customers===0)return "အခု App ထဲမှာ ဒိုင်နဲ့ ထိုးသား တစ်ယောက်မှ မရှိသေးပါဘူးရှင့်။";
 return "";
}
// Hold action prose until stop. Never treat the model's own success wording as evidence.
export const claimsSaved=s=>/(?:သိမ်း|ပြင်|ဖျက်|ထုတ်|ဖန်တီး|သွင်း|ဖွင့်|ဖွင့်)(?:ဆည်း)?(?:ပေး)?(?:လိုက်|ထား|ပြီး)(?:ပါ)?ပြီ|(?:saved|updated|deleted|exported) successfully|(?:have|has|was) (?:been )?(?:saved|updated|deleted|exported)/iu.test(s);
// A supported clarification can be phrased by the model. It carries no
// native state. Do not release a combined statement and question as a prompt.
const oneFieldQuestion=s=>/^[^။!?\n]{1,180}(?:လဲ|မလား|ပေးပါ|ပေးနိုင်မလား)(?:ရှင့်|နော်)?[။?]?$/u.test(s.trim())&&
 /နာမည်|အမည်|ဘယ်ဒိုင်|နှုန်း|ပေါက်ကြေး|ကော်မရှင်|ရာခိုင်/u.test(s)&&!/ပြီး|ရောက်|အတည်ပြု|သိမ်း|preview/iu.test(s);
// A reply may ask several independent questions. Check every sentence so a
// status claim followed by a valid question cannot pass as clarification.
export function asksForField(text){
 const parts=text.trim().split(/[။?\n]+/u).map(x=>x.trim()).filter(Boolean);
 return parts.length>0&&parts.length<=3&&parts.every(oneFieldQuestion);
}

// For held prose and checking a model-selected customer preview. Questions
// delimit the active exchange, never supply names, IDs or percentages.
export function customerExchange(messages){
 const turns=[];
 for(let i=messages.length-1;i>=0&&turns.length<3;i-=2){
  const m=messages[i];
  if(m.role!=="user"||cancelledTurn(m.content))return [];
  turns.unshift(m.content);
  if(workHint([m])==="create")return turns.length>1&&evidence([m],[null],"create")?.customer?turns:[];
  const previous=messages[i-1];
  if(previous?.role!=="assistant"||!asksForField(previous.content))break;
 }
 return [];
}
export const actionText=q=>/(?:ဖွင့်ပေး|ဖွင့်ပေး|ဖန်တီး|အတည်ပြု|ပြင်ဆင်ပေး|သတ်မှတ်ပေး|အကြိုစစ်ဆေး|သိမ်း|ဖျက်|ထည့်ပေး|ပြင်ပေး|သွင်းပေး|ပြောင်းပေး|ထုတ်ပေး|preview|confirm|save|delete|create|export)/iu.test(q);
export const claimsReady=s=>/(?:prepared|created|ready).{0,28}preview|(?:preview|အကြိုစစ်ဆေး|အကြိုပြင်ဆင်|ကြိုတင်ပြင်ဆင်|ပြင်ဆင်ပေး|အဆင်သင့်).{0,90}(?:ပေါ်လာ|ပြင်ပြီး|ပြင်ပေး|ထွက်လာ|ပြီးပါ|ထားပါ|ပြီးပြီ|လိုက်ပါပြီ|ဖြစ်ပါပြီ|အတည်ပြုပေး|နှိပ်|ready|prepared|created)/iu.test(s.replace(/[\s*_]/gu," "));
