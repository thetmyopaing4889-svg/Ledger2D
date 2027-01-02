// Isolated replay of two fictional rate questions. No networking or live ledger.
import {readFileSync} from 'node:fs';
import {isDeepStrictEqual} from 'node:util';
import {pathToFileURL} from 'node:url';
import {rateTurn} from './rate-turn.mjs';

export async function replayRate(key,rows) {
  if(!Array.isArray(rows)||rows.length>2)throw Error('invalid capture count');
  let next=0,pending=null,invalid=false;
  const report=await rateTurn({key,mode:'nativeControl',preference:'gemma',
    transport:async (body,provider)=>{
      if(provider!=='cloudflare'||pending||invalid){invalid=true;throw Error('unexpected route')}
      if(next===rows.length){
        pending=structuredClone(body);
        throw Error('capture needed');
      }
      const row=rows[next++];
      if(!isDeepStrictEqual(row?.body,body)||typeof row.stream!=='string'||
          Buffer.byteLength(row.stream)>262144||!Number.isSafeInteger(row.elapsedMs)||row.elapsedMs<0){
        invalid=true;
        throw Error('invalid capture');
      }
      return new Response(row.stream,{headers:{'content-type':'text/event-stream'}});
    }});
  if(invalid||next!==rows.length)throw Error('mismatched or unused capture');
  // A missing capture is never an observed upstream failure or token charge.
  if(pending)return {stage:rows.length?'answer':'dispatch',pending};
  return {report,captureMs:rows.map(r=>r.elapsedMs)};
}
if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
  console.log(JSON.stringify(await replayRate(process.argv[2],JSON.parse(readFileSync(0,'utf8')))));
}
