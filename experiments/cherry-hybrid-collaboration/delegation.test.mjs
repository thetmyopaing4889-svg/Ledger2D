import test from 'node:test';
import assert from 'node:assert/strict';
import {pilot,inventory,validJob,wire,localInput} from './delegation.mjs';
import {fixture,jobs,scripted} from './delegation-fixtures.mjs';
import {indexPhone} from './delegation-replay.mjs';

const {agent,customer,count}=jobs;
test('V9b count prompts omit role only for scoped totals',()=>{
  const goals=new Set();
  for(const scope of ['agents','customers','both']){
    const input=localInput({task:'count',scope},'count');
    assert.deepEqual(input.evidence,{status:'none'});
    assert.ok(input.goal);
    goals.add(input.goal);
  }
  assert.equal(goals.size,3);
  for(const job of [agent,customer]){
    for(const stage of ['lookup','profile'])assert.equal(localInput(job,stage).evidence.role,job.role);
  }
  assert.equal(localInput(customer,'parent').evidence.role,'customer');
});
test('protocol 55 inventory remains discoverable, only three scoped readers in experiment',()=>{
  const all=inventory(), views=all.find(t=>t.views).views;
  assert.equal(new Set(all.map(t=>t.name)).size,24);
  assert.equal(new Set(views.map(v=>v.view)).size,45);
  assert.deepEqual(all.filter(t=>t.supported).map(t=>t.name),
    ['read_directory_count','read_directory_identity','read_dashboard_detail']);
  assert.equal(views.filter(v=>v.supported).length,2);
});
for(const [j,n,expected] of [
  [agent,2,{status:'ok',unit:'payout_rate',base:'80',draw:'85'}],
  [customer,3,{status:'ok',unit:'commission_bps',base:0,draw:1500}],
  [count,1,{scope:'both',status:'ok',agents:0,customers:0}],
  [{...count,scope:'agents'},1,{scope:'agents',status:'ok',agents:0}],
  [{...count,scope:'customers'},1,{scope:'customers',status:'ok',customers:0}]
])test('matched synthetic controls '+(j.role??j.scope),async()=>{
  const local=[], next=scripted(j);
  const assisted=fixture(j,input=>{local.push(input);return next()}), native=fixture(j);
  for(const host of [assisted,native])assert.deepEqual(await host.run(),expected);
  assert.equal(local.length,n);
  assert.equal(assisted.calls.length,n);
  assert.deepEqual(assisted.calls,native.calls);
  for(const i of local){
    assert.deepEqual(Object.keys(i),['evidence','goal']);
    for(const sensitive of [agent.name,customer.name,agent.date,agent.session,'agentId','customerId'])
      assert.ok(!JSON.stringify(i).includes(sensitive));
  }
});
for(const [key,field] of [['agent','payoutRate'],['customer','commissionBps']]){
  test(key+' preserves unavailable draw',async()=>{
    const host=fixture(jobs[key],scripted(jobs[key]),({result:r})=>{if(field in r) r[field]=null});
    const res=await host.run();
    assert.equal(res.status,'draw_unavailable');
    assert.equal(res.draw,null);
    assert.notEqual(res.base,null);
  });
}
test('no user intent parsing, invalid or excessive scope rejected',()=>{
  for(const j of [{...agent,id:'1'},{...agent,task:'save'},{...agent,date:'2026-02-29'},
    {...count,role:'agent'},{...count,scope:'any'},{...agent,session:'ALL'},
    {...customer,parent:''},{...customer,rate:'80'},{...agent,confirm:true},null,{}])
    assert.ok(!validJob(j));
});
for(const [reason,mutate,status,n] of [
  ['absent',p=>{p.result.matches=[];p.result.matchCount=0},'not_found',1],
  ['ambiguous',p=>{p.result.matches.push({id:'9',name:agent.name});p.result.matchCount=2},'needs_selection',1],
  ['wrong name',p=>p.result.matches[0].name='Other','invalid_evidence',1],
  ['action mismatch',p=>p.args.name='Other','invalid_evidence',1],
  ['receipt replay',p=>p.id='different','invalid_evidence',1],
  ['receipt stale',p=>p.revision--,'invalid_evidence',1],
  ['in-flight cancel',(_,s)=>s.cancelled=true,'cancelled',1],
  ['denied mid-read',(_,s)=>s.permitted=false,'denied',1],
  ['stale mid-read',(_,s)=>s.revision++,'stale',1],
  ['extra result field',p=>p.result.private='x','invalid_evidence',1],
  ['wrong draw',({result:r})=>{if(r.action)r.action.session='EVENING'},'invalid_evidence',2],
  ['wrong ID',({result:r})=>{if(r.action)r.action.agentId='9'},'invalid_evidence',2],
  ['wrong profile',({result:r})=>{if(r.action)r.agentName='Other'},'invalid_evidence',2],
  ['cancel last',(_,s,i)=>{if(i===2)s.cancelled=true},'cancelled',2],
  ['unavailable',p=>p.result={scope:p.result.scope,status:'unavailable'},'unavailable',1]
])test(reason,async()=>{
  const h=fixture(agent,scripted(agent),mutate);
  assert.deepEqual(await h.run(),{status});
  assert.equal(h.calls.length,n);
});
test('reject inconsistent parent and customer profile including invalid bps',async()=>{
  for(const mutate of [
    ({result:r})=>{if(r.kind==='customer')r.matches[0].agentName='Other'},
    ({result:r})=>{if(r.kind==='agent')r.matches[0].name='Other'},
    ({result:r})=>{if(r.action)r.commissionBps=10001},
    ({result:r})=>{if(r.action)r.customerName='Other'}
  ]){
    const h=fixture(customer,scripted(customer),mutate);
    assert.ok(['wrong_parent','invalid_evidence'].includes((await h.run()).status));
  }
});
test('wrong cloud scope, missing permission or cancellation makes no call',async()=>{
  for(const change of [h=>h.state.cancelled=true,h=>h.state.time=30,h=>h.state.permitted=false,
    h=>h.grant.id='other',h=>h.state.revision++,h=>h.state.id='other']){
    let called=false;
    const h=fixture(agent,()=>{called=true});
    change(h);
    assert.notEqual((await h.run()).status,'ok');
    assert.ok(!called && !h.calls.length);
  }
  const h=fixture(agent);
  assert.equal((await h.accept('turn1',{...agent,date:'2026-12-27'})).status,'wrong_scope');
  assert.equal(h.calls.length,0);
});
test('claim before awaiting and prevent grant re-registration',async()=>{
  const h=fixture(agent,scripted(agent));
  assert.throws(()=>h.open(h.grant));
  const statuses=await Promise.all(Array.from({length:20},()=>h.run().then(r=>r.status)));
  assert.equal(statuses.filter(s=>s==='ok').length,1);
  assert.equal(statuses.filter(s=>s==='replayed').length,19);
  assert.equal(h.calls.length,2);
});
test('no execution on wrong local function, field, prose or unknown finish',async()=>{
  for(const raw of [wire('identity','role','customer'),wire('profile','role','agent'),
    wire('preview','role','agent'),wire('identity','role','agent')+' extra','please save','']){
    const h=fixture(agent,()=>({raw,finish:'stop'}));
    assert.deepEqual(await h.run(),{status:'handback'});
    assert.equal(h.calls.length,0);
  }
  const h=fixture(agent,()=>({raw:wire('identity','role','agent'),finish:'unknown'}));
  assert.deepEqual(await h.run(),{status:'unconfirmed_finish'});
  assert.equal(h.calls.length,0);
});
test('local failure cannot trigger automatic read, retry, substitution or disclosure',async()=>{
  const h=fixture(agent,()=>{throw Error('internal detail')});
  assert.deepEqual(await h.run(),{status:'unavailable'});
  assert.equal(h.calls.length,0);
});
test('permission change while local model runs invalidates second step',async()=>{
  const next=scripted(agent);
  const h=fixture(agent,async()=>{if(h.calls.length)h.state.permitted=false;return next()});
  assert.deepEqual(await h.run(),{status:'denied'});
  assert.equal(h.calls.length,1);
});
test('refuse unpinned replay data',()=>assert.throws(()=>indexPhone(Buffer.from('bad'),Buffer.from('bad'))));

