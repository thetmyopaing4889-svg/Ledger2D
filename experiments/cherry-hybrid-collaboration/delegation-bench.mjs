import {pathToFileURL} from 'node:url';
import assert from 'node:assert/strict';
import {inventory,delegateTool} from './delegation.mjs';
import {handoff,measure} from './delegation-transport.mjs';
import {fixture,jobs,questions,scripted} from './delegation-fixtures.mjs';

export async function compare(){
  const tasks={};
  for(const [key,job] of Object.entries(jobs)){
    const reply={finish:'tool_calls',calls:[{name:delegateTool.function.name,args:structuredClone(job)}]};
    const native=fixture(job),hybrid=fixture(job,scripted(job));
    const result=await handoff(native.accept,'turn1',reply);
    const second=await handoff(hybrid.accept,'turn1',reply);
    assert.equal(result.status,'ok');
    assert.deepEqual(result,second);
    assert.deepEqual(native.calls,hybrid.calls);
    const query=questions[key];
    tasks[key]={
      nativeReads:native.calls.length,
      perStepCloud:measure(query,result,native.calls,false),
      oneTaskNative:measure(query,result,native.calls,true),
      oneTaskLocal:{...measure(query,second,hybrid.calls,true),scriptedLocalSteps:hybrid.calls.length}
    };
  }
  const all=inventory();
  return {mode:'offline scripted controls, no provider, no model, no Android execution',
    registryTools:all.length,registryViews:all.find(t=>t.views).views.length,tasks};
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href)console.log(JSON.stringify(await compare(),null,2));
