import { createHash } from 'node:crypto';

// Offline reference contract. Trusted application code owns the manifest anchor
// and task grant. Model proposals may supply only the search/read arguments.
export const digest = value => createHash('sha256').update(value, 'utf8').digest('hex');
export const manifestDigest = manifest => digest(JSON.stringify(manifest));
const fail = code => { throw new Error(code); };
const need = (condition, code) => { if (!condition) fail(code); };
const keys = (obj, expected) => obj && typeof obj === 'object' && !Array.isArray(obj) &&
  Object.keys(obj).sort().join('|') === [...expected].sort().join('|');
const str = (v, max) => typeof v === 'string' && v.trim().length > 0 && v.length <= max;
const id = v => typeof v === 'string' && /^[a-z][a-z0-9-]{0,63}$/.test(v);
const sha = v => typeof v === 'string' && /^[a-f0-9]{40}$/.test(v);
const hash = v => typeof v === 'string' && /^[a-f0-9]{64}$/.test(v);
const integer = (v, min, max) => Number.isSafeInteger(v) && v >= min && v <= max;
const bytes = v => Buffer.byteLength(JSON.stringify(v), 'utf8');
const normalize = v => v.normalize('NFKC').toLowerCase().trim();
const kinds = ['knowledge', 'source'];
const providers = ['cloudflare', 'groq'];
const identityKeys = ['build','commit','variant','knowledgeRevision','sourceRevision','schemaRevision','catalogId'];
const validIdentity = x => keys(x, identityKeys) && integer(x.build,1,2147483647) && sha(x.commit) &&
  ['synthetic'].includes(x.variant) && identityKeys.slice(3).every(k => id(x[k]));
const sameIdentity = (a,b) => identityKeys.every(k => a[k] === b[k]);
const entryKeys = ['id','kind','title','aliases','review','sensitivity','caveat','text','contentHash','provenance'];
const provenanceKeys = ['commit','path','symbol','startLine','endLine','blob','role'];
const safePath = v => str(v,200) && /^fixtures\/[a-zA-Z0-9_/-]+\.(kt|md)$/.test(v) &&
  !v.split('/').some(part => part === '..' || part === '.' || !part);
