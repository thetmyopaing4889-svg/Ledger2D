# B2d — isolated Cloudflare deployment, deliberately disabled

Date: 2026-12-13

## Source and deployment
- Source: `feature/cherry-ai-from-2205-20261212` at `713816fdec6a672f1c81f45577241c790d1e6f33`.
- Worker: `cherry-ai-gateway-dev` (new isolated resource; no existing Worker overwritten).
- Deployment version: `aebe26c0-1b72-48f5-a896-7372707e4269`, assigned 100% to the Worker.
- SQLite Durable Object namespace created for `CherryGatewayState`; Workers AI binding named `AI` attached.
- `workers.dev` and preview subdomains explicitly disabled. No route/public endpoint configured.
- `DEV_GATEWAY_ENABLED=false`; `FREE_ACCOUNTS_CONFIRMED=false`; observability disabled.
- No secret bindings configured. No Groq secret copied from `cherry-ai-lab`.

## Verification
- Cloudflare API read-back confirmed Worker exists, exact deployment version, both disabled flags, AI and Durable Object bindings, no secrets, and workers.dev/preview disabled.
- Other Workers were still present and unchanged: `cherry-ai-lab`, `cherry-drama-worker`, `entwined-memories`, `steep-credit-3440`.
- Prior CI run 49093936584 completed successfully on the same AI branch: isolated Android cloud probe tests, lint and assemble passed; 33/33 gateway contract tests, Wrangler dry-run and local SQLite DO smoke passed. This is CI/local-runtime evidence only, not deployed inference or physical-device acceptance.
- No Cloudflare AI or Groq inference request was made. No live user data sent.

## Billing gate
Cloudflare public pricing docs checked 2026-12-13: Workers AI Free allocation is 10,000 Neurons/day; Gemma 4 26B A4B is listed as eligible on Workers Free. On Workers Paid, usage beyond the free daily allocation is billable. The connected Cloudflare credential successfully reads account/Workers/AI model catalog, but Billing usage and subscription reads return 403 because the credential lacks the accepted `Billing Read` scope. General “Allow all tools” did not grant that API scope. Account plan and current account-wide neuron usage therefore remain unverified.

## Not accepted / next gates
- This is disabled resource provisioning only, not a live gateway, not Gate B completion, and not production integration.
- Do not enable `DEV_GATEWAY_ENABLED` or `FREE_ACCOUNTS_CONFIRMED`, add a public route, or call a model until Billing Read verifies the account plan and current usage.
- Owner admin secret and secure pairing are not configured. No secret value is stored in the repository or shown in chat.
- Before any live request, verify deployed DO transaction/persistence, actual Gemma SSE terminal/usage/cancel behavior, strict request limits, and Android physical-device pairing/stream/cancel. Groq remains optional and disabled unless separately approved and configured.
- Cherry production app, Debug/Release builds, main branch, 2205 baseline and existing Workers were not modified.
