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
C1d remains disabled in the default local configuration (C1D_EVAL_ENABLED=false) and is not deployed by CI. The existing development Worker must be explicitly updated and enabled before the owner can run it from /owner. This pilot does not authorize Android product integration or Gate D feature-knowledge extraction.


## Owner control and activation boundary
The owner-authenticated /v1/c1d-eval route and browser-only control are implemented in source, but the local default remains C1D_EVAL_ENABLED=false. The control is absent from /owner unless the deployment explicitly enables it. CI never deploys or calls providers. A later deployment decision is required before any live inference; the owner must enter the existing owner secret in the browser and confirm the 30-call batch.
