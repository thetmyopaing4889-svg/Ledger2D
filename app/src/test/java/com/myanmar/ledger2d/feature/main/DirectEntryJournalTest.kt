package com.myanmar.ledger2d.feature.main
import android.app.Application
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.repository.DirectEntryDraft
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class DirectEntryJournalTest {
    @Test fun allClearPersistsSingleBlankAndPreservesScope(){
        val c=RuntimeEnvironment.getApplication()
        val f=DirectForm(11L,22L,"2026-11-30",DrawSession.MORNING,backdated=true,
            drafts=listOf(DirectEntryDraft("manual1","12 1000"),DirectEntryDraft("import2","34 2000",origin="viber/b/2")),active="import2")
        DirectEntryJournal.save(c,f)
        val cleared=clearedDirectForm(f)!!
        DirectEntryJournal.save(c,cleared)
        val reopened=DirectEntryJournal.load(c)!!
        assertEquals(f.scope(),reopened.scope())
        assertEquals(1,reopened.drafts.size)
        assertEquals("",reopened.drafts.single().body)
        assertEquals("manual",reopened.drafts.single().origin)
        assertEquals(reopened.drafts.single().id,reopened.active)
        assertNull(clearedDirectForm(f.copy(captureToken="request1")))
        assertNull(clearedDirectForm(f.copy(saveToken="save1")))
    }
    @Test fun finalHandoffGuardRejectsLinksAndAttachmentLabelsButKeepsNumbers(){
        val c=RuntimeEnvironment.getApplication()
        val form=DirectForm(11L,22L,"2026-11-30",DrawSession.MORNING,captureToken="guard1")
        DirectEntryJournal.save(c,form)
        val locked=JSONArray().put(JSONObject().put("include",true).put("body","Caption attached to a photo")
            .put("kind","MEDIA_EXCLUDED").put("locked_excluded",true))
        assertFalse(DirectEntryJournal.acceptSourceReview(c,"batch1","Dummy Chat",locked,"com.viber.voip"))
        val flagged=JSONArray().put(JSONObject().put("include",true).put("body","Caption attached to a photo")
            .put("media_node",true))
        assertFalse(DirectEntryJournal.acceptSourceReview(c,"batch1","Dummy Chat",flagged,"com.viber.voip"))
        val structural=JSONArray().put(JSONObject().put("include",true).put("body","Video")
            .put("view_id","com.viber.voip:id/textMessageView").put("class","android.widget.TextView")
            .put("parent_id","com.viber.voip:id/message_media_container").put("parent_class","android.widget.FrameLayout"))
        assertFalse(DirectEntryJournal.acceptSourceReview(c,"batch1","Dummy Chat",structural,"com.viber.voip"))
        val rows=JSONArray().put(JSONObject().put("include",true).put("body","12/34/56"))
            .put(JSONObject().put("include",true).put("body","https://facebook.com/example"))
        assertFalse(DirectEntryJournal.acceptSourceReview(c,"batch1","Dummy Chat",rows,"com.viber.voip"))
        assertTrue(DirectEntryJournal.hasPendingCapture(c))
        val clean=JSONArray().put(JSONObject().put("include",true).put("body","၁၂/၃၄/၅၆"))
            .put(JSONObject().put("include",true).put("body","1000 + 2000"))
        assertTrue(DirectEntryJournal.acceptSourceReview(c,"batch1","Dummy Chat",clean,"com.viber.voip"))
        assertEquals(listOf("၁၂/၃၄/၅၆","1000 + 2000"),DirectEntryJournal.load(c)!!.reviewed.map{it.body})
    }
    @Test fun messengerHandoffPreservesNumericFormatTextAndRejectsLinksAndMedia(){
        val c=RuntimeEnvironment.getApplication()
        DirectEntryJournal.save(c,DirectForm(11L,22L,"2026-11-30",DrawSession.MORNING,captureToken="messenger1"))
        val clean=JSONArray()
            .put(JSONObject().put("include",true).put("body","၄၅၆ခွေပူး၁၀၀၀"))
            .put(JSONObject().put("include",true).put("body","12 1000\n34 2000"))
        assertTrue(DirectEntryJournal.acceptSourceReview(c,"messenger_batch_1","Demo Messenger",clean,"com.facebook.orca"))
        val accepted=DirectEntryJournal.load(c)!!.reviewed
        assertEquals(listOf("၄၅၆ခွေပူး၁၀၀၀","12 1000\n34 2000"),accepted.map{it.body})
        assertTrue(accepted.all{it.origin.startsWith("com.facebook.orca/")})

        DirectEntryJournal.save(c,DirectForm(11L,22L,"2026-11-30",DrawSession.MORNING,captureToken="messenger2"))
        val blocked=JSONArray()
            .put(JSONObject().put("include",true).put("body","Caption with a photo\nhttps://facebook.com/example"))
            .put(JSONObject().put("include",true).put("body","Voice message 0:05"))
            .put(JSONObject().put("include",true).put("body","Photo").put("media_node",true))
        assertFalse(DirectEntryJournal.acceptSourceReview(c,"messenger_batch_2","Demo Messenger",blocked,"com.facebook.orca"))
        assertTrue(DirectEntryJournal.hasPendingCapture(c))
    }
    @Test fun messengerMultiSnapshotHandoffCannotBypassAcknowledgement(){
        val c=RuntimeEnvironment.getApplication()
        DirectEntryJournal.save(c,DirectForm(11L,22L,"2026-11-30",DrawSession.MORNING,captureToken="messenger3"))
        val rows=JSONArray().put(JSONObject().put("include",true).put("body","12 1000").put("unlinked_capture",true))
        assertFalse(DirectEntryJournal.acceptSourceReview(c,"messenger_batch_3","Demo Messenger",rows,"com.facebook.orca"))
        assertTrue(DirectEntryJournal.hasPendingCapture(c))
        assertTrue(DirectEntryJournal.acceptSourceReview(c,"messenger_batch_3","Demo Messenger",rows,"com.facebook.orca",true))
        assertEquals(listOf("12 1000"),DirectEntryJournal.load(c)!!.reviewed.map{it.body})
    }
    @Test fun messengerMultiSnapshotHandoffCannotBypassAcknowledgement(){
        val c=RuntimeEnvironment.getApplication()
        DirectEntryJournal.save(c,DirectForm(11L,22L,"2026-11-30",DrawSession.MORNING,captureToken="messenger3"))
        val rows=JSONArray().put(JSONObject().put("include",true).put("body","12 1000").put("unlinked_capture",true))
        assertFalse(DirectEntryJournal.acceptSourceReview(c,"messenger_batch_3","Demo Messenger",rows,"com.facebook.orca"))
        assertTrue(DirectEntryJournal.hasPendingCapture(c))
        assertTrue(DirectEntryJournal.acceptSourceReview(c,"messenger_batch_3","Demo Messenger",rows,"com.facebook.orca",true))
        assertEquals(listOf("12 1000"),DirectEntryJournal.load(c)!!.reviewed.map{it.body})
    }
    @Test fun uncertainViberSelectionRequiresExplicitReviewAndCannotOverrideMediaLock(){
        val c=RuntimeEnvironment.getApplication()
        val form=DirectForm(11L,22L,"2026-12-02",DrawSession.MORNING,captureToken="review1")
        DirectEntryJournal.save(c,form)
        val uncertain=JSONObject().put("include",true).put("body","Example text").put("unlinked_capture",true)
        val hidden=JSONObject().put("include",false).put("body","Unrecognized").put("kind","UNRECOGNIZED_NODE")
        val rows=JSONArray().put(uncertain).put(hidden)
        assertTrue(DirectEntryJournal.hasUncertainViberSelection(rows))
        assertFalse(DirectEntryJournal.acceptReview(c,"batch1","Synthetic Review",rows))
        assertTrue(DirectEntryJournal.hasPendingCapture(c))
        assertTrue(DirectEntryJournal.load(c)!!.reviewed.isEmpty())
        uncertain.put("locked_excluded",true)
        assertFalse(DirectEntryJournal.acceptSourceReview(c,"batch1","Synthetic Review",rows,"com.viber.voip",true))
        uncertain.remove("locked_excluded")
        assertTrue(DirectEntryJournal.acceptSourceReview(c,"batch1","Synthetic Review",rows,"com.viber.voip",true))
        assertEquals(listOf("Example text"),DirectEntryJournal.load(c)!!.reviewed.map{it.body})
    }
    @Test fun excludedUncertainRowsDoNotBlockManualReview(){
        val c=RuntimeEnvironment.getApplication()
        DirectEntryJournal.save(c,DirectForm(11L,22L,"2026-12-02",DrawSession.MORNING,captureToken="review2"))
        val hidden=JSONObject().put("include",false).put("body","Unrecognized").put("kind","UNRECOGNIZED_NODE")
        val rows=JSONArray().put(hidden).put(JSONObject().put("include",true).put("body","Selected example"))
        assertFalse(DirectEntryJournal.hasUncertainViberSelection(rows))
        assertTrue(DirectEntryJournal.acceptReview(c,"batch2","Synthetic Review",rows))
        assertEquals(listOf("Selected example"),DirectEntryJournal.load(c)!!.reviewed.map{it.body})
    }
    @Test fun explicitReviewPreservesScopeAndManualDraftAndCannotPublishTwice(){
        val c=RuntimeEnvironment.getApplication()
        val manual=DirectEntryDraft("manual1","12 1000")
        val form=DirectForm(11L,22L,"2026-11-30",DrawSession.MORNING,drafts=listOf(manual),captureToken="request1")
        DirectEntryJournal.save(c,form)
        val rows=JSONArray().put(JSONObject().put("include",true).put("body","20 1000\n21 1000"))
            .put(JSONObject().put("include",false).put("body","UI"))
            .put(JSONObject().put("include",true).put("body","34 1000"))
        assertTrue(DirectEntryJournal.hasPendingCapture(c))
        assertTrue(DirectEntryJournal.acceptReview(c,"batch1","Dummy Chat",rows))
        val result=DirectEntryJournal.load(c)!!
        assertEquals(form.scope(),result.scope())
        assertEquals(listOf(manual),result.drafts)
        assertEquals(listOf("20 1000\n21 1000","34 1000"),result.reviewed.map{it.body})
        assertEquals(listOf("request1_0","request1_2"),result.reviewed.map{it.id})
        assertFalse(DirectEntryJournal.hasPendingCapture(c))
        assertFalse(DirectEntryJournal.acceptReview(c,"batch1","Dummy Chat",rows))
        DirectEntryJournal.cancelCapture(c)
        assertEquals(listOf(manual),DirectEntryJournal.load(c)!!.drafts)
    }
}
