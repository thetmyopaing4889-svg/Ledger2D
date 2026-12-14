# C1f — Offline role-aware admission and reciprocal fallback

This is an optional, server-injected integration prototype. It is not enabled by the default Worker.

## Dispatch
- C1e role router proposes `cloudflare` (Gemma) for conversational turns or `groq` (GPT-OSS) for explicit evidence-backed background tasks.
- `createRoleAwarePreparer` uses the C1c Quality Bridge/Envelope by default and passes a server-owned role preference into provider planning; it does not use the legacy keyword-based adaptive cap ladder.
- Only the server's injected `prepareRequest` can provide `routePolicy`; the public request schema cannot select a model or provider.
- `SecurityGate.begin` remains the atomic admission/reservation authority. The owner diagnostic provider pin overrides role preference. With no route policy, the old Cloudflare-first path remains.

## Quota and fallback
- Both provider payload estimates remain exact; only the selected provider is charged initially.
- A permitted alternate is charged with its own provider-specific estimate.
- Reciprocal fallback is explicit and one-shot. It requires a classified safe pre-output error, no visible partial output, no tool/action started, no cancellation, a certain remote state, same task/consent and available quota.
- Groq 429 remains ambiguous `rate_limited`, not confirmed quota exhaustion. Partial/unknown streams do not retry and retain the lease.
- Diagnostic pins disable alternate fallback.

## Current limitations
- The evidence resolver is a trusted server callback placeholder; no real app records or attachments are integrated.
- Native handlers, task ledger persistence and optional Gemma explanation after a task are not implemented here.
- The default Worker does not import/inject the role-aware preparer. No live provider request or deployment is part of this prototype.
- C1f.1 currently exercises only complex/deep diagnostic profiles. Simple/standard requests fail closed; this is not a production all-request quality policy. C1g must complete that policy and the production request contract before general Dev rollout.

## Validation
[CI #49293584109](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/49293584109): 233/233 Node tests, Wrangler dry-runs, local SQLite DO smoke without AI calls, and isolated Android cloud-probe checks passed.
