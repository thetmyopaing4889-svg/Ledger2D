# C1f — Offline role preference, atomic admission and reciprocal fallback
Date: 2026-12-14
Baseline branch: `feature/cherry-ai-from-2205-20261212`
Baseline code head: `52ec7385939fce817a78fdbf15fc40ab81b3c104`
Status: offline/injected integration only; no default Worker activation, provider requests, deployment, app-specific tools, or Android product integration.

## Owner-approved input
Implements the §9.31 / §9.32 direct-role design:
- Gemma conversational turns prefer Cloudflare.
- Explicit structured/background tasks prefer Groq directly; no preceding Gemma classifier call.
- Native-only actions remain outside model dispatch.
- Structured task results can be returned without a Gemma rewrite; an explanation call is optional.
- Fallback is reciprocal only when safe, pre-output, side-effect-free, certain, consented and within free quota.
- The existing Quality Envelope and exact atomic reservation remain authoritative.

## Current integration constraints
- Default Worker does not inject C1c/C1e preparation. Preserve this.
- `SecurityGate.begin` currently prefers Cloudflare in automatic mode and Groq is secondary. Its owner `diagnosticProvider` is a diagnostic pin and must remain separate from role preference.
- `SecurityGate.begin` already computes exact provider-specific reservations and commits one provider attempt atomically. Extend it with an optional server-owned route preference only; old callers with no preference must retain identical behavior.
- Current `canFallback` / `SecurityGate.fallback` only support Cloudflare -> Groq. Extend with an explicit alternate target and preserve the existing default.
- `gateway.mjs` has an optional injected `prepareRequest` seam and exact payload contract. Extend only the server-prepared result with a validated optional route policy; never accept provider/model from the client request.
- Current C1c quality preparation builds exact provider payloads and uses advisory `admissionSnapshot`; `begin` must recheck all capacity atomically. Do not make the snapshot authoritative or silently shrink an explicit quality ceiling.

## Implementation scope
1. Add a strict server-owned route policy `{preferredProvider: cloudflare|groq, allowAlternate: boolean}` to the optional prepared-request contract. No client field.
2. Add an optional route-policy argument to `SecurityGate.begin`. The owner diagnostic pin overrides route preference. In automatic mode, try the preferred provider first; only try the alternate if the policy explicitly allows it and user/device consent and provider quotas permit it.
3. Persist exact Cloudflare and Groq reservation estimates plus the one permitted alternate target in the lease. Charge only the selected provider initially. On fallback, atomically reserve and charge the alternate using its exact estimate.
4. Preserve old default auto behavior when no route policy is supplied: Cloudflare first, Groq secondary. Preserve owner Cloudflare/Groq diagnostic pins.
5. Extend `canFallback` and `SecurityGate.fallback` to support Cloudflare -> Groq and Groq -> Cloudflare with explicit target. Both directions require an allowlisted classified failure, no visible partial output, no tool/action started, no cancellation, certain pre-output remote state, same task scope, and the corresponding consent. Only one fallback.
6. Keep Groq HTTP 429 as ambiguous `rate_limited`, not confirmed quota exhaustion. Do not infer quota exhaustion from generic 429. Do not retry unknown transport/timeout after dispatch, partial output, or uncertain remote side effects.
7. Update Gateway's optional prepared contract and event loop to use the returned alternate target rather than hardcoding Groq. Default Worker constructor remains unchanged.
8. Add offline tests for old behavior, preferred Groq direct admission, preferred-provider quota fallback, owner pin precedence, exact dual-payload reservation/one-attempt charging, both fallback directions, denied unsafe fallbacks, 429/unknown/cancel/partial/tool side-effect rejection, and default Worker non-activation.
9. No provider calls or deployment. Run full existing branch CI (Node contracts, Wrangler dry-run, local SQLite DO smoke, isolated Android cloud probe).

## Acceptance criteria
- Omitting route policy preserves all existing provider-selection/fallback tests.
- A valid Groq task policy selects Groq first without a Gemma model call; if the approved alternate is selected due to preflight quota, only that provider is charged.
- If Groq starts and fails safely before any visible output/side effect, Cloudflare can be selected exactly once with its own exact reservation. The reverse remains supported.
- Owner diagnostic pins cannot be bypassed by route policy.
- Atomic reservation, consent, exact payload bytes, quota headers, leases, replay prevention, deadlines and cancellation remain enforced.
- The default Worker does not import/enable C1e/C1f and no live behavior changes.

## Non-goals
No app-specific task evidence resolver, native handler, actual tool execution, task-ledger persistence, app feature teaching, Burmese Response Policy, live inference, Dev deployment, or Android product integration. Those require separate reviewed steps and Gate D owner approval where applicable.
