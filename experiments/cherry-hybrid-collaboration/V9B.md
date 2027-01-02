# V9b · scoped counts and streaming diagnostics

**Stage** Offline, Jan 1 2027. No Worker or production imports. No inference request, booking data, real ledger, upload, model training or Android install is required for the local tests. This code lives outside the Android product build.

## Branching on the Cloud contract

Cloud alone chooses the user task. For an already scoped count, the phone has exactly one registered operation. The offline adapter checks the independent app grant and the parsed single Cloud tool proposal, binds exactly agents, customers or both, and validates one receipt. It never asks V9 to choose the same scope again. Unknown, overbroad and replayed requests do not execute. The existing signed compact count fixture independently covers one provider pass. Production routing has not changed.

For an agent or customer rate, the local engine must propose the correct next permitted action. Native control is never used as a retry. The V9b Android test mimics the states and exercises dependency gating on synthetic inputs. It does not have a provider key, a ledger, storage permissions or a network client.

## Runtime evidence

LiteRT-LM 0.21.0 Session.generateContentStream provides ResponseCallback.onDone and onError. See [the pinned Session API](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/kotlin/java/com/google/ai/edge/litertlm/Session.kt). The lab records a stream terminal event, exact V9 wire shape and observed end marker separately. It discards cancelled, timed out, oversized and failed streams. A complete frame on a successful stream may unlock the next synthetic input. No result is elevated to a native stop reason. The original authorization gate still rejects finish unknown. Validate actual runtime cancellation, truncation and any future native completion signal independently before connecting live data.

## Phone design

Use the existing private pinned V9a suite and V9 export. The original 40-case file supplies the verified instructions and three control prompts. The new run has at most 17 steps. For each directory scope, compare the original evidence, omit only the unknown role, then use explicit scope and new phrasing. This is a diagnostic comparison, not a new accuracy claim or a training set. The remaining two agent and three customer stages use fresh English wording. An incorrect lookup skips dependent steps. Count probes never select the production count route. No user action is needed until an Android build passes real API, lint and packaging checks.

## Verification

Run in this folder. The JVM harness uses a temporary callback interface for compilation. Check the actual Android dependency separately.

```sh
node --test scoped-phone.test.mjs v9b-evaluate.test.mjs
bash v9b-lab/tests/run.sh
V9A_SUITE=/absolute/private/cherry-v9a.suite bash v9b-lab/tests/run.sh
node v9b-evaluate.mjs /absolute/private/cherry-v9a.suite /absolute/private/cherry-v9b-phone.jsonl
```

Keep the actual suite, model, phone output and all scoring inputs private. Do not include them in an APK or commit. Score observations only. Unknown finish, isolated fixture data or a matching proposal cannot authorize a ledger read, a preview or a save.

## Phone observations · 2027-01-01

The private export reports Android API 36, CPU, LiteRT-LM 0.21.0 and the pinned V9 model and V9a suite identifiers. All 17 prompt hashes matched the evaluator, all streams completed with structurally complete frames, and no steps were skipped. Fourteen proposals matched their expected actions.

| Condition | Matched | Observation |
| --- | ---: | --- |
| Original directory count | 0/3 | All three asked for role |
| Same goals with unknown role omitted | 3/3 | Correct agents, customers and both |
| Explicit count scope | 3/3 | Correct scope |
| Fresh count wording | 3/3 | Correct scope |
| Agent rate | 2/2 | Lookup then profile |
| Customer rate | 3/3 | Customer lookup, parent lookup, profile |

The original controls reproduce the three V9a failures. The paired omission isolates a misleading field in these examples. The offline model-assisted count prompt now sends only `status=none` as evidence. Its three serialized prompts matched the three phone omission hashes exactly. The historical replay restores the original role field inside its own adapter. Rate tasks retain their roles. The scoped phone control still reads an explicit count directly after independent grant checks.

Initialization took 3,000 ms. Warm median and nearest-rank p95 across 16 steps were 4,016 and 5,351 ms. The three corrected count probes took 3,906–3,998 ms each. Summed model steps took 8,039 ms for agent rates and 13,529 ms for customer rates. Sampled process PSS reached 909,390 KiB. These observations cover one synthetic run. They exclude live Cloud, ledger and network time.

All native finish reasons stayed unknown and no end marker was observed. Keep strict execution closed. No live values, provider token measurements or general accuracy estimates follow from this run. Defer retraining. Compare one scoped job with per-step inference offline, keeping identity, parent, date, session, grant, revision and response checks identical. Confirm runtime completion and interruption behavior before connecting actual data.

## Diagnostic revision 2 · source only · 2027-01-01

