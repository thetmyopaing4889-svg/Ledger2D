// Separate rollout candidate, not the default Worker entry.
import gateway,{createGatewayStateHandler} from "./gateway.mjs";
import {devAutoOptions} from "./c1f/dev-auto.mjs";
export class CherryGatewayState{
 constructor(ctx,env){this.handle=createGatewayStateHandler(ctx,env,devAutoOptions(env));}
 fetch(r){return this.handle(r);}
}
export default gateway;
