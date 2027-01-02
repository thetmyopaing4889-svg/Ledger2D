import test from 'node:test';
import assert from 'node:assert/strict';
import {cases,model,score,suiteHash} from './v9b-evaluate.mjs';
import {wire} from './delegation.mjs';
function examples(){
  const names=['baseline','omit','scope','fresh'];
  const inputs=['agents','customers','both'].flatMap(s=>names.map(n=>[n+'_'+s,wire('count','scope',s)]));
  const ia=wire('identity','role','agent');
  inputs.push(['agent_lookup',ia],['agent_profile',wire('profile','role','agent'),'agent_lookup'],
    ['customer_lookup',wire('identity','role','customer')],['parent_lookup',ia,'customer_lookup'],
    ['customer_profile',wire('profile','role','customer'),'parent_lookup']);
  const spec=inputs.map(([id,expected,requires],i)=>({id,expected,requires,prompt_sha256:String(i)}));
  const run={lab:'V9b',model_sha256:model,suite_sha256:suiteHash,backend:'CPU',mode:'stream_no_template',
    runtime:'LiteRT-LM 0.21.0',output_cap:128,complete:true,rows:17,decoded:17,skipped:0,engine_init_ms:10,sampled_max_pss_kib:120};
  return {spec,run,rows:spec.map(({id,expected,prompt_sha256},i)=>({id,raw:expected,prompt_sha256,run,
    finish:'unknown',transport:'done',frame:'complete',elapsed_ms:i+1,pss_kib:120}))};
}
test('wire success remains an unconfirmed synthetic observation',()=>{
  const {spec,rows}=examples(),r=score(spec,rows);
  assert.equal(r.nativeFinish,'unknown');
  assert.equal(r.liveAuthorized,false);
  assert.equal(r.warmP50Ms,9);
  assert.equal(r.providerTokens,null);
  assert.ok(r.customerChain&&r.agentChain&&r.counts.scope.matched===3);
});
test('a mismatched identity blocks all dependent steps',()=>{
  const {spec,rows,run}=examples();
  rows[14].raw=wire('identity','role','agent');
  assert.throws(()=>score(spec,rows));
  for(const i of [15,16])Object.assign(rows[i],{transport:'skipped',frame:'dependency',raw:''});
  run.decoded-=2;run.skipped+=2;
  const r=score(spec,rows);
  assert.equal(r.skipped,2);
  assert.ok(!r.customerChain&&r.agentChain);
});
test('no forged finish or altered inputs',()=>{
  assert.throws(()=>cases(Buffer.from('altered')));
  for(const edit of [{id:'other'},{finish:'stop'},{transport:'skipped'},{elapsed_ms:-1},{prompt_sha256:'bad'}]){
    const {spec,rows}=examples();
    Object.assign(rows[1],edit);
    assert.throws(()=>score(spec,rows));
  }
  const {spec,rows}=examples();
  rows[1].raw+=' extra';
  assert.equal(score(spec,rows).counts.omit.matched,2);
});
test('partial logs disclose interruption without crediting remaining work',()=>{
  const {spec,rows,run}=examples();
  run.complete=false;run.rows=2;
  Object.assign(rows[1],{transport:'timeout',frame:'discarded',raw:''});
  const r=score(spec,rows.slice(0,2));
  assert.ok(!r.complete&&!r.agentChain&&!r.customerChain);
  assert.equal(r.counts.omit.matched,0);
  assert.equal(r.warmP50Ms,null);
});

test('local counters detect both limits without claiming a native stop or cloud usage',()=>{
  const {spec,rows,run}=examples();
  assert.equal(score(spec,rows).localBudget,null);
  run.diagnostic_revision=2;
  assert.throws(()=>score(spec,rows));
  for(const row of rows)row.budget_status='unavailable';
  for(const [i,d,c,status] of [[0,25,1024,'below_limits'],[1,127,1024,'output_boundary'],
    [2,25,426,'context_boundary']]){
    Object.assign(rows[i],{local_prefill:400,local_decode:d,context_limit:c,budget_status:status});
  }
  const report=score(spec,rows);
  assert.deepEqual(report.localBudget,{below_limits:1,output_boundary:1,context_boundary:1,unavailable:14});
  assert.equal(report.nativeFinish,'unknown');
  assert.equal(report.providerTokens,null);
  assert.equal(report.liveAuthorized,false);
  rows[2].budget_status='below_limits';
  assert.throws(()=>score(spec,rows));
});
