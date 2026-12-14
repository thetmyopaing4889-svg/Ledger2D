# C1c2 — conversation-aware provider payload and adaptive budget plan
Date: 2026-12-14
Baseline branch: `feature/cherry-ai-from-2205-20261212`
Baseline code head: `25e70547be7130a2a9ff04be391ae299dbef1c53`
Status: implementation plan only; no runtime activation, provider request, deployment, or Android product integration.

## Governing decisions
This slice implements only the generic synthetic C1c work authorized by Master Plan section 9. It must preserve:
- One Cherry identity and canonical conversation across the existing Gemma-primary / Groq-secondary adapters.
- Code-first routing; no separate router model call.
- The C1c1.1 limits: at most 8 recent user/assistant messages, 4,000 UTF-8 bytes per message and 12,000 bytes total. History is untrusted context, never policy.
- Existing v1 fixed effort/cap behavior when preparation is not enabled. Adaptive mode treats the incoming `maxTokens` as a hard ceiling; it may select a lower cap, never a higher one. A task's minimum useful cap must fit or the request is rejected before inference. No silent truncation or paid/smaller-model substitution.
- Existing auth, owner consent, quota ceilings, exact full reservation, lease, replay protection, deadlines, cancellation, conservative unknown charges, and one-way classified pre-output fallback.
- Gate D stop: do not extract or teach Cherry product knowledge, author app-specific skills, access ledger data, add native tools, or integrate into the original Android app without a separate explicit owner discussion and approval.

## Planned implementation
1. Bundle the three reviewed v0.1.2 generic SKILL.md sources and catalog as static, trusted Worker module data. No filesystem access, remote skill downloads, arbitrary paths, scripts, or user-supplied skill text.
2. Prepare only the current user query plus the most recent contiguous prior user/assistant messages when C1c1.1 says context is required. For self-contained turns, omit old history. If the dependent turn has no safe bounded history, include only the current turn and a concise trusted instruction to ask rather than guess.
3. Route with the existing deterministic multi-label router. Include only selected Procedure/Gotchas excerpts; never include catalog labels, fixture expectations, research notes, authoring metadata, or references in provider prompts. Skill guidance grants no tool or action authority.
4. Build each provider's final payload once from the effective request using the existing adapter: Cloudflare's supported thinking flag and Groq's GPT-OSS reasoning effort remain provider-specific. Keep shared skill content model-independent.
5. Add a bounded adaptive budget policy for the injected C1c preparation path. Task depth is classified from the current request and selected generic skills. Candidate caps are quality-first ladders (simple 512; standard 2,048 down to 1,024; complex 4,096 down to 2,048; deep 8,192 down to 4,096). The incoming `maxTokens` is the hard ceiling. Never lower below the task class's minimum useful cap; reject with a safe budget error if no candidate fits.
6. Use an authenticated, prompt-free `admissionSnapshot` only as an advisory preflight. Estimate the exact serialized provider payload, including selected skills, included history, delimiters, and completion cap. Respect the smaller active Groq TPM header, local daily/minute/RPM ceilings, Cloudflare daily reserve/block, owner provider pin, and per-request secondary consent. The later `SecurityGate.begin` transaction remains authoritative and atomically rechecks and reserves the exact same payload. A stale snapshot may reject safely; it must never bypass a quota.
7. Pass those exact prepared payloads to dispatch and fallback. Count each provider attempt separately. Keep the default Worker constructor without a C1c preparer so this remains an injected offline experiment until C1d/C2 and explicit later review.

## Tests required before accepting C1c2
- Existing protocol, gateway, security, skill compiler, 60 draft router labels, and 22 bounded-context cases remain green.
- Self-contained request excludes old history; dependent follow-up includes only a contiguous bounded suffix; missing/oversized context is not silently invented or promoted.
- Only selected skill excerpts are injected; all other skill IDs, client system messages, tool IDs, and arbitrary text are rejected or absent.
- Fixed v1 requests preserve effort/cap. Adaptive requests never exceed the incoming cap, choose the highest feasible candidate at or above the task minimum, and fail closed below that minimum.
- Exact provider-specific payload bytes (including skills/context and completion cap) equal the bytes dispatched and the bytes reserved.
- Capacity planning honors Cloudflare reserve, Groq local limits and active smaller headers, owner pin, consent, cooldown, RPM/day limits and busy leases. Atomic begin remains the final authority under stale-snapshot races.
- Fallback remains one-way, once-only, consent-bound, pre-output only, and uses its own exact prepared payload/reservation. No fallback on ambiguous 429, cancellation, visible partial output, unknown remote state, or side effects.
- Preparation is deadline/cancel bounded and makes no provider/network call. Default Worker stays disabled and does not import the preparer.

## Explicit non-goals and acceptance gaps
No live Gemma/Groq inference, no claim of Burmese answer-quality improvement, no independent held-out router score, no provider account/billing verification, no deployed Worker changes, no physical-device test, no Android probe/product source change, no user data or real app knowledge. C1d must perform limited paired synthetic model evaluation after its separate gate; C2 must validate phone lifecycle/cancellation/recovery. Stop before Gate D until the owner discusses the pending Cherry-feature teaching requirements and explicitly approves.

## Evidence references
- Governing architecture: `docs/cherry-smart-ai-cloud-migration-master-plan-from-2205.md`, sections 9.1–9.10.
- Current skill router: `skill-router.mjs` and `context-router-cases.json`.
- Provider adapter contract: `../c1b/provider-adapters.md`.
- Reservation and fallback authority: `../security.mjs`, `../gateway.mjs`.
- Hosted model fields/errors and current Groq limits were rechecked 2026-12-14 against the official provider documentation. These are API contracts, not a guarantee of the owner's current account allowance.