const fixtureBlob = value => {
  const size = Buffer.byteLength(value,'utf8');
  return createHash('sha1').update('blob '+size+'\0','utf8').update(value,'utf8').digest('hex');
};
function validateEntry(e, identity) {
  need(keys(e,entryKeys) && id(e.id) && kinds.includes(e.kind) && str(e.title,100) &&
    Array.isArray(e.aliases) && e.aliases.length <= 12 && e.aliases.every(a=>str(a,80)) &&
    ['reviewed','partial','disputed','unreviewed'].includes(e.review) &&
    ['synthetic-shareable','local-only'].includes(e.sensitivity) &&
    typeof e.caveat==='string' && e.caveat.length<=500 &&
    (e.review!=='partial'||str(e.caveat,500)) &&
    str(e.text,16000) && Buffer.byteLength(e.text,'utf8')<=24000 && hash(e.contentHash) &&
    digest(e.text)===e.contentHash,'invalid_entry');
  const p=e.provenance;
  need(keys(p,provenanceKeys) && p.commit===identity.commit && safePath(p.path) &&
    str(p.symbol,100) && integer(p.startLine,1,100000) && integer(p.endLine,p.startLine,100000) &&
    p.endLine-p.startLine+1===e.text.split('\n').length && sha(p.blob) &&
    p.blob===fixtureBlob(e.text) && p.role==='synthetic_fixture','invalid_provenance');
}
export function openBundle(manifest, trusted) {
  need(keys(trusted,['identity','manifestHash']) && validIdentity(trusted.identity) &&
    hash(trusted.manifestHash),'invalid_trust_anchor');
  need(keys(manifest,['identity','entries']) && validIdentity(manifest.identity) &&
    sameIdentity(manifest.identity,trusted.identity),'version_mismatch');
  need(Array.isArray(manifest.entries) && manifest.entries.length<=128 &&
    bytes(manifest)<=512000,'bundle_limit');
  need(manifestDigest(manifest)===trusted.manifestHash,'manifest_hash_mismatch');
  // Copy after verification; never keep caller-owned mutable references.
  const copy=structuredClone(manifest);
  const entries=new Map();
  for(const e of copy.entries) {
    validateEntry(e,copy.identity);
    need(!entries.has(e.id),'duplicate_id');
    entries.set(e.id,e);
  }
  return Object.freeze({
    // This method is called only by the trusted task dispatcher, not a model.
    startTask(grant,{signal,clock=Date.now}={}) {
      need(keys(grant,['taskId','identity','localIds','egress','destination','limits']) &&
        id(grant.taskId) && validIdentity(grant.identity) && sameIdentity(grant.identity,copy.identity) &&
        Array.isArray(grant.localIds) && grant.localIds.length<=128 &&
        grant.localIds.every(x=>id(x)&&entries.has(x)) &&
        keys(grant.egress,providers) &&
        providers.every(p=>Array.isArray(grant.egress[p]) && grant.egress[p].length<=128 &&
          grant.egress[p].every(x=>grant.localIds.includes(x))) &&
        ['local',...providers].includes(grant.destination),'invalid_task_grant');
      const lim=grant.limits;
      need(keys(lim,['maxOps','maxBytes','maxResults','maxLines','maxMs']) &&
        integer(lim.maxOps,1,20) && integer(lim.maxBytes,256,64000) &&
        integer(lim.maxResults,1,10) && integer(lim.maxLines,1,40) &&
        integer(lim.maxMs,1,90000),'invalid_limits');
      const g=structuredClone(grant), start=clock();
      need(Number.isFinite(start),'invalid_clock');
      let ops=0,used=0,closed=false,last=start;
      const live=()=>{
        need(!closed && !signal?.aborted,'canceled');
        const now=clock();
        need(Number.isFinite(now)&&now>=last,'invalid_clock');
        last=now;
        need(now-start<g.limits.maxMs,'deadline');
      };
      const begin=()=>{live();need(ops<g.limits.maxOps,'operation_limit');ops++;};
      const visible=e=>g.localIds.includes(e.id) && ['reviewed','partial'].includes(e.review) &&
        (g.destination==='local'||(e.sensitivity==='synthetic-shareable'&&g.egress[g.destination].includes(e.id)));
      const respond=value=>{
        live();
        const result={taskId:g.taskId,destination:g.destination,evidenceOnly:true,identity:structuredClone(copy.identity),...value};
        const size=bytes(result);
        need(used+size<=g.limits.maxBytes,'payload_limit');
        used+=size;
        return result;
      };
      return Object.freeze({
        search(args){
          begin();
          need(keys(args,['kind','query','limit']) && kinds.includes(args.kind) &&
            str(args.query,160) && integer(args.limit,1,g.limits.maxResults),'invalid_search');
          const words=normalize(args.query).split(/\s+/u).filter(Boolean);
          need(words.length>0 && words.length<=12,'invalid_search');
          const ranked=[];
          for(const e of entries.values()){
            if(e.kind!==args.kind||!visible(e))continue;
            const hay=normalize([e.title,...e.aliases,e.text].join(' '));
            const score=words.reduce((n,w)=>n+(hay.includes(w)?1:0),0);
            if(score===words.length)ranked.push({e,score});
          }
          ranked.sort((a,b)=>b.score-a.score || (a.e.id<b.e.id?-1:1));
          return respond({status:'ok',matches:ranked.slice(0,args.limit).map(({e})=>({
            id:e.id,kind:e.kind,title:e.title,review:e.review,caveat:e.caveat
          }))});
        },
        read(args){
          begin();
          need(keys(args,['kind','id','startLine','lineCount']) && kinds.includes(args.kind) &&
            id(args.id) && integer(args.startLine,1,100000) &&
            integer(args.lineCount,1,g.limits.maxLines),'invalid_read');
          const e=entries.get(args.id);
          need(e && e.kind===args.kind && visible(e),'unavailable');
          const end=args.startLine+args.lineCount-1,p=e.provenance;
          need(args.startLine>=p.startLine && end<=p.endLine,'invalid_bounds');
          const text=e.text.split('\n').slice(args.startLine-p.startLine,end-p.startLine+1).join('\n');
          return respond({status:e.review==='partial'?'partial':'reviewed',
            id:e.id,kind:e.kind,caveat:e.caveat,text,
            provenance:{...p,startLine:args.startLine,endLine:end,entryContentHash:e.contentHash,excerptHash:digest(text)}});
        },
        cancel(){closed=true;},
      });
    }
  });
}
