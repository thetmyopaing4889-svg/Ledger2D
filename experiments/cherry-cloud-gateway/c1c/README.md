# C1c1.1 — Bounded conversation-aware skill routing (2026-12-14)
Baseline C1c1 checkpoint d69a7430aca71c49f7b18a0cf85b65bd0bf724f5, CI #31 88/88 and isolated Android cloud probe success. This follow-up fixes the verified short-Burmese-follow-up gap. Offline only; still not imported by the live Worker, protocol, security or original Android app.

## What changed
- `routeSkills(query, context?)` accepts an optional exact-shape `{recentTurns:[{role,content}]}` context. Only user/assistant turns are accepted; system/developer/tool roles, extra keys, empty messages, more than 8 turns, any turn over 4000 UTF-8 bytes or total over 12000 bytes fail closed. Query limit remains 8000 bytes.
- Current-turn-only routing distinguishes explicit references/corrections/continuations (e.g. `ဆက်လုပ်ကွာ`, `ပြန်လုပ်ကွာ`, `ပြန်စစ်ကြည့်ပါအုန်း`, `အခုကော`, `ရပြီလား`) from self-contained requests. A short bare command such as `လုပ်ပါ`/ `ပြင်ကွာ` is treated as contextual. A one-turn style instruction `ဒီတစ်ခါပဲ အတိုချုံးဖြေ` selects response-reasoning, not context-resolution.
- Result reports only `contextState: available|missing|not_needed` and count, never echoes conversation text. `prepareConversationContext` returns bounded original user/assistant messages only when the current turn actually depends on prior conversation; otherwise it returns no history. It never accepts system/developer/tool messages and marks the history as untrusted context. Callers must not elevate history to policy or system role.
- The 60 existing target-specific cases remain, with one mislabeled context positive corrected. Added 22 synthetic context fixtures and tests for history inclusion/exclusion, no-history follow-up, exact byte/turn limits, malformed roles and no context echo.

## Boundaries
The supplied context is only what a future caller explicitly passes; this prototype does not retrieve chat history, persistent memory, app DB or connected accounts. It does not prove the model can resolve a referent accurately. The current code only chooses whether the supplied history is relevant and which skill to attach. No actual conversation messages are sent to Gemma/Groq, no adaptive provider budget is implemented, no tool or write permission is added, and no deployment occurs. Generic C1 skills only; no actual Cherry product features are taught.

## Validation
CI checks the compiler, bounded context API, continuation examples, self-contained near misses, context filtering and existing 60 draft labels. These are deterministic offline contract tests, not model accuracy or independent held-out evaluation. Review misses and add owner-approved held-out conversations before acceptance. Keep no-skill/base prompt as control.

## Next
C1c2: provider-specific final-payload assembly and quality-first adaptive reservation with context/skill bytes included before reserve; preserve existing quotas, full reservation, deadlines, consent and one-way fallback. Keep runtime isolated until offline regressions and owner review. C1d paired model quality tests and C2 physical lifecycle remain. Mandatory stop before Gate D: owner has pending app-feature teaching requirements and must be consulted and explicitly approve before app-specific knowledge extraction, teaching or original app integration.


## Final validation receipt — CI #37
[CI #37](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/49212300153) completed success on code checkpoint c626cfb915ae6e3cbc2f787e2b2c2f344b62a285. Contract job: 91/91 tests, zero failures; Wrangler bundle/migration dry-run and local workerd SQLite smoke passed without provider calls. Isolated Android cloud-probe compile/unit tests/package/least-privilege verification passed. All 22 synthetic context cases and existing 60 target-specific draft labels passed. This is offline contract and isolated-probe evidence only, not live chat-history retrieval, model accuracy, provider integration or physical-device acceptance.


## C1c2 implementation plan checkpoint — 2026-12-14
The exact-payload/reservation seam is green at CI #41 (95/95 contract tests; Wrangler dry-run and local SQLite DO smoke; isolated Android cloud-probe compile/test/lint/package/permission checks). Before code changes, the C1c2 scope is recorded in [C1c2-plan.md](C1c2-plan.md). It will bundle only the three generic v0.1.2 skills, select bounded recent context, build provider-specific payloads once, and add a quality-first adaptive cap planner using the existing authenticated admission snapshot. Exact `SecurityGate.begin` reservation remains authoritative. Fixed v1 behavior stays compatible when no preparer is injected. No default Worker activation, provider calls, deployment, app-specific knowledge, Android product source, or Gate D integration. Stop before Gate D for the owner's pending requirements and explicit approval.


## C1c2 — provider-aware preparation and adaptive budget (2026-12-14)
Implemented as an optional injected experiment; the default Worker constructor still does not import or enable the preparer.

- `skill-library.mjs` bundles only the reviewed generic v0.1.2 skill sources. `prepare-request.mjs` selects bounded recent context only for dependent turns, routes the current query, and injects only selected Procedure/Gotchas excerpts.
- Provider-specific final payloads are built once. Adaptive mode chooses a reasoning depth and completion cap under the caller's effort/max-token ceilings and an authenticated advisory capacity snapshot. The existing atomic `SecurityGate.begin` rechecks quotas and reserves the exact serialized payload before dispatch.
- Fallback receives its own prebuilt Groq payload and separately reserved attempt. Preparation timeout, cancellation, missing context, stale capacity, consent, provider pin, and unsupported cap cases fail closed.
- No model/provider requests, no deployment, no real app knowledge, no Android product integration. The static router's curated fixture scores are not held-out model-quality evidence.

[CI #45](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/49219633986) passed **111/111** contract tests, Wrangler dry-run and local SQLite DO smoke; isolated Android cloud-probe unit tests, lint, debug package and least-privilege checks also passed. Final code/test head: `e06f120849b80ba36caa50192954bea5f0f6f1f2`. C1d and C2 remain; Gate D still requires a separate explicit owner approval.
