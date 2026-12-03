package com.myanmar.cherrydirectcapture;
import java.util.List;
final class BatchLogic {
    static void requireBody(String s){
        if(s==null||s.trim().isEmpty()||s.length()>250000)throw new IllegalArgumentException("Invalid body");
    }
    static void validate(List<String> rows){
        if(rows.isEmpty())throw new IllegalArgumentException("No messages");
        long size=0;
        for(String s:rows){requireBody(s);size+=s.length();}
        if(size>250000)throw new IllegalArgumentException("Batch too large");
    }
    static boolean relatedPath(String a,String b){return !a.isEmpty()&&!b.isEmpty()&&(a.startsWith(b+"/")||b.startsWith(a+"/"));}
    /** A direct user choice for one existing review row; never changes its content or identity. */
    static void setManualReviewIncluded(org.json.JSONObject row,boolean include) throws org.json.JSONException {
        if(row.optBoolean("locked_excluded")||"MEDIA_EXCLUDED".equals(row.optString("kind")))
            throw new IllegalArgumentException("Locked review row");
        row.put("include",include);
        if(row.optBoolean("possible_overlap"))row.put("possible_overlap_reviewed",true);
    }
    static boolean hasUnreviewedPossibleOverlap(org.json.JSONArray rows) throws org.json.JSONException {
        for(int i=0;i<rows.length();i++){
            org.json.JSONObject row=rows.getJSONObject(i);
            if(row.optBoolean("possible_overlap")&&!row.optBoolean("possible_overlap_reviewed"))return true;
        }
        return false;
    }
    static final class PendingRows {
        private final java.util.Map<org.json.JSONObject,java.util.List<org.json.JSONObject>> before=new java.util.IdentityHashMap<>(),after=new java.util.IdentityHashMap<>();
        void add(org.json.JSONObject anchor,org.json.JSONObject candidate,boolean isBefore){
            (isBefore?before:after).computeIfAbsent(anchor,k->new java.util.ArrayList<>()).add(candidate);
        }
        java.util.List<org.json.JSONObject> expand(java.util.List<org.json.JSONObject> canonical){
            java.util.List<org.json.JSONObject> result=new java.util.ArrayList<>();
            for(org.json.JSONObject row:canonical){
                if(before.containsKey(row))result.addAll(before.get(row));
                result.add(row);
                if(after.containsKey(row))result.addAll(after.get(row));
            }
            return result;
        }
    }
    static int pendingOverlapCount(org.json.JSONArray rows){
        int count=0;
        for(int i=0;i<rows.length();i++){
            org.json.JSONObject r=rows.optJSONObject(i);
            if(r!=null&&!r.optBoolean("include")&&r.optBoolean("possible_overlap")&&!r.optBoolean("possible_overlap_reviewed"))count++;
        }
        return count;
    }
    /** Visibility only. Never modifies inclusion or the original record. */
    static boolean visiblePreviewRow(boolean included,boolean explicitlyShowExcluded){
        return included||explicitlyShowExcluded;
    }
    private BatchLogic(){}
}
