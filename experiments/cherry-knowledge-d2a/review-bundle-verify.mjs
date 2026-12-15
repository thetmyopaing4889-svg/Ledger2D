import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
export const sha256=b=>createHash('sha256').update(b).digest('hex');
export const gitBlob=b=>createHash('sha1').update('blob '+b.length+'\0').update(b).digest('hex');
const MAX=128000;
const exact=(v,keys)=>assert.deepEqual(Object.keys(v).sort(),keys.slice().sort());
export function createReviewVerifier(anchor,indexBytes){
  assert.equal(anchor.schema,'d2a-offline-anchor-v1');
  assert.equal(anchor.build,2205);
  assert.equal(gitBlob(indexBytes),anchor.indexBlob);
  const index=JSON.parse(indexBytes.toString('utf8'));
  assert.equal(index.schema,'d2a-review-index-v1');
  assert.equal(index.build,anchor.build);
  assert.equal(index.productCommit,anchor.productCommit);
  assert.equal(index.knowledgeCommit,anchor.knowledgeCommit);
  assert.equal(index.candidates.length,27);
  assert.equal(anchor.entries.length,27);
  const hashes=new Map(anchor.entries.map(x=>[x.id,x]));
  assert.equal(hashes.size,27);
  assert.equal(new Set(index.candidates.map(x=>x.id)).size,27);
  for(const x of index.candidates){
    assert.ok(hashes.has(x.id));
    assert.equal(x.review,'partial-candidate');
    assert.equal(x.runtime,'not-approved');assert.equal(x.egress,'denied');
    assert.ok(typeof x.caveat==='string'&&x.caveat.trim());
  }
  const identity={schema:'d2a-offline-review-bundle-v1',build:anchor.build,productCommit:anchor.productCommit,knowledgeCommit:anchor.knowledgeCommit,indexCommit:anchor.indexCommit,indexBlob:anchor.indexBlob,usage:'offline-review-only',runtime:'not-approved',egress:'denied'};
  const expected=structuredClone(index.candidates);
  const fixedHashes=structuredClone(hashes);
  return Object.freeze({
    // No runtime retrieval surface; only verify the transient offline package.
    verify(bytes){
      assert.ok(Buffer.isBuffer(bytes)&&bytes.length>0&&bytes.length<=MAX);
      const v=JSON.parse(bytes.toString('utf8'));
      exact(v,['identity','entries']);
      assert.deepEqual(v.identity,identity);
      assert.ok(Array.isArray(v.entries));assert.equal(v.entries.length,expected.length);
      assert.equal(new Set(v.entries.map(x=>x.meta.id)).size,expected.length);
      let excerptBytes=0;
      for(let i=0;i<expected.length;i++){
        const e=v.entries[i],m=expected[i],h=fixedHashes.get(m.id);
        exact(e,['meta','text','sha256']);
        assert.deepEqual(e.meta,m);
        assert.ok(typeof e.text==='string');
        const b=Buffer.from(e.text,'utf8');
        assert.equal(b.length,h.bytes);
        assert.equal(e.text.split('\n').length,m.endLine-m.startLine+1);
        assert.equal(e.sha256,h.sha256);assert.equal(sha256(b),h.sha256);
        excerptBytes+=b.length;
      }
      assert.equal(excerptBytes,32358);
      // Reject noncanonical serialization, duplicate JSON keys and invalid UTF-8.
      assert.ok(Buffer.from(JSON.stringify(v),'utf8').equals(bytes));
      return Object.freeze({entries:expected.length,excerptBytes,serializedBytes:bytes.length,sha256:sha256(bytes),runtime:'not-approved',egress:'denied'});
    },
    identity:()=>structuredClone(identity),
    metadata:()=>structuredClone(expected)
  });
}
