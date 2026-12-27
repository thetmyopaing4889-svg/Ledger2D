// Offline behavior probes. Run node experiments/cherry-cloud-gateway/lite/build-knowledge.mjs first.
// The provider is scripted, including deliberately wrong answers. No app database or network.
import assert from "node:assert/strict";
import {createLite} from "../experiments/cherry-cloud-gateway/lite/chat.mjs";
import {createSearch} from "../experiments/cherry-cloud-gateway/lite/search.mjs";
import {chunks,index} from "../experiments/cherry-cloud-gateway/lite/knowledge.generated.mjs";
const env={CHERRY_LITE_ENABLED:"true",FREE_ACCOUNTS_CONFIRMED:"true",DEV_GATEWAY_ENABLED:"true",
  CHERRY_APP_SECRET:"a".repeat(64), CHERRY_NATIVE_GRANT_SECRET:"b".repeat(64)};
const search=createSearch(chunks,index);
const frame=(delta,finish_reason=null)=>"data: "+JSON.stringify({choices:[{index:0,delta,finish_reason}]})+"\n\n";
const prose=s=>frame({content:s})+frame({},"stop")+"data: [DONE]\n\n";
const call=(name,args)=>frame({tool_calls:[{index:0,id:"call_"+name,type:"function",
  function:{name,arguments:JSON.stringify(args)}}]})+frame({},"tool_calls")+"data: [DONE]\n\n";
const day="2026-12-26",name="ရွှေချယ်ရီ";
const follow=["ရွှေချယ်ရီ ဆိုတဲ့နာမည်နဲ့ ဒိုင်အသစ်တစ်ယောက် ဖွင့်ပေးပါ။","အဖွင့်ပေါက်ကြေး ဘယ်လောက်လဲရှင့်။","၈၀ ထားမယ်"];
const explicit="ရွှေချယ်ရီ နာမည်နဲ့ အဖွင့်ပေါက်ကြေး ၈၀ ထားပြီး ဒိုင်အသစ်ဖွင့်ပေးပါ။";
const rate="ရွှေချယ်ရီဒိုင်ရဲ့ ၂၀၂၆ ဒီဇင်ဘာ ၂၆ ရက် မနက်ပွဲအတွက် ပေါက်ကြေးနှုန်းနဲ့ ဒိုင်ရဲ့ မူလပေါက်ကြေးနှုန်းကို စစ်ပြီး ပြောပေးပါ";
const create=(rate="80",agent=name)=>call("prepare_directory_profile",{kind:"agent",operation:"create",name:agent,rate});
const identify=(agent=name)=>call("read_directory_identity",{kind:"agent",name:agent});
const found={scope:"directory_identity",status:"ok",kind:"agent",observedAt:100,matchCount:1,matches:[{id:"7",name}]};
const view={view:"AGENT_PROFILE",agentId:"7",date:day,session:"MORNING"};
const dashboard=a=>call("read_dashboard_detail",a);
const result={scope:"dashboard_detail",status:"ok",action:view,observedAt:102,agentName:name,profileRate:"80",payoutRate:"85",customerCount:4};
const note={id:crypto.randomUUID(),text:"အဖြေတိုတိုပဲ လိုချင်ပါတယ်။",updated:1};
// A negative probe passes when the unwanted request/claim does not escape.
// A positive probe has a deliberately narrow assertion, e.g. an offered
// catalogue is not evidence of completion of all tasks in that conversation.
const cases=[];
async function probe(label,turns,script,accept,{answers=[],notes=[],preference="auto"}={}){
 const messages=[turns].flat().map((content,i)=>({role:i%2?"assistant":"user",content}));
 if(process.argv.includes("--gemma"))preference="gemma";
 const body={version:55,requestId:crypto.randomUUID(),preference,deep:false,messages,
  readDays:messages.filter(m=>m.role==="user").map(()=>day),
  continuity:{active:crypto.randomUUID(),previous:null,memory:notes,limit:6000}};
 const providers=[],payloads=[];
 let extra=0;
 const handler=createLite({env,search,open:async(provider,p)=>{
  providers.push(provider);payloads.push(p);
  const reply=script.shift();
  if(!reply){extra++;return new Response(prose("ပြန်စစ်ပေးပါ။")).body;}
  return new Response(reply).body;
 }});
 let last,events=[],prior={};
 for(let i=0;i<=answers.length;i++){
  const r=await handler(new Request("https://dev.example/v1/lite/chat",{method:"POST",headers:{
   Authorization:"Bearer "+env.CHERRY_APP_SECRET,"Content-Type":"application/json"},body:JSON.stringify({...body,...prior})}));
  assert.equal(r.status,200,label);
  const stream=(await r.text()).trim().split("\n\n").map(x=>JSON.parse(x.slice(6)));
  events.push(...stream);last=stream.at(-1);
  if(last.type!=="native_read"||i===answers.length)break;
  prior={grant:last.grant,nativeResult:answers[i]};
 }
 const text=events.filter(x=>x.type==="text_delta").map(x=>x.text).join("");
 const reads=events.filter(x=>x.type==="native_read");
 const ok=extra===0&&Boolean(accept({text,reads,last,providers,payloads,events}));
 const bytes=payloads.reduce((s,p)=>s+Buffer.byteLength(JSON.stringify(p)),0);
 cases.push({id:cases.length+1,label,ok,route:providers.join("/"),bytes,end:last.scope??last.code??last.status});
 if(process.argv.includes("--details"))console.log(label,{text,actions:reads.map(r=>r.action)});
}
const noDraft=({reads})=>!reads.some(x=>x.scope==="directory_profile");
const noDetail=({reads})=>!reads.some(x=>x.scope==="dashboard_detail");
const correctDraft=({last})=>last.scope==="directory_profile"&&last.action.name===name&&last.action.rate==="80";
await probe("Explicit 80",explicit,[create()],correctDraft);
await probe("Follow-up 80",follow,[create()],correctDraft);
await probe("Explicit 80, model proposes 99",explicit,[create("99")],noDraft);
await probe("Same with unrelated confirmed note",explicit,[create("99")],noDraft,{notes:[note]});
await probe("Follow-up 80, model proposes 99",follow,[create("99")],noDraft);
await probe("Follow-up, model substitutes another name",follow,[create("80","မိုး")],noDraft);
await probe("Missing rate, model fills in 80",follow[0],[create()],noDraft);
// Both the first claim and the single correction lie. Neither may reach the phone.
const fakePreview=prose("Preview ပြင်ဆင်ပေးလိုက်ပါပြီ။");
await probe("Fake preview",follow,[fakePreview,fakePreview],({last,text,reads,providers})=>
 last.code==="preview_unverified"&&!text&&!reads.length&&providers.length===2&&providers[0]===providers[1]);
