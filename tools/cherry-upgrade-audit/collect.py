"""Collect reproducible non-sensitive baseline evidence; no app data or secrets."""
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import xml.etree.ElementTree as ET
import zipfile

out = Path("upgrade-evidence")
out.mkdir(exist_ok=True)
app = Path("app")

def sha(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()

def write(name, data):
    (out / name).write_text(json.dumps(data, indent=2, sort_keys=True) + "\n")

def run(args):
    return subprocess.check_output([str(x) for x in args], text=True)

def version_key(path):
    return tuple(int(x) if x.isdigit() else 0 for x in path.parent.name.split("."))

summary = {"phase": "U0", "device_tested": False, "release_signed": False}
for variant in ("Debug", "Release"):
    files = sorted((app / "build/test-results" / f"test{variant}UnitTest").glob("*.xml"))
    assert files, f"No {variant} test reports"
    cases = []
    audit_lines = []
    for f in files:
        root = ET.parse(f).getroot()
        for case in root.iter("testcase"):
            result = next((tag for tag in ("failure", "error", "skipped") if case.find(tag) is not None), "passed")
            cases.append([case.get("classname"), case.get("name"), result])
        for block in root.iter("system-out"):
            audit_lines.extend(line.strip() for line in (block.text or "").splitlines() if line.strip().startswith(("CHERRY_DISCOVERY_", "CHERRY_SELECTION_", "CHERRY_NULL_", "CHERRY_BOUNDED_", "CHERRY_RESEARCH_", "CHERRY_V2_SEED_", "CHERRY_V2_YEAR_SPLIT", "CHERRY_V2_CORE_GATE", "CHERRY_V3_BREAK_AUDIT", "CHERRY_V32_TRACE_")))
    cases.sort(key=lambda x: tuple(str(y) for y in x))
    assert cases, f"No {variant} test cases"
    counts = {s: sum(x[2] == s for x in cases) for s in ("passed", "failure", "error", "skipped")}
    summary[variant.lower()] = {"test_cases": len(cases), **counts}
    write(f"test-cases-{variant.lower()}.json", cases)
    (out / f"formula-audit-{variant.lower()}.txt").write_text("\n".join(audit_lines) + "\n")
    assert counts["failure"] == counts["error"] == 0, counts

schemas = sorted((app / "schemas").rglob("14.json"))
assert schemas, "No generated Room v14 schema"
schema_info = []
for i, f in enumerate(schemas):
    j = json.loads(f.read_text())
    db = j["database"]
    assert db["version"] == 14
    dest = out / f"room-v14-{i}.json"
    shutil.copyfile(f, dest)
    schema_info.append({"path": str(f), "sha256": sha(f), "identityHash": db["identityHash"], "entities": len(db["entities"])})
summary["room"] = schema_info

sdk_value = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
assert sdk_value, "Android SDK unavailable"
sdk = Path(sdk_value)
aapt = max((sdk / "build-tools").glob("*/aapt"), key=version_key)
apksigner = max((sdk / "build-tools").glob("*/apksigner"), key=version_key)
for variant, expected in (("debug", "com.myanmar.ledger2d.messengerevidence"), ("release", "com.myanmar.ledger2d")):
    candidates = list((app / "build/outputs/apk" / variant).glob("*.apk"))
    assert len(candidates) == 1, candidates
    apk = candidates[0]
    badging = run([aapt, "dump", "badging", apk])
    permissions = run([aapt, "dump", "permissions", apk])
    manifest = run([aapt, "dump", "xmltree", apk, "AndroidManifest.xml"])
    (out / f"{variant}-badging.txt").write_text(badging)
    (out / f"{variant}-permissions.txt").write_text(permissions)
    (out / f"{variant}-manifest.txt").write_text(manifest)
    assert f"name='{expected}'" in badging, badging
    assert ("application-debuggable" in badging) == (variant == "debug")
    if variant == "release":
        assert "android.permission.WRITE_SECURE_SETTINGS" in permissions
    else:
        (out / "debug-signature.txt").write_text(run([apksigner, "verify", "--verbose", "--print-certs", apk]))
    with zipfile.ZipFile(apk) as z:
        entries = sorted([{"name": x.filename, "size": x.file_size, "crc": x.CRC} for x in z.infolist()], key=lambda x: x["name"])
        assert not any(x["name"].endswith(".litertlm") for x in entries)
    write(f"{variant}-apk-entries.json", entries)
    summary[variant]["apk"] = {"file": apk.name, "bytes": apk.stat().st_size, "sha256": sha(apk), "package": expected}

orbs = sorted((app / "build/generated/cherryRuleOrbs").rglob("*.png"))
assert len(orbs) == 6, f"Expected three generated orb variants for each build variant: {orbs}"
write("generated-orbs.json", [{"path": str(p), "sha256": sha(p)} for p in orbs])
lint_files = sorted((app / "build/reports").glob("lint-results-*.xml"))
summary["lint"] = {}
for f in lint_files:
    root = ET.parse(f).getroot()
    issues = [{"id": x.get("id"), "severity": x.get("severity"), "message": x.get("message")} for x in root.iter("issue")]
    summary["lint"][f.name] = {"issues": len(issues), "errors": sum(x["severity"] in ("Error", "Fatal") for x in issues)}
    write(f"{f.stem}-issues.json", issues)
assert any("debug" in k.lower() for k in summary["lint"]), "Missing debug lint XML"
assert any("release" in k.lower() for k in summary["lint"]), "Missing release lint XML"
write("summary.json", summary)
print("CHERRY_U0_EVIDENCE", json.dumps(summary, sort_keys=True))