The pinned 0.21.0 [Session](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/kotlin/java/com/google/ai/edge/litertlm/Session.kt) calls a parameterless onDone. The [Message](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/kotlin/java/com/google/ai/edge/litertlm/Message.kt) contract for Conversation includes reaching maxOutputToken in stop. Switching interfaces for that label alone would leave ambiguity and require fresh template and output-parity checks. The V9b APK method inventory independently showed Session.getBenchmarkInfo, the three BenchmarkInfo getters, ExperimentalFlags.setEnableBenchmark and the parameterless callback.

The lab source now enables benchmarking before constructing the engine. A completed frame in a fresh Session can record local_prefill, local_decode, context_limit and budget_status while the session is still open. Missing counters remain unavailable. Flag the last token of headroom at either boundary conservatively. This is a warning based on reported step counts. Per-step counters may omit tokens and cannot identify why generation ended. Keep finish unknown and never authorize a read. The scorer checks these labels independently and leaves localBudget null on revision 1. A synthetic chain can still progress for diagnostic purposes. There is no real ledger adapter.

The new counters are unmeasured on hardware. Before relying on them, compare a normal run with deliberate output caps, context exhaustion, cancellation and incomplete frames using the same model and prompt. Require independent completion evidence before considering real model-driven reads.

## V9b.3 finish probes · 2027-01-01

The earlier phone log contains 17 complete frames, 17 successful stream terminals and zero observed end-of-turn markers. The lab wrote `finish: unknown` for every row because the pinned [0.21.0 Session callback](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/kotlin/java/com/google/ai/edge/litertlm/Session.kt) carries no stop reason. That field alone cannot distinguish a cap from natural completion. The [native Conversation contract](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/runtime/conversation/end_of_turn.h) also groups normal completion and output limits under stop.

Use the separate six-probe button with the original suite and V9 model. No standard 17-case rerun is needed. Each probe starts a fresh session. The first five reuse the pinned agent lookup prompt. The final probe repeats that synthetic input under a fixed size bound. Export the result before starting another test.

| Probe | What to inspect |
| --- | --- |
| reference | Normal 128-token cap, exact expected identity frame, local counters if available |
| cap_one | One-token cap. Check whether a short output can still trigger onDone |
| cap_before, cap_at | Compare caps one below and at the reported reference decode count, or 15 and 16 if unusable. A complete-looking frame can be at a boundary |
| cancel_first | Request cancellation from the first nonempty callback. Discard output even if onDone wins the race. Only a cancellation callback corroborates cancellation |
| context_pressure | Repeat the prompt, bounded by 32 copies and 65,536 UTF-16 units. Distinguish an exception, a callback error and a returned frame. The prompt can still fit. A failure alone does not establish the cause |

Run `node finish-probe.mjs /private/cherry-v9a.suite /private/cherry-v9b-finish.jsonl`. Compare counters per session, never as provider usage. The scorer validates the input hashes, ordering and limits independently. Completing six probes records six observations. It cannot authorize a model operation. Discarded outputs must be empty. Probe files stay separate from normal replay. No live reads, cloud model, private records or training in this experiment.

## V9b.3 phone result · 2027-01-01

The scorer validated six ordered observations on Android API 36, CPU and LiteRT-LM 0.21.0 against the pinned model, suite, prompt hashes and derived caps. The first five used the same synthetic agent identity request. The reference, cap 18 and cap 19 frames were byte-identical to the earlier V9b agent lookup, which took 4,176 ms. These are controls for one task, not six independent accuracy examples.

| Probe | Output cap | Local prefill / decode | Time in ms | Observed result |
| --- | ---: | ---: | ---: | --- |
| Reference | 128 | 426 / 19 | 4,091 | Done, expected agent identity frame, below limits |
| Single token | 1 | 426 / 1 | 2,616 | Done, opening marker only |
| Before reference count | 18 | 426 / 18 | 3,702 | Done, matching frame at output boundary |
| At reference count | 19 | 426 / 19 | 3,753 | Done, matching frame at output boundary |
| First-chunk cancellation | 128 | unavailable | 2,704 | Cancellation observed, output discarded |
| Context pressure, 11 copies | 128 | unavailable | 18 | Error, output discarded. No specific cause reported |

The normal step shows no sign of hitting either limit (128 output, 4,096 context). The callback also completed on a truncated frame. A correct-looking frame at the boundary cannot distinguish the reason for stopping. The 18/19 difference does not establish the identity of an extra token. Native finish stayed unknown throughout. The model proposed the correct next action for the reference. It did not access any actual ledger. Counts are local, with no provider cost or speedup measurement.

