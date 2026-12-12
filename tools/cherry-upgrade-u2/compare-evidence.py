"""Fail closed on product changes; classify documented toolchain-derived APK outputs."""
import collections
import difflib
import hashlib
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

u0, u1, out = map(Path, sys.argv[1:4])
out.mkdir(parents=True, exist_ok=True)

def read(root, name):
    return (root / name).read_text()

def load(root, name):
    return json.loads(read(root, name))

def write(name, value):
    (out / name).write_text(json.dumps(value, indent=2, sort_keys=True) + "\n")

def save_diff(name, a, b):
    (out / name).write_text("".join(difflib.unified_diff(
        a.splitlines(True), b.splitlines(True), fromfile="U0", tofile="U1")))

report = {
    "tests": {}, "room": {}, "permissions": {}, "manifests": {},
    "dependencies": {}, "lint": {}, "apk": {}, "formula_audit": {},
    "manual_review": []
}

# Exact test identities and outcomes must match, not merely the totals.
for variant in ("debug", "release"):
    before = load(u0, f"test-cases-{variant}.json")
    after = load(u1, f"test-cases-{variant}.json")
    assert before == after and all(row[2] == "passed" for row in after), \
        f"{variant} test inventory or outcomes changed"
    report["tests"][variant] = {
        "cases": len(after), "passed": len(after),
        "failures": 0, "errors": 0, "skipped": 0
    }

# Room v14 schema, identity, defaults, indices and foreign keys must be exact.
before = load(u0, "room-v14-0.json")
after = load(u1, "room-v14-0.json")
assert before == after
assert before["database"]["identityHash"] == "f7f0591b665422f0a59a6150dcdbfe98"
report["room"] = {
    "version": 14,
    "entities": len(before["database"]["entities"]),
    "identity_hash": before["database"]["identityHash"],
    "sha256": hashlib.sha256((u0 / "room-v14-0.json").read_bytes()).hexdigest()
}

# All six generated and APK-packaged Cherry orb images must be identical.
before = load(u0, "generated-orbs.json")
after = load(u1, "generated-orbs.json")
orb_key = lambda x: (
    x["variant"], x["name"], x["generated_sha256"], x["apk_path"],
    x["apk_sha256"], x["dimensions"]
)
assert sorted(map(orb_key, before)) == sorted(map(orb_key, after))
assert len(after) == 6

# CI versionCode intentionally advances with GITHUB_RUN_NUMBER; all else fixed.
for variant in ("debug", "release"):
    old_badging = read(u0, f"{variant}-badging.txt")
    new_badging = read(u1, f"{variant}-badging.txt")

    def package_meta(value):
        match = re.search(
            r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'",
            value
        )
        assert match, value
        return match.group(1), int(match.group(2)), match.group(3)

    old = package_meta(old_badging)
    new = package_meta(new_badging)
    assert old[0] == new[0] and old[2] == new[2] and new[1] > old[1]
    normalize_code = lambda value: re.sub(
        r"versionCode='\d+'", "versionCode='<ci-run-number>'", value
    )
    assert normalize_code(old_badging) == normalize_code(new_badging)

    old_manifest = read(u0, f"{variant}-manifest.txt")
    new_manifest = read(u1, f"{variant}-manifest.txt")
    normalize_manifest = lambda value: re.sub(
        r"(android:versionCode\([^\n]+?\)=\(type 0x10\)0x)[0-9a-fA-F]+",
        r"\1<ci-run-number>", value
    )
    assert normalize_manifest(old_manifest) == normalize_manifest(new_manifest)
    assert read(u0, f"{variant}-permissions.txt") == read(u1, f"{variant}-permissions.txt")
    assert read(u0, f"{variant}-resources.txt") == read(u1, f"{variant}-resources.txt")
    report["manifests"][variant] = {
        "package": new[0], "version_name": new[2],
        "version_code_u0": old[1], "version_code_u1": new[1],
        "ci_version_code_monotonic": True,
        "only_manifest_value_changed": "versionCode"
    }
    report["permissions"][variant] = {"exactly_equal": True}

