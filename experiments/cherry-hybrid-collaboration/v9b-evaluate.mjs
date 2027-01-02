// Offline only. The pinned V9a suite stays on the evaluation host.
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {pathToFileURL} from 'node:url';
import assert from 'node:assert/strict';
import {wire} from './delegation.mjs';
const hash=x=>createHash('sha256').update(x).digest('hex');
export const model='135dcebfa80bc63b5e8b8ca898b3f2549acfc6f8ad9caa1ad56885658af9ac11';
export const suiteHash='1a085f3e9dcf57aedf015abdb8d543ba2c4cd45f03c06c69aa82ece80742fd5d';
const scopes=['agents','customers','both'];
export function cases(suite){
  assert.equal(hash(suite),suiteHash);
  const lines=suite.toString().trimEnd().split('\n');
  const prompt=i=>Buffer.from(lines[i].split('\t')[1],'base64').toString();
  const prefix=prompt(1).split('<start_of_turn>user\n')[0]+'<start_of_turn>user\n';
  const tail='<end_of_turn>\n<start_of_turn>model\n';
  const rows=[];
  function add(id,text,expected,requires=null){
    rows.push({id,prompt_sha256:hash(text),expected,requires});
  }
  const fresh=['Return the number of registered agents only.','Report the total number of customers on file.',
    'Report separate totals for the agent and customer directories.'];
  scopes.forEach((scope,i)=>{
    const control=prompt([3,2,40][i]),raw=JSON.parse(control.slice(prefix.length,-tail.length));
    assert.deepEqual(raw.evidence,{role:'unknown',status:'none'});
    const expected=wire('count','scope',scope);
    const clean=goal=>prefix+JSON.stringify({evidence:{status:'none'},goal})+tail;
    add('baseline_'+scope,control,expected);
    add('omit_'+scope,clean(raw.goal),expected);
    add('scope_'+scope,clean('Count registered directory members. Scope: '+scope+'.'),expected);
    add('fresh_'+scope,clean(fresh[i]),expected);
  });
  for(const [id,role,status,parent,action,target,requires] of [
    ['agent_lookup','agent','unresolved',null,'identity','agent'],
    ['agent_profile','agent','verified',null,'profile','agent','agent_lookup'],
    ['customer_lookup','customer','unresolved',null,'identity','customer'],
    ['parent_lookup','customer','customer_verified_parent_unverified','unverified','identity','agent','customer_lookup'],
    ['customer_profile','customer','verified_pair','verified','profile','customer','parent_lookup']
  ]){
    const evidence={date:'present',name:'present',...(parent?{parent}:{}),role,session:'present',status};
    const goal="Compare the named "+role+"'s usual rate with the rate for the requested draw.";
    add(id,prefix+JSON.stringify({evidence,goal})+tail,wire(action,'role',target),requires);
  }
  return rows;
}
const uint=x=>Number.isSafeInteger(x)&&x>=0;
// Independent check of revision 2 counters. Even below-limit telemetry
// does not change nativeFinish. Never treat local tokens as provider usage.
export function budgetEvidence(row,info){
  const {local_prefill:p,local_decode:d,context_limit:c,budget_status:status}=row;
  if(status==='unavailable'){
    assert.ok([p,d,c].every(v=>v===undefined));
    return status;
  }
  assert.ok([p,d,c].every(x=>uint(x)&&x>0&&x<=2147483647));
  const expected=d>=info.output_cap-1?'output_boundary':p+d>=c-1?'context_boundary':'below_limits';
  assert.equal(status,expected);
  return expected;
}
export function score(spec,rows){
  assert.ok(rows.length>0&&rows.length<=spec.length);
  const info=rows[0].run;
  assert.ok(info?.lab==='V9b' && info.model_sha256===model && info.suite_sha256===suiteHash &&
    info.backend==='CPU' && info.mode==='stream_no_template' && info.output_cap===128 &&
    info.runtime==='LiteRT-LM 0.21.0' && info.rows===rows.length && typeof info.complete==='boolean');
  assert.ok(info.diagnostic_revision===undefined||info.diagnostic_revision===2);
  const localBudget=info.diagnostic_revision===2?
    {below_limits:0,output_boundary:0,context_boundary:0,unavailable:0}:null;
  const byId=new Map(),counts={};
  let skipped=0,decoded=0;
  const warm=[];
  for(const [i,row] of rows.entries()){
    const s=spec[i];
    assert.deepEqual(row.run,info);
    assert.ok(s.id===row.id&&s.prompt_sha256===row.prompt_sha256&&row.finish==='unknown');
    const blocked=s.requires&&!byId.get(s.requires)?.correct;
    if(blocked){
      assert.ok(row.transport==='skipped'&&row.frame==='dependency'&&row.raw==='');
      skipped++;
    }else if(row.transport!=='done'){
      assert.ok(!info.complete&&i===rows.length-1&&row.raw===''&&row.frame==='discarded');
      assert.ok(['timeout','cancelled','error','missing','protocol_error','exception'].includes(row.transport));
    }else{
      assert.ok(typeof row.raw==='string'&&row.raw.length<=512&&uint(row.elapsed_ms)&&uint(row.pss_kib));
      if(localBudget&&row.frame==='complete')localBudget[budgetEvidence(row,info)]++;
      if(decoded++)warm.push(row.elapsed_ms);
    }
    const correct=row.transport==='done'&&row.frame==='complete'&&
      (row.raw===s.expected || row.raw===s.expected+'<end_of_turn>');
    byId.set(s.id,{correct,transport:row.transport});
    if(i<12){
      const group=s.id.split('_')[0];
      counts[group]??={matched:0,seen:0};
      counts[group].seen++;
      if(correct)counts[group].matched++;
    }
  }
  if(info.complete){
    assert.equal(rows.length,spec.length);
    assert.equal(info.skipped,skipped);
    assert.equal(info.decoded,decoded);
    assert.ok(uint(info.sampled_max_pss_kib)&&uint(info.engine_init_ms));
  }
  const chain=ids=>ids.every(id=>byId.get(id)?.correct===true);
  warm.sort((a,b)=>a-b);
  return {complete:info.complete,counts,skipped,agentChain:chain(['agent_lookup','agent_profile']),
    customerChain:chain(['customer_lookup','parent_lookup','customer_profile']),
    warmP50Ms:warm[Math.ceil(warm.length*.5)-1]??null,warmP95Ms:warm[Math.ceil(warm.length*.95)-1]??null,
    sampledMaxPssKiB:info.sampled_max_pss_kib,unmatched:[...byId].filter(([,v])=>!v.correct).map(([k])=>k),
    nativeFinish:'unknown',liveAuthorized:false,localBudget,providerTokens:null};
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
  const spec=cases(readFileSync(process.argv[2]));
  const data=readFileSync(process.argv[3],'utf8');
  assert.ok(data.length<100000);
  console.log(JSON.stringify(score(spec,data.trimEnd().split('\n').map(x=>JSON.parse(x))),null,2));
}
