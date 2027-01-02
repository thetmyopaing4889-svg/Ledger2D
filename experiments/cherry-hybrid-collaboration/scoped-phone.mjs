// Offline endpoint only. Its input is a parsed Cloud call, never user text.
// A count already has a complete scope. No inference is needed to infer it again.
// Never switch paths in response to model errors. No fallback or writes here.
import {pilot,validJob} from './delegation.mjs';
import {handoff} from './delegation-transport.mjs';

export function phoneBridge({now,inspect,read,decide,rateMode='eachStep'}) {
  const host={now,inspect,read};
  const direct=pilot({...host,nativeControl:true});
  const local=typeof decide==='function'?pilot({...host,decide,rateMode}):null;
  const issued=new Set();
  return function issue(grant) {
    if (!validJob(grant?.scope)||!grant.id||issued.has(grant.id)) throw Error('invalid_grant');
    const open=grant.scope.task==='count'?direct:local;
    issued.add(grant.id);
    const accept=open?.(grant);
    let used=false;
    return async (id,reply)=>{
      if(used)return {status:'replayed'};
      used=true;
      if(!accept)return {status:'handback'};
      return handoff(accept,id,reply);
    };
  };
}
