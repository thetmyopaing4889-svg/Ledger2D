"""Compile/package evidence only. Never initialize the runtime or include a model."""
import hashlib, json, os, re, subprocess, sys, tempfile, zipfile
from pathlib import Path

evidence = Path("ai-evidence")
evidence.mkdir(exist_ok=True)
def digest(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()
def write(name, obj):
    (evidence / name).write_text(json.dumps(obj, indent=2, sort_keys=True)+"\n")
def run(args):
    return subprocess.run([str(x) for x in args], text=True, stdout=subprocess.PIPE,
                          stderr=subprocess.STDOUT)
def inspect_apk(path):
    assert path.is_file(), path
    sdk = Path(os.environ.get("ANDROID_HOME") or os.environ["ANDROID_SDK_ROOT"])
    align = sorted(sdk.glob("build-tools/*/zipalign"))[-1]
    check = run([align,"-c","-P","16","4",path])
    out = {"bytes":path.stat().st_size,"sha256":digest(path),
           "zipalign16_exit":check.returncode,"zipalign16_output":check.stdout,"native":{}}
    with zipfile.ZipFile(path) as z, tempfile.TemporaryDirectory() as d:
        assert not any(n.lower().endswith((".litertlm",".gguf",".task",".safetensors")) for n in z.namelist())
        for n in z.namelist():
            if not (n.startswith("lib/") and n.endswith(".so")): continue
            data=z.read(n)
            f=Path(d)/"native.so"
            f.write_bytes(data)
            r=run(["readelf","-lW",f])
            assert r.returncode==0,(n,r.stdout)
            load=[int(line.split()[-1],0) for line in r.stdout.splitlines()
                  if line.strip().startswith("LOAD ")]
            assert load,n
            out["native"][n]={"sha256":hashlib.sha256(data).hexdigest(),"bytes":len(data),
                              "load_alignments":load,"elf16":min(load)>=16384}
    return out

def standalone():
    root=Path.home()/".gradle/caches/modules-2/files-2.1/com.google.ai.edge.litertlm/litertlm-android/0.18.0"
    aars=list(root.rglob("*.aar"))
    assert len(aars)==1,aars
    aar=aars[0]
    with zipfile.ZipFile(aar) as z:
        names=z.namelist()
        assert "classes.jar" in names
        libs=[n for n in names if n.startswith("jni/") and n.endswith(".so")]
        assert any(n.startswith("jni/arm64-v8a/") for n in libs)
        result={"runtime":"0.18.0","aar_sha256_observed":digest(aar),"aar_bytes":aar.stat().st_size,
                "native":libs,"license_entries":[n for n in names if "license" in n.lower() or "notice" in n.lower()],
                "aar_metadata":z.read("META-INF/com/android/build/gradle/aar-metadata.properties").decode() if "META-INF/com/android/build/gradle/aar-metadata.properties" in names else None,
                "device_tested":False}
    write("runtime-aar.json",result)
    for p in root.rglob("*.pom"):
        (evidence/"runtime-pom.xml").write_bytes(p.read_bytes())
    apk=inspect_apk(Path("experiments/cherry-ai-probe/app/build/outputs/apk/debug/app-debug.apk"))
    assert any(n.startswith("lib/arm64-v8a/") for n in apk["native"])
    write("standalone-apk.json",apk)

def overlay():
    p=Path("app/build.gradle.kts")
    original=p.read_text()
    anchor="\ndependencies {\n"
    assert original.count(anchor)==1
    p.write_text(original.replace(anchor,anchor+'    implementation("com.google.ai.edge.litertlm:litertlm-android:0.18.0")\n',1))
    probe=Path("experiments/cherry-ai-probe/app/src/main/java/com/myanmar/cherry/aiprobe/ProbeActivity.kt").read_text()
    assert probe.count("internal object RuntimeApiContract {")==1
    dest=Path("app/src/main/java/com/myanmar/ledger2d/ai/compatibility/RuntimeApiContract.kt")
    assert not dest.exists()
    dest.parent.mkdir(parents=True,exist_ok=True)
    dest.write_text("package com.myanmar.ledger2d.ai.compatibility\n\n"
                    +"import com.google.ai.edge.litertlm.Backend\nimport com.google.ai.edge.litertlm.Engine\nimport com.google.ai.edge.litertlm.EngineConfig\n\n"
                    +"// Compile-only. No caller, initializer, model, UI, service or permission changes.\n"
                    +"internal object RuntimeApiContract {"+probe.split("internal object RuntimeApiContract {",1)[1])
    (evidence/"temporary-contract.kt").write_text(dest.read_text())
    (evidence/"build-overlay.diff").write_text(run(["git","diff","--","app/build.gradle.kts"]).stdout)

def compare():
    original=Path("u1/upgrade-evidence")
    current=Path("upgrade-evidence")
    before=json.loads((original/"summary.json").read_text())
    after=json.loads((current/"summary.json").read_text())
    checks={}
    for v,count in (("debug",1384),("release",1381)):
        checks[v+"_tests_exact"]=json.loads((original/f"test-cases-{v}.json").read_text())==json.loads((current/f"test-cases-{v}.json").read_text())
        checks[v+"_test_count"]=after[v]["passed"]==count and all(after[v][k]==0 for k in ("failure","error","skipped"))
        checks[v+"_permissions_exact"]=set((original/f"{v}-permissions.txt").read_text().splitlines())==set((current/f"{v}-permissions.txt").read_text().splitlines())
        old_entries=json.loads((original/f"{v}-apk-entries.json").read_text())
        new_entries=json.loads((current/f"{v}-apk-entries.json").read_text())
        old_native={x["name"]:(x["size"],x["crc"]) for x in old_entries if x["name"].startswith("lib/")}
        new_native={x["name"]:(x["size"],x["crc"]) for x in new_entries if x["name"].startswith("lib/")}
        checks[v+"_existing_native_unchanged"]=all(new_native.get(k)==val for k,val in old_native.items())
        checks[v+"_new_arm64_native"]=any(n.startswith("lib/arm64-v8a/") and n not in old_native for n in new_native)
        apks=list(Path(f"app/build/outputs/apk/{v}").glob("*.apk"))
        assert len(apks)==1,apks
        report=inspect_apk(apks[0])
        report["new_native"]={k:val for k,val in report["native"].items() if k not in old_native}
        write(f"{v}-apk-audit.json",report)
        checks[v+"_new_64bit_elf16"]=all(val["elf16"] for k,val in report["new_native"].items() if k.startswith(("lib/arm64-v8a/","lib/x86_64/")))
        checks[v+"_zipalign16"]=report["zipalign16_exit"]==0
        # Full manifest changes retained for manual review; resource IDs and build metadata may differ.
        diff=run(["diff","-u",original/f"{v}-manifest.txt",current/f"{v}-manifest.txt"])
        (evidence/f"{v}-manifest.diff").write_text(diff.stdout)
    checks["room_v14_exact"]=before["room"]==after["room"]
    checks["orb_resources_exact"]=json.loads((original/"generated-orbs.json").read_text())==json.loads((current/"generated-orbs.json").read_text())
    checks["lint_no_errors"]=all(x["errors"]==0 for x in after["lint"].values())
    write("u4-checks.json",{"checks":checks,"device_tested":False,"model_binary_verified":False,"release_signed":False,
                           "manual_review_required":["dependency graph","merged manifest","lint deltas","runtime native library inventory","16KB device runtime","startup and inference"]})
    print(json.dumps(checks,indent=2))
    assert all(checks.values()),"U4 regression/package difference requires review; no automatic workaround"

{"standalone":standalone,"overlay":overlay,"compare":compare}[sys.argv[1]]()
