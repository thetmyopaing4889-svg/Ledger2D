package com.cherryai.pilot;

public final class JniTrial {
    private static native void send(StopReceiver receiver, int scenario, boolean interrupt);
    private static final String WIRE="<start_function_call>call:choose{action:<escape>identity<escape>,role:<escape>agent<escape>}<end_function_call>";
    private static final DecodeBudget SAFE=new DecodeBudget(426,19,4096,128);
    private static void run(int id,boolean pinned,boolean cancel,boolean stale,boolean interrupt,
                            boolean duplicate,boolean complete,DecodeBudget budget,boolean ok) {
        StopReceiver s=new StopReceiver();
        s.onNext(complete?WIRE:"<start_function_call>");
        if(id==-2)s.onDone(); else send(s,id,interrupt);
        if(!interrupt && id>0 && id<200 && id!=92 && StopReceiver.candidateId(s.diagnosticPacket())!=id)
            throw new AssertionError("wrong matched stop");
        if(duplicate)s.onDone();
        String raw=s.take(pinned,budget,cancel,stale);
        if(ok?!WIRE.equals(raw):raw!=null)throw new AssertionError("scenario "+id);
        if(s.take(true,SAFE,false,false)!=null)throw new AssertionError("replay");
    }
    static void packetChecks(){
        int[] good={2,3,0,1,1,1,1,106,0,1,50};
        for(int[] bad:new int[][]{null,{},new int[581],{1,3,0,1,1,1,1,106,0,1,50},
            {2,3,0,1,1,1,1,106,0,1,50,1},{2,3,0,1,1,1,1,106,0,1,106},
            {2,3,0,1,1,0,1,106,0,1,50},{2,3,1,1,1,1,1,106,0,1,50},
            {2,3,0,1,1,1,1,106,0,1,-1},{2,3,2,1,1,1,1,106,0,1,50},
            {2,3,0,1,1,1,Integer.MAX_VALUE,106,0,1,50}})
            if(StopReceiver.candidateId(bad)!=-1)throw new AssertionError("bad packet");
        for(int i=0;i<good.length;i++)
            if(StopReceiver.candidateId(java.util.Arrays.copyOf(good,i))!=-1)throw new AssertionError("prefix");
        StopReceiver s=new StopReceiver();
        s.onNext(WIRE);s.onCherryStopV2(good);
        good[7]=0;s.diagnosticPacket()[7]=0;
        if(!WIRE.equals(s.take(true,SAFE,false,false)))throw new AssertionError("mutable packet");
    }
    public static void main(String[] args) throws Exception {
        System.load(args[0]);
        if(args.length==2 && "fixture".equals(args[1])) {
            java.io.BufferedReader in=new java.io.BufferedReader(new java.io.InputStreamReader(System.in));
            for(String line;(line=in.readLine())!=null;){
                String[] fields=line.split("\t",2);
                StopReceiver r=new StopReceiver();
                r.onNext(fields[1]);
                int scenario=Integer.parseInt(fields[0]);
                if(scenario==-2)r.onDone();else send(r,scenario,false);
                DecodeStream.Outcome out=r.finishLab(true,SAFE,false,false);
                String raw=out.completeFrame()?out.raw:null;
                System.out.println(raw==null?"blocked":raw);
            }
            return;
        }
        packetChecks();
        int n=0,accepted=0;
        for(int id:new int[]{-2,-1,1,106,50,92,201,202,203,204,205})
        for(boolean pinned:new boolean[]{false,true})
        for(int mask=0;mask<32;mask++)
        for(DecodeBudget budget:new DecodeBudget[]{SAFE,new DecodeBudget(426,19,4096,19),
                new DecodeBudget(426,19,445,128),new DecodeBudget(0,0,4096,128)}){
            boolean ok=(id==1||id==106||id==50)&&pinned&&mask==0&&budget==SAFE;
            run(id,pinned,(mask&1)!=0,(mask&2)!=0,(mask&4)!=0,(mask&8)!=0,
                (mask&16)==0,budget,ok);
            n++;
            if(ok)accepted++;
        }
        if(accepted!=3)throw new AssertionError();
        System.out.println("PASS JNI host "+n+" decisions / "+accepted+" accepted / no second release");
    }
}
