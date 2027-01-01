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
        for(int failure:new int[]{-1,12,14,15}){
            TaskFlow flow=new TaskFlow(suite);
            Set<String> ids=new HashSet<>();
            int skips=0;
            for(int i=0;i<TaskFlow.TOTAL;i++){
                TaskFlow.Step step=flow.current();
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
