// Separate rollout candidate, not the default Worker entry.
import gateway,{createGatewayStateHandler} from "./gateway.mjs";
import {devAutoOptions} from "./c1f/dev-auto.mjs";
import {structuredTaskFixture} from "./c1f/structured-task.mjs";
import {createStructuredRuntimeCoordinator} from "../cherry-hybrid-collaboration/structured-coordinator.mjs";
export class CherryGatewayState{
 constructor(ctx,env){
  this.handle=env.CHERRY_STRUCTURED_TASK_ENABLED==="true"?createGatewayStateHandler(ctx,env,{...devAutoOptions(env),structuredCoordinatorFactory:createStructuredRuntimeCoordinator,resolveStructuredFixture:structuredTaskFixture}):createGatewayStateHandler(ctx,env,devAutoOptions(env));
 }
 fetch(r){return this.handle(r);}
}
export default gateway;
