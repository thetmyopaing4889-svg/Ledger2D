# C1e — Direct role routing prototype and admission contract
Date: 2026-12-14
Baseline branch: `feature/cherry-ai-from-2205-20261212`
Baseline code head: `e8a7d72754678d736c63d47446e6924a8287ceb8`
Status: plan approved by owner under Master Plan §9.31; offline-only prototype. No default Worker import, provider inference, deployment, app-specific knowledge, native tool integration, or Android product source change.

## Owner-approved behavior
- Gemma / Cloudflare owns the conversational lane: ordinary chat, Q&A, advice, discussion, brainstorming, explanations, and general reasoning. A difficult or multi-part conversational question does not by itself send work to Groq.
- GPT-OSS / Groq owns the direct background-task lane when the user clearly requests work to be performed (for example, checking/comparing supplied records, transforming supplied data, or a permitted structured task) and capability, consent, and free quota are verified.
- Existing deterministic app code owns exact native operations when an already-implemented handler is available. Such work uses zero model requests.
- If a task result is structured data/status/list and needs no prose, present the verified result directly. Do not call Gemma merely to rewrite or decorate it. A Gemma explanation is optional only when explicitly requested or materially useful.
- Ambiguous or conversational intent defaults to Gemma or a concise clarification; never launch a background action silently.
- One Cherry identity and canonical conversation/task history. A Groq task receives only relevant, authorized context; its task ID/status/result is stored for later continuation.
- No mandatory Gemma -> Groq -> Gemma chain. Ordinary chat is normally one Gemma request; a direct task normally one Groq request; native-only work is zero model requests. Every actual attempt is accounted in the correct provider units.

## Current-code findings to preserve
- `createHandler` has an optional injected `prepareRequest`; the default Worker does not inject the C1c preparer.
- `SecurityGate.begin` is the authoritative atomic admission/reservation point. It currently selects Cloudflare first for automatic devices and Groq only as secondary; owner `diagnosticProvider` is an explicit diagnostic pin, not a task router. Do not overload that field.
- C1c adaptive quality preparation currently prefers Cloudflare first and builds both provider payloads. Its capacity snapshot is advisory; `begin` must remain authoritative.
- `canFallback` and `SecurityGate.fallback` currently support Cloudflare -> Groq only. The reciprocal Groq -> Cloudflare path is a target, not implemented. It must be designed with same-scope consent, exact payload/reservation, no visible partial output, no side effects, certain remote state and one-time limit.
- Groq 429 is classified as ambiguous `rate_limited`, not confirmed quota exhaustion. Do not reinterpret it as exhausted quota.
- Existing limits, free-only policy, context/skill caps, leases, replay protection, deadline/cancellation, conservative charging, three skills, and current app/Build 2205 remain unchanged.

## C1e prototype scope
1. Add a pure deterministic role router with no filesystem, network, model, DB, secret, quota mutation or tool execution.
2. Separate role classification from provider admission. Router returns a proposed lane only; it does not claim that the provider is available or dispatch the request.
3. Default unstructured free-form chat to Gemma. Route a task directly to Groq only from a server-verified, allowlisted task-intent descriptor created after explicit user intent and evidence/payload validation. Never trust a raw client-supplied provider name or task label.
4. Permit only generic synthetic task categories in this experiment: `record_check`, `data_compare`, `data_transform`, `structured_multistep`. No Cherry app-specific tools or real records.
5. Mark output as `direct_result` when a structured result can be rendered without prose; mark `gemma_explanation_optional` only when explanation is explicitly requested. Do not auto-call Gemma.
6. Permit a `native_candidate` lane only for a server-verified allowlisted operation with an existing registered native handler. If no handler exists, fail closed / ask for clarification; do not pretend execution occurred.
7. Router must be conservative: conversational wording, explanation requests, planning/advice, ambiguous intent, missing task evidence, malformed descriptors and untrusted client metadata stay in Gemma's lane or require clarification. Complexity, numbers, filenames or keywords alone never force Groq.
8. Preserve canonical request/task IDs and a bounded relevant context reference; do not duplicate or elevate user history into policy.
9. Add offline tests for route selection, direct-result behavior, optional explanation, ambiguity, spoofed intent/provider fields, missing evidence, unsupported native handler, and no side effects.
10. Add the new test directory to the existing branch-only CI contract workflow. CI must run only offline tests, Wrangler dry-run, local SQLite smoke and the isolated cloud probe; no provider requests or deploy.

