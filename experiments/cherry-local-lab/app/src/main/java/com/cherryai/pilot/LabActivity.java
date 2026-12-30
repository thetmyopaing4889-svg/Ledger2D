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
    private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();
    private final Object lock=new Object();
    private final List<Button> controls=new ArrayList<>();
    private Runnable active;
    private String stage="idle",caseId="",retry="";
    private boolean rawMode;
    private Integer tokenLimit;
    private Button copy;
    private String diagnosis;
    private void phase(String name){
        stage=name;
        String line=caseId.isEmpty()?name:caseId+" / F036 • "+name;
        runOnUiThread(()->{if(!isDestroyed() && busy)status.setText(line);});
    }
    private volatile boolean cancelled,expired;
    private volatile String report;
    private boolean busy;
    private TextView status;
    private EditText pin;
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
        label("CHERRY    /    LOCAL LAB     •     55c",13,0xffff9fbc);
        label("ဖုန်းပေါ်မှာ စမ်းမယ်",24,Color.WHITE);
        label("နမူနာ ၃၆ ခု • CPU • Offline\nApp ထဲက စာရင်းတွေကို ဖတ်တာ၊ ပြင်တာ မလုပ်ပါ။",15,0xffe1ced7);
        status=label("စမ်းသပ်ဖို့ အဆင်သင့်ပါ။",15,0xffffb4c8);status.setTextIsSelectable(true);
        copy=button("အမှားအသေးစိတ် ကူးမယ်",()->{
            if(diagnosis!=null)getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Cherry Lab",diagnosis));
        });
        button("Model မလိုဘဲ စမ်းရန်",()->job(()->Demo.run()));
        label("V7 စမ်းသပ်ဖိုင်အတွက် SHA-256 ဖြည့်ထားပြီးပါပြီ။",14,0xffe1ced7);
        pin=new EditText(this);pin.setText("711c017bb3fd5493aab77c09d7de0259b225cf6c81e358e853448c13c415434f");pin.setTextSize(14);pin.setSingleLine(true);panel.addView(pin);
        button("၁   •   .suite ရွေးမယ်",()->pick(1));
        button("၂   •   .litertlm ထည့်မယ်",()->pick(2));
        button("၃   •   နမူနာ ၃၆ ခု စမ်းမယ်",()->job(this::evaluate,true));
        stop=button("ရပ်မယ်",this::cancel);
        save=button("ရလဒ် JSONL ထုတ်မယ်",()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .setType("application/octet-stream").addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_TITLE,"cherry-"+suite.variant+"-predictions.jsonl"),3));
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
        busy=running;pin.setEnabled(!running);
        for(Button b:controls){b.setEnabled(!running);b.setAlpha(running?.45f:1f);}
        copy.setVisibility(!running && diagnosis!=null?View.VISIBLE:View.GONE);
        stop.setEnabled(running);stop.setAlpha(running?1f:.4f);
        save.setEnabled(!running && report!=null);save.setAlpha(save.isEnabled()?1f:.4f);
        if(running)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if(result!=RESULT_OK || data==null || data.getData()==null || busy)return;
        Uri uri=data.getData();if(!"content".equals(uri.getScheme()))return;
        String expected=pin.getText().toString().trim();
        if(code==1)job(()->{
            phase("suite.verify");suite=null;report=null;
            suite=new Suite(Suite.read(open(uri)),expected);
            return "Variant "+suite.variant+" • 36 prompts\nModel SHA-256\n"+suite.modelHash;
        });
        if(code==2 && suite!=null)job(()->{
            phase("model.import");report=null;
            try(InputStream in=open(uri)){suite.install(in,model,()->cancelled);}
            return "Model verified • "+suite.variant;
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
                diagnosis="55c • CPU • 0.21.0 • Android API "+Build.VERSION.SDK_INT+"\n"+caseId+" "+stage+"\n"
                    +(taskIsBenchmark?LabProtocol.detail(e):e.getClass().getSimpleName())+retry;
                msg="ရပ်သွားပါတယ် • "+diagnosis;
            }
            if((expired||cancelled)&&taskIsBenchmark)report=null;
            if(expired)diagnosis="55c • 60 s timeout • "+caseId+" "+stage+retry;
            String done=expired?diagnosis:cancelled?"Stopped":msg;
            runOnUiThread(()->{if(!isDestroyed()){if(cancelled&&taskIsBenchmark)report=null;enabled(false);status.setText(done);}});
        });
    }
    private void cancel(){
        cancelled=true;
        synchronized(lock){if(active!=null)try{active.run();}catch(RuntimeException ignored){}}
    }
    @Override protected void onStop(){if(busy)cancel();super.onStop();}
    @Override protected void onDestroy(){cancel();worker.shutdown();timer.shutdownNow();super.onDestroy();}
    private void running()throws InterruptedIOException {if(cancelled)throw new InterruptedIOException();}
    private String timed(Runnable cancelNative,Callable<String> decode)throws Exception {
        synchronized(lock){running();active=cancelNative;}
        ScheduledFuture<?> timeout=null;
        try {
            timeout=timer.schedule(()->{
                synchronized(lock){if(active==cancelNative){expired=true;cancel();}}
            },60,TimeUnit.SECONDS);
            running();
            return decode.call();
        }finally{
            synchronized(lock){active=null;}
            if(timeout!=null)timeout.cancel(false);
        }
    }
    private String conversation(Engine engine,LabProtocol turn)throws Exception {
        phase("conversation.create");
        ConversationConfig cfg=new ConversationConfig(Contents.Companion.of(turn.system),
            Collections.emptyList(),Collections.emptyList(),null,false);
        try(Conversation c=engine.createConversation(cfg)){
            phase("conversation.send");
            String out=timed(c::cancelProcess,()->{
                com.google.ai.edge.litertlm.Message reply=c.sendMessage(turn.user);
                phase("conversation.format");
                StringBuilder text=new StringBuilder();
                if(!reply.getToolCalls().isEmpty())throw new IOException("Structured response");
                for(Content part:reply.getContents().getContents()){
                    if(!(part instanceof Content.Text))throw new IOException("Non-text response");
                    text.append(((Content.Text)part).getText());
                }
                if(text.length()==0)throw new IOException("Empty response");
                return text.toString();
            });
            phase("conversation.close");
            return out;
        }
    }
    private String infer(Engine e,String prompt,int index)throws Exception {
        running();
        if(!rawMode){
            phase("fixture.split");
            LabProtocol turn=new LabProtocol(prompt);
            try{return conversation(e,turn);}
            catch(LiteRtLmJniException|IOException ex){
                if(!LabProtocol.rawRetry(index,stage,cancelled)||ex.getSuppressed().length!=0)throw ex;
                retry+="\nFirst mode • "+stage+" "+LabProtocol.detail(ex);
                rawMode=true;
            }
        }
        running();
        phase("raw.create");
        // The signed fixture already contains its full template.
        try(Session session=e.createSession(new SessionConfig(null,null,null,null,null,false))){
            phase("raw.generate");
            String answer=timed(session::cancelProcess,()->session.generateContent(
                Collections.singletonList(new InputData.Text(prompt))));
            phase("raw.close");
            return answer;
        }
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
    private static Map<String,Object> unpack(JSONObject j)throws JSONException {
        Map<String,Object> m=new HashMap<>();
        for(Iterator<String> it=j.keys();it.hasNext();) {
            String k=it.next();Object x=j.get(k);
            m.put(k,x instanceof JSONObject?unpack((JSONObject)x):x);
        }
        return m;
    }
    private static long ms(){return SystemClock.elapsedRealtime();}
    private static long pct(long[] sorted,double p){return sorted[(int)Math.ceil(p*sorted.length)-1];}
    private String evaluate()throws Exception {
        report=null;
        if(suite==null || !model.isFile())return "အရင်ဆုံး suite နဲ့ model ကို ရွေးပါ။";
        rawMode=false;phase("model.verify");
        try(InputStream in=new FileInputStream(model)){suite.verify(in,null,()->cancelled);}
        String[] rows=suite.fixtures.split("\n");
        Suite.require(rows.length==suite.prompts.size());
        ArrayList<JSONObject> results=new ArrayList<>();
        long[] warm=new long[rows.length-1];
        long before=Debug.getPss(),peak=before;
        long cpuStart=android.os.Process.getElapsedCpuTime();
        running();
        long start=ms();
        Engine engine=openEngine();
        long load=ms()-start;
        try(Engine initialized=engine) {
            peak=Math.max(peak,Debug.getPss());
            for(int i=0;i<rows.length;i++) {
                running();
                JSONObject r=new JSONObject(rows[i]),goal=r.getJSONObject("cloud_goal");
                String id=r.getString("id");
                Suite.require(id.equals(String.format(Locale.ROOT,"F%03d",i+1)));
                Bridge.Goal g=new Bridge.Goal(goal.getString("instruction"),unpack(goal.getJSONObject("slots")));
                caseId=id;final int index=i;
                long t=ms(),cpu=android.os.Process.getElapsedCpuTime();
                String prompt=suite.prompts.get(i);
                ShadowFlow.Outcome step=ShadowFlow.step(new Bridge.Turn(),g,unpack(r.getJSONObject("trusted_phone_fixture")),
                    (input,evidence)->infer(initialized,prompt,index));
                running();phase("result.check");String raw=step.raw;
                long elapsed=ms()-t;if(i>0)warm[i-1]=elapsed;
                Suite.require(raw!=null && raw.length()<=8192);
                long pss=Debug.getPss();peak=Math.max(peak,pss);
                Bridge.Result inspect=step.result;
                results.add(new JSONObject().put("id",id).put("raw",raw).put("prediction",new JSONObject(inspect.prediction))
                  .put("guard",inspect.status).put("next",step.next).put("cpu_process_ms",android.os.Process.getElapsedCpuTime()-cpu).put("elapsed_ms",elapsed).put("pss_kib",pss));
            }
            phase("engine.close");
        }
        running();phase("report");Arrays.sort(warm);
        JSONObject info=new JSONObject().put("backend","CPU").put("max_tokens",tokenLimit==null?JSONObject.NULL:tokenLimit)
          .put("mode",rawMode?"raw_no_template":"system_user").put("sampler","runtime_default")
          .put("init_retry",tokenLimit!=null).put("first_prompt_retry",rawMode).put("lab","55c").put("android_sdk",Build.VERSION.SDK_INT)
          .put("runtime","LiteRT-LM 0.21.0").put("variant",suite.variant).put("model_sha256",suite.modelHash)
          .put("suite_sha256",suite.fileHash).put("model_bytes",suite.bytes).put("engine_init_ms",load)
          .put("process_cpu_total_ms",android.os.Process.getElapsedCpuTime()-cpuStart).put("pss_before_kib",before).put("sampled_max_pss_kib",peak).put("warm_n",warm.length)
          .put("warm_p50_ms",pct(warm,.50)).put("warm_p95_ms",pct(warm,.95));
        StringBuilder s=new StringBuilder();
        for(JSONObject o:results)s.append(o.put("run",info)).append('\n');
        running();report=s.toString();
        return "36 / 36 • "+suite.variant+" • CPU "+(rawMode?"raw":"chat")+"\nInit "+load+" ms • warm p50 / p95\n"+pct(warm,.50)+" / "+pct(warm,.95)+" ms\nSampled max PSS "+peak+" KiB";
    }
}
