import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
const c=JSON.parse(readFileSync(new URL('./review-index.json',import.meta.url),'utf8'));
const root='docs/cherry-knowledge-2205/';
const git=(args)=>execFileSync('git',args,{maxBuffer:8*1024*1024});
const oid=x=>/^[a-f0-9]{40}$/.test(x);
const strictPath=x=>typeof x==='string' && /^[a-zA-Z0-9_./-]+$/.test(x)&&!x.split('/').some(p=>!p||p==='.'||p==='..');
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
  assert.ok(strictPath(x.path)&&x.path.startsWith(root)&&oid(x.blob));
  assert.ok(tree.some(y=>y.path===x.path&&y.blob===x.blob));
  assert.equal(Number(git(['cat-file','-s',x.blob]).toString()),x.bytes);
  assert.ok(['provenance-only','restricted-review','qualified-review','topic-review'].includes(x.reviewQueue));
  assert.equal(x.runtime,'not-approved');assert.equal(x.egress,'denied');total+=x.bytes;
}
const approvedPaths=new Set(['app/src/main/java/com/myanmar/ledger2d/core/design/LedgerControlDimensions.kt','app/src/main/java/com/myanmar/ledger2d/core/design/UiLabelCatalog.kt']);
assert.equal(c.candidates.length,9);
assert.equal(new Set(c.candidates.map(x=>x.id)).size,c.candidates.length);
let bytes=0;
for(const x of c.candidates){
  assert.match(x.id,/^[a-z][a-z0-9-]+$/);assert.ok(strictPath(x.path)&&oid(x.blob));
  assert.ok(x.kind==='knowledge'?x.commit===c.knowledgeCommit&&c.inventory.some(y=>y.path===x.path&&y.blob===x.blob):x.kind==='source'&&x.commit===c.productCommit&&approvedPaths.has(x.path));
  assert.equal(git(['rev-parse',x.commit+':'+x.path]).toString().trim(),x.blob);
  const body=git(['cat-file','blob',x.blob]).toString('utf8');
  const lines=body.replace(/\n$/,'').split('\n');
  assert.ok(Number.isInteger(x.startLine)&&Number.isInteger(x.endLine)&&x.startLine>=1&&x.endLine>=x.startLine&&x.endLine<=lines.length&&x.endLine-x.startLine<40);
  const excerpt=lines.slice(x.startLine-1,x.endLine).join('\n');
  assert.ok(excerpt.trim().length>0);
  assert.equal(x.review,'partial-candidate');assert.ok(x.caveat.trim());assert.equal(x.egress,'denied');assert.equal(x.runtime,'not-approved');
  bytes+=Buffer.byteLength(excerpt);
  console.log(x.id+' '+Buffer.byteLength(excerpt)+' bytes sha256='+createHash('sha256').update(excerpt).digest('hex'));
}
console.log('inventory='+c.inventory.length+' rawBytes='+total+' candidateExcerpts='+c.candidates.length+' excerptBytes='+bytes+' allRuntimeDenied=true allEgressDenied=true');
