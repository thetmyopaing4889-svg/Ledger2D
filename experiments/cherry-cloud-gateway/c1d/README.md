# C1d — paired synthetic model-quality pilot

Date: 2026-12-14
Status: offline suite and owner-authenticated runner implemented; live inference has not been run.

## Questions
- Does optional skill injection improve answers over the same base prompt?
- Does automatic deterministic selection approach curated selection?
- Which provider better handles Burmese, context, missing facts and untrusted imported text?
- What latency and actual usage does each provider report?

## Controlled design
- Providers: Gemma 4 26B A4B IT through Workers AI and GPT-OSS-120B through Groq.
- Conditions: baseline (no optional skill), curated (fixture-labelled relevant skill excerpts), automatic (C1c deterministic router).
- Five synthetic cases: short definition, detailed comparison, context-dependent receipt total, missing receipt fact, untrusted imported text.
- Matrix: 5 × 3 × 2 = 30 provider attempts.
- Same user messages, synthetic context, effort, completion cap and temperature across conditions within each case. Only optional skill text changes.
- Expected criteria, fixture IDs and condition labels are scorer-only metadata and never sent to models.
- No app data, real ledger entries, customer names, private chats, secrets, native tools, web access or actions.

## Quota and safety
- Preflight all 30 exact payload estimates against account attempt, Cloudflare daily, Groq daily token and active daily request ceilings.
- Atomic SecurityGate.begin reserves the exact provider payload for every attempt. Preflight is advisory only.
- One temporary provider-pinned device at a time; revoke it after each provider batch. Never revoke the user's own device.
- Respect active Groq TPM/local-minute limits; no retries, no automatic fallback and no deliberate quota exhaustion.
- If preflight fails, send zero model requests. Ambiguous/incomplete streams retain conservative reservations and stop the batch.
- Owner secret is entered in the browser only; no storage or logs. Output streams to the owner page and stays in page memory only.
- No model-as-judge. Use rubric.md for manual scoring.

## Gate
The historical 30-cell v1 matrix is retained for offline regression and traceability only. Both C1D_LEGACY_EVAL_ENABLED and C1D_QUALITY_EVAL_ENABLED are false in the checked-in Wrangler configurations. Neither route is enabled or deployed by CI. The owner page does not show the legacy 30-cell control. This pilot does not authorize Android product integration or Gate D feature-knowledge extraction.


## Owner control and activation boundary
The legacy /v1/c1d-eval route is separately gated by C1D_LEGACY_EVAL_ENABLED and is not shown in the owner page. The next guarded study is the fixed synthetic-quality-long-v2 six-cell route at /v1/c1d-quality-eval. Its browser control appears only when C1D_QUALITY_EVAL_ENABLED is explicitly enabled; it requires the existing owner secret, a quota acknowledgement and a final confirmation. The request accepts only the exact suite and confirmation fields, with no arbitrary prompt/provider/cap/cursor overrides. CI never deploys or calls providers. Both flags remain false in checked-in configs; no live inference or deployment has been performed.


## Six-cell matched quality follow-up (v2)
- Fixed synthetic case long-01; baseline, curated and automatic conditions × Cloudflare Workers AI and Groq, at most six calls.
- One shared feasible completion ceiling is selected before dispatch; the same cap and question are used across all six cells. No retries, fallback, hidden judge or automatic continuation.
- The owner page requires an explicit quota acknowledgement and final confirmation. Any preflight failure stops before dispatch; a later uncertain trial stops the batch and preserves the conservative lease/reservation.
- The route and UI are hidden/disabled unless C1D_QUALITY_EVAL_ENABLED is explicitly enabled. Enabling or deploying it is a separate owner-approved action. Do not run it from CI or as a page-load side effect.
