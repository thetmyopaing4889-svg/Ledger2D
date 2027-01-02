import test from 'node:test';
import assert from 'node:assert/strict';
import {rateTurn} from './rate-turn.mjs';
import {delegateTool} from './delegation.mjs';
import {jobs,scripted} from './delegation-fixtures.mjs';

const tool=delegateTool.function.name;
const data=x=>'data: '+JSON.stringify(x)+'\n\n';
const frame=(delta,finish_reason=null)=>data({choices:[{index:0,delta,finish_reason}]});
const usage=(prompt_tokens,completion_tokens,cached_tokens)=>data({choices:[],usage:{
  prompt_tokens,completion_tokens,prompt_tokens_details:{cached_tokens}}});
const call=(args,name=tool)=>({index:0,id:'one',type:'function',function:{name,arguments:args}});
function plan(key='customer'){
  const args=JSON.stringify(jobs[key]);
  return frame({tool_calls:[call(args.slice(0,11),tool.slice(0,5))]})+
    frame({tool_calls:[{index:0,function:{name:tool.slice(5),arguments:args.slice(11)}}]})+
    frame({},'tool_calls');
}
const done='data: [DONE]\n\n';
const answer=frame({content:'မမရဲ့ မူလကော်မရှင်နှုန်း 0%၊ 2026-12-26 မနက်ပွဲနှုန်း 15% ပါ။'})+frame({},'stop');
const agentAnswer=frame({content:'ရွှေချယ်ရီရဲ့ မူလပေါက်ကြေးနှုန်း 80၊ 2026-12-26 မနက်ပွဲနှုန်း 85 ပါ။'})+frame({},'stop');
const sse=text=>new Response(text,{headers:{'content-type':'text/event-stream'}});
function setup(options={}){
  const {key='customer',mode='firstLookup',dispatch=plan(key)+done,final=answer+done,...rest}=options;
  const calls=[];
  const run=()=>rateTurn({key,mode,preference:'groq',decide:mode==='nativeControl'?undefined:scripted(jobs[key]),
    transport:async payload=>{
      calls.push(payload);
      const result=calls.length===1?dispatch:final;
      return result instanceof Response?result:sse(result);
    },...rest});
  return {run,calls};
}
for(const key of ['customer','agent']){
  test('identical coherent Cloud transcript over all phone arms for '+key,async()=>{
    let baseline;
    for(const mode of ['nativeControl','firstLookup','eachStep']){
      const h=setup({mode,key,dispatch:plan(key)+usage(123,16,20)+done,final:(key==='agent'?agentAnswer:answer)+usage(149,25,21)+done});
      const r=await h.run(),n=key==='agent'?2:3;
      assert.equal(r.status,'answer_stream_complete');
      assert.equal(r.exactFixtureText,true);
      assert.deepEqual(r.usage,{input:272,output:41,total:313,cachedInput:41});
      assert.equal(r.localCalls,mode==='nativeControl'?0:mode==='firstLookup'?1:n);
      assert.equal(r.reads,n);
      assert.equal(h.calls.length,2);
      baseline??=h.calls;
      assert.deepEqual(h.calls,baseline);
      const [first,last]=h.calls;
      assert.deepEqual(first.tools,[delegateTool]);
      assert.equal(first.parallel_tool_calls,false);
      assert.equal(last.tools,undefined);
      assert.notEqual(last.messages[0].content,first.messages[0].content);
      assert.equal(last.messages.at(-1).role,'tool');
      assert.equal(last.messages.at(-1).tool_call_id,last.messages.at(-2).tool_calls[0].id);
      assert.deepEqual(JSON.parse(last.messages.at(-1).content),key==='agent'?
        {status:'ok',unit:'payout_rate',base:'80',draw:'85',when:'2026-12-26 မနက်ပွဲ'}:
        {status:'ok',unit:'commission_percent',base:'0%',draw:'15%',when:'2026-12-26 မနက်ပွဲ'});
      assert.ok(!JSON.stringify(r).includes(jobs.agent.name));
      assert.ok(h.calls.every(p=>p.stream_options.include_usage));
    }
  });
}
test('first usage retained on missing second usage or failed answer, no second read sequence',async()=>{
  for(const final of [answer+done,answer,frame({content:'partial'},'length')+done,new Response('',{status:429}),
    plan()+done]){
    const h=setup({dispatch:plan()+usage(20,4)+done,final});
    const r=await h.run();
    assert.equal(r.status,final===answer+done?'answer_stream_complete':'answer_failed');
    assert.equal(r.attempts[0].input,20);
    assert.equal(r.usage.total,null);
    assert.equal(r.usage.cachedInput,null);
    assert.equal(r.reads,3);
    assert.equal(h.calls.length,2);
  }
});
test('no phone work for bad proposals, contradictory or partial streams, wrong task or plain text',async()=>{
  const args=JSON.stringify(jobs.customer);
  for(const dispatch of [plan(),plan('agent')+done,answer+done,new Response('',{status:413}),
    frame({tool_calls:[call(args),call(args)]},'tool_calls')+done,
    frame({tool_calls:[call(args,'save')]},'tool_calls')+done,
    frame({tool_calls:[call('{"task":"save",'+args.slice(1))]},'tool_calls')+done,
    frame({content:'yes'})+plan()+done,frame({tool_calls:[call(args)]},'length')+done]){
    const h=setup({dispatch}),r=await h.run();
    assert.equal(r.localCalls+r.reads,0);
    assert.equal(h.calls.length,1);
    assert.equal(r.usage.total,null);
    assert.ok(['dispatch_failed','cloud_text_only','wrong_scope'].includes(r.status));
  }
});
test('unknown V9 finish cannot be upgraded or retried via the direct arm',async()=>{
  const h=setup({decide:()=>({...scripted(jobs.customer)(),finish:'unknown'})});
  const r=await h.run();
  assert.equal(r.status,'unconfirmed_finish');
  assert.equal(r.reads,0);
  assert.equal(h.calls.length,1);
});
test('failed binding conceals evidence and stops after the first pass',async()=>{
  for(const mutate of [(p,s)=>s.permitted=false,(p,s)=>s.cancelled=true,
    (p,s,i)=>{if(i===2)p.result.matches[0].name='other'},
    (p,s,i)=>{if(i===3)p.result.action.session='EVENING'}]){
    const h=setup({mutate}),r=await h.run();
    assert.equal(h.calls.length,1);
    assert.ok(['cancelled','denied','wrong_parent','invalid_evidence'].includes(r.status));
  }
});
test('late cancellation invalidates a complete Cloud response',async()=>{
  let state,n=0;
  const h=setup({mutate:(p,s)=>state=s,transport:async()=>{
    if(++n===1)return sse(plan()+done);
    state.cancelled=true;
    return sse(answer+done);
  }});
  assert.equal((await h.run()).status,'stale');
});
test('fixture keys, independent control selection and injected transport are mandatory',async()=>{
  for(const args of [{key:'other'},{mode:'other'},{mode:'nativeControl',decide:()=>{}},{transport:undefined}]){
    await assert.rejects(rateTurn({key:'agent',mode:'eachStep',transport:async()=>{},...args}),/invalid experiment/);
  }
});

