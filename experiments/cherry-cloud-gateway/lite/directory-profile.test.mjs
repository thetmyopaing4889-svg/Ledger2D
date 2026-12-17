import test from "node:test";
import assert from "node:assert/strict";
import {validProfileAction,validateProfileResult} from "./directory-profile.mjs";
const agent={kind:"agent",operation:"create",name:"ဒိုင် A",rate:"80"};
const customer={kind:"customer",operation:"create",name:"ထိုးသား A",agentId:"1",commissionBasisPoints:0};
const rename={kind:"customer",operation:"rename",name:"ထိုးသား B",agentId:"1",targetId:"2"};
const result=(a,p)=>({scope:"directory_profile",status:"ok",state:"ready",action:a,issue:null,profile:p});
test("strict directory proposal arguments reject missing terms, forbidden changes and malformed inputs",()=>{
 for(const a of [agent,customer,rename,{kind:"agent",operation:"rename",name:"A",targetId:"2"}])assert.ok(validProfileAction(a));
 for(const a of [{...agent,rate:"0"},{...agent,rate:"9223372036854775808"},{...customer,commissionBasisPoints:10001},{...customer,commissionBasisPoints:1.5},
 {...customer,agentId:"0"},{...rename,commissionBasisPoints:0},{...rename,operation:"delete"},{...agent,phone:"x"},{...agent,name:" A"},{...agent,name:"A\nB"}, {...agent,name:"a".repeat(181)},{kind:"agent",operation:"create",name:"A"}])assert.ok(!validProfileAction(a),JSON.stringify(a));
});
test("profile result binds exact request; ready, rejected and unavailable are distinct; no saved result",()=>{
 const p={previousName:null,parentName:null,rate:"80",commissionBasisPoints:null};
 assert.deepEqual(validateProfileResult(result(agent,p),agent),result(agent,p));
 const ren={previousName:"ထိုးသား A",parentName:"ဒိုင် A",rate:null,commissionBasisPoints:500};
 assert.deepEqual(validateProfileResult(result(rename,ren),rename),result(rename,ren));
 for(const r of [result(agent,{...p,rate:"81"}),result(agent,{...p,contact:"secret"}),result(rename,{...ren,previousName:rename.name}),{...result(agent,p),state:"saved"},
 {...result(agent,p),action:{...agent,rate:"81"}},{...result(agent,p),state:"rejected",issue:"duplicate_name"}])assert.equal(validateProfileResult(r,r.action?.kind==="customer"?rename:agent),null);
 const rejected={...result(customer,null),state:"rejected",issue:"duplicate_name"};
 assert.deepEqual(validateProfileResult(rejected,customer),rejected);
 assert.deepEqual(validateProfileResult({scope:"directory_profile",status:"unavailable"},customer),{scope:"directory_profile",status:"unavailable"});
});
