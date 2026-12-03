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
    private static String cleanLabel(String value){
        return value==null?null:value.replace('\u00a0',' ').replace('\u200e',' ').replace('\u200f',' ').trim();
    }
    private static String stripSuffix(String value,String suffix){
        String s=cleanLabel(value);
        if(s==null)return null;
        if(s.endsWith("."))s=s.substring(0,s.length()-1).trim();
        return s.endsWith(suffix)?s.substring(0,s.length()-suffix.length()):null;
    }
    private static String comparableLabel(String value){
        String s=cleanLabel(value);
        if(s==null)return "";
        if(s.endsWith("."))s=s.substring(0,s.length()-1).trim();
        return s.replaceAll("\\s+"," ");
    }
    static boolean isHeaderLabel(String value){return stripSuffix(value,HEADER)!=null;}
    static boolean isMessageLabel(String value){return stripSuffix(value,TAIL)!=null;}
    static String relevantLabel(String text,String desc){
        boolean a=recognized(text),b=recognized(desc);
        if(a&&b&&!comparableLabel(text).equals(comparableLabel(desc)))return "";
        return a?cleanLabel(text):b?cleanLabel(desc):"";
    }
    private static boolean recognized(String s){return isHeaderLabel(s)||isMessageLabel(s);}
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
            else if(isHeaderLabel(n.optString("label")))headers.add(n);
        }
        if(headers.size()!=1||composers.size()!=1)return fail("ambiguous thread or composer");
        JSONObject h=headers.get(0),c=composers.get(0);
        int[] hr=rect(h),cr=rect(c);
        String pane=ancestor(h.optString("path"),c.optString("path"));
        if(pane.isEmpty()||pane.equals("0")||hr[3]>=cr[1])return fail("unverified conversation scope");
        String title=stripSuffix(h.optString("label"),HEADER);if(title==null)return fail("invalid thread title");title=title.trim();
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
            String raw=stripSuffix(n.optString("label"),TAIL);
            if(raw==null)continue;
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
                .put("chat_title",title).put("sender",sender).put("bounds",n.getJSONArray("bounds")).put("path",n.getString("path"))
                .put("node_unique_id",n.optString("node_unique_id",""))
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
    // A sender + exact body is an anchor, not a message ID. Require at least two
    // unique anchors and consistent screen translation before joining snapshots.
    private static String key(JSONObject n){return n.optString("sender")+"\u0000"+n.optString("text");}
    private static int frequency(JSONArray a,String k){
        int count=0;for(int i=0;i<a.length();i++)if(key(a.optJSONObject(i)).equals(k))count++;return count;
    }
    private static Integer offset(JSONArray prev,JSONArray next){
        Integer found=null;
        for(int d=2-next.length();d<=prev.length()-2;d++){
            int lo=Math.max(0,d),hi=Math.min(prev.length(),d+next.length());
            if(hi-lo<2)continue;
            Integer shift=null;boolean ok=true;
            for(int i=lo;i<hi;i++){
                JSONObject p=prev.optJSONObject(i),q=next.optJSONObject(i-d);
                String k=key(p);
                int[] x=rect(p),y=rect(q);
                if(p.optString("sender").isEmpty()||!k.equals(key(q))||frequency(prev,k)!=1||frequency(next,k)!=1||
                    x==null||y==null||Math.abs(x[0]-y[0])>4||Math.abs(x[2]-y[2])>4||
                    Math.abs((x[3]-x[1])-(y[3]-y[1]))>4){ok=false;break;}
                int dy=y[1]-x[1];if(shift==null)shift=dy;else if(Math.abs(shift-dy)>4){ok=false;break;}
            }
            if(ok){if(found!=null)return null;found=d;}
        }
        return found;
    }
    /** A unique boundary candidate, not proof. Child path and absolute Y can change on scroll. */
    private static int[] singleOffset(JSONArray prev,JSONArray next){
        if(prev.length()==0||next.length()==0)return null;
        // Never turn a rejected multi-row sequence into a weaker single match.
        for(int n=2;n<=Math.min(prev.length(),next.length());n++){
            boolean f=true,r=true;
            for(int k=0;k<n;k++){
                f&=key(prev.optJSONObject(prev.length()-n+k)).equals(key(next.optJSONObject(k)));
                r&=key(prev.optJSONObject(k)).equals(key(next.optJSONObject(next.length()-n+k)));
            }
            if(f||r)return null;
        }
        boolean isolated=prev.length()==1&&next.length()==1;
        boolean f=singleEdge(prev,prev.length()-1,next,0,true,isolated);
        boolean r=!isolated&&singleEdge(prev,0,next,next.length()-1,false,false);
        if(f==r)return null;
        return f?new int[]{prev.length()-1,0}:new int[]{0,next.length()-1};
    }
    private static boolean singleEdge(JSONArray prev,int i,JSONArray next,int j,boolean forward,boolean isolated){
        JSONObject p=prev.optJSONObject(i),q=next.optJSONObject(j);
        String k=key(p);
        if(p.optString("sender").isEmpty()||!k.equals(key(q))||frequency(prev,k)!=1||frequency(next,k)!=1)return false;
        String pi=p.optString("node_unique_id"),qi=q.optString("node_unique_id");
        if(!pi.isEmpty()&&!qi.isEmpty()&&!pi.equals(qi))return false;
        if(!OverlapEvidence.compatibleTime(p.optString("time_hint"),q.optString("time_hint")))return false;
        return OverlapEvidence.edgeGeometry(rect(p),rect(q),forward,isolated);
    }
    private static JSONObject reviewRow(JSONObject snap,JSONObject n,int i,int c,boolean uncertain,boolean repeat)throws JSONException{
        String body=n.getString("text");
        return new JSONObject().put("source",snap.getLong("capture")+":"+(i+1))
            .put("capture",snap.getLong("capture")).put("body",body).put("original",body)
            .put("kind","TEXT").put("include",true).put("manual_candidate",true)
            .put("repeat",repeat).put("overlap_hint",false)
            .put("snapshot_number",c+1).put("unlinked_capture",uncertain);
    }
    static JSONArray review(JSONArray raw)throws JSONException{
        JSONArray rows=new JSONArray();if(!validBatch(raw))return rows;
        List<JSONObject> timeline=new ArrayList<>(),out=new ArrayList<>();
        JSONArray prev=null;int prevStart=0;
        Set<String> previousBodies=new HashSet<>();
        for(int c=0;c<raw.length();c++){
            JSONObject snap=raw.getJSONObject(c);JSONArray nodes=snap.getJSONArray("nodes");
            Integer d=prev==null?null:offset(prev,nodes);
            int[] single=prev!=null&&d==null?singleOffset(prev,nodes):null;
            // A forward weak candidate may only join the current end, not
            // jump across already assembled later rows.
            if(single!=null&&single[1]==0&&prevStart+prev.length()!=timeline.size())single=null;
            int start=d==null?timeline.size():prevStart+d;
            // Check any intersection with an earlier part of the assembled timeline.
            // Do not collapse ambiguous same-text occurrences outside the anchored screen.
            if(d!=null){
                for(int i=0;i<nodes.length();i++){
                    int pos=start+i;if(pos<0||pos>=timeline.size())continue;
                    String k=key(nodes.getJSONObject(i));
                    if(!k.equals(key(timeline.get(pos)))){d=null;break;}
                    if(pos<prevStart||pos>=prevStart+prev.length()){
                        int count=0;for(JSONObject n:timeline)if(key(n).equals(k))count++;
                        if(count!=1||frequency(nodes,k)!=1){d=null;break;}
                    }
                }
            }
            boolean uncertain=prev!=null&&d==null;
            // A reverse boundary candidate must appear before the older first
            // screen, not at the end. Only prepend when that screen is the
            // current beginning of the assembled timeline.
            if(uncertain&&single!=null&&single[0]==0&&single[1]>0&&single[1]==nodes.length()-1){
                if(prevStart==0){
                    String anchor=out.get(0).getString("source");
                    for(int i=0;i<nodes.length();i++){
                        JSONObject n=nodes.getJSONObject(i);
                        JSONObject row=reviewRow(snap,n,i,c,true,i==single[1]);
                        if(i==single[1])row.put("include",false).put("possible_overlap",true)
                            .put("possible_overlap_reviewed",false).put("overlap_of",anchor);
                        timeline.add(i,n);out.add(i,row);
                    }
                    for(int i=0;i<nodes.length();i++)previousBodies.add(nodes.getJSONObject(i).getString("text"));
                    prev=nodes;prevStart=0;continue;
                }
                single=null; // ambiguous relation to the earlier timeline
            }
            if(uncertain){
                start=timeline.size();
                // Keep every unresolved candidate. The normal review menu can remove it.
                for(JSONObject row:out)row.put("unlinked_capture",true);
            }
            int prepend=Math.max(0,-start);
            if(prepend>0){
                for(int i=0;i<prepend;i++){
                    JSONObject n=nodes.getJSONObject(i);
                    timeline.add(i,n);out.add(i,reviewRow(snap,n,i,c,false,false));
                }
                start=0;
            }
            for(int i=prepend;i<nodes.length();i++){
                int pos=start+i;
                if(pos<timeline.size())continue;
                JSONObject n=nodes.getJSONObject(i);
                JSONObject row=reviewRow(snap,n,i,c,uncertain,uncertain&&previousBodies.contains(n.getString("text")));
                if(single!=null&&i==single[1]){
                    row.put("include",false);
                    row.put("possible_overlap",true);
                    row.put("possible_overlap_reviewed",false);
                    row.put("repeat",true);
                    row.put("overlap_of",out.get(prevStart+single[0]).getString("source"));
                }
                timeline.add(n);out.add(row);
            }
            for(int i=0;i<nodes.length();i++)previousBodies.add(nodes.getJSONObject(i).getString("text"));
            prev=nodes;prevStart=start;
        }
        for(JSONObject row:out)rows.put(row);
        return rows;
    }
    /** Multi-snapshot capture order and text-only repeats require explicit user review. */
    static boolean requiresManualAcknowledgement(JSONArray raw,JSONArray rows){
        if(raw==null)return true;
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);
            if(row!=null&&(row.optBoolean("repeat")||row.optBoolean("unlinked_capture")||
                (row.optBoolean("possible_overlap")&&!row.optBoolean("possible_overlap_reviewed"))))return true;
        }
        return false;
    }
    static boolean canConfirmReview(boolean eligible,boolean needsAcknowledgement,boolean acknowledged){
        return eligible&&(!needsAcknowledgement||acknowledged);
    }
    private MessengerStructure(){}
}
