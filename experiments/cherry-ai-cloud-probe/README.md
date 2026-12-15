# Cherry AI Cloud Probe — C2 receipt build

Isolated technical Android client only. It is not the production Ledger2D app and contains no ledger repositories, provider API key, owner admin key, or production endpoint. It accepts an HTTPS Gateway origin and one-time pairing code, stores the enrolled device credential encrypted with an Android Keystore AES-GCM key, and sends only synthetic text prompts. Groq consent is opt-in per request and off by default. Chat request scope is fixed to synthetic-development-only.

The C2 receipt panel retains the request ID, task ID, selected provider and model, provider-reported input/output token counts when supplied, and terminal status (complete, incomplete, error, canceled or unknown). It explicitly labels per-request quota charge as unavailable because the current Gateway does not return a provider-billed neuron/token charge receipt. Provider-reported token counts must not be mistaken for Cloudflare neuron usage or local quota reservations. The receipt is in-memory on the probe screen only; it is not persisted to disk or sent elsewhere.

Use synthetic prompts only. Do not enter ledger, customer, family or other private data. This probe does not contain production app integration and has no permission to read the production app database. Live tests require a separately approved owner-initiated test window; do not automatically repeat a request whose remote completion is unknown. Revoking a device is performed by the gateway owner, not by clearing the local credential alone.


## C2 receipt sidecar package

The request-receipt build uses the distinct application ID `com.myanmar.cherry.aicloudprobe.c2` so it can be installed beside the earlier `com.myanmar.cherry.aicloudprobe` debug probe. GitHub-hosted debug APKs are signed with runner-local debug certificates; do not assume a later CI APK can update an earlier installation. Keep the original probe installed and its pairing intact. The C2 sidecar requires its own owner-generated one-time pairing code and creates a separate temporary device enrollment; revoke that enrollment after testing. Do not uninstall the original probe or revoke its credential merely to install this sidecar.
