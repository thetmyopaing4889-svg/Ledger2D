# Cloud-led phone reads · 2027-01-01

Offline only. No endpoint, database, secret or inference. Node 22+ from this folder.

```sh
node --test delegation.test.mjs
node delegation-bench.mjs
node delegation-budget.mjs
# Optional private inputs, deliberately kept outside Git
node delegation-replay.mjs /path/to/cherry-v9a.suite /path/to/cherry-v9a-phone.jsonl
```

## Contract

A parsed, completed Cloud proposal names one job. The synthetic host has an independent scope, request ID, permission, expiry and revision. This is an in-memory single-use test grant. Only the app could provide the real authorization, snapshot, revocation and signed continuation. Cloud gets clarification or a structured result. The simulated adapter always requires exact typed fields. The pilot supports three readers from the protocol 55 registry. It inventories all tools and views. It never executes a write, sends an arbitrary command, resolves ambiguous names by guessing or retries a failed read.

| Job | Native requests | Return |
| --- | --- | --- |
| Registered count | read_directory_count, agents/customers/both | Exact nonnegative counts |
| Agent payout | read_directory_identity then read_dashboard_detail, AGENT_PROFILE | Default and draw payout strings |
| Customer commission | Customer identity, linked agent identity, CUSTOMER_PROFILE | Profile and draw basis points, including zero |

Names, dates, IDs and rates remain outside the local proposal prompt. The model gets an English goal and categorical state. Each proposed next read must match the allowed transition. The app validates dependencies and result shapes using existing modules. A missing draw stays null. An unsupported task or unconfirmed response must return to Cloud without inventing data. The compact menu and abbreviated text are test fixtures. In production the complete route, product instructions, memory, current consent and knowledge access must remain available.

## Two different comparisons

1. Controlled request-body simulation, same question and final answer pass, abbreviated synthetic prompts throughout. The per-step path serializes a three-tool subset and prior results. One-task arms serialize one tool plus a compact final pass. Their Cloud input is identical by construction. Local decisions are scripted. This measures envelope overhead only.

| Task | Per-step bytes | One task, native bytes | One task, scripted V9 bytes |
| --- | ---: | ---: | ---: |
| Count | 3223 | 1890 | 1890 |
| Agent | 6778 | 2201 | 2201 |
| Customer | 10296 | 2105 | 2105 |

2. The existing groq-trial.mjs compact baseline verifies the complete scripted response, including the existing answer path. The budget experiment captures the outbound bodies with an offline transport. It keeps the first body’s full original system and user text verbatim. It replaces only the advertised tools for dispatch and estimates a second, tool-free answer body from the original context plus the call and receipt. The old guidance still references existing tools, so the resulting hypothetical bodies must never be sent as production prompts.

| Task | Existing bytes | Dispatch | Extra Cloud answer | Sum | Difference |
| --- | ---: | ---: | ---: | ---: | ---: |
| Count | 35808 | 26219 | 25734 | 51953 | +45.1% |
| Agent | 80427 | 30162 | 29778 | 59940 | −25.5% |

All values are serialized UTF-8 request bytes. No measured tokens, cache hits, fees or performance estimates. The count baseline already finishes after one inference. Reducing tool overhead alone does not guarantee lower total usage.

## Replay limits and next checks

The replay verifies both original file hashes, the model identifier and exact prompt matches. F020/F012 and F014/F019/F005 match the scripted actions independently. F040/F003/F002 disagree for counts. These are selected historical examples, with no claim of fresh held-out accuracy. The V9a Android lab records unknown finish for the String interface. Strict replay stops before any read. Scripted comparisons never promote unknown to stop.

Keep any later Android experiment isolated. Record completion, interruption and truncation distinctly. Test new model-produced tasks, missing parent, stale state, wrong dates, role collisions, owner cancellation and device restarts. Measure each provider attempt and the whole user task, including retries, cache, latency, PSS, unsuccessful and unsupported routes. Compare native execution, local inference and existing Cloud orchestration at equal capability. Preserve the original checks for ၈၀, 80, ရှစ်ဆယ် and corrections. Resolve count evidence and completion reporting before considering training.

## Single local lookup comparison · 2027-01-01

The host can opt into `rateMode='firstLookup'` before opening a synthetic grant. Cloud still supplies the complete, typed task. V9 proposes only the first identity lookup. The app follows the fixed recipe after one exact identity match. It verifies the linked parent for a customer and requires the correct profile, IDs, day, session, revision and receipts. The model never authorizes downstream operations. The default experiment still asks for each step. Both arms stop on an unconfirmed first proposal. Neither retries through the native-only comparison.

| Synthetic job | Model proposals per step | First lookup only | Native-only control | App reads in each | V9b timings of omitted proposals |
| --- | ---: | ---: | ---: | ---: | ---: |
| Agent payout | 2 | 1 | 0 | 2 | 3,863 ms |
| Customer commission | 3 | 1 | 0 | 3 | 4,660 + 4,198 ms |

Scripted proposals produced identical read sequences and evidence across controls. First lookup alone received the original V9b input for that stage. The historical first steps took 4,176 and 4,671 ms. Historical timing sums describe the separate component calls. There is no new device latency measurement. The pinned phone replay kept unknown finish, rejected both tasks in both model modes and allowed zero reads. Recovering a reliable native completion signal remains a separate gate.

### Cloud requests

The current protocol 55 Lite handler ran in process with a scripted provider and synthetic receipts. The customer run accepted three signed continuations before the final scripted answer. The two-pass estimate retains the original first prompt, substitutes the scoped tool and adds a tool-free answer pass. It uses the same size calculation as the earlier budget experiment. Original tool instructions and the hypothetical tool differ. Do not send these bodies or treat them as demonstrated model performance.

