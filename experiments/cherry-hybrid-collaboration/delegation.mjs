// Offline-only pilot. No Worker import, provider transport, database or writes.
// Only the trusted test host constructs the grant and supplies scoped read adapters.
import {isDeepStrictEqual as same} from 'node:util';
import {registry} from '../cherry-cloud-gateway/lite/agent-loop.mjs';
import {validateNativeResult} from '../cherry-cloud-gateway/lite/native.mjs';
import {validDirectoryAction,validateDirectoryResult} from '../cherry-cloud-gateway/lite/directory-read.mjs';
import {validDashboardAction,validateDashboardResult,verifiedDashboard} from '../cherry-cloud-gateway/lite/dashboard-read.mjs';

const identity = 'read_directory_identity', detail = 'read_dashboard_detail', count = 'read_directory_count';
const scopes = ['agents','customers','both'];
const views = {agent:'AGENT_PROFILE',customer:'CUSTOMER_PROFILE'};
const check = (ok,reason='invalid_evidence') => { if (!ok) throw new Stop(reason); };
class Stop extends Error {}
const exact = (o,keys) => o && Object.getPrototypeOf(o)===Object.prototype &&
  same(Object.keys(o).sort(),[...keys].sort());
const actionFor = (role,name) => ({kind:role,name});
const agentOf = job => job.role==='agent' ? job.name : job.parent;

export function inventory() {
  const all=registry(true,true,true,true,'latest',true,true,true,true,'snapshot','optional',true,
    'smartImport','year',true,true,true,true,true,true,true,'bulk',true,true);
  return all.map(({function:fn})=>({
    name:fn.name, supported:[identity,detail,count].includes(fn.name),
    ...(fn.name===detail?{views:fn.parameters.properties.view.enum.map(view=>({
      view,supported:Object.values(views).includes(view)
    }))}:{})
  }));
}

export const delegateTool={type:'function',function:{
  name:'execute_cherry_task',
  description:'Delegate one scoped read. For count send only task and scope. For rates send ONLY task, role, exact name, date, session and (customer only) exact parent. Omit scope for rates. Agent payout or customer commission, both default and draw. Ask for missing context. Never save.',
  parameters:{type:'object',properties:{
    task:{type:'string',enum:['count','rates']},scope:{type:'string',enum:scopes,description:'Count only. Never send for rates.'},
    role:{type:'string',enum:['agent','customer']},name:{type:'string'},parent:{type:'string'},
    date:{type:'string',description:'YYYY-MM-DD'},session:{type:'string',enum:['MORNING','EVENING']}
  },required:['task'],additionalProperties:false}
}};

export function validJob(j) {
  if(j?.task==='count') return exact(j,['task','scope']) && scopes.includes(j.scope);
  if(j?.task!=='rates'||!['agent','customer'].includes(j.role))return false;
  const customer=j.role==='customer';
  return exact(j,['task','role','name','date','session',...(customer?['parent']:[])]) &&
    validDirectoryAction('session_summary',{kind:j.role,name:j.name,date:j.date,session:j.session}) &&
    (!customer || validDirectoryAction('directory_identity',actionFor('agent',j.parent)));
}

// Local V9 sees no literal names, dates, IDs, rates or conversation. Its proposal
// is constrained by the requested job, current stage and verified evidence.
export function localInput(j,stage) {
  // A directory total has no unresolved person. V9b tested this exact omission.
  if(j.task==='count')return {
    evidence:{status:'none'},
    goal:{both:'Give me both totals, agents as well as customers.',agents:'Count the registered agents, leaving customers out.',
      customers:'How many customer profiles have we registered so far?'}[j.scope]
  };
  const evidence={date:'present',name:'present'};
  if(stage==='parent') evidence.parent='unverified';
  if(stage==='profile' && j.role==='customer') evidence.parent='verified';
  evidence.role=j.role;
  evidence.session='present';
  evidence.status=stage==='profile'?(j.role==='agent'?'verified':'verified_pair'):
    stage==='parent'?'customer_verified_parent_unverified':'unresolved';
  return {evidence,goal:"Compare the named "+j.role+"'s usual rate with the rate for the requested draw."};
}
export function wire(action,qualifier,value){
  return '<start_function_call>call:choose{action:<escape>'+action+'<escape>,'+qualifier+
    ':<escape>'+value+'<escape>}<end_function_call>';
}
function validateProposal(response,expected){
  check(response?.finish==='stop','unconfirmed_finish');
  check(response.raw===expected || response.raw===expected+'<end_of_turn>','handback');
}

