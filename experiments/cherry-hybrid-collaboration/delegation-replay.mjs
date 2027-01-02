// CLI takes a pinned V9a suite and a historical export. Never use an unconfirmed
// model output to authorize a read. Compare observations against scripted paths.
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {pathToFileURL} from 'node:url';
import assert from 'node:assert/strict';
import {fixture,jobs,scripted} from './delegation-fixtures.mjs';
const hash=data=>createHash('sha256').update(data).digest('hex');
const suiteId='1a085f3e9dcf57aedf015abdb8d543ba2c4cd45f03c06c69aa82ece80742fd5d';
const modelId='135dcebfa80bc63b5e8b8ca898b3f2549acfc6f8ad9caa1ad56885658af9ac11';
const logId='2342c285bb1372588452e3c56a53ec2b2660692c1cc574a5d4ec344ec5aea6d9';
export function indexPhone(suite,log){
  assert.equal(hash(suite),suiteId);
  assert.equal(hash(log),logId);
  const prompts=suite.toString().trimEnd().split('\n').slice(1);
  const rows=log.toString().trimEnd().split('\n').map(s=>JSON.parse(s));
  const indexed=new Map();
  let prefix;
  for(const [i,line] of prompts.entries()){
    const [id,data]=line.split('\t');
    const prompt=Buffer.from(data,'base64').toString();
    prefix??=prompt.slice(0,prompt.indexOf('<start_of_turn>user\n'))+'<start_of_turn>user\n';
    assert.ok(prompt.startsWith(prefix));
    const row=rows[i];
    assert.equal(row.id,id);
    assert.equal(row.run.model_sha256,modelId);
    assert.equal(row.run.suite_sha256,suiteId);
    indexed.set(hash(prompt),row);
  }
  assert.equal(indexed.size,40);
  return input=>{
    const row=indexed.get(hash(prefix+JSON.stringify(input)+'<end_of_turn>\n<start_of_turn>model\n'));
    assert.ok(row,'No exact phone input recorded');
    return row;
  };
}
export async function replay(lookup){
  const out={};
  for(const [key,j] of Object.entries({...jobs,agents:{task:'count',scope:'agents'},customers:{task:'count',scope:'customers'}})){
    const traces=[],next=scripted(j);
    // Reconstruct V9a wording only in this replay of the pinned recording.
    const recorded=input=>lookup(j.task==='count'
      ? {evidence:{role:'unknown',...input.evidence},goal:input.goal}
      : {...input,goal:'Check the current and selected-session rates for the named '+j.role+'.'});
    const shadow=fixture(j,input=>{
      const row=recorded(input), expected=next();
      traces.push({id:row.id,wireMatch:row.raw===expected.raw,finish:row.finish,elapsedMs:row.elapsed_ms});
      return expected; // Synthetic control only, never replace the recorded finish.
    });
    assert.equal((await shadow.run()).status,'ok');
    const strict=fixture(j,recorded);
    const status=(await strict.run()).status;
    out[key]={independentObservations:traces,strictStatus:status,strictReads:strict.calls.length};
  }
  return out;
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
  const lookup=indexPhone(readFileSync(process.argv[2]),readFileSync(process.argv[3]));
  console.log(JSON.stringify(await replay(lookup),null,2));
}
