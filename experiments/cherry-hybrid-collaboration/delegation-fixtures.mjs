// Fictional phone and task fixtures. No user records or transport.
import {pilot,wire} from './delegation.mjs';

const name='ရွှေချယ်ရီ';
export const jobs={
  count:{task:'count',scope:'both'},
  agent:{task:'rates',role:'agent',name,date:'2026-12-26',session:'MORNING'},
  customer:{task:'rates',role:'customer',name:'မမ',parent:name,date:'2026-12-26',session:'MORNING'}
};
export const questions={
  count:'အခု ငါ့ App ထဲမှာ ဒိုင်ဘယ်နှယောက်၊ ထိုးသားဘယ်နှယောက်ရှိလဲ။ စစ်ပေးပါ။',
  agent:'ရွှေချယ်ရီဒိုင်ရဲ့ ၂၀၂၆ ဒီဇင်ဘာ ၂၆ ရက် မနက်ပွဲအတွက် ပေါက်ကြေးနှုန်းနဲ့ ဒိုင်ရဲ့ မူလပေါက်ကြေးနှုန်းကို စစ်ပြီး ပြောပေးပါ',
  customer:'ရွှေချယ်ရီဒိုင်အောက်က မမရဲ့ မူလကော်မရှင်နှုန်းနဲ့ ၂၀၂၆ ဒီဇင်ဘာ ၂၆ ရက် မနက်ပွဲ ကော်မရှင်နှုန်း စစ်ပေးပါ။'
};
export function receipt({tool,args:a}) {
  if(tool==='read_directory_count')return {scope:a.scope,status:'ok',
    ...(a.scope==='customers'?{}:{agents:0}),...(a.scope==='agents'?{}:{customers:0})};
  if(tool==='read_directory_identity')return {scope:'directory_identity',status:'ok',kind:a.kind,
    observedAt:102,matchCount:1,matches:[a.kind==='customer'?
      {id:'12',name:'မမ',agentId:'7',agentName:name}:{id:'7',name}]};
  if(tool==='read_dashboard_detail')return {scope:'dashboard_detail',status:'ok',observedAt:456,
    action:a,agentName:name,...(a.view==='CUSTOMER_PROFILE'?
      {customerName:'မမ',profileBps:0,commissionBps:1500}:{profileRate:'80',payoutRate:'85',customerCount:0})};
  throw Error('Unsupported fixture');
}
export function fixture(job,decide,mutate=()=>{}) {
  const calls=[], state={id:'turn1',revision:11,permitted:true,cancelled:false,time:1};
  const grant={id:state.id,scope:job,revision:state.revision,expires:30};
  const open=pilot({nativeControl:decide===undefined,now:()=>state.time,inspect:()=>state,decide,
    read:req=>{
      const packet=structuredClone({...req,result:receipt(req)});
      calls.push(packet);
      mutate(packet,state,calls.length);
      return packet;
    }});
  const accept=open(grant);
  return {calls,state,grant,open,accept,run:()=>accept(grant.id,job)};
}
export function scripted(j) {
  const choices=j.task==='count'?[wire('count','scope',j.scope)]:
    [wire('identity','role',j.role),...(j.role==='customer'?[wire('identity','role','agent')]:[]),
      wire('profile','role',j.role)];
  return ()=>({raw:choices.shift(),finish:'stop'});
}
