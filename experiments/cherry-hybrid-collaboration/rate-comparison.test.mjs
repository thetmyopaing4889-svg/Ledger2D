import test from 'node:test';
import assert from 'node:assert/strict';
import {arm,cloudReply,compareRates} from './rate-comparison.mjs';
import {jobs,scripted} from './delegation-fixtures.mjs';
import {wire} from './delegation.mjs';

const {agent,customer}=jobs;
const modes=['eachStep','firstLookup'];
test('one lookup preserves the exact native requests and final evidence in all three controls',async()=>{
  const {tasks,measuredEndToEndMs,liveAuthorized}=await compareRates();
  assert.equal(measuredEndToEndMs,null);
  assert.equal(liveAuthorized,false);
  for(const [key,n] of [['agent',2],['customer',3]]){
    const {eachStep,firstLookup,nativeOnly}=tasks[key];
    assert.deepEqual([eachStep.scriptedDecisions,firstLookup.scriptedDecisions,nativeOnly.scriptedDecisions],[n,1,0]);
    assert.equal(firstLookup.syntheticReads,n);
    assert.deepEqual(nativeOnly.cloud,firstLookup.cloud);
    assert.equal(firstLookup.cloud.providerTokens,null);
    assert.ok(!('historicalStepMs' in firstLookup));
  }
});
test('V9b unknown finish stays unconfirmed in both arms even for exact expected frames',async()=>{
  const {tasks}=await compareRates((id,input)=>{
    const role=id==='parent_lookup'?'agent':input.evidence.role;
    return {raw:wire(id.endsWith('_lookup')?'identity':'profile','role',role),
      transport:'done',frame:'complete',finish:'unknown',elapsed_ms:13};
  });
  for(const key of ['agent','customer'])for(const mode of modes){
    assert.equal(tasks[key][mode].strictReplayReads,0);
    assert.equal(tasks[key][mode].strictReplayStatus,'unconfirmed_finish');
  }
});
test('mode is fixed by the host and cannot enter a Cloud assignment',async()=>{
  assert.throws(()=>arm(agent,'typo',scripted(agent)),/invalid_rate_mode/);
  for(const args of [{...agent,rateMode:'firstLookup'},{...agent,session:'EVENING'},
    {...agent,date:'2026-12-25'},{...agent,task:'save'},customer]){
    const h=arm(agent,'firstLookup',scripted(agent));
    assert.deepEqual(await h.run(cloudReply(args)),{status:'wrong_scope'});
    assert.equal(h.inputs.length+h.calls.length,0);
    assert.deepEqual(await h.run(),{status:'replayed'});
  }
});
test('first lookup requires a complete matching proposal, never retries or falls back',async()=>{
  for(const decide of [undefined,()=>{throw Error('private')},()=>scripted(agent)(),
    ()=>({finish:'stop',raw:wire('profile','role','customer')}),
    ()=>({finish:'stop',raw:scripted(customer)().raw+' extra'}),
    ()=>({...scripted(customer)(),finish:'length'})]){
    const h=arm(customer,'firstLookup',decide);
    assert.ok(['handback','unavailable','unconfirmed_finish'].includes((await h.run()).status));
    assert.equal(h.calls.length,0);
    assert.ok(h.inputs.length<=1);
  }
});
test('cancellation during inference and concurrent reuse cannot trigger reads',async()=>{
  const h=arm(customer,'firstLookup',async()=>{
    h.state.cancelled=true;
    return scripted(customer)();
  });
  const results=await Promise.all([h.run(),h.run()]);
  assert.deepEqual(results,[{status:'cancelled'},{status:'replayed'}]);
  assert.equal(h.calls.length,0);
  assert.equal(h.inputs.length,1);
});
for(const job of [agent,customer]){
  const n=job===agent?2:3;
  for(let stage=1;stage<=n;stage++){
    test(job.role+' read '+stage+' rechecks grant and receipt in both modes',async()=>{
      for(const [edit,status] of [
        [(_,s)=>s.cancelled=true,'cancelled'],[(_,s)=>s.revision++,'stale'],
        [(_,s)=>s.time=30,'stale'],[(_,s)=>s.permitted=false,'denied'],
        [p=>p.id='other','invalid_evidence'],[p=>p.revision++,'invalid_evidence'],
        [p=>p.tool='wrong','invalid_evidence'],[p=>p.args.extra=true,'invalid_evidence'],
        [p=>p.result.private=true,'invalid_evidence'],
        [p=>p.result={scope:p.result.scope,status:'unavailable'},'unavailable']]){
        for(const mode of modes){
          const h=arm(job,mode,scripted(job),(p,s,i)=>{if(i===stage)edit(p,s)});
          assert.deepEqual(await h.run(),{status});
          assert.equal(h.calls.length,stage);
          assert.equal(h.inputs.length,mode==='firstLookup'?1:stage);
        }
      }
    });
  }
  test(job.role+' preserves missing draw and protects the exact draw and person',async()=>{
    const field=job===agent?'payoutRate':'commissionBps';
    for(const mode of modes){
      for(const edit of [r=>r.action.date='2026-12-27',r=>r.action.session='EVENING',
        r=>r.action.agentId='8',r=>r.agentName='wrong',
        ...(job===customer?[r=>r.action.customerId='13',r=>r.customerName='wrong',r=>r.commissionBps=10001]:[])]){
        const h=arm(job,mode,scripted(job),(p,s,i)=>{if(i===n)edit(p.result)});
        assert.deepEqual(await h.run(),{status:'invalid_evidence'});
      }
      const missing=arm(job,mode,scripted(job),(p,s,i)=>{if(i===n)p.result[field]=null});
      const result=await missing.run();
      assert.equal(result.status,'draw_unavailable');
      assert.equal(result.draw,null);
      assert.equal(result.base,job===agent?'80':0);
    }
  });
}
test('missing, duplicate, unrelated or mismatched identities prevent the profile read',async()=>{
  for(const [stage,edit,status] of [
    [1,r=>{r.matches=[];r.matchCount=0},'not_found'],
    [1,r=>{r.matches.push({...r.matches[0],id:'13'});r.matchCount=2},'needs_selection'],
    [1,r=>r.matches[0].agentName='other','wrong_parent'],
    [1,r=>r.matches[0].name='other','invalid_evidence'],
    [2,r=>r.matches[0].id='8','invalid_evidence'],
    [2,r=>r.matches[0].name='other','wrong_parent'],
    [2,r=>{r.matches=[];r.matchCount=0},'not_found']]){
    for(const mode of modes){
      const h=arm(customer,mode,scripted(customer),(p,s,i)=>{if(i===stage)edit(p.result)});
      assert.deepEqual(await h.run(),{status});
      assert.equal(h.calls.length,stage);
      assert.equal(h.inputs.length,mode==='firstLookup'?1:stage);
    }
  }
});

import {customerBaseline} from './rate-baseline.mjs';
test('signed customer commission baseline accepts three receipts before the scripted final answer',async()=>{
  const budget=await customerBaseline();
  assert.equal(budget.accepted,3);
  assert.equal(budget.existingPasses.length,4);
  assert.equal(budget.existingTotal,budget.existingPasses.reduce((sum,n)=>sum+n,0));
  assert.equal(budget.dispatchOnly+budget.answerPass,budget.dispatchPlusAnswer);
  assert.ok(budget.dispatchPlusAnswer<budget.existingTotal);
  assert.equal(budget.providerTokens,null);
});
