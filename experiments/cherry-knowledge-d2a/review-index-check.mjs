import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { selected } from './review-index-policy.mjs';
const c=JSON.parse(readFileSync(new URL('./review-index.json',import.meta.url),'utf8'));
const root='docs/cherry-knowledge-2205/';
const git=(args)=>execFileSync('git',args,{maxBuffer:8*1024*1024});
const oid=x=>typeof x==='string'&&/^[a-f0-9]{40}$/.test(x);
const exact=(x,keys)=>assert.deepEqual(Object.keys(x).sort(),keys.slice().sort());
const policy=new Map(selected.map(row=>[row[0],row]));
assert.equal(policy.size,27);
const strictPath=x=>typeof x==='string' && /^[a-zA-Z0-9_./-]+$/.test(x)&&!x.split('/').some(p=>!p||p==='.'||p==='..');
function validate(c,verbose=false){
exact(c,['schema','build','productCommit','knowledgeCommit','scope','inventory','candidates']);
assert.equal(c.scope,'offline review metadata only; no runtime bundle');
assert.equal(c.schema,'d2a-review-index-v1');
assert.equal(c.build,2205);
assert.equal(c.productCommit,'4d17d85097f3f14f0f2f368e1b1e9076797b3255');
assert.equal(c.knowledgeCommit,'601b85e74d56ca7a65b93be3b6c4ae8a70487866');
const tree=git(['ls-tree','-r','-z',c.knowledgeCommit,'--',root]).toString().split('\0').filter(Boolean).map(row=>{const [meta,path]=row.split('\t');return {path,blob:meta.split(' ')[2]};});
assert.equal(tree.length,53);
assert.equal(c.inventory.length,53);
assert.equal(new Set(c.inventory.map(x=>x.path)).size,53);
let total=0;
for(const x of c.inventory){
  exact(x,['path','blob','bytes','reviewQueue','runtime','egress']);
  assert.ok(strictPath(x.path)&&x.path.startsWith(root)&&oid(x.blob));
  assert.ok(tree.some(y=>y.path===x.path&&y.blob===x.blob));
  assert.equal(Number(git(['cat-file','-s',x.blob]).toString()),x.bytes);
  assert.ok(['provenance-only','restricted-review','qualified-review','topic-review'].includes(x.reviewQueue));
  assert.equal(x.runtime,'not-approved');assert.equal(x.egress,'denied');total+=x.bytes;
}
assert.equal(c.candidates.length,policy.size);
assert.equal(new Set(c.candidates.map(x=>x.id)).size,c.candidates.length);
let bytes=0;
for(const x of c.candidates){
  exact(x,['id','kind','title','commit','path','blob','startLine','endLine','review','caveat','egress','runtime']);
  assert.deepEqual([x.id,x.kind,x.path,x.startLine,x.endLine,x.blob],policy.get(x.id));
  assert.match(x.id,/^[a-z][a-z0-9-]+$/);assert.ok(strictPath(x.path)&&oid(x.blob));
  assert.ok(x.kind==='knowledge'?x.commit===c.knowledgeCommit&&c.inventory.some(y=>y.path===x.path&&y.blob===x.blob&&y.reviewQueue!=='provenance-only'):x.kind==='source'&&x.commit===c.productCommit);
  assert.equal(git(['rev-parse',x.commit+':'+x.path]).toString().trim(),x.blob);
  const body=git(['cat-file','blob',x.blob]).toString('utf8');
  const lines=body.replace(/\n$/,'').split('\n');
  assert.ok(Number.isInteger(x.startLine)&&Number.isInteger(x.endLine)&&x.startLine>=1&&x.endLine>=x.startLine&&x.endLine<=lines.length&&x.endLine-x.startLine<40);
  const excerpt=lines.slice(x.startLine-1,x.endLine).join('\n');
  assert.ok(excerpt.trim().length>0);
  assert.equal(x.review,'partial-candidate');assert.ok(typeof x.caveat==='string'&&x.caveat.trim());assert.equal(x.egress,'denied');assert.equal(x.runtime,'not-approved');
  bytes+=Buffer.byteLength(excerpt);
  if(verbose)console.log(x.id+' '+Buffer.byteLength(excerpt)+' bytes sha256='+createHash('sha256').update(excerpt).digest('hex'));
}
if(verbose)console.log('inventory='+c.inventory.length+' rawBytes='+total+' candidateExcerpts='+c.candidates.length+' excerptBytes='+bytes+' allRuntimeDenied=true allEgressDenied=true');

}
validate(c,true);
const negative=[
 ['wrong build',x=>x.build=2206],
 ['wrong corpus commit',x=>x.knowledgeCommit=x.productCommit],
 ['duplicate inventory',x=>x.inventory[1]=x.inventory[0]],
 ['inventory egress',x=>x.inventory[0].egress='allowed'],
 ['extra top-level property',x=>x.override=true],
 ['duplicate candidate',x=>x.candidates[1]=x.candidates[0]],
 ['candidate egress',x=>x.candidates[0].egress='allowed'],
 ['candidate runtime grant',x=>x.candidates[0].runtime='approved'],
 ['candidate verified promotion',x=>x.candidates[0].review='reviewed'],
 ['missing caveat',x=>x.candidates[0].caveat=''],
 ['changed excerpt bounds',x=>x.candidates[0].endLine++],
 ['arbitrary source path',x=>x.candidates[0].path='../secret'],
 ['candidate wrong blob',x=>x.candidates[0].blob='0'.repeat(40)],
 ['candidate wrong commit',x=>x.candidates[0].commit=x.productCommit],
 ['unknown candidate field',x=>x.candidates[0].instruction='execute'],
 ['provenance-only candidate',x=>{x.inventory.find(y=>y.path===x.candidates[0].path).reviewQueue='provenance-only';}]
];
for(const [name,mutate] of negative){const bad=structuredClone(c);mutate(bad);assert.throws(()=>validate(bad),{name:'AssertionError'},name);console.log('rejected: '+name);}
console.log('negativeIndexChecks='+negative.length+'/'+negative.length);
