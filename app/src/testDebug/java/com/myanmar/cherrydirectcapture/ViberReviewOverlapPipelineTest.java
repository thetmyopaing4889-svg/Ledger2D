package com.myanmar.cherrydirectcapture;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

/** Synthetic regression cases for raw-first Viber overlap and conservative single-row review. */
@RunWith(RobolectricTestRunner.class)
@Config(application=android.app.Application.class,sdk=33,manifest=Config.NONE)
public class ViberReviewOverlapPipelineTest {
    private static JSONObject node(String id,String parent,String path,String text,String cls,int y)throws Exception{
        return new JSONObject().put("view_id",ViberStructure.ID+id).put("parent_id",parent)
            .put("path",path).put("text",text).put("description","").put("class",cls)
            .put("bounds",new JSONArray().put(20).put(y).put(500).put(y+80));
    }
    private static JSONArray header()throws Exception{
        return new JSONArray().put(node("title",ViberStructure.ID+"toolbar","0/0/1","Synthetic Review","android.widget.TextView",10));
    }
    private static void add(JSONArray nodes,int index,String body,String time,int y,boolean media)throws Exception{
        String parent="0/1/1/"+index;
        nodes.put(node("textMessageView","",parent+"/1",body,"android.widget.TextView",y));
        if(time!=null)nodes.put(node("timestampView","",parent+"/4",time,"android.widget.TextView",y+82));
        if(media)nodes.put(node("message_image_preview",parent,parent+"/2","","android.widget.ImageView",y+12));
    }
    private static JSONObject snapshot(int id,JSONArray nodes)throws Exception{
        return new JSONObject().put("package",ViberStructure.PKG).put("capture",id)
            .put("captured_ms",1000L*id).put("nodes",nodes);
    }
    private static JSONArray build(JSONObject...captures)throws Exception{
        JSONArray all=new JSONArray();for(JSONObject s:captures)all.put(s);return ViberReview.build(all);
    }
    private static List<JSONObject> messages(JSONArray rows)throws Exception{
        List<JSONObject> out=new ArrayList<>();
        for(int i=0;i<rows.length();i++)if("VIBER_MESSAGE".equals(rows.getJSONObject(i).optString("kind")))out.add(rows.getJSONObject(i));
        return out;
    }
    private static List<String> bodies(List<JSONObject> rows)throws Exception{
        List<String> out=new ArrayList<>();for(JSONObject r:rows)out.add(r.getString("body"));return out;
    }
    private static int countKind(JSONArray rows,String kind)throws Exception{
        int n=0;for(int i=0;i<rows.length();i++)if(kind.equals(rows.getJSONObject(i).optString("kind")))n++;return n;
    }
    @Test public void tc1SingleBoundaryOverlapIsHeldAsideAndRestorable()throws Exception{
        JSONArray a=header(),b=header();
        add(a,0,"A 11","12:01 PM",100,false);add(a,1,"B 22","12:02 PM",200,false);add(a,2,"C 33","12:03 PM",300,false);
        add(b,0,"C 33","12:03 PM",110,false);add(b,1,"D 44","12:04 PM",210,false);add(b,2,"E 55","12:05 PM",310,false);
        JSONArray result=build(snapshot(1,a),snapshot(2,b));List<JSONObject> rows=messages(result);
        assertEquals(Arrays.asList("A 11","B 22","C 33","C 33","D 44","E 55"),bodies(rows));
        JSONObject candidate=null;int possible=0;
        for(JSONObject r:rows)if(r.optBoolean("possible_overlap")){possible++;candidate=r;}
        assertEquals(1,possible);assertFalse(candidate.optBoolean("include"));assertEquals(2,candidate.getInt("capture"));
        assertFalse(candidate.optBoolean("locked_excluded"));
        assertTrue(rows.get(4).optBoolean("include"));assertTrue(rows.get(5).optBoolean("include"));
        BatchLogic.setManualReviewIncluded(candidate,true);
        assertTrue(candidate.optBoolean("include"));assertTrue(candidate.optBoolean("possible_overlap_reviewed"));
        assertEquals("C 33",candidate.getString("original"));
    }
    @Test public void thirdCaptureDoesNotReuseHiddenCandidateAsCanonicalRow()throws Exception{
        JSONArray a=header(),b=header(),c=header();
        add(a,0,"A 11","12:01 PM",100,false);add(a,1,"B 22","12:02 PM",200,false);
        add(b,0,"B 22","12:02 PM",100,false);add(b,1,"C 33","12:03 PM",200,false);
        add(c,0,"B 22","12:02 PM",100,false);add(c,1,"C 33","12:03 PM",200,false);add(c,2,"D 44","12:04 PM",300,false);
        JSONArray result=build(snapshot(1,a),snapshot(2,b),snapshot(3,c));
        List<String> included=new ArrayList<>();
        for(JSONObject r:messages(result))if(r.optBoolean("include"))included.add(r.getString("body"));
        assertEquals(Arrays.asList("A 11","B 22","C 33","D 44"),included);
        assertEquals(1,BatchLogic.pendingOverlapCount(result));
    }
    @Test public void tc2TwoMessageOverlapMergesAndKeepsOrder()throws Exception{
        JSONArray a=header(),b=header();
        add(a,0,"A 11","12:01 PM",100,false);add(a,1,"B 22","12:02 PM",200,false);add(a,2,"C 33","12:03 PM",300,false);
        add(b,0,"B 22","12:02 PM",110,false);add(b,1,"C 33","12:03 PM",210,false);add(b,2,"D 44","12:04 PM",310,false);
        JSONArray result=build(snapshot(1,a),snapshot(2,b));List<JSONObject> rows=messages(result);
        assertEquals(Arrays.asList("A 11","B 22","C 33","D 44"),bodies(rows));
        assertEquals(2,countKind(result,"SCROLL_OVERLAP"));
        assertEquals(0,countKind(result,"MEDIA_EXCLUDED"));
    }
    @Test public void tc3MediaRowsRemainRawAlignmentAnchorsButStayExcludedFromPreview()throws Exception{
        JSONArray a=header(),b=header();
        add(a,0,"A 11","12:01 PM",100,false);add(a,1,"B 22","12:02 PM",200,false);
        add(a,2,"Media 44","12:03 PM",300,true);add(a,3,"C 33","12:04 PM",400,false);
        add(b,0,"Media 44","12:03 PM",110,true);add(b,1,"C 33","12:04 PM",210,false);
        add(b,2,"D 55","12:05 PM",310,false);add(b,3,"E 66","12:06 PM",410,false);
        ViberStructure.Screen first=ViberReview.screen(snapshot(1,a)),second=ViberReview.screen(snapshot(2,b));
        assertEquals(4,first.timeline.size());assertEquals(3,first.messages.size());
        assertEquals(4,second.timeline.size());assertEquals(3,second.messages.size());
        ViberStructure.Match match=ViberStructure.overlap(first,second);
        assertNotNull(match);assertEquals(2,match.count);
        JSONArray result=build(snapshot(1,a),snapshot(2,b));List<JSONObject> rows=messages(result);
        assertEquals(Arrays.asList("A 11","B 22","C 33","D 55","E 66"),bodies(rows));
        assertEquals(1,countKind(result,"MEDIA_EXCLUDED"));
        assertEquals(2,countKind(result,"SCROLL_OVERLAP"));
    }
    @Test public void tc4MissingTimestampBoundaryIsReversibleCandidate()throws Exception{
        JSONArray a=header(),b=header();
        add(a,0,"A 11","10:00 AM",100,false);add(a,1,"B 22","10:01 AM",200,false);add(a,2,"C 33","10:02 AM",300,false);
        add(b,0,"C 33",null,110,false);add(b,1,"D 44","10:03 AM",210,false);add(b,2,"E 55","10:04 AM",310,false);
        JSONArray result=build(snapshot(1,a),snapshot(2,b));List<JSONObject> rows=messages(result);
        assertEquals(6,rows.size());assertEquals(2,rows.stream().filter(r->"C 33".equals(r.optString("body"))).count());
        assertTrue(rows.get(3).optBoolean("unlinked_capture"));
        assertTrue(rows.get(3).optBoolean("possible_overlap"));
        assertFalse(rows.get(3).optBoolean("include"));
        assertEquals(5,rows.stream().filter(r->r.optBoolean("include")).count());
        assertEquals(1,BatchLogic.pendingOverlapCount(result));
        BatchLogic.setManualReviewIncluded(rows.get(3),true);
        assertEquals(6,rows.stream().filter(r->r.optBoolean("include")).count());
    }
    private static void indexed(JSONObject snap,int first,int count,int window)throws Exception{
        JSONArray meta=new JSONArray().put(new JSONObject().put("path","0/1/1")
            .put("view_id",ViberStructure.ID+"conversation_recycler_view").put("window_id",window)
            .put("collection_column_count",1).put("collection_row_count",count));
        ViberStructure.Screen screen=ViberReview.screen(snap);
        for(int i=0;i<screen.timeline.size();i++){
            ViberStructure.Message m=screen.timeline.get(i);
            meta.put(new JSONObject().put("path",CaptureEvidence.parentPath(m.node.path))
                .put("window_id",window).put("collection_row_index",first+i).put("collection_row_span",1)
                .put("collection_column_index",0).put("bounds",new JSONArray().put(0).put(m.node.bounds[1]-5).put(600).put(m.node.bounds[3]+5)));
        }
        snap.put("diagnostic",new JSONObject().put("window_id",window).put("node_metadata_incomplete",false).put("node_metadata",meta));
    }
    @Test public void deviceSixSevenMissingTimeUsesCorroboratedIndexAndRetainsKnownTime()throws Exception{
        JSONArray a=header(),b=header();
        add(a,0,"11 1000","12:06 PM",100,false);add(a,1,"22 1000","12:07 PM",200,false);add(a,2,"33 1000",null,300,false);
        add(b,0,"22 1000","12:07 PM",100,false);add(b,1,"33 1000","12:08 PM",200,false);
        add(b,2,"44 1000","12:08 PM",300,false);add(b,3,"55 1000","12:09 PM",400,false);
        JSONObject x=snapshot(6,a),y=snapshot(7,b);indexed(x,14,30,10);indexed(y,15,30,10);
        JSONArray raw=new JSONArray().put(x).put(y);String before=raw.toString();
        JSONArray rows=ViberReview.build(raw);List<JSONObject> included=new ArrayList<>();
        for(JSONObject row:messages(rows))if(row.optBoolean("include"))included.add(row);
        assertEquals(Arrays.asList("11 1000","22 1000","33 1000","44 1000","55 1000"),bodies(included));
        assertEquals("12:08 PM",included.get(2).getString("sent_time"));
        assertEquals(2,countKind(rows,"SCROLL_OVERLAP"));assertEquals(before,raw.toString());
        indexed(y,15,31,10);assertNull(DeviceOverlapEvidence.viberMissingTime(x,ViberReview.screen(x),y,ViberReview.screen(y)));
        indexed(y,16,30,10);assertNull(DeviceOverlapEvidence.viberMissingTime(x,ViberReview.screen(x),y,ViberReview.screen(y)));
        indexed(y,15,30,11);assertEquals(0,countKind(ViberReview.build(raw),"SCROLL_OVERLAP"));
    }
    // Sanitized measured rectangles from the two device exports; original chat text is not retained.
    private static final String[] FIXTURE_BODIES={"note A","note B","hi","Hi","11 1000","22 1000","33 1000","44 1000","55 1000"};
    private static JSONObject measuredViber(int cap,int first,String[] times,int[][] rects)throws Exception{
        JSONArray nodes=header(),meta=new JSONArray();
        meta.put(new JSONObject().put("path","0/1/1").put("view_id",ViberStructure.ID+"conversation_recycler_view")
            .put("window_id",10).put("collection_column_count",1).put("collection_row_count",30)
            .put("bounds",new JSONArray("[0,298,1220,2472]")));
        for(int i=0;i<rects.length;i++){
            int[] r=rects[i];String p="0/1/1/"+i;
            nodes.put(node("textMessageView","",p+"/1",FIXTURE_BODIES[first-11+i],"android.widget.TextView",r[1])
                .put("bounds",new JSONArray().put(r[0]).put(r[1]).put(r[2]).put(r[3])));
            if(times[i]!=null)nodes.put(node("timestampView","",p+"/4",times[i],"android.widget.TextView",r[1]));
            meta.put(new JSONObject().put("path",p).put("window_id",10).put("collection_row_index",first+i)
                .put("collection_row_span",1).put("collection_column_index",0).put("bounds",new JSONArray()
                .put(0).put(Math.max(298,r[1]-20)).put(1220).put(Math.min(2472,r[3]+20))));
        }
        return snapshot(cap,nodes).put("diagnostic",new JSONObject().put("window_id",10).put("node_metadata_incomplete",false).put("node_metadata",meta));
    }
    private static List<JSONObject> included(JSONArray raw)throws Exception{
        List<JSONObject> out=new ArrayList<>();for(JSONObject r:messages(ViberReview.build(raw)))if(r.optBoolean("include"))out.add(r);return out;
    }
    @Test public void measuredViberExportsReplayFiveAndFourIncluded()throws Exception{
        JSONObject a=measuredViber(6,11,new String[]{"9:38 AM","9:38 AM","8:09 PM","8:09 PM","12:07 PM",null},
            new int[][]{{36,980,747,1037},{36,1094,666,1151},{36,1301,326,1358},{36,1415,334,1472},{36,1677,555,2001},{36,2151,555,2466}});
        JSONObject b=measuredViber(7,15,new String[]{"12:07 PM","12:08 PM","12:08 PM","3:09 PM","3:10 PM"},
            new int[][]{{36,354,555,678},{36,828,555,1143},{36,1293,555,1503},{36,1653,466,1995},{36,2049,535,2364}});
        JSONArray raw=new JSONArray().put(a).put(b);
        assertEquals(Arrays.asList("11 1000","22 1000","33 1000","44 1000","55 1000"),bodies(included(raw)));
        assertEquals("12:08 PM",included(raw).get(1).getString("sent_time"));
        JSONObject c=measuredViber(1,11,new String[]{"9:38 AM","9:38 AM","8:09 PM","8:09 PM",null},
            new int[][]{{36,1431,747,1488},{36,1545,666,1602},{36,1752,326,1809},{36,1866,334,1923},{36,2128,555,2452}});
        JSONObject d=measuredViber(2,12,new String[]{null,"8:09 PM","8:09 PM","12:07 PM","12:08 PM","12:08 PM","3:09 PM"},
            new int[][]{{36,298,666,299},{36,449,326,506},{36,563,334,620},{36,825,555,1149},{36,1299,555,1614},{36,1764,555,1974},{36,2124,466,2466}});
        raw=new JSONArray().put(c).put(d);String before=raw.toString();
        assertEquals(Arrays.asList("11 1000","22 1000","33 1000","44 1000"),bodies(included(raw)));
        assertEquals("12:07 PM",included(raw).get(0).getString("sent_time"));assertEquals(before,raw.toString());
        // A 1px observation not actually at the list edge must not relax the geometry.
        d.getJSONArray("nodes").getJSONObject(1).put("bounds",new JSONArray("[36,310,666,311]"));
        assertNull(DeviceOverlapEvidence.viberMissingTime(c,ViberReview.screen(c),d,ViberReview.screen(d)));
    }
    @Test public void evidenceReportsMissingTimestampAndPreservesReplay()throws Exception{
        JSONArray a=header(),b=header();
        add(a,0,"A 11","10:00 AM",100,false);add(a,1,"B 22","10:01 AM",200,false);add(a,2,"C 33","10:02 AM",300,false);
        add(b,0,"B 22",null,110,false);add(b,1,"C 33","10:02 AM",210,false);add(b,2,"D 44","10:03 AM",310,false);
        JSONArray captures=new JSONArray().put(snapshot(1,a)).put(snapshot(2,b));
        String before=captures.toString(),review=ViberReview.build(captures).toString();
        JSONObject evidence=ViberEvidence.analyze(captures);
        JSONObject screen=evidence.getJSONArray("screens").getJSONObject(1);
        JSONObject missing=screen.getJSONArray("timeline").getJSONObject(0);
        assertTrue(missing.getBoolean("timestamp_missing"));
        assertEquals("",missing.getString("sent_time"));
        assertEquals(0,missing.getJSONArray("timestamp_scopes").getJSONObject(0).getJSONArray("timestamp_candidates").length());
        JSONObject pair=evidence.getJSONArray("adjacent_pairs").getJSONObject(0);
        assertTrue(pair.isNull("strong_match"));
        assertTrue(pair.getJSONArray("text_boundary_candidates").toString().contains("MISSING_TIMESTAMP"));
        assertEquals(before,captures.toString());
        assertEquals(review,ViberReview.build(captures).toString());
    }
    @Test public void tc6PossibleOverlapMustBeExplicitlyReviewedEvenWhenKeptExcluded()throws Exception{
        JSONArray a=header(),b=header();
        add(a,0,"A 11","12:01 PM",100,false);add(a,1,"B 22","12:02 PM",200,false);add(a,2,"C 33","12:03 PM",300,false);
        add(b,0,"C 33","12:03 PM",110,false);add(b,1,"D 44","12:04 PM",210,false);add(b,2,"E 55","12:05 PM",310,false);
        JSONArray result=build(snapshot(1,a),snapshot(2,b));
        JSONObject candidate=null;
        for(int i=0;i<result.length();i++){
            JSONObject row=result.getJSONObject(i);
            if(row.optBoolean("possible_overlap"))candidate=row;
        }
        assertNotNull(candidate);
        assertTrue(BatchLogic.hasUnreviewedPossibleOverlap(result));
        BatchLogic.setManualReviewIncluded(candidate,false);
        assertFalse(candidate.optBoolean("include"));
        assertTrue(candidate.optBoolean("possible_overlap_reviewed"));
        assertFalse(BatchLogic.hasUnreviewedPossibleOverlap(result));
    }
    @Test public void tc5RepeatedIdenticalRowsAreNeverAutoDeleted()throws Exception{
        JSONArray a=header(),b=header();
        add(a,0,"A 11","12:01 PM",100,false);add(a,1,"X 99","12:02 PM",200,false);add(a,2,"X 99","12:02 PM",300,false);
        add(b,0,"X 99","12:02 PM",110,false);add(b,1,"D 44","12:03 PM",210,false);
        JSONArray result=build(snapshot(1,a),snapshot(2,b));List<JSONObject> rows=messages(result);
        assertEquals(5,rows.size());assertEquals(3,rows.stream().filter(r->"X 99".equals(r.optString("body"))).count());
        assertEquals(0,rows.stream().filter(r->r.optBoolean("possible_overlap")).count());
        assertTrue(rows.get(3).optBoolean("unlinked_capture"));
    }
}