| Job | Existing body sizes (bytes) | Existing total | Hypothetical dispatch + answer | Size change |
| --- | --- | ---: | --- | ---: |
| Agent payout | 39,751 + 40,676 | 80,427 | 30,162 + 29,778 | −25.5% |
| Customer commission | 39,634 + 40,585 + 41,027 + 42,025 | 163,271 | 30,045 + 29,682 | −63.4% |

Delegating the complete job can reduce the number of Cloud turns. Changing only how the phone executes that job leaves the simulated Cloud requests identical. For these fully specified tasks the native-only control needs no inference. Keep it as a comparison when evaluating the local model's added value on tasks with genuine choices. Preserve the one-pass count route. Provider usage, quota, latency and retries need separate measurement with matched capabilities.

Run from this folder. The optional private replay validates the original suite and log hashes, the V9b evaluator and matching serialized prompts before comparing observations.

```sh
node --test rate-comparison.test.mjs
node rate-comparison.mjs
node rate-comparison.mjs /private/cherry-v9a.suite /private/cherry-v9b-phone.jsonl
node rate-baseline.mjs
node delegation-budget.mjs
```

## Two-pass synthetic transport · 2027-01-01

Run `node --test rate-turn.test.mjs v9b-evaluate.test.mjs`. The experiment accepts only two fictional fixtures and an injected transport. The Cloudflare Gemma and Groq adapters and stream parser receive simulated responses. No live flag, user messages, endpoint settings or provider credentials are read. A host chooses the native control, first lookup or each step before requesting a Cloud proposal. A single read-only tool, matching guide, complete tool-call stream and independent synthetic grant are required. A tool-free second request includes only the question, guide, original assignment and compact verified result. A missing or ambiguous person or unconfirmed local response prevents that request. A local failure stops that task without substitution or a second phone attempt.

The two stages record input, output and cached input independently. A missing report keeps the affected sum unknown. Cache is a subset of input. All usage numbers provided by the tests are invented for validation. Exact text matching is a separate offline fixture assertion, never a user intent rule. These small prompts are unsuitable for the full product route. The grant is an in-memory test fixture. Live integration still requires the existing signed protocol, trusted device bindings and full-capability parity.

## Auto quota handoff · 2027-01-01

The offline rate-turn harness shares the Lite default order and Gemma cooldown. Explicit test preferences isolate each provider. Auto can switch once to Groq on an eligible pre-stream rejection at dispatch or answer. At answer time only the original assignment and verified result in the existing transcript are needed. No tools are exposed at that stage. Permission and task freshness are checked again before the alternate request. Inject a shared recovery object to simulate multiple tasks on one Worker.

Tests compare both providers' messages, tools and phone operations for agent payout and customer commission across the three execution modes. The quota fixtures also check revocation, interrupted streams and missing usage. These prove transport behavior with scripted output. The recorded V9b finish remains unconfirmed, and the harness is separate from live Lite traffic.

## Gemma rate measurements · 2027-01-01

Measured two fictional, fully specified questions via Cloudflare Workers AI REST using @cf/google/gemma-4-26b-a4b-it and the Dev free-account assertion. Gemma saw the Burmese question, the short role guide and one delegation tool. An isolated in-memory native control validated the task against its predetermined grant and returned verified synthetic data. No real ledger, Local model, Groq request or live gateway route was used.

The first English-only guide prompted unnecessary questions. The first agent capture was truncated by the connector, so its final usage and outcome remain unknown. The customer turn asked for both supplied names and performed zero reads. Adding a Burmese role and relationship glossary recovered the agent assignment. A customer proposal also supplied a count-only scope. Validation rejected it before any read. Describing exclusive fields in the schema then produced two matching assignments. The validator was never relaxed. Selection and clarification remain model decisions.

The initial answers preserved numeric values but exposed MORNING and basis points. The lab now supplies a short answer guide, a session label and exact percent strings from verified integer bps. This preserves 0% versus unavailable. We reused the successful dispatch streams to compare answer prompts. The figures below pair one measured dispatch with its corresponding new answer, excluding exploratory calls.

| Fixture | Cloud dispatch in / out | Cloud answer in / out | Combined tokens | Connector ms per call | Reported neurons, summed |
| --- | --- | --- | ---: | --- | ---: |
| Agent payout | 495 / 57 | 228 / 52 | 832 | 873 + 1,248 | 9.55 |
| Customer commission | 492 / 64 | 230 / 58 | 844 | 1,236 + 1,433 | 9.89 |

Each final pair reached an explicit answer stop. Manual review confirmed the requested morning of 2026-12-26, agent default 80 and draw 85, customer default 0% and draw 15%. Neither wording matched the exact test string. The agent answer omitted the name and the customer answer repeated 15% in an English parenthesis. These remain presentation issues. The two verified fixture paths made two and three synthetic reads respectively. No Local model made a decision.

The capture helper accepts a JSON array on stdin, with one body, stream and elapsedMs per stage. Start with `echo '[]' | node rate-trace.mjs agent` or use customer. It only emits a pending request or a replay result. No network code or credential belongs in the helper. Replay checks request equality, rejects unused captures and waits for a validated assignment before emitting an answer request. For connector size limits the measured streams retained choices, tool fragments, terminal events and final provider usage while omitting repetitive envelope metadata and intermediate usage deltas. The replay Response status is synthetic. Timings cover individual connector calls, excluding the human and replay gap. Neurons are sums of final provider usage, rounded to two decimals, with no quota or cash deduction inferred. Older 7,122-input-token directory counts used a different model, context and task. No percentage savings, phone latency or reliability estimate follows from this sample. Compare the exact same tasks and prompts before making a Local model savings claim.
