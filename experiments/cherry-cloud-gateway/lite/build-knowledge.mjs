// Build-time only. Verify the existing Build 2205 pins before creating a private module.
import {readFileSync,writeFileSync} from "node:fs";
import {createHash} from "node:crypto";
import {CONTEXT_CORPUS} from "../c1f/context-corpus-pins.mjs";
import {keys} from "./search.mjs";
const hash=(alg,b)=>createHash(alg).update(b).digest("hex");
const docs=Object.entries(CONTEXT_CORPUS), chunks=[], index=Object.create(null);
let bytes=0;
for(const [id,[blob,review,size,pins]] of docs){
 const b=readFileSync(new URL("../../../docs/cherry-knowledge-2205/"+id+".md",import.meta.url));
 if(b.length!==size||hash("sha1",Buffer.concat([Buffer.from("blob "+size+"\0"),b]))!==blob)throw Error("document pin "+id);
 bytes+=size;let offset=0;
 for(const [start,end,first,last,digest] of pins){
  const c=b.subarray(start,end);
  if(start!==offset||end<=start||end>size||hash("sha256",c)!==digest)throw Error("chunk pin "+id);
  offset=end;const row={doc:id,lines:[first,last],review,text:new TextDecoder("utf-8",{fatal:true}).decode(c)};
  const n=chunks.length;chunks.push(row);
  for(const k of new Set([...keys(id.replaceAll("-"," ")),...keys(row.text)]))(index[k]??=[]).push(n);
 }
 if(offset!==size)throw Error("coverage "+id);
}
if(docs.length!==53||chunks.length!==637||bytes!==588207)throw Error("corpus inventory");
writeFileSync(new URL("./knowledge.generated.mjs",import.meta.url),"// Generated from pinned corpus; private Worker module.\nexport const chunks="+JSON.stringify(chunks)+";\nexport const index="+JSON.stringify(index)+";\n");
console.log("Lite Knowledge "+docs.length+" documents, "+chunks.length+" chunks, "+bytes+" bytes verified.");
