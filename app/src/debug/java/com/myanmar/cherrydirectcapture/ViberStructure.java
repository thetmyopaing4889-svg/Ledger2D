package com.myanmar.cherrydirectcapture;
import java.util.*;
import com.myanmar.ledger2d.feature.main.DirectEntryTextPolicy;
/** Adapter for observed Viber resource IDs only. Geometry is evidence, never a stable message ID. */
final class ViberStructure {
    static final String PKG="com.viber.voip", ID=PKG+":id/";
    static final class Node {
        final int index;final String id,parent,path,text,desc,className,parentClass;final int[] bounds;
        Node(int index,String id,String parent,String path,String text,String desc,int[] bounds){this(index,id,parent,path,text,desc,"","",bounds);}
        Node(int index,String id,String parent,String path,String text,String desc,String className,int[] bounds){this(index,id,parent,path,text,desc,className,"",bounds);}
        Node(int index,String id,String parent,String path,String text,String desc,String className,String parentClass,int[] bounds){
            this.index=index;this.id=id;this.parent=parent;this.path=path;this.text=text;this.desc=desc;this.className=className;this.parentClass=parentClass;this.bounds=bounds;
        }
        boolean is(String name){return (ID+name).equals(id);}
    }
    static final class Message {
        final Node node;final String time;final boolean eligible;
        Message(Node node,String time){this(node,time,true);}
        Message(Node node,String time,boolean eligible){this.node=node;this.time=time;this.eligible=eligible;}
        // Only native message text plus a stable displayed time can establish overlap evidence.
        // Description-only rows remain in the raw timeline but never prove identity.
        boolean same(Message m){return !node.text.trim().isEmpty()&&!m.node.text.trim().isEmpty()&&
            !time.isEmpty()&&time.equals(m.time)&&node.text.equals(m.node.text);}
        String key(){return time+"\u0000"+node.text;}
    }
    static final class Screen {
        final String title;final List<Message> messages,timeline;final Set<Integer> knownUi,excludedMedia;
        Screen(String title,List<Message> messages,Set<Integer> knownUi){this(title,messages,messages,knownUi,Collections.emptySet());}
        Screen(String title,List<Message> messages,Set<Integer> knownUi,Set<Integer> excludedMedia){this(title,messages,messages,knownUi,excludedMedia);}
        Screen(String title,List<Message> messages,List<Message> timeline,Set<Integer> knownUi,Set<Integer> excludedMedia){
            this.title=title;this.messages=messages;this.timeline=timeline;this.knownUi=knownUi;this.excludedMedia=excludedMedia;
        }
    }
    static Screen parse(List<Node> nodes){
        String title="";int titles=0;
        Set<Integer> knownUi=new HashSet<>(),excludedMedia=new HashSet<>(),mediaIndices=new HashSet<>();
        List<Node> mediaNodes=new ArrayList<>();List<Message> timeline=new ArrayList<>();
        // Keep every message row in timeline so media/link rows can still anchor cross-capture
        // alignment before output filtering. Only eligible rows are exposed as ordinary messages.
        for(Node n:nodes){
            if(DirectEntryTextPolicy.isMediaNode(n.id,n.className,n.text,n.desc,n.parent,n.parentClass)){
                mediaNodes.add(n);mediaIndices.add(n.index);
            }
            if(n.is("title")&&(ID+"toolbar").equals(n.parent)){title=n.text;titles++;}
            if((ID+"toolbar").equals(n.parent)||n.is("timestampView")||n.is("reactionView")||n.is("translateButtonText")||
                n.is("options_menu_open_stickers")||n.is("options_menu_open_gallery")||n.is("btn_send")||
                (n.id.isEmpty()&&n.text.equals("Suggest replies"))||(n.id.isEmpty()&&n.desc.equals("Polish message")))knownUi.add(n.index);
        }
        for(Node n:nodes)if(n.is("textMessageView")&&(!n.text.trim().isEmpty()||!n.desc.trim().isEmpty())){
            String body=n.text.trim().isEmpty()?n.desc:n.text;
            String rowPath=CaptureEvidence.parentPath(n.path);
            boolean attachedMedia=false;
            for(Node other:mediaNodes)if(other.index!=n.index&&sameMessageSubtree(rowPath,other.path)){attachedMedia=true;break;}
            boolean ownMedia=mediaIndices.contains(n.index);
            boolean excluded=DirectEntryTextPolicy.exclude("",body)||ownMedia||attachedMedia;
            if(excluded)excludedMedia.add(n.index);
            String time=associatedTime(n,nodes);
            timeline.add(new Message(n,time,!excluded));
        }
        timeline.sort(Comparator.comparingInt((Message m)->m.node.bounds.length==4?m.node.bounds[1]:Integer.MAX_VALUE).thenComparingInt(m->m.node.index));
        List<Message> messages=new ArrayList<>();for(Message m:timeline)if(m.eligible)messages.add(m);
        return new Screen(titles==1?title:"",messages,timeline,knownUi,excludedMedia);
    }
    // Try the immediate row, then at most one enclosing row. Never use a
    // whole chat/list ancestor or choose between multiple messages or timestamps.
    private static String associatedTime(Node body,List<Node> nodes){
        String scope=CaptureEvidence.parentPath(body.path);
        for(int level=0;level<2;level++,scope=CaptureEvidence.parentPath(scope)){
            if(scope.isEmpty()||scope.split("/").length<4)return "";
            int messageCount=0,timeCount=0;String value="";
            for(Node n:nodes)if(n.path.startsWith(scope+"/")){
                if(n.is("textMessageView"))messageCount++;
                if(n.is("timestampView")){
                    timeCount++;
                    if(CaptureTextReview.kind(n.text,"")==CaptureTextReview.Kind.POSSIBLE_TIME)value=n.text;
                }
            }
            if(messageCount!=1||timeCount>1)return "";
            if(timeCount==1)return value;
        }
        return "";
    }
    private static boolean sameMessageSubtree(String rowPath,String candidatePath){
        if(rowPath.isEmpty()||candidatePath.isEmpty())return false;
        if(candidatePath.equals(rowPath)||candidatePath.startsWith(rowPath+"/"))return true;
        return CaptureEvidence.parentPath(rowPath).equals(candidatePath);
    }
    static final class Match {
        final int oldStart,newStart,count;
        Match(int oldStart,int newStart,int count){this.oldStart=oldStart;this.newStart=newStart;this.count=count;}
    }
    static Match overlap(Screen a,Screen b){
        if(a.title.isEmpty()||!a.title.equals(b.title))return null;
        List<Message> x=a.timeline,y=b.timeline;
        List<Match> candidates=new ArrayList<>();
        int max=Math.min(200,Math.min(x.size(),y.size()));
        for(int n=2;n<=max;n++){
            if(evidence(x,x.size()-n,y,0,n))candidates.add(new Match(x.size()-n,0,n));
            if(evidence(x,0,y,y.size()-n,n)){
                Match m=new Match(0,y.size()-n,n);
                if(!(x.size()==n&&y.size()==n))candidates.add(m);
            }
        }
        return candidates.size()==1?candidates.get(0):null;
    }
    /** A single edge match is only a review hint, never an automatic merge. */
    static Match singleOverlapCandidate(Screen a,Screen b){
        if(a.title.isEmpty()||!a.title.equals(b.title))return null;
        List<Message> x=a.timeline,y=b.timeline;
        if(x.isEmpty()||y.isEmpty())return null;
        int max=Math.min(200,Math.min(x.size(),y.size()));
        // Do not downgrade an ambiguous or geometrically inconsistent multi-row overlap to one row.
        for(int n=2;n<=max;n++){
            if(sequenceSame(x,x.size()-n,y,0,n)||sequenceSame(x,0,y,y.size()-n,n))return null;
        }
        List<Match> candidates=new ArrayList<>();
        if(singleEvidence(x,x.size()-1,y,0,true))candidates.add(new Match(x.size()-1,0,1));
        if(!(x.size()==1&&y.size()==1)&&singleEvidence(x,0,y,y.size()-1,false))candidates.add(new Match(0,y.size()-1,1));
        return candidates.size()==1?candidates.get(0):null;
    }
    private static boolean sequenceSame(List<Message> x,int i,List<Message> y,int j,int n){
        Set<String> keys=new HashSet<>();
        for(int k=0;k<n;k++){Message a=x.get(i+k),b=y.get(j+k);if(!a.same(b)||!keys.add(a.key()))return false;}
        return true;
    }
    private static boolean singleEvidence(List<Message> x,int i,List<Message> y,int j,boolean forward){
        Message a=x.get(i),b=y.get(j);
        if(!a.eligible||!b.eligible||a.node.text.trim().isEmpty()||!a.node.text.equals(b.node.text)||
            !OverlapEvidence.compatibleTime(a.time,b.time))return false;
        // Count exact bodies, not timestamp keys: a missing timestamp must not
        // cause two genuine equal-body messages to be treated as unique.
        int ax=0,by=0;
        for(Message m:x)if(m.node.text.equals(a.node.text))ax++;
        for(Message m:y)if(m.node.text.equals(b.node.text))by++;
        return ax==1&&by==1&&OverlapEvidence.edgeGeometry(a.node.bounds,b.node.bounds,forward,x.size()==1&&y.size()==1);
    }
    private static boolean evidence(List<Message> x,int i,List<Message> y,int j,int n){
        Set<String> keys=new HashSet<>();Integer shift=null;
        for(int k=0;k<n;k++){
            Message a=x.get(i+k),b=y.get(j+k);
            if(!a.same(b)||!keys.add(a.key()))return false;
            if(frequency(x,a)!=1||frequency(y,b)!=1)return false;
            int[] p=a.node.bounds,q=b.node.bounds;
            if(!valid(p)||!valid(q))return false;
            if(Math.abs(p[0]-q[0])>4||Math.abs(p[2]-q[2])>4||Math.abs((p[3]-p[1])-(q[3]-q[1]))>4)return false;
            int dy=q[1]-p[1];
            if(shift==null)shift=dy;else if(Math.abs(shift-dy)>4)return false;
        }
        return true;
    }
    private static boolean valid(int[] b){return b.length==4&&b[2]>b[0]&&b[3]>b[1];}
    private static int frequency(List<Message> list,Message target){int n=0;for(Message m:list)if(m.same(target))n++;return n;}
    private ViberStructure(){}
}
