// Derived from verified native steps only; cross-turn reads are a separate explicit capability.
const specs={HISTORY_RESEARCH_EVIDENCE:"rowCount",CUSTOMER_LIMIT_WARNING_PAGE:"rowCount",AGENT_ENTRY_HISTORY:"entryCount",AGENT_DRAW_REPORT:"rowCount",COMMISSION_DETAIL:"rowCount",AGENT_PERIOD:"rowCount",CUSTOMER_PERIOD:"rowCount"};
export function pageCoverage(steps){
 const scopes=new Map();
 for(const {result:r} of steps){
  const a=r?.action;
  if(r?.scope!=="dashboard_detail"||r.status!=="ok"||!a||!Object.hasOwn(specs,a.view))continue;
  const selector=Object.fromEntries(Object.entries(a).filter(([k])=>k!=="offset"&&k!=="snapshot").sort(([a],[b])=>a.localeCompare(b)));
  const key=JSON.stringify(selector);
  const read=(a.offset??0)+r.rows.length;
  const old=scopes.get(key);
  if(!old||read>=old.read)scopes.set(key,{selector,read,total:r[specs[a.view]],remaining:r[specs[a.view]]-read,more:r.nextOffset!==null});
 }
 return [...scopes.values()];
}
export function pageGuidance(steps,allowResume=false){
 const coverage=pageCoverage(steps);
 return coverage.length?" Verified page coverage (reference data): "+JSON.stringify(coverage)+
  ". Summary totals may cover the whole selected scope; individual rows do not unless remaining is zero. State exact incomplete row coverage. Do not claim a full detailed list, invent missing rows, or continue a cursor in a new chat turn. "+(allowResume?"The phone may offer an explicit AI next-page button after a completed reviewed read; never invent or reuse its opaque capability in model tool calls. Local-only viewing remains separate. ":"For remaining rows, the phone offers local-only next-page viewing after a completed read-only request; it is not another AI read. ")+"Digits within an entry can still be a bounded preview. ":"";
}
