# Cherry AI implementation status

2026-12-12 — Gate A in progress. Baseline 2204 def3350963eb015f112490930ef2ff01ec46c7ae; prior plan head b0ee3a12021c35b4601f8c8c58311119ae4aaafb. No production app files modified.

## Model identity
Official model file pinned to publisher commit 28299f30ee4d43294517a4ac93abd6163412f07f. Pointer verified at https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/raw/28299f30ee4d43294517a4ac93abd6163412f07f/gemma-4-E4B-it.litertlm . Size 3659530240 bytes, SHA-256 0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0, Apache-2.0 per publisher. Exact binary has not been downloaded or verified locally.

## Compatibility experiment
Official Kotlin guide https://github.com/google-ai-edge/LiteRT-LM/blob/main/docs/api/kotlin/getting_started.md documents that Android runtime 0.18.0 carries Kotlin 2.4 metadata and requires Kotlin 2.3+; baseline 2.1.20 cannot be assumed compatible. Android guide https://developer.android.com/agents/skills/device-ai/litert/litert-lm/skill documents 0.18.0 and Android minSdk 24. Pin 0.18.0 as first candidate, not as a verified final runtime. AGP 8.13.2 / Gradle 8.13 / Kotlin 2.3.0 / JDK17 isolated build candidate (https://developer.android.com/build/releases/agp-8-13-0-release-notes). Actual dex/native and transitive dependency compatibility must be established by CI and device checks. Published POM/AAR was not directly retrieved in planning; CI resolves and records observed AAR checksum/native package. Observed checksum is not an independently authenticated vendor checksum.

Standalone experiment under experiments/cherry-ai-probe, separate application ID, no ledger, no network permission, no model in APK, no production gradle changes. New branch-scoped workflow compiles runtime API contract and inspects native packaging. This first compile-only APK is not the physical-device test APK and must not be presented as functional AI. No inference is started by the activity. Probe uses CPU/GPU API and synchronous one-turn compile contract only; streaming, cancel, function calls, verified model import, real inference and release are pending. No automatic switch of model or change to baseline tooling. If compile fails, inspect exact log and isolate fixes; production integration compatibility remains unresolved even if independent build passes.

Gate A: in progress, CI not yet verified.
Gates B–H: not started.
Next: verify exact CI run, dependency/native evidence, then implement real phone-only probe with validated model import, actual inference, measurements and cancellation; only accept gate after necessary physical evidence.