import {handoff,planning,answer} from './delegation-transport.mjs';
import {compare} from './delegation-bench.mjs';
test('model may not supply mixed, partial or parallel requests',async()=>{
  const call={name:'execute_cherry_task',args:agent};
  for(const r of [{calls:[call],finish:'length'},{calls:[call,call]},{calls:[]},
    {calls:[call],text:'done'},{calls:[{...call,name:'save'}]},{calls:[{...call,args:{...agent,confirm:true}}]}]){
    const h=fixture(agent);
    const out=await handoff(h.accept,'turn1',{finish:'tool_calls',...r});
    assert.notEqual(out.status,'ok');
    assert.equal(h.calls.length,0);
  }
});
test('matched byte comparison counts final pass and never assumes cache/token totals',async()=>{
  for(const r of Object.values((await compare()).tasks)){
    assert.equal(r.oneTaskLocal.requestBytes,r.oneTaskNative.requestBytes);
    assert.equal(r.oneTaskLocal.providerTokens,null);
    assert.equal(r.oneTaskLocal.cloudPasses,2);
    assert.equal(r.perStepCloud.cloudPasses,r.nativeReads+1);
    assert.equal(r.oneTaskLocal.scriptedLocalSteps,r.nativeReads);
  }
  assert.equal(planning('test').tools.length,1);
  assert.equal(answer('test',{}).tools,undefined);
});

import {budget} from './delegation-budget.mjs';
test('show break-even impact of adding a full answer pass to the existing gateway',async()=>{
  const {count,agent}=await budget();
  for(const r of [count,agent]){
    assert.equal(r.verifiedBaseline,true);
    assert.equal(r.providerTokens,null);
    assert.equal(r.dispatchPlusAnswer,r.dispatchOnly+r.answerPass);
    assert.equal(r.existingTotal,r.existingPasses.reduce((x,y)=>x+y));
  }
  assert.equal(count.existingPasses.length,1);
  assert.equal(agent.existingPasses.length,2);
  assert.ok(count.dispatchPlusAnswer>count.existingTotal);
  assert.ok(agent.dispatchPlusAnswer<agent.existingTotal);
});

test('missing local engine never implicitly enables native control',()=>{
  assert.throws(()=>pilot({}),/missing_or_conflicting_planner/);
  assert.throws(()=>pilot({decide:()=>{},nativeControl:true}),/missing_or_conflicting_planner/);
});
