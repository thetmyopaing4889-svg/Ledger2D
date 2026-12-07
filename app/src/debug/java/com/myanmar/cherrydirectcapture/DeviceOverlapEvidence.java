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
    private static final class Indexed {String list;int count;int[] rows;int[] pane;}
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
        Indexed x=new Indexed();x.list=list.optString("path");x.count=list.optInt("collection_row_count",-1);x.rows=new int[screen.timeline.size()];x.pane=bounds(list);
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
            if(!sameNative(x,y))return null;
            if(!OverlapEvidence.valid(x.node.bounds)||!OverlapEvidence.valid(y.node.bounds))return null;
            known|=!x.time.isEmpty()&&x.time.equals(y.time);missing|=x.time.isEmpty()||y.time.isEmpty();
            if(OverlapEvidence.sameShape(x.node.bounds,y.node.bounds)){
                int dy=y.node.bounds[1]-x.node.bounds[1];if(shift==null)shift=dy;else if(Math.abs(shift-dy)>4)return null;
            }
            if(n==0){i0=i;j0=j;}else if(i!=i0+n||j!=j0+n)return null;n++;
        }
        if(n<2||!known||!missing||shift==null)return null;
        for(int k=0;k<n;k++){
            int[] p=old.timeline.get(i0+k).node.bounds,q=next.timeline.get(j0+k).node.bounds;
            if(OverlapEvidence.sameShape(p,q))continue;
            if(!translatedClip(p,q,a.pane,b.pane,shift))return null;
        }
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
    private static boolean near(int a,int b){return Math.abs(a-b)<=4;}
    private static boolean nearRect(int[] a,int[] b){return a!=null&&b!=null&&near(a[0],b[0])&&near(a[1],b[1])&&near(a[2],b[2])&&near(a[3],b[3]);}
    private static int[] shift(int[] a,int dy){return a==null?null:new int[]{a[0],a[1]+dy,a[2],a[3]+dy};}
    private static int[] intersect(int[] a,int[] b){
        if(a==null||b==null)return null;
        int[] r={Math.max(a[0],b[0]),Math.max(a[1],b[1]),Math.min(a[2],b[2]),Math.min(a[3],b[3])};
        return OverlapEvidence.valid(r)?r:null;
    }
    private static boolean interior(int[] b,int[] p){return contains(p,b)&&b[1]>p[1]&&b[3]<p[3];}
    private static boolean atVerticalEdge(int[] b,int[] p){return contains(p,b)&&(b[1]==p[1]||b[3]==p[3]);}
    private static boolean translatedClip(int[] a,int[] b,int[] p,int[] q,int dy){
        if(!Arrays.equals(p,q)||!contains(p,a)||!contains(q,b)||!near(a[0],b[0])||!near(a[2],b[2]))return false;
        int ah=a[3]-a[1],bh=b[3]-b[1];
        if(ah>bh&&interior(a,p)&&atVerticalEdge(b,q))return nearRect(intersect(shift(a,dy),q),b);
        if(bh>ah&&interior(b,q)&&atVerticalEdge(a,p))return nearRect(intersect(shift(b,-dy),p),a);
        return false;
    }
    private static final class StructuralRows{
        final List<JSONObject> rows;final JSONArray dump;final int[] pane;final int anchor;
        StructuralRows(List<JSONObject> rows,JSONArray dump,int[] pane,int anchor){this.rows=rows;this.dump=dump;this.pane=pane;this.anchor=anchor;}
    }
    private static StructuralRows structuralRows(JSONObject snap,JSONObject message){
        int[] p=pane(snap,message);JSONObject d=diagnostic(snap);if(p==null||d==null)return null;
        JSONArray dump=d.optJSONArray("node_dump");if(dump==null)return null;
        String messagePath=message.optString("path");
        Map<String,List<JSONObject>> groups=new HashMap<>();
        for(int i=0;i<dump.length();i++){
            JSONObject n=dump.optJSONObject(i);int[] b=bounds(n);
            if(n==null||!contains(p,b)||b[0]!=p[0]||b[2]!=p[2]||n.optInt("window_id",-1)!=window(snap))continue;
            String parent=CaptureEvidence.parentPath(n.optString("path"));
            if(!parent.isEmpty())groups.computeIfAbsent(parent,k->new ArrayList<>()).add(n);
        }
        StructuralRows found=null;
        for(List<JSONObject> group:groups.values()){
            if(group.size()<3)continue;
            group.sort(Comparator.comparingInt(n->bounds(n)[1]));
            int anchor=-1,last=p[1],expected=-1;boolean valid=true;
            for(int i=0;i<group.size();i++){
                JSONObject n=group.get(i);int[] b=bounds(n);String path=n.optString("path");
                int index;try{index=Integer.parseInt(path.substring(path.lastIndexOf('/')+1));}catch(Exception ex){valid=false;break;}
                if(b[1]<last||expected>=0&&index!=expected){valid=false;break;}last=b[3];expected=index+1;
                if(messagePath.startsWith(path+"/")){if(anchor>=0){valid=false;break;}anchor=i;}
            }
            if(!valid||anchor<0||!contains(bounds(group.get(anchor)),bounds(message)))continue;
            if(found!=null)return null;found=new StructuralRows(group,dump,p,anchor);
        }
        return found;
    }
    private static Map<String,JSONObject> descendants(StructuralRows x,JSONObject row){
        Map<String,JSONObject> out=new HashMap<>();String path=row.optString("path")+"/";
        for(int i=0;i<x.dump.length();i++){
            JSONObject n=x.dump.optJSONObject(i);if(n==null)continue;String p=n.optString("path");
            if(p.startsWith(path)){String key=p.substring(path.length());if(out.put(key,n)!=null)return Collections.emptyMap();}
        }
        return out;
    }
    private static boolean sameInteriorStructure(StructuralRows a,JSONObject x,StructuralRows b,JSONObject y,int dy){
        if(!x.optString("class").equals(y.optString("class"))||x.optInt("child_count",-1)!=y.optInt("child_count",-1))return false;
        Map<String,JSONObject> m=descendants(a,x),n=descendants(b,y);
        if(m.isEmpty()||!m.keySet().equals(n.keySet()))return false;
        for(String k:m.keySet()){
            JSONObject p=m.get(k),q=n.get(k);
            if(!p.optString("class").equals(q.optString("class"))||p.optInt("child_count",-1)!=q.optInt("child_count",-1)||
                !p.optString("view_id").equals(q.optString("view_id"))||!p.optString("label_kind").equals(q.optString("label_kind"))||
                !p.optString("label").equals(q.optString("label"))||!nearRect(shift(bounds(p),dy),bounds(q)))return false;
        }
        return true;
    }
    /** Structural context supports only a reversible weak candidate, not stable message identity. */
    static boolean corroboratedMessengerClip(JSONObject oldSnap,JSONObject old,JSONObject nextSnap,JSONObject next,boolean forward){
        if(!messengerClip(oldSnap,old,nextSnap,next,forward))return false;
        StructuralRows a=structuralRows(oldSnap,old),b=structuralRows(nextSnap,next);
        if(a==null||b==null||!Arrays.equals(a.pane,b.pane))return false;
        int[] x=bounds(old),y=bounds(next);int dy;
        if(interior(x,a.pane)&&atVerticalEdge(y,b.pane))dy=y[1]==b.pane[1]?y[3]-x[3]:y[1]-x[1];
        else if(interior(y,b.pane)&&atVerticalEdge(x,a.pane))dy=x[1]==a.pane[1]?y[3]-x[3]:y[1]-x[1];
        else return false;
        if(forward&&dy>=0||!forward&&dy<=0||!translatedClip(x,y,a.pane,b.pane,dy))return false;
        int[] shared=intersect(shift(a.pane,dy),b.pane);if(shared==null)return false;
        int offset=b.anchor-a.anchor,context=0;
        for(int i=0;i<a.rows.size();i++){
            JSONObject p=a.rows.get(i);int[] r=intersect(shift(bounds(p),dy),shared);int j=i+offset;
            if(r==null)continue;
            if(j<0||j>=b.rows.size())return false;
            JSONObject q=b.rows.get(j);int[] s=intersect(bounds(q),shared);
            if(!nearRect(r,s)||!p.optString("class").equals(q.optString("class")))return false;
            if(i!=a.anchor&&interior(bounds(p),a.pane)&&interior(bounds(q),b.pane)){
                if(!sameInteriorStructure(a,p,b,q,dy))return false;context++;
            }
        }
        for(int j=0;j<b.rows.size();j++){
            int[] r=intersect(bounds(b.rows.get(j)),shared);
            if(r!=null&&(j-offset<0||j-offset>=a.rows.size()||intersect(shift(bounds(a.rows.get(j-offset)),dy),shared)==null))return false;
        }
        return context>=2;
    }
    private DeviceOverlapEvidence(){}
}
