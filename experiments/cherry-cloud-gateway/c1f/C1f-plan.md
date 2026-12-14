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

## Offline integration implementation receipt — 2026-12-14
Implemented under this plan:
- Optional server-prepared `routePolicy` is accepted only from the injected `prepareRequest` result, with exact keys `preferredProvider` and `allowAlternate`. The public client request schema is unchanged; no client-selected model/provider.
- `SecurityGate.begin` accepts this optional preference and still makes the final atomic choice/reservation. In automatic mode it tries the preferred eligible provider first, then the alternate only when allowed; owner `diagnosticProvider` pins override the route and disable alternates. With no route policy, legacy Cloudflare-first selection remains.
- Both provider-specific estimates remain exact. Only the selected provider is initially charged. A safe fallback reserves/charges the other provider's own estimate.
- `canFallback`, `SecurityGate.fallback` and Gateway orchestration now support explicit Cloudflare -> Groq and Groq -> Cloudflare targets. Fallback remains one-shot and requires a classified allowed pre-output failure, no visible output, no tool started, no cancellation, matching lease/alternate target and available quota. Groq 429 remains ambiguous `rate_limited` and does not trigger fallback. Partial/uncertain streams retain the lease and do not retry.
- Added optional `createRoleAwarePreparer`, which combines the C1e role decision with the existing C1c exact provider payload/quality preparation. It requires a server-only evidence resolver and is not imported by the default Worker. Native actions remain unintegrated and cannot be executed by this preparer.
- Added six SecurityGate tests, two Gateway integration/safety tests, one reciprocal protocol test and six role-preparer tests; the end-to-end test runs C1e intent -> C1c preparation -> atomic Groq admission with exactly one provider call. A source-level guard asserts the default Durable Object does not import or inject C1e/C1f.

[CI #49281275700](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/49281275700) completed success on `d2df145bf16ba248c0f718c5019d6b7722b4c12c`: **221/221 Node contract tests passed**, standard and C1d-Dev Wrangler dry-runs passed, local Workers runtime + SQLite DO smoke passed without AI provider calls, and isolated Android cloud-probe tests/lint/debug package/least-privilege checks passed.

**Limits:** This is offline/injected integration only. No server evidence resolver for real app data, actual task ledger, native app handlers, automatic optional Gemma explanation, free-form language accuracy benchmark, live inference, Dev deployment or Android product integration. The default Worker does not inject the role-aware preparer; current active v19 behavior remains unchanged. The generic Gateway source now accepts a strict optional server-prepared route policy, but existing callers without it retain the previous Cloudflare-first path. Next: review this change set against the acceptance criteria and inspect final branch diff. Only after explicit review should a separate Dev rollout be considered. C2 phone verification and the Gate D owner discussion remain mandatory.

### Final regression extension — CI #49282534033
After the 218-test C1f pass, added explicit checks that (a) public client requests cannot include provider/routePolicy, (b) disabling alternates prevents a provider switch, (c) the default Durable Object does not import/inject the C1e/C1f preparer, and (d) the C1e intent + C1c preparer + SecurityGate path dispatches one evidence-backed task directly to Groq. A brittle test marker was corrected to match the actual Durable Object `fetch(r){return this.handle(r);}` signature; implementation behavior was unchanged. Final CI #49282534033 passed **221/221** Node tests, both Wrangler dry-runs, local SQLite DO smoke without provider calls, and isolated Android cloud-probe checks.


### C1f.1 quality-first alignment receipt — 2026-12-14
- Replaced the C1f preparer's default legacy adaptive C1c cap-ladder path with the existing C1c Quality Bridge. The preparer requires a trusted server-side minimum completion ceiling and evidence resolver; unknown options/modes fail closed.
- Added server-owned role preference to quality planning. Groq task preference is evaluated before Cloudflare; Gemma conversation remains Cloudflare-first. Owner diagnostic pins override role preference.
- Stale Cloudflare analytics no longer block an independently eligible Groq-primary task, but Cloudflare is not offered as an alternate. Cloudflare-primary requests fail closed when required analytics are stale.
- The bridge advertises an alternate only when it is eligible under the same exact cap; SecurityGate.begin remains the atomic authority.
- Tests now cover the actual default preparer, Gemma/Groq lanes, stale analytics, diagnostic pins, same-cap alternate eligibility, unsupported profiles and end-to-end direct Groq dispatch with exactly one provider request.
- The first CI attempt found a test-only assertion that incorrectly expected the original 4096 cap. The planner correctly granted 3582 within the trusted 2048–4096 envelope for the Groq minute budget. The assertion was fixed to validate identity/context/effort and the permitted cap range.
- Final CI #49293584109 passed 233/233 Node tests, Wrangler dry-runs, local SQLite DO smoke without provider inference, and isolated Android cloud-probe tests/lint/debug packaging/least-privilege checks.
- Limitation: only complex/deep diagnostic profiles are supported by this offline preparer. Simple/standard fail closed. No default Worker activation, live inference, Dev deployment or Android product integration. C1g is required before general chat rollout.
