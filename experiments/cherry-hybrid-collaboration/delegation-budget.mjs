// Estimate serialized request sizes with the *entire* existing Gateway context.
// Counterfactual only. Never send the shadow menu with the old tool guidance.
import {pathToFileURL} from 'node:url';
import assert from 'node:assert/strict';
import {trial} from '../cherry-cloud-gateway/groq-trial.mjs';
import {delegateTool} from './delegation.mjs';
import {fixture,jobs,questions} from './delegation-fixtures.mjs';
const bytes=x=>Buffer.byteLength(JSON.stringify(x));
export function shadowCost(first,job,result){
  const dispatch={...first,tools:[delegateTool]};
  const {tools,tool_choice,parallel_tool_calls,...reply}=dispatch;
  reply.messages=[...first.messages,
    {role:'assistant',content:null,tool_calls:[{id:'call_0',type:'function',
      function:{name:delegateTool.function.name,arguments:JSON.stringify(job)}}]},
    {role:'tool',tool_call_id:'call_0',content:JSON.stringify(result)}];
  return {dispatchOnly:bytes(dispatch),answerPass:bytes(reply),
    dispatchPlusAnswer:bytes(dispatch)+bytes(reply),providerTokens:null};
}
async function estimate(key,job){
  const host=fixture(job);
  const result=await host.run();
  assert.equal(result.status,'ok');
  const captured=[];
  const report=await trial({key,menu:'compact',live:false,transport:async (_,init)=>{
    const {tool,args}=host.calls[captured.length];
    captured.push(JSON.parse(init.body));
    const msg={index:0,id:'call_'+(host.calls.length-captured.length),type:'function',
      function:{name:tool,arguments:JSON.stringify(args)}};
    const frame=(delta,finish_reason)=>'data: '+JSON.stringify({choices:[{index:0,delta,finish_reason}]})+'\n\n';
    return new Response(frame({tool_calls:[msg]},null)+frame({},'tool_calls')+'data: [DONE]\n\n',
      {headers:{'Content-Type':'text/event-stream'}});
  }});
  assert.equal(report.verified,true);
  assert.equal(captured.length,host.calls.length);
  const first=captured[0];
  assert.equal(first.messages.at(-1).content,questions[job.role??'count']);
  assert.equal(captured.reduce((sum,r)=>sum+bytes(r),0),report.payloadBytes);
  return {verifiedBaseline:report.verified,existingPasses:captured.map(bytes),
    existingTotal:report.payloadBytes,...shadowCost(first,job,result)};
}
export async function budget(){
  return {count:await estimate('count',jobs.count),agent:await estimate('rates',jobs.agent)};
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href)
  console.log(JSON.stringify(await budget(),null,2));