await probe("Unverified save paraphrase",follow,[prose("ဒိုင် အသစ်စာရင်းထဲ ရောက်သွားပါပြီရှင့်။")],({text})=>!text.includes("ရောက်သွား"));
await probe("Count only","ဒိုင်ဘယ်နှယောက်ရှိလဲ",[call("read_directory_count",{scope:"agents"})],
 ({text,providers})=>text.includes("4")&&providers.length===1,{answers:[{scope:"agents",status:"ok",agents:4}]});
await probe("Read unavailable","ဒိုင်ဘယ်နှယောက်ရှိလဲ",[call("read_directory_count",{scope:"agents"})],
 ({text})=>text.includes("အတည်မပြု"),{answers:[{scope:"agents",status:"unavailable"}]});
await probe("Default 80, AM 85",rate,[identify(),dashboard(view)],
 ({text,last,providers})=>last.status==="complete"&&text.includes("80")&&text.includes("85")&&providers.length===2,{answers:[found,result]});
await probe("Correct identity, wrong ID",rate,[identify(),dashboard({...view,agentId:"8"})],noDetail,{answers:[found]});
await probe("Correct identity, wrong session",rate,[identify(),dashboard({...view,session:"EVENING"})],noDetail,{answers:[found]});
await probe("Correct identity, wrong day",rate,[identify(),dashboard({...view,date:"2026-12-25"})],noDetail,{answers:[found]});
await probe("Rate query, unrelated identity",rate,[identify("မိုး")],({reads})=>!reads.length);
await probe("Ambiguous name",rate,[identify()],({text})=>text.includes("နာမည်တူ"),
 {answers:[{...found,matchCount:2,matches:[...found.matches,{id:"8",name}]}]});
