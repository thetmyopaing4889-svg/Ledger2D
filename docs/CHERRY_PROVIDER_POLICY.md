# Cherry AI provider changes · isolated Dev candidate

[Master plan §§19.14–19.15](cherry-smart-ai-cloud-migration-master-plan-from-2205.md) · [Research baseline](CHERRY_AI_TOKEN_TOOL_RESEARCH.md)

## Operation

The Lite Worker owns the allowed routes. Phone requests never set upstream URLs, credentials or model IDs. Global Lite, Dev and free-account gates remain mandatory. Only use accounts with no paid overflow. The Worker cannot guarantee that a provider will keep a free offer or prevent an upstream billing change after checking it.

* Without `CHERRY_FREE_ROUTES`, Auto tries Cloudflare Gemma first for both work and chat, with Groq as the alternate. Equal route lists skip the legacy question-based role selector. Only explicitly different lists use that selector in Auto. Check deployed configuration for an override before testing. To retire a route remove it from both arrays. To stop all new inference set `{"work":[],"chat":[]}`. A malformed policy closes both paths. A manual preference cannot reinstate an excluded route. This policy applies to Lite, not the separate historical experiment endpoints.
* After a Cloudflare quota rejection (3036), keep a 60-second hint on the same Worker environment. During this delay a new Auto question can start on Groq, consuming the single switch allowance. A skipped open counts as no inference. Respect Groq backoff and stop if neither is available. When the hint expires, try Gemma on the next new Auto question. This is a local retry policy, with no shared quota estimate, reset guarantee or extra probe.
* Example reversible work and chat policy with Groq disabled: `{"work":["cloudflare"],"chat":["cloudflare"]}`. Deploy configuration through the existing Worker controls. No phone update is needed to reorder already-supported providers.
* A compatible protocol 55 phone advertises `X-Cherry-Providers: v1`. It accepts only the two legacy pairs and the dated SandBase free pair. Old Check 69 never receives SandBase. A new unrecognized model pair still needs compatibility review and a phone update. The header declares compatibility only, not user consent.
* Explicit pre-output rejection may switch once. A signed continuation keeps its route and switch state. If the route is withdrawn, a verified local answer may finish, but additional inference stops. Do not replay an unknown transport outcome, a partial answer or a phone operation. Only the owner's verified local receipt proves a write.

## SandBase trial prerequisites

Disabled by default. No test account, AI traffic, paid access or deployment was activated by this work. The [dated free route](https://www.sandbase.ai/models/deepseek/deepseek-v4.1-flash-1214-free) is distinct from its paid counterpart. The [terms](https://www.sandbase.ai/terms) do not guarantee ongoing availability. Review [data handling](https://www.sandbase.ai/privacy) and actual account restrictions before any connection. Use synthetic data only until an explicit privacy review and owner authorization.

1. Review the authenticated [model detail](https://sandbase.ai/docs/guides/billing) response for the exact free ID. Verify zero cost for all operations including reasoning, cached inputs and tools. Check streaming, function calls, usage fields, permitted data and account-level billing controls. If uncertain, leave the route off. A model name alone is insufficient.
2. After review only, derive the SHA-256 pin locally with the exported `modelPin(detail)` from `lite/provider-policy.mjs`. It covers id, model_card, unified_schema and supported_modes with recursively sorted object keys. This is a change detector, not an automated interpretation of the pricing formula. Never auto-approve a new digest. Only the exact reviewed shape is accepted. Store the key as the Worker secret `SANDBASE_API_KEY`. No credential belongs in Git, APK, chat or diagnostics.
3. In an isolated approved trial only, set `SANDBASE_FREE_PIN`, `SANDBASE_FREE_REVIEWED=true` and `CHERRY_FREE_ROUTES={"work":["sandbase","groq","cloudflare"],"chat":["cloudflare","groq"]}`. Only the first eligible route and at most one alternate are used. Each SandBase attempt performs a metadata GET before sending any prompt. Unavailable, oversized or changed metadata blocks dispatch. A preflight rejection may appear as an attempt without provider usage. A change between check and POST remains possible. Legacy providers use the existing free-account assertion and explicit disable controls, not live pricing lookups.
4. Separately set `CHERRY_TOOL_GUIDE=v1` to test compact v55 descriptions on all routes. Removing this switch restores the full original menu. Preserve all actions, fields, the original system instruction and authorized evidence. Direct calls need no extra discovery. Optional dashboard view help carries no authority. Unknown views are rejected.

## Acceptance and rollback

Run the full Gateway suite, Android tests, lint and Worker dry run. Compare actual cold and warm input, total calls, cost, refusal rates, correct tool selection and latency on both existing providers before adoption. For SandBase, verify real metadata and event shape on a separately authorized synthetic trial. Confirm Myanmar names, number words, cancellations, missing fields, profile preview, read receipts and device behavior together. Verify keyboard and Back on physical hardware. Historical test success cannot establish current provider availability.

To roll back restore the default routes and disable the guide, remove the SandBase review flag and revoke its secret. Keep old providers disabled if their terms are no longer acceptable. Never switch to a paid model automatically.

### Temporary tool guide

For an authorized, time-limited Dev experiment use the server binding `CHERRY_TOOL_GUIDE=v1-until:<13-digit UTC epoch milliseconds>`. A segment opened at or after the deadline uses the standard tool descriptions. Requests already in progress can finish. Signed phone receipts are still checked. Unknown values keep the standard menu. The deadline changes the guide only. It does not enable a new provider or roll back the entire Worker. For early rollback redeploy the recorded previous version. Never copy a secret value to a script, client or trial report.
