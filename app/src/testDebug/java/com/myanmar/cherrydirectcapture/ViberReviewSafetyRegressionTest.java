package com.myanmar.cherrydirectcapture;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Synthetic review records only. No device, live chat or private data access. */
@RunWith(RobolectricTestRunner.class)
@Config(application=android.app.Application.class,sdk=33,manifest=Config.NONE)
public class ViberReviewSafetyRegressionTest {
    private static JSONObject node(String id,String parent,String path,String text,String cls,int y) throws Exception {
        return new JSONObject().put("view_id",ViberStructure.ID+id).put("parent_id",parent)
            .put("path",path).put("text",text).put("description","").put("class",cls)
            .put("bounds",new JSONArray().put(20).put(y).put(500).put(y+80));
    }
    private static JSONArray header() throws Exception {
        return new JSONArray().put(node("title",ViberStructure.ID+"toolbar","0/0/1","Synthetic Review","android.widget.TextView",10));
    }
    private static void message(JSONArray nodes,int index,String body,String time,int y) throws Exception {
        String parent="0/1/1/"+index;
        nodes.put(node("textMessageView","",parent+"/1",body,"android.widget.TextView",y));
        if(time!=null) nodes.put(node("timestampView","",parent+"/4",time,"android.widget.TextView",y+82));
    }
    private static JSONObject snapshot(int id,JSONArray nodes) throws Exception {
        return new JSONObject().put("package",ViberStructure.PKG).put("capture",id)
            .put("captured_ms",1000L*id).put("nodes",nodes);
    }
    private static JSONArray messages(JSONArray result) throws Exception {
        JSONArray rows=new JSONArray();
        for(int i=0;i<result.length();i++){
            JSONObject row=result.getJSONObject(i);
            if("VIBER_MESSAGE".equals(row.optString("kind")))rows.put(row);
        }
        return rows;
    }
    @Test public void separateIdenticalMessagesAreNotSilentlyDeleted() throws Exception {
        JSONArray nodes=header();
        message(nodes,0,"Example 42","12:07 PM",100);
        message(nodes,1,"Example 42","12:07 PM",220);
        JSONArray rows=messages(ViberReview.build(new JSONArray().put(snapshot(1,nodes))));
        assertEquals(2,rows.length());
        assertNotEquals(rows.getJSONObject(0).getString("source"),rows.getJSONObject(1).getString("source"));
        for(int i=0;i<rows.length();i++){
            assertEquals("Example 42",rows.getJSONObject(i).getString("original"));
        }
    }
    @Test public void missingTimestampAndAmbiguousOverlapRemainExplicit() throws Exception {
        JSONArray a=header(),b=header();
        message(a,0,"Example 42",null,100);
        message(b,0,"Example 42","12:07 PM",100);
        JSONArray rows=messages(ViberReview.build(new JSONArray().put(snapshot(1,a)).put(snapshot(2,b))));
        assertEquals(2,rows.length());
        assertEquals("",rows.getJSONObject(0).getString("sent_time"));
        assertEquals("12:07 PM",rows.getJSONObject(1).getString("sent_time"));
        assertTrue(rows.getJSONObject(1).optBoolean("unlinked_capture"));
        assertTrue(rows.getJSONObject(1).optBoolean("possible_overlap"));
        assertFalse(rows.getJSONObject(1).optBoolean("include"));
        assertFalse(rows.getJSONObject(1).optBoolean("locked_excluded"));
        BatchLogic.setManualReviewIncluded(rows.getJSONObject(1),true);
        assertTrue(rows.getJSONObject(1).optBoolean("include"));
    }
    @Test public void sensitiveIdentifierIsUnselectedButPreserved() throws Exception {
        JSONArray nodes=header();
        String body="၀၀၀၀၀၀၀၀၀၀၀၀၀၀၀၀၀";
        message(nodes,0,body,"12:07 PM",100);
        JSONArray rows=messages(ViberReview.build(new JSONArray().put(snapshot(1,nodes))));
        assertEquals(1,rows.length());
        JSONObject row=rows.getJSONObject(0);
        assertEquals(body,row.getString("original"));
        assertEquals(body,row.getString("body"));
        assertEquals("POSSIBLE_SENSITIVE_ID",row.getString("review_filter_reason"));
        assertFalse(row.optBoolean("include"));
        assertFalse(row.optBoolean("locked_excluded"));
    }
    @Test public void manualExclusionIsReversibleAndAffectsOnlyTheChosenRow() throws Exception {
        JSONArray nodes=header();
        message(nodes,0,"Example 42","12:07 PM",100);
        message(nodes,1,"Example 42","12:07 PM",220);
        JSONArray rows=messages(ViberReview.build(new JSONArray().put(snapshot(1,nodes))));
        JSONObject first=rows.getJSONObject(0),second=rows.getJSONObject(1);
        String firstBefore=first.toString();
        String secondBefore=second.toString();
        BatchLogic.setManualReviewIncluded(second,false);
        assertFalse(second.optBoolean("include"));
        assertEquals(firstBefore,first.toString());
        assertEquals("Example 42",second.getString("original"));
        assertEquals("Example 42",second.getString("body"));
        BatchLogic.setManualReviewIncluded(second,true);
        assertEquals(secondBefore,second.toString());
    }
    @Test public void manualSelectionCannotRestoreLockedMedia() throws Exception {
        JSONObject locked=new JSONObject().put("kind","MEDIA_EXCLUDED").put("include",false).put("original","Synthetic media");
        try{
            BatchLogic.setManualReviewIncluded(locked,true);
            fail("Locked row must not be restored");
        }catch(IllegalArgumentException expected){
            assertFalse(locked.optBoolean("include"));
            assertEquals("Synthetic media",locked.getString("original"));
        }
    }
    @Test public void neighboringMediaAndReviewDefaultsDoNotAlterOriginalText() throws Exception {
        JSONArray nodes=header();
        message(nodes,0,"Example 42\nAnother line","12:07 PM",100);
        nodes.put(node("message_image_preview","","0/1/1/1/1","","android.widget.ImageView",220));
        message(nodes,2,"Hello","12:08 PM",340);
        JSONArray rows=messages(ViberReview.build(new JSONArray().put(snapshot(1,nodes))));
        assertEquals(2,rows.length());
        assertEquals("Example 42\nAnother line",rows.getJSONObject(0).getString("body"));
        assertEquals(rows.getJSONObject(0).getString("original"),rows.getJSONObject(0).getString("body"));
        assertEquals("Hello",rows.getJSONObject(1).getString("original"));
        assertFalse(rows.getJSONObject(1).optBoolean("include"));
        assertFalse(rows.getJSONObject(1).optBoolean("locked_excluded"));
    }
}
