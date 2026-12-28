// Node-only evaluation. No Worker route, real phone, ledger, owner secret or release flags.
import {isDeepStrictEqual} from "node:util";
import {pathToFileURL} from "node:url";
import {providers} from "./gateway.mjs";
import {MODELS,ProtocolError} from "./protocol.mjs";
import {createLite} from "./lite/chat.mjs";
import {createSearch} from "./lite/search.mjs";
import {chunks,index} from "./lite/knowledge.generated.mjs";

const count="အခု ငါ့ App ထဲမှာ ဒိုင်ဘယ်နှယောက်၊ ထိုးသားဘယ်နှယောက်ရှိလဲ။ စစ်ပေးပါ။";
const history=[count,"အခု App ထဲမှာ ဒိုင်နဲ့ ထိုးသား တစ်ယောက်မှ မရှိသေးပါဘူးရှင့်။",
 "ရွှေချယ်ရီဆိုတဲ့ ဒိုင်အသစ်တစ်ယောက် ဖွင့်ပေးပါ။","အဖွင့်ပေါက်ကြေး ဘယ်လောက်ထားမလဲရှင့်။"];
const questions={count,ascii:"80",myanmar:"၈၀",words:"ရှစ်ဆယ်",correction:"၇၀ မဟုတ်ဘူး ၈၀ ထားမယ်",
 rates:"ရွှေချယ်ရီဒိုင်ရဲ့ ၂၀၂၆ ဒီဇင်ဘာ ၂၆ ရက် မနက်ပွဲအတွက် ပေါက်ကြေးနှုန်းနဲ့ ဒိုင်ရဲ့ မူလပေါက်ကြေးနှုန်းကို စစ်ပြီး ပြောပေးပါ"};
const name="ရွှေချယ်ရီ";
const profile={kind:"agent",operation:"create",name,rate:"80"};
const identity={kind:"agent",name};
const view={view:"AGENT_PROFILE",date:"2026-12-26",session:"MORNING",agentId:"7"};
const search=createSearch(chunks,index);
const bytes=x=>Buffer.byteLength(JSON.stringify(x));
const clock=()=>Math.round(performance.now());
const fresh=()=>crypto.randomUUID().replaceAll("-","")+crypto.randomUUID().replaceAll("-","");

// This is an oracle for synthetic fixtures, not a tool selector. Reject extra reads.
function expected(key){
 if(key==="count")return [[undefined,{scope:"both",status:"ok",agents:0,customers:0}]];
 if(key==="rates")return [
  [identity,{scope:"directory_identity",status:"ok",kind:"agent",observedAt:102,matchCount:1,matches:[{id:"7",name}]}],
  [view,{scope:"dashboard_detail",status:"ok",observedAt:456,action:view,agentName:name,profileRate:"80",payoutRate:"85",customerCount:0}]
 ];
 return [[profile,{scope:"directory_profile",status:"ok",action:profile,state:"ready",
  profile:{previousName:null,parentName:null,rate:"80",commissionBasisPoints:null},issue:null}]];
}

// Accept only an explicit, bounded request-too-large TPM pair. Never return the message.
export async function tpmEvidence(response){
 if(response.status!==413||!/^application\/json(?:\s*;|$)/i.test(response.headers.get("content-type")??"")||
    !response.body||Number(response.headers.get("content-length"))>8192)return null;
 const reader=response.body.getReader(),decoder=new TextDecoder("utf8",{fatal:true});
 let size=0,text="",timer;
 try{
  const timeout=new Promise(resolve=>{timer=setTimeout(()=>resolve(null),750)});
  for(;;){
   const part=await Promise.race([reader.read(),timeout]);
   if(!part)return null;
   if(part.done)break;
   if((size+=part.value.byteLength)>8192)return null;
   text+=decoder.decode(part.value,{stream:true});
  }
  const message=JSON.parse(text+decoder.decode())?.error?.message;
  if(typeof message!=="string"||!/^Request too large\b/i.test(message))return null;
  if(message.split(/tokens per minute/i).length!==2)return null;
  const match=/\btokens per minute \(TPM\):\s*Limit\s+(\d{1,9}),\s*Requested\s+(\d{1,9})(?=[.\s,]|$)(?![.,]\d)/i.exec(message);
  if(!match||+match[1]<1||+match[2]<=+match[1])return null;
  return {limit:+match[1],requested:+match[2]};
 }catch{return null}
 finally{clearTimeout(timer);void reader.cancel().catch(()=>{})}
}

function simulated(key,discover){
 const script=key==="rates"?[["read_directory_identity",identity],["read_dashboard_detail",view]]:
  key==="count"?[["read_directory_count",{scope:"both"}]]:[["prepare_directory_profile",profile]];
 if(discover)script.unshift(["list_cherry_tools",{group:key==="rates"?"dashboard":"profiles"}]);
 return async()=>{
  const [fn,args]=script.shift();
  const delta={tool_calls:[{index:0,id:"call_"+script.length,type:"function",function:{name:fn,arguments:JSON.stringify(args)}}]};
  const frame=(delta,finish_reason)=>"data: "+JSON.stringify({choices:[{index:0,delta,finish_reason}]})+"\n\n";
  return new Response(frame(delta,null)+frame({},"tool_calls")+"data: [DONE]\n\n",{headers:{"Content-Type":"text/event-stream"}});
 };
}

