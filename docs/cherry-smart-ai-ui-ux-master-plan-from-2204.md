# Cherry Smart AI — UI/UX Master Plan

**Consolidated candidate · 2026-12-26** — Back should return exactly once to the caller, including Home, despite repeat gestures or motion and lifecycle changes. Preserve the owner's Companion or Focus choice, shorten multiline input only on tight keyboard layouts, and reserve IME overlap once. Show activity for scoped reads without a modal. Keep confirmation before any native change. Test Burmese hanging bullets, rate columns, selectable text, the grouped drawer, and long replies on both themes. [Physical checks](CHERRY_AI_DEV_PHONE_CHECKS.md) remain open. The candidate does not certify the final UI.

**2026-12-26 · Check 62** — Trial 60 phone evidence still showed an empty band above the keyboard. Test a full-height painted host with only the remaining keyboard overlap removed at measure time. Compare compact and expanded layouts in English and Burmese. Verify the short permission heading and separate owner review timing. Preserve all existing phone confirmations. [Checks](CHERRY_AI_DEV_PHONE_CHECKS.md) remain open on a real device.

**2026-12-26 · Trial 60** — Keep both owner-selected character sizes. The chat screen owns soft-keyboard resizing while visible and applies the bottom inset once. Retain the header, anchor the composer above the keyboard, space answers and separate optional page shortcuts. A shorter profile title and grouped details precede the existing owner action. Show clearer tool errors, provider samples, an estimated Gemma Neuron count and up to ten recent temporary receipts. Check both sizes with a Myanmar keyboard, large text, long replies, navigation, a canceled preview and an actual confirmation on the [phone](CHERRY_AI_DEV_PHONE_CHECKS.md). Visual polish and physical performance review remain open.

