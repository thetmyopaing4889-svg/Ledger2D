// Build-time only: derive additional local review assets from the immutable corpus.
import assert from 'node:assert/strict';
import {readFileSync,writeFileSync,mkdirSync,rmSync} from 'node:fs';
import {fileURLToPath} from 'node:url';
import {resolve,dirname} from 'node:path';
import {createHash} from 'node:crypto';
const here=dirname(fileURLToPath(import.meta.url)),repo=resolve(here,'../..');
const json=p=>JSON.parse(readFileSync(resolve(repo,p),'utf8'));
const hash=(algo,b)=>createHash(algo).update(b).digest('hex');
const blob=b=>hash('sha1',Buffer.concat([Buffer.from('blob '+b.length+'\0'),b]));
const pins=json('experiments/cherry-knowledge-android/curated-review-pins.json');
const indexBytes=readFileSync(resolve(repo,'experiments/cherry-knowledge-d2a/review-index.json'));
const anchor=json('experiments/cherry-knowledge-d2a/review-bundle-anchor.json');
assert.equal(blob(indexBytes),anchor.indexBlob);
const index=JSON.parse(indexBytes);
assert.equal(pins.build,anchor.build);
assert.equal(pins.product,anchor.productCommit);assert.equal(pins.knowledge,anchor.knowledgeCommit);
assert.equal(pins.entries.length,22);assert.equal(new Set(pins.entries.map(p=>p.id)).size,22);
const originals=new Set(["home-summary-states","theme-language","session-terms","control-dimensions","label-catalog-boundary","device-calendar"]);
const selected=new Set(["home-navigation","settings-defaults","history-update-states","history-initial-later","entry-draft-lifecycle","commission-provenance","statement-periods","statement-perspective","voucher-document-types","live-display-states","analysis-summary","research-boundary","feedback-evidence","better-data-tabs","better-data-engine-boundary","management-scope"]);
const result=[];
for(const p of pins.entries){
  const item=index.candidates.find(x=>x.id===p.id),a=anchor.entries.find(x=>x.id===p.id);
  assert.ok(item&&a);
  assert.deepEqual(p,{...item,bytes:a.bytes,sha256:a.sha256});
  if(originals.has(p.id))continue;
  assert.ok(selected.delete(p.id));
  assert.equal(p.kind,'knowledge');assert.equal(p.egress,'denied');assert.equal(p.runtime,'not-approved');
  assert.ok(/^docs\/cherry-knowledge-2205\/[a-z0-9-]+\.md$/.test(p.path));
  const body=readFileSync(resolve(repo,p.path));assert.equal(blob(body),p.blob);
  const text=body.toString('utf8').replace(/\n$/,'').split('\n').slice(p.startLine-1,p.endLine).join('\n');
  const b=Buffer.from(text,'utf8');assert.equal(b.length,p.bytes);assert.equal(hash('sha256',b),p.sha256);
  result.push({id:p.id,b});
}
assert.equal(selected.size,0);assert.equal(result.length,16);
const out=resolve(here,'library/build/generated/cherryKnowledgeAssets/d2a-curated');
rmSync(out,{recursive:true,force:true});mkdirSync(out,{recursive:true});
for(const x of result)writeFileSync(resolve(out,x.id+'.txt'),x.b);
console.log('LocalReviewGenerated bodies='+result.length+' bytes='+result.reduce((n,x)=>n+x.b.length,0)+' egress=denied');
