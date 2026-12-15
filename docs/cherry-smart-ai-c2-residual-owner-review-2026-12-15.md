# Cherry AI C2 residual-risk and temporary-access owner review

Date: 2026-12-15. This is an evidence handoff for explicit owner disposition, not a claim of C2 acceptance, a device identity report, or authorization to continue D2b–D4. Sources: [Cloud Master Plan §9–§10](cherry-smart-ai-cloud-migration-master-plan-from-2205.md), [Implementation Status C2 checkpoints](cherry-smart-ai-implementation-status.md), especially the physical-phone, receipt-sidecar, v21 deployment, owner-page and device-list records.

## What is evidenced

- Before Dev v21, the owner observed a Gemma route receipt with 365 input + 366 output = 731 provider-reported tokens, and a Groq route receipt with 411 input + 118 output = 529 provider-reported tokens. These are provider-reported token fields, not exact per-request billed quota or Cloudflare neuron usage.
- Earlier phone tests observed partial text retained on local cancellation and network interruption, truthful unknown completion, usable controls, recovery after quiet period, and a recent-app removal/reopen without re-pairing. The owner reported a revoked credential was rejected with HTTP 401; the screenshot/evidence was not captured for that final rejection.
- Server-side regression exposed premature lease release after downstream stream cancellation. The narrow fix was tested at 250/250 gateway tests and deployed to Dev Worker v21 at 100%, retaining v20 as rollback target. Existing reservations, lease and unknown terminal handling were preserved.
- Post-deployment owner screenshot shows the Owner Console page rendered. A later screenshot shows an authenticated paired-device list with two Auto-mode enrollments. This does not identify either enrollment as a particular APK or prove the v21 inference path.
- The owner previously asked to keep both currently listed test enrollments unchanged until validation and identity/disposition are resolved; do not clear credentials, create new pairings or revoke an unidentified entry.

## Known residuals — do not overstate

1. **Upstream cancellation/termination:** Android cancellation and AbortController/fetch signals request cancellation; Cloudflare AI.run does not receive the same direct abort signal. The current protocol cannot prove that upstream provider computation stopped. A lease expiry is an admission/replay boundary, not proof the provider stopped.
2. **Exact provider billing:** The current Gateway does not expose exact per-request billed quota. Provider-reported tokens, local reservations and account-wide snapshots are distinct. Do not label any as exact billed neurons/tokens.
3. **Physical deadline:** A physical provider deadline/timeout case has not been evidenced.
4. **Post-v21 inference:** v21 deployment, binding preservation, owner page and device-list read are evidenced; a post-deploy provider inference receipt is not.
5. **Temporary access:** Two Auto-mode enrollments were visible in the latest owner screenshot. The entries are not mapped to specific installs. Do not revoke an unidentified entry. The owner should decide when validation is over and which identified temporary enrollments to revoke.

## Existing conservative behavior to retain

- Unknown remote completion remains explicitly unknown; partial output is retained and never shown as completed.
- Conservatively reserve usage when exact provider usage/termination is unknown; do not reconcile downward or claim an exact balance.
- Retain the lease after an opened stream until a trusted terminal receipt or the existing bounded expiry policy; do not replay uncertain operations or automatically retry after partial output.
- No new provider, paid fallback, hidden inference, quota increase, or broadened consent.
- No additional phone test merely to repeat already observed cancel/network/restart/provider-receipt cases. Any further test must close a specific gap and use synthetic prompts.

## Owner decision required before D2b–D4

**Proposed limited residual acceptance:** accept that exact upstream stop and exact provider-billed per-request usage cannot currently be proven, and that the physical deadline and post-v21 inference evidence remain outstanding; permit only continued bounded Dev/offline work under the conservative behavior above. This would not claim those gaps are solved, would not authorize private DB access or provider egress, and would not authorize D2b–D4 by itself.

Separately, temporary enrollment handling remains unresolved until the owner confirms validation is complete and the remaining listed devices can be identified safely. Do not revoke automatically.

If the owner does not accept these residuals, keep D2b–D4 blocked and do not invent a test that purports to prove upstream termination or exact billing. D2a's isolated synthetic retrieval work may be reviewed without activating real-source distribution.

## Current D2a boundary

The synthetic offline retrieval prototype and tests are complete at their recorded scope. The 53-document Knowledge Library, Core Instructions v1 and three skills remain unchanged and pinned. All 27 candidate excerpts remain partial, runtime not-approved and egress denied; five source references are for review only. Actual curated Knowledge/Source distribution, native DB reads, provider egress, production integration and UI work are not authorized by a generic “continue” instruction. The separate four-layer proposal still requires explicit owner review. F/G UI remains paused for the owner's additional input.

## Owner C2 limited residual acceptance and D2a real-excerpt review — 2026-12-15

In response to the preceding explicit C2 residual acceptance question, the owner agreed and delegated best-judgment continuation, requiring rechecks. Accept the documented limitations of exact upstream termination and provider billing, physical deadline and v21 inference evidence for continued bounded Dev/offline work; this is not evidence that the gaps are solved. Keep both existing temporary test enrollments unchanged under the prior disposition until validation is complete and identity/revocation can be handled safely. Do not clear credentials, re-pair, or revoke an unidentified device. No separate production distribution, actual model egress, real DB reads or D2b–D4 authorization inferred.

Add an offline-only real-excerpt review search check for the 27 already pinned candidates using the existing verifier, exact immutable blob ranges, no new corpus text, no body output or published assets. Search returns metadata only; the candidate-specific queries are coverage checks, not a held-out semantic benchmark, model test, or runtime retrieval authorization. All excerpts remain partial and runtime/egress denied. CI result must be read before claiming success. UI consultation before F/G remains binding.

