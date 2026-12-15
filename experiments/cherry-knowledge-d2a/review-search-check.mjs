import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {execFileSync} from 'node:child_process';
import {createReviewVerifier,gitBlob,sha256} from './review-bundle-verify.mjs';

// Build-time reviewer only. No runtime tool, model transport, file publication or network.
const anchor=JSON.parse(readFileSync(new URL('./review-bundle-anchor.json',import.meta.url),'utf8'));
const git=args=>execFileSync('git',args,{maxBuffer:8*1024*1024});
const indexBytes=git(['show',anchor.indexCommit+':experiments/cherry-knowledge-d2a/review-index.json']);
assert.ok(indexBytes.equals(readFileSync(new URL('./review-index.json',import.meta.url))));
const verifier=createReviewVerifier(anchor,indexBytes);
const entries=verifier.metadata().map(meta=>{
  assert.equal(git(['rev-parse',meta.commit+':'+meta.path]).toString().trim(),meta.blob);
  const body=git(['cat-file','blob',meta.blob]);assert.equal(gitBlob(body),meta.blob);
  const text=body.toString('utf8').replace(/\n$/,'').split('\n').slice(meta.startLine-1,meta.endLine).join('\n');
  return {meta,text,sha256:sha256(Buffer.from(text,'utf8'))};
});
verifier.verify(Buffer.from(JSON.stringify({identity:verifier.identity(),entries}),'utf8'));
const normalize=s=>s.normalize('NFKC').toLowerCase().trim();
function find({kind,query,limit=5,destination='offline-review'}){
  assert.equal(destination,'offline-review');
  assert.ok(['knowledge','source'].includes(kind));
  assert.ok(typeof query==='string'&&query.length<=160&&query.trim());
  assert.ok(Number.isInteger(limit)&&limit>=1&&limit<=10);
  const q=normalize(query).split(/\s+/u);
  assert.ok(q.length<=12);
  const ranked=entries.filter(e=>e.meta.kind===kind).map(e=>{
    const title=normalize(e.meta.title+' '+e.meta.id);
    const body=normalize(e.text);
    return {e,score:q.reduce((sum,w)=>sum+(title.includes(w)?3:body.includes(w)?1:0),0),
      all:q.every(w=>title.includes(w)||body.includes(w))};
  }).filter(x=>x.all).sort((a,b)=>b.score-a.score||a.e.meta.id.localeCompare(b.e.meta.id,'en'));
  // Only metadata leaves this search function, never excerpt body. Not a runtime grant.
  return ranked.slice(0,limit).map(({e})=>({id:e.meta.id,kind:e.meta.kind,review:e.meta.review,
    runtime:e.meta.runtime,egress:e.meta.egress,caveat:e.meta.caveat,sha256:e.sha256}));
}
const cases=[
 ['home-navigation','knowledge','navigation route'],
 ['home-summary-states','knowledge','စာရင်းမရှိသေးပါ'],
 ['settings-defaults','knowledge','Default workspace'],
 ['history-update-states','knowledge','ရလဒ်မှတ်တမ်းများ ဖြည့်စွက်နေပါသည်'],
 ['history-initial-later','knowledge','bootstrap weekdays'],
 ['theme-language','knowledge','Noto Sans Myanmar'],
 ['session-terms','knowledge','ပိတ်ရက် / OFF'],
 ['entry-draft-lifecycle','knowledge','DirectEntryJournal'],
 ['entry-import-states','knowledge','Imported drafts'],
 ['commission-provenance','knowledge','NetCommissionLine'],
 ['statement-periods','knowledge','Monday through Friday'],
 ['statement-perspective','knowledge','customerWinLoss'],
 ['voucher-document-types','knowledge','Ordinary Voucher'],
 ['live-display-states','knowledge','ယာယီရလဒ်'],
 ['analysis-summary','knowledge','စစ်ဆေးမှုအသေးစိတ်'],
 ['research-boundary','knowledge','Research lab'],
 ['feedback-evidence','knowledge','CherrySuccessRule'],
 ['better-data-tabs','knowledge','လက်ရှိမူ မွေးမူ သင်္ချာနည်း'],
 ['better-data-engine-boundary','knowledge','legacy math payload'],
 ['backup-confirmation','knowledge','Restore confirmation'],
 ['profile-draft-save','knowledge','saveProfileAtomically'],
 ['management-scope','knowledge','agentSettlementJpeg'],
 ['control-dimensions','source','selectorMinHeight'],
 ['label-catalog-boundary','source','Presentation-only vocabulary'],
 ['device-calendar','source','Clock.systemDefaultZone'],
 ['external-closure-projection','source','historicalClosureHints'],
 ['calendar-session-display','source','calendarSessionOverride']
];
let first=0;
for(const [id,kind,query] of cases){
  const result=find({kind,query,limit:10});
  const match=result.find(x=>x.id===id);
  assert.ok(match,'expected candidate missing: '+id);
  assert.equal(match.review,'partial-candidate');
  assert.equal(match.runtime,'not-approved');assert.equal(match.egress,'denied');
  assert.ok(match.caveat && !Object.hasOwn(match,'text'));
  if(result[0].id===id)first++;
}
assert.equal(new Set(cases.map(x=>x[0])).size,entries.length);
assert.deepEqual(find({kind:'knowledge',query:'unmatched-fixture-xyz987'}),[]);
assert.deepEqual(find({kind:'knowledge',query:'selectorMinHeight'}),[]);
assert.deepEqual(find({kind:'source',query:'saveProfileAtomically'}),[]);
for(const destination of ['cloudflare','groq'])assert.throws(()=>find({kind:'knowledge',query:'Home',destination}));
assert.throws(()=>find({kind:'knowledge',query:''}));
assert.throws(()=>find({kind:'knowledge',query:'Home',limit:11}));
assert.throws(()=>find({kind:'database',query:'Home'}));
console.log('RealExcerptReview '+JSON.stringify({matched:cases.length,firstRank:first,negativeChecks:8,runtime:'not-approved',egress:'denied',bodyPrinted:false}));
