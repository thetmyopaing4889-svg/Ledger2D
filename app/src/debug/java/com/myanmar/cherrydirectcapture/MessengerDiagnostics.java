package com.myanmar.cherrydirectcapture;

import java.util.regex.Pattern;

/** Bounded, redacted device evidence. No raw text or chat identity is retained. */
final class MessengerDiagnostics {
    private static final String[] MARKERS={"CHERRY_TEST_A","CHERRY_TEST_B","CHERRY_TEST_C"};
    private static final String[] REASONS={"ambiguous thread or composer","unverified conversation scope","invalid thread title","ambiguous message structure","no supported message labels","scoped candidates"};
    private int visited,headers,composers,wrappers,markerNodes,rows;
    private final StringBuilder details=new StringBuilder();
    private static boolean hasMarker(String value,String marker){
        return value!=null&&Pattern.compile("(?<![A-Za-z0-9_])"+marker+"(?![A-Za-z0-9_])").matcher(value).find();
    }
    private static boolean ends(String value,String suffix){return value!=null&&value.endsWith(suffix);}
    void observe(String text,String desc,boolean editable,String path,String id,String cls,int l,int t,int r,int b){
        visited++;
        boolean header=ends(text,MessengerStructure.HEADER)||ends(desc,MessengerStructure.HEADER);
        boolean wrapper=ends(text,MessengerStructure.TAIL)||ends(desc,MessengerStructure.TAIL);
        if(header)headers++;if(editable)composers++;if(wrapper)wrappers++;
        StringBuilder flags=new StringBuilder();
        for(int i=0;i<MARKERS.length;i++){
            boolean a=hasMarker(text,MARKERS[i]),z=hasMarker(desc,MARKERS[i]);
            if(a||z)flags.append(" ").append((char)('A'+i)).append(a?"T":"").append(z?"D":"");
        }
        if(flags.length()>0)markerNodes++;
        if(!(header||editable||flags.length()>0)||rows>=24)return;
        rows++;
        // Only resource identifier syntax, bounded path and fixed Android class categories.
        String safeId=id!=null&&id.length()<=120&&id.matches("com\\.facebook\\.orca:id/[A-Za-z0-9_]+")?id:"-";
        String safePath=path!=null&&path.length()<=160&&path.matches("[0-9]+(/[0-9]+)*")?path:"-";
        String kind="other";
        if("android.widget.TextView".equals(cls))kind="TextView";
        else if("android.widget.EditText".equals(cls))kind="EditText";
        else if("android.view.View".equals(cls))kind="View";
        else if("android.view.ViewGroup".equals(cls))kind="ViewGroup";
        details.append("\n").append(header?"H ":editable?"C ":"M ").append(flags).append(" ").append(wrapper?"wrapper ":"")
            .append(kind).append(" ").append(safeId).append(" path=").append(safePath)
            .append(" bounds=").append(l).append(",").append(t).append(",").append(r).append(",").append(b);
    }
    String report(String reason,int count,int w,int h){
        String safe="unknown";
        for(String s:REASONS)if(s.equals(reason))safe=s;
        return "Messenger structure v2\nviewport="+w+"x"+h+"\nvisible="+visited+" header="+headers+
            " composer="+composers+" wrapper="+wrappers+" markerNodes="+markerNodes+
            "\nresult="+safe+" candidates="+count+"\nT=text D=description H=header C=composer M=marker"+details;
    }
}
