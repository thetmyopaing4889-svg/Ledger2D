// Separately deployable candidate. Keep the previous Worker and Durable Object routes intact.
import previous,{CherryGatewayState as ExistingGatewayState} from "./gateway.c1g-dev.mjs";
import {providers} from "./gateway.mjs";
import {liteOpen} from "./lite/provider-policy.mjs";
import {createLite} from "./lite/chat.mjs";
import {createSearch} from "./lite/search.mjs";
import {chunks,index} from "./lite/knowledge.generated.mjs";
import {activate,consumeActivation,ACTIVATION_PATH,ACTIVATION_INTERNAL} from "./lite/activation.mjs";
// Same already-migrated class and existing routes; activation uses an isolated
// state instance with one additional key per approved invitation.
export class CherryGatewayState extends ExistingGatewayState {
 constructor(ctx,env){super(ctx,env);this.activationStorage=ctx.storage;this.activationEnv=env;}
 fetch(request){
  if(new URL(request.url).pathname===ACTIVATION_INTERNAL)
   return consumeActivation(request,this.activationEnv,this.activationStorage);
  return super.fetch(request);
 }
}
const search=createSearch(chunks,index);
export default {fetch(request,env,ctx){
 const path=new URL(request.url).pathname;
 if(path===ACTIVATION_INTERNAL)return new Response(null,{status:404});
 if(path===ACTIVATION_PATH)return activate(request,env,env.GATEWAY_STATE?
  r=>env.GATEWAY_STATE.get(env.GATEWAY_STATE.idFromName("cherry-lite-owner-activation-v1")).fetch(r):null);
 if(["/v1/lite/chat","/v1/lite/status"].includes(path))return createLite({env,open:liteOpen(env,providers(env)),search})(request);
 return previous.fetch(request,env,ctx);
}};
