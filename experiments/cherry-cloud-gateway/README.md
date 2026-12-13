# Cherry Cloud Gateway B0 — isolated protocol foundation
Owner authorized implementation after cloud amendment 1acb29330fee6ba6b565231a2af8d3f9a3080225. Start with a dependency-free JS protocol contract, pinned model payloads, strict synthetic SSE normalization and safe failover eligibility. This is not a deployed gateway or an Android integration; no secrets or live API calls are needed. It cannot execute tools, and no HTTP handler exists. Only text history accepted. Hard byte/token ceilings are initial synthetic-test limits, not production quality policy. Legacy CF response terminal status deliberately stays incomplete until provider behavior is verified. Complex mode only accepts structured explicit text deltas, not ambiguous legacy reasoning. The next slice must implement authenticated enrollment, atomic quota reservation and safe dispatch/cancel before a network endpoint can be enabled; actual provider schemas, usage/terminal behavior and account free settings must be verified. No claim that Gate A/B passed. Existing Lab Worker and app are untouched.
Run: node --test experiments/cherry-cloud-gateway/protocol.test.mjs
Provider references:
https://developers.cloudflare.com/workers-ai/models/gemma-4-26b-a4b-it/
https://console.groq.com/docs/model/openai/gpt-oss-120b
https://console.groq.com/docs/tool-use/local-tool-calling
https://developers.cloudflare.com/durable-objects/platform/pricing/
https://developers.cloudflare.com/workers-ai/platform/errors/
https://console.groq.com/docs/rate-limits
