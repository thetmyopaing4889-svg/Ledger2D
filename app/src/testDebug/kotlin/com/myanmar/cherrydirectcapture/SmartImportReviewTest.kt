package com.myanmar.cherrydirectcapture

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.myanmar.cherrydirectcapture.SmartImportReview.Identity
import com.myanmar.cherrydirectcapture.SmartImportReview.Reason
import com.myanmar.cherrydirectcapture.SmartImportReview.Result
import com.myanmar.cherrydirectcapture.SmartImportReview.Source
import com.myanmar.cherrydirectcapture.SmartImportReview.Target
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.database.AgentEntity
import com.myanmar.ledger2d.core.database.CustomerEntity
import com.myanmar.ledger2d.core.database.LedgerDatabase
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.repository.DirectEntryBatchWriter
import com.myanmar.ledger2d.core.repository.DirectEntryScope
import com.myanmar.ledger2d.feature.main.DirectEntryJournal
import com.myanmar.ledger2d.feature.main.DirectForm
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = Application::class)
class SmartImportReviewTest {
    private lateinit var app: Application
    private lateinit var db: LedgerDatabase
    private lateinit var store: CaptureStore
    private lateinit var container: AppContainer
    private lateinit var writer: DirectEntryBatchWriter
    private lateinit var scope: DirectEntryScope
    private lateinit var check: SmartImportReview
    private val token = "fixture_owner_request"
    private val title = "Synthetic Chat"

    @Before fun setup() {
        app = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(app, LedgerDatabase::class.java).allowMainThreadQueries().build()
        container = AppContainer(db)
        writer = DirectEntryBatchWriter(container)
        store = CaptureStore(app)
        store.clear()
        check = SmartImportReview(app,store,writer)
        runBlocking {
            val agent = db.agentDao().upsert(AgentEntity(name="A", rate=80, createdAt=1, updatedAt=1))
            val customer = db.customerDao().upsert(CustomerEntity(agentId=agent,name="B",createdAt=1,updatedAt=1))
            scope = DirectEntryScope(agent,customer,LocalDate.of(2099,1,5),DrawSession.MORNING,false)
        }
        DirectEntryJournal.save(app,DirectForm(scope.agentId,scope.customerId,scope.date.toString(),
            scope.session,captureToken=token))
        app.getSharedPreferences("direct_capture_scope",Context.MODE_PRIVATE).edit().putString("token",token).commit()
    }

    @After fun cleanup() {
        store.close()
        db.close()
        DirectEntryJournal.clear(app)
        app.deleteDatabase("direct_import_preview.db")
    }

    private fun rect(y: Int) = JSONArray().put(10).put(y).put(200).put(y+40)
    private fun viber(name: String = title): JSONArray {
        fun node(type: String, body: String, path: String, top: Int) = JSONObject()
            .put("view_id",ViberStructure.ID+type).put("class","android.widget.TextView")
            .put("text",body).put("path",path).put("bounds",rect(top))
        val rows = JSONArray()
        if (name.isNotEmpty()) rows.put(node("title",name,"0/0/1",10).put("parent_id",ViberStructure.ID+"toolbar"))
        return rows.put(node("textMessageView","20 1001","0/1/1/0/1",100))
            .put(node("textMessageView","20 1001","0/1/1/1/1",210))
            .put(node("textMessageView","https://example.org/11","0/1/1/2/1",320))
    }

    private fun messenger(name: String = title, body: String = "20 1001"): JSONArray {
        fun node(label: String, path: String, top: Int) =
            JSONObject().put("label",label).put("path",path).put("bounds",rect(top))
        val rows = JSONArray().put(node(name+MessengerStructure.HEADER,"0/1/0",5))
            .put(node("","0/1/2",700).put("composer",true))
            .put(node("Sender, "+body+MessengerStructure.TAIL,"0/1/1/0",100))
            .put(node("Sender, "+body+MessengerStructure.TAIL,"0/1/1/1",210))
        return MessengerStructure.filter(rows,0,0,500,800).messages
    }

    private fun capture(source: Source, vararg frames: JSONArray, truncated: Boolean = false,
                        derive: Boolean = true): Target {
        val batch = store.beginBatch(source.pkg)
        val ids = frames.map {
            val metadata = if (source == Source.VIBER) JSONObject().put("window_id",7)
                .put("node_metadata_incomplete",truncated)
            else JSONObject().put("node_dump_truncated",truncated)
                .put("node_dump",JSONArray().put(JSONObject().put("label_kind","HEADER").put("window_id",7)))
            store.saveBatchCapture(batch,source.pkg,it,metadata)
        }
        store.stopBatch(batch)
        if (derive) store.review(batch)
        return Target(source,title,Identity.OWNER_CHECKED,scope,token,batch,7,ids)
    }

    @Test fun bothSourcesKeepSeparateEqualMessagesAndNeverSaveOnInspection() = runBlocking {
        val original = DirectEntryJournal.load(app)
        for (src in Source.values()) {
            val t = capture(src, if (src==Source.VIBER) viber() else messenger())
            val before = store.stoppedReviewSnapshot(t.batch)
            val result = check.inspect(t)
            assertTrue(result.toString(), result is Result.NeedsOwnerReview)
            val preview = result as Result.NeedsOwnerReview
            assertEquals(2,preview.selected)
            assertEquals(2002L,preview.total)
            if (src==Source.VIBER) assertTrue(preview.excluded >= 1)
            assertEquals(before,store.stoppedReviewSnapshot(t.batch))
            assertEquals(original,DirectEntryJournal.load(app))
            assertTrue(container.bets.observeAgentEntries(scope.agentId,scope.date,scope.session).first().isEmpty())
        }
    }

