# B2a — provider contract and Workers runtime dry-run

B1b CI run 49089478049 passed 29/29 mocked/offline tests. This slice uses current official docs checked 2026-12-13:
- Gemma 4 model page confirms AI binding streaming with env.AI.run(model,{messages,stream:true}) returning a ReadableStream, and OpenAI-compatible chat completion endpoints. https://developers.cloudflare.com/workers-ai/models/gemma-4-26b-a4b-it/
- Workers AI binding docs confirm rejectIfBusy belongs in the third argument to env.AI.run; capacity rejects with internal code 3040. https://developers.cloudflare.com/workers-ai/features/reject-if-busy/
- Workers AI errors: 3036 daily 10,000-neuron free allocation, 3040 capacity, 3007 timeout, 3008 aborted. https://developers.cloudflare.com/workers-ai/platform/errors/
- Groq API documents include_reasoning false (mutually exclusive with reasoning_format), stream_options when stream=true, and GPT-OSS reasoning_effort low/medium/high. https://console.groq.com/docs/api-reference ; https://console.groq.com/docs/model/openai/gpt-oss-120b

Changes: Groq requests explicitly suppress the reasoning field and request final streaming usage; Cloudflare calls rejectIfBusy and classify only documented internal error codes, leaving unknown errors unclassified. Added tests for exact binding call, code mapping and Groq usage terminal frame. CI now runs Wrangler v4 deploy --dry-run to bundle Worker and validate SQLite DO migration/config; it does not deploy and requires no credentials.

Remaining: real Cloudflare/Groq credentials, provider-specific live SSE frame capture (especially Gemma thinking mode and usage), actual deployed DO validation, privacy-safe Android integration, device secret storage, owner pairing UI, runtime cancellation semantics and free-plan account confirmation. rejectIfBusy may return 429/3040; only internal 3040 is classified as capacity, generic 429 stays rate_limited. No user data or real API requests in CI. No Android production source changed. No deploy, no secrets.