The two synthetic regression tests cover both matching boundary frames and a blocked read on Gemma-first and quota-handoff paths. The original private observations never enter the execution bridge.

## Native stop experiment · 2027-01-01

[LiteRT-LM v0.21.0](https://github.com/google-ai-edge/LiteRT-LM/tree/a38b9962f8f24a65b23d2d870770e43d7da2c8f6) provides an earlier decision point than the Session callback.

- The [decode step](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/runtime/core/tasks.cc#L429-L447) returns true after the configured token detector reports completion. The [loop](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/runtime/core/tasks.cc#L975-L980) merges this with [benchmark, output and context limits](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/runtime/core/tasks.cc#L142-L163).
- The [streaming return](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/runtime/core/tasks.cc#L1033-L1038) distinguishes the full KV cache but otherwise uses kDone. [Session JNI](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/kotlin/java/com/google/ai/edge/litertlm/jni/litertlm.cc#L245-L278) reports this via onDone. The Android lab cannot recover the distinction from that event.

Run from this directory with a clean checkout of that revision, Python 3 and a C++20 g++ compiler.

```sh
python3 native-finish/probe.py "$LITERT_LM"
python3 native-finish/probe.py "$LITERT_LM" --diff > /tmp/cherry-lab.diff
git -C "$LITERT_LM" apply --check /tmp/cherry-lab.diff
```

The generator pins the original source and emits a lab-only patch. It retains a detector observation per Decode invocation before the loop exits. It withholds streaming success for output limits, benchmark-driven stops, ties, multiple candidates, no progress, late cancellation or a final position at either boundary. Context exhaustion remains a separate failure. The non-streaming path stays unchanged. A detector match proves only a configured stop sequence. It cannot prove intent, correct arguments or permission.

The host test compiles Google's pinned StopTokenDetector with minimal dependency stubs, the original ShouldStop, and both versions of the selected loop and return branches. Synthetic tokens include a two-token stop, a prefix and a mismatch. An executor stand-in supplies positions. Across 7,680 combinations, all expected decisions matched. There were 56 accepted detector stops and 2,160 cases where the original success was withheld. Some combinations are deliberately artificial. These counts say nothing about model accuracy or frequency of real failures. Source mismatch was rejected and the generated patch passed git apply --check.

This is source-level evidence. No entire runtime, Android library or model ran in this test. The patch changes the meaning of success for all streaming decodes in the dedicated build. Never treat an unversioned onDone as positive proof. Before a device experiment, verify exact runtime provenance, the configured V9 stop IDs, propagation through the execution manager and JNI, and a separate positive stop signal or pinned build identity. Require cancellation and limit controls, reference parity and independent app validation. Keep the current device gate closed and older finish observations unknown.

## Stop ID and JNI host test · 2027-01-01

The lab variant in `native-finish/bridge.py` includes the strict stop checks from probe.py and adds a per-response stop ID. Generate it against the same clean v0.21.0 checkout. Do not stack the two diffs. All affected native dependents and the Kotlin library would need rebuilding together. This experiment changes the Responses layout. Use only a dedicated unminified Session build. The stock Android artifact lacks the new interface.

```sh
cd native-finish
python3 -B bridge.py "$LITERT_LM" > /tmp/cherry-stop-v1.diff
git -C "$LITERT_LM" apply --check /tmp/cherry-stop-v1.diff
python3 -B check_bridge.py "$LITERT_LM" "$JAVA_HOME/include"
python3 -B check_file.py
```

The detector identifies the last emitted token only for a single candidate and a single-token stop. A multi-token sequence needs a different representation. A new Responses object carries that ID only after the strict loop and final budget checks pass. Both pinned managers reset the detector per decode, move the response into the callback and can replace the response on cancellation. A missing ID never becomes a positive event. Session.StreamCallback receives a dedicated JNI method onCherryStopV1(int). The separate Java receiver requires the expected ID, an exact frame, below-boundary counters, an active task and a one-shot take. It does not grant ledger access.

The patch passes git apply --check. The host test compiles the modified JNI terminal block with OpenJDK 21 headers and invokes the actual Java receiver via a shared library with -Xcheck:jni. The host substitutes a detector, response carrier, manager move, and direct Java callback for the full Kotlin runtime path. Pinned manager source was inspected and checked statically. The test matrix uses invented token IDs 91/92. They are not V9 configuration. Exactly one of 1,024 combinations met all acceptance conditions. Across 36 simulated provider and handoff cases a real host JNI callback qualified or rejected scripted local frames. Both rate jobs, two local modes, Gemma success, quota at each stage, wrong ID and legacy completion were covered. A verified response was carried to Groq without another read. No inference, Groq quota event, Android hardware timing or new token count was measured.

The standalone file inspector reads the [LiteRT-LM header](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/schema/core/litertlm_header.h#L43-L54), section references, LlmMetadata and TokenUnion fields. For string stops it can look up exact pieces in SentencePiece or a compressed Hugging Face tokenizer. A string lookup is advisory. The runtime may also tokenize a string as a sequence. The inspector uses local Web Crypto when available. An unverified digest, missing entry, unresolved string or a multi-token stop cannot establish a trusted single ID. The seven synthetic checks run the HTML script in Node with stub DOM elements. Chromium and Android rendering remain unverified.

The private 293,306,368-byte export is absent here. Collect only a matching file report, then compare the exact IDs with the engine's effective configuration. Next compile the complete runtime and Kotlin interface together, attach StopReceiver in an isolated lab, verify the model pin and compare Android callbacks under the existing controls. A stock callback or past phone log cannot qualify. No changes to the product path.

## V9 file report and stop sequences · 2027-01-02

The owner's offline inspector reported SHA-256 match against V9Decision.MODEL_SHA256, file format 1.9.0, 17 entries. The explicit entries in order were [1], [106], [50]. The other entries are the suffix `<end_of_turn>\n` with prefixes space, !, double quote, apostrophe, ), *, comma, period, colon, semicolon, empty, ?, ], and }. Here \n denotes a newline. The phone report does not identify which stop occurred in any decode.

An unresolved string in the inspector only means an exact single-piece lookup was unavailable. The pinned [engine settings](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/runtime/engine/engine_settings.cc#L424-L440) try TokenToId and then TextToTokenIds when a tokenizer is available. [Session defaults](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/runtime/engine/engine_settings.cc#L977-L987) import nonempty ID sequences if there is no explicit override. The detector deduplicates sequences. No inferred ID assignment, count of active stops, model accuracy or retraining decision follows from the 14 strings.

### Current V2 experiment

This supersedes the V1 callback described above. Generate the complete five-file diff with the bridge.py command above from clean v0.21.0. SHA-256 of the generated diff is 6cfa6b3808fb4dbff5f0dda2cb444e232677205c9dd74bc8409702bcd247dfe2. Do not stack it with an earlier patch.

The [pinned detector](https://github.com/google-ai-edge/LiteRT-LM/blob/v0.21.0/runtime/components/stop_token_detector.cc#L103-L145) processes every configured sequence for the current token. Two suffixes can end together. Its single matched length can depend on registration order. The V2 observer uses the per-sequence progress after a detector hit and passes one bounded integer array via onCherryStopV2. It contains version 2, unique sequence count, then a 0/1 full-match flag, length and exact IDs per registered sequence. Only configured stops are included. The maximum is 17 sequences of 32 tokens each, 580 integers total. The bounds apply only to this V9 fixture observer. Invalid or missing evidence withholds the proposal.

For the synthetic lab, require the pinned export, all three known singleton entries, one unambiguous matching singleton among those three, a complete V9 frame, no cancellation or timeout and sufficient budget. Unknown singletons, partial matches, multi-token hits, ambiguous suffix matches, malformed packets and legacy callbacks cannot advance a dependent step. A diagnostic candidate ID is separate from the validity of the frame and from authorization. Keep finish unknown for live use. The receiver records the runtime table so unresolved multi-token rules can be inspected before any policy change.

Run the host checks above. The V2 JNI test uses the actual pinned detector with dependency stubs and the modified JNI call against the real JVM. The response move, Kotlin callback interface, Cloud providers and fixture data use stand-ins. The three positive matrix cases exercise the reported singleton IDs with 14 invented additional sequences. They do not predict tokenization on the phone. Tests cover exact deduplication, reset, partial sequence, absent singleton, unknown ID, and simultaneous matches in both registration orders. 2,816 decisions and 120 routed fixture cases passed. No previous phone log was upgraded.

From native-finish, `python3 -B prepare_lab.py /path/to/new-directory` stages V9c offline Java sources in a fresh folder. It copies only sources and build configuration and uses a distinct package. The local-only Gradle repository under native-repo expects com.cherryai.lab:litertlm-android:0.21.0-cherry-v2 with matching native, Kotlin and transitive dependencies. This is an unpublished staging coordinate. The stock AAR lacks the new callback. The staged activity compiled against local Android and library API stubs only. No complete Android assembly, release or device pass. The V9-named remote branch returned a V7 workflow and V7c package during inspection. Leave that checkout untouched. Before a new trial verify the actual Android build input and provenance, compile the native and Kotlin layers together, verify callbacks on the device and review the packet alongside the frame and controls.
