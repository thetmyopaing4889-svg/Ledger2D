import test from 'node:test';
import assert from 'node:assert/strict';
import {rateTurn,percent} from './rate-turn.mjs';
import {replayRate} from './rate-trace.mjs';
import {jobs} from './delegation-fixtures.mjs';

// Reconstructed stream shapes. No account, provider ID, or device record.
const done='data: [DONE]\n\n';
function sse(delta,finish_reason) {
  return 'data: '+JSON.stringify({choices:[{index:0,delta,finish_reason}]})+'\n\n'+done;
}
function dispatch(args) {
  return sse({tool_calls:[{index:0,type:'function',id:'trial',function:{
    name:'execute_cherry_task',arguments:JSON.stringify(args)}}]},'tool_calls');
}
const capture=(body,stream)=>({body,stream,elapsedMs:42});

test('staged replay binds both requests and keeps missing usage unknown',async()=>{
  for(const key of ['customer','agent']){
    const first=await replayRate(key,[]);
    assert.equal(first.stage,'dispatch');
    const one=capture(first.pending,dispatch(jobs[key]));
    const second=await replayRate(key,[one]);
    assert.equal(second.stage,'answer');
    assert.equal(second.pending.tools,undefined);
    const two=capture(second.pending,sse({content:'OK'},'stop'));
    const result=await replayRate(key,[one,two]);
    assert.equal(result.report.status,'answer_stream_complete');
    assert.equal(result.report.localCalls,0);
    assert.equal(result.report.reads,key==='customer'?3:2);
    assert.equal(result.report.usage.total,null);
    assert.deepEqual(result.captureMs,[42,42]);
    await assert.rejects(replayRate(key,[one,{...two,body:first.pending}]));
    await assert.rejects(replayRate(key,[{...one,elapsedMs:-1}]));
    await assert.rejects(replayRate(key,[{...one,body:{...one.body,temperature:1}}]));
    await assert.rejects(replayRate(key,[one,two,two]));
  }
});
test('an extra count scope on a rate job never reaches the phone',async()=>{
  const {pending}=await replayRate('customer',[]);
  const extra=capture(pending,dispatch({...jobs.customer,scope:'customers'}));
  const {report}=await replayRate('customer',[extra]);
  assert.equal(report.status,'dispatch_failed');
  assert.equal(report.reads,0);
  assert.equal(report.localCalls,0);
  await assert.rejects(replayRate('customer',[extra,extra]));
});
test('truncated response cannot generate an answer request',async()=>{
  const {pending}=await replayRate('agent',[]);
  const row=capture(pending,dispatch(jobs.agent).slice(0,-done.length));
  const {report}=await replayRate('agent',[row]);
  assert.equal(report.reads,0);
  assert.equal(report.status,'dispatch_failed');
});
test('all integer commission values preserve exact hundredths of a percent',()=>{
  for(let n=0;n<=10000;n++){
    const actual=percent(n);
    assert.equal(actual,Number((n/100).toFixed(2))+'%');
  }
  for(const bad of [null,undefined,1.5,'1500',NaN,-1,10001])assert.throws(()=>percent(bad));
});
test('missing draw stays missing when the default is fractional',async()=>{
  const bodies=[];
  const report=await rateTurn({key:'customer',mode:'nativeControl',preference:'gemma',
    mutate(packet,state,n){
      if(n===3)Object.assign(packet.result,{profileBps:5,commissionBps:null});
    },
    transport:async body=>{
      bodies.push(body);
      return new Response(bodies.length===1?dispatch(jobs.customer):sse({content:'OK'},'stop'));
    }});
  assert.equal(report.status,'answer_stream_complete');
  assert.deepEqual(JSON.parse(bodies[1].messages.at(-1).content),{
    status:'draw_unavailable',unit:'commission_percent',base:'0.05%',draw:null,when:'2026-12-26 မနက်ပွဲ'
  });
});
