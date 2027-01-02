package com.cherryai.pilot;

import com.google.ai.edge.litertlm.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Preview diagnostic only. No app adapter, user text, identifiers, rates or network. */
public final class CombinedV9 {
    private final File directory,suiteFile,model;
    private static final AtomicBoolean BUSY=new AtomicBoolean();
    public CombinedV9(File privateRoot) {
        directory=new File(privateRoot,"cherry-v9");
        suiteFile=new File(directory,"v9.suite");
        model=new File(directory,"v9.litertlm");
    }
    public boolean hasSuite(){return suiteFile.isFile();}
    public boolean installed(){return hasSuite()&&model.isFile();}
    private Suite load() throws IOException {
        return new Suite(Suite.read(new FileInputStream(suiteFile)));
    }
    public void install(InputStream source,boolean isModel,BooleanSupplier cancelled) throws IOException {
        if(!BUSY.compareAndSet(false,true))throw new IOException("busy");
        try {
            Suite.require(directory.isDirectory()||directory.mkdirs());
            if(isModel){
                load().install(source,model,cancelled);
            } else {
                byte[] data=Suite.read(source);
                new TaskFlow(new Suite(data));
                File tmp=File.createTempFile("suite",".partial",directory);
                try {
                    try(FileOutputStream out=new FileOutputStream(tmp)){
                        out.write(data);
                        out.getFD().sync();
                    }
                    if(cancelled.getAsBoolean())throw new InterruptedIOException();
                    Files.move(tmp.toPath(),suiteFile.toPath(),StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
                } finally {tmp.delete();}
            }
        } finally {BUSY.set(false);}
    }
    public void remove() throws IOException {
        if(!BUSY.compareAndSet(false,true))throw new IOException("busy");
        try {
            Files.deleteIfExists(model.toPath());
            Files.deleteIfExists(suiteFile.toPath());
        } finally {BUSY.set(false);}
    }
    static String comparison(DecodeStream.Outcome out,boolean customer){
        if(!out.completeFrame())return "unavailable";
        Map<String,String> parsed=V9Decision.shape(out.raw);
        if(parsed==null)return "unavailable";
        if(parsed.containsKey("no_call"))return "no_call";
        return "profile".equals(parsed.get("action")) &&
            (customer?"customer":"agent").equals(parsed.get("role"))?"match":"mismatch";
    }
    private static long ms(long start){return (System.nanoTime()-start)/1_000_000L;}
    @androidx.annotation.OptIn(markerClass = ExperimentalApi.class)
    public String observe(boolean customer,BooleanSupplier cancelled){
        if(!BUSY.compareAndSet(false,true))return "busy / skipped";
        long start=System.nanoTime();
        String phase="verify";
        try {
            Suite suite=load();
            try(InputStream in=new FileInputStream(model)){suite.verify(in,null,cancelled);}
            String prompt=new TaskFlow(suite).verifiedProfilePrompt(customer);
            long verified=ms(start);
            if(cancelled.getAsBoolean())return "cancelled";
            phase="initialize";
            ExperimentalFlags.INSTANCE.setEnableBenchmark(true);
            PreviewStream stream=new PreviewStream();
            DecodeBudget budget=new DecodeBudget(0,0,0);
            boolean timeout=false;
            long loaded;
            try(Engine engine=new Engine(new EngineConfig(model.getAbsolutePath(),
                    new Backend.CPU(),null,null,1024,null,null))){
                engine.initialize();
                loaded=ms(start);
                if(cancelled.getAsBoolean())return "cancelled";
                phase="session";
                try(Session session=engine.createSession(new SessionConfig(null,null,null,null,DecodeBudget.CAP,false))){
                    phase="generate";
                    session.generateContentStream(Collections.singletonList(new InputData.Text(prompt)),stream.receiver);
                    try {
                        stream.receiver.await(60_000);
                    } catch(InterruptedException interrupted){
                        session.cancelProcess();
                        throw interrupted;
                    }
                    String state=stream.receiver.outcome(false,false).transport;
                    timeout="timeout".equals(state);
                    if(timeout||cancelled.getAsBoolean())session.cancelProcess();
                    else if("done".equals(state)){
                        try {
                            BenchmarkInfo info=session.getBenchmarkInfo();
                            budget=new DecodeBudget(info.getLastPrefillTokenCount(),
                                info.getLastDecodeTokenCount(),info.getMaxNumTokens());
                        } catch(LiteRtLmJniException | IllegalStateException unavailable){
                            // Never infer a positive stop from a complete frame.
                        }
                    }
                    phase="close";
                }
            }
            boolean stopped=cancelled.getAsBoolean();
            DecodeStream.Outcome out=stream.receiver.outcome(stopped,timeout);
            return (customer?"customer":"agent")+" profile / CPU / "+out.transport+
                " / frame="+out.frame+" / proposal="+comparison(out,customer)+
                "\nverify_ms="+verified+" / load_ms="+(loaded-verified)+" / total_ms="+ms(start)+
                "\nbudget="+budget.status+("unavailable".equals(budget.status)?"":" / prefill="+budget.prefill+
                " / decode="+budget.decode+" / context="+budget.context)+
                "\nstop="+stream.stop(budget,stopped,timeout);
        } catch(InterruptedException interrupted){
            Thread.currentThread().interrupt();
            return "cancelled";
        } catch(Exception | LinkageError failure){
            if(cancelled.getAsBoolean())return "cancelled";
            return phase+" / "+failure.getClass().getSimpleName()+" / total_ms="+ms(start);
        } finally {BUSY.set(false);}
    }
}
