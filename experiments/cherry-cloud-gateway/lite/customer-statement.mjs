// v15. One customer, one recorded agent, no raw entries or agent-side financial fields.
const exact=(value,keys)=>value && typeof value==="object" && !Array.isArray(value) &&
 Object.keys(value).length===keys.length && keys.every(k=>Object.hasOwn(value,k));
const amount=v=>typeof v==="string" && /^(0|[1-9][0-9]{0,18})$/.test(v) && BigInt(v)<=9223372036854775807n;
const id=v=>amount(v) && v!=="0";
const date=v=>typeof v==="string" && /^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(v) && !v.startsWith("0000") &&
 Number.isFinite(Date.parse(v)) && new Date(v).toISOString().slice(0,10)===v;
const required=["agentId","customerId","start","end"];
const days=a=>(Date.parse(a.end)-Date.parse(a.start))/86400000+1;
export const statementTool={type:"function",function:{
 name:"read_customer_statement",
 description:"Customer-only totals for one recorded agent and customer. First resolve both independently via read_directory_identity in this request. Never infer the recorded agent from a current assignment. Inclusive 1–31 days. Omit session for both. No payments or export.",
 parameters:{type:"object",additionalProperties:false,required,properties:{
  agentId:{type:"string",description:"Verified recorded agent ID"},
  customerId:{type:"string",description:"Verified customer ID"},
  start:{type:"string",description:"YYYY-MM-DD"},end:{type:"string",description:"YYYY-MM-DD"},
  session:{type:"string",enum:["MORNING","EVENING"]}
 }}
}};
export function validStatementAction(a,maxDays=31){
 if(!a || !exact(a,Object.hasOwn(a,"session")?[...required,"session"]:required))return false;
 return id(a.agentId)&&id(a.customerId)&&date(a.start)&&date(a.end)&&days(a)>=1&&days(a)<=maxDays&&
  (!Object.hasOwn(a,"session")||["MORNING","EVENING"].includes(a.session));
}

// Only unambiguous, independently verified IDs from the current ordered tool transcript.
export function verifiedPair(steps,a){
 const matches=[];
 function record(r){
  if(r?.status==="ok"&&["directory_identity","session_summary"].includes(r.scope)&&r.matchCount===1)
   matches.push([r.kind,r.matches[0].id]);
 }
 for(const {result:r} of steps){
  if(r?.scope==="compound_read"&&r.status==="ok"){
   for(const step of r.steps)if(step.status==="ok")record(step.result);
  }else record(r);
 }
 return matches.some(([k,id])=>k==="agent"&&id===a.agentId)&&matches.some(([k,id])=>k==="customer"&&id===a.customerId);
}

export function validateStatementResult(r,a){
 if(!validStatementAction(a)||r?.scope!=="customer_statement")return null;
 if(r.status==="unavailable"&&exact(r,["scope","status"]))return r;
 if(!exact(r,["scope","status","action","observedAt","draws","completed","pending","stake","completedStake","winningStake","payout","customerWinLoss"])||
    r.status!=="ok"||!validStatementAction(r.action)||![...required,"session"].every(k=>a[k]===r.action[k])||
    !Number.isSafeInteger(r.observedAt)||r.observedAt<=0)return null;
 const {draws,completed,pending,stake,completedStake,winningStake,payout,customerWinLoss}=r;
 if(![draws,completed,pending].every(x=>Number.isSafeInteger(x)&&x>=0)||
    draws>days(a)*(a.session?1:2)||draws!==completed+pending||
    !amount(stake)||!amount(completedStake)||BigInt(completedStake)>BigInt(stake)||
    (draws===0&&stake!=="0")||(pending===0&&stake!==completedStake))return null;
 if(!completed)return completedStake==="0"&&winningStake===null&&payout===null&&customerWinLoss===null?r:null;
 if(!amount(winningStake)||!amount(payout)||BigInt(winningStake)>BigInt(completedStake)||
    (winningStake==="0"&&payout!=="0")||customerWinLoss!==(BigInt(payout)-BigInt(completedStake)).toString())return null;
 return r;
}
