package com.myanmar.cherrydirectcapture;
import org.json.*;
import java.util.*;
import com.myanmar.ledger2d.feature.main.DirectEntryTextPolicy;
final class ViberReview {
    static boolean supported(JSONArray captures){
        if(captures.length()==0)return false;
        for(int i=0;i<captures.length();i++)if(!ViberStructure.PKG.equals(captures.optJSONObject(i).optString("package")))return false;
        return true;
    }
    static ViberStructure.Screen screen(JSONObject snap)throws JSONException{
        JSONArray nodes=snap.getJSONArray("nodes");List<ViberStructure.Node> list=new ArrayList<>();
        for(int i=0;i<nodes.length();i++){
            JSONObject n=nodes.getJSONObject(i);JSONArray b=n.optJSONArray("bounds");int[] bounds=new int[b==null?0:b.length()];
            for(int k=0;k<bounds.length;k++)bounds[k]=b.optInt(k);
            list.add(new ViberStructure.Node(i,n.optString("view_id",""),n.optString("parent_id",""),n.optString("path",""),n.optString("text",""),n.optString("description",""),n.optString("class",""),n.optString("parent_class",""),bounds));
        }return ViberStructure.parse(list);
    }
    static String suggestedChat(JSONArray captures)throws JSONException{
        if(!supported(captures))return "";
        String title=null;
        for(int i=0;i<captures.length();i++){String t=screen(captures.getJSONObject(i)).title;if(t.isEmpty()||title!=null&&!title.equals(t))return "";title=t;}
        return title==null?"":title;
    }
    static boolean mixedChats(JSONArray captures)throws JSONException{
        if(!supported(captures))return false;
        Set<String> titles=new HashSet<>();
        for(int i=0;i<captures.length();i++){String t=screen(captures.getJSONObject(i)).title;if(!t.isEmpty())titles.add(t);}
        return titles.size()>1;
    }
    static JSONArray build(JSONArray captures)throws JSONException{
        List<JSONObject> active=new ArrayList<>(),hidden=new ArrayList<>();
        BatchLogic.PendingRows pending=new BatchLogic.PendingRows();
        ViberStructure.Screen previous=null;JSONObject prevSnap=null;List<JSONObject> prevRows=new ArrayList<>();
        for(int c=0;c<captures.length();c++){
            JSONObject snap=captures.getJSONObject(c);ViberStructure.Screen screen=screen(snap);
            JSONArray nodes=snap.getJSONArray("nodes");List<JSONObject> next=new ArrayList<>();Set<Integer> used=new HashSet<>();
            for(ViberStructure.Message m:screen.timeline){
                JSONObject row=row(snap,nodes.getJSONObject(m.node.index),m.node.index);
                row.put("kind",m.eligible?"VIBER_MESSAGE":"MEDIA_EXCLUDED");
                row.put("include",m.eligible);row.put("sent_time",m.time);
                row.put("chat_hint",screen.title);
                if(!m.eligible)row.put("locked_excluded",true);
                next.add(row);used.add(m.node.index);
            }
            boolean scopeConflict=DeviceOverlapEvidence.windowConflict(prevSnap,snap);
            ViberStructure.Match match=previous==null||scopeConflict?null:ViberStructure.overlap(previous,screen);
            if(match==null&&previous!=null&&!scopeConflict)match=DeviceOverlapEvidence.viberMissingTime(prevSnap,previous,snap,screen);
            boolean hadStrongMatch=match!=null;
            // Align the raw message timeline first. Filtered media rows remain anchors only.
            int anchor=-1;
            if(match!=null){
                anchor=active.indexOf(prevRows.get(match.oldStart));
                if(anchor<0||anchor+match.count>active.size())match=null;
                else{
                    for(int k=0;k<match.count;k++){
                        JSONObject prior=active.get(anchor+k),fresh=next.get(match.newStart+k);
                        if(prior!=prevRows.get(match.oldStart+k)||
                            !OverlapEvidence.compatibleTime(prior.optString("sent_time"),fresh.optString("sent_time"))){match=null;break;}
                    }
                }
                if(match!=null&&((match.newStart>0&&anchor!=0)||(match.newStart+match.count<next.size()&&anchor+match.count!=active.size())))match=null;
            }
            if(match==null){
                ViberStructure.Match single=!hadStrongMatch&&previous!=null&&!scopeConflict?ViberStructure.singleOverlapCandidate(previous,screen):null;
                boolean linked=false;
                if(single!=null){
                    JSONObject candidate=next.get(single.newStart),original=prevRows.get(single.oldStart);
                    int pos=active.indexOf(original),start=pos-single.newStart;
                    String candidateBody=candidate.getString("body");
                    boolean reviewable="VIBER_MESSAGE".equals(candidate.optString("kind"))&&
                        NumberReviewFilter.containsNumber(candidateBody)&&
                        ReviewFormatFilter.classify(candidateBody)==ReviewFormatFilter.Reason.KEEP;
                    // Require exactly one intersecting canonical row at an edge.
                    // A weak candidate is reversible, and must never shift future alignment.
                    if(reviewable&&pos>=0&&Math.min(active.size(),start+next.size())-Math.max(0,start)==1){
                        candidate.put("include",false).put("possible_overlap",true)
                            .put("possible_overlap_reviewed",false).put("unlinked_capture",true)
                            .put("overlap_of",original.getString("source"));
                        pending.add(original,candidate,single.newStart>0);
                        next.set(single.newStart,original);
                        if(single.newStart>0)active.addAll(0,next.subList(0,single.newStart));
                        if(single.newStart+1<next.size())active.addAll(next.subList(single.newStart+1,next.size()));
                        linked=true;
                    }
                }
                if(!linked)for(JSONObject r:next){r.put("unlinked_capture",c>0);active.add(r);}
            }else{
                for(int k=0;k<match.count;k++){
                    int n=match.newStart+k;JSONObject duplicate=next.get(n),original=prevRows.get(match.oldStart+k);
                    boolean media="MEDIA_EXCLUDED".equals(duplicate.optString("kind"))||
                        "MEDIA_EXCLUDED".equals(original.optString("kind"))||
                        duplicate.optBoolean("locked_excluded")||original.optBoolean("locked_excluded");
                    if(media){
                        original.put("include",false);original.put("kind","MEDIA_EXCLUDED");original.put("locked_excluded",true);
                        duplicate.put("locked_excluded",true);
                    }
                    if(original.optString("sent_time").isEmpty()&&!duplicate.optString("sent_time").isEmpty())
                        original.put("sent_time",duplicate.optString("sent_time"));
                    duplicate.put("include",false);duplicate.put("kind","SCROLL_OVERLAP");duplicate.put("overlap_of",original.getString("source"));
                    hidden.add(duplicate);next.set(n,original);
                }
                if(match.newStart>0)active.addAll(0,next.subList(0,match.newStart));
                if(match.newStart+match.count<next.size())active.addAll(next.subList(match.newStart+match.count,next.size()));
            }
            for(int i=0;i<nodes.length();i++)if(!used.contains(i)){
                JSONObject n=nodes.getJSONObject(i);JSONObject r=row(snap,n,i);
                if(r.getString("body").trim().isEmpty())continue;
                boolean media=screen.excludedMedia.contains(i)||n.optBoolean("media_node")||
                    DirectEntryTextPolicy.exclude("",r.getString("body"))||
                    DirectEntryTextPolicy.isMediaNode(n.optString("view_id",""),n.optString("class",""),n.optString("text",""),n.optString("description",""),n.optString("parent_id",""),n.optString("parent_class",""));
                r.put("include",false);
                if(media){r.put("kind","MEDIA_EXCLUDED");r.put("locked_excluded",true);}
                else r.put("kind",screen.knownUi.contains(i)?"VIBER_UI":"UNRECOGNIZED_NODE");
                hidden.add(r);
            }
            previous=screen;prevSnap=snap;prevRows=next;
        }
        // Keep overlap resolution independent of preview selection. Only filter a fresh
        // review here; persisted choices and manual edits remain untouched.
        JSONArray out=new JSONArray();
        for(JSONObject r:pending.expand(active)){
            if("MEDIA_EXCLUDED".equals(r.optString("kind"))||r.optBoolean("locked_excluded")){
                hidden.add(r);continue;
            }
            String body=r.getString("body");
            if(!NumberReviewFilter.containsNumber(body)){
                r.put("include",false);
                r.put("number_filter_excluded",true);
            }else{
                ReviewFormatFilter.Reason reason=ReviewFormatFilter.classify(body);
                if(reason!=ReviewFormatFilter.Reason.KEEP){
                    r.put("include",false);
                    r.put("review_filter_reason",reason.name());
                }
            }
            out.put(r);
        }
        for(JSONObject r:hidden)out.put(r);
        return out;
    }
    private static JSONObject row(JSONObject snap,JSONObject node,int index)throws JSONException{
        String t=node.optString("text",""),body=t.trim().isEmpty()?node.optString("description",""):t;
        JSONObject r=new JSONObject();r.put("source",snap.getLong("capture")+":"+(index+1));r.put("capture",snap.getLong("capture"));
        r.put("original",body);r.put("body",body);r.put("path",node.optString("path",""));r.put("bounds",node.optString("bounds",""));
        r.put("view_id",node.optString("view_id",""));r.put("class",node.optString("class",""));
        r.put("description",node.optString("description",""));r.put("parent_id",node.optString("parent_id",""));
        r.put("parent_class",node.optString("parent_class",""));r.put("media_node",node.optBoolean("media_node"));
        r.put("captured_ms",snap.optLong("captured_ms",0));return r;
    }
    private ViberReview(){}
}
