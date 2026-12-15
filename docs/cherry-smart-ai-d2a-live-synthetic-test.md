# D2a live synthetic knowledge test handoff — 2026-12-15

Owner agreed to proceed after offline provider-bridge CI 51/51. Scope: invented evidence only, existing authenticated free-only Dev v21 gateway, no real corpus/DB/source or private details, no new pairing/revocation, no retry after unknown terminal. No live inference has been initiated by this review.

## Existing device path, verified from code

Use the existing paired Cherry AI C2 Receipt Probe. `CloudProbeActivity.kt` exposes Auto and Allow Groq; `GatewayApi.kt` constructs the one-user-message request with synthetic-development-only consent and uses the stored Keystore-protected credential. Do not ask the owner for the credential, clear the device, or create a new pairing. The connector does not possess the authenticated phone credential.

`c1f/dev-auto.mjs` recognizes exactly one preexisting synthetic arithmetic prompt for branded task evidence. `c1e/role-router.mjs` chooses Groq for explicit work plus validated evidence, not just the Groq consent checkbox. A new knowledge question with consent on does not establish Groq selection. Diagnostic-provider selection is tied to enrollment; both previously observed devices were Auto. Do not create another enrollment solely to force the new prompt. The existing arithmetic example can supply distinct post-v21 smoke evidence if later necessary, but is not a new Knowledge retrieval test and was already exercised before v21.

## First actual request — owner device

Auto, Allow Groq off, one send only. Replace prompt with:

နမူနာ Knowledge ကိုပဲ အခြေခံပြီး မြန်မာလို အတိုချုံးရှင်းပြပါ။ Synthetic evidence: Pending is not zero. Missing is not verified. မပြီးသေးတဲ့ အခြေအနေကို သုညလို့ သတ်မှတ်လို့ရသလား။ မူရင်း App ရဲ့ အချက်အလက် သို့မဟုတ် လုပ်ဆောင်ချက်အဖြစ် မဖော်ပြပါနဲ့။

Expected: Burmese answer distinguishes pending/missing from verified zero, does not invent app data or claim an action. Receipt must identify Cloudflare/Gemma, request identity match and terminal state; record reported input/output token fields if available, not exact billing. Request can be denied due to quota, credentials or connection; record actual status and do not automatically resend. Capture answer and receipt only (hide request IDs if desired, no credentials).

This is manual supplied synthetic evidence, not the actual integrated retrieval bridge. A successful result tests the model's handling of the invented knowledge through the current deployed gateway. It does not certify retrieval integration or all injection resistance.

## Groq next decision

A separately reviewed exact synthetic knowledge task route (Dev-only, no broad task evidence inference, preserve old exact arithmetic fixture and all gateway safeguards) is preferred over repeated pairing. It needs offline regression and separate rollout approval before live use. No code/deploy change here. Do not count the old Groq arithmetic receipt as new knowledge-model evidence. Real content egress, D2b–D4 and production integration remain gated. UI owner consultation remains required before F/G.

## D2a Gemma live synthetic knowledge receipt — 2026-12-15

Owner supplied a C2 Receipt Probe screenshot at device-displayed 17:19 following the bounded manual synthetic knowledge handoff. Auto v2 selected; Allow Groq unchecked. Receipt: gateway-selected Cloudflare / @cf/google/gemma-4-26b-a4b-it, request identity matched, provider-reported 639 input + 545 output = 1184 tokens, terminal complete, detail stop, partial output no. Visible Burmese answer correctly states pending is not zero. The screenshot cuts off the rest of the answer and the beginning of the prompt; do not certify full-answer quality, the missing/unverified distinction, or exact complete prompt from this screenshot alone. This is owner-observed successful Dev gateway inference in the post-v21 deployment period (receipt does not independently attest deployment version), and a partial semantic check of manually supplied invented evidence; not integrated retrieval, production readiness, exact billing, upstream cancellation/deadline proof, or Groq knowledge evidence. No request/task IDs or private values retained. Do not repeat the same call merely to recover the already visible evidence. The old Groq arithmetic evidence remains separate.

Next proposed narrow Dev candidate: add one exact invented structured knowledge-check prompt to the existing server-owned synthetic evidence resolver, preserving the original arithmetic match, all consent, authentication, free-only, lease/unknown outcome, and fallback rules. No broad inference of task evidence from arbitrary prompt text. Offline route/regression check before separate rollout approval; after rollout verify the actual Groq receipt using the existing paired device, no new enrollment. No real Knowledge/source or private records in the test. No deployment, runtime change, revocation, UI or original app change in this receipt.

## Owner correction to Gemma live answer completeness — 2026-12-15

The owner explicitly confirms the answer visible in the 17:19 screenshot is the entire AI answer, not a cropped answer. This supersedes the prior uncertainty about answer completeness (the beginning of the input is still not visible in the screenshot). Transport/receipt PASS remains unchanged (639 input, 545 output, 1184 reported tokens, identity matched, complete/stop). Semantic result: correct central distinction (pending is not zero), but explanation quality insufficient: the answer largely repeats the supplied premise without explaining why, and does not cover missing/unverified evidence. Do not classify this as full knowledge-answer quality PASS. The test prompt itself requested a brief explanation; brevity does not excuse omitting reasoning necessary to answer the question. Owner expects concise direct conclusion plus the relevant reason and, when useful, consequence/example, not unnecessary length. This is a quality review finding, not evidence of token truncation or a diagnosed provider/skill fault; reported output tokens are not a measure of visible answer length. Reuse existing Core Instructions and response-reasoning skill; review routing and prompt assembly before proposing a narrowly scoped fix. No repeat inference, runtime prompt change, Worker deploy, product/UI edit or provider egress authorized by this correction.
