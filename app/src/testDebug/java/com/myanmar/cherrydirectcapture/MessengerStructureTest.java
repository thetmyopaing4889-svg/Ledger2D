package com.myanmar.cherrydirectcapture;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(application=android.app.Application.class,sdk=33,manifest=Config.NONE)
public class MessengerStructureTest{
    private JSONObject n(String label,String path,int top,int bottom)throws Exception{
        return new JSONObject().put("label",label).put("path",path).put("bounds",new JSONArray().put(10).put(top).put(100).put(bottom));
    }
    private JSONArray base()throws Exception{
        return new JSONArray().put(n("Demo"+MessengerStructure.HEADER,"0/1/0",10,50))
            .put(n("","0/1/2",700,750).put("composer",true));
    }
    @Test public void extractsOnlyScopedWrapperAndPreservesMultiline()throws Exception{
        String body="Sample, one\n\nSample two";
        JSONArray a=base().put(n("Sender, "+body+MessengerStructure.TAIL,"0/1/1/0",100,200))
            .put(n("Search","0/1/1/1",201,220))
            .put(n("Other, unrelated"+MessengerStructure.TAIL,"0/2/1",100,200))
            .put(n("Back","0/1/1/2",250,260))
            .put(n("Sender, "+body+MessengerStructure.TAIL,"0/1/1/3",300,400));
        MessengerStructure.Result x=MessengerStructure.filter(a,0,0,500,800);
        assertEquals("scoped candidates",x.reason);assertEquals(2,x.messages.length());
        assertEquals(body,x.messages.getJSONObject(0).getString("text"));
        assertEquals("Demo",x.messages.getJSONObject(0).getString("chat_title"));
        JSONArray raw=new JSONArray().put(new JSONObject().put("package",MessengerStructure.PKG).put("capture",1).put("nodes",x.messages));
        JSONArray review=MessengerStructure.review(raw);assertEquals(2,review.length());
        assertTrue(review.getJSONObject(0).getBoolean("include"));
        assertTrue(review.getJSONObject(1).getBoolean("include"));
        assertFalse(review.getJSONObject(1).getBoolean("repeat"));
        assertFalse(MessengerStructure.requiresManualAcknowledgement(raw,review));
        assertFalse(review.getJSONObject(1).getBoolean("unlinked_capture"));
        assertEquals(body,review.getJSONObject(1).getString("body"));
    }
    @Test public void singleRowOverlapIsHiddenAndRestorableWithoutLosingSource()throws Exception{
        JSONArray one=base().put(n("Sender, first"+MessengerStructure.TAIL,"0/1/1/0",100,200));
        MessengerStructure.Result a=MessengerStructure.filter(one,0,0,500,800);
        JSONArray raw=new JSONArray()
            .put(new JSONObject().put("capture",1).put("package",MessengerStructure.PKG).put("nodes",a.messages))
            .put(new JSONObject().put("capture",2).put("package",MessengerStructure.PKG).put("nodes",a.messages));
        assertTrue(MessengerStructure.validBatch(raw));
        JSONArray rows=MessengerStructure.review(raw);
        assertEquals(2,rows.length());
        assertTrue(rows.getJSONObject(0).getBoolean("include"));
        JSONObject possible=rows.getJSONObject(1);
        assertFalse(possible.getBoolean("include"));
        assertTrue(possible.getBoolean("possible_overlap"));
        assertTrue(MessengerStructure.requiresManualAcknowledgement(raw,rows));
        BatchLogic.setManualReviewIncluded(possible,true);
        assertTrue(possible.getBoolean("include"));
        assertTrue(possible.getBoolean("possible_overlap_reviewed"));
        JSONArray mixed=new JSONArray(raw.toString());
        mixed.getJSONObject(1).getJSONArray("nodes").getJSONObject(0).put("chat_title","Different chat");
        assertFalse(MessengerStructure.validBatch(mixed));
    }
    @Test public void distinctMessagesAcrossSnapshotsStillRequireOrderAcknowledgement()throws Exception{
        JSONArray one=base().put(n("Sender, first"+MessengerStructure.TAIL,"0/1/1/0",100,200));
        JSONArray two=base().put(n("Sender, second"+MessengerStructure.TAIL,"0/1/1/0",100,200));
        MessengerStructure.Result a=MessengerStructure.filter(one,0,0,500,800);
        MessengerStructure.Result b=MessengerStructure.filter(two,0,0,500,800);
        JSONArray raw=new JSONArray()
            .put(new JSONObject().put("capture",1).put("package",MessengerStructure.PKG).put("nodes",a.messages))
            .put(new JSONObject().put("capture",2).put("package",MessengerStructure.PKG).put("nodes",b.messages));
        JSONArray rows=MessengerStructure.review(raw);
        assertEquals(2,rows.length());
        assertTrue(rows.getJSONObject(0).getBoolean("include"));
        assertTrue(rows.getJSONObject(1).getBoolean("include"));
        assertFalse(rows.getJSONObject(1).getBoolean("repeat"));
        assertTrue(rows.getJSONObject(0).getBoolean("unlinked_capture"));
        assertTrue(rows.getJSONObject(1).getBoolean("unlinked_capture"));
        assertTrue(MessengerStructure.requiresManualAcknowledgement(raw,rows));
    }
    private JSONObject snapshot(int capture,String[] bodies,int top)throws Exception{
        JSONArray screen=base();
        for(int i=0;i<bodies.length;i++)screen.put(n("Sender, "+bodies[i]+MessengerStructure.TAIL,"0/1/1/"+i,top+i*50,top+i*50+40));
        return new JSONObject().put("capture",capture).put("package",MessengerStructure.PKG)
            .put("nodes",MessengerStructure.filter(screen,0,0,500,800).messages);
    }
    private JSONObject snapshotWithBounds(int capture,String[] bodies,int[] tops,int[] bottoms)throws Exception{
        if(bodies.length!=tops.length||bodies.length!=bottoms.length)throw new IllegalArgumentException("bounds length");
        JSONArray screen=base();
        for(int i=0;i<bodies.length;i++)screen.put(n("Sender, "+bodies[i]+MessengerStructure.TAIL,"0/1/1/"+i,tops[i],bottoms[i]));
        return new JSONObject().put("capture",capture).put("package",MessengerStructure.PKG)
            .put("nodes",MessengerStructure.filter(screen,0,0,500,800).messages);
    }
    @Test public void joinsForwardBackwardAndRepeatedScreensWithoutDuplicating()throws Exception{
        JSONArray raw=new JSONArray().put(snapshot(1,new String[]{"A","B","C","D"},100))
            .put(snapshot(2,new String[]{"C","D","E","F"},100))
            .put(snapshot(3,new String[]{"A","B","C","D"},100))
            .put(snapshot(4,new String[]{"A","B","C","D"},100));
        JSONArray rows=MessengerStructure.review(raw);
        assertEquals(6,rows.length());
        for(int i=0;i<6;i++){assertEquals(String.valueOf((char)('A'+i)),rows.getJSONObject(i).getString("body"));assertTrue(rows.getJSONObject(i).getBoolean("include"));}
        assertFalse(MessengerStructure.requiresManualAcknowledgement(raw,rows));
    }
    @Test public void joinsTwoRowOverlapWhenScreenBoundsAndRowHeightsChange()throws Exception{
        JSONObject first=snapshotWithBounds(1,new String[]{"A","B","C"},new int[]{100,170,245},new int[]{140,220,285});
        JSONObject second=snapshotWithBounds(2,new String[]{"B","C","D","E"},new int[]{80,140,230,310},new int[]{130,215,280,360});
        JSONArray a=first.getJSONArray("nodes"),b=second.getJSONArray("nodes");
        // Stable source IDs strengthen the B/C anchors, while geometry deliberately differs.
        a.getJSONObject(1).put("node_unique_id","message-B");
        a.getJSONObject(2).put("node_unique_id","message-C");
        b.getJSONObject(0).put("node_unique_id","message-B");
        b.getJSONObject(1).put("node_unique_id","message-C");
        JSONArray raw=new JSONArray().put(first).put(second);
        JSONArray rows=MessengerStructure.review(raw);
        assertEquals(5,rows.length());
        for(int i=0;i<5;i++){
            assertEquals(String.valueOf((char)('A'+i)),rows.getJSONObject(i).getString("body"));
            assertTrue(rows.getJSONObject(i).getBoolean("include"));
            assertFalse(rows.getJSONObject(i).getBoolean("unlinked_capture"));
        }
        assertFalse(MessengerStructure.requiresManualAcknowledgement(raw,rows));
    }
    @Test public void preservesSnapshotsWhenSharedUniqueIdsConflict()throws Exception{
        JSONObject first=snapshot(1,new String[]{"A","B","C"},100);
        JSONObject second=snapshot(2,new String[]{"B","C","D","E"},100);
        JSONArray a=first.getJSONArray("nodes"),b=second.getJSONArray("nodes");
        a.getJSONObject(1).put("node_unique_id","old-B");
        a.getJSONObject(2).put("node_unique_id","old-C");
        b.getJSONObject(0).put("node_unique_id","new-B");
        b.getJSONObject(1).put("node_unique_id","new-C");
        JSONArray raw=new JSONArray().put(first).put(second);
        JSONArray rows=MessengerStructure.review(raw);
        assertEquals(7,rows.length());
        String[] expected={"A","B","C","B","C","D","E"};
        for(int i=0;i<expected.length;i++)assertEquals(expected[i],rows.getJSONObject(i).getString("body"));
        assertTrue(rows.getJSONObject(3).getBoolean("unlinked_capture"));
        assertTrue(rows.getJSONObject(4).getBoolean("unlinked_capture"));
        assertTrue(MessengerStructure.requiresManualAcknowledgement(raw,rows));
    }
    @Test public void joinsBackwardTwoRowOverlapWhenScreenBoundsChange()throws Exception{
        JSONObject first=snapshotWithBounds(1,new String[]{"C","D","E"},new int[]{220,300,380},new int[]{270,350,430});
        JSONObject second=snapshotWithBounds(2,new String[]{"A","B","C","D"},new int[]{100,160,245,330},new int[]{140,210,300,370});
        JSONArray raw=new JSONArray().put(first).put(second);
        JSONArray rows=MessengerStructure.review(raw);
        assertEquals(5,rows.length());
        for(int i=0;i<5;i++){
            assertEquals(String.valueOf((char)('A'+i)),rows.getJSONObject(i).getString("body"));
            assertTrue(rows.getJSONObject(i).getBoolean("include"));
            assertFalse(rows.getJSONObject(i).getBoolean("unlinked_capture"));
        }
        assertFalse(MessengerStructure.requiresManualAcknowledgement(raw,rows));
    }
    @Test public void returningToEarlierScreenWithChangedBoundsDoesNotDuplicateRows()throws Exception{
        JSONArray raw=new JSONArray()
            .put(snapshotWithBounds(1,new String[]{"A","B","C"},new int[]{100,170,245},new int[]{140,220,285}))
            .put(snapshotWithBounds(2,new String[]{"B","C","D"},new int[]{80,140,230},new int[]{130,215,280}))
            .put(snapshotWithBounds(3,new String[]{"A","B","C"},new int[]{130,210,295},new int[]{170,260,335}));
        JSONArray rows=MessengerStructure.review(raw);
        assertEquals(4,rows.length());
        String[] expected={"A","B","C","D"};
        for(int i=0;i<expected.length;i++){
            assertEquals(expected[i],rows.getJSONObject(i).getString("body"));
            assertTrue(rows.getJSONObject(i).getBoolean("include"));
            assertFalse(rows.getJSONObject(i).getBoolean("unlinked_capture"));
        }
        assertFalse(MessengerStructure.requiresManualAcknowledgement(raw,rows));
    }
    @Test public void prependsOlderScreenInChatOrder()throws Exception{
        JSONArray raw=new JSONArray().put(snapshot(1,new String[]{"C","D","E","F"},100))
            .put(snapshot(2,new String[]{"A","B","C","D"},100));
        JSONArray rows=MessengerStructure.review(raw);assertEquals(6,rows.length());
        for(int i=0;i<6;i++)assertEquals(String.valueOf((char)('A'+i)),rows.getJSONObject(i).getString("body"));
    }
    private JSONObject devicePane(JSONObject snap,int window)throws Exception{
        JSONArray dump=new JSONArray().put(n("Demo"+MessengerStructure.HEADER,"0/1/0",10,50)
            .put("label_kind","HEADER").put("window_id",window))
            .put(n("","0/1/2",700,750).put("composer",true))
            .put(new JSONObject().put("path","0/1/1").put("bounds",new JSONArray().put(0).put(50).put(500).put(690)));
        return snap.put("diagnostic",new JSONObject().put("node_dump",dump).put("node_dump_truncated",false));
    }
    @Test public void deviceFifteenSixteenSeventeenClippedCandidateIsVisibleAndIndependent()throws Exception{
        for(int clipHeight:new int[]{153,100}){
            JSONObject a=devicePane(snapshotWithBounds(15,new String[]{"A"},new int[]{690-clipHeight},new int[]{690}),10);
            JSONObject b=devicePane(snapshotWithBounds(16,new String[]{"A","B"},new int[]{350,520},new int[]{512,690}),10);
            JSONObject c=devicePane(snapshotWithBounds(17,new String[]{"A","B","C","D","E"},
                new int[]{100,270,450,510,570},new int[]{262,440,490,550,610}),10);
            JSONArray raw=new JSONArray().put(a).put(b).put(c);String before=raw.toString();
            JSONArray rows=MessengerStructure.review(raw);assertEquals(6,rows.length());
            JSONObject candidate=rows.getJSONObject(1);
            assertTrue(candidate.getBoolean("include"));assertTrue(candidate.getBoolean("clip_overlap_candidate"));
            assertEquals("15:1",candidate.getString("overlap_of"));
            assertEquals("17:1",candidate.getJSONArray("overlap_sources").getString(0));
            assertFalse(rows.getJSONObject(0).has("overlap_sources"));
            assertEquals(before,raw.toString());assertTrue(MessengerStructure.requiresManualAcknowledgement(raw,rows));
            BatchLogic.setManualReviewIncluded(candidate,false);int included=0;
            for(int i=0;i<rows.length();i++)if(rows.getJSONObject(i).getBoolean("include"))included++;
            assertEquals(5,included);BatchLogic.setManualReviewIncluded(candidate,true);
            assertTrue(candidate.getBoolean("include"));
        }
    }
    @Test public void clippingDoesNotRelaxInteriorOrDifferentWindow()throws Exception{
        JSONObject a=devicePane(snapshotWithBounds(1,new String[]{"A"},new int[]{490},new int[]{590}),10);
        JSONObject b=devicePane(snapshotWithBounds(2,new String[]{"A","B"},new int[]{350,520},new int[]{512,690}),10);
        JSONArray raw=new JSONArray().put(a).put(b);
        assertFalse(MessengerStructure.review(raw).getJSONObject(1).optBoolean("clip_overlap_candidate"));
        a=devicePane(snapshotWithBounds(1,new String[]{"A"},new int[]{590},new int[]{690}),11);
        raw=new JSONArray().put(a).put(b);
        assertFalse(MessengerStructure.review(raw).getJSONObject(1).optBoolean("clip_overlap_candidate"));
    }
    @Test public void sameTextAtDifferentMessageGeometryIsPreserved()throws Exception{
        JSONArray one=base().put(n("Sender, same message"+MessengerStructure.TAIL,"0/1/1/0",100,180));
        JSONArray two=base().put(n("Sender, same message"+MessengerStructure.TAIL,"0/1/1/0",220,300));
        MessengerStructure.Result a=MessengerStructure.filter(one,0,0,500,800);
        MessengerStructure.Result b=MessengerStructure.filter(two,0,0,500,800);
        JSONArray raw=new JSONArray()
            .put(new JSONObject().put("capture",1).put("package",MessengerStructure.PKG).put("nodes",a.messages))
            .put(new JSONObject().put("capture",2).put("package",MessengerStructure.PKG).put("nodes",b.messages));
        JSONArray rows=MessengerStructure.review(raw);
        assertEquals(2,rows.length());
        assertTrue(rows.getJSONObject(0).getBoolean("include"));
        assertTrue(rows.getJSONObject(1).getBoolean("include"));
        assertTrue(rows.getJSONObject(1).getBoolean("repeat"));
        assertTrue(MessengerStructure.requiresManualAcknowledgement(raw,rows));
    }
    @Test public void acceptsWhitespaceAndTrailingPeriodInAccessibilityLabels()throws Exception{
        JSONArray a=base();
        a.getJSONObject(0).put("label","Demo"+MessengerStructure.HEADER+".  ");
        a.put(n("Sender, Hello world."+MessengerStructure.TAIL+".  ","0/1/1/0",100,180));
        MessengerStructure.Result result=MessengerStructure.filter(a,0,0,500,800);
        assertEquals(1,result.messages.length());
        assertEquals("Hello world.",result.messages.getJSONObject(0).getString("text"));
        assertEquals("Demo",result.title);
        String plain="Sender, Hello world."+MessengerStructure.TAIL;
        assertEquals(plain,MessengerStructure.relevantLabel(plain,plain+".  "));
    }
    @Test public void scrolledSingleBoundaryMatchesDeviceDuplicateWithoutLosingSource()throws Exception{
        String body="CHERRY_TEST_C\n78.90\n1000 + 2000";
        JSONArray raw=new JSONArray().put(snapshot(1,new String[]{"CHERRY_TEST_A","CHERRY_TEST_B",body},100))
            .put(snapshot(2,new String[]{body,"D"},100));
        JSONArray rows=MessengerStructure.review(raw);
        assertEquals(5,rows.length());
        assertEquals(body,rows.getJSONObject(2).getString("body"));
        assertEquals(body,rows.getJSONObject(3).getString("body"));
        assertFalse(rows.getJSONObject(3).getBoolean("include"));
        assertEquals(1,BatchLogic.pendingOverlapCount(rows));
        assertTrue(rows.getJSONObject(4).getBoolean("include"));
        BatchLogic.setManualReviewIncluded(rows.getJSONObject(3),true);
        assertTrue(rows.getJSONObject(3).getBoolean("include"));
        assertEquals(0,BatchLogic.pendingOverlapCount(rows));
    }
    @Test public void reverseSingleBoundaryKeepsCorrectPreviewOrder()throws Exception{
        JSONArray raw=new JSONArray().put(snapshot(1,new String[]{"C","D"},100))
            .put(snapshot(2,new String[]{"A","B","C"},100));
        JSONArray rows=MessengerStructure.review(raw);
        java.util.List<String> included=new java.util.ArrayList<>();
        for(int i=0;i<rows.length();i++)if(rows.getJSONObject(i).getBoolean("include"))included.add(rows.getJSONObject(i).getString("body"));
        assertEquals(java.util.Arrays.asList("A","B","C","D"),included);
        assertEquals(1,BatchLogic.pendingOverlapCount(rows));
    }
    @Test public void returningToEarlierScreenAfterSingleBoundaryDoesNotMultiplyRows()throws Exception{
        JSONArray raw=new JSONArray().put(snapshot(1,new String[]{"A","B","C"},100))
            .put(snapshot(2,new String[]{"C","D"},100))
            .put(snapshot(3,new String[]{"A","B","C"},100));
        JSONArray rows=MessengerStructure.review(raw);
        java.util.List<String> included=new java.util.ArrayList<>();
        for(int i=0;i<rows.length();i++)if(rows.getJSONObject(i).getBoolean("include"))included.add(rows.getJSONObject(i).getString("body"));
        assertEquals(java.util.Arrays.asList("A","B","C","D"),included);
        assertEquals(1,BatchLogic.pendingOverlapCount(rows));
    }
    @Test public void ambiguousRepeatedTextIsNotSilentlyDiscarded()throws Exception{
        JSONArray raw=new JSONArray().put(snapshot(1,new String[]{"A","A","B"},100))
            .put(snapshot(2,new String[]{"A","B","C"},100));
        JSONArray rows=MessengerStructure.review(raw);
        assertEquals(6,rows.length());assertTrue(MessengerStructure.requiresManualAcknowledgement(raw,rows));
    }
    @Test public void excludesMediaAndLinksButPreservesPlainMessages()throws Exception{
        JSONArray a=base().put(n("Sender, 12/34\nနမူနာ"+MessengerStructure.TAIL,"0/1/1/0",100,130))
            .put(n("Sender, https://www.facebook.com/example"+MessengerStructure.TAIL,"0/1/1/1",140,160))
            .put(n("Forward post, title"+MessengerStructure.TAIL,"0/1/1/2",170,190))
            .put(n("Sender, Voice message"+MessengerStructure.TAIL,"0/1/1/3",200,230))
            .put(n("Sender, Sent a video"+MessengerStructure.TAIL,"0/1/1/4",240,260))
            .put(n("Sender, Example video review tomorrow"+MessengerStructure.TAIL,"0/1/1/5",270,290))
            .put(n("Sender, text\nhttps://example.org/video"+MessengerStructure.TAIL,"0/1/1/6",300,340));
        MessengerStructure.Result x=MessengerStructure.filter(a,0,0,500,800);
        assertEquals(2,x.messages.length());assertEquals(5,x.excludedMedia);
        assertEquals("12/34\nနမူနာ",x.messages.getJSONObject(0).getString("text"));
        assertEquals("Example video review tomorrow",x.messages.getJSONObject(1).getString("text"));
    }
    @Test public void excludesCaptionWhenSameMessageWrapperContainsMediaNode()throws Exception{
        JSONArray a=base().put(n("Sender, Caption with a photo"+MessengerStructure.TAIL,"0/1/1/0",100,180))
            .put(new JSONObject().put("media_node",true).put("path","0/1/1/0/1")
                .put("bounds",new JSONArray().put(20).put(110).put(90).put(160)))
            .put(n("Sender, Plain number 12/34"+MessengerStructure.TAIL,"0/1/1/2",220,280));
        MessengerStructure.Result x=MessengerStructure.filter(a,0,0,500,800);
        assertEquals(1,x.messages.length());assertEquals(1,x.excludedMedia);
        assertEquals("Plain number 12/34",x.messages.getJSONObject(0).getString("text"));
    }
    @Test public void excludesMediaCaptionWhenTheCandidateItselfHasMediaParent()throws Exception{
        String parent="com.facebook.orca:id/message_media_container";
        JSONArray a=base().put(n("Sender, Video"+MessengerStructure.TAIL,"0/1/1/0/1",100,180)
            .put("view_id","com.facebook.orca:id/textMessageView").put("class","android.widget.TextView")
            .put("parent_id",parent).put("parent_class","android.widget.FrameLayout"));
        MessengerStructure.Result x=MessengerStructure.filter(a,0,0,500,800);
        assertEquals(0,x.messages.length());assertEquals(1,x.excludedMedia);
    }
    @Test public void mediaMarkerOnHigherChatAncestorDoesNotSuppressUnrelatedPlainMessage()throws Exception{
        JSONArray a=base()
            .put(n("Sender, plain number 12/34"+MessengerStructure.TAIL,"0/1/1/0/1",100,180))
            .put(new JSONObject().put("media_node",true).put("path","0/1/1")
                .put("bounds",new JSONArray().put(10).put(100).put(100).put(180)));
        MessengerStructure.Result x=MessengerStructure.filter(a,0,0,500,800);
        assertEquals(1,x.messages.length());assertEquals("plain number 12/34",x.messages.getJSONObject(0).getString("text"));
    }
    @Test public void excludesSiblingMediaNodeEvenWhenPartiallyClippedButKeepsPlainVideoWord()throws Exception{
        String parent="com.facebook.orca:id/message_item";
        JSONArray a=base()
            .put(n("Sender, Caption attached to image"+MessengerStructure.TAIL,"0/1/1/0/1",100,180)
                .put("parent_id",parent))
            .put(new JSONObject().put("media_node",true).put("path","0/1/1/0/2")
                .put("parent_id",parent).put("bounds",new JSONArray().put(490).put(110).put(520).put(160)))
            .put(n("Sender, Video"+MessengerStructure.TAIL,"0/1/1/1/1",220,260)
                .put("parent_id",parent));
        MessengerStructure.Result x=MessengerStructure.filter(a,0,0,500,800);
        assertEquals(1,x.messages.length());assertEquals("Video",x.messages.getJSONObject(0).getString("text"));
        assertEquals(1,x.excludedMedia);
    }
    @Test public void rejectsAmbiguousAndOldGenericData()throws Exception{
        JSONArray a=base().put(n("Sender, sample"+MessengerStructure.TAIL,"0/1/1/0",100,200))
            .put(n("Sender, sample"+MessengerStructure.TAIL,"0/1/1/0/1",100,200));
        assertEquals(0,MessengerStructure.filter(a,0,0,500,800).messages.length());
        assertEquals(0,MessengerStructure.filter(new JSONArray().put(n("Sender, sample"+MessengerStructure.TAIL,"0/1/1",100,200)),0,0,500,800).messages.length());
        JSONArray raw=new JSONArray().put(new JSONObject().put("package",MessengerStructure.PKG).put("capture",1).put("nodes",a));
        assertFalse(MessengerStructure.validBatch(raw));
        assertEquals(0,MessengerStructure.review(raw).length());
        assertFalse(MessengerStructure.previewSupported("com.whatsapp"));
    }
}
