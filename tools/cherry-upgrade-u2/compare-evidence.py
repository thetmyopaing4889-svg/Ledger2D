"""Compare the actual U0/U1 CI artifacts; report rather than hide nonidentical metadata."""
import collections
import difflib
import hashlib
import json
import re
import sys
from pathlib import Path

before, after, out = map(Path,sys.argv[1:4])
out.mkdir(parents=True,exist_ok=True)
def read(root,name): return (root/name).read_text()
def load(root,name): return json.loads(read(root,name))
def write(name,value): (out/name).write_text(json.dumps(value,indent=2,sort_keys=True)+"\n")
def diff(name,a,b):
    (out/name).write_text("".join(difflib.unified_diff(a.splitlines(True),b.splitlines(True),fromfile="U0",tofile="U1")))

for folder,phase,commit in [(before,"U0","cf511bbf7529d5950ee23a6f6e9775d6a02b0240"),(after,"U1","b89d27e7ddf63a07c13993815ef2ad680af61977")]:
    s=load(folder,"summary.json")
    assert s["phase"]==phase and s["room"][0]["identityHash"]=="f7f0591b665422f0a59a6150dcdbfe98"
    assert s["debug"]["test_cases"]==1384 and s["release"]["test_cases"]==1381
    assert all(s[v]["passed"]==s[v]["test_cases"] for v in ("debug","release"))
    if phase=="U0": assert read(folder,"commit.txt").strip()==commit
    assert hashlib.sha256((folder/"room-v14-0.json").read_bytes()).hexdigest()=="9902a84e02245cd8dc310670f6a6aef52427e98cca876de99c1a5d147bbb7037"

report={"test_coverage":{},"dependencies":{},"lint":{},"apk_inventory":{},"formula_audit":{}}
# These groups are labels for existing test cases, not claims of full device coverage.
groups={
 "database/backup":r"Backup|Restore|Migration|Room",
 "ledger/commission/risk":r"Commission|Rebate|Risk|Ledger|Statement|Settlement|Limit|Calculator",
 "quick_entry":r"Parser|SmartInput|DirectEntry|QuickEntry|FormatExpansion|Validation",
 "capture":r"Capture|Messenger|Viber|Import|Permission|Review|OrbPosition|SmartSetup",
 "live/history":r"Live|History|SetSnapshot|SetMorning|WinningNumber|DrawSchedule|ClosedDay",
 "analysis/research":r"Analysis|Research|BetterData|Discovery|CherryV[23]|Success|Rule|MathStreak",
 "ui/profile/export":r"Home|Premium|Typography|Profile|Voucher|Presentation|Jpeg|Chrome|Layout|Ui|Animation"
}
for v in ("debug","release"):
    a,b=load(before,f"test-cases-{v}.json"),load(after,f"test-cases-{v}.json")
    assert a==b and all(row[2]=="passed" for row in b)
    report["test_coverage"][v]={g:sum(bool(re.search(p,row[0],re.I)) for row in b) for g,p in groups.items()}
    assert all(report["test_coverage"][v].values())
    lintname=f"lint-results-{v}-issues.json"
    x,y=load(before,lintname),load(after,lintname)
    k=lambda q:(q["id"],q["severity"],q["message"])
    add=collections.Counter(map(k,y))-collections.Counter(map(k,x))
    remove=collections.Counter(map(k,x))-collections.Counter(map(k,y))
    assert not any(q["severity"] in ("Error","Fatal") for q in y)
    report["lint"][v]={"before":len(x),"after":len(y),"added":[[*a,n] for a,n in sorted(add.items())],"removed":[[*a,n] for a,n in sorted(remove.items())]}
    write(f"{v}-lint-delta.json",report["lint"][v])
    for kind in ("manifest","badging","resources","permissions"):
        a,b=read(before,f"{v}-{kind}.txt"),read(after,f"{v}-{kind}.txt")
        diff(f"{v}-{kind}.diff",a,b)
        if kind=="permissions": assert a==b
    a,b=load(before,f"{v}-apk-entries.json"),load(after,f"{v}-apk-entries.json")
    def entries(rows,prefix): return {x["name"]:(x["size"],x["crc"]) for x in rows if x["name"].startswith(prefix)}
    native_a,native_b=entries(a,"lib/"),entries(b,"lib/")
    assets_a,assets_b=entries(a,"assets/"),entries(b,"assets/")
    assert native_a==native_b, f"{v} native ZIP inventory changed; investigate"
    assert assets_a==assets_b, f"{v} bundled assets changed; investigate"
    report["apk_inventory"][v]={"native_entries":len(native_b),"asset_entries":len(assets_b),"native_and_asset_crc_inventory_equal":True}
    fa,fb=read(before,f"formula-audit-{v}.txt"),read(after,f"formula-audit-{v}.txt")
    diff(f"{v}-formula-audit.diff",fa,fb)
    report["formula_audit"][v]={"before_lines":len(fa.splitlines()),"after_lines":len(fb.splitlines()),"exact_text_equal":fa==fb}

# Gradle dependency text includes constraints, repeated branches and selected versions.
# Preserve full raw diff and parsed coordinate/version sets; a delta is not itself a regression.
def coordinates(s):
    result=collections.defaultdict(set)
    for line in s.splitlines():
        m=re.search(r"(?:\+---|\\---)\s+([\w.\-]+):([\w.\-]+):([^\s]+)(?:\s+->\s+([^\s]+))?",line)
        if m: result[m[1]+":"+m[2]].add(m[4] or m[3])
    return {k:sorted(v) for k,v in result.items()}
for cfg in ("debugCompileClasspath","debugRuntimeClasspath","releaseCompileClasspath","releaseRuntimeClasspath","debugUnitTestRuntimeClasspath","releaseUnitTestRuntimeClasspath"):
    name=f"deps-{cfg}.txt"
    a,b=read(before,name),read(after,name)
    assert not re.search(r"\bFAILED\b",b), f"Unresolved dependency in {cfg}"
    x,y=coordinates(a),coordinates(b)
    assert x and y,f"Missing dependency coordinates: {cfg}"
    report["dependencies"][cfg]={k:{"before":x.get(k,[]),"after":y.get(k,[])} for k in sorted(x.keys()|y.keys()) if x.get(k)!=y.get(k)}
    diff(f"{cfg}.diff",a,b)
write("u2-comparison.json",report)
# Keep compact summary in CI logs; detailed lint, manifests, dependency and formula diffs remain in artifact.
print("CHERRY_U2_AUDIT",json.dumps({"test_coverage":report["test_coverage"],"dependencies":{k:len(v) for k,v in report["dependencies"].items()},"lint":{k:{x:y for x,y in v.items() if x in ("before","after")} for k,v in report["lint"].items()},"apk_inventory":report["apk_inventory"],"formula_audit":report["formula_audit"]},sort_keys=True))