**2026-12-21 · Preview integration** — The owner accepted [Living Cherry motion study 01](#living-cherry-motion-study-01). The native implementation is on the AI preview branch. The phone review is still open.

**Implementation update · 2026-12-21** — On `feature/cherry-ai-v53-integration-20261220` see [page entry and usage](#page-entry-and-usage), [local dates](#local-greeting-and-family-dates), the [Living Cherry implementation](#living-cherry-and-chat-implementation) and [progress](CHERRY_AI_PROGRESS.md). Earlier approval and checkpoint notes remain historical where superseded.

> **2026-12-13 cloud migration amendment (owner review):** Read [Cloud Migration Master Plan](cherry-smart-ai-cloud-migration-master-plan-from-2205.md) first. It explicitly supersedes local E4B/LiteRT inference, model management, offline AI and local-runtime gates for the proposed cloud-only product. All other approved requirements remain binding; original text below is retained for traceability, not an instruction to resume local AI. Build 2205 remains the protected baseline. No implementation/release authorized by this document revision.

- Date: 2026-12-12
- Status: Owner accepted UI/UX direction after discussion. Detailed implementation, assets, measurements, integration and physical-device acceptance pending.
- Baseline: approved provisional final build 2204, commit def3350963eb015f112490930ef2ff01ec46c7ae, Actions run 48921000190.
- Development branch: feature/cherry-ai-from-2204-20261212
- Approved backend companion document: [Backend Master Plan](cherry-smart-ai-backend-master-plan-from-2204.md), recorded in 92ab63a22c6d833a20f9b1bf8871dc70e74fa65b.
- Read both documents before edits. This UI plan records the later UI approval and supersedes the earlier backend document's UI-pending status only; it does not change any backend restrictions. Documentation-only commit, not authorization to implement or release.

## 1. Design identity: Living Cherry AI Companion
- A special personal assistant, not a generic chatbot or ordinary AI button. Premium, elegant, friendly, smart and alive, not childish, toy-like, sticker-like, flat 2D or a plain static icon.
- Character: one dominant glossy deep cherry-red fruit with a black glass/LED expressive face and a refined AI accent. One distinctly smaller natural cherry with NO face, eyes, mouth, headset or independent personality. Join them visually by natural stems and a green leaf. There is ONE character, not two AI companions, and the silhouette must unmistakably look like cherries, not an apple.
- Delicate pink cherry blossoms, petals, selective pink/red luminous highlights and a soft energy halo. High-quality rounded volume, realistic specular reflection, shading, material depth and soft shadows; avoid excessive neon, heavy frames, particles or visual clutter.
- Same character proportions, material, identity and face across floating entry and chat; adapt scale/effects to context. Existing Quick Entry uses plain cherry fruit identity and remains unchanged.
- Conversation-generated concept imagery is a direction reference only, not an exact app screenshot, approved production asset, animation or 3D model. Some generated concept versions accidentally gave the small fruit a face; the explicit one-character rule above overrides those artifacts. No source artwork binary is bundled by this commit; create/approve actual layered transparent assets later. Do not copy unrelated example home screens, fake Burmese text or future mic/web controls from the posters.

## 2. Global in-app AI entry
- Provide access from normal relevant app pages, with awareness of originating page, filters, selected date/session/customer/agent when available. Do not show over external apps or request overlay/accessibility/ADB permissions for AI.
- Use the living cherry character itself as the floating touch target, with no unnecessary circular button plate or conventional capsule. Compact, clearly distinguishable from the existing movable 48dp Quick Entry cherry. Gentle hover/float, blink, occasional small petal/leaf motion; touch feedback and optional haptics consistent with existing settings.
- Proposed initial placement: right edge, below screen midpoint, separate from Quick Entry default top-right. Exact dimensions/default offset are implementation choices pending real-screen testing, not a fixed owner-approved pixel spec. Allow move and persist an independent normalized position; respect safe drawing/IME/system gestures and accessible touch target. AI moves/hides when collision occurs; never reposition, resize, restyle or rewrite QuickEntryFab or its persisted keys just to accommodate AI.
- Never cover Save/Confirm/Cancel, critical ledger controls, existing capture bubble, bottom navigation, or interfere with scrolling/dragging/back gestures. Suppress or safely reposition during keyboard, dialogs, sensitive input, capture/review and screens where a floating control conflicts; provide a safe in-app route to AI where appropriate. No full-screen touch interception. Only avatar bounds interactive. Avoid duplicate overlays during navigation/transitions.
- Tap opens chat with captured originating context and a short premium expand/morph transition from avatar to companion panel. Drag does not trigger tap. Back returns to the original screen, selection, scroll and unsaved draft without accidentally closing/clearing existing UI. Do not launch inference merely to draw/show/tap avatar; user request triggers model loading. First-use setup may be offered if no model is installed.

## 3. Face-to-face chat
- Main experience: Face-to-Face / Companion Mode, like visually facing the animated assistant while exchanging text. A persistent, prominent 3D character stage near the top, expressive eyes/face and restrained blossom effects. Friendly natural Burmese greeting; no fake personal knowledge or fake readiness.
- Keep conversation readable, with scrolling chat area and stable input composer, send/stop controls, and appropriate header actions for history/new chat/settings. Support Burmese/English/mixed text, multiline input, keyboard safe area, streamed response text and easy copy/select. Do not insert unnecessary debug text or heavy decorative borders.
- Focus Mode: shrink the same avatar into a compact header/area to maximize reading space for long replies, tables and reports. User can collapse/expand with an obvious control and optionally drag the panel. Preserve same conversation, context, draft, scroll and task state; no restart of model or duplicate inference. Companion is default direction; exact panel heights and transition timings to be tested on both phones. Keyboard must not leave no readable conversation area; temporarily compact presentation when needed without losing chosen mode.
- Avatar visible throughout conversation when practical, not repeated large avatar images per message. Suggested actions for app information/report explanation/navigation can be lightweight optional shortcuts, not a separate smart engine. Ordinary questions remain plain conversational text.
- This is text-first, not actual video call, camera tracking or live audio. No camera/mic permissions, voice buttons that do nothing, always-on listening or automatic inference. Future voice can use same stage, actual ASR/TTS state and lip synchronization when separately implemented.

## 4. State-driven animation and rendering
- Prefer high-quality pre-rendered 3D layered/2.5D assets with lightweight Compose animation and compositing; visible depth must look genuinely premium 3D. True real-time 3D is not required and is not prohibited if later proven appropriate and approved. Do not add a large 3D/game engine by default. Use real rendered source layers for fruit, face, stem/leaf, small plain fruit, blossoms, shadow and optional aura; not flat vector approximation as final artwork.
- States: idle/unloaded (subtle float, periodic blink), press (brief squash/rebound), opening (short scale/transition), model loading (gentle glow or ring), user typing (attentive appearance, not claiming microphone listening), generating/thinking (expression and pulse), real tool work (energy ring and real task status), response streaming (subtle expression/mouth movement, not claiming speech), verified success (brief smile/blossom bloom), error/unavailable (gentle expression and actionable text), canceled/releasing (calm status, return to idle).
- Map animation and labels to actual backend events, not arbitrary timers or invented progress, emotion or tool completion. Success only after verified receipt; no fake progress percentage for indeterminate operations. Model readiness separate from avatar visibility. Provide reduced-motion/static accessible option; pause animation when offscreen, backgrounded, obscured, or power/thermal constraints require. Avoid continuous heavy blur, video/GIF loops, unnecessary allocations and competing renders. Share assets/caches with bounded memory and release appropriately.
- UI effects must never consume inference resources unnecessarily or keep E4B running. Prioritize the same model quality and app responsiveness; adapt decorative animation workload before considering other changes. Profile PSS/RSS, graphics/native allocations, frame jank, thermal and battery on 8GB and 12GB physical RAM devices. No promised performance before measurements.

## 5. Chat responses, task progress, and app integration
- Render plain conversation, compact structured cards/tables and charts when useful, using validated app tool outputs and exact values. Show source/provenance, date/session, and missing/conflicting data where relevant. Provide open-existing-page actions only for valid routes/IDs. Do not create parallel ledger/analysis/formula engines or alternative truth sources.
- Show actual task milestones (fetching relevant data, checking existing report, completion/error) rather than hidden chain-of-thought. Compact expandable details, cancel/stop, retry only when safe, partial completion and actionable error handling. Handle process death or background lifecycle without claiming finished work or duplicating writes.
- Any state change uses existing native preview and confirmation workflows, frozen scope/values and revalidation, then receipt. Do not invent a duplicate AI save/restore/delete flow or let a chat message bypass confirmation. Preserve Back behavior and unsaved drafts. No direct SQL or permissions escalation.
- Chat and page context: capture stable route and selected IDs; display compact context cue when helpful; user can change context. Distinguish current page from remembered facts or official results. Don't assume stale scope or automatically execute operations.

## 6. History, memory and settings
- Separate local chat history, new conversation, resume, review/correct/clear remembered preferences; user-controlled deletion and confirmations for destructive changes. History removal semantics must be clear. Preserve current conversation through normal navigation and model unload, independent of ledger data.
- AI settings: verified model setup (download/import, size, progress, pause/cancel/resume when supported, integrity check, errors/retry, available storage), model/runtime version/status, storage usage, opt-in AI backup/restore, memory/privacy controls and diagnostics. Hide technical diagnostics from normal conversation, provide readable explanations.
- No silent model updates, no downgrade, no paid-cloud fallback. Offline core after setup, clear indication for unavailable model/network. Browser and voice are future separate scope, not functional buttons now. No normal backup containing the multi-GB model; preserve original backup/restore. Keep settings simple and consistent with current app.

## 7. Preserve baseline app and visual consistency
- Cherry red premium 3D design, existing Myanmar font/language behavior, existing light/dark settings; good contrast, font scaling, readable text and accessible semantics. Final assets approved against real app screens, not unrelated concept poster.
- No changes to accepted 2204 Home, Research, Analysis, Better Data, rule scoring, ledger, voucher, parser, Quick Entry placement/behavior, direct import overlay/permissions, live/official results, data migration or signing except separately authorized narrowly scoped integration. Keep both debug/release package identities and update compatibility. Main and original 2204 branch untouched.
- AI absent, not set up, canceled, failed, offline or unloaded: original app remains usable, no mandatory AI dependency for existing operations.

## 8. Implementation sequence and acceptance
- Backend-first gates remain binding: verify pinned runtime/model and toolchain, isolated compatibility probe, real 8GB/12GB device inference with same E4B quality before heavy UI/integration. A minimal diagnostic test screen is acceptable as a later authorized probe, not final UI.
- After backend viability: prototype actual 3D assets and state animation; test scale/touch/collisions/light-dark on existing screens; owner review of final artwork. Integrate global entry/context and navigation, companion/focus chat, streaming/progress/cancel, native previews, history/settings and failure flows. Regression after each narrow change.
- Test cases: both cherries correctly identifiable, only main fruit expressive, glossy depth at small and large scales; no clipping of stems/petals; no duplicate avatars; move/persist/tap/drag/back; Quick Entry still works; no critical controls obscured; IME/dialog/capture handling; both chat modes preserve state; truthful backend states; animation pauses appropriately; setup and offline/cancellation/error cases; no AI loading from animation/launch; no model quality reduction.
- Compare performance against 2204 and bare E4B probe; record actual frame timing, memory, thermal, cold/warm latency, battery, process isolation and recovery. No invented pass thresholds; agree numeric gates after device probe. Full existing CI/regression + device checks on test data for debug/release, data retention, permissions, history, backup and all completed flows. Any critical failure blocks release; stop/discuss risky changes.
- This document and backend master plan together define the agreed direction. Exact production assets, dimensions, runtime compatibility, phone performance, Burmese quality, implementation and regression tests remain unverified. No code or assets are changed in this documentation commit. Future voice/web and any scope changes require separate approval.


## Binding Build 2205 continuation amendment — 2026-12-12
The owner approved the Kotlin upgrade, isolated QA2 capture/permission tests and signed Build 2205 update on device, and authorized continuation after reviewing the three AI plans. The earlier 2204 references remain historical baseline evidence. Active AI development baseline is exact accepted Build 2205 commit 4d17d85097f3f14f0f2f368e1b1e9076797b3255, CI run 48998151373, checkpoint upgrade/cherry-kotlin-2205-accepted-20261212. Active branch: feature/cherry-ai-from-2205-20261212. Preserve main, original 2204, old AI branch and accepted 2205 checkpoint; no force-push or merge to main. Kotlin/Compose 2.3.21, AGP 8.13.2, Gradle 8.13, KSP 2.3.15; JVM 17 and SDK 26/35/35 unchanged. U0/U1/U2 CI passed; QA2 CI 48988348204 and owner-reported device tests passed; Build 2205 signed update owner-reported success. No independent per-device metrics or full live-session evidence inferred. Residual preexisting libadb TLS trust-all risk is open; AI must never acquire or use ADB/accessibility permissions or tools. Debug signing continuity is not assumed. Preserve 2204 and 2205 regression/rollback evidence; forward-version signed recovery only with authorization. All previous model, quality, privacy, UI, tool confirmation and scope requirements remain binding. No downgrade or replacement. Gate A standalone run 48952268516 failed before Gradle at missing sdkmanager; not an AI compatibility verdict. Next: fix standalone CI environment, then U4 same-APK compile/package test on 2205 using pinned LiteRT-LM 0.18.0; compare resolved dependencies, manifest, native ABI/16KB alignment, Room schema, original tests/lint and debug/release builds. Use temporary CI workspace overlays; no production model or startup loading, no signed artifact or distribution. Compile/package success alone is not inference/device acceptance. Physical startup and Gate B same-model phone tests follow; C–H remain blocked until prerequisites pass. If incompatible, stop and report rather than changing toolchain/SDK/model silently.

## Binding experience refinement — 2026-12-15

Owner approved the behavioral/experience additions from the supplied Living Avatar / Family System Instruction plan, as discussed, not its technical recommendations. Governing [Cloud Master Plan §11](cherry-smart-ai-cloud-migration-master-plan-from-2205.md#11-binding-owner-experience-refinement--family-persona-and-living-entrance-2026-12-15) records the full design. Keep §§1–8 and cloud amendment, both existing modes, one expressive fruit and smaller faceless fruit, separate movable avatar, original Quick Entry and state preservation.

- Family-oriented Cherry persona and short local time/event greeting; private profile details remain local, editable and subject to Gate E privacy/consent. No personal values in repository; no model request merely to enter chat.
- Add restrained five-stage entrance (expand, particle convergence, central presence, travel/dock, chat reveal), reversible exit, tap-to-skip and reduced-motion; target 1.2–1.5 seconds subject to physical testing, not fixed implementation or guaranteed timing. Dock into the chosen mode, retaining prominent Companion and compact Focus. Preserve existing truthful states; audio states deferred until actual voice support.
- Clean dark minimalist chat direction with existing light/dark compatibility, legible Burmese, copy, history, new chat and composer; no inert voice/camera/web controls. No change to approved routing/provider policies or technology selection.
- F/G implementation and owner/device review remain pending; future local event voice clips and optional spoken replies belong to separately approved future Gate I. No runtime changes, asset creation, permissions, tests or deployment authorized by this documentation.

## Left drawer and AI usage display — approved 2026-12-15

- Follow [Cloud Master Plan §11.4](cherry-smart-ai-cloud-migration-master-plan-from-2205.md#114-approved-left-chat-drawer-and-ai-usage-display--2026-12-15). Shared left chat drawer with new chat, history and bottom Settings; preserve task, conversation, draft, both modes and origin. Settings includes Model, Family Profile, Memory, Appearance, Usage, Privacy, separate AI Backup/Restore and About. Future voice deferred.
- Show separate Cloudflare/Gemma and Groq/GPT-OSS usage windows, remaining/limit where verified, reset/time-window, updated time and real availability; distinguish provider observations from conservative local counters and estimated/stale/unknown data. No misleading combined quota, new model call, polling, changed limits or paid fallback. Later Gate G implementation/owner review; no product change.

## Owner-approved enrollment experience refinement — 2026-12-15

Owner explicitly agreed that ordinary Cherry AI use must not require opening the Owner Console, repeatedly creating pairing codes, or entering an administrator secret. Preserve authenticated per-installation credentials, revocation, free-only quota controls and provider-side secrets. First-time production enrollment and exceptional re-enrollment should be accessible from AI Settings through a secure, owner-authorized, low-friction flow; the specific authorization/bootstrap mechanism remains subject to design and security review. No anonymous public gateway, hardcoded shared credential, provider key or admin secret embedded in the APK, and no automatic enrollment that bypasses owner authorization.

After successful enrollment, use Android Keystore-backed app-private credential storage and automatic authenticated connection for explicit user requests; normal reopening, restart, provider switch and compatible signed update should not require re-pairing. New installation, lost/cleared or invalid credential, revoked device or changed endpoint trust require explicit recovery/re-enrollment. No credential in portable backup, no inference merely for opening chat, no background polling added. Owner Console remains a separate emergency/admin and diagnostics surface, not a daily user dependency. Validate normal and exceptional paths at the relevant integration/security/UI/release gates; this is design approval, not implementation or a measured production guarantee.

Resume the existing C2/D2a work, reusing the existing Knowledge Library, Core Instructions v1 and three skills. The owner's agreement here concerns the enrollment experience; do not infer a separate C2 residual-risk acceptance, unidentified-device revocation, or local-source distribution authorization from that agreement. Retain both existing test enrollments pending disposition; no runtime, secret, quota, device, original app, Build 2205, main or deployment change.

## D2a isolated Android fixture implementation and owner UI checkpoint — 2026-12-15

Owner explicitly requested to continue backend work and said there are additional points to discuss when UI work is reached. Stop before beginning any new F/G visual or UI implementation; ask the owner for those points and reconcile with the existing UI/UX plan before proceeding. This does not reopen approved UI decisions or require any immediate UI discussion.

Commit 0fafd13a9570da74e6c88919a34a182283ec3a29 creates a standalone Android library experiment with synthetic assets only, pinned AGP 8.13.2/Kotlin 2.3.21/JVM 17, fixed asset paths, separate expected manifest SHA-256, identity/revision checks, bounded streams and entry hash validation. Fifteen unit tests are authored; the dedicated workflow also checks lint, AAR assembly, exact asset bytes and absence of manifest permissions. CI run 49511374713 job 152426699421 was in progress at last read; no pass, packaging or device-test claim yet. The expected identity is a synthetic test constant, not installed APK attestation. AssetManager adapter is not yet device tested. No production dependency, real source distribution, signing, APK release, model/network calls, user data, original app, main or gateway change. Check CI evidence before any next implementation; all existing D2a runtime/egress and subsequent gate restrictions remain in force.

## Living Cherry and chat implementation

### Design and runtime · 2026-12-21

The [original artwork study](../tools/cherry-companion/living-cherry-study.png) and its five WebPs totaling 113,096 bytes describe Preview 54. Use that revision when running its original renderer. The current [Blender and animation sources](../tools/cherry-companion/living/README.md) document the approved ceramic character and its standalone review.

- The static Home, page and settings icon is a 160 × 160 transparent WebP. Chat acquires five separate layers off the UI thread. The opening overlay and header share one set for the lifetime of the chat stage. The compact header retains the expressions when typing. The standalone studio background, video, JS and scripted playback stay outside Android.
- Entry travels from the measured icon center to the actual chat slot in 345 ms at normal speed. Diameter changes directly between endpoints, including the smaller Focus target. Back travels in reverse in 205 ms. Respect system duration settings and skip the transition under reduced motion.
- Animate the face, fruit, leaf, bloom and entrance in Compose. No Rive asset was supplied. This implementation adds no animation runtime or network round trips. Typing uses the text field. Speech and microphone access remain outside this phase.
- The Home target and chat use one visual identity. The companion scales down for Focus Mode, the keyboard, short windows and large font settings. Device theme follows Android within the Cherry route. Respect reduced motion, window focus, lifecycle, battery saver and thermal limits.
- Glass styling uses gradients and an optional hardware shader on the active status outline on API 33+. Preserve the status text without shader support. No live backdrop blur or refraction. Send/stop uses the existing client and cancellation path. Show text events as received.
- Expandable agent and commission cards show phone values from a reviewed read after successful completion and archiving. Keep them ephemeral for the current turn. Distinguish missing data, no records and zero. Keep app-owned draft, validation and confirmation controls. Haptics are optional device feedback for entry and a freshly verified ledger entry.

### Physical acceptance still open

1. Check Home tap versus drag, alignment, skip, Back and return. Look for a clipped leaf at maximum thinking tilt, a flash during image loading, duplicate images and a jump when the keyboard opens. Verify all expressions during real work including cancellation, error and successful archive. Check no duplicate requests on toggling focus or opening the drawer.
2. Check Burmese line breaks, keyboard, landscape, large font, TalkBack, light and dark system themes, and contrast of system bars. Check that send and stop remain reachable. Confirm reduced motion, power saver, background and haptic preferences.
3. On older supported Android and Android 13+ compare status borders, readability and interaction with a long answer. Measure jank, memory, battery and heat on the target 8 GB and 12 GB devices. No refresh-rate target is certified.
4. On synthetic records compare the two native card views to the app for a date range and a single session. Include zero, pending draws, missing payout, conflicting commissions and an empty day. Confirm a canceled request, failed save, new chat or switch of archive leaves no stale card.
5. See the [page, usage and calendar changes](#page-entry-and-usage) and the corresponding pending phone checks below.

## Page entry and usage

### Scope and entry points · 2026-12-21

The preview uses a fixed 48 dp slot beside Back on selected pages and keeps the movable Home character. The action is absent outside the preview. The slot avoids the right-hand Quick Entry dock and does not overlay list or form content. Check long title wrapping, back gestures, tap targets, and keyboard behavior on a phone.

| Origin | Explicit selection |
| --- | --- |
| Agent dashboard, customer dashboard, agent list | Page label only |
| Today’s ledger | Date and draw |
| Agent profile, customer list | Agent ID |
| Customer profile | Current agent and customer IDs |
| Agent statement | One or all agents, period, one or both draws |
| Agent digit totals, closed numbers and limits | One or all agents, date and draw |
| Customer statement and quick review | Agent, one or all customers, period and displayed draws |
| Entered lists, digits, commission | Agent, one or all customers, date and draw |

A screenshot, contact data, form draft, amount or arbitrary route label is never part of the automatic page cue. The selection contains only an approved label and the listed fields. Tapping the cue shows the exact selection. Including it in a question is opt-in and affects that send only. It then follows the question into normal local history and conversation context. Do not infer that a new owner relationship rewrites historical entries. Confirm the exact scope again at native review.

### Settings and provider observations

Access usage through the drawer or Settings. Compare Cloudflare/Gemma and Groq/GPT-OSS separately. A token receipt for an attempt is evidence of that attempt only. The UI shows the latest question while this screen remains open, including partial status, source, local timestamp and a retry time only if supplied. Daily neurons, token and request windows, enforced server ceilings, current availability, quota balances and resets are unavailable in the existing stream. Recheck against live receipts during the authorized phone pass. Preserve temporary Diagnostics through acceptance.

### Local greeting and family dates

Settings supports a month and day for each of three annual occasions. Reminders default off. Stored dates are separate from chat memory and ledger data. If enabled, an empty chat shows one local greeting with the nearest event within three days. Ties share the same greeting. Never infer who is speaking. After the last date is removed the date file is deleted. This is a limited local preference, independent of any future family directory or portable backup.

### Phone checks for this continuation

1. Use a synthetic pair, open each listed page and compare the cue to the shown selection. Try all, missing, date range, morning, evening and both. Confirm no prompt attachment on open. Check Back and verify the exact original selection. Repeat with the keyboard, a narrow screen, larger font and Quick Entry moved.
2. Opt in for a question, verify the included text and the independent read review. Change membership before sending and confirm the question stays local. Test stop and retry, switch chats, sign out, and open Settings with a draft. Confirm none cause duplicate sends or a stale attachment.
3. Review model preference without bypassing router policy. Check a fallback limit, a provider with no receipt, zero valid output and repeated tool turns. Verify that cache is included in input and unknown windows have no invented values.
4. Use synthetic occasions only. Review Burmese and Western digits, leap years, three-day boundary, opt-out, clear, restart, unreadable storage and Keystore availability. Confirm no new message is persisted or sent on entry.
5. Keep Smart Import and the eight route acceptance cases in the full phone pass. Review AI-only backup, consent and local memory protection separately before introducing private records.

## Living Cherry motion study 01

The owner found the installed character too cartoon-like and the oversize Home zoom distracting. Preserve the warm red ceramic pair, a single curved black display, slender light eyes, champagne metal bridge, leaf and one blossom. Draw attention through gaze and response timing. Follow the [rebuild instructions](../tools/cherry-companion/living/README.md) to compare the interactive study against Preview 54. The desk is a lighting demonstration. Keep the existing conversation and composer layout.

- Five cropped Blender layers plus a separate small Home asset. The scripted demo shows idle, typing, thinking, response, completion and a greeting on touch. It uses no ledger or model data.
- Native drawing follows the existing request state. Keep Home compact and transition directly into the final chat position. Preserve scroll, draft and page context. Pause offscreen, respect motion settings and keep success tied to the real receipt.
- Provisional targets are below 5 MB incremental APK size and 15 MB incremental resident memory for the character. Test lower idle cadence and smooth active motion on device. Compare with Preview 54 using the same device and scenario. Record peak and retained memory, missed frames, battery, heat and ledger responsiveness. The layer arithmetic in the [progress log](CHERRY_AI_PROGRESS.md) only estimates decoded pixels.
- No change to v55, Smart Import, phone acceptance requirements or the protection of 2205.
