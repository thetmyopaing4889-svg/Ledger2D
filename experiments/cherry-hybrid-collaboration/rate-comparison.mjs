// Offline fixtures only. No model, phone or provider is invoked by this script.
import assert from 'node:assert/strict';
import {pathToFileURL} from 'node:url';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {phoneBridge} from './scoped-phone.mjs';
import {jobs,receipt,fixture,questions,scripted} from './delegation-fixtures.mjs';
import {measure} from './delegation-transport.mjs';
import {delegateTool} from './delegation.mjs';
import {cases,score} from './v9b-evaluate.mjs';

export function cloudReply(args) {
  return {finish:'tool_calls',calls:[{name:delegateTool.function.name,args}]};
}

// Both modes receive the same parsed Cloud reply and independent test grant.
// Tests can alter the reply, recording or native receipt at any boundary.
export function arm(job,rateMode,decide,mutate=()=>{}) {
  const state={id:'turn1',revision:11,permitted:true,cancelled:false,time:1};
  const calls=[],inputs=[];
  const issue=phoneBridge({rateMode,now:()=>state.time,inspect:()=>state,
    decide:typeof decide==='function'?input=>{
      inputs.push(structuredClone(input));
      return decide(input);
    }:undefined,
    read:req=>{
      const packet=structuredClone({...req,result:receipt(req)});
      calls.push(packet);
      mutate(packet,state,calls.length);
      return packet;
    }});
  const grant={id:state.id,revision:state.revision,scope:job,expires:30};
  const accept=issue(grant);
  return {state,calls,inputs,grant,run:(reply=cloudReply(job))=>accept(state.id,reply)};
}

const chains={agent:['agent_lookup','agent_profile'],
  customer:['customer_lookup','parent_lookup','customer_profile']};
const hash=x=>createHash('sha256').update(x).digest('hex');

// Historical observations only. Require the exact files, all five prompt
// hashes and the complete rate chains. Never synthesize a stop for a phone row.
export function recording(suite,log) {
  const spec=cases(suite);
  assert.equal(hash(log),'fda078c54cd369d112a732a39d796075149bd677c70f7de09f5496eb6215a8c5');
  const rows=log.toString().trimEnd().split('\n').map(x=>JSON.parse(x));
  const report=score(spec,rows);
  assert.ok(report.complete&&report.agentChain&&report.customerChain);
  const byId=new Map(rows.map(row=>[row.id,row]));
  const sample=Buffer.from(suite.toString().split('\n')[1].split('\t')[1],'base64').toString();
  const prefix=sample.split('<start_of_turn>user\n')[0]+'<start_of_turn>user\n';
  return (id,input)=>{
    const row=byId.get(id);
    assert.equal(hash(prefix+JSON.stringify(input)+'<end_of_turn>\n<start_of_turn>model\n'),row.prompt_sha256);
    return row;
  };
}

export async function compareRates(lookup) {
  const tasks={};
  for(const [key,ids] of Object.entries(chains)){
    const job=jobs[key],direct=fixture(job);
    const expected=await direct.run();
    assert.equal(expected.status,'ok');
    const modes={};
    for(const mode of ['eachStep','firstLookup']){
      const control=arm(job,mode,scripted(job));
      const result=await control.run();
      assert.deepEqual(result,expected);
      assert.deepEqual(control.calls,direct.calls);
      assert.equal(control.inputs.length,mode==='eachStep'?ids.length:1);
      const observed={};
      if(lookup){
        const rows=control.inputs.map((input,i)=>lookup(ids[i],input));
        const strict=arm(job,mode,input=>lookup(ids[0],input));
        const {status}=await strict.run();
        assert.equal(status,'unconfirmed_finish');
        assert.equal(strict.calls.length,0);
        Object.assign(observed,{historicalStepMs:rows.map(r=>r.elapsed_ms),
          strictReplayStatus:status,strictReplayReads:strict.calls.length});
      }
      modes[mode]={scriptedDecisions:control.inputs.length,syntheticReads:control.calls.length,
        ...observed,cloud:measure(questions[key],result,control.calls,true)};
    }
    assert.deepEqual(modes.eachStep.cloud,modes.firstLookup.cloud);
    tasks[key]={...modes,nativeOnly:{scriptedDecisions:0,syntheticReads:direct.calls.length,
      cloud:measure(questions[key],expected,direct.calls,true)}};
  }
  return {offline:true,liveAuthorized:false,measuredEndToEndMs:null,tasks};
}

if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
  const files=process.argv.slice(2);
  assert.ok(files.length===0||files.length===2,'Supply both private files or neither');
  const lookup=files.length?recording(...files.map(x=>readFileSync(x))):undefined;
  console.log(JSON.stringify(await compareRates(lookup),null,2));
}
