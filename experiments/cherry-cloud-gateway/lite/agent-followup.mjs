// v17 only. Recognize bounded edits to an existing, scoped agent request.
// Nothing in this module chooses a tool, sends a request or stores history.
const named=/^(?:[“"]([^”"\n]+)[”"]|#([0-9၀-၉]+)|([^\s၊။“”"#]+))$/u;
function selector(s){
 const m=s.trim().match(named);
 if(!m)return null;
 if(m[2])return {id:m[2].replace(/[၀-၉]/gu,c=>String(c.charCodeAt(0)-0x1040))};
 if(m[3]&&/^(?:ကို$|ဘယ်|မသိ|တစ်|နောက်တစ်)|ဒိုင်|ထိုးသား|အကုန်|အားလုံး|တိုင်း|မဟုတ်|မလို|မပြ|အစား|အခြား|နဲ့|ရဲ့|မနက်|ညနေ|ပွဲ|မနေ့|ဒီနေ့|စာရင်း|ရှင်းတမ်း|ကော်မရှင်|[0-9၀-၉]/u.test(m[3]))return null;
 return {name:m[1]??m[3]};
}

export function agentDelta(text){
 if(text.length>320)return null;
 const s=text.trim().replace(/^(?:ဒါဆိုရင်|ဒါဆို|အဲဒါဆို)\s*/u,"").replace(/[။?၊\s]+$/u,"");
 const q=s.replace(/[\s\u200b]+/gu,"");
 const view=q.match(/^(အသားတင်ကော်မရှင်|ပြန်ပေးကော်မရှင်|ကော်မရှင်ပြန်ပေး|အစီရင်ခံစာ|ဒိုင်အစီရင်ခံစာ|ဒိုင်စာရင်း)(?:ကို)?(?:ကော|ရော|ကလဲ|ကလည်း|ပြန်ပြ|ပြ|ကြည့်|ကြည့်|စစ်)(?:ပေး)?(?:ပါ)?(?:ဦး|ဦး|နော်|ကွာ)?$/u);
 if(view)return {view:view[1].includes("ကော်မရှင်")?"COMMISSION":"REPORT"};
 const pair=s.match(/^(ဒိုင်\s*)?(.+?)\s*နဲ့\s*နှိုင်းယှဉ်(?:ပြီး)?\s*(?:ပြ|ကြည့်|ကြည့်)?(?:ပေး)?(?:ပါ)?(?:ဦး|ဦး|နော်|ကွာ)?$/u);
 if(pair&&(pair[1]||/^ကို[^\s]/u.test(pair[2]))){
  const peer=selector(pair[2]);
  if(peer)return {peer};
 }
 const swap=s.match(/^ဒိုင်\s*(.+?)\s+ကို\s*ပြောင်း(?:ပြီး)?\s*(?:ကြည့်|ကြည့်|ပြ)?(?:ပေး)?(?:ပါ)?(?:ဦး|ဦး|နော်|ကွာ)?$/u);
 if(swap){
  const value=selector(swap[1]);
  if(value)return {field:"agent",value,replace:true,swap:true};
 }
 const customer=s.match(/^ထိုးသား\s*(.+?)\s*ရဲ့\s*ရှင်းတမ်း(?:ကို)?\s*(?:ပြ|ကြည့်|ကြည့်|စစ်)(?:ပေး)?(?:ပါ)?(?:ဦး|ဦး|နော်|ကွာ)?$/u);
 if(customer){
  const value=selector(customer[1]);
  if(value)return {field:"customer",value,statement:true,replace:true};
 }
 // A pair needs the name as well as the ID to know which side was selected.
 const choice=s.match(/^ဒိုင်\s*(.+?)\s+(#[0-9၀-၉]+)\s*(?:ပါ|ပဲ|ကိုပြောတာ)?$/u);
 if(choice){
  const name=selector(choice[1])?.name;
  if(name)return {choice:{...selector(choice[2]),selectedName:name}};
 }
 return null;
}

export function comparisonAdvice(f,steps,ids){
 if(!f?.peer)return "";
 const wait=" No verified pair of totals yet. Do not give a difference or rank. Explain any missing evidence.";
 if(!ids)return wait;
 const pair=ids.map(id=>steps.findIndex(s=>s.result?.scope==="agent_report"&&s.action.agentId===id));
 // Never reuse a total across a later identity check or failed read.
 if(pair.includes(-1)||steps.slice(Math.min(...pair)+1).some(s=>
    ["directory_identity","compound_read","session_summary"].includes(s.result?.scope)||
    s.result?.scope==="agent_report"&&s.result.status!=="ok"))return wait;
 const [a,b]=pair.map(i=>steps[i].result);
 if([a,b].some(r=>r.status!=="ok"||r.action.view!==f.view||r.action.start!==f.range.start||
    r.action.end!==f.range.end||(r.action.session??"BOTH")!==(f.session??"BOTH")))return wait;
 const order=" Compare tool "+(pair[0]+1)+" then tool "+(pair[1]+1)+" in user order. Keep amounts separate. Never offset payments.";
 // Only validated integer strings from the two current receipts enter arithmetic.
 // No names, IDs, raw totals or text from the phone are promoted to instructions.
 const net=f.view==="COMMISSION";
 if([a,b].some(r=>net?(!r.rows||r.conflicts||r.orphans||r.confirmed!==r.rows):(!r.draws||r.pending)))
  return order+" Incomplete coverage. Describe each result and its limits separately. No difference, ranking or final settlement.";
 const keys=net?["gross","rebate","net"]:["stake","commission","payout","userReceives","userPays"];
 const gaps=keys.map(k=>k+"="+(BigInt(a[k])-BigInt(b[k])).toString()).join(", ");
 return order+" Exact differences (first minus second): "+gaps+". Positive means first higher, negative means second higher, zero means equal. Show only requested fields.";
}
