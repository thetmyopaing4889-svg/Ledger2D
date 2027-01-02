package com.cherryai.pilot;
import java.util.*;
import java.nio.file.*;
import java.util.concurrent.CancellationException;

/** JVM harness. Does not initialize an engine or require any network. */
public final class StreamChecks {
    private static void require(boolean b){if(!b)throw new AssertionError();}
    private static final String AGENT="<start_function_call>call:choose{action:<escape>identity<escape>,role:<escape>agent<escape>}<end_function_call>";
    private static final String CUSTOMER=AGENT.replace("agent","customer");
    static DecodeStream.Outcome done(String text){
        DecodeStream stream=new DecodeStream();
        int cut=text.length()/2;
        stream.onNext(text.substring(0,cut));stream.onNext(text.substring(cut));stream.onDone();
        return stream.outcome(false,false);
    }
    public static void main(String[] args)throws Exception{
        DecodeStream[] cut=new DecodeStream[1];
        cut[0]=new DecodeStream(()->cut[0].onError(new CancellationException()));
        cut[0].onNext("");
        require(!cut[0].cancelRequested());
        cut[0].onNext(AGENT);
        require(cut[0].cancelRequested());
        require(cut[0].outcome(false,false).transport.equals("cancelled"));
        require(cut[0].outcome(false,false).raw.isEmpty());
        DecodeStream late=new DecodeStream(()->{});
        late.onNext(AGENT);late.onDone();
        require(late.cancelRequested()&&!late.outcome(false,false).completeFrame());
        require(late.outcome(false,false).raw.isEmpty());
        DecodeStream rejected=new DecodeStream(()->{throw new IllegalStateException();});
        rejected.onNext("first");
        require(rejected.outcome(false,false).transport.equals("protocol_error"));
        require(new DecodeBudget(400,1,1024,1).status.equals("output_boundary"));
        require(new DecodeBudget(400,22,1024,23).status.equals("output_boundary"));
        require(new DecodeBudget(400,21,1024,23).status.equals("below_limits"));
        require(FinishProbe.plan(3,"test",null).cap==16);
        require(FinishProbe.plan(5,"test",null).copies==2);
        require(FinishProbe.plan(5,"test",new DecodeBudget(1,10,Integer.MAX_VALUE)).copies==32);
        System.out.println("PASS first-chunk cancel, cancel race, error, variable cap and bounded pressure");
        require(new DecodeBudget(400,25,1024).status.equals("below_limits"));
        require(new DecodeBudget(400,0,1024).status.equals("unavailable"));
        require(new DecodeBudget(400,1,0).status.equals("unavailable"));
        require(new DecodeBudget(400,127,1024).status.equals("output_boundary"));
        require(new DecodeBudget(400,128,1024).status.equals("output_boundary"));
        require(new DecodeBudget(999,24,1024).status.equals("context_boundary"));
        require(new DecodeBudget(Integer.MAX_VALUE,30,1024).status.equals("context_boundary"));
        require(done(AGENT).completeFrame());
        require(done(AGENT+"<end_of_turn>").completeFrame());
        require(!done(AGENT+AGENT).completeFrame());
        require(!done(AGENT+" trailing").completeFrame());
        require(done(AGENT.substring(0,AGENT.length()-2)).frame.equals("incomplete"));
        require(done("").frame.equals("empty"));
        require(done("x".repeat(513)).frame.equals("overflow"));
        require(!done(AGENT.replace("agent","other")).completeFrame());
        DecodeStream pending=new DecodeStream();
        pending.onNext(AGENT);
        require(!pending.outcome(false,false).completeFrame());
        pending.await(1);
        require(pending.outcome(false,false).transport.equals("timeout"));
        pending.onDone();
        require(!pending.outcome(false,false).completeFrame());
        for(Throwable fail:Arrays.asList(new CancellationException(),new RuntimeException("private"))){
            DecodeStream err=new DecodeStream();
            err.onNext(AGENT);err.onError(fail);err.await(5);
            DecodeStream.Outcome result=err.outcome(false,false);
            require(result.raw.isEmpty() && !result.completeFrame());
            require(result.transport.equals(fail instanceof CancellationException?"cancelled":"error"));
        }
        DecodeStream race=new DecodeStream();
        race.onNext(AGENT);race.onDone();
        require(!race.outcome(true,false).completeFrame());
        require(!race.outcome(false,true).completeFrame());
        race.onNext("late");
        require(!race.outcome(false,false).completeFrame());
        DecodeStream twice=new DecodeStream();
        twice.onNext(AGENT);twice.onDone();twice.onDone();
        require(!twice.outcome(false,false).completeFrame());
        require(V9Decision.parse(AGENT,"unknown")==null);
        System.out.println("PASS stream success, missing terminal, duplicate, timeout, cancellation, overflow, malformed, unknown EOS");
        if(args.length==0)return;
        Suite suite=new Suite(Files.readAllBytes(Paths.get(args[0])));
        String base=FinishProbe.input(suite);
        DecodeBudget standard=new DecodeBudget(400,23,1024);
        for(int i=0;i<FinishProbe.TOTAL;i++){
            FinishProbe test=FinishProbe.plan(i,base,standard);
            require(test.cancel==(i==4));
            require(test.cap==new int[]{128,1,22,23,128,128}[i]);
            require(test.prompt.equals(base.repeat(i==5?4:1)));
            if(args.length>2)Files.writeString(Paths.get(args[2]),test.id+"\t"+test.cap+"\t"+
                Suite.hash(test.prompt.getBytes(java.nio.charset.StandardCharsets.UTF_8))+"\n",
                StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        }
        for(int failure:new int[]{-1,12,14,15}){
            TaskFlow flow=new TaskFlow(suite);
            Set<String> ids=new HashSet<>();
            int skips=0;
            for(int i=0;i<TaskFlow.TOTAL;i++){
                TaskFlow.Step step=flow.current();
                if(i==13||i==16)require(step.prompt.equals(flow.verifiedProfilePrompt(i==16)));
                require(ids.add(step.id));
                LabProtocol input=new LabProtocol(step.prompt);
                require(!input.user.contains("agentId"));
                if(i<12){
                    require(input.user.contains("\"role\":\"unknown\"")==(i%4==0));
                    require(step.dependency<0);
                }
                if(args.length>1&&failure==-1)Files.writeString(Paths.get(args[1]),step.id+"\t"+Suite.hash(step.prompt.getBytes(java.nio.charset.StandardCharsets.UTF_8))+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);
                if(flow.blocked()){
                    skips++;
                    try{flow.observe(done(AGENT));throw new AssertionError();}catch(IllegalStateException expected){}
                    flow.skip();
                }else{
                    String expected=i==14?CUSTOMER:AGENT;
                    flow.observe(done(i==failure?"broken":expected));
                }
            }
            require(skips==(failure<0?0:failure==14?2:1));
        }
        System.out.println("PASS V9a pinned input, 12 count variants, 5 rate steps, dependency stops");
    }
}
