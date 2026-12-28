# Cherry AI token usage and tool discovery

2026-12-28 · Research for Check 69, Dev v45 and protocol 55. No change to the [governing decisions](cherry-ai-current-governing-decisions.md) or [master plan §§9, 17, 19.4](cherry-smart-ai-cloud-migration-master-plan-from-2205.md). Keep the free-only boundary.

## What happened on the phone

In [steps 126–127](CHERRY_AI_PROGRESS.md), Groq rejected a request with HTTP 413. Auto switched to Gemma before any visible answer. The phone returned a real profile preview in 40 ms. The full turn took 5,886 ms. A preview does not establish a save.

[Groq describes 413](https://console.groq.com/docs/errors) as an oversized request. Its [published limits](https://console.groq.com/docs/rate-limits) list 8,000 tokens per minute for GPT-OSS 120B on Free. The [model context window](https://console.groq.com/docs/model/openai/gpt-oss-120b) is separate. A single over-budget request is plausible. The actual organization limit and requested-token count were absent from this error receipt. Neither daily exhaustion nor an exact rejection threshold has been established.

Gemma reported 9,548 input and 17 output tokens during discovery, then 9,597 input and 46 output to request the preview. At [published Cloudflare rates](https://developers.cloudflare.com/workers-ai/platform/pricing/) the illustrative gross equivalent is (19,145 × 9,091 + 63 × 27,273) / 1,000,000 ≈ 175.77 neurons. This does not measure actual deductions or Groq usage. One direct call could avoid a round, but a different model decision could change both the cost and result.

## What the Gateway sends

The [v55 registry](../experiments/cherry-cloud-gateway/lite/agent-loop.mjs) and [selection logic](../experiments/cherry-cloud-gateway/lite/deferred-tools.mjs) already support deferred discovery. Offline enumeration with all v55 capabilities and history enabled found 24 distinct reachable definitions, eight initially visible. Loading profiles or dashboard separately returned byte-identical menus to the initial menu. The receipt recorded two equal schema sizes, but did not identify the actual group. Directory creation was already callable.

The initial JSON tool array used 21,308 bytes. One function, read_dashboard_detail, used 16,048 bytes, including a description of 11,738 bytes. It covers 45 views and 37 properties including continueAfterRead. The description also includes stale language about repeated phone approval. Reconcile guidance with automatic authorized reads and preserve all native security checks.

## Offline size experiment

Reconstructed synthetic first requests from the committed v45 Gateway code with provider transports stubbed. Used the ordinary o200k ranks, illustrative Harmony function rendering and constant 107-token wrapper from step 127. Reconstructed the 47,359-byte example with four prior messages and ASCII 80. Kept all message text, eight visible function names, dashboard fields and enum values, and the output ceiling unchanged.

The first prototype replaces only the long dashboard description with a 160-token overview. The second also offers an optional string view argument on the discovery tool for targeted documentation, drops the redundant profiles listing from this synthetic menu and points the model to visible tools. Its reconstructed request was 36,499 bytes. No runtime view-help implementation or provider test was performed.

| Synthetic first call | v45 input estimate | Short overview | Overview and revised discovery |
| --- | ---: | ---: | ---: |
| Directory count | 9,059 | 6,882 | 6,881 |
| Follow-up 80 | 9,145 | 6,968 | 6,967 |
| Follow-up ၈၀ | 9,146 | 6,969 | 6,968 |
| Compare default and morning draw rates | 9,958 | 7,781 | 7,780 |

On the ASCII follow-up, estimated tool text fell from 4,254 to 2,076 tokens. The complete input estimate fell by 23.8%. Repeating the size calculation with each additional current group separately, while holding the ASCII conversation constant, produced 7,152 for compound, 7,204 for results, 7,405 for reports, 7,465 for settings, 7,629 for exports and 7,733 for entries. These are schema sensitivity checks. Actual discovery messages, results, accumulated groups and output may add more. The rate comparison leaves only ~220 input tokens of room against an illustrative 8,000 TPM. Two uncached calls of 6,967 already sum to 13,934 input tokens. Passing individual and whole-turn limits needs live evidence.

For replication, the short overview in the sizing experiment was

> Read a native dashboard view. Use verified IDs for named accounts. Draw reads require explicit date+session. AGENT_PROFILE compares current and draw rates (agentId,date,session); CUSTOMER_PROFILE adds customerId for commission. TERMS covers draw rate/closed digits/limits only. AGENT_LIST or CUSTOMER_LIST (agentId) page by afterId, never identity proof. Use only requested scope; explicit all for aggregates. Periods use start,end; pages require nextOffset+snapshot. Keep current vs recorded accounts separate, pending/null is unknown, never net distinct accounts. QUICK_REVIEW is hypothetical; history is retrospective only. No predictions, payments, changes or exports. SCREEN_HANDOFF prepares an owner-opened button only. SMART_IMPORT checks existing count only. Request dashboard guidance by view when unsure.

This text measures size only. It omits detailed per-view conditions, so do not ship it alone. Preserve the applicable conditions for each view in the registry, the actual validation and model guidance. Neither the estimate nor a schema count proves accuracy.

## Recommended experiment

1. **Measure refusals and successful calls.** Record only classified HTTP status, validated numeric requested/limit fields if explicitly returned for TPM, numeric token limit and remaining headers, normalized reset duration and provider-reported cache usage when present. Never persist raw provider errors, organization IDs, keys or prompt contents. Keep unknown separate from zero. Preserve bounded pre-output fallback and no replay of uncertain actions.
2. **Keep model choice open.** Preserve the full shared instruction, history, user evidence and active capabilities. Let the model directly select common tools and request detail for any view. Generate a concise common menu and detailed, versioned guidance for each view from one registry. Include purpose, required fields, distinguishing examples, permission class, result meaning and unknown states. Make details available on demand and include relevant interpretation constraints alongside native evidence. Keep existing action names, validators and protocol compatibility. Offer discovery only when it adds information, accounting for the negotiated capabilities. Do not force a search before a valid call or use keywords to gate intent.
3. **Control successive calls.** Use the existing native renderer for verified simple results when appropriate. Preserve continueAfterRead, optional bounded compound reads and further model reasoning for multi-part tasks. Keep fresh signed evidence, cancellation, identity checks, native previews and owner confirmation for changes. No generated code execution or additional provider is needed. [Groq tool support](https://console.groq.com/docs/tool-use/overview) lists local calling but no parallel calling for this model.
4. **Keep stable prompt content reusable.** Maintain deterministic tool ordering, keep timestamps and changing context after shared content, and verify real cache hits. [Groq prompt caching](https://console.groq.com/docs/prompt-caching) works automatically for GPT-OSS 120B. It matches exact prefixes, is best effort and credits cached tokens after processing. It cannot guarantee admission on a cold call. [Workers AI caching](https://developers.cloudflare.com/workers-ai/features/prompt-caching/) is model specific. Do not assume a Gemma discount or reuse prior ledger answers.
5. **Test capability before release.** Compare baseline and candidate on both providers with identical synthetic tasks, including first requests after idle, consecutive calls and longer permitted conversations. Run [original probes](CHERRY_AI_INTELLIGENCE_63.md), [additional probes](CHERRY_AI_PLAN_AUDIT_65.md) and all suites. Cover all 24 tools and 45 views, unfamiliar paraphrases, numeric and word replies, corrections, cancellation, collisions, stale receipts, pagination, pending rates and compound requests. Record direct Groq success separately from fallback, invalid calls, unnecessary discovery, total turn tokens, cache, latency and native correctness. Block rollout for capability loss, false claims or weaker confirmation. Follow the [combined phone checklist](CHERRY_AI_DEV_PHONE_CHECKS.md) before acceptance.

## Source comparison

[OpenAI tool search](https://developers.openai.com/api/docs/guides/tools-tool-search/) and [Anthropic advanced tool use](https://www.anthropic.com/engineering/advanced-tool-use) both demonstrate deferred definitions. Extra discovery can increase latency. Apply the design through Cherry's existing local catalogue. Provider-specific search flags and vendor benchmarks cannot be assumed to apply to Groq or Gemma. [Anthropic tool evaluation guidance](https://www.anthropic.com/engineering/writing-tools-for-agents) supports testing real workflows and measuring redundant calls. [MCP tool contracts](https://modelcontextprotocol.io/specification/2025-11-25/server/tools) illustrate schema and change notifications. A registry version and compatibility tests suffice for this experiment without a protocol migration.

## Phase 1 · direct Groq comparison, 2026-12-28

[Node trial](../experiments/cherry-cloud-gateway/groq-trial.mjs) and [tests](../experiments/cherry-cloud-gateway/groq-trial.test.mjs) exercise the real Lite v55 request builder, provider adapter, tool parsing, grants and continuations. No Worker imports the trial. The question, four prior messages where applicable, system instruction, output allowance and tool permissions are held constant for each pair. The trial permits Groq only for both preferences so a successful fallback cannot count as a direct success. This is independent of Auto route selection. All identities, counts and rates are fixture data. Native receipts come from the fixture after validation of the exact requested action. There is no save or device access.

Running `node groq-trial.mjs` in `experiments/cherry-cloud-gateway` makes zero network calls. The offline transport scripts direct tool use and a separate catalogue-first path for each pair. The table sums serialized upstream request bytes **over the entire turn**. The fixture HTTP statuses and timings are simulated. Usage remains unknown. The scripted paths establish no preference or accuracy for a live model.

| Fixture | Direct full | Direct compact | With discovery full | With discovery compact |
|---|---:|---:|---:|---:|
| Count both | 46,799 | 35,808 | 93,927 | 71,945 |
| Follow-up 80 | 47,359 | 36,368 | 95,047 | 73,065 |
| Follow-up ၈၀ | 47,363 | 36,372 | 95,055 | 73,073 |
| Follow-up ရှစ်ဆယ် | 47,378 | 36,387 | 95,085 | 73,103 |
| Correct 70 to 80 | 47,414 | 36,423 | 95,157 | 73,175 |
| Identity and morning rate comparison | 102,409 | 80,427 | 153,755 | 121,400 |

The direct rate comparison takes two inferences, plus one if discovery occurs. An extra catalogue round can exceed the entire saving. Retain optional discovery. Never route by matching the spelling of 80. A direct count or preview needs its approved receipt. The rate pair must include the correct date and the distinct values 80 and 85. A successful identity read followed by a refusal fails.

### Controlled live usage

Use an approved isolated runtime with an existing free-only account and outbound Groq access. Never extract a Worker secret or include it in diagnostics, command-line arguments or git. A Cloudflare Worker secret is not available to a local Node process. No public test endpoint is added. Require explicit review, `FREE_ACCOUNTS_CONFIRMED=true`, `CHERRY_GROQ_FREE_TRIAL=approved-synthetic-only` and the protected `GROQ_API_KEY` environment binding. Otherwise the live command stops before dispatch.

Run one explicitly chosen turn with `node groq-trial.mjs --live count full`. Compare with `compact` after the rate window clears. Cases are count, ascii, myanmar, words, correction and rates. Permit up to three provider attempts per turn. Let the model decide on discovery. Record order, cold versus consecutive runs, HTTP status, reported usage and latency. Respect retry hints. Stop on unclear transport. Avoid automatic retries. Retain only numeric limit and requested counts from an explicit oversized TPM response. Treat other 413 responses as unexplained size rejections. A missing usage event leaves total tokens unknown. No billing inference. A passing receipt is a narrow check, with full capability and physical UX still subject to the [combined review](CHERRY_AI_DEV_PHONE_CHECKS.md).