# Full selected dependency graph: only Kotlin stdlib is allowed to move.
def coordinates(value):
    result = collections.defaultdict(set)
    for line in value.splitlines():
        match = re.match(r"^\s*[+\\]---\s+([^\s]+)(?:\s+->\s+([^\s]+))?", line)
        if not match:
            continue
        parts = match.group(1).split(":")
        if len(parts) < 3:
            continue
        version = match.group(2) or parts[2]
        if "{" in version:
            selected = re.search(r"->\s*([^\s]+)", line)
            if selected:
                version = selected.group(1)
        result[":".join(parts[:2])].add(version)
    return {key: sorted(value) for key, value in result.items()}

configs = (
    "debugCompileClasspath", "debugRuntimeClasspath",
    "releaseCompileClasspath", "releaseRuntimeClasspath",
    "debugUnitTestRuntimeClasspath", "releaseUnitTestRuntimeClasspath"
)
for config in configs:
    old = coordinates(read(u0, f"deps-{config}.txt"))
    new = coordinates(read(u1, f"deps-{config}.txt"))
    changes = {
        key: (old.get(key, []), new.get(key, []))
        for key in sorted(old.keys() | new.keys())
        if old.get(key) != new.get(key)
    }
    assert set(changes).issubset({"org.jetbrains.kotlin:kotlin-stdlib"}), (config, changes)
    assert all(set(a) == {"2.1.20"} and set(b) == {"2.3.21"}
               for a, b in changes.values()), (config, changes)
    report["dependencies"][config] = changes
    save_diff(f"{config}.diff",
              read(u0, f"deps-{config}.txt"),
              read(u1, f"deps-{config}.txt"))

# Lint deltas retain file locations. New Error/Fatal issues fail the audit.
def lint_rows(evidence_root, variant):
    xml_path = evidence_root.parent / "app" / "build" / "reports" / f"lint-results-{variant}.xml"
    root = ET.parse(xml_path).getroot()
    rows = []
    for issue in root.iter("issue"):
        location = issue.find("location")
        filename = location.get("file", "") if location is not None else ""
        if "/app/" in filename:
            filename = filename.split("/app/", 1)[1]
        elif "/.gradle/" in filename:
            filename = filename.split("/.gradle/", 1)[1]
        line = location.get("line", "") if location is not None else ""
        rows.append({
            "id": issue.get("id"), "severity": issue.get("severity"),
            "message": issue.get("message"), "file": filename, "line": line
        })
    return rows

for variant in ("debug", "release"):
    old = lint_rows(u0, variant)
    new = lint_rows(u1, variant)
    key = lambda x: (x["id"], x["severity"], x["message"], x["file"])
    old_counts = collections.Counter(map(key, old))
    new_counts = collections.Counter(map(key, new))
    added = new_counts - old_counts
    removed = old_counts - new_counts
    assert not any(item[1] in ("Error", "Fatal") for item in new_counts)

    added_rows = [
        {"id": item[0], "severity": item[1], "message": item[2],
         "file": item[3], "count": count}
        for item, count in sorted(added.items())
    ]
    removed_rows = [
        {"id": item[0], "severity": item[1], "message": item[2],
         "file": item[3], "count": count}
        for item, count in sorted(removed.items())
    ]
    report["lint"][variant] = {
        "u0_total": len(old), "u1_total": len(new),
        "u0_errors": sum(x["severity"] in ("Error", "Fatal") for x in old),
        "u1_errors": sum(x["severity"] in ("Error", "Fatal") for x in new),
        "added_occurrences": sum(added.values()),
        "removed_occurrences": sum(removed.values()),
        "added_unique": added_rows, "removed_unique": removed_rows
    }
    write(f"{variant}-lint-delta.json", report["lint"][variant])
    for item in added_rows:
        if item["id"] == "TrustAllX509TrustManager":
            report["manual_review"].append({"variant": variant, **item})

