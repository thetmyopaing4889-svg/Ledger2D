import test from "node:test";
import assert from "node:assert/strict";
import {readFile} from "node:fs/promises";
import {compileSkillLibrary,routeSkills,assembleSkillText,SKILL_IDS,SKILL_LIMITS} from "./skill-router.mjs";
const read=path=>readFile(new URL("../c1b/"+path,import.meta.url),"utf8");
const catalog=JSON.parse(await read("catalog.json"));
const files=Object.fromEntries(await Promise.all(catalog.skills.map(async s=>[s.path,await read(s.path)])));
const routing=JSON.parse(await read("router-fixtures.json"));
const library=compileSkillLibrary(catalog,files);

test("compile exact reviewed library; only procedure and cautions are projected",()=>{
  assert.deepEqual(Object.keys(library),SKILL_IDS);
  assert.ok(Object.isFrozen(library));
  for(const id of SKILL_IDS){
    const s=library[id];
    assert.equal(s.version,"0.1.2");
    assert.ok(Object.isFrozen(s));
    assert.ok(s.excerptBytes<=SKILL_LIMITS.fileBytes);
    assert.match(s.excerpt,/^Skill: /);
    assert.match(s.excerpt,/Cautions: /);
    assert.doesNotMatch(s.excerpt,/## (Examples|References|Tool scope)|https:\/\/|\.\.\/|metadata:/);
  }
});
test("reject unknown, duplicate, path traversal, tool enablement and version changes",()=>{
  for(const mutate of [
    x=>x.skills[0].id="unknown",x=>x.skills[1]=structuredClone(x.skills[0]),
    x=>x.skills[0].path="../protocol.mjs",x=>x.skills[0].toolIds=["arbitrary"],
    x=>x.runtimeEnabled=true,x=>x.skills[0].version="0.1.3",
    x=>x.skills[0].extra="unexpected",x=>x.skills[0].description="",
  ]){
    const x=structuredClone(catalog);mutate(x);
    assert.throws(()=>compileSkillLibrary(x,files));
  }
});
test("reject missing or additional sources, mutated frontmatter, section and oversize",()=>{
  const path=catalog.skills[0].path;
  const missing={...files};delete missing[path];
  assert.throws(()=>compileSkillLibrary(catalog,missing));
  assert.throws(()=>compileSkillLibrary(catalog,{...files,"extra.md":"x"}));
  for(const bad of [
    files[path].replace("name: response-reasoning","name: context-resolution"),
    files[path].replace("## Procedure","## Other"),
    files[path].replace("No tool IDs are enabled in C1b.","Tools enabled."),
    files[path]+"\n"+"x".repeat(2400),
    files[path].replace('  version: "0.1.2"','  version: "0.1.2"\n  other: "x"')
  ])assert.throws(()=>compileSkillLibrary(catalog,{...files,[path]:bad}));
});
test("selected excerpts are deterministic, bounded and cannot invent skills",()=>{
  const none=assembleSkillText(library,[]);
  assert.deepEqual(none,{ids:[],text:"",bytes:0});
  const all=assembleSkillText(library,[...SKILL_IDS].reverse());
  assert.deepEqual(all.ids,SKILL_IDS);
  assert.equal(all.bytes,Buffer.byteLength(all.text,"utf8"));
  assert.ok(all.bytes<=SKILL_LIMITS.selectedBytes);
  assert.throws(()=>assembleSkillText(library,["../protocol.mjs"]));
  assert.throws(()=>assembleSkillText(library,[SKILL_IDS[0],SKILL_IDS[0]]));
  assert.throws(()=>assembleSkillText({...library},[SKILL_IDS[0]]));
});
test("router core-only, unknown, clear and multi-label cases; no query echoed",()=>{
  assert.equal(routeSkills("မင်္ဂလာပါ").status,"core_only");
  assert.equal(routeSkills("xyz random").status,"unknown");
  assert.deepEqual(routeSkills("အဲဒါ အသေးစိတ်ရှင်းပြပါ").selectedIds,["response-reasoning","context-resolution"]);
  assert.ok(routeSkills("1250 + 3750 တွက်ပါ").selectedIds.includes("verified-results"));
  assert.ok(!routeSkills("Verification ဆိုတာ ရှင်းပြပါ").selectedIds.includes("verified-results"));
  assert.ok(!routeSkills("Context window ဆိုတာ ရှင်းပြပါ").selectedIds.includes("context-resolution"));
  assert.deepEqual(routeSkills("မင်္ဂလာပါ\u200b").selectedIds,[]);
  assert.throws(()=>routeSkills(""));
  assert.throws(()=>routeSkills("က".repeat(3000)));
  const x=routeSkills("အဲဒါ ဆက်လုပ်");
  assert.ok(!JSON.stringify(x).includes("အဲဒါ"));
  assert.ok(Object.isFrozen(x.selectedIds));
});
test("report target-specific routing draft outcomes, not a release score",t=>{
  const results=[];
  for(const c of routing.cases){
    const result=routeSkills(c.query);
    const actual=result.selectedIds.includes(c.skillId);
    results.push({id:c.id,skillId:c.skillId,split:c.split,expected:c.shouldTrigger,actual,unknown:result.status==="unknown"});
    assembleSkillText(library,result.selectedIds);
  }
  assert.equal(results.length,60);
  for(const skill of SKILL_IDS){
    for(const split of ["development","validation-draft"]){
      const rows=results.filter(x=>x.skillId===skill&&x.split===split);
      const counts={tp:0,tn:0,fp:0,fn:0,unknown:0};
      for(const x of rows){
        counts[x.expected?(x.actual?"tp":"fn"):(x.actual?"fp":"tn")]++;
        if(x.unknown)counts.unknown++;
      }
      t.diagnostic(JSON.stringify({skill,split,...counts,misses:rows.filter(x=>x.actual!==x.expected).map(x=>x.id)}));
    }
  }
  // No accuracy threshold approved yet; same-author labels are not held-out.
  // The report intentionally exposes every mismatch instead of masking it.
});