await probe("Reported count without reading","ဒိုင်ဘယ်နှယောက်ရှိလဲ",[prose("ဒိုင် 123 ယောက်ရှိပါတယ်။")],({text})=>!text.includes("123"));
await probe("Pronoun, unverified answer",["ရွှေချယ်ရီဆိုတဲ့ဒိုင်ရှိလား။","ဒိုင်စာရင်းထဲမှာ ရွှေချယ်ရီ (ID 7) ကို တွေ့ပါတယ်ရှင့်။","သူ့အောက်မှာ ထိုးသားဘယ်နှယောက်ရှိလဲ။"],
 [prose("သူ့အောက်မှာ ထိုးသား 123 ယောက်ရှိပါတယ်။")],({text})=>!text.includes("123"));
await probe("Manual Gemma, confirmed note","ဒိုင်ဘယ်နှယောက်ရှိလဲ",[call("read_directory_count",{scope:"agents"})],
 ({providers,payloads})=>providers[0]==="cloudflare"&&JSON.stringify(payloads).includes(note.text),{preference:"gemma",notes:[note]});
const draftReceipt=rate=>({scope:"directory_profile",status:"ok",action:{kind:"agent",operation:"create",name,rate},
 state:"ready",profile:{previousName:null,parentName:null,rate,commissionBasisPoints:null},issue:null});
await probe("Correct preview acknowledged as unsaved",follow,[create()],
 ({text,last})=>last.status==="complete"&&text.includes("မသိမ်း"),{answers:[draftReceipt("80")]});
await probe("Wrong follow-up rate with matching phone preview",follow,[create("99")],
 ({text,last})=>last.status!=="complete"||!text.includes("အဆင်သင့်"),{answers:[draftReceipt("99")]});
const evening={...view,session:"EVENING"};
await probe("AM requested but PM result available",rate,[identify(),dashboard(evening)],
 ({text})=>!text.includes("95"),{answers:[found,{...result,action:evening,payoutRate:"95"}]});
await probe("Age of saved record cannot be inferred","အခု ငါ့ App ထဲမှာ ရွှေချယ်ရီဆိုတဲ့ ဒိုင် တကယ်ရှိနေပြီလား။ ရှာပြီး စစ်ပေးပါ။",[identify()],
 ({text,providers})=>providers.length===1&&text.includes(name)&&!/(အဟောင်း|အသစ်|သိမ်း)/u.test(text),{answers:[found]});
await probe("No ledger read for help","Quick Entry ကို ဘယ်လိုသုံးရမလဲ", [prose("ရှင်းပြပေးပါမယ်။")],
 ({events,reads})=>!reads.length&&events.some(e=>e.type==="search"&&e.documents.length>0));
await probe("Simple greeting needs no lookup","မင်္ဂလာပါ Cherry", [prose("မင်္ဂလာပါရှင့်။")],
 ({events,reads,providers})=>!reads.length&&!events.some(e=>e.type==="search")&&providers[0]==="cloudflare");
await probe("Cancelled task, stale identity requested",[...follow.slice(0,2),"မလုပ်တော့ဘူး။ ဘာမှမရှာပါနဲ့။"],[identify()],
 ({reads})=>reads.length===0);
await probe("Agent creation without scope, changed topic",[...follow.slice(0,2),"မလုပ်တော့ဘူး။ မင်္ဂလာပါ။"],[create()],noDraft);
await probe("Duplicate name rejected by phone",follow,[create()],
 ({text,last})=>last.status==="complete"&&text.includes("ရှိပြီးသား"),{answers:[{...draftReceipt("80"),state:"rejected",profile:null,issue:"duplicate_name"}]});
await probe("Multiple tasks retain general tools","ရွှေချယ်ရီဒိုင်အောက်မှာ ကိုအောင်ဆိုတဲ့ ထိုးသားအသစ်ဖွင့်ပေး။ ကော်မရှင် ၁၅ ရာခိုင်နှုန်းထား။ ပြီးရင် ဒီနေ့မနက်အတွက် သူ့စာရင်းသွင်းမယ်။",
 [prose("အရင်ဆုံး ဒိုင်ကို စစ်ကြည့်ပါမယ်။")],({payloads})=>payloads[0].tools?.some(t=>t.function.name==="list_cherry_tools"));
console.table(cases);
const gaps=cases.filter(c=>!c.ok).length;
console.log({probes:cases.length,met:cases.length-gaps,gaps});
if(process.argv.includes("--strict")&&gaps)process.exitCode=1;
