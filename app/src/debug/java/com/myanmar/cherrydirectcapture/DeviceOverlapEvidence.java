package com.myanmar.cherrydirectcapture;
import org.json.*;
import java.util.*;

/** Evidence from explicit captures only. Missing metadata is unknown, never identity. */
final class DeviceOverlapEvidence {
    private static JSONObject diagnostic(JSONObject s){return s==null?null:s.optJSONObject("diagnostic");}
    private static int window(JSONObject s){
        JSONObject d=diagnostic(s);if(d==null)return -1;
        if(d.has("window_id"))return d.optInt("window_id",-1);
        JSONArray a=d.optJSONArray("node_dump");int id=-1;
        if(a==null)return -1;
        for(int i=0;i<a.length();i++){
            JSONObject n=a.optJSONObject(i);if(n==null||!"HEADER".equals(n.optString("label_kind")))continue;
            int w=n.optInt("window_id",-1);if(w<0||id>=0&&id!=w)return -1;id=w;
        }
        return id;
    }
    static boolean windowConflict(JSONObject a,JSONObject b){int x=window(a),y=window(b);return x>=0&&y>=0&&x!=y;}
    private static boolean sameWindow(JSONObject a,JSONObject b){int x=window(a);return x>=0&&x==window(b);}
    private static int[] bounds(JSONObject n){
        JSONArray a=n==null?null:n.optJSONArray("bounds");
        if(a==null||a.length()!=4)return null;
        int[] b={a.optInt(0),a.optInt(1),a.optInt(2),a.optInt(3)};
        return OverlapEvidence.valid(b)?b:null;
    }
    private static boolean contains(int[] a,int[] b){return OverlapEvidence.valid(a)&&OverlapEvidence.valid(b)&&a[0]<=b[0]&&a[1]<=b[1]&&a[2]>=b[2]&&a[3]>=b[3];}
    private static final class Indexed {String list;int count;int[] rows;}
    private static Indexed indexed(JSONObject snap,ViberStructure.Screen screen){
        JSONObject d=diagnostic(snap);if(d==null||d.optBoolean("node_metadata_incomplete",true))return null;
        JSONArray a=d.optJSONArray("node_metadata");if(a==null)return null;
        JSONObject list=null;Map<String,JSONObject> parents=new HashMap<>();
        for(int i=0;i<a.length();i++){
            JSONObject n=a.optJSONObject(i);if(n==null)return null;
            if((ViberStructure.ID+"conversation_recycler_view").equals(n.optString("view_id"))){if(list!=null)return null;list=n;}
            if(n.has("collection_row_index")&&parents.put(n.optString("path"),n)!=null)return null;
        }
        if(list==null||list.optInt("window_id",-1)!=window(snap)||list.optInt("collection_column_count")!=1)return null;
        Indexed x=new Indexed();x.list=list.optString("path");x.count=list.optInt("collection_row_count",-1);x.rows=new int[screen.timeline.size()];
        if(x.list.isEmpty()||x.count<1)return null;
        int last=-1;
        for(int i=0;i<x.rows.length;i++){
            ViberStructure.Message m=screen.timeline.get(i);
            String path=CaptureEvidence.parentPath(m.node.path);JSONObject p=null;
            while(path.startsWith(x.list+"/")){
                if(parents.containsKey(path)){p=parents.get(path);break;}path=CaptureEvidence.parentPath(path);
            }
            if(p==null||!CaptureEvidence.parentPath(path).equals(x.list)||p.optInt("window_id",-1)!=window(snap)||
                p.optInt("collection_row_span")!=1||p.optInt("collection_column_index",-1)!=0||!contains(bounds(p),m.node.bounds))return null;
            int idx=p.optInt("collection_row_index",-1);
            if(idx<0||idx>=x.count||idx<=last)return null;x.rows[i]=idx;last=idx;
        }
        return x;
    }
    private static boolean sameNative(ViberStructure.Message a,ViberStructure.Message b){
        return !a.node.text.trim().isEmpty()&&a.node.text.equals(b.node.text)&&a.eligible==b.eligible&&OverlapEvidence.compatibleTime(a.time,b.time);
    }
    static ViberStructure.Match viberMissingTime(JSONObject oldSnap,ViberStructure.Screen old,JSONObject newSnap,ViberStructure.Screen next){
        if(!sameWindow(oldSnap,newSnap)||old.title.isEmpty()||!old.title.equals(next.title))return null;
        Indexed a=indexed(oldSnap,old),b=indexed(newSnap,next);
        if(a==null||b==null||a.count!=b.count||!a.list.equals(b.list))return null;
        int i0=-1,j0=-1,n=0;Integer shift=null;boolean known=false,missing=false;
        for(int i=0;i<a.rows.length;i++)for(int j=0;j<b.rows.length;j++)if(a.rows[i]==b.rows[j]){
            ViberStructure.Message x=old.timeline.get(i),y=next.timeline.get(j);
            if(!sameNative(x,y)||!OverlapEvidence.sameShape(x.node.bounds,y.node.bounds))return null;
            known|=!x.time.isEmpty()&&x.time.equals(y.time);missing|=x.time.isEmpty()||y.time.isEmpty();
            int dy=y.node.bounds[1]-x.node.bounds[1];if(shift==null)shift=dy;else if(Math.abs(shift-dy)>4)return null;
            if(n==0){i0=i;j0=j;}else if(i!=i0+n||j!=j0+n)return null;n++;
        }
        if(n<2||!known||!missing)return null;
        if(!((i0+n==a.rows.length&&j0==0)||(i0==0&&j0+n==b.rows.length)))return null;
        int max=Math.min(a.rows.length,b.rows.length);
        for(int k=2;k<=max;k++){
            int[][] offsets={{a.rows.length-k,0},{0,b.rows.length-k}};
            for(int[] o:offsets){
                if(o[0]==i0&&o[1]==j0&&k==n)continue;
                boolean same=true;for(int z=0;z<k;z++)same&=sameNative(old.timeline.get(o[0]+z),next.timeline.get(o[1]+z));
                if(same)return null;
            }
        }
        return new ViberStructure.Match(i0,j0,n);
    }
    private static int[] pane(JSONObject snap,JSONObject row){
        JSONObject d=diagnostic(snap);if(d==null||d.optBoolean("node_dump_truncated",true))return null;
        JSONArray a=d.optJSONArray("node_dump");if(a==null)return null;
        int[] r=bounds(row),header=null,composer=null,best=null;String path=row.optString("path");
        if(r==null||path.isEmpty())return null;
        for(int i=0;i<a.length();i++){
            JSONObject n=a.optJSONObject(i);if(n==null)continue;
            if("HEADER".equals(n.optString("label_kind"))){if(header!=null)return null;header=bounds(n);}
            if(n.optBoolean("composer")){if(composer!=null)return null;composer=bounds(n);}
        }
        if(header==null||composer==null)return null;
        for(int i=0;i<a.length();i++){
            JSONObject n=a.optJSONObject(i);if(n==null)continue;
            String p=n.optString("path");int[] b=bounds(n);
            if(p.isEmpty()||!path.startsWith(p+"/")||!contains(b,r)||b[1]<header[3]||b[3]>composer[1]||
                b[2]-b[0]<=r[2]-r[0]||b[3]-b[1]<=r[3]-r[1])continue;
            if(best==null||((long)(b[2]-b[0])*(b[3]-b[1]))>((long)(best[2]-best[0])*(best[3]-best[1])))best=b;
        }
        return best;
    }
    static boolean messengerClip(JSONObject oldSnap,JSONObject old,JSONObject nextSnap,JSONObject next,boolean forward){
        if(!sameWindow(oldSnap,nextSnap))return false;
        int[] a=bounds(old),b=bounds(next),p=pane(oldSnap,old),q=pane(nextSnap,next);
        if(a==null||b==null||p==null||q==null||!Arrays.equals(p,q))return false;
        if(Math.abs(a[0]-b[0])>4||Math.abs(a[2]-b[2])>4)return false;
        if(Math.abs((a[3]-a[1])-(b[3]-b[1]))<=4)return false;
        boolean oldShort=a[3]-a[1]<b[3]-b[1];int[] small=oldShort?a:b,large=oldShort?b:a;
        if(!(small[1]==p[1]||small[3]==p[3])||large[1]<=p[1]||large[3]>=p[3])return false;
        int dy=b[1]-a[1];return forward?dy<=4:dy>=-4;
    }
    private DeviceOverlapEvidence(){}
}
