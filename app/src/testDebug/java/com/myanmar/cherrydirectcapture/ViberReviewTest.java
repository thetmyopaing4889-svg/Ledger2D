package com.myanmar.cherrydirectcapture;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(application=android.app.Application.class,sdk=33,manifest=Config.NONE)
public class ViberReviewTest {
    private static JSONObject node(String id,String parent,String path,String text,String desc,String cls,int y) throws Exception {
        return new JSONObject().put("view_id",ViberStructure.ID+id).put("parent_id",parent)
            .put("path",path).put("text",text).put("description",desc).put("class",cls)
            .put("bounds",new JSONArray().put(20).put(y).put(500).put(y+80));
    }
    private static JSONObject message(int i,String body,int y) throws Exception {
        String parent="0/1/1/"+i;
        return node("textMessageView","",parent+"/1",body,"","android.widget.TextView",y);
    }
    private static JSONObject time(int i,int y) throws Exception {
        String parent="0/1/1/"+i;
        return node("timestampView","",parent+"/4","3:10 PM","","android.widget.TextView",y+82);
    }
    @Test public void viberReviewKeepsOnlyPlainTextAndLocksLinksAndMedia() throws Exception {
        JSONArray nodes=new JSONArray();
        nodes.put(node("title",ViberStructure.ID+"toolbar","0/0/1","Test Chat","","android.widget.TextView",10));
        nodes.put(message(0,"12/34/56",100));nodes.put(time(0,100));
        nodes.put(message(1,"၁၂/၃၄\nနမူနာစာသား",220));nodes.put(time(1,220));
        nodes.put(message(2,"https://facebook.com/example",340));nodes.put(time(2,340));
        nodes.put(message(3,"Sent a video",460));nodes.put(time(3,460));
        nodes.put(message(4,"Voice message 0:05",580));nodes.put(time(4,580));
        nodes.put(message(5,"Caption attached to a photo",700));nodes.put(time(5,700));
        nodes.put(node("","com.viber.voip:id/message_media_container","0/1/1/5/1","","","android.widget.ImageView",780));
        nodes.put(node("message_video_preview","0/1/1/6","0/1/1/6/1","Shared a video","","android.widget.TextView",900));
        nodes.put(node("textMessageView","com.viber.voip:id/message_media_container","0/1/1/7/1","Video","","android.widget.TextView",1020));
        nodes.put(time(7,1020));
        JSONObject capture=new JSONObject().put("package",ViberStructure.PKG).put("capture",1)
            .put("captured_ms",1000).put("nodes",nodes);
        JSONArray result=ViberReview.build(new JSONArray().put(capture));
        int included=0,locked=0;
        for(int i=0;i<result.length();i++){
            JSONObject row=result.getJSONObject(i);
            if(row.optBoolean("include")){
                included++;
                assertFalse(com.myanmar.ledger2d.feature.main.DirectEntryTextPolicy.exclude("",row.getString("body")));
            }
            if("MEDIA_EXCLUDED".equals(row.optString("kind"))){
                locked++;assertFalse(row.optBoolean("include"));
                assertTrue(row.optBoolean("locked_excluded"));
            }
        }
        assertEquals(2,included);
        assertEquals(6,locked);
    }
    @Test public void numberFilterLeavesOrdinaryTextUncheckedAndPreservesOriginals() throws Exception {
        JSONArray nodes=new JSONArray();
        nodes.put(node("title",ViberStructure.ID+"toolbar","0/0/1","Test Chat","","android.widget.TextView",10));
        String[] bodies={"Hello","မင်္ဂလာပါ","Sample 42","နမူနာ ၄၂","Sample date 2026-12-01"};
        for(int i=0;i<bodies.length;i++){
            int y=100+i*120;
            nodes.put(message(i,bodies[i],y));nodes.put(time(i,y));
        }
        JSONObject capture=new JSONObject().put("package",ViberStructure.PKG).put("capture",1)
            .put("captured_ms",1000).put("nodes",nodes);
        JSONArray result=ViberReview.build(new JSONArray().put(capture));
        int count=0;
        for(int i=0;i<result.length();i++){
            JSONObject row=result.getJSONObject(i);
            if(!"VIBER_MESSAGE".equals(row.optString("kind")))continue;
            assertEquals(bodies[count],row.getString("body"));
            assertEquals(bodies[count],row.getString("original"));
            assertEquals("3:10 PM",row.getString("sent_time"));
            assertEquals(count>=2,row.optBoolean("include"));
            assertEquals(count<2,row.optBoolean("number_filter_excluded"));
            count++;
        }
        assertEquals(bodies.length,count);
    }
    @Test public void numberPresenceHandlesBothDigitSets() {
        assertFalse(NumberReviewFilter.containsNumber(null));
        assertFalse(NumberReviewFilter.containsNumber(""));
        assertFalse(NumberReviewFilter.containsNumber("Hello မင်္ဂလာပါ"));
        assertTrue(NumberReviewFilter.containsNumber("0"));
        assertTrue(NumberReviewFilter.containsNumber("9"));
        assertTrue(NumberReviewFilter.containsNumber("၀"));
        assertTrue(NumberReviewFilter.containsNumber("၉"));
        assertTrue(NumberReviewFilter.containsNumber("Example\n42"));
    }
    @Test public void formatAndBlacklistAreRecoverableReviewDefaults() throws Exception {
        JSONArray nodes=new JSONArray();
        nodes.put(node("title",ViberStructure.ID+"toolbar","0/0/1","Test Chat","","android.widget.TextView",10));
        String[] bodies={"Hello","2026-12-01","အချိန်: ၃:၁၀ PM","OTP: ၁၂၃၄၅၆","Phone: +1 202 555 0100","Sample ၄၂","OTP: 123456\nSample 42","123456789012"};
        String[] reasons={"","","FORMAT","BLACKLIST","BLACKLIST","","",""};
        reasons[1]="FORMAT";
        for(int i=0;i<bodies.length;i++){
            int y=100+i*120;
            nodes.put(message(i,bodies[i],y));nodes.put(time(i,y));
        }
        JSONObject capture=new JSONObject().put("package",ViberStructure.PKG).put("capture",1)
            .put("captured_ms",1000).put("nodes",nodes);
        JSONArray result=ViberReview.build(new JSONArray().put(capture));
        int count=0;
        for(int i=0;i<result.length();i++){
            JSONObject row=result.getJSONObject(i);
            if(!"VIBER_MESSAGE".equals(row.optString("kind")))continue;
            assertEquals(bodies[count],row.getString("body"));
            assertEquals(bodies[count],row.getString("original"));
            assertEquals("3:10 PM",row.getString("sent_time"));
            assertEquals(count>=5,row.optBoolean("include"));
            assertEquals(reasons[count],row.optString("review_filter_reason",""));
            assertFalse(row.optBoolean("locked_excluded"));
            count++;
        }
        assertEquals(bodies.length,count);
    }
}