// A single in-memory owner per request. No resumable storage or production authorization.
// open() is trusted host setup only. A supplied grant never comes from either model.
export function pilot({now,inspect,read,decide,nativeControl=false,rateMode='eachStep'}) {
  check(rateMode==='eachStep'||(rateMode==='firstLookup'&&nativeControl===false),'invalid_rate_mode');
  check(nativeControl===true ? decide===undefined :
    nativeControl===false && typeof decide==='function','missing_or_conflicting_planner');
  const seen=new Set();
  return function open(grant) {
    const {id,scope,revision,expires}=structuredClone(grant);
    check(typeof id==='string' && id.length>0 && !seen.has(id),'invalid_request');
    check(validJob(scope)&&Number.isSafeInteger(expires)&&Number.isSafeInteger(revision)&&revision>=0,'invalid_grant');
    seen.add(id);
    let used=false;
    return async function accept(requestId,job) {
      if(used)return {status:'replayed'};
      used=true;
      function guard(){
        const state=inspect(id);
        check(state?.cancelled===false,'cancelled');
        check(state.permitted===true && state.id===id,'denied');
        check(state.revision===revision && now()<expires,'stale');
      }
      try{
        guard();
        check(requestId===id && validJob(job) && same(scope,job),'wrong_scope');
        const j=scope;
        const steps=[];
        async function step(stage,proposal,tool,args,validate){
          guard();
          // Only these fixed dependencies follow a verified lookup. Retain all
          // grant, link and receipt checks. Future stages still need a proposal.
          const dependency=rateMode==='firstLookup' && j.task==='rates' &&
            (stage==='parent'||stage==='profile');
          if(!nativeControl&&!dependency){
            const response=await decide(localInput(j,stage));
            guard();
            validateProposal(response,proposal);
          }
          const packet=structuredClone(await read({id,revision,tool,args:structuredClone(args)}));
          guard();
          check(packet?.id===id && packet.revision===revision && packet.tool===tool && same(packet.args,args));
          const r=validate(packet.result);
          check(r);
          check(r.status==='ok','unavailable');
          steps.push({action:args,result:r});
          return r;
        }
        async function find(stage,args) {
          check(validDirectoryAction('directory_identity',args));
          const r=await step(stage,wire('identity','role',args.kind),identity,args,
            result=>validateDirectoryResult(result,'directory_identity',args));
          check(r.matchCount!==0,'not_found');
          check(r.matchCount===1,'needs_selection');
          return r.matches[0];
        }
        if(j.task==='count'){
          const r=await step('count',wire('count','scope',j.scope),count,{scope:j.scope},
            result=>validateNativeResult(result,j.scope));
          return {...r};
        }
        const person=await find('lookup',actionFor(j.role,j.name));
        const customer=j.role==='customer';
        let agent=person;
        if(customer){
          check(person.agentName===j.parent,'wrong_parent');
          agent=await find('parent',{kind:'agent',id:person.agentId});
          check(agent.name===j.parent,'wrong_parent');
        }
        const args={view:views[j.role],date:j.date,session:j.session,agentId:agent.id,
          ...(customer?{customerId:person.id}:{})};
        check(validDashboardAction(args,false,'extendedViews') && verifiedDashboard(steps,args));
        const r=await step('profile',wire('profile','role',j.role),detail,args,
          result=>validateDashboardResult(result,args,false,'extendedViews'));
        check(r.agentName===agentOf(j) && (!customer||r.customerName===j.name));
        const draw=customer?r.commissionBps:r.payoutRate;
        return {status:draw===null?'draw_unavailable':'ok',unit:customer?'commission_bps':'payout_rate',
          base:customer?r.profileBps:r.profileRate,draw};
      }catch(e){
        return {status:e instanceof Stop?e.message:'unavailable'};
      }
    };
  };
}
