import {test} from 'node:test';
import assert from 'node:assert/strict';
import {phoneBridge} from './scoped-phone.mjs';
import {jobs,scripted,receipt} from './delegation-fixtures.mjs';
import {trial} from '../cherry-cloud-gateway/groq-trial.mjs';

const reply=args=>({finish:'tool_calls',calls:[{name:'execute_cherry_task',args}]});
const both=jobs.count;
function setup(scope,decide){
  const state={id:'test',revision:1,cancelled:false,permitted:true};
  const grant={...state,scope,expires:30},requests=[];
  const issue=phoneBridge({inspect:()=>state,now:()=>2,read:r=>{
    requests.push(r);
    return {...r,result:receipt(r)};
  },decide});
  return {requests,state,grant,issue,run:issue(grant)};
}
for(const scope of ['agents','customers','both']){
  test('use the exact Cloud count scope without model clarification: '+scope,async()=>{
    const job={task:'count',scope};
    let calls=0;
    const h=setup(job,()=>{calls++;throw Error()});
    const result=await h.run('test',reply(job));
    assert.deepEqual(result,receipt({tool:'read_directory_count',args:{scope}}));
    assert.equal(h.requests.length,1);
    assert.deepEqual(h.requests[0].args,{scope});
    assert.equal(calls,0);
    assert.deepEqual(await h.run('test',reply(job)),{status:'replayed'});
    assert.throws(()=>h.issue({...h.grant,scope:jobs.agent}));
  });
}
test('count requires exact scope, current grant and one clean proposal',async()=>{
  for(const input of [reply({task:'count'}),reply({...both,scope:'agents'}),reply({...both,grant:true}),
    reply(jobs.customer),{...reply(both),text:'done'},null,{...reply(both),finish:'length'}]){
    const h=setup(both);
    assert.notEqual((await h.run('test',input)).status,'ok');
    assert.equal(h.requests.length,0);
    assert.equal((await h.run('test',reply(both))).status,'replayed');
  }
  for(const bad of [{cancelled:true},{revision:2},{permitted:false}]){
    const h=setup(both);
    Object.assign(h.state,bad);
    assert.notEqual((await h.run('test',reply(both))).status,'ok');
    assert.equal(h.requests.length,0);
  }
});
test('no step can silently demote a rate request to native control',async()=>{
  for(const decide of [undefined,()=>({finish:'unknown'}),()=>{throw Error('error')}]){
    const h=setup(jobs.agent,decide);
    assert.notEqual((await h.run('test',reply(jobs.agent))).status,'ok');
    assert.equal(h.requests.length,0);
  }
});
test('scripted agent and customer proposals still govern each permitted step',async()=>{
  for(const job of [jobs.agent,jobs.customer]){
    const next=scripted(job);
    let calls=0;
    const h=setup(job,()=>{calls++;return next()});
    const result=await h.run('test',reply(job));
    assert.equal(result.status,'ok');
    assert.equal(calls,job.role==='agent'?2:3);
    assert.equal(calls,h.requests.length);
  }
});
test('original compact count trial retains single provider pass with signed continuation',async()=>{
  const report=await trial({key:'count',menu:'compact'});
  assert.equal(report.verified,true);
  assert.equal(report.receipts,1);
  assert.equal(report.attempts.length,1);
  assert.equal(report.totalTokens,null);
});
test('scope limits return fields even for nonempty directories',async()=>{
  for(const scope of ['agents','customers','both']){
    const job={task:'count',scope};
    const ctx={id:'one',permitted:true,revision:4,cancelled:false};
    const run=(extra=false)=>{
      const issue=phoneBridge({now:()=>1,inspect:()=>ctx,read:req=>({...req,result:{
        status:'ok',scope,...(scope==='customers'?{}:{agents:5}),...(scope==='agents'?{}:{customers:9}),
        ...(extra?{items:['private']}:{}),
      }})});
      return issue({...ctx,scope:job,expires:2})('one',reply(job));
    };
    const r=await run();
    assert.equal(r.status,'ok');
    assert.equal(r.agents,scope==='customers'?undefined:5);
    assert.equal(r.customers,scope==='agents'?undefined:9);
    assert.deepEqual(await run(true),{status:'invalid_evidence'});
  }
});