    @Test fun staleChangedAndAmbiguousRequestsNeverReachReview() = runBlocking {
        val t = capture(Source.VIBER,viber())
        fun changed(identity: Identity=t.identity, name: String=t.title, source: Source=t.source,
                    draw: DirectEntryScope=scope, window: Int=7, ids: List<Long> = t.ids) =
            Target(source,name,identity,draw,token,t.batch,window,ids)
        assertEquals(Result.Stop(Reason.IDENTITY),check.inspect(changed(Identity.AMBIGUOUS)))
        assertEquals(Result.Stop(Reason.IDENTITY),check.inspect(changed(Identity.UNKNOWN)))
        assertEquals(Result.Stop(Reason.IDENTITY),check.inspect(changed(name="Other")))
        assertEquals(Result.Stop(Reason.WINDOW),check.inspect(changed(window=99)))
        assertEquals(Result.Stop(Reason.STALE),check.inspect(changed(source=Source.MESSENGER)))
        assertEquals(Result.Stop(Reason.STALE),check.inspect(changed(draw=scope.copy(customerId=99))))
        assertEquals(Result.Stop(Reason.STALE),check.inspect(changed(draw=scope.copy(date=scope.date.plusDays(1)))))
        assertEquals(Result.Stop(Reason.STALE),check.inspect(changed(draw=scope.copy(session=DrawSession.values().first { it!=scope.session }))))
        assertEquals(Result.Stop(Reason.STALE),check.inspect(changed(ids=listOf(t.ids.single()+1))))
        DirectEntryJournal.cancelCapture(app)
        assertEquals(Result.Stop(Reason.STALE),check.inspect(t))
    }

    @Test fun missingMixedOrTruncatedEvidenceStopsEvenWithManualLabel() = runBlocking {
        val missing = capture(Source.VIBER,viber(""))
        store.saveBatchChat(missing.batch,title)
        assertEquals(Result.Stop(Reason.IDENTITY),check.inspect(missing))
        assertEquals(Result.Stop(Reason.IDENTITY),check.inspect(capture(Source.VIBER,viber(),viber("Other"))))
        assertEquals(Result.Stop(Reason.IDENTITY),check.inspect(capture(Source.MESSENGER,messenger(),messenger("Other"))))
        assertEquals(Result.Stop(Reason.INCOMPLETE),check.inspect(capture(Source.MESSENGER,messenger(),truncated=true)))
        assertEquals(Result.Stop(Reason.INCOMPLETE),check.inspect(capture(Source.VIBER,viber(),truncated=true)))
    }

    @Test fun missingReviewIsNotCreatedAndEditsStayManual() = runBlocking {
        val t = capture(Source.MESSENGER,messenger(),derive=false)
        assertEquals(Result.Stop(Reason.MANUAL_REVIEW),check.inspect(t))
        assertNull(store.stoppedReviewSnapshot(t.batch))
        val rows = store.review(t.batch)
        rows.getJSONObject(0).put("body","77 3000")
        store.saveReview(t.batch,rows)
        assertEquals(Result.Stop(Reason.MANUAL_REVIEW),check.inspect(t))
        assertEquals(rows.toString(),store.stoppedReviewSnapshot(t.batch))
        val invalid = capture(Source.MESSENGER,messenger(body="not an entry"))
        assertEquals(Result.Stop(Reason.NATIVE_REJECTED),check.inspect(invalid))
        assertEquals(Result.Stop(Reason.STALE),check.inspect(t))
    }

    @Test fun weakOverlapRequiresManualSourceReview() = runBlocking {
        val frame = JSONArray().put(messenger().getJSONObject(0))
        val t = capture(Source.MESSENGER,frame,frame)
        assertTrue(MessengerStructure.requiresManualAcknowledgement(store.batchRaw(t.batch),store.review(t.batch)))
        assertEquals(Result.Stop(Reason.MANUAL_REVIEW),check.inspect(t))
    }

    @Test fun explicitFixtureHandoffAndNativeRetryKeepTwoReceipts() = runBlocking {
        val t = capture(Source.VIBER,viber())
        val summary = check.inspect(t) as Result.NeedsOwnerReview
        // Simulate two different explicit user gestures in an isolated database.
        assertTrue(DirectEntryJournal.acceptSourceReview(app,t.batch,title,store.review(t.batch),t.source.pkg,true))
        assertEquals(Result.Stop(Reason.STALE),check.inspect(t))
        store.clear()
        val drafts = checkNotNull(DirectEntryJournal.load(app)).reviewed
        assertEquals(summary.selected,drafts.size)
        assertTrue(writer.preview(scope,drafts).canConfirm)
        val saved = writer.confirm("fixture_save",scope,drafts)
        assertEquals(saved,writer.confirm("fixture_save",scope,drafts))
        assertEquals(2,saved.ids.distinct().size)
        assertEquals(2,container.bets.observeAgentEntries(scope.agentId,scope.date,scope.session).first().size)
    }
}
