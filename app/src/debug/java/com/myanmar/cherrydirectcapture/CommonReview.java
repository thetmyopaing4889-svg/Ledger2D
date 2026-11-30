package com.myanmar.cherrydirectcapture;
import org.json.JSONArray;
/** Unverified app candidates, not asserted message identities. */
final class CommonReview {
    static boolean primary(String kind){
        return "TEXT".equals(kind)||"DESCRIPTION_ONLY".equals(kind);
    }
    static boolean visible(String kind,boolean selected,boolean showSecondary){
        return selected||showSecondary||primary(kind);
    }
    static int top(String bounds){
        try{
            JSONArray b=new JSONArray(bounds);
            return b.length()==4?b.getInt(1):Integer.MAX_VALUE;
        }catch(Exception e){return Integer.MAX_VALUE;}
    }
    private CommonReview(){}
}