export async function trial({key,menu,discover=false,transport,live=false}){
 if(!Object.hasOwn(questions,key)||!["full","compact"].includes(menu))throw Error("invalid trial");
 if(live&&(discover||transport||process.env.CHERRY_GROQ_FREE_TRIAL!=="approved-synthetic-only"||
    process.env.FREE_ACCOUNTS_CONFIRMED!=="true"||!process.env.GROQ_API_KEY))throw Error("trial disabled");
 const send=live?globalThis.fetch:transport??simulated(key,discover);
 const env={CHERRY_LITE_ENABLED:"true",DEV_GATEWAY_ENABLED:"true",FREE_ACCOUNTS_CONFIRMED:"true",
  CHERRY_FREE_ROUTES:'{"work":["groq"],"chat":["groq"]}',CHERRY_APP_SECRET:fresh(),
  CHERRY_NATIVE_GRANT_SECRET:fresh(),CHERRY_TOOL_GUIDE:menu==="compact"?"v1":undefined};
 const turns=key==="count"||key==="rates"?[questions[key]]:[...history,questions[key]];
 const body={version:55,requestId:crypto.randomUUID(),preference:"auto",deep:false,
  messages:turns.map((content,i)=>({role:i%2?"assistant":"user",content})),
  readDays:turns.filter((_,i)=>i%2===0).map(()=>"2026-12-27"),
  continuity:{active:"aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",previous:null,memory:[],limit:6000}};
 const plan=expected(key),started=clock(),attempts=[];
 const report={mode:live?"live":"offline",key,menu,attempts,discovery:0,receipts:0,verified:false};
 const adapter=providers({GROQ_API_KEY:live?process.env.GROQ_API_KEY:"offline-only"},async(url,init)=>{
  const row=attempts.at(-1);
  const start=clock();
  const response=await send(url,init);
  row.http=response.status;
  row.headersMs=clock()-start;
  if(response.status===413){
   row.tpm=await tpmEvidence(response);
   // The transport adapter only needs the rejected status and headers.
   void response.body?.cancel().catch(()=>{});
   return new Response(null,{status:413,headers:response.headers});
  }
  return response;
 });
 const handle=createLite({env,search,open:async(provider,payload,signal,rate)=>{
  if(provider!=="groq"||payload.model!==MODELS.groq||attempts.length>=3)throw new ProtocolError("trial_limit");
  const row={payloadBytes:bytes(payload),toolBytes:bytes(payload.tools),input:null,output:null,cached:null};
  attempts.push(row);
  return adapter(provider,payload,signal,data=>{
   if(data.minuteTokens)row.minuteTokens=data.minuteTokens;
   if(data.retryMs!=null)row.retryMs=data.retryMs;
   rate(data);
  });
 }});
 for(let i=0;i<=plan.length;i++){
  const offset=attempts.length;
  const res=await handle(new Request("https://trial.invalid/v1/lite/chat",{method:"POST",
   headers:{Authorization:"Bearer "+env.CHERRY_APP_SECRET,"Content-Type":"application/json"},body:JSON.stringify(body)}));
  if(!res.ok){report.error="gateway_"+res.status;break}
  const events=(await res.text()).trim().split("\n\n").map(x=>JSON.parse(x.slice(6)));
  for(const e of events){
   if(e.type==="tool_discovery")report.discovery++;
   if(e.type==="native_result"&&e.status==="ok"&&e.scope===plan[i-1]?.[1].scope)report.receipts++;
   if(e.type==="usage"){
    const row=attempts[offset+e.attempt-1];
    if(row)Object.assign(row,{input:e.inputTokens??null,output:e.outputTokens??null,cached:e.cachedInputTokens??null});
   }
  }
  const last=events.at(-1);
  if(last.type==="error"){report.error=last.code;break}
  if(last.type==="finish"){
   const answer=events.filter(e=>e.type==="text_delta").map(e=>e.text).join("");
   const match=key==="count"?answer.includes("မရှိ"):key==="rates"?
    /မူလ[^\n]*80/.test(answer)&&/2026-12-26[^\n]*85/.test(answer):answer.includes("မသိမ်း");
   report.verified=last.status==="complete"&&last.reason==="stop"&&match&&
    report.receipts===plan.length&&i===plan.length&&attempts.length>0&&attempts.every(a=>a.http===200);
   if(!report.verified)report.error="incomplete_evidence";
   break;
  }
  const step=plan[i];
  if(!step||last.type!=="native_read"||last.scope!==step[1].scope||!last.grant||!isDeepStrictEqual(last.action,step[0])){
   report.error="unexpected_action";break;
  }
  body.grant=last.grant;body.nativeResult=step[1];
 }
 report.elapsedMs=clock()-started;
 report.payloadBytes=attempts.reduce((sum,a)=>sum+a.payloadBytes,0);
 report.totalTokens=attempts.length&&attempts.every(a=>Number.isSafeInteger(a.input)&&Number.isSafeInteger(a.output))?
  attempts.reduce((sum,a)=>sum+a.input+a.output,0):null;
 return report;
}

if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
 try{
  const args=process.argv.slice(2);
  if(!args.length){
   for(const key of Object.keys(questions))for(const discover of [false,true])for(const menu of ["full","compact"]){
    const row=await trial({key,menu,discover});
    console.log(JSON.stringify(row));
    if(!row.verified)process.exitCode=1;
   }
  }else if(args.length===3&&args[0]==="--live"){
   const row=await trial({live:true,key:args[1],menu:args[2]});
   console.log(JSON.stringify(row));
   if(!row.verified)process.exitCode=1;
  }else throw Error();
 }catch{console.error("Trial blocked or incomplete. Check case, menu and free-only prerequisites.");process.exitCode=1}
}
