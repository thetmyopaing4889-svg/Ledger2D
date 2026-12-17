package com.myanmar.cherrydirectcapture

import android.content.Context
import com.myanmar.ledger2d.core.repository.DirectEntryBatchWriter
import com.myanmar.ledger2d.core.repository.DirectEntryDraft
import com.myanmar.ledger2d.core.repository.DirectEntryScope
import com.myanmar.ledger2d.feature.main.DirectEntryJournal
import com.myanmar.ledger2d.feature.main.DirectEntryTextPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Debug-only local comparison, after source review and before the manual journal handoff.
 * No opener, capture, mutation, permission request, provider payload or automatic retry.
 * A review result is never authorization to save. The source title alone cannot identify a chat.
 */
internal class SmartImportReview(
    context: Context, private val store: CaptureStore, private val writer: DirectEntryBatchWriter
) {
    private val app = context.applicationContext

    enum class Source(val pkg: String) {
        VIBER(ViberStructure.PKG), MESSENGER(MessengerStructure.PKG)
    }
    enum class Identity { UNKNOWN, AMBIGUOUS, OWNER_CHECKED }
    // Only the future local, foreground selector can establish this scope. No model input.
    class Target(
        val source: Source, val title: String, val identity: Identity,
        val scope: DirectEntryScope, val token: String, val batch: String,
        val window: Int, captures: List<Long>
    ) {
        val ids: List<Long> = java.util.Collections.unmodifiableList(ArrayList(captures))
    }

    enum class Reason { INVALID_SCOPE, IDENTITY, STALE, WINDOW, INCOMPLETE, MANUAL_REVIEW,
        NO_MESSAGES, NATIVE_REJECTED, UNAVAILABLE }
    sealed interface Result {
        data class Stop(val reason: Reason) : Result
        // On-device only. Counts describe review rows, never the completeness of the source thread.
        class NeedsOwnerReview(val selected: Int, val excluded: Int, val total: Long) : Result
    }

    private class Rejected(val reason: Reason) : Exception()
    private fun guard(ok: Boolean, reason: Reason) {
        if (!ok) throw Rejected(reason)
    }

    private class Snapshot(
        val rows: String, val raw: String, val drafts: List<DirectEntryDraft>, val excluded: Int
    )

    private fun snapshot(t: Target): Snapshot {
        val scope = t.scope
        guard(scope.agentId > 0 && scope.customerId > 0 && !scope.backdated &&
            t.token.matches(Regex("[A-Za-z0-9_-]{1,80}")) &&
            runCatching { UUID.fromString(t.batch).toString() == t.batch }.getOrDefault(false) &&
            t.ids.size in 1..30 && t.ids.all { it > 0 } &&
            t.ids.zipWithNext().all { (a,b) -> a < b }, Reason.INVALID_SCOPE)
        guard(t.identity == Identity.OWNER_CHECKED && t.title.isNotBlank() &&
            t.title.length <= 200 && t.title.trim() == t.title &&
            t.title.none { it.isISOControl() }, Reason.IDENTITY)
        val form = DirectEntryJournal.load(app) ?: throw Rejected(Reason.STALE)
        guard(form.captureToken == t.token && form.saveToken == null && form.reviewed.isEmpty() &&
            form.scope() == scope && app.getSharedPreferences("direct_capture_scope", Context.MODE_PRIVATE)
                .getString("token", "") == t.token, Reason.STALE)
        guard(form.drafts.size == 1 && form.drafts.single().body.isEmpty(), Reason.MANUAL_REVIEW)
        guard(!CaptureService.armed() && store.latestBatch() == t.batch && store.batchState(t.batch) == 1 &&
            store.batchPackage(t.batch) == t.source.pkg, Reason.STALE)
        val label = store.batchChat(t.batch)
        guard(label.isEmpty() || label == t.title, Reason.IDENTITY)
        val raw = store.batchRaw(t.batch)
        guard(raw.length() == t.ids.size, Reason.INCOMPLETE)
        for ((index,id) in t.ids.withIndex()) {
            val snap = raw.getJSONObject(index)
            guard(snap.getLong("capture") == id && snap.getString("package") == t.source.pkg, Reason.STALE)
            val diagnostic = snap.getJSONObject("diagnostic")
            guard(!diagnostic.optBoolean("node_dump_truncated") &&
                !diagnostic.optBoolean("node_metadata_incomplete"), Reason.INCOMPLETE)
            guard(t.window >= 0 && DeviceOverlapEvidence.window(snap) == t.window, Reason.WINDOW)
        }
        val viber = t.source == Source.VIBER
        val observed = if (viber) ViberReview.suggestedChat(raw) else MessengerStructure.title(raw)
        guard(observed == t.title, Reason.IDENTITY)
        val stored = store.stoppedReviewSnapshot(t.batch) ?: throw Rejected(Reason.MANUAL_REVIEW)
        // Canonical current-engine rows only. Edited, reordered or legacy choices stay manual.
        val rows = if (viber) BatchCandidates.build(raw) else MessengerStructure.review(raw)
        guard(rows.toString() == stored, Reason.MANUAL_REVIEW)
        guard(if (viber) !DirectEntryJournal.hasUncertainViberSelection(rows)
              else !MessengerStructure.requiresManualAcknowledgement(raw, rows), Reason.MANUAL_REVIEW)
        val drafts = mutableListOf<DirectEntryDraft>()
        val seen = mutableSetOf<String>()
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            guard(!row.optBoolean("possible_overlap") && !row.optBoolean("clip_overlap_candidate") &&
                !row.optBoolean("unlinked_capture") && !row.optBoolean("repeat"), Reason.MANUAL_REVIEW)
            if (!row.getBoolean("include")) continue
            val body = row.getString("body")
            guard(row.getString("kind") == (if (viber) "VIBER_MESSAGE" else "TEXT") &&
                !row.optBoolean("locked_excluded") && !row.optBoolean("media_node") &&
                body.isNotBlank() && body == row.getString("original") && seen.add(row.getString("source")) &&
                !DirectEntryTextPolicy.exclude("",body) && !DirectEntryTextPolicy.isMediaNode(
                    row.optString("view_id"), row.optString("class"), body, row.optString("description"),
                    row.optString("parent_id"), row.optString("parent_class")), Reason.MANUAL_REVIEW)
            val source = if (viber) "viber" else t.source.pkg
            drafts.add(DirectEntryDraft(t.token + "_" + i, body, origin = "$source/${t.batch}/$i"))
        }
        guard(drafts.isNotEmpty(), Reason.NO_MESSAGES)
        guard(drafts.size + form.drafts.size <= 200, Reason.MANUAL_REVIEW)
        return Snapshot(stored, raw.toString(), drafts, rows.length() - drafts.size)
    }

    suspend fun inspect(target: Target): Result = withContext(Dispatchers.IO) {
        try {
            ensureActive()
            val before = snapshot(target)
            ensureActive()
            val (preview, individual) = writer.previewReviewedBatch(target.scope, before.drafts)
            guard(preview.canConfirm && individual.size == before.drafts.size, Reason.NATIVE_REJECTED)
            ensureActive()
            val after = snapshot(target)
            guard(before.rows == after.rows && before.raw == after.raw &&
                before.drafts == after.drafts, Reason.STALE)
            val total = individual.fold(0L) { sum, entry -> Math.addExact(sum, entry.total) }
            Result.NeedsOwnerReview(before.drafts.size, before.excluded, total)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Rejected) {
            Result.Stop(e.reason)
        } catch (_: Exception) {
            Result.Stop(Reason.UNAVAILABLE)
        }
    }
}
