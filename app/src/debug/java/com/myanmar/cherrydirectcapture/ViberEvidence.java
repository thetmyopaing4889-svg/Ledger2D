package com.myanmar.cherrydirectcapture;

import org.json.*;
import java.util.*;

/** Debug-only observations. Never changes capture input, review decisions or occurrence identity. */
final class ViberEvidence {
    private static JSONObject match(ViberStructure.Match m)throws JSONException {
        return m==null?null:new JSONObject().put("old_start",m.oldStart).put("new_start",m.newStart).put("count",m.count);
    }
    private static Object matchOrNull(ViberStructure.Match m)throws JSONException{return m==null?JSONObject.NULL:match(m);}
    private static String source(JSONObject snap,int index)throws JSONException{return snap.getLong("capture")+":"+(index+1);}
    private static JSONArray scopes(JSONObject snap,ViberStructure.Message m)throws JSONException{
        JSONArray raw=snap.getJSONArray("nodes"),result=new JSONArray();
        String scope=CaptureEvidence.parentPath(m.node.path);
        for(int level=0;level<2;level++,scope=CaptureEvidence.parentPath(scope)){
            boolean valid=!scope.isEmpty()&&scope.split("/").length>=4;
            int bodies=0;JSONArray times=new JSONArray();
            if(valid)for(int i=0;i<raw.length();i++){
                JSONObject n=raw.getJSONObject(i);
                if(!n.optString("path").startsWith(scope+"/"))continue;
                String id=n.optString("view_id");
                if((ViberStructure.ID+"textMessageView").equals(id))bodies++;
                if((ViberStructure.ID+"timestampView").equals(id)){
                    String text=n.optString("text");
                    times.put(new JSONObject().put("source",source(snap,i)).put("text",text)
                        .put("valid_time_label",CaptureTextReview.kind(text,"")==CaptureTextReview.Kind.POSSIBLE_TIME));
                }
            }
            result.put(new JSONObject().put("scope",scope).put("valid_scope",valid)
                .put("message_count",bodies).put("timestamp_candidates",times));
            if(!valid||bodies!=1||times.length()>0)break;
        }
        return result;
    }
    private static int frequency(List<ViberStructure.Message> list,ViberStructure.Message m,boolean strong){
        int count=0;
        for(ViberStructure.Message a:list)if(strong?a.same(m):a.node.text.equals(m.node.text))count++;
        return count;
    }
    // Describes text-matching boundary candidates, not actual engine decisions.
    // The actual strong/single result and independent final replay are exported separately.
    private static JSONObject candidate(List<ViberStructure.Message> a,List<ViberStructure.Message> b,
            int i,int j,int n,boolean forward)throws JSONException{
        for(int k=0;k<n;k++)if(a.get(i+k).node.text.trim().isEmpty()||
                !a.get(i+k).node.text.equals(b.get(j+k).node.text))return null;
        Set<String> keys=new HashSet<>();Set<String> issues=new LinkedHashSet<>();
        JSONArray missing=new JSONArray();Integer shift=null;
        for(int k=0;k<n;k++){
            ViberStructure.Message x=a.get(i+k),y=b.get(j+k);
            if(x.time.isEmpty()||y.time.isEmpty()){
                issues.add("MISSING_TIMESTAMP");missing.put(k);
            }else if(!x.time.equals(y.time))issues.add("TIMESTAMP_CONFLICT");
            if(n>=2){
                if(!keys.add(x.key())||frequency(a,x,true)!=1||frequency(b,y,true)!=1)issues.add("NON_UNIQUE_STRONG_KEY");
                int[] p=x.node.bounds,q=y.node.bounds;
                if(!OverlapEvidence.sameShape(p,q))issues.add("SHAPE_OR_BOUNDS");
                if(OverlapEvidence.valid(p)&&OverlapEvidence.valid(q)){
                    int dy=q[1]-p[1];if(shift==null)shift=dy;else if(Math.abs(shift-dy)>4)issues.add("SHIFT_INCONSISTENT");
                }
            }else{
                if(!x.eligible||!y.eligible)issues.add("INELIGIBLE_SINGLE");
                if(frequency(a,x,false)!=1||frequency(b,y,false)!=1)issues.add("NON_UNIQUE_BODY");
                if(!OverlapEvidence.edgeGeometry(x.node.bounds,y.node.bounds,forward,a.size()==1&&b.size()==1))issues.add("SINGLE_EDGE_GEOMETRY");
            }
        }
        JSONArray reasons=new JSONArray();for(String issue:issues)reasons.put(issue);
        return new JSONObject().put("old_start",i).put("new_start",j).put("count",n)
            .put("forward",forward).put("observed_issues",reasons).put("missing_timestamp_offsets",missing);
    }
    static JSONObject analyze(JSONArray captures)throws JSONException{
        JSONArray screens=new JSONArray(),pairs=new JSONArray();
        ViberStructure.Screen previous=null;JSONObject prevSnap=null;
        for(int c=0;c<captures.length();c++){
            JSONObject snap=captures.getJSONObject(c);
            if(!ViberStructure.PKG.equals(snap.optString("package")))throw new IllegalArgumentException("Viber snapshots only");
            ViberStructure.Screen screen=ViberReview.screen(snap);
            JSONArray timeline=new JSONArray();
            for(ViberStructure.Message m:screen.timeline){
                JSONObject raw=snap.getJSONArray("nodes").getJSONObject(m.node.index);
                timeline.put(new JSONObject().put("source",source(snap,m.node.index))
                    .put("path",m.node.path).put("sent_time",m.time).put("timestamp_missing",m.time.isEmpty())
                    .put("eligible",m.eligible).put("bounds",raw.optJSONArray("bounds"))
                    .put("node_unique_id",raw.optString("node_unique_id")).put("timestamp_scopes",scopes(snap,m)));
            }
            screens.put(new JSONObject().put("capture",snap.getLong("capture"))
                .put("title",screen.title).put("timeline",timeline));
            if(previous!=null){
                JSONArray candidates=new JSONArray();
                int max=Math.min(200,Math.min(previous.timeline.size(),screen.timeline.size()));
                // Bounded diagnostic work; actual engine calls are authoritative.
                boolean truncated=false;
                for(int n=1;n<=max;n++){
                    if(candidates.length()>=20){truncated=true;break;}
                    JSONObject f=candidate(previous.timeline,screen.timeline,previous.timeline.size()-n,0,n,true);
                    if(f!=null)candidates.put(f);
                    if(previous.timeline.size()!=n||screen.timeline.size()!=n){
                        JSONObject r=candidate(previous.timeline,screen.timeline,0,screen.timeline.size()-n,n,false);
                        if(r!=null)candidates.put(r);
                    }
                }
                ViberStructure.Match strong=ViberStructure.overlap(previous,screen);
                ViberStructure.Match single=ViberStructure.singleOverlapCandidate(previous,screen);
                pairs.put(new JSONObject().put("old_capture",prevSnap.getLong("capture"))
                    .put("new_capture",snap.getLong("capture"))
                    .put("same_nonempty_title",!previous.title.isEmpty()&&previous.title.equals(screen.title))
                    .put("strong_match",strong==null?JSONObject.NULL:match(strong))
                    .put("indexed_clip_match",matchOrNull(DeviceOverlapEvidence.viberMissingTime(prevSnap,previous,snap,screen)))
                    .put("single_candidate",single==null?JSONObject.NULL:match(single))
                    .put("text_boundary_candidates",candidates).put("candidates_truncated",truncated));
            }
            previous=screen;prevSnap=snap;
        }
        return new JSONObject().put("screens",screens).put("adjacent_pairs",pairs)
            .put("note","Pair results are engine pre-placement probes; final engine_replay includes canonical placement and filters. Missing metadata is unknown. Candidate issues are explanatory observations, not identity proof.");
    }
    private ViberEvidence(){}
}
