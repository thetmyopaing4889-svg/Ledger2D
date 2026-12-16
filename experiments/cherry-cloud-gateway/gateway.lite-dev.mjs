// Separately deployable candidate. Keep the previous Worker and Durable Object routes intact.
import previous,{CherryGatewayState} from "./gateway.c1g-dev.mjs";
import {providers} from "./gateway.mjs";
import {createLite} from "./lite/chat.mjs";
import {createSearch} from "./lite/search.mjs";
import {chunks,index} from "./lite/knowledge.generated.mjs";
export {CherryGatewayState};
const search=createSearch(chunks,index);
export default {fetch(request,env,ctx){
 if(["/v1/lite/chat","/v1/lite/status"].includes(new URL(request.url).pathname))return createLite({env,open:providers(env),search})(request);
 return previous.fetch(request,env,ctx);
}};
