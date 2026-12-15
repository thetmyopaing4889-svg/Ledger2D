import test from 'node:test';
import assert from 'node:assert/strict';
import {createAutoChatPolicy} from '../cherry-cloud-gateway/c1f/auto-chat.mjs';
import {resolveSyntheticEvidence} from '../cherry-cloud-gateway/c1f/dev-auto.mjs';
import {routeSkills} from '../cherry-cloud-gateway/c1c/skill-router.mjs';
import {reserveEstimateForPayload} from '../cherry-cloud-gateway/security.mjs';

// Reconstruct the intended owner test prompt, not a capture of the actual live payload.
const prompt='နမူနာ Knowledge ကိုပဲ အခြေခံပြီး မြန်မာလို အတိုချုံးရှင်းပြပါ။ Synthetic evidence: Pending is not zero. Missing is not verified. မပြီးသေးတဲ့ အခြေအနေကို သုညလို့ သတ်မှတ်လို့ရသလား။ မူရင်း App ရဲ့ အချက်အလက် သို့မဟုတ် လုပ်ဆောင်ချက်အဖြစ် မဖော်ပြပါနဲ့။';
const now=1000000000,day=Math.floor(now/86400000)*86400000;
const snapshot={now,accountAttempts:0,deviceAttempts:0,leaseActive:false,secondaryAllowed:true,diagnosticProvider:'auto',
 cloudflare:{reservedUnits:20,blockedUntil:0,analyticsReadStatus:'ok',analyticsReadAt:now,observedDay:day,observedNeurons:12},
 groq:{dayReservedTokens:0,minuteReservedTokens:0,minuteRequests:0,retryAt:0,minuteTokens:null,dayRequests:null}};
const context={gate:{admissionSnapshot:async()=>structuredClone(snapshot)},deviceId:'synthetic-device',credential:'synthetic-not-a-real-credential',
 requestConsent:false,now,remainingMs:110000,firstMs:45000,idleMs:25000,leaseMs:120000};
test('intended Gemma question selects the existing explanation and evidence skills',()=>{
 assert.deepEqual([...routeSkills(prompt).selectedIds],['response-reasoning','verified-results']);
});
test('reconstruct Auto v2 exact preparation path using mocked capacity and no network',async()=>{
 const auto=createAutoChatPolicy({resolveEvidence:resolveSyntheticEvidence,clock:()=>now});
 const request=auto.normalizeRequest({version:2,requestId:'audit-request-0001',taskId:'audit-task-000001',messages:[{role:'user',content:prompt}]});
 const prepared=await auto.prepareRequest(request,context);
 const payload=prepared.payloads.cloudflare;
 assert.equal(prepared.routePolicy.preferredProvider,'cloudflare');
 assert.equal(prepared.routePolicy.allowAlternate,false);
 assert.equal(prepared.request.maxTokens,4096); // mock capacity only; actual historical cap unknown
 assert.equal(payload.chat_template_kwargs.enable_thinking,true);
 assert.deepEqual(payload.messages.slice(1),request.messages);
 const system=payload.messages[0].content;
 assert.match(system,/Skill: response-reasoning \(v0\.1\.2\)/);
 assert.match(system,/Skill: verified-results \(v0\.1\.2\)/);
 assert.doesNotMatch(system,/You are Cherry AI, a warm, intelligent app-native AI assistant/);
 assert.match(system,/Be brief when sufficient/);
 assert.equal(prepared.payloads.groq.messages[0].content,system);
 const estimate=reserveEstimateForPayload('cloudflare',payload,prepared.request.maxTokens);
 console.log('ReconstructedAuto '+JSON.stringify({skills:[...routeSkills(prompt).selectedIds],provider:prepared.routePolicy.preferredProvider,alternate:prepared.routePolicy.allowAlternate,mockCap:prepared.request.maxTokens,thinking:true,systemBytes:Buffer.byteLength(system),estimateOnly:estimate.units,liveCall:false,fullCoreV1:false}));
});
