# C1e — Direct role routing prototype

This is an offline-only prototype for the owner-approved Master Plan §9.31.

## Route contract

| Intent | Proposed lane | Model calls | Result handling |
|---|---|---:|---|
| Chat, Q&A, advice, discussion, explanation, general reasoning | Gemma / Cloudflare | 1 | Normal conversational answer |
| Explicit work request + server-validated data evidence | GPT-OSS / Groq | 1 | Direct structured result; no Gemma rewrite |
| Same task with an explicit request for explanation | GPT-OSS / Groq, then optional Gemma | 1–2 | Gemma explanation only if useful and quota-feasible |
| Existing deterministic action with registered native handler | Native | 0 | Native result |
| Ambiguous intent, how-to question, no evidence, malformed/untrusted metadata | Gemma or clarification | 1 | Never silently start a background task |

The route preference is advisory. It does not prove provider availability, dispatch a request, reserve quota, execute a native handler, or grant tool permission. `SecurityGate.begin` remains the future atomic admission authority.

## Trust boundary

- `createValidatedTaskEvidence` is for trusted server code only, after validating the actual task payload and explicit user request.
- `createRegisteredNativeAction` is for trusted server code only, after resolving a handler ID against the actual server-side registry.
- In-memory WeakSet brands cannot be forged by deserializing client JSON.
- The module accepts no caller-selected provider/model. No app-specific records, Cherry feature tools, DB access, or writes are included.

## Validation

The C1e test suite is run by the existing branch-only contract workflow:

```sh
node --test experiments/cherry-cloud-gateway/c1e/*.test.mjs
```

Full workflow: [CI #49279003832](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/49279003832) — 201/201 Node tests, Wrangler dry-runs, local SQLite DO smoke and isolated Android cloud-probe checks passed.

## Not yet implemented

No integration into the default Worker, provider preference admission, reciprocal Groq → Gemma fallback, task ledger persistence, actual native tools, live inference, deployment, or Android app integration. Those are separate reviewed steps.
