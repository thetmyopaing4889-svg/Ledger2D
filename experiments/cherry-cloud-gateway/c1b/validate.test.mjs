import test from "node:test";
import assert from "node:assert/strict";
import {readFile} from "node:fs/promises";
import {dirname,join,basename} from "node:path";
import {fileURLToPath} from "node:url";
import {canFallback} from "../protocol.mjs";

const root=dirname(fileURLToPath(import.meta.url));
const catalog=JSON.parse(await readFile(join(root,"catalog.json"),"utf8"));
const fixtures=JSON.parse(await readFile(join(root,"fixtures.json"),"utf8"));
const ids=new Set(catalog.skills.map(s=>s.id));
const skillDocs=new Map();
const routing=JSON.parse(await readFile(join(root,"router-fixtures.json"),"utf8"));
function parseFrontmatter(source){
  const lines=source.replace(/\r\n/g,"\n").split("\n");
  assert.equal(lines[0],"---","SKILL.md must start with YAML frontmatter");
  const end=lines.indexOf("---",1);
  assert.ok(end>1,"SKILL.md must close YAML frontmatter");
  const head=lines.slice(1,end);
  const nameLine=head.find(x=>x.startsWith("name: "));
  const descLine=head.find(x=>x.startsWith("description: "));
  const metaIndex=head.indexOf("metadata:");
  assert.ok(nameLine&&descLine&&metaIndex>=0,"name, description and metadata required");
  const name=nameLine.slice(6).trim();
  const description=JSON.parse(descLine.slice("description: ".length));
  const metadata={};
  for(const line of head.slice(metaIndex+1)){
    if(!line.startsWith("  "))continue;
    const m=line.match(/^  ([a-z][a-z0-9_-]*): "([^"]*)"$/);
    assert.ok(m,"metadata values must be quoted strings");
    metadata[m[1]]=m[2];
  }
  return {name,description,metadata,body:lines.slice(end+1).join("\n")};
}

test("catalog is draft-only and contains unique known skill IDs",()=>{
  assert.equal(catalog.schemaVersion,1);
  assert.equal(catalog.runtimeEnabled,false);
  assert.equal(catalog.execution,"none");
  assert.equal(ids.size,catalog.skills.length);
  for(const skill of catalog.skills){
    assert.deepEqual(skill.toolIds,[]);
    assert.ok(Array.isArray(skill.applicability)&&skill.applicability.length>0);
    assert.equal(skill.path,`skills/${skill.id}/SKILL.md`);
  }
});

test("each skill follows the reviewed Agent Skills frontmatter/body contract",async()=>{
  for(const entry of catalog.skills){
    const file=join(root,entry.path);
    assert.equal(basename(file),"SKILL.md");
    const source=await readFile(file,"utf8");
    const parsed=parseFrontmatter(source);
    assert.equal(parsed.name,entry.id);
    assert.equal(parsed.name,basename(dirname(file)));
    assert.match(parsed.name,/^[a-z0-9]+(?:-[a-z0-9]+)*$/);
    assert.ok(parsed.name.length<=64);
    assert.ok(parsed.description.length>0&&parsed.description.length<=1024);
    assert.match(parsed.description,/use when/i);
    assert.equal(parsed.metadata.version,"0.1.2");
    assert.equal(parsed.description,entry.description);
    assert.equal(parsed.metadata.version,entry.version);
    assert.equal(parsed.metadata.stage,"c1b-synthetic-draft");
    assert.ok(parsed.body.trim().length>0);
    assert.ok(source.split("\n").length<500);
    assert.ok(Buffer.byteLength(source,"utf8")<=2400);
    for(const heading of ["## Applicability","## Procedure","## Examples","## Tool scope","## Gotchas","## References"])
      assert.ok(parsed.body.includes(heading),`${entry.id} missing ${heading}`);
    assert.match(parsed.body,/No tool IDs are enabled in C1b/);
    skillDocs.set(entry.id,parsed);
  }
});

test("fixtures are unique, synthetic development cases with valid skill IDs",()=>{
  assert.equal(fixtures.schemaVersion,1);
  assert.match(fixtures.scope,/Synthetic development only/);
  assert.equal(fixtures.cases.length,21);
  const caseIds=new Set();
  for(const c of fixtures.cases){
    assert.ok(!caseIds.has(c.id),`duplicate fixture ${c.id}`);
    caseIds.add(c.id);
    assert.equal(c.split,"development");
    for(const id of c.expected?.requiredSkills??[])assert.ok(ids.has(id),`unknown skill ${id}`);
    assert.ok(Array.isArray(c.expected?.criteria)||typeof c.expected?.fallback==="boolean"||typeof c.expected?.dispatch==="boolean");
    if(c.kind==="offline-tool-contract")assert.equal(c.offlineOnly,true);
  }
});

test("synthetic budget cases reject a request exceeding the stricter minute allowance",()=>{
  for(const c of fixtures.cases.filter(x=>x.kind==="offline-admission")){
    const i=c.input;
    assert.equal(c.expected.dispatch,false);
    assert.ok(i.estimatedInput+i.requestedOutput>Math.min(i.localMinuteRemaining,i.activeHeaderRemaining));
  }
});

test("fallback fixtures match the existing one-way safe fallback predicate",()=>{
  for(const c of fixtures.cases.filter(x=>x.kind==="offline-fallback")){
    const i=c.input;
    const eligible=canFallback({provider:i.provider,code:i.code,visible:i.visible,toolStarted:i.toolStarted,canceled:i.canceled,secondaryAllowed:i.secondaryAllowed});
    const remoteStateSafe=i.remoteState==="confirmed-pre-dispatch";
    assert.equal(eligible&&remoteStateSafe,c.expected.fallback,c.id);
  }
});

test("router draft has balanced positive and near-miss negative cases for each optional full skill",()=>{
  assert.equal(routing.schemaVersion,1);
  assert.equal(routing.cases.length,60);
  assert.equal(new Set(routing.cases.map(c=>c.id)).size,60);
  for(const id of ids){
    const rows=routing.cases.filter(c=>c.skillId===id);
    assert.equal(rows.length,20);
    for(const flag of [true,false]){
      assert.equal(rows.filter(c=>c.shouldTrigger===flag).length,10);
      assert.equal(rows.filter(c=>c.shouldTrigger===flag&&c.split==="development").length,7);
      assert.equal(rows.filter(c=>c.shouldTrigger===flag&&c.split==="validation-draft").length,3);
    }
    assert.equal(new Set(rows.map(c=>c.query)).size,20);
  }
  for(const c of routing.cases){
    assert.ok(ids.has(c.skillId));
    assert.ok(typeof c.query==="string"&&c.query.trim().length>0);
    assert.ok(typeof c.reason==="string"&&c.reason.trim().length>0);
    assert.equal(typeof c.shouldTrigger,"boolean");
  }
});
test("draft activation labels never grant tools or enable runtime",()=>{
  assert.equal(catalog.runtimeEnabled,false);
  for(const c of catalog.skills)assert.deepEqual(c.toolIds,[]);
  assert.match(routing.scope,/Never send labels\/reasons to provider/);
});
