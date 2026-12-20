import {validReportAction,verifiedAgent} from "./agent-report.mjs";
import {validStatementAction,verifiedPair} from "./customer-statement.mjs";
import {currentMatches} from "./read-outcome.mjs";
export const settlementScopes=["agent_settlement_preview","customer_settlement_preview"];
const exact=(a,keys)=>a&&typeof a==="object"&&!Array.isArray(a)&&Object.keys(a).length===keys.length&&keys.every(k=>Object.hasOwn(a,k));
const fields=(s)=>s===settlementScopes[0]?["agentId","start","end"]:["agentId","customerId","start","end"];
const props={agentId:{type:"string"},customerId:{type:"string"},start:{type:"string"},end:{type:"string"},session:{type:"string",enum:["MORNING","EVENING"]}};
export const settlementTools=settlementScopes.map((s,i)=>({type:"function",function:{
 name:i?"prepare_customer_settlement":"prepare_agent_settlement",
 description:i?"Prepare a customer settlement JPEG for a verified recorded agent/customer and explicit 1–31 day range; all winners must be confirmed. The original phone preview requires the owner to select/confirm rebate (including zero) and explicitly export. No rebate rate or payment argument, no export on tool call. Mixed agent history or unresolved prior exports are unavailable.":"Prepare an agent settlement JPEG for one verified agent and explicit 1–31 day range, confirmed winners only. Uses original agent settlement preview. The phone owner alone exports; no payment or rebate action.",
 parameters:{type:"object",required:fields(s),additionalProperties:false,properties:Object.fromEntries([...fields(s),"session"].map(k=>[k,props[k]]))}
}}));
export const settlementToolsV36=[settlementTools[0],structuredClone(settlementTools[1])];
settlementToolsV36[1].function.description="Prepare customer settlement JPEG after verified recorded agent/customer, explicit 1–31 days and explicitly owner-requested rebateBasisPoints (5% = 500; 0 clears previous rebate). Ask if missing or ambiguous; never default or infer. Phone checks native cap and allocations, shows locked preview and previous rebate effect; one local export confirmation. No payment or save on tool call. Mixed agent history or unresolved exports unavailable.";
settlementToolsV36[1].function.parameters.required.push("rebateBasisPoints");
settlementToolsV36[1].function.parameters.properties.rebateBasisPoints={type:"integer",minimum:0,maximum:10000};
export const settlementToolsV41=[settlementTools[0],structuredClone(settlementToolsV36[1])];
settlementToolsV41[1].function.parameters.required=fields(settlementScopes[1]);
settlementToolsV41[1].function.description="Prepare customer settlement JPEG for a verified recorded agent/customer, explicit 1–31 days. Supply rebateBasisPoints only when explicitly requested (5%=500, 0 clears prior rebate); clarify ambiguous stated rate. If no rate requested, omit it: local preview requires owner to choose and confirm rate before export. Never infer zero or a previous rate. Native cap, allocations and snapshot checked. No payment or save on tool call. Mixed agent history or unresolved exports unavailable.";
export function validSettlementAction(s,a,proposal=false){
 const needsRate=s===settlementScopes[1]&&(proposal===true||proposal==="proposal"||proposal==="optional"&&Object.hasOwn(a??{},"rebateBasisPoints"));
 if(!settlementScopes.includes(s)||!a||!exact(a,[...fields(s),...(Object.hasOwn(a,"session")?["session"]:[]),...(needsRate?["rebateBasisPoints"]:[])]))return false;
 if(needsRate&&(!Number.isInteger(a.rebateBasisPoints)||a.rebateBasisPoints<0||a.rebateBasisPoints>10000))return false;
 const {rebateBasisPoints,...identity}=a;
 return s===settlementScopes[0]?validReportAction({...identity,view:"REPORT"}):validStatementAction(identity);
}
export function settlementEvidence(s,a,steps,proposal=false){
 return validSettlementAction(s,a,proposal)&&(s===settlementScopes[0]?verifiedAgent(steps,a):verifiedPair(currentMatches(steps),a));
}
export function validateSettlementPreview(r,s,a,steps,proposal=false){
 if(!settlementEvidence(s,a,steps,proposal)||r?.scope!==s)return null;
 if(r.status==="unavailable")return exact(r,["scope","status"])?r:null;
 if(!exact(r,["scope","status","action","state"])||r.status!=="ok"||r.state!=="ready"||!validSettlementAction(s,r.action,proposal))return null;
 return [...fields(s),"session","rebateBasisPoints"].every(k=>r.action[k]===a[k])?r:null;
}