test('a complete but wrong answer fails the separate reference check',async()=>{
  const r=await setup({key:'customer',final:agentAnswer+done}).run();
  assert.equal(r.status,'answer_stream_complete');
  assert.equal(r.exactFixtureText,false);
});

import {gemmaRecovery} from '../cherry-cloud-gateway/lite/provider-policy.mjs';
const quota=()=>{throw Object.assign(Error('fixture'),{code:3036})};
const cfUsage=(input,output)=>data({response:'',usage:{prompt_tokens:input,completion_tokens:output}});
for(const key of ['agent','customer']){
  for(const mode of ['nativeControl','firstLookup','eachStep']){
    test(key+' '+mode+' shares complete delegation and receipt across Gemma and Groq',async()=>{
      const transcripts=[];
      for(const preference of ['auto','groq']){
        const expected=preference==='auto'?'cloudflare':'groq';
        const calls=[];
        const h=setup({key,mode,preference,transport:async(payload,source)=>{
          calls.push(payload);
          assert.equal(source,expected);
          const text=calls.length===1?plan(key):key==='agent'?agentAnswer:answer;
          return sse(text+(source==='cloudflare'?cfUsage(18,7):usage(18,7,2))+done);
        }});
        const result=await h.run();
        assert.equal(result.exactFixtureText,true);
        assert.equal(result.usage.total,50);
        assert.equal(result.usage.cachedInput,preference==='auto'?null:4);
        assert.deepEqual(result.attempts.map(a=>a.provider),[expected,expected]);
        assert.equal(result.localCalls,mode==='nativeControl'?0:mode==='firstLookup'?1:key==='agent'?2:3);
        assert.equal(result.reads,key==='agent'?2:3);
        transcripts.push(calls.map(({messages,tools})=>({messages,tools})));
      }
      assert.deepEqual(transcripts[0],transcripts[1]);
    });
  }
}
for(const reject of ['dispatch','answer']){
  test('Gemma quota at '+reject+' hands the same stage to Groq once without repeating phone reads',async()=>{
    const trace=[];
    const h=setup({preference:'auto',transport:async(payload,source)=>{
      const stage=payload.tools?'dispatch':'answer';
      trace.push({source,stage,payload});
      if(source==='cloudflare'&&stage===reject)quota();
      return sse((stage==='dispatch'?plan():answer)+usage(8,4)+done);
    }});
    const r=await h.run();
    assert.equal(r.reads,3);
    assert.equal(r.localCalls,1);
    assert.equal(r.exactFixtureText,true);
    assert.equal(r.usage.total,null);
    const i=reject==='dispatch'?0:1;
    assert.equal(r.attempts[i].fallback,'quota_exhausted');
    assert.equal(trace.length,3);
    assert.deepEqual(trace.map(x=>x.source),i?['cloudflare','cloudflare','groq']:['cloudflare','groq','groq']);
    assert.deepEqual(trace[i].payload.messages,trace[i+1].payload.messages);
    assert.deepEqual(trace[i].payload.tools,trace[i+1].payload.tools);
    if(i)assert.equal(trace[i+1].payload.tools,undefined);
  });
}
test('cooldown ends between phone steps but only the next task goes back to Gemma',async()=>{
  let now=0;
  const recovery=gemmaRecovery(()=>now),trace=[];
  const run=()=>setup({preference:'auto',recovery,transport:async(p,source)=>{
    trace.push(source);
    if(trace.length===1)quota();
    if(trace.length===4)now=61000;
    return sse((p.tools?plan():answer)+done);
  }}).run();
  for(let i=0;i<3;i++)assert.equal((await run()).exactFixtureText,true);
  assert.deepEqual(trace,['cloudflare','groq','groq','groq','groq','cloudflare','cloudflare']);
});
test('double rejection, uncertain transport, interrupted stream and bad phone evidence never cause re-execution',async()=>{
  for(const failure of ['both','transport','interrupted','local']){
    const trace=[];
    const h=setup({preference:'auto',decide:()=>({...scripted(jobs.customer)(),finish:'unknown'}),
      transport:async(p,source)=>{
        trace.push(source);
        if(failure==='both'){
          if(source==='cloudflare')quota();
          return new Response('',{status:429});
        }
        if(failure==='transport')throw Error('unknown');
        return sse(plan()+(failure==='interrupted'?'':done));
      }});
    const r=await h.run();
    assert.equal(r.reads,0);
    assert.equal(r.status,failure==='local'?'unconfirmed_finish':'dispatch_failed');
    assert.deepEqual(trace,failure==='both'?['cloudflare','groq']:['cloudflare']);
  }
});
test('revoked permission during a quota rejection prevents another disclosure',async()=>{
  let state;
  const h=setup({preference:'auto',mutate:(_,s)=>state=s,transport:async p=>{
    if(p.tools)return sse(plan()+done);
    state.permitted=false;
    quota();
  }});
  const r=await h.run();
  assert.equal(r.attempts.length,2);
  assert.equal(r.reads,3);
  assert.equal(r.status,'answer_failed');
});

test('a complete agent proposal with no stop reason cannot release reads on either Cloud route',async()=>{
  for(const handoff of [false,true]){
    for(const [cap,decode] of [[128,19],[18,18],[19,19]]){
      const h=setup({key:'agent',preference:'auto',
        decide:()=>({...scripted(jobs.agent)(),finish:'unknown',transport:'done',frame:'complete',
          output_cap:cap,local_decode:decode,budget_status:cap===128?'below_limits':'output_boundary'}),
        transport:async(_,source)=>{
          if(handoff&&source==='cloudflare')quota();
          return sse(plan('agent')+done);
        }});
      const r=await h.run();
      assert.equal(r.status,'unconfirmed_finish');
      assert.equal(r.localCalls,1);
      assert.equal(r.reads,0);
      assert.deepEqual(r.attempts.map(a=>[a.provider,a.stage]),handoff?
        [['cloudflare','dispatch'],['groq','dispatch']]:[['cloudflare','dispatch']]);
    }
  }
});
