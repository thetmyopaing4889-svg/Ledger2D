// C1c1.1: pure router. Used only by the optional injected C1c preparer; the default Worker does not import it.
// Trusted repository sources only. No filesystem, network, tools or runtime code execution.
export const SKILL_IDS=Object.freeze(["response-reasoning","context-resolution","verified-results"]);
export const SKILL_LIMITS=Object.freeze({
  fileBytes:2400,selectedBytes:4800,queryBytes:8000,
  contextTurns:8,contextTurnBytes:4000,contextBytes:12000
});
const bytes=value=>new TextEncoder().encode(value).length;
const fail=message=>{throw new Error(message);};
const check=(ok,message)=>{if(!ok)fail(message);};
const plain=v=>v!==null&&typeof v==="object"&&!Array.isArray(v);
const exactKeys=(v,keys)=>plain(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const headings=["Applicability","Procedure","Examples","Tool scope","Gotchas","References"];
const pathFor=id=>"skills/"+id+"/SKILL.md";
const compiledLibraries=new WeakSet();

function normalizeQuery(query){
  check(typeof query==="string"&&query.trim().length>0&&bytes(query)<=SKILL_LIMITS.queryBytes,"invalid_query");
  return query.normalize("NFC").toLowerCase().replace(/[\u200b\ufeff]/g,"").replace(/\s+/g," ").trim();
}

function normalizeConversationContext(context){
  if(context===undefined)context={};
  check(plain(context)&&(Object.keys(context).length===0||exactKeys(context,["recentTurns"])),"invalid_context");
  const recentTurns=Object.hasOwn(context,"recentTurns")?context.recentTurns:[];
  check(Array.isArray(recentTurns)&&recentTurns.length<=SKILL_LIMITS.contextTurns,"invalid_context_turns");
  const messages=[];
  let totalBytes=0;
  for(const turn of recentTurns){
    check(exactKeys(turn,["role","content"]),"invalid_context_turn");
    check(turn.role==="user"||turn.role==="assistant","invalid_context_role");
    check(typeof turn.content==="string"&&turn.content.trim().length>0&&!turn.content.includes("\u0000"),"invalid_context_content");
    const size=bytes(turn.content);
    check(size<=SKILL_LIMITS.contextTurnBytes,"context_turn_too_large");
    totalBytes+=size;
    check(totalBytes<=SKILL_LIMITS.contextBytes,"context_too_large");
    messages.push(Object.freeze({role:turn.role,content:turn.content}));
  }
  return Object.freeze({messages:Object.freeze(messages),bytes:totalBytes});
}

// Only the current user turn decides whether history is relevant. History text is
// never scanned as instructions or promoted to a system/developer role.
function needsConversationContext(q){
  const explicitReference=/(အဲဒါ|အဲဒီ|အဲ့ဒါ|အဲ့ဒီ|အဲ့ဟာ|အဲဒီဟာ|မနေ့ကဟာ|ဒီနေ့နဲ့|အရင်အတိုင်း|အရင်ပြော|အရင်က|အရင်အတည်ပြု|နောက်ကောင်|same as last time|that one|previous one|as discussed)/u.test(q);
  const continuation=/(ဆက်လုပ်|ဆက်သွား|ပြန်လုပ်|ပြန်စစ်|ပြန်ကြည့်|ပြန်ကြည့္|ပြန်ပြင်|အခုကော|အခုရော|ရပြီလား|ပြီးပြီလား|အဆင်ပြေလား|နောက်တစ်ဆင့်|နောက်တစ်ဆင့်|ဘာဆက်လုပ်|ဘယ်လိုဆက်လုပ်)/u.test(q);
  const correction=/(?:မဟုတ်ဘူး|မဟုတ်ပါ|မှားနေတယ်|အဲဒါမဟုတ်|အဲ့ဒါမဟုတ်).{0,50}(?:ပြင်|ပြောင်း|အစား)/u.test(q);
  const shortCommand=/^(?:(?:ဒါဆို|ဟုတ်ပြီ)\s*)?(?:လုပ်(?:ပါ|ကွာ|တော့)?|ပြင်(?:ပါ|ကွာ|တော့)?|စမ်း(?:ပါ|ကွာ)?|ကြည့်(?:ပါ|ကွာ)?|ကြည့္(?:ပါ|ကွာ)?|မင်းကြည့်|မင်းကြည့္)[။.!?]*$/u.test(q);
  return explicitReference||continuation||correction||shortCommand;
}

export function compileSkillLibrary(catalog,files){
  check(exactKeys(catalog,["schemaVersion","stage","runtimeEnabled","execution","skills"])&&
    catalog.schemaVersion===1&&catalog.stage==="c1b-synthetic-draft"&&
    catalog.runtimeEnabled===false&&catalog.execution==="none"&&Array.isArray(catalog.skills)&&
    catalog.skills.length===SKILL_IDS.length,"invalid_catalog");
  check(plain(files)&&Object.keys(files).length===SKILL_IDS.length,"invalid_sources");
  const library=Object.create(null);
  for(const entry of catalog.skills){
    check(exactKeys(entry,["id","description","version","path","toolIds","applicability"])&&
      SKILL_IDS.includes(entry.id)&&!Object.hasOwn(library,entry.id)&&
      entry.path===pathFor(entry.id)&&Object.hasOwn(files,entry.path)&&
      entry.version==="0.1.2"&&Array.isArray(entry.toolIds)&&entry.toolIds.length===0&&
      Array.isArray(entry.applicability)&&entry.applicability.length>0&&
      entry.applicability.every(x=>typeof x==="string"&&x.trim().length>0)&&
      typeof entry.description==="string"&&entry.description.length<=1024&&/use when/i.test(entry.description),"invalid_skill_entry");
    const source=files[entry.path];
    check(typeof source==="string"&&bytes(source)<=SKILL_LIMITS.fileBytes&&!source.includes("\u0000"),"invalid_skill_source");
    const lines=source.replace(/\r\n/g,"\n").split("\n");
    const header=["---","name: "+entry.id,"description: "+JSON.stringify(entry.description),"metadata:",
      '  version: "'+entry.version+'"','  stage: "c1b-synthetic-draft"',"---"];
    check(header.every((x,i)=>lines[i]===x),"invalid_frontmatter");
    const body=lines.slice(header.length).join("\n");
    check(body.trimStart().startsWith("# "+entry.id+"\n"),"invalid_skill_title");
    const found=[...body.matchAll(/^## (.+)$/gm)];
    check(found.length===headings.length&&found.every((x,i)=>x[1]===headings[i]),"invalid_skill_sections");
    const section=Object.create(null);
    for(let i=0;i<found.length;i++){
      const start=found[i].index+found[i][0].length;
      const end=i+1<found.length?found[i+1].index:body.length;
      section[headings[i]]=body.slice(start,end).trim();
      check(section[headings[i]].length>0,"empty_skill_section");
    }
    check(section["Tool scope"].startsWith("No tool IDs are enabled in C1b."),"invalid_tool_scope");
    const excerpt="Skill: "+entry.id+" (v"+entry.version+")\n"+section.Procedure+"\nCautions: "+section.Gotchas;
    check(bytes(excerpt)<=SKILL_LIMITS.fileBytes,"skill_excerpt_too_large");
    library[entry.id]=Object.freeze({id:entry.id,version:entry.version,description:entry.description,excerpt,excerptBytes:bytes(excerpt)});
  }
  check(SKILL_IDS.every(id=>Object.hasOwn(library,id)),"missing_skill");
  const result=Object.freeze(library);
  compiledLibraries.add(result);
  return result;
}

export function routeSkills(query,context){
  const q=normalizeQuery(query);
  const normalizedContext=normalizeConversationContext(context);
  const contextNeeded=needsConversationContext(q);
  const contextState=contextNeeded?(normalizedContext.messages.length?"available":"missing"):"not_needed";
  const signals=[];
  const mark=(id,reason)=>signals.push(Object.freeze({id,reason}));
  const social=/^(?:မင်္ဂလာပါ(?: သူငယ်ချင်း)?|ကျေးဇူးတင်ပါတယ်|hello|hi)[။.! ]*$/u.test(q);
  const explanation=/(ရှင်းပြ|အသေးစိတ်|အတိုချုံးပြော|အတိုချုံးဖြေ|အားသာချက်|အားနည်းချက်|ဘာကြောင့်|ဘာကြောင့်|trade.off|သုံးသပ်|အဆင့်လိုက်|အဆင့်လိုက်|ကွာတာ|ဆိုတာ.{0,40}ဘာလဲ|အဓိပ္ပါယ်|\bdefinition\b|\bwhat is\b|\bexplain\b|\bcompare\b)/u.test(q);
  const numeric=/[0-9၀-၉]/u.test(q);
  const evidence=/(\btotal\b|\brecord\b|\breceipt\b|\bprovisional\b|\bverified\b|\bsnapshot\b|\bresult\b|\bstatus\b|\blookup\b|စုစုပေါင်း|ရလဒ်|စာရင်း|မှတ်တမ်း)/u.test(q);
  const arithmetic=numeric&&(/[+×÷*=]/u.test(q)||/တိတိကျကျတွက်/u.test(q));
  const factualCheck=evidence&&(numeric||/(မပါဘူး|သုညလား|မတူဘူး|လား|ဘယ်လောက်|ပြောပါ|ရှာ|timeout|pending|summarize|အနှစ်ချုပ်|စစ်)/u.test(q));
  const conceptual=/(ဆိုတာ|အဓိပ္ပါယ်|ယေဘုယျ|ဘာလဲ)/u.test(q)&&!numeric&&!/(မတူဘူး|မပါဘူး|timeout|\breceipt\b|\bprovisional\b)/u.test(q);
  if(!social){
    if(explanation)mark("response-reasoning","explanation_signal");
    if(contextNeeded)mark("context-resolution","conversation_reference_or_continuation");
    if(arithmetic||(factualCheck&&!conceptual))mark("verified-results","concrete_result_signal");
  }
  const selectedIds=Object.freeze(signals.map(x=>x.id));
  return Object.freeze({
    selectedIds,signals:Object.freeze(signals),
    status:signals.length?"candidate":social?"core_only":"unknown",
    contextState,
    contextTurnCount:contextNeeded?normalizedContext.messages.length:0
  });
}

// Prepare only caller-supplied, bounded recent turns when the current query
// actually depends on them. Keep original user/assistant roles; never accept
// system/developer/tool roles. Caller must not promote this history to policy.
export function prepareConversationContext(query,context){
  const q=normalizeQuery(query);
  const normalized=normalizeConversationContext(context);
  const needed=needsConversationContext(q);
  const included=needed&&normalized.messages.length>0;
  const messages=included?normalized.messages:Object.freeze([]);
  return Object.freeze({
    needed,
    state:needed?(included?"available":"missing"):"not_needed",
    included,
    messages,
    bytes:included?normalized.bytes:0,
    trustBoundary:"untrusted_user_assistant_conversation_context"
  });
}

export function assembleSkillText(library,selectedIds){
  check(compiledLibraries.has(library),"uncompiled_library");
  check(Array.isArray(selectedIds)&&selectedIds.length<=SKILL_IDS.length&&
    new Set(selectedIds).size===selectedIds.length&&selectedIds.every(id=>SKILL_IDS.includes(id)),"invalid_selection");
  const ids=SKILL_IDS.filter(id=>selectedIds.includes(id));
  const text=ids.map(id=>library[id].excerpt).join("\n\n");
  const usedBytes=bytes(text);
  check(usedBytes<=SKILL_LIMITS.selectedBytes,"selected_skill_budget_exceeded");
  return Object.freeze({ids:Object.freeze(ids),text,bytes:usedBytes});
}
