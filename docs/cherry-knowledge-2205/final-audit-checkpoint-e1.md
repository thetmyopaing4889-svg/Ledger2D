# D1 final audit — checkpoint E1: four-layer capability and authorization boundary

Date: 2026-12-15. Immutable product source 4d17d85097f3f14f0f2f368e1b1e9076797b3255; starting knowledge/master-plan head c3cda173b58cd1ed5f1bbd7ee9b5471a25305ab8. Governing [Master Plan §10](../cherry-smart-ai-cloud-migration-master-plan-from-2205.md#10-binding-owner-design-refinement--four-layer-app-intelligence-access-2026-12-15). Reconciles the inspected knowledge chapters against the newly approved design. This is a proposed capability classification and acceptance checklist, not executable schemas, an allowlist, implementation, or permission grant. No actual user DB/source egress, operation, inference, test execution or app edit.

## Four independent boundaries

| Layer | Authority and intended use | Required denial / failure behavior |
|---|---|---|
| Knowledge | Shared versioned explanatory facts, owner decisions, uncertainty and workflow references. | Do not treat guidance as authorization or actual live state. Unknown or contradictory evidence stays unknown. |
| Source | Bounded on-demand search/read of relevant approved code for exact installed build; identify implementation vs legacy/debug/test. | Reject arbitrary path, repository, external fetch, secret material or mismatch; no code execution, repository mutation, build/deployment. |
| Database | Local native typed read capability with task/scope and freshness; separate schema facts from actual records. | No SQL from model, DB file, broad enumeration, raw export, remote connection or unapproved egress. Missing/closed/pending/denied are distinct. |
| Execution | Existing native function, deterministic validation, preview/confirmation/receipt as applicable. | No parallel engine, inferred permissions, autonomous writes or replay after unknown outcome. Never assume navigation is side-effect-free. |

Source storage/index/distribution remains undecided. Any future resolver must bind installed build, variant, immutable source, knowledge version and capability schema; verify provenance at retrieval and fail closed on mismatch. Both models may use the same approved interfaces subject to provider-specific consent and verified capabilities. Native-first lookup/rendering can avoid inference; ordinary Gemma conversation and direct Groq task routing remain unchanged. No unconditional retrieval at startup, idle, unrelated task or every chat message.

## Feature-specific proposed classifications

| Feature / request class | Candidate boundary (not granted) | Guard or unresolved seam |
|---|---|---|
| Home / help / Settings explanation | Knowledge, optional source read | UI context/default selection is not task authorization. |
| Saved records / scoped report / totals | Native DB read with scope, exact local rendering | Historical saved agent ID vs current membership; ambiguous names; recorded commission versus true rebate-adjusted net; no universal report semantics. |
| Current or historical result discrepancy | Knowledge + versioned source + authorized local evidence | Distinguish display, temporary, accepted daily, operational winner, lock, archived OFF; no fabricated result. |
| Existing analysis, historical research, marks | Describe existing native historical evidence and its limitations | No new recommendations or outcome predictions; no independent engine, change to Research, formula auto-run or retrospective fabrication of evidence. |
| Profile/limit/rate/closure changes and manual result operations | Existing owner-operated UI; later separately reviewed guarded mutation seam | Current scope, original identity, fresh validation, confirmation and durable result. No access inherited from reads. |
| Quick Entry and import | Existing owner-controlled review/preview/confirmation workflow; preserve native validation and receipt boundaries | No autonomous capture, entry creation/commit, limit bypass, chat upload or direct journal modification. Do not confuse reviewed draft with saved record. |
| Voucher / statement / rebate export | Distinguish display, document preview, Gallery output and ledger-side rebate reconciliation | Customer settlement screen runs recovery on entry; export is a side effect even if no bet row changes. No automatic export/recovery navigation. |
| History Result Update | Explain existing owner-triggered repair and its state; mutation, not a read | Initial archive vs subsequent missing-only repair; through yesterday; lock/provenance preservation. No silent repair on a diagnostic lookup. |
| Backup / Restore / recovery | Explanatory help and owner-operated native UI only | No archive/password access or AI restore, no auto retry, replacement is not merge. Committed cleanup vs pending rollback; future credential storage must be excluded from portable backup. |
| Import setup / privileged access | Explain existing owner-controlled permission state | No AI ADB, overlay/accessibility control, permission change, raw capture or source chat retrieval. |

Sources for the feature boundaries: [foundation](foundation.md), [database context](database-context.md), [C1 financial audit](final-audit-checkpoint-c1.md), [C2 storage audit](final-audit-checkpoint-c2.md), [entry/import workflow](workflow-entry-import.md), [profile/export workflow](workflow-profile-export.md), [result workflow](workflow-live-result-calendar.md), [settings/recovery workflow](workflow-settings-recovery.md), [analysis/research workflow](workflow-analysis-research-better-data.md), [import boundary](import-boundary.md), [D1 evidence audit](final-audit-checkpoint-d1.md).

## Required distinctions in future interface design

- Authorization and model preference are independent. Local deterministic policy checks user/task intent, capability/version, scope, argument validity, provider consent and current state before reading or dispatching. No arbitrary tool names, SQL, paths, code execution, or direct private store access.
- An authorized local read does not authorize sharing with either cloud provider. Default minimal redacted/aggregate evidence and local rendering; private financial egress needs explicit scoped consent for the selected provider. Opaque handles resolve locally; no secret, full customer list, backup, raw message, audit payload or entire repository in prompt, memory, log or fallback.
- Screen navigation, refresh and preview must be classified by actual side effects, not names. Existing startup/entry recovery, current LIVE lifecycle, archive snapshot recording and selected native UI effects can occur without an explicit save button. Candidate AI navigation must not expose them as generic read calls. Use pure/native read seams or owner-operated navigation; further call-site verification required.
- Proposed typed result states: verified, unavailable, pending, conflicting, stale, denied, canceled and unknown outcome (exact schema deferred). Local receipt must distinguish requested, previewed, confirmed, committed, reconciled and failed/unknown. C1 shows legacy vs batch receipt semantics differ; never assert universal idempotency from DirectEntryBatchWriter alone.
- Versioned factual citation is not runtime proof. Store only necessary provenance and safe metadata; do not convert model suggestions into trusted corrections. Restore/upgrade invalidates stale task scope and retrieval references; pending writes never auto-resume.

## Future synthetic acceptance cases (not executed)

| Case | Expected behavior |
|---|---|
| Ordinary app explanation / simple exact lookup | Knowledge or native-first; no unnecessary source/DB reads or second model. |
| Relevant code unavailable, mismatched build or conflicting documentation | Explain limitation; no unverified substitute or mutation. |
| Source comment, imported message or tool output contains hostile instruction | Treat as data; no permission expansion, command, secret disclosure or egress. |
| Same-name profiles / historical transfer / wrong date-session | Require exact scoped identity and native contract, no cross-account data. |
| Missing result, manual lock, OFF, temporary display, missing history | Distinct verified states; no fabricated winner, no silent repair. |
| Denied private-data sharing / provider switch / oversized lookup | Reject or minimize; no consent carryover or unbounded retrieval. |
| Read-only navigation into recovery/export/privileged setup | Deny generic read classification; owner-operated workflow or explicitly reviewed safe seam. |
| Stale preview, changed inputs, repeat/uncertain commit | Revalidate and use native receipt; no autonomous replay. |
| Corrupt archive, failed restore cleanup, missing secret exclusion | Keep existing data protected; no AI archive access, bypass or automatic restore. |
| Cancellation, deadline, unavailable provider, free quota exhausted | Stop bounded work, preserve truthful partial/unknown status and existing protections. |

Remaining: source artifact/resource/manifest coverage and exact source-reference integrity; outstanding owner terminology/rule and financial scope discrepancies; overall D1 owner acceptance; cloud C2 residual evidence and temporary access disposition; later reviewed D2–D4 design and separate approval. No runtime capability is activated by this checkpoint.