## Later integration requirements (not part of C1e)
- Introduce a separately validated server-owned route descriptor into the request preparation seam. Keep the client request schema strict; do not accept caller-selected provider/model.
- Extend atomic admission/reservation to honor a role preference without bypassing owner pin, user consent, provider eligibility, exact payload reserve, active quota headers, leases or replay checks.
- Build only the selected provider payload for a direct task where safe; if a fallback payload is needed, build/reserve it separately and atomically.
- Implement reciprocal fallback only after proving no output was exposed, no tool/action began, remote state is certain, same scope/consent applies and the alternate provider can perform the same operation. Never retry an uncertain side effect.
- Preserve the quality envelope: minimum useful completion budget, caller's hard ceiling, no silent quality downgrade, per-provider real units, no conflation of Cloudflare neurons and Groq tokens.
- Add offline integration tests before any live Worker change. Review Dev deployment separately. C2 physical lifecycle/security verification remains before Gate D. Stop and obtain explicit owner approval before app knowledge/teaching, native tool integration, or product-source changes.

## Acceptance criteria
- The pure router is deterministic, side-effect free, strict about trusted task descriptors, and defaults uncertain cases to Gemma.
- Direct Groq tasks do not require a prior Gemma inference; no-prose results do not require a Gemma rewrite.
- Native lane is only a proposal for an already-registered native handler and never invents execution.
- Existing B0/B1/C1a-C1d tests and contracts remain unchanged and green.
- No changes to active Worker v19, live provider calls, secrets, account permissions, app source, Build 2205, or `main`.

## Out of scope
No new skills, dedicated Burmese Response Policy, model/provider changes, quota increases, automatic dual inference, app feature teaching, data access, native tools, voice/video, live inference, or deployment.

## Offline prototype implementation receipt — 2026-12-14
Implemented on the same feature branch:
- `role-router.mjs` is a pure offline classifier. Normal chat, advice, explanations and complex conversational reasoning stay in the Gemma lane. A direct Groq task requires a server-branded validated evidence descriptor plus an explicit action/object pattern. Missing evidence asks for it through Gemma; evidence without a clear task stays conversational.
- A specific compare/transform intent wins over an overlapping generic "check" verb; two distinct task kinds abstain to conversation. How-to questions, numbers, complexity or filenames alone never force Groq.
- Structured task results use `direct_result` with no Gemma rewrite. Only an explicit explanation request permits an optional post-success Gemma call (minimum one, maximum two); it is never automatic.
- Native lane requires a server-branded descriptor whose handler ID exists in the server registry. It proposes a native route only; the router does not execute the handler and reports zero model calls.
- Raw JSON cannot forge the in-memory evidence/native-action brands. Caller-selected provider fields and malformed metadata are rejected. Router does not dispatch, access data, mutate quota, call a model, or claim work was done.
- Added 19 C1e contract tests and added the C1e test directory to the existing feature-branch CI workflow.

[CI #49279003832](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/49279003832) completed success on `f37dbe73ad8a39f52e451f5440a9e23f2e52817b`: **201/201 Node contract tests passed**, Wrangler standard and C1d-Dev dry-run bundles passed, local Workers runtime + SQLite Durable Object smoke passed with no AI provider request, and isolated Android cloud-probe unit tests/lint/debug package/least-privilege checks passed.

**Limits:** This validates only deterministic offline route contracts. It does not prove user-language intent accuracy beyond the synthetic cases, provider task quality, real task dispatch, atomic preferred-provider admission, reciprocal fallback, native handler integration, shared task persistence, live inference, deployed Worker behavior, or physical phone behavior. The default Worker still does not import C1e; the active v19 behavior is unchanged. Next integration slice must separately reconcile role preference with exact payload construction, Quality Envelope, SecurityGate.begin atomic quota reservation, owner diagnostic pin, consent and safe reciprocal fallback. Do not enable or deploy until offline integration regressions and separate review pass.
