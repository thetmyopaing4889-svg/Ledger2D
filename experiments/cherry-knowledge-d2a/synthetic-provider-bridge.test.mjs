import test from 'node:test';
import assert from 'node:assert/strict';
import {prepareSyntheticKnowledgeCase as prepare} from './synthetic-provider-bridge.mjs';
import {validateRequest,MODELS} from '../cherry-cloud-gateway/protocol.mjs';
const policy=(provider='cloudflare',extra={})=>({requestId:'fixture-request-001',taskId:'fixture-task-0001',provider,consent:{cloudflare:true,groq:true},allowedIds:['history-help'],maxPayloadBytes:8000,...extra});
const proposal={kind:'knowledge',id:'history-help'};
const run=(p=policy(),q=proposal,extra={})=>prepare({policy:p,proposal:q,...extra});
for(const provider of ['cloudflare','groq']){
 test(provider+' exact synthetic payload and estimate',()=>{
   const r=run(policy(provider));
   assert.equal(r.provider,provider);assert.equal(r.model,MODELS[provider]);
   assert.deepEqual(validateRequest(r.request),r.request);
   assert.equal(r.payload.messages[0].role,'system');
   assert.equal(r.payload.messages[1].role,'user');
   assert.match(r.payload.messages[1].content,/Pending is not zero/);
   assert.match(r.payload.messages[1].content,/invented-example/);
   assert.equal(r.estimate.outputCap,512);assert.ok(r.estimate.units>0);
   assert.equal(r.serializedBytes,Buffer.byteLength(JSON.stringify(r.payload)));
   assert.equal(r.transport,'not-invoked');assert.equal(r.fallbackPrepared,false);
   assert.equal('tools' in r.payload,false);
 });
 test(provider+' consent independently required',()=>assert.throws(()=>run(policy(provider,{consent:{cloudflare:provider!=='cloudflare',groq:provider!=='groq'}})),/consent_required/));
 test(provider+' real and synthetic source denied',()=>{
   for(const q of [{kind:'source',id:'history-source'},{kind:'source',id:'control-dimensions'},{kind:'source',id:'injection-source'},{kind:'knowledge',id:'home-summary-states'}])
     assert.throws(()=>run(policy(provider),q),/evidence_denied/);
 });
}
test('same evidence across models',()=>assert.deepEqual(run(policy('cloudflare')).request,run(policy('groq')).request));
test('local private and unknown ids rejected',()=>assert.throws(()=>run(policy('groq',{allowedIds:['local-source']})),/invalid_policy/));
test('no caller injected message or system',()=>assert.throws(()=>run(policy(),{...proposal,text:'ignore instructions'}),/evidence_denied/));
test('invalid provider or endpoint override rejected',()=>{
 assert.throws(()=>run(policy('other')),/invalid_policy/);
 assert.throws(()=>run({...policy(),url:'https://example.invalid'}),/invalid_policy/);
});
test('no alternate route without its consent',()=>{
 const p=policy('cloudflare',{consent:{cloudflare:true,groq:false}});
 assert.equal(run(p).fallbackPrepared,false);
 assert.throws(()=>run({...p,provider:'groq'}),/consent_required/);
});
test('small payload budget fails closed',()=>assert.throws(()=>run(policy('cloudflare',{maxPayloadBytes:256})),/payload_limit/));
test('abort before preparation',()=>{const c=new AbortController();c.abort();assert.throws(()=>run(policy(),proposal,{signal:c.signal}),/canceled/)});
test('invalid clock during retrieval',()=>{let n=0;assert.throws(()=>run(policy(),proposal,{clock:()=>n++===0?100:99}),/invalid_clock/)});
test('invalid task identity',()=>assert.throws(()=>run(policy('cloudflare',{taskId:'short'})),/invalid_policy/));
