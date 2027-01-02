// Exercise the current Lite signed continuations using an in-process transport.
// No API keys or external requests. The final provider reply is scripted.
import assert from 'node:assert/strict';
import {pathToFileURL} from 'node:url';
import {providers} from '../cherry-cloud-gateway/gateway.mjs';
import {createLite} from '../cherry-cloud-gateway/lite/chat.mjs';
import {createSearch} from '../cherry-cloud-gateway/lite/search.mjs';
import {chunks,index} from '../cherry-cloud-gateway/lite/knowledge.generated.mjs';
import {jobs,fixture,questions} from './delegation-fixtures.mjs';
import {shadowCost} from './delegation-budget.mjs';

const fresh=()=>crypto.randomUUID().replaceAll('-','')+crypto.randomUUID().replaceAll('-','');
const bytes=obj=>Buffer.byteLength(JSON.stringify(obj));
const answer='မမရဲ့ မူလကော်မရှင်နှုန်း 0%၊ 2026-12-26 မနက်ပွဲအတွက် 15% ပါ။';
export async function customerBaseline(){
  const host=fixture(jobs.customer);
  const result=await host.run();
  assert.deepEqual(result,{status:'ok',unit:'commission_bps',base:0,draw:1500});
  const env={CHERRY_LITE_ENABLED:'true',DEV_GATEWAY_ENABLED:'true',FREE_ACCOUNTS_CONFIRMED:'true',
    CHERRY_FREE_ROUTES:'{"work":["groq"],"chat":["groq"]}',CHERRY_APP_SECRET:fresh(),
    CHERRY_NATIVE_GRANT_SECRET:fresh(),CHERRY_TOOL_GUIDE:'v1'};
  const body={version:55,requestId:crypto.randomUUID(),preference:'auto',deep:false,
    messages:[{role:'user',content:questions.customer}],readDays:['2026-12-27'],
    continuity:{active:'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',previous:null,memory:[],limit:6000}};
  const requests=[];
  const open=providers({GROQ_API_KEY:'offline-only'},async (_,init)=>{
    const i=requests.length,step=host.calls[i];
    assert.ok(i<=host.calls.length);
    const request=JSON.parse(init.body);
    requests.push(request);
    if(step)assert.ok(request.tools.some(t=>t.function.name===step.tool));
    const delta=step?{tool_calls:[{index:0,id:'call_'+i,type:'function',function:{
      name:step.tool,arguments:JSON.stringify(step.args)}}]}:{content:answer};
    const frame=(delta,finish_reason)=>'data: '+JSON.stringify({choices:[{index:0,delta,finish_reason}]})+'\n\n';
    return new Response(frame(delta,null)+frame({},step?'tool_calls':'stop')+'data: [DONE]\n\n',
      {headers:{'Content-Type':'text/event-stream'}});
  });
  const handle=createLite({env,search:createSearch(chunks,index),open});
  let accepted=0;
  for(let i=0;i<=host.calls.length;i++){
    const response=await handle(new Request('https://trial.invalid/v1/lite/chat',{method:'POST',
      headers:{Authorization:'Bearer '+env.CHERRY_APP_SECRET,'Content-Type':'application/json'},body:JSON.stringify(body)}));
    assert.equal(response.status,200);
    const events=(await response.text()).trim().split('\n\n').map(x=>JSON.parse(x.slice(6)));
    const last=events.at(-1),step=host.calls[i];
    if(i){
      const receipts=events.filter(e=>e.type==='native_result');
      assert.equal(receipts.length,1);
      assert.equal(receipts[0].scope,host.calls[i-1].result.scope);
      assert.equal(receipts[0].status,'ok');
      accepted++;
    }
    if(step){
      assert.equal(last.type,'native_read',last.code??last.type);
      assert.equal(last.scope,step.result.scope);
      assert.deepEqual(last.action,step.args);
      assert.ok(last.grant);
      body.grant=last.grant;
      body.nativeResult=step.result;
    }else{
      assert.equal(last.type,'finish',last.code??last.type);
      assert.equal(last.status,'complete');
      assert.equal(last.reason,'stop');
      assert.equal(events.filter(e=>e.type==='text_delta').map(e=>e.text).join(''),answer);
    }
  }
  assert.equal(requests.length,4);
  assert.equal(requests[0].messages.at(-1).content,questions.customer);
  assert.ok(requests.at(-1).messages.some(m=>m.content?.includes('"commissionBps":1500')));
  return {accepted,existingPasses:requests.map(bytes),existingTotal:requests.map(bytes).reduce((a,b)=>a+b,0),
    ...shadowCost(requests[0],jobs.customer,result)};
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href)
  console.log(JSON.stringify(await customerBaseline(),null,2));
