import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {execFileSync} from 'node:child_process';
import {gzipSync,gunzipSync} from 'node:zlib';
import {createReviewVerifier,gitBlob,sha256} from './review-bundle-verify.mjs';
const anchor=JSON.parse(readFileSync(new URL('./review-bundle-anchor.json',import.meta.url),'utf8'));
const git=args=>execFileSync('git',args,{maxBuffer:8*1024*1024});
const indexBytes=git(['show',anchor.indexCommit+':experiments/cherry-knowledge-d2a/review-index.json']);
assert.equal(gitBlob(indexBytes),anchor.indexBlob);
// Ensure the working index was not silently replaced after the earlier review.
assert.ok(indexBytes.equals(readFileSync(new URL('./review-index.json',import.meta.url))));
const verifier=createReviewVerifier(anchor,indexBytes);
const entries=verifier.metadata().map(meta=>{
  assert.equal(git(['rev-parse',meta.commit+':'+meta.path]).toString().trim(),meta.blob);
  const body=git(['cat-file','blob',meta.blob]);assert.equal(gitBlob(body),meta.blob);
  const lines=body.toString('utf8').replace(/\n$/,'').split('\n');
  const text=lines.slice(meta.startLine-1,meta.endLine).join('\n');
  return {meta,text,sha256:sha256(Buffer.from(text,'utf8'))};
});
const bundle={identity:verifier.identity(),entries};
const encode=x=>Buffer.from(JSON.stringify(x),'utf8');
const b=encode(bundle),result=verifier.verify(b);
const gz=gzipSync(b,{level:9});assert.ok(gunzipSync(gz,{maxOutputLength:128000}).equals(b));
assert.deepEqual(verifier.verify(gunzipSync(gz,{maxOutputLength:128000})),result);
const rebuild=encode({identity:verifier.identity(),entries:verifier.metadata().map((meta,i)=>({meta,text:entries[i].text,sha256:entries[i].sha256}))});
assert.ok(rebuild.equals(b));
const negative=[
 ['wrong build',x=>x.identity.build++],
 ['wrong product commit',x=>x.identity.productCommit='0'.repeat(40)],
 ['wrong knowledge commit',x=>x.identity.knowledgeCommit=x.identity.productCommit],
 ['wrong index anchor',x=>x.identity.indexBlob='0'.repeat(40)],
 ['runtime promotion',x=>x.identity.runtime='approved'],
 ['egress promotion',x=>x.identity.egress='allowed'],
 ['missing entry',x=>x.entries.pop()],
 ['duplicate entry',x=>x.entries[1]=x.entries[0]],
 ['reordered entries',x=>x.entries.reverse()],
 ['content modified',x=>x.entries[0].text+='x'],
 ['content modified with new hash',x=>{x.entries[0].text=x.entries[0].text.replace(/./,'X');x.entries[0].sha256=sha256(Buffer.from(x.entries[0].text));}],
 ['changed source bounds',x=>x.entries[0].meta.endLine++],
 ['changed caveat',x=>x.entries[0].meta.caveat='none'],
 ['changed title',x=>x.entries[0].meta.title='other'],
 ['source path change',x=>x.entries[0].meta.path='../secret'],
 ['entry egress promotion',x=>x.entries[0].meta.egress='allowed'],
 ['extra execution field',x=>x.entries[0].execute=true],
 ['changed entry hash',x=>x.entries[0].sha256='0'.repeat(64)]
];
for(const [name,mutate] of negative){const bad=structuredClone(bundle);mutate(bad);assert.throws(()=>verifier.verify(encode(bad)),{name:'AssertionError'},name);console.log('rejected: '+name);}
assert.throws(()=>verifier.verify(Buffer.alloc(128001)),{name:'AssertionError'});
assert.throws(()=>verifier.verify(Buffer.from(b.toString().replace('"identity":','"identity":null,"identity":'))),{name:'AssertionError'});
const wrongIndex=Buffer.concat([indexBytes,Buffer.from(' ')]);assert.throws(()=>createReviewVerifier(anchor,wrongIndex),{name:'AssertionError'});
// Tampering anchor's expected excerpt digest must not validate the unchanged bundle.
const changedAnchor=structuredClone(anchor);changedAnchor.entries[0].sha256='0'.repeat(64);
assert.throws(()=>createReviewVerifier(changedAnchor,indexBytes).verify(b),{name:'AssertionError'});
console.log('offlineReviewBundle='+JSON.stringify({...result,gzipBytes:gz.length,reproducible:true,negativeChecks:negative.length+4}));
