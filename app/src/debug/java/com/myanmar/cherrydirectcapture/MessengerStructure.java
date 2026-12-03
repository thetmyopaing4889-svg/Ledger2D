package com.myanmar.cherrydirectcapture;

import org.json.*;
import java.util.*;
import com.myanmar.ledger2d.feature.main.DirectEntryTextPolicy;

/** Conservative adapter based only on the English labels observed in the device review.
 * A missing/ambiguous thread or message wrapper is not proof of an empty chat.
 */
final class MessengerStructure {
    static final String PKG="com.facebook.orca";
    static final String HEADER=", Thread details";
    static final String TAIL=", double tap to see sent/receive date and time, double tap and hold to react on message";
    static boolean previewSupported(String pkg){return PKG.equals(pkg)||ViberStructure.PKG.equals(pkg);}
    static String relevantLabel(String text,String desc){
        boolean a=recognized(text),b=recognized(desc);
        if(a&&b&&!text.equals(desc))return "";
        return a?text:b?desc:"";
    }
    private static boolean recognized(String s){return s!=null&&(s.endsWith(HEADER)||s.endsWith(TAIL));}
    static final class Result{
        final String reason,title;final JSONArray messages;final int excludedMedia;
        Result(String reason,String title,JSONArray messages){this(reason,title,messages,0);}
        Result(String reason,String title,JSONArray messages,int excludedMedia){this.reason=reason;this.title=title;this.messages=messages;this.excludedMedia=excludedMedia;}
    }
    private static Result fail(String reason){return new Result(reason,"",new JSONArray());}
    private static int[] rect(JSONObject node){
        JSONArray a=node.optJSONArray("bounds");
        if(a==null||a.length()!=4)return null;
        int[] b={a.optInt(0),a.optInt(1),a.optInt(2),a.optInt(3)};
        return b[2]>b[0]&&b[3]>b[1]?b:null;
    }
    private static boolean inside(int[] a,int l,int t,int r,int b){return a!=null&&a[0]>=l&&a[1]>=t&&a[2]<=r&&a[3]<=b;}
    private static boolean intersects(int[] a,int l,int t,int r,int b){
        return a!=null&&a[2]>l&&a[0]<r&&a[3]>t&&a[1]<b;
    }
    private static String parentPath(String path){
        int i=path.lastIndexOf('/');return i<0?"":path.substring(0,i);
    }
    private static boolean messageContainerId(String id){
        String value=id==null?"":id.toLowerCase(Locale.ROOT);
        if(value.isEmpty()||value.contains("recycler")||value.contains("list")||value.contains("feed"))return false;
        return value.contains("message")||value.contains("bubble")||value.contains("chat_item");
    }
    private static boolean sameMessageWrapper(JSONObject message,JSONObject media,String pane){
        String messagePath=message.optString("path"),mediaPath=media.optString("path");
        if(messagePath.equals(mediaPath)||descendant(mediaPath,messagePath))return true;
        // An attachment may be the immediate wrapper around its caption, but a
        // media marker higher up the chat tree must not suppress unrelated rows.
        if(parentPath(messagePath).equals(mediaPath))return true;
        String messageParent=parentPath(messagePath),mediaParent=parentPath(mediaPath);
        if(messageParent.isEmpty()||!messageParent.equals(mediaParent)||!descendant(messageParent,pane))return false;
        String a=message.optString("parent_id"),b=media.optString("parent_id");
        return !a.isEmpty()&&a.equals(b)&&messageContainerId(a);
    }
    private static String ancestor(String a,String b){
        String[] x=a.split("/"),y=b.split("/");int n=0;
        while(n<x.length&&n<y.length&&x[n].equals(y[n]))n++;
        return String.join("/",Arrays.copyOf(x,n));
    }
    private static boolean descendant(String path,String parent){return path.startsWith(parent+"/");}
    static Result filter(JSONArray nodes,int l,int t,int r,int b)throws JSONException{
        List<JSONObject> headers=new ArrayList<>(),composers=new ArrayList<>();
        for(int i=0;i<nodes.length();i++){
            JSONObject n=nodes.getJSONObject(i);
            if(!inside(rect(n),l,t,r,b))continue;
            if(n.optBoolean("composer"))composers.add(n);
            else if(n.optString("label").endsWith(HEADER))headers.add(n);
        }
        if(headers.size()!=1||composers.size()!=1)return fail("ambiguous thread or composer");
        JSONObject h=headers.get(0),c=composers.get(0);
        int[] hr=rect(h),cr=rect(c);
        String pane=ancestor(h.optString("path"),c.optString("path"));
        if(pane.isEmpty()||pane.equals("0")||hr[3]>=cr[1])return fail("unverified conversation scope");
        String label=h.getString("label"),title=label.substring(0,label.length()-HEADER.length());
        if(title.trim().isEmpty()||title.length()>200||title.contains("\n"))return fail("invalid thread title");
        List<JSONObject> mediaNodes=new ArrayList<>();
        for(int i=0;i<nodes.length();i++){
            JSONObject n=nodes.getJSONObject(i);
            if(n.optBoolean("media_node")&&intersects(rect(n),l,hr[3],r,cr[1])&&descendant(n.optString("path"),pane))mediaNodes.add(n);
        }
        List<JSONObject> candidates=new ArrayList<>();int excludedMedia=0;
        for(int i=0;i<nodes.length();i++){
            JSONObject n=nodes.getJSONObject(i);
            if(!descendant(n.optString("path"),pane)||!inside(rect(n),l,hr[3],r,cr[1]))continue;
            String a=n.optString("label");
            if(!a.endsWith(TAIL))continue;
            String raw=a.substring(0,a.length()-TAIL.length());
            int comma=raw.indexOf(", ");
            if(comma<=0||comma>100)continue;
            String sender=raw.substring(0,comma),body=raw.substring(comma+2);
            if(sender.contains("\n")||sender.contains("\r")||body.trim().isEmpty()||body.length()>20000)continue;
            // Exclude a caption when its same message wrapper contains an attachment node.
            boolean attachedMedia=mediaNodes.stream().anyMatch(m->sameMessageWrapper(n,m,pane));
            boolean ownMedia=DirectEntryTextPolicy.isMediaNode(n.optString("view_id",""),n.optString("class",""),
                body,n.optString("description",""),n.optString("parent_id",""),n.optString("parent_class",""));
            if(attachedMedia||ownMedia||MessengerContentPolicy.exclude(sender,body)){excludedMedia++;continue;}
            JSONObject clean=new JSONObject().put("messenger_scoped_v1",true).put("text",body)
                .put("chat_title",title).put("bounds",n.getJSONArray("bounds")).put("path",n.getString("path"))
                .put("view_id",n.optString("view_id","")).put("class",n.optString("class",""))
                .put("parent_id",n.optString("parent_id","")).put("parent_class",n.optString("parent_class",""));
            candidates.add(clean);
        }
        candidates.sort(Comparator.comparingInt(n->CommonReview.top(n.optString("bounds"))));
        JSONArray result=new JSONArray();
        for(int i=0;i<candidates.size();i++){
            JSONObject a=candidates.get(i);
            for(int j=0;j<i;j++){
                JSONObject z=candidates.get(j);
                String ap=a.getString("path"),zp=z.getString("path");
                // Parent/child duplicate or same occupied rectangle is ambiguous; do not guess.
                if(descendant(ap,zp)||descendant(zp,ap)||a.getString("bounds").equals(z.getString("bounds")))return fail("ambiguous message structure");
            }
            result.put(a);
        }
        return new Result(result.length()==0?"no supported message labels":"scoped candidates",title,result,excludedMedia);
    }
    static boolean validBatch(JSONArray raw){
        if(raw.length()<1||raw.length()>30)return false;
        String title="";
        for(int c=0;c<raw.length();c++){
            JSONObject snap=raw.optJSONObject(c);
            if(snap==null||!PKG.equals(snap.optString("package")))return false;
            JSONArray nodes=snap.optJSONArray("nodes");
            if(nodes==null||nodes.length()==0)return false;
            for(int i=0;i<nodes.length();i++){
                JSONObject n=nodes.optJSONObject(i);
                if(n==null||!n.optBoolean("messenger_scoped_v1")||n.optString("text").trim().isEmpty()||n.optString("chat_title").isEmpty()||MessengerContentPolicy.exclude("",n.optString("text")))return false;
                if(title.isEmpty())title=n.optString("chat_title");
                else if(!title.equals(n.optString("chat_title")))return false;
            }
        }
        return !title.isEmpty();
    }
    static String title(JSONArray raw)throws JSONException{return validBatch(raw)?raw.getJSONObject(0).getJSONArray("nodes").getJSONObject(0).getString("chat_title"):"";}
    static String titleFromNodes(JSONArray nodes){return nodes.length()==0?"":nodes.optJSONObject(0).optString("chat_title","");}
    static JSONArray review(JSONArray raw)throws JSONException{
        JSONArray rows=new JSONArray();if(!validBatch(raw))return rows;
        Set<String> previousBodies=new HashSet<>();
        for(int c=0;c<raw.length();c++){
            JSONObject snap=raw.getJSONObject(c);JSONArray nodes=snap.getJSONArray("nodes");
            Set<String> thisSnapshot=new HashSet<>();
            for(int i=0;i<nodes.length();i++){
                JSONObject n=nodes.getJSONObject(i);String body=n.getString("text");
                boolean repeat=previousBodies.contains(body);
                thisSnapshot.add(body);
                rows.put(new JSONObject().put("source",snap.getLong("capture")+":"+(i+1))
                    .put("capture",snap.getLong("capture")).put("body",body).put("original",body)
                    .put("kind","TEXT").put("include",raw.length()==1).put("manual_candidate",true)
                    .put("repeat",repeat).put("overlap_hint",false)
                    .put("snapshot_number",c+1).put("unlinked_capture",raw.length()>1));
            }
            previousBodies.addAll(thisSnapshot);
        }
        return rows;
    }
    /** Multi-snapshot capture order and text-only repeats require explicit user review. */
    static boolean requiresManualAcknowledgement(JSONArray raw,JSONArray rows){
        if(raw==null||raw.length()>1)return true;
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);
            if(row!=null&&(row.optBoolean("repeat")||row.optBoolean("unlinked_capture")))return true;
        }
        return false;
    }
    static boolean canConfirmReview(boolean eligible,boolean needsAcknowledgement,boolean acknowledged){
        return eligible&&(!needsAcknowledgement||acknowledged);
    }
    private MessengerStructure(){}
}
