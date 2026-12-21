# Cherry AI Smart Import — source audit and first increment

**Resumed · 2026-12-21** — The owner resumed Smart Import after the v54 foundation review. Start with [guided paging](#guided-paging-and-result-selection) and the [progress log](CHERRY_AI_PROGRESS.md). Sections A through C document the earlier audit.

17 Dec 2026 · §19.6, §19.7 · [feature snapshot 14afbf5](https://github.com/thetmyopaing4889-svg/Ledger2D/tree/14afbf511f2e6aec9e8b0410aa78eabbab93660f). The branch was 525 commits ahead of the protected Build 2205 and zero behind. This is a source and package assessment. No real messages, live permission, device capture or production writes were used.

## A. What the current app actually does

Paths below use the 14afbf5 snapshot. Capture files live under `app/src/debug/java/com/myanmar/cherrydirectcapture`. Release selectively shares this directory and corresponding tests (app/build.gradle.kts 101–104). The app files are under `app/src/main/java/com/myanmar/ledger2d`.

1. **Verified entry boundary.** LedgerNav → QuickEntryScreen → Screens.kt 1266 and 1422 → DirectPremiumInputBox.kt 146 → CherryImportAction.kt 77–143, 159–175. Only a new Quick Entry on a permitted package reaches this branch. On a fresh source tap the foreground UI rechecks current accessibility state, availability and installation. Re-entry passes null to resume instead of launching a new source.
2. **Verified permission and session.** ImportPermissionPolicy and DirectImportPlatform distinguish connecting, ready, disabled, and unknown. A special permission is not readiness. Recovery is a distinct foreground confirmation. Setup is separate from source choice. SmartSetupService's package check does not enable Quick Entry. Screens.kt 1472–1490 persists a capture token before startSource. A new token can clear the old capture scratch store. Never create one to probe support.
3. **Verified capture lifecycle.** CaptureService 47–53, 82–118, 223–225, 309, 336–451, 620–651. Session needs a pending form, connected service, unlocked screen and supported app. The explicit overlay action checks the active root and rechecks window/package before persistence. Accessibility events do not collect chat text automatically. Screen off, task removal, unbind and destruction stop the session. An interruption alone does not mean disconnect. Stop returns the stopped batch ID to BatchActivity.
4. **Verified local storage.** CaptureStore 34–135 snapshots one source per batch, records capture IDs in order and distinguishes active/stopped state. The capture path checks up to 30 snapshots, 250,000 payload characters and 2,000,000 diagnostic characters. Stored review choices survive edits. Calling review() can derive and persist a missing review. Legacy transfer APIs are not the Quick Entry path. The explicit evidence export in BatchActivity 393–428 can include private material and must never become model context or automatic diagnostics.
5. **Verified review boundary.** BatchActivity 62–85, 277–383, 448–552 resumes only the current batch, allows inclusion edits and acknowledgements, and rereads its snapshot. Its submit action saves a suggested title if needed, calls DirectEntryJournal.acceptSourceReview, then clears the capture store. Any comparison with raw input must therefore precede journal acceptance. Cancel clears capture state and preserves the form. A manual chat label alone cannot establish identity.
6. **Verified handoff and receipts.** DirectEntryJournal 39–117 requires a pending token and bounded, distinct drafts. Included locked media and unsupported content are rejected. Screens.kt 1517–1553 requires local agent/customer selection, combines reviewed rows with outstanding drafts and warns on mismatched scope. Screens.kt 1460–1515, 1621–1622 and LedgerViewModel 385–392 call DirectEntryBatchWriter. It checks the native parser, limits, closed days/digits, session and totals. Confirmation freezes a save token, serializes writes and uses Room receipt recovery. A prior receipt returns the original IDs. An unknown result retains the retry token. A capture token, a reviewed batch and a successful ledger receipt are different facts.

## Source-specific evidence

| Check | Viber | Messenger |
|---|---|---|
| Selected package | com.viber.voip | com.facebook.orca |
| Identity | ViberStructure 34–62 requires a single toolbar title to suggest a name. Missing title may still allow manual capture. ViberReview 19–29 distinguishes absent and conflicting titles. | MessengerStructure 79–153 requires one scoped header and composer, a valid pane and a consistent title across the batch. |
| Message candidates | textMessageView and row structure. Filter known UI, nonnumbers, non-entry formats and media. | Scoped sender/body wrappers inside the conversation pane. Ordinary nonnumeric messages can remain candidates. |
| Links and media | Structural media, same-subtree attachments and DirectEntryTextPolicy. Locked exclusions stay out. | MessengerContentPolicy plus structural and wrapper checks before candidate creation. A filtered item may be absent from the review. |
| Timing | Row-local timestamp when unambiguous. Missing time is unknown. | Sender/body, optional time hint and identity evidence. Neither capture time nor a time hint proves a ledger date. |
| Overlap | ViberStructure 92–152 and ViberReview 31–139 use ordered structural evidence, optional device metadata and reversible single-row uncertainty. | MessengerStructure 156–350 uses compatible anchors and timeline placement. A single uncertain overlap can be held aside. |
| Duplicate text | Preserve separate occurrences. Check source coordinates and hidden overlap evidence. | Preserve different source rows even for identical sender and body. Repeat and unlinked flags require review. |
| Review and handoff | Operator checks unrecognized, repeat, alias and overlap indicators. Explicit acknowledge before journal. | Manual acknowledgment of repeat, unlinked and unresolved possible overlaps. Same journal and native save path. |

**Partial and unknown.** Equal display names, missing stable chat identifiers, missing dates, clipped messages and partial viewport history prevent a universal correctness guarantee. A valid title or matching window is insufficient for automatic selection. Test fixtures establish behavior on those inputs only. The Preview 22 checks artifact contains 132 tests across 28 capture, import, direct entry and Quick Entry suites selected by name. Real service readiness, capture completeness, source app versions and owner acceptance remain unverified.

## Package decision

Both inspected Preview 20 and 22 artifacts include CaptureService, BatchActivity and SmartSetupService. The Preview 22 package is com.myanmar.ledger2d.cherryailite. The service declaration protects accessibility binding and both sources appear in the XML. ImportPermissionPolicy.kt 25–32 permits directimportpreview and messengerevidence in debug, and the exact personal release ID outside debug. **Keep the AI Preview outside the manual allowlist.** Service presence is not authorization. Test this exclusion explicitly. No new permission, setup, background operation, launch or service changes in this increment. A later, separately reviewed foreground AI entry must bind owner-selected source, chat identity and message boundary before gathering evidence. Do not infer those from a title or from old chat text.

## B. Implementation checkpoint before code

- First add a local read-only check between a stopped, reviewed capture batch and any journal handoff. Bind the current form token, batch, package, observed title, agent, customer, date, session, window and ordered capture IDs. Reject stale, cancelled, ambiguous, incomplete and conflicting evidence. Keep manual edits and uncertainty in the existing manual workflow. Reuse source review engines and native Quick Entry preview. Return a local review result only. No new writer, cloud tool, chat upload or change to manual selection.
- Exercise disposable source snapshots, duplicated independent rows, overlap, edited or stale state, cancellation, window and scope changes, mixed source and malformed input. Test that read-only checks leave the journal, scratch store and Room unchanged. Exercise the pre-existing explicit handoff and same-token receipt recovery separately with disposable data.
- Follow-up needs an owner-visible task with explicit target and boundary, per-step foreground/permission checks, progress and stop, immutable source comparison, local confirmation and durable recovery. Keep source evidence on device and expose only bounded status counts. Do not claim unattended Smart Import or phone acceptance from these checks.
- Roll back the additive verifier and tests independently. Keep the manual path, data, permissions, signing, release and Dev untouched. Run isolated full-app CI and inspect checks, APK and signing. Preserve the combined §19 acceptance schedule.

## C1. Local review verifier — Preview 23

Plan a63315bc56f86af1c647ef519e5ae1ab1ee0a123. Implementation [9dd804c](https://github.com/thetmyopaing4889-svg/Ledger2D/commit/9dd804cd2d7cab0aff000c2be9cf6a1387df541d). Debug-only SmartImportReview checks an existing stopped batch against a local target and pending form before and after native preview. CaptureStore exposes a read-only persisted review accessor and DeviceOverlapEvidence shares the window reader. No saving or automatic selection is available through this verifier. Its only caller so far is the test suite. No phone UI, model tool, session launcher, navigation or permission policy changed.

The caller must independently establish the intended conversation and capture boundary. In these fixtures the caller supplies the identity state, expected capture IDs and draw. The verifier rejects unknown/ambiguous states, manual-only title recovery, conflicting observed titles, stale scope, changed window, flagged truncation, missing or edited review, uncertain candidates and failed native validation. It does **not** identify two real same-name conversations, infer a message's actual day/session from the phone clock, prove complete capture, or authorize a ledger handoff. The result is a local count/total requiring review. Never send these totals, the raw snapshots or journal to a provider automatically.

[Preview 23](https://github.com/thetmyopaing4889-svg/Ledger2D/actions/runs/50066918532) passed 376 Gateway tests and a Worker dry run. Full-app Android passed 1,442 tests, zero failures/errors/skips. Checks artifact 17123222100 retained all 1,435 Preview 22 test names, plus the package test and six SmartImportReview cases. The in-memory Room case explicitly simulates manual confirmation and verifies a repeated save token returns the same two IDs. Lint counts stayed at 121 warnings and 19 hints. No physical capture, real customer data, model request, deployment or owner acceptance.

APK artifact 17123097395 matched the CI SHA-256 `3a52532a6441280984d1f72ac460c2e919ff01961b6ecec404b15f40a9246b17`. Package com.myanmar.ledger2d.cherryailite, versionCode 23. The merged manifests differ only at the version code byte from Preview 22. The compiled direct capture XML is identical. CI signature check passed but signing certificate SHA-256 starts 8e132d0b, different from 22 and 20. Preserve installed data. Do not uninstall or attempt an in-place update based on this artifact.

### Next increment

Build the foreground owner selection and cancellable task lifecycle in isolation, using a fake source before any live service connection. Bind the owner-selected target and message boundary before gathering evidence, derive identity state from explicit evidence and reject ambiguous names. Invalidate stale results on lock, cancellation, changed permissions, service loss, changed scope and interrupted return. Keep the manual path separate and do not use an app-wide allowlist change. Native source comparison, final confirmation and recoverable save still require integration and real phone acceptance per §19.

## Foreground owner review · 2026-12-21 · v55

Use the isolated Cherry AI preview with an empty or synthetic database and dummy chats. Keep existing installations and data intact. The local flow is available from the Cherry AI menu. A matching v55 Dev Gateway will be required for chat-driven preparation. Neither the existing manual route allowlist nor the original ledger calculations have changed.

The new comparison operates on the existing review rows. The earlier debug verifier is a stricter experiment for batches with independent evidence of identity and boundaries. Its assumptions cannot establish a complete session from visible messages. The foreground path requires the owner to check the actual person and confirm the selected rows. It never submits an unreviewed batch through that experiment.

### Phone acceptance matrix

Record app versions, phone model, Android version, language, timezone, expected and actual counts, pass or failure and retest. Use dummy data only. Never attach personal chat dumps, credentials or a live ledger.

| Check | Action with synthetic data | Required observation |
| --- | --- | --- |
| Missing details | Ask in Burmese for a Viber import with no other fields. Supply only some answers. | Ask for the remaining fields together. No capture or ledger action. Verify with both providers when enabled. |
| Identity | Create duplicate names, use a different chat title, and move a customer to another agent. | No guessing. Mismatched current agent or closed date blocks the request. The owner verifies name and ID at launch. |
| Existing entries | Save one exact text in the chosen draw, one under a different owner and one in the other session. | Only one counted. The scoped read returns no saved message bodies. An existing unfinished draft stays available. |
| Search | Open Viber and Messenger separately. Tap Search, then the overlay search button. Repeat on a nonempty field, composer, unrelated app and unsupported UI. | Only an empty focused native search field with recognized ID and hint may be filled. Choose the chat manually. No message is sent. Use manual search if unavailable. |
| Identity during capture | Try a missing title, a different title and another window. Repeat with two same-name contacts. | Missing or different title blocks capture. A changed window after the first successful capture ends the task. The owner must check same-name contacts. |
| Session edge | Use 2026-01-01 as a synthetic weekday with no closure. Compare 00:00, 11:59:59, 12:00, 16:29 and 16:30. Hide the header and then the timestamp. | Morning ends before noon. Evening starts at noon and ends before 16:30. Inspect early submissions manually. Missing evidence remains uncertain unless another known field rules the row out. |
| Repetition | Show two separate identical messages, one saved occurrence, one overlapping viewport, a media item and an edited row. | Both independent messages remain reviewable. Apply suggestions explicitly and restore the repeat. Native structural media locks remain. Uncertain or edited data requires review. |
| Interruptions | Cancel, lock, disconnect, wait 15 minutes, restart the process or change the local draw before handoff. | Stale pre-review evidence cannot authorize handoff. Cancel the interrupted capture and start fresh. An already confirmed review follows journal recovery. |
| Final review | Check the original chat, confirm source, inspect native preview, try a parser error, a closed digit and an over-limit amount. Cancel and retry with valid input. | No ledger changes before native save confirmation. Verify the receipt and re-open the recorded draw. Confirm no duplicate on interrupted return. |
| Manual regression | Run the pre-existing manual process in its supported variant. | Normal capture, cancellation, review and validation still operate independently. |

Session times are an initial interpretation of the app cutoffs. An explicit time on the wrong side of a cutoff can flag a row even without a date. The known date formats are ISO, day.month.year, Today and Yesterday in English or Burmese. Relative days use the capture timestamp in the device timezone. Only recognized source metadata is used. Message text containing a date is insufficient. No automatic result selection, scrolling, boundary completeness or device reliability is asserted.

## Guided paging and result selection

The following steps extend the v55 foreground review. They supersede the manual-only search and scroll instructions in the earlier matrix. A supported phone screen is still required. The result-list IDs, accessibility tree shape, date headers, timestamp IDs and supported directional actions remain hypotheses until checked on each device. The synthetic cases exercise these contracts. A successful unit test cannot demonstrate live support.

### ဖုန်းမှာ စမ်းရန်

1. စမ်းသပ် App ထဲမှာ ဒိုင် A နဲ့ ထိုးသား B ဖန်တီးပါ။ Chat အမည်ကို B နဲ့ မတူတဲ့အမည် သုံးပါ။ စမ်းသပ်ဖို့ သီးသန့် Chat နဲ့ စာရင်းအတုတွေကိုပဲ သုံးပါ။
2. Cherry AI မီနူးထဲက Smart Import ကိုဖွင့်ပါ။ ဒိုင်၊ ထိုးသား၊ ရက်၊ အကြိမ်၊ App နဲ့ Chat အမည်ကို ဖြည့်ပါ။ စာရင်းအလွတ်မှာ သွင်းပြီးသား သုညစောင် ပြရပါမယ်။
3. ရွေးထားတဲ့ App ထဲက Search အကွက်ကို နှိပ်ပြီး **ရှာ** ကိုနှိပ်ပါ။ ရလဒ်မှန်ရင် **ဖွင့်** ကိုနှိပ်ပါ။ နာမည်တူရင် ဒါမှမဟုတ် အကွက်ကို မခွဲနိုင်ရင် ကိုယ်တိုင်ရွေးပါ။
4. Chat ပိုင်ရှင်ကို စစ်ပြီး နောက်ဆုံးစာဘက်မှာ **ပွဲစစ်** ကိုနှိပ်ပါ။ တစ်ချက်နှိပ်တိုင်း မြင်ရတဲ့ စာမျက်နှာတစ်ခုကို စစ်ပြီး အများဆုံးတစ်မျက်နှာ ရွှေ့ပေးပါတယ်။ မရွှေ့နိုင်ရင် ကိုယ်တိုင်ရွှေ့ပါ။ အချိန်မပေါ်ရင် စာကိုစစ်ပြီး 🍒 နဲ့ ကိုယ်တိုင်ဖမ်းပါ။
5. **Stop** နှိပ်ပါ။ Preview မှာ အမှန်ခြစ်ဖြုတ်ထားတဲ့ စာတွေကိုပါ ကြည့်ပြီး စစ်ပါ။ ပထမတစ်ခေါက် ပယ်ဖျက်ပါ။ စာရင်းမဝင်ရပါဘူး။ ဒုတိယတစ်ခေါက် စမ်းသပ်စာတစ်စောင်သာ အတည်ပြုပြီး ထပ်ဖမ်းကြည့်ပါ။ စာတူတစ်စောင် ထပ်ပို့ပြီး နှစ်စောင်စလုံး ပြန်ကြည့်နိုင်ကြောင်း စစ်ပါ။

### What the controls do

- **Open** checks a focused native search field, exact query and exact title. A supported single-row chat list and a single direct clickable result are required. No selection by screen position. Opening a chat may mark messages read. Use an authorized dummy chat. Opening a result never triggers capture.
- **Session check** samples the current foreground screen once. Start at the latest message. If the whole page is earlier than the target it moves toward newer messages. Otherwise it looks toward older messages. A step requests at most one supported vertical scroll on the verified message list. A page wholly outside the requested session is not saved by this control. A boundary page can be stored locally with out-of-session rows initially unchecked. These remain reviewable. Previously edited choices take precedence.
- Each step checks source package, current window, title, current task, permissions and timing evidence. A repeated or out-of-order page pauses guided capture. A minute containing many messages can appear unchanged. Inspect the overlap and use manual capture as necessary. The guided limit is 30 accepted steps per task in addition to existing capture limits. No background polling or automatic rearming.
- A boundary is evidence of the visible time range only. A partial scroll, skipped page or equal display name can defeat coverage. Always verify the person and the full interval manually. Do not treat the page count as a message count or a guarantee of completeness.
- With each app record whether the search field was filled, the unique result opened, the title matched, timestamps were readable, the correct list moved, preview was accurate and the native receipt matched. Include the first failing step and a redacted description. Avoid personal chat text.
