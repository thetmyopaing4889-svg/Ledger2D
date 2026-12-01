package com.myanmar.cherrydirectcapture;

/** Generic number-presence test for review text; never changes the original text. */
final class NumberReviewFilter {
    static boolean containsNumber(String text) {
        if(text==null)return false;
        for(int i=0;i<text.length();i++){
            char ch=text.charAt(i);
            if((ch>='0'&&ch<='9')||(ch>='\u1040'&&ch<='\u1049'))return true;
        }
        return false;
    }
    private NumberReviewFilter(){}
}
