import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {analyze,referencePrompt} from './finish-probe.mjs';
import {suiteHash,model} from './v9b-evaluate.mjs';
import {wire} from './delegation.mjs';

const base='synthetic',raw=wire('identity','role','agent');
function fixture(){
  return ['reference','cap_one','cap_before','cap_at','cancel_first','context_pressure'].map((id,i)=>{
    const copies=i===5?4:1;
    const r={id,copies,prompt_sha256:createHash('sha256').update(base.repeat(copies)).digest('hex'),
      lab:'V9b-finish-1',model_sha256:model,suite_sha256:suiteHash,android_sdk:36,
      backend:'CPU',runtime:'LiteRT-LM 0.21.0',output_cap:[128,1,22,23,128,128][i],
      elapsed_ms:43,finish:'unknown',cancel_requested:i===4};
    if(i>=4)return {...r,raw:'',transport:i===4?'cancelled':'error',frame:'discarded'};
    return {...r,transport:'done',frame:i===1||i===2?'incomplete':'complete',
      raw:i===1||i===2?raw.slice(0,-24+i):raw,
      budget_status:i===0?'below_limits':'output_boundary',local_prefill:400,
      local_decode:[23,1,22,23][i],context_limit:1024};
  });
}
test('cap can end with an incomplete or a matching frame without proving a stop',()=>{
  const s=analyze(base,fixture());
  assert.ok(s.allRows&&s.referenceMatched&&s.cancellationObserved);
  assert.deepEqual(s.doneWithoutReference,['cap_one','cap_before']);
  assert.deepEqual(s.matchNearLimit,['cap_at']);
  assert.equal(s.nativeFinish,'unknown');
  assert.equal(s.liveAuthorized,false);
});
test('cancel and done race stays discarded and distinguishable from a confirmed cancellation',()=>{
  const rows=fixture();
  rows[4].transport='done';
  assert.equal(analyze(base,rows).cancellationObserved,false);
  rows[4].raw=raw;
  assert.throws(()=>analyze(base,rows));
});
test('no implied success on timeout or truncated diagnostic files',()=>{
  const rows=fixture().slice(0,2);
  rows[1]={...rows[1],transport:'timeout',raw:'',frame:'discarded'};
  const result=analyze(base,rows);
  assert.ok(!result.allRows&&!result.cancellationObserved&&!result.liveAuthorized);
  assert.deepEqual(result.doneWithoutReference,[]);
  assert.throws(()=>analyze(base,[...rows,fixture()[2]]));
});
test('probe order, identity, limits, budget classification and finish are independently checked',()=>{
  assert.throws(()=>referencePrompt(Buffer.from('wrong suite')));
  for(const [i,value] of [[2,{id:'reference'}],[3,{output_cap:128}],[3,{budget_status:'below_limits'}],
    [1,{cancel_requested:true}],[0,{finish:'stop'}],[3,{model_sha256:'other'}],[5,{copies:3}],
    [5,{prompt_sha256:'other'}],[0,{local_decode:-1}],[0,{android_sdk:0}],[2,{frame:'discarded'}]]){
    const rows=fixture();Object.assign(rows[i],value);assert.throws(()=>analyze(base,rows));
  }
});
test('no counter data uses fixed probes and never infers a limit or EOS',()=>{
  const rows=fixture().slice(0,5);
  for(const r of rows.slice(0,4)){
    r.budget_status='unavailable';
    for(const key of ['local_prefill','local_decode','context_limit'])delete r[key];
  }
  rows[2].output_cap=15;rows[3].output_cap=16;
  const result=analyze(base,rows);
  assert.deepEqual(result.matchNearLimit,[]);
  assert.equal(result.nativeFinish,'unknown');
  assert.equal(result.liveAuthorized,false);
});

test('V9b.3 pattern: the same complete identity appears at both boundaries and well below the cap',()=>{
  const rows=fixture();
  for(const [i,cap,decode] of [[0,128,19],[1,1,1],[2,18,18],[3,19,19]]){
    Object.assign(rows[i],{output_cap:cap,local_prefill:426,local_decode:decode,context_limit:4096,
      raw:i===1?'<start_function_call>':raw,frame:i===1?'incomplete':'complete'});
  }
  Object.assign(rows[5],{copies:11,prompt_sha256:createHash('sha256').update(base.repeat(11)).digest('hex')});
  const s=analyze(base,rows);
  assert.ok(s.allRows&&s.referenceMatched&&s.cancellationObserved);
  assert.deepEqual(s.doneWithoutReference,['cap_one']);
  assert.deepEqual(s.matchNearLimit,['cap_before','cap_at']);
  assert.equal(s.report[0].budget,'below_limits');
  assert.equal(s.report[5].transport,'error');
  assert.equal(s.report[5].budget,'unavailable');
  assert.equal(s.nativeFinish,'unknown');
  assert.equal(s.liveAuthorized,false);
});
