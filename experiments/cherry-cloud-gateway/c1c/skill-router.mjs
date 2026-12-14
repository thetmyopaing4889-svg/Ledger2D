// C1c1: isolated, pure prototype. Not imported by gateway/protocol/security.
// Trusted repository sources only. No filesystem, network, tools or runtime code execution.
export const SKILL_IDS=Object.freeze(["response-reasoning","context-resolution","verified-results"]);
export const SKILL_LIMITS=Object.freeze({fileBytes:2400,selectedBytes:4800,queryBytes:8000});
const bytes=value=>new TextEncoder().encode(value).length;
const fail=message=>{throw new Error(message);};
const check=(ok,message)=>{if(!ok)fail(message);};
const plain=v=>v!==null&&typeof v==="object"&&!Array.isArray(v);
const exactKeys=(v,keys)=>plain(v)&&Object.keys(v).length===keys.length&&keys.every(k=>Object.hasOwn(v,k));
const headings=["Applicability","Procedure","Examples","Tool scope","Gotchas","References"];
const pathFor=id=>`skills/${id}/SKILL.md`;
const compiledLibraries=new WeakSet();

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
    const header=["---",`name: ${entry.id}`,`description: ${JSON.stringify(entry.description)}`,"metadata:",`  version: "${entry.version}"`,'  stage: "c1b-synthetic-draft"',"---"];
    check(header.every((x,i)=>lines[i]===x),"invalid_frontmatter");
    const body=lines.slice(header.length).join("\n");
    check(body.trimStart().startsWith(`# ${entry.id}\n`),"invalid_skill_title");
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
    // Explicit projection; do not inject authoring metadata, references, test examples,
    // other sections or file paths. Source text is reviewed in version control.
    const excerpt=`Skill: ${entry.id} (v${entry.version})\n${section.Procedure}\nCautions: ${section.Gotchas}`;
    check(bytes(excerpt)<=SKILL_LIMITS.fileBytes,"skill_excerpt_too_large");
    library[entry.id]=Object.freeze({id:entry.id,version:entry.version,description:entry.description,excerpt,excerptBytes:bytes(excerpt)});
  }
  check(SKILL_IDS.every(id=>Object.hasOwn(library,id)),"missing_skill");
  const result=Object.freeze(library);
  compiledLibraries.add(result);
  return result;
}

// This is a conservative candidate, NOT a language model or a correctness classifier.
// Unicode normalization is used only for matching; original message remains unchanged.
export function routeSkills(query){
  check(typeof query==="string"&&query.trim().length>0&&bytes(query)<=SKILL_LIMITS.queryBytes,"invalid_query");
  const q=query.normalize("NFC").toLowerCase().replace(/[\u200b\ufeff]/g,"").replace(/\s+/g," ").trim();
  const signals=[];
  const mark=(id,reason)=>signals.push(Object.freeze({id,reason}));
  const social=/^(?:မင်္ဂလာပါ(?: သူငယ်ချင်း)?|ကျေးဇူးတင်ပါတယ်|hello|hi)[။.! ]*$/u.test(q);
  const explanation=/(ရှင်းပြ|အသေးစိတ်|အတိုချုံးပြော|အားသာချက်|အားနည်းချက်|ဘာကြောင့်|ဘာကြောင့်|trade.off|သုံးသပ်|အဆင့်လိုက်|အဆင့်လိုက်|ကွာတာ|\bexplain\b|\bcompare\b)/u.test(q);
  const reference=/(အဲဒါ|အဲဒီ|အဲ့ဒါ|မနေ့က|ဒီနေ့နဲ့|အရင်အတိုင်း|အရင်ပြော|အရင်က|အရင်အတည်ပြု|ပြန်စစ်|နောက်ကောင်|ဒီတစ်ခါပဲ|မဟုတ်ဘူး.{0,30}ပြင်|same as last time)/u.test(q);
  const numeric=/[0-9၀-၉]/u.test(q);
  const evidence=/(\btotal\b|\breceipt\b|\bprovisional\b|\bverified\b|\bsnapshot\b|\bresult\b|\bstatus\b|\blookup\b|စုစုပေါင်း|ရလဒ်|စာရင်း)/u.test(q);
  const arithmetic=numeric&&(/[+×÷*=]/u.test(q)||/တိတိကျကျတွက်/u.test(q));
  const factualCheck=evidence&&(numeric||/(မပါဘူး|သုညလား|မတူဘူး|လား|ဘယ်လောက်|ပြောပါ|ရှာ|timeout|pending|summarize|စစ်)/u.test(q));
  // General explanations about a concept do not require a result skill just
  // because they mention a technical word. Never suppress concrete evidence.
  const conceptual=/(ဆိုတာ|အဓိပ္ပါယ်|ယေဘုယျ|ဘာလဲ)/u.test(q)&&!numeric&&!/(မတူဘူး|မပါဘူး|timeout|\breceipt\b|\bprovisional\b)/u.test(q);
  if(!social){
    if(explanation)mark("response-reasoning","explanation_signal");
    if(reference)mark("context-resolution","reference_signal");
    if(arithmetic||(factualCheck&&!conceptual))mark("verified-results","concrete_result_signal");
  }
  const selectedIds=Object.freeze(signals.map(x=>x.id));
  return Object.freeze({selectedIds,signals:Object.freeze(signals),status:signals.length?"candidate":social?"core_only":"unknown"});
}

export function assembleSkillText(library,selectedIds){
  check(compiledLibraries.has(library),"uncompiled_library");
  check(Array.isArray(selectedIds)&&selectedIds.length<=SKILL_IDS.length&&
    new Set(selectedIds).size===selectedIds.length&&selectedIds.every(id=>SKILL_IDS.includes(id)),"invalid_selection");
  // Deterministic canonical order even if callers supply a different order.
  const ids=SKILL_IDS.filter(id=>selectedIds.includes(id));
  const text=ids.map(id=>library[id].excerpt).join("\n\n");
  const usedBytes=bytes(text);
  check(usedBytes<=SKILL_LIMITS.selectedBytes,"selected_skill_budget_exceeded");
  return Object.freeze({ids:Object.freeze(ids),text,bytes:usedBytes});
}
