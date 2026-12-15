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
