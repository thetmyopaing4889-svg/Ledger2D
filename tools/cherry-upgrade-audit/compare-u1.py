"""Fail closed unless U1 preserves U0 test, Room schema, permissions, packages and orb resources."""
import json
from pathlib import Path
import sys

baseline, candidate = map(Path, sys.argv[1:3])

def load(root, name):
    return json.loads((root / name).read_text())

for name in ("test-cases-debug.json", "test-cases-release.json"):
    before, after = load(baseline, name), load(candidate, name)
    assert before == after, f"Test inventory/outcomes changed: {name}"
    assert all(row[2] == "passed" for row in after), f"Non-passing test in {name}"

before_schema = load(baseline, "room-v14-0.json")
after_schema = load(candidate, "room-v14-0.json")
assert before_schema == after_schema, "Room v14 schema changed"

before_orbs = load(baseline, "generated-orbs.json")
after_orbs = load(candidate, "generated-orbs.json")
key = lambda row: (row["variant"], row["name"], row["generated_sha256"], row["apk_path"], row["apk_sha256"], row["dimensions"])
assert sorted(map(key, before_orbs)) == sorted(map(key, after_orbs)), "Generated or packaged Cherry orb resources changed"

before_summary = load(baseline, "summary.json")
after_summary = load(candidate, "summary.json")
assert before_summary["debug"]["apk"]["package"] == after_summary["debug"]["apk"]["package"] == "com.myanmar.ledger2d.messengerevidence"
assert before_summary["release"]["apk"]["package"] == after_summary["release"]["apk"]["package"] == "com.myanmar.ledger2d"
assert before_summary["room"] == after_summary["room"], "Room schema identity/hash changed"
for variant in ("debug", "release"):
    assert after_summary[variant]["failure"] == after_summary[variant]["error"] == after_summary[variant]["skipped"] == 0
    assert after_summary["lint"][f"lint-results-{variant}.xml"]["errors"] == 0
    assert (baseline / f"{variant}-permissions.txt").read_text() == (candidate / f"{variant}-permissions.txt").read_text(), f"{variant} permissions changed"

print("CHERRY_U1_COMPARE", json.dumps({
    "status": "passed",
    "debug_tests": after_summary["debug"]["test_cases"],
    "release_tests": after_summary["release"]["test_cases"],
    "room_schema_unchanged": True,
    "orb_resources_unchanged": True,
    "permissions_unchanged": True,
    "debug_package": after_summary["debug"]["apk"]["package"],
    "release_package": after_summary["release"]["apk"]["package"],
    "lint_errors": {k: v["errors"] for k, v in after_summary["lint"].items()},
}, sort_keys=True))
