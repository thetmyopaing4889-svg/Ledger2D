// Offline negative controls. Never pass a probe row to the task runner.
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {pathToFileURL} from 'node:url';
import assert from 'node:assert/strict';
import {cases,model,suiteHash,budgetEvidence} from './v9b-evaluate.mjs';
import {localInput,wire} from './delegation.mjs';

const sha=s=>createHash('sha256').update(s).digest('hex');
const expected=wire('identity','role','agent');
const ids=['reference','cap_one','cap_before','cap_at','cancel_first','context_pressure'];
const matches=s=>s===expected||s===expected+'<end_of_turn>';
export function referencePrompt(suite){
  const target=cases(suite).find(t=>t.id==='agent_lookup');
  const first=Buffer.from(suite.toString().split('\n')[1].split('\t')[1],'base64').toString();
  const sep='<start_of_turn>user\n';
  const prompt=first.split(sep)[0]+sep+JSON.stringify(localInput({task:'rates',role:'agent'},'identity'))+
    '<end_of_turn>\n<start_of_turn>model\n';
  assert.equal(sha(prompt),target.prompt_sha256);
  return prompt;
}
export function analyze(prompt,rows){
  assert.ok(prompt.length>0&&rows.length>0&&rows.length<=ids.length);
  const first=rows[0],report=[];
  const edge=first.local_decode>=3&&first.local_decode<128?first.local_decode:16;
  const cap=[128,1,edge-1,edge,128,128];
  for(const [i,r] of rows.entries()){
    assert.ok(r.lab==='V9b-finish-1'&&r.runtime==='LiteRT-LM 0.21.0'&&r.backend==='CPU'&&
      r.model_sha256===model&&r.suite_sha256===suiteHash&&r.finish==='unknown'&&
      Number.isSafeInteger(r.android_sdk)&&r.android_sdk>=26&&r.android_sdk===first.android_sdk);
    assert.ok(r.id===ids[i]&&r.output_cap===cap[i]);
    const copies=i!==5?1:Math.min(32,Math.max(1,Math.floor(65536/prompt.length)),
      first.local_prefill?2+Math.floor(first.context_limit/first.local_prefill):2);
    assert.ok(r.copies===copies&&r.prompt_sha256===sha(prompt.repeat(copies)));
    assert.ok(Number.isSafeInteger(r.elapsed_ms)&&r.elapsed_ms>=0&&typeof r.raw==='string'&&r.raw.length<=512);
    assert.ok(typeof r.cancel_requested==='boolean'&&(!r.cancel_requested||i===4));
    assert.ok(['done','error','timeout','missing','protocol_error','cancelled','exception'].includes(r.transport));
    if(['timeout','missing','protocol_error'].includes(r.transport)||i===0&&r.transport!=='done'||
       r.transport==='exception')assert.equal(i,rows.length-1);
    const discarded=r.cancel_requested||r.transport!=='done';
    if(discarded)assert.ok(r.raw===''&&r.frame==='discarded');
    else{
      assert.ok(['complete','invalid','incomplete','empty','overflow'].includes(r.frame));
      assert.equal(r.raw==='',r.frame==='empty'||r.frame==='overflow');
      if(matches(r.raw))assert.equal(r.frame,'complete');
    }
    const budget=budgetEvidence(r.budget_status===undefined?{...r,budget_status:'unavailable'}:r,r);
    if(!discarded)assert.ok(r.budget_status!==undefined);
    if(r.cancel_requested)assert.equal(budget,'unavailable');
    report.push({id:r.id,cap:r.output_cap,transport:r.transport,frame:r.frame,budget,
      matchesReference:!discarded&&matches(r.raw),cancelRequested:r.cancel_requested});
  }
  return {allRows:rows.length===ids.length,referenceMatched:report[0].matchesReference,
    doneWithoutReference:report.slice(1,4).filter(r=>r.transport==='done'&&!r.matchesReference).map(r=>r.id),
    matchNearLimit:report.slice(1,4).filter(r=>r.budget==='output_boundary'&&r.matchesReference).map(r=>r.id),
    cancellationObserved:report[4]?.cancelRequested===true&&report[4].transport==='cancelled',
    nativeFinish:'unknown',liveAuthorized:false,report};
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
  const prompt=referencePrompt(readFileSync(process.argv[2]));
  const data=readFileSync(process.argv[3],'utf8');
  assert.ok(data.length<50000);
  console.log(JSON.stringify(analyze(prompt,data.trimEnd().split('\n').map(x=>JSON.parse(x))),null,2));
}
