# Preview visibility correction
Baseline Build 2044 (9cffbe61612281e8eba4df7b3d5f4f8d2028e71f), CI success. Device screenshot shows excluded rows unexpectedly visible because the review automatically expands the entire excluded list when an uncertain row exists.
- Only included rows appear by default. Do not auto-expand excluded content; reset the visibility on entry/resume.
- Keep existing explicitly requested excluded-review access, original records, user choices, and confirmation requirements. No new controls. A user who needs to recover a row can deliberately open that existing review. Do not expose raw excluded content automatically.
- Scope: debug review UI visibility only, plus synthetic visibility regression tests. No capture, matching, classification, permission, database, handoff or other feature changes. Main and Research untouched.
- CI and actual-device visual acceptance are separate. Do not claim the change fixes all duplicate cases.
