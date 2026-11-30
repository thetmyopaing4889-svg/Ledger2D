package com.myanmar.cherrydirectcapture;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(application=android.app.Application.class,sdk=33,manifest=Config.NONE)
public class CommonReviewTest {
    private JSONObject node(String body,String desc,int top,String path)throws Exception{
        return new JSONObject().put("text",body).put("description",desc).put("bounds",new JSONArray().put(10).put(top).put(100).put(top+20)).put("path",path);
    }
    @Test public void genericReviewShowsCandidatesWithoutAutoIncludingOrLosingText()throws Exception{
        for(CaptureApps.App app:CaptureApps.ALL){
            if(app.observed)continue;
            JSONArray nodes=new JSONArray().put(node("same","",400,"0/3")).put(node("line 1\n\nline 2","",100,"0/1")).put(node("","description",200,"0/2")).put(node("same","",300,"0/4")).put(node("4:14 PM","",50,"0/0"));
            JSONArray rows=BatchCandidates.build(new JSONArray().put(new JSONObject().put("capture",1).put("package",app.pkg).put("nodes",nodes)));
            assertEquals(5,rows.length());
            assertEquals("4:14 PM",rows.getJSONObject(0).getString("body"));
            assertEquals("line 1\n\nline 2",rows.getJSONObject(1).getString("body"));
            assertEquals("description",rows.getJSONObject(2).getString("body"));
            assertEquals("same",rows.getJSONObject(3).getString("body"));
            assertEquals("same",rows.getJSONObject(4).getString("body"));
            for(int i=0;i<rows.length();i++){
                JSONObject row=rows.getJSONObject(i);
                assertFalse(row.getBoolean("include"));
                assertEquals(i>0,CommonReview.visible(row.getString("kind"),false,false));
            }
        }
    }
    @Test public void repeatedExplicitSnapshotsRemainAvailableForReview()throws Exception{
        CaptureApps.App app=CaptureApps.find("com.facebook.orca");
        JSONArray first=new JSONArray().put(node("A","",100,"0/1")).put(node("B","",200,"0/2")).put(node("C","",300,"0/3"));
        JSONArray second=new JSONArray().put(node("B","",100,"0/1")).put(node("C","",200,"0/2")).put(node("D","",300,"0/3"));
        JSONArray captures=new JSONArray()
            .put(new JSONObject().put("capture",1).put("package",app.pkg).put("nodes",first))
            .put(new JSONObject().put("capture",2).put("package",app.pkg).put("nodes",second));
        JSONArray rows=BatchCandidates.build(captures);
        assertEquals(6,rows.length());
        assertEquals("A",rows.getJSONObject(0).getString("body"));
        assertEquals("B",rows.getJSONObject(1).getString("body"));
        assertEquals("C",rows.getJSONObject(2).getString("body"));
        assertTrue(rows.getJSONObject(3).getBoolean("repeat"));
        assertTrue(rows.getJSONObject(3).getBoolean("overlap_hint"));
        assertTrue(rows.getJSONObject(4).getBoolean("repeat"));
        assertTrue(rows.getJSONObject(4).getBoolean("overlap_hint"));
        assertEquals("D",rows.getJSONObject(5).getString("body"));
        for(int i=0;i<rows.length();i++){
            assertFalse(rows.getJSONObject(i).getBoolean("include"));
            assertTrue(CommonReview.visible(rows.getJSONObject(i).getString("kind"),false,false));
        }
    }
    @Test public void secondaryAndSelectedAreNeverLost(){
        assertFalse(CommonReview.visible("POSSIBLE_UI",false,false));
        assertTrue(CommonReview.visible("POSSIBLE_UI",false,true));
        assertTrue(CommonReview.visible("POSSIBLE_TIME",true,false));
    }
}
