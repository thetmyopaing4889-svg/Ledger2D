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
