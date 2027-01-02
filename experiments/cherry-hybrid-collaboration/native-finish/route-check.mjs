// Test-only process. Model proposals, read responses and provider streams are synthetic.
// Each decision passes through a real host JNI call and the Java stream/shape checks.
import {spawn} from 'node:child_process';
import {createInterface} from 'node:readline';
import {once} from 'node:events';
import assert from 'node:assert/strict';
import {rateTurn} from '../rate-turn.mjs';
import {jobs,scripted} from '../delegation-fixtures.mjs';
import {delegateTool} from '../delegation.mjs';

const [command,...args]=process.argv.slice(2);
assert.equal(command,'java');
const child=spawn(command,args,{stdio:['pipe','pipe','inherit']});
const exited=once(child,'exit');
const lines=createInterface({input:child.stdout})[Symbol.asyncIterator]();
const sse=(delta,finish_reason)=>new Response(
  'data: '+JSON.stringify({choices:[{index:0,delta,finish_reason}]})+'\n\ndata: [DONE]\n\n',
  {headers:{'content-type':'text/event-stream'}});
let tests=0;
try{
  for(const key of ['agent','customer'])
  for(const mode of ['firstLookup','eachStep'])
  for(const reject of ['none','dispatch','answer'])
  for(const signal of [1,106,50,-2,92,201,202,203,204,205]){
    const job=jobs[key],next=scripted(job),reads=[],trace=[],answers=[];
    const r=await rateTurn({key,mode,preference:'auto',
      mutate(packet){reads.push([packet.tool,packet.args])},
      async decide(){
        const candidate=next().raw;
        child.stdin.write(signal+'\t'+candidate+'\n');
        const {value,done}=await lines.next();
        assert.equal(done,false);
        if(value==='blocked')return {finish:'unknown',raw:''};
        assert.equal(value,candidate);
        return {finish:'stop',raw:value};
      },
      async transport(body,provider){
        const stage=body.tools?'dispatch':'answer';
        trace.push(provider+'/'+stage);
        if(stage==='answer')answers.push(body.messages);
        if(provider==='cloudflare'&&stage===reject)
          throw Object.assign(Error('synthetic quota'),{code:3036});
        return stage==='dispatch'?sse({tool_calls:[{id:'test',index:0,type:'function',
          function:{name:delegateTool.function.name,arguments:JSON.stringify(job)}}]},'tool_calls'):
          sse({content:'စမ်းသပ်ချက်'},'stop');
      }});
    const expected=['cloudflare/dispatch'];
    if(reject==='dispatch')expected.push('groq/dispatch');
    if([1,106,50].includes(signal)){
      const n=key==='agent'?2:3;
      assert.equal(r.status,'answer_stream_complete');
      assert.equal(r.localCalls,mode==='eachStep'?n:1);
      assert.equal(r.reads,n);
      assert.equal(new Set(reads.map(x=>JSON.stringify(x))).size,n);
      if(reject!=='dispatch')expected.push('cloudflare/answer');
      if(reject!=='none')expected.push('groq/answer');
      if(reject==='answer')assert.deepEqual(answers[0],answers[1]);
    }else{
      assert.equal(r.status,'unconfirmed_finish');
      assert.equal(r.reads,0);
      assert.equal(r.localCalls,1);
    }
    assert.equal(r.usage.total,null);
    assert.deepEqual(trace,expected);
    tests++;
  }
}finally{
  child.stdin.end();
  assert.deepEqual(await exited,[0,null]);
}
console.log('PASS '+tests+' host JNI/Cloud fixture combinations, no duplicate read or fail-open');
