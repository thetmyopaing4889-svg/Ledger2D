package com.cherryai.pilot;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.google.ai.edge.litertlm.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Isolated synthetic experiment. There is deliberately no Cherry database or HTTP client. */
public final class LabActivity extends Activity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();

    private final Object lock=new Object();
    private final List<Button> controls=new ArrayList<>();
    private Runnable active;
    private String stage="idle",caseId="",retry="";

    private Integer tokenLimit;
    private Button copy;
    private String diagnosis;
    private void phase(String name){
        stage=name;
        String line=caseId.isEmpty()?name:caseId+" • "+name;
        runOnUiThread(()->{if(!isDestroyed() && busy)status.setText(line);});
    }
    private volatile boolean cancelled,expired;
    private volatile String report;
    private boolean busy;
    private TextView status;
    private Button run,probe,importModel;
    private String reportName;
    private Button stop,save;
    private LinearLayout panel;
    private Suite suite;
    private File model;
    private int dp(int i){return (int)(getResources().getDisplayMetrics().density*i);}
    private TextView label(String s,int size,int color) {
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        v.setPadding(0,dp(8),0,dp(8));panel.addView(v);return v;
    }
    private Button button(String s, Runnable click) {
        Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextSize(16);
        b.setTextColor(0xffffe6ed);b.setMinHeight(dp(52));
        GradientDrawable g=new GradientDrawable();g.setCornerRadius(dp(18));g.setColor(0xff452437);b.setBackground(g);
        b.setOnClickListener(v->click.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(8);
        panel.addView(b,lp);controls.add(b);return b;
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        model=new File(getNoBackupFilesDir(),"pilot.litertlm");
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xff181219);
        scroll.setOnApplyWindowInsetsListener((v,w)->{
            v.setPadding(w.getSystemWindowInsetLeft(),w.getSystemWindowInsetTop(),w.getSystemWindowInsetRight(),w.getSystemWindowInsetBottom());return w;});
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(20),dp(12),dp(20),dp(24));
        scroll.addView(panel);setContentView(scroll);
        label("CHERRY    /    LOCAL LAB     •     V9b.3",13,0xffff9fbc);
        label("ဖုန်းပေါ်မှာ စမ်းမယ်",24,Color.WHITE);
        label("နမူနာ ၁၇ ခု • CPU • Offline\nApp ထဲက စာရင်းတွေကို ဖတ်တာ၊ ပြင်တာ မလုပ်ပါ။",15,0xffe1ced7);
        status=label("စမ်းသပ်ဖို့ အဆင်သင့်ပါ။",15,0xffffb4c8);status.setTextIsSelectable(true);
        copy=button("အမှားအသေးစိတ် ကူးမယ်",()->{
            if(diagnosis!=null)getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Cherry Lab",diagnosis));
        });
        label("အရင် cherry-v9a.suite နဲ့ V9 model.litertlm ကို ပြန်သုံးပါ။",14,0xffe1ced7);
        button("၁   •   .suite ရွေးမယ်",()->pick(1));
        importModel=button("၂   •   .litertlm ထည့်မယ်",()->pick(2));
        run=button("၃   •   နမူနာ ၁၇ ခု စမ်းမယ်",()->job(this::evaluate,true));
        probe=button("အဖြေဆုံးပုံ ၆ မျိုး စစ်မယ်",()->job(this::probeFinish,true));
        stop=button("ရပ်မယ်",this::cancel);
        save=button("ရလဒ် JSONL ထုတ်မယ်",()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .setType("application/octet-stream").addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_TITLE,reportName),3));
        button("စမ်းသပ် Model ဖျက်မယ်",()->job(()->{
            if(model.exists()&&!model.delete())throw new IOException();
            suite=null;report=null;return "Lab model cleared";
        }));
        enabled(false);
    }
    private void pick(int code) {
        if(code==2 && suite==null){status.setText("အရင်ဆုံး .suite ရွေးပါ။");return;}
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),code);
    }
    private void enabled(boolean running) {
        busy=running;
        for(Button b:controls){b.setEnabled(!running);b.setAlpha(running?.45f:1f);}
        copy.setVisibility(!running && diagnosis!=null?View.VISIBLE:View.GONE);
        importModel.setEnabled(!running && suite!=null);
        importModel.setAlpha(importModel.isEnabled()?1f:.4f);
        run.setEnabled(!running && suite!=null && model.isFile());
        run.setAlpha(run.isEnabled()?1f:.4f);
        probe.setEnabled(run.isEnabled());
        probe.setAlpha(run.isEnabled()?1f:.4f);
        stop.setEnabled(running);stop.setAlpha(running?1f:.4f);
        save.setEnabled(!running && report!=null);save.setAlpha(save.isEnabled()?1f:.4f);
        if(running)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if(result!=RESULT_OK || data==null || data.getData()==null || busy)return;
        Uri uri=data.getData();if(!"content".equals(uri.getScheme()))return;

        if(code==1)job(()->{
            phase("suite.verify");suite=null;report=null;
            suite=new Suite(Suite.read(open(uri)));
            return model.isFile()?"V9b • 17 steps • Model ရှိပြီးသားပါ။":"V9b • 17 steps • model.litertlm ရွေးပါ။";
        });
        if(code==2 && suite!=null)job(()->{
            phase("model.import");report=null;
            try(InputStream in=open(uri)){suite.install(in,model,()->cancelled);}
            return "V9 Model မှန်ပါတယ်။ စမ်းလို့ရပါပြီ။";
        });
        if(code==3 && report!=null)job(()->{
            phase("jsonl.save");
            try(OutputStream out=Objects.requireNonNull(getContentResolver().openOutputStream(uri,"wt"))){
                out.write(report.getBytes(StandardCharsets.UTF_8));
            }return "JSONL ထုတ်ပြီးပါပြီ။";
        });
    }
    private InputStream open(Uri uri)throws IOException{return Objects.requireNonNull(getContentResolver().openInputStream(uri));}
    private void job(Callable<String> task){ job(task,false); }
    private void job(Callable<String> task,boolean taskIsBenchmark) {
        if(busy)return;
        stage="lab";caseId="";retry="";diagnosis=null;
        cancelled=false;expired=false;enabled(true);status.setText("စစ်နေပါတယ်…");
        worker.execute(()->{
            String msg;
            try {msg=task.call();}
            catch(Exception|LinkageError|AssertionError e){
                diagnosis="V9b • CPU • 0.21.0 • Android API "+Build.VERSION.SDK_INT+"\n"+caseId+" "+stage+"\n"
                    +(taskIsBenchmark?LabProtocol.detail(e):e.getClass().getSimpleName())+retry;
                msg=("model.import".equals(stage) ? "V9 model.litertlm ဖိုင်ကို ပြန်စစ်ပါ။" :
                    "suite.verify".equals(stage) ? "cherry-v9a.suite ကို ရွေးပါ။" : "ရပ်သွားပါတယ်။")+"\n"+diagnosis;
            }

            if(expired)diagnosis="V9b • 60 s timeout • "+caseId+" "+stage+retry;
            String done=expired?diagnosis:cancelled?(report!=null && taskIsBenchmark?"ရပ်လိုက်ပါပြီ။ ပြီးသလောက် JSONL ထုတ်နိုင်ပါတယ်။":"ရပ်လိုက်ပါပြီ။"):msg;
            runOnUiThread(()->{if(!isDestroyed()){enabled(false);status.setText(done);}});
        });
    }
    private void cancel(){
        cancelled=true;
        synchronized(lock){if(active!=null)try{active.run();}catch(RuntimeException ignored){}}
    }
    @Override protected void onStop(){if(busy)cancel();super.onStop();}
    @Override protected void onDestroy(){cancel();worker.shutdown();super.onDestroy();}
    private void running()throws InterruptedIOException {if(cancelled)throw new InterruptedIOException();}
    private static final class Measurement {
        DecodeBudget budget;
        boolean requested;
        String failure;
    }
    private DecodeStream.Outcome infer(Engine e,String prompt,JSONObject row,int cap,
                                       boolean cancelFirst,Measurement measure)throws Exception {
        running();
        phase("stream.create");
        DecodeStream result;
        try(Session session=e.createSession(new SessionConfig(null,null,null,null,cap,false))){
            phase("stream.generate");
            Runnable cancelNative=session::cancelProcess;
            result=new DecodeStream(cancelFirst?cancelNative:null);
            synchronized(lock){running();active=cancelNative;}
            try {
                running();
                session.generateContentStream(Collections.singletonList(new InputData.Text(prompt)),result);
                if(cancelled)cancelNative.run();
                result.await(60_000);
                if("timeout".equals(result.outcome(false,false).transport)){
                    expired=true;
                    cancelNative.run();
                }else if(!cancelled && !result.cancelRequested() &&
                    "done".equals(result.outcome(false,false).transport)){
                    // Never reconstruct finish from callback success or token counts.
                    DecodeBudget budget;
                    try {
                        BenchmarkInfo info=session.getBenchmarkInfo();
                        budget=new DecodeBudget(info.getLastPrefillTokenCount(),
                            info.getLastDecodeTokenCount(),info.getMaxNumTokens(),cap);
                    } catch(LiteRtLmJniException | IllegalStateException unavailable) {
                        budget=new DecodeBudget(0,0,0);
                    }
                    if(!"unavailable".equals(budget.status))measure.budget=budget;
                    row.put("budget_status",budget.status);
                    if(!"unavailable".equals(budget.status))row.put("local_prefill",budget.prefill)
                        .put("local_decode",budget.decode).put("context_limit",budget.context);
                }
            } catch(LiteRtLmJniException failure){
                measure.failure=stage;
                throw failure;
            } finally {
                measure.requested=result.cancelRequested();
                synchronized(lock){active=null;}
                phase("stream.close");
            }
        }
        return result.outcome(cancelled,expired);
    }
    private Engine initialize(Integer limit,String cache)throws Exception {
        running();
        tokenLimit=limit;
        phase(limit==null?"engine.config":"engine.config.1024");
        Engine engine=new Engine(new EngineConfig(model.getAbsolutePath(),new Backend.CPU(),null,null,limit,null,cache));
        phase(limit==null?"engine.initialize":"engine.initialize.1024");
        try {engine.initialize();return engine;}
        catch(LiteRtLmJniException err){
            if(engine.isInitialized())engine.close();
            throw err;
        }
    }
    private Engine openEngine()throws Exception {
        try{return initialize(null,getCacheDir().getAbsolutePath());}
        catch(LiteRtLmJniException first){
            if(cancelled||!"engine.initialize".equals(stage))throw first;
            retry+="\nFirst init • "+LabProtocol.detail(first);
            return initialize(1024,null);
        }
    }
    private static long ms(){return SystemClock.elapsedRealtime();}
    private static long pct(long[] sorted,double p){return sorted[(int)Math.ceil(p*sorted.length)-1];}
    private String probeFinish()throws Exception {
        report=null;
        reportName="cherry-v9b-finish.jsonl";
        phase("model.verify");
        try(InputStream in=new FileInputStream(model)){suite.verify(in,null,()->cancelled);}
        String base=FinishProbe.input(suite);
        DecodeBudget reference=null;
        StringBuilder log=new StringBuilder();
        ExperimentalFlags.INSTANCE.setEnableBenchmark(true);
        try(Engine engine=openEngine()){
            for(int i=0;i<FinishProbe.TOTAL;i++){
                running();
                FinishProbe test=FinishProbe.plan(i,base,reference);
                caseId=test.id;
                Measurement measure=new Measurement();
                JSONObject row=new JSONObject().put("lab","V9b-finish-1").put("id",test.id)
                    .put("suite_sha256",suite.fileHash).put("model_sha256",suite.modelHash)
                    .put("runtime","LiteRT-LM 0.21.0").put("backend","CPU")
                    .put("android_sdk",Build.VERSION.SDK_INT).put("output_cap",test.cap)
                    .put("copies",test.copies).put("finish","unknown")
                    .put("prompt_sha256",Suite.hash(test.prompt.getBytes(StandardCharsets.UTF_8)));
                long start=ms();
                DecodeStream.Outcome out;
                try {
                    out=infer(engine,test.prompt,row,test.cap,test.cancel,measure);
                } catch(LiteRtLmJniException rejected){
                    // Keep a synchronous rejection separate from a callback error.
                    row.put("exception_stage",measure.failure==null?stage:measure.failure);
                    out=new DecodeStream.Outcome("exception","discarded","");
                }
                if(cancelled||expired)out=new DecodeStream.Outcome(expired?"timeout":"cancelled","discarded","");
                if(i==0)reference=measure.budget;
                row.put("cancel_requested",measure.requested).put("elapsed_ms",ms()-start)
                    .put("transport",out.transport).put("frame",out.frame).put("raw",out.raw);
                log.append(row).append('\n');
                report=log.toString();
                running();
                if(expired||"protocol_error".equals(out.transport)||"missing".equals(out.transport)||
                    ("exception".equals(out.transport)&&!test.id.equals("context_pressure"))||
                    (i==0&&!"done".equals(out.transport)))throw new IOException("probe interrupted");
            }
            phase("engine.close");
        }
        return "အဖြေဆုံးပုံ ၆ မျိုး စစ်ပြီးပါပြီ။ JSONL ရလဒ်ကို ထုတ်ပါ။";
    }
    private String evaluate()throws Exception {
        reportName="cherry-v9b-phone.jsonl";
        report=null;
        if(suite==null || !model.isFile())return "အရင်ဆုံး suite နဲ့ model ကို ရွေးပါ။";
        phase("model.verify");
        try(InputStream in=new FileInputStream(model)){suite.verify(in,null,()->cancelled);}
        TaskFlow flow=new TaskFlow(suite);
        long[] warm=new long[TaskFlow.TOTAL-1];
        long before=Debug.getPss(),peak=before;
        long cpuStart=android.os.Process.getElapsedCpuTime(),start=ms(),load=0;
        ArrayList<JSONObject> rows=new ArrayList<>();
        boolean complete=false;
        int formed=0,decoded=0,skipped=0;
        try {
            ExperimentalFlags.INSTANCE.setEnableBenchmark(true);
            try(Engine engine=openEngine()){
                load=ms()-start;peak=Math.max(peak,Debug.getPss());
                for(int i=0;i<TaskFlow.TOTAL;i++){
                    running();
                    TaskFlow.Step step=flow.current();
                    caseId=step.id;
                    JSONObject row=new JSONObject().put("id",caseId)
                        .put("prompt_sha256",Suite.hash(step.prompt.getBytes(StandardCharsets.UTF_8)))
                        .put("finish","unknown");
                    if(flow.blocked()){
                        rows.add(row.put("transport","skipped").put("frame","dependency").put("raw",""));
                        skipped++;flow.skip();continue;
                    }
                    long t=ms(),cpu=android.os.Process.getElapsedCpuTime();
                    DecodeStream.Outcome outcome;
                    try {outcome=infer(engine,step.prompt,row,DecodeBudget.CAP,false,new Measurement());}
                    catch(Exception err){
                        rows.add(row.put("transport",expired?"timeout":cancelled?"cancelled":"exception")
                          .put("frame","discarded").put("raw",""));
                        throw err;
                    }
                    if(cancelled)outcome=new DecodeStream.Outcome("cancelled","discarded","");
                    long elapsed=ms()-t;
                    if(decoded>0)warm[decoded-1]=elapsed;
                    decoded++;
                    long pss=Debug.getPss();peak=Math.max(peak,pss);
                    if(outcome.completeFrame())formed++;
                    rows.add(row.put("raw",outcome.raw).put("transport",outcome.transport)
                        .put("frame",outcome.frame).put("observed_eot",outcome.raw.endsWith("<end_of_turn>"))
                        .put("cpu_process_ms",android.os.Process.getElapsedCpuTime()-cpu)
                        .put("elapsed_ms",elapsed).put("pss_kib",pss));
                    running();
                    if(!"done".equals(outcome.transport))throw new IOException("stream incomplete");
                    flow.observe(outcome);
                }
                phase("engine.close");
            }
            running();
            complete=true;
        } finally {
            if(!rows.isEmpty()){
                int n=Math.max(0,decoded-1);
                long[] times=Arrays.copyOf(warm,n);Arrays.sort(times);
                JSONObject info=new JSONObject().put("backend","CPU").put("max_tokens",tokenLimit==null?JSONObject.NULL:tokenLimit)
                    .put("mode","stream_no_template").put("output_cap",DecodeBudget.CAP).put("diagnostic_revision",2).put("lab","V9b")
                    .put("complete",complete).put("rows",rows.size()).put("wire_valid_count",formed)
                    .put("decoded",decoded).put("skipped",skipped)
                    .put("stage",stage).put("init_retry",tokenLimit!=null).put("android_sdk",Build.VERSION.SDK_INT)
                    .put("runtime","LiteRT-LM 0.21.0").put("model_sha256",suite.modelHash)
                    .put("suite_sha256",suite.fileHash).put("model_bytes",suite.bytes).put("engine_init_ms",load)
                    .put("process_cpu_total_ms",android.os.Process.getElapsedCpuTime()-cpuStart)
                    .put("pss_before_kib",before).put("sampled_max_pss_kib",peak).put("warm_n",n);
                if(n>0)info.put("warm_p50_ms",pct(times,.50)).put("warm_p95_ms",pct(times,.95));
                StringBuilder b=new StringBuilder();
                for(JSONObject row:rows)b.append(row.put("run",info)).append('\n');
                report=b.toString();
            }
        }
        return "စမ်းပြီး "+decoded+" / 17 • ကျော်ထား "+skipped+" • ပုံစံမှန် "+formed+
            "\nJSONL ထုတ်ပြီးမှ အဖြေမှန်မမှန် စစ်ပါမယ်။"+
            "\nInit "+load+" ms • Sampled PSS "+(peak/1024)+" MiB";
    }
}
