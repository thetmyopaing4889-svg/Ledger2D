package com.myanmar.cherrydirectcapture;
/** Geometry supports an overlap hypothesis, never establishes message identity. */
final class OverlapEvidence {
    static boolean valid(int[] b){return b!=null&&b.length==4&&b[2]>b[0]&&b[3]>b[1];}
    static boolean sameShape(int[] a,int[] b){
        return valid(a)&&valid(b)&&Math.abs(a[0]-b[0])<=4&&Math.abs(a[2]-b[2])<=4&&
            Math.abs((a[3]-a[1])-(b[3]-b[1]))<=4;
    }
    static boolean edgeGeometry(int[] a,int[] b,boolean forward,boolean isolated){
        if(!sameShape(a,b))return false;
        int dy=b[1]-a[1];
        return isolated?Math.abs(dy)<=4:forward?dy<=4:dy>=-4;
    }
    static boolean compatibleTime(String a,String b){return a.isEmpty()||b.isEmpty()||a.equals(b);}
    private OverlapEvidence(){}
}