# APK differences must be limited to documented compiler/packaging metadata.
# The OSGi descriptor is BouncyCastle metadata, not executable app code.
allowed = {
    "AndroidManifest.xml",
    "META-INF/com/android/build/gradle/app-metadata.properties",
    "META-INF/version-control-info.textproto",
    "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
    "kotlin-tooling-metadata.json",
    "assets/dexopt/baseline.prof",
    "assets/dexopt/baseline.profm"
}
for variant in ("debug", "release"):
    old_rows = load(u0, f"{variant}-apk-entries.json")
    new_rows = load(u1, f"{variant}-apk-entries.json")
    old = {x["name"]: (x["size"], x["crc"]) for x in old_rows}
    new = {x["name"]: (x["size"], x["crc"]) for x in new_rows}
    added = set(new) - set(old)
    removed = set(old) - set(new)
    changed = {name for name in old.keys() & new.keys() if old[name] != new[name]}

    assert not added, (variant, "unexpected APK entries added", added)
    assert removed == {"META-INF/versions/9/OSGI-INF/MANIFEST.MF"}, \
        (variant, "unexpected APK entries removed", removed)
    unexpected = {
        name for name in changed
        if not (name in allowed
                or re.fullmatch(r"classes\d*\.dex", name)
                or re.fullmatch(r"kotlin/.+\.kotlin_builtins", name))
    }
    assert not unexpected, (variant, "unexpected APK entry changes", unexpected)

    changed_assets = {name for name in changed if name.startswith("assets/")}
    expected_profiles = (
        {"assets/dexopt/baseline.prof", "assets/dexopt/baseline.profm"}
        if variant == "release" else set()
    )
    assert changed_assets == expected_profiles, (variant, changed_assets)

    native = lambda entries: {name: entries[name] for name in entries if name.startswith("lib/")}
    assert native(old) == native(new), (variant, "native libraries changed")
    old_bytes = load(u0, "summary.json")[variant]["apk"]["bytes"]
    new_bytes = load(u1, "summary.json")[variant]["apk"]["bytes"]
    report["apk"][variant] = {
        "u0_entries": len(old), "u1_entries": len(new),
        "added": sorted(added), "removed_metadata": sorted(removed),
        "changed_entries": sorted(changed),
        "native_libraries_identical": True,
        "profile_assets_changed": sorted(changed_assets),
        "u0_bytes": old_bytes, "u1_bytes": new_bytes,
        "size_delta_bytes": new_bytes - old_bytes
    }
    save_diff(f"{variant}-manifest.diff",
              read(u0, f"{variant}-manifest.txt"),
              read(u1, f"{variant}-manifest.txt"))
    save_diff(f"{variant}-resources.diff",
              read(u0, f"{variant}-resources.txt"),
              read(u1, f"{variant}-resources.txt"))

# Benchmark durations and V3 bounded wall-clock search counters are variable.
# Compare the deterministic formula evidence, not how many slots a CI runner
# happened to evaluate inside a 5s/8s time budget.
for variant in ("debug", "release"):
    old = read(u0, f"formula-audit-{variant}.txt").splitlines()
    new = read(u1, f"formula-audit-{variant}.txt").splitlines()

    def normalize(lines):
        result = []
        for line in lines:
            line = re.sub(
                r"\b(?:elapsedMs|elapsedNs|rawElapsedMs|guidedElapsedMs|oldNs|indexedNs)=\d+",
                "TIME=<runtime>", line
            )
            if line.startswith("CHERRY_V3_BREAK_AUDIT "):
                line = re.sub(
                    r" inspected=\d+ distinct=\d+ duplicates=\d+ unscorable=\d+",
                    "", line
                )
                line = re.sub(r" cursor=\d+ firstCursor=\d+", "", line)
            result.append(line)
        return result

    assert normalize(old) == normalize(new), \
        f"{variant} deterministic formula audit outputs differ"
    report["formula_audit"][variant] = {
        "audit_lines": len(old), "deterministic_outputs_identical": True,
        "runtime_timings_normalized": True,
        "time_budget_search_counters_excluded": True
    }

write("u2-comparison.json", report)
print("CHERRY_U2_AUDIT", json.dumps({
    "status": "passed",
    "tests": report["tests"],
    "room": report["room"],
    "permissions": report["permissions"],
    "manifests": report["manifests"],
    "dependencies": report["dependencies"],
    "lint": {
        key: {
            "u0_total": value["u0_total"], "u1_total": value["u1_total"],
            "u1_errors": value["u1_errors"],
            "added_occurrences": value["added_occurrences"],
            "removed_occurrences": value["removed_occurrences"]
        }
        for key, value in report["lint"].items()
    },
    "manual_review": report["manual_review"],
    "apk": {
        key: {
            "added": value["added"],
            "removed_metadata": value["removed_metadata"],
            "changed_entries": value["changed_entries"],
            "profile_assets_changed": value["profile_assets_changed"],
            "u0_bytes": value["u0_bytes"],
            "u1_bytes": value["u1_bytes"],
            "size_delta_bytes": value["size_delta_bytes"]
        }
        for key, value in report["apk"].items()
    },
    "formula_audit": report["formula_audit"]
}, sort_keys=True))
