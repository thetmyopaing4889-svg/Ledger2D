package com.myanmar.cherrydirectcapture;

import android.accessibilityservice.AccessibilityService;
import com.myanmar.ledger2d.R;
import com.myanmar.ledger2d.feature.main.DirectEntryJournal;
import com.myanmar.ledger2d.feature.main.DirectEntryTextPolicy;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.os.Build;
import android.os.PowerManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.List;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.FrameLayout;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;

public final class CaptureService extends AccessibilityService {
    // Session is explicit and in-memory; process death or unbind disarms.
    private static boolean session;
    private static CaptureService instance;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean selfTest;
    private int sessionBaseline;
    private String sessionId="", targetPackage="", observedTitle="";
    private boolean screenReceiverRegistered;
    private int importWindow=-1;
    private SmartSessionPage pageCursor=new SmartSessionPage();
    private long lastPageTap=-2000L;
    private void interruptImport(){
        SmartCompare.invalidate(this);
        endSession();
    }
    private final BroadcastReceiver screenReceiver=new BroadcastReceiver() {
        @Override public void onReceive(Context c,Intent intent) {
            if(Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                interruptImport();
                record("screen off; session stopped");
            }
        }
    };
    private static boolean ownActivityVisible;
    private final Runnable testTimeout=()->finishSelfTest("timeout; no self-test click");
    private WindowManager manager;
    private LinearLayout overlay;
    private Button capture;
    private ImageButton orb;
    private TextView counter;
    private CaptureStore store;
    static String targetDiagnostic(Context c) {
        return c.getSharedPreferences("capture_health",MODE_PRIVATE).getString("target","no target event yet");
    }
    static String captureDiagnostic(Context c) {
        return c.getSharedPreferences("capture_health",MODE_PRIVATE).getString("capture","no capture attempt yet");
    }
    static String messengerDiagnostic(Context c) {
        return c.getSharedPreferences("capture_health",MODE_PRIVATE).getString("messenger_structure","စစ်ဆေးမှု မရှိသေးပါ။");
    }
    private void recordMessenger(String report){
        getSharedPreferences("capture_health",MODE_PRIVATE).edit().putString("messenger_structure",report).apply();
    }
    private void recordTarget(String reason) {
        getSharedPreferences("capture_health",MODE_PRIVATE).edit().putString("target",reason).apply();
    }
    private void recordCapture(String reason) {
        getSharedPreferences("capture_health",MODE_PRIVATE).edit().putString("capture",reason).apply();
    }

    static boolean connected() { return instance!=null && instance.screenReceiverRegistered; }
    static boolean armed() { return connected() && session; }
    static boolean beginSession() { return beginSession(""); }
    static boolean beginSession(String pkg) {
        if(!connected() || instance.locked() || !DirectEntryJournal.hasPendingCapture(instance) || !MessengerStructure.previewSupported(pkg) || CapturePermission.status(instance)!=PermissionState.Status.READY) return false;
        endSession();
        if(!pkg.isEmpty() && !CapturePolicy.target(pkg)) return false;
        String token=DirectEntryJournal.captureToken(instance);
        if(token.startsWith("si_")&&SmartCompare.targetTitle(instance,pkg).isEmpty())return false;
        instance.targetPackage=pkg;instance.observedTitle="";instance.importWindow=-1;
        instance.pageCursor=new SmartSessionPage();
        instance.lastPageTap=-2000L;
        instance.sessionId=instance.store.beginBatch(pkg);
        session=true;
        instance.sessionBaseline=instance.store.count();
        instance.record("session started; open authorized test chat");
        instance.recordTarget("checked only on explicit capture");
        instance.recordCapture("no capture attempt yet");
        instance.recordMessenger("စစ်ဆေးမှု မရှိသေးပါ။");
        instance.recordOverlay("creating session overlay");
        instance.show();
        if(instance.overlay==null) {
            endSession();
            instance.record("session could not start: overlay unavailable");
            return false;
        }
        if(token.startsWith("si_")){
            CaptureService service=instance;
            service.handler.postDelayed(()->{
                if(armed()&&token.equals(DirectEntryJournal.captureToken(service)))service.interruptImport();
            },15*60*1000L);
        }
        return true;
    }
    static void endSession() {
        session=false;
        if(instance!=null) {
            instance.handler.removeCallbacksAndMessages(null);
            if(instance.selfTest) instance.finishSelfTest("stopped");
            instance.hide();
            instance.closeBatch();
            instance.record("session stopped");
        }
    }
    private void closeBatch() {
        if(store!=null && !sessionId.isEmpty()) store.stopBatch(sessionId);
        sessionId=""; targetPackage=""; observedTitle="";
    }
    static String diagnostic(Context c) {
        return c.getSharedPreferences("capture_health",MODE_PRIVATE)
                .getString("state","no service connection recorded");
    }
    private void record(String reason) {
        // Never include text, node contents, chat names or non-target package names.
        getSharedPreferences("capture_health",MODE_PRIVATE).edit()
            .putString("state",reason).apply();
    }
    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        session=false;
        instance=this;
        manager=(WindowManager)getSystemService(WINDOW_SERVICE);
        if(store==null) store=new CaptureStore(this);
        if(!screenReceiverRegistered) {
            IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_OFF);
            if(Build.VERSION.SDK_INT>=33) registerReceiver(screenReceiver,filter,Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(screenReceiver,filter);
            screenReceiverRegistered=true;
        }
        record("service connected; start session");
        lifecycle("connected");
    }
    private boolean locked() {
        KeyguardManager km=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);
        PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);
        return (km!=null && km.isKeyguardLocked()) || (pm!=null && !pm.isInteractive());
    }
    private String category(String pkg) {
        if(CapturePolicy.target(pkg)) return pkg;
        if(getPackageName().equals(pkg)) return "test app";
        if("com.android.systemui".equals(pkg)) return "system UI";
        return pkg.isEmpty()?"no root":"other app";
    }
    // The session overlay is intentionally independent of Activity focus and roots.
    // No package/tree query on app transitions. Self-test remains own-app only.
    static void activityVisible(boolean visible) {
        ownActivityVisible=visible;
        if(!visible && instance!=null && instance.selfTest)
            instance.finishSelfTest("cancelled: left test app");
    }
    static int sessionSaved() {
        return armed() && instance.store!=null
            ? Math.max(0,instance.store.count()-instance.sessionBaseline) : 0;
    }
    static void testOverlay() {
        if(instance==null) return;
        endSession();
        if(!ownActivityVisible || instance.locked()) {
            instance.recordSelfTest("refused: test app not visible or device locked");
            return;
        }
        instance.selfTest=true;
        instance.recordSelfTest("creating accessibility overlay");
        instance.show(); // independent of getRootInActiveWindow and event routing
        if(instance.selfTest) instance.handler.postDelayed(instance.testTimeout,15000);
    }
    static String selfTestDiagnostic(Context c) {
        return c.getSharedPreferences("capture_health",MODE_PRIVATE).getString("self_test","not tested");
    }
    private void recordSelfTest(String reason) {
        getSharedPreferences("capture_health",MODE_PRIVATE).edit().putString("self_test",reason).apply();
    }
    private void finishSelfTest(String reason) {
        handler.removeCallbacks(testTimeout);
        selfTest=false;
        hide();
        recordSelfTest(reason);
    }
    static String windowDiagnostic(Context c) {
        return c.getSharedPreferences("capture_health",MODE_PRIVATE).getString("windows","no capture attempt");
    }
    // Explicit capture press only: record coarse package categories and window metadata,
    // not names, message contents, accessibility descriptions or hidden-window content.
    private void recordWindows(String source) {
        StringBuilder out=new StringBuilder(source);
        try {
            List<AccessibilityWindowInfo> windows=getWindows();
            int seen=0;
            for(AccessibilityWindowInfo w:windows) {
                try {
                    if(seen++>=12) continue;
                    out.append("; type=").append(w.getType()).append(" active=").append(w.isActive())
                        .append(" focused=").append(w.isFocused());
                    if(w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION &&
                       (w.isActive() || w.isFocused())) {
                        AccessibilityNodeInfo root=w.getRoot();
                        if(root!=null) try {
                            out.append(" app=").append(category(root.getPackageName()==null?"":root.getPackageName().toString()));
                        } finally {root.recycle();}
                    }
                } finally {w.recycle();}
            }
        } catch(RuntimeException e) {out.append("; error=").append(e.getClass().getSimpleName());}
        getSharedPreferences("capture_health",MODE_PRIVATE).edit().putString("windows",out.toString()).apply();
    }
    static String overlayDiagnostic(Context c) {
        return c.getSharedPreferences("capture_health",MODE_PRIVATE).getString("overlay","not tested");
    }
    private void recordOverlay(String reason) {
        getSharedPreferences("capture_health",MODE_PRIVATE).edit().putString("overlay",reason).apply();
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        // No app detection, tree access, or text collection on events.
        if((armed() || selfTest) && locked()) interruptImport();
    }
    private void show() {
        if(overlay!=null) return;
        if(manager==null) {
            if(selfTest) finishSelfTest("failed: WindowManager unavailable");
            else recordOverlay("failed: WindowManager unavailable");
            return;
        }
        final boolean testing=selfTest;
        LinearLayout layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        if(!testing){showOrb(layout);return;}
        capture=new Button(this); capture.setAllCaps(false);
        capture.setTextColor(Color.WHITE); capture.setBackgroundColor(Color.rgb(170,24,61));
        refresh();
        if(testing) capture.setText("Overlay စမ်းမည်");
        capture.setOnClickListener(v->{
            if(testing) {
                if(selfTest && ownActivityVisible && !locked()) {
                    finishSelfTest("PASS: self-test click received; no chat read");
                    toast("Overlay ခလုတ် အလုပ်လုပ်သည်");
                }
            } else if(!selfTest) captureOnce();
        });
        Button stop=new Button(this); stop.setAllCaps(false); stop.setText("Stop");
        stop.setOnClickListener(v->endSession());
        layout.addView(capture); layout.addView(stop);
        WindowManager.LayoutParams params=new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.END|Gravity.CENTER_VERTICAL;
        if(testing) layout.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {
                if(selfTest) recordSelfTest("attached; press floating Overlay test button");
            }
            @Override public void onViewDetachedFromWindow(View v) {}
        });
        try {
            manager.addView(layout,params); overlay=layout;
            if(testing) {
                recordSelfTest(layout.isAttachedToWindow()?"attached; press floating Overlay test button":"addView returned; awaiting attachment");
            } else recordOverlay("session overlay added; retained until stop");
        } catch(RuntimeException e) {
            capture=null;
            if(testing) finishSelfTest("addView failed: "+e.getClass().getSimpleName());
            else recordOverlay("overlay failed: "+e.getClass().getSimpleName());
        }
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable round(int color,int radius){
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(radius));return bg;
    }
    private void showOrb(LinearLayout layout){
        layout.setGravity(Gravity.CENTER_HORIZONTAL);
        layout.setPadding(dp(3),dp(3),dp(3),dp(3));
        FrameLayout frame=new FrameLayout(this);
        orb=new ImageButton(this);
        orb.setImageResource(R.drawable.btn_cherry_orb);
        orb.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        orb.setPadding(0,0,0,0);
        orb.setBackground(round(Color.WHITE,32));orb.setClipToOutline(true);
        orb.setElevation(dp(3));orb.setContentDescription("စာဖမ်းမည်");
        FrameLayout.LayoutParams imageParams=new FrameLayout.LayoutParams(dp(54),dp(54),Gravity.CENTER);
        frame.addView(orb,imageParams);
        counter=new TextView(this);counter.setTextColor(Color.WHITE);counter.setTextSize(11);
        counter.setGravity(Gravity.CENTER);counter.setBackground(round(Color.rgb(135,15,49),14));
        counter.setPadding(dp(4),0,dp(4),0);
        FrameLayout.LayoutParams countParams=new FrameLayout.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,dp(20),Gravity.TOP|Gravity.END);
        frame.addView(counter,countParams);
        layout.addView(frame,new LinearLayout.LayoutParams(dp(66),dp(62)));
        if(!SmartCompare.targetTitle(this,targetPackage).isEmpty()){
            Button find=new Button(this);
            find.setText("ရှာ");find.setTextSize(12);find.setTextColor(Color.WHITE);
            find.setContentDescription("Search အကွက်မှာ Chat အမည် ဖြည့်မည်");
            find.setMinWidth(0);find.setMinimumWidth(0);find.setMinimumHeight(0);find.setMinHeight(0);
            find.setPadding(0,0,0,0);find.setBackground(round(Color.rgb(82,41,94),14));
            find.setOnClickListener(v->fillOwnerSearch());
            layout.addView(find,new LinearLayout.LayoutParams(dp(60),dp(34)));
            smartButton(layout,"ဖွင့်","တစ်ခုတည်း ကိုက်ညီသော Chat ဖွင့်မည်",v->openOwnerResult());
            smartButton(layout,"ပွဲစစ်","ယခုပွဲ စာကိုရွေးပြီး တစ်မျက်နှာ ရွှေ့မည်",v->{
                long now=android.os.SystemClock.elapsedRealtime();
                if(now-lastPageTap<1000L)return;
                lastPageTap=now;
                captureOnce(true);
            });
        }
        Button stop=new Button(this);stop.setAllCaps(false);stop.setText("Stop");stop.setTextSize(11);
        stop.setMinWidth(0);stop.setMinimumWidth(0);stop.setMinHeight(0);stop.setMinimumHeight(0);
        stop.setPadding(dp(4),0,dp(4),0);stop.setBackground(round(Color.rgb(125,17,45),14));stop.setTextColor(Color.WHITE);
        layout.addView(stop,new LinearLayout.LayoutParams(dp(60),dp(32)));
        stop.setOnClickListener(v->{
            stopAndReturn();
        });
        WindowManager.LayoutParams params=new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.TOP|Gravity.START;
        android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();
        params.x=Math.max(0,metrics.widthPixels-dp(80));params.y=Math.max(0,metrics.heightPixels/2-dp(50));
        orb.setOnClickListener(v->captureOnce());
        orb.setOnTouchListener(new View.OnTouchListener(){
            float downX,downY;int startX,startY;boolean dragged;
            final int slop=ViewConfiguration.get(CaptureService.this).getScaledTouchSlop();
            @Override public boolean onTouch(View v,MotionEvent event){
                switch(event.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        downX=event.getRawX();downY=event.getRawY();startX=params.x;startY=params.y;dragged=false;return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx=event.getRawX()-downX,dy=event.getRawY()-downY;
                        if(Math.abs(dx)>slop||Math.abs(dy)>slop)dragged=true;
                        if(dragged && overlay==layout){
                            android.util.DisplayMetrics m=getResources().getDisplayMetrics();
                            params.x=OrbPosition.clamp(startX+Math.round(dx),m.widthPixels,layout.getWidth());
                            params.y=OrbPosition.clamp(startY+Math.round(dy),m.heightPixels,layout.getHeight()+dp(32));
                            try{manager.updateViewLayout(layout,params);}catch(RuntimeException ignored){}
                        }return true;
                    case MotionEvent.ACTION_UP:
                        if(!dragged)v.performClick();return true;
                    case MotionEvent.ACTION_CANCEL:return true;
                    default:return true;
                }
            }
        });
        try{manager.addView(layout,params);overlay=layout;refresh();recordOverlay("session orb added");}
        catch(RuntimeException e){orb=null;counter=null;recordOverlay("orb failed: "+e.getClass().getSimpleName());}
    }
    private void smartButton(LinearLayout layout,String label,String description,View.OnClickListener action){
        Button button=new Button(this);
        button.setText(label);button.setTextSize(12);button.setTextColor(Color.WHITE);
        button.setContentDescription(description);button.setMinWidth(0);button.setMinimumWidth(0);
        button.setMinimumHeight(0);button.setMinHeight(0);button.setPadding(0,0,0,0);
        button.setBackground(round(Color.rgb(87,32,76),14));button.setOnClickListener(action);
        layout.addView(button,new LinearLayout.LayoutParams(dp(60),dp(36)));
    }
    private boolean smartReady(String pkg,String title,int window){
        if(!armed()||locked()||ownActivityVisible||selfTest||!targetPackage.equals(pkg)||
           CapturePermission.status(this)!=PermissionState.Status.READY||
           title.isEmpty()||!title.equals(SmartCompare.targetTitle(this,pkg))||
           !SmartCompare.allows(this,pkg,title))return false;
        AccessibilityNodeInfo fresh=getRootInActiveWindow();
        if(fresh==null)return false;
        try{return fresh.getWindowId()==window&&pkg.contentEquals(String.valueOf(fresh.getPackageName()));}
        finally{fresh.recycle();}
    }
    private void openOwnerResult(){
        if(!armed()||locked()||ownActivityVisible||selfTest||importWindow!=-1)return;
        final String pkg=targetPackage,title=SmartCompare.targetTitle(this,pkg);
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null)return;
        try{
            int window=root.getWindowId();
            if(smartReady(pkg,title,window)&&SmartNavigation.openResult(root,pkg,title,()->smartReady(pkg,title,window))){
                toast("Chat ပိုင်ရှင် စစ်ပြီး ပွဲစစ် ကိုနှိပ်ပါ။");return;
            }
        }catch(RuntimeException ignored){}finally{root.recycle();}
        toast("တစ်ခုတည်း ကိုက်ညီကြောင်း မစစ်နိုင်ပါ။ ကိုယ်တိုင် ရွေးပါ။");
    }
    private void handlePage(SmartSessionPage.Page page,String pkg,String title,int window){
        pageCursor.commit(page);
        importWindow=window;
        observedTitle=title;
        String summary="ဖမ်းထားသော မျက်နှာ "+sessionSaved()+" · ";
        if(page.getDecision().getMove()==SmartSessionPage.Move.STOP){
            toast(summary+page.getDecision().getReason());return;
        }
        AccessibilityNodeInfo active=getRootInActiveWindow();
        boolean moved=false;
        if(active!=null)try{
            moved=SmartNavigation.move(active,pkg,title,window,page,()->smartReady(pkg,title,window));
        }catch(RuntimeException ignored){}finally{active.recycle();}
        toast(summary+(moved?"ရွှေ့ပြီးရင် ပွဲစစ် ထပ်နှိပ်ပါ။":"ကိုယ်တိုင်ရွှေ့ပြီး ပြန်စစ်ပါ။"));
    }
    // An explicit owner gesture fills one empty, focused native search box.
    // No result clicks, composer access, IME actions, clipboard or message sending.
    private void fillOwnerSearch(){
        if(!armed()||locked()||ownActivityVisible||selfTest||importWindow!=-1||
            CapturePermission.status(this)!=PermissionState.Status.READY)return;
        String title=SmartCompare.targetTitle(this,targetPackage);
        if(title.isEmpty()||!SmartCompare.allows(this,targetPackage,title))return;
        AccessibilityNodeInfo root=getRootInActiveWindow(),field=null;
        if(root==null)return;
        try{
            if(!targetPackage.equals(String.valueOf(root.getPackageName())))return;
            field=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            if(field==null||!field.refresh()||field.getWindowId()!=root.getWindowId()||
                !targetPackage.equals(String.valueOf(field.getPackageName()))||
                !field.isVisibleToUser()||!field.isFocused()||!field.isEnabled()||!field.isEditable()||field.isPassword()||
                !"android.widget.EditText".equals(String.valueOf(field.getClassName()))||
                !SmartSearchPolicy.permits(targetPackage,field.getViewIdResourceName(),String.valueOf(field.getHintText()))||
                !android.text.TextUtils.isEmpty(field.getText())&&!field.isShowingHintText()){
                toast("Search အကွက် အလွတ်ကို နှိပ်ပါ။ မရရင် ကိုယ်တိုင်ရှာပါ။");return;
            }
            android.os.Bundle args=new android.os.Bundle();
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,title);
            if(armed()&&!locked()&&field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args))
                toast("ရလဒ်စစ်ပြီး ဖွင့် ကိုနှိပ်ပါ။");
            else toast("ကိုယ်တိုင် ရှာဖွင့်ပါ။");
        }catch(RuntimeException ex){toast("ကိုယ်တိုင် ရှာဖွင့်ပါ။");}
        finally{if(field!=null)field.recycle();root.recycle();}
    }
    private void stopAndReturn(){
        String stopped=sessionId;
        // Close capture first. Request foreground activity from the explicit overlay click
        // while its window is still attached, then remove it even if the OS refuses.
        session=false;handler.removeCallbacksAndMessages(null);
        try{
            closeBatch();
            Intent intent=new Intent(this,BatchActivity.class).setAction(BatchActivity.REVIEW_ACTION)
                .putExtra("review_batch",stopped)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            getSharedPreferences("capture_health",MODE_PRIVATE).edit().putString("return","requested").apply();
            startActivity(intent);
        }catch(RuntimeException e){
            getSharedPreferences("capture_health",MODE_PRIVATE).edit().putString("return","failed: "+e.getClass().getSimpleName()).apply();
            toast("Test App ကို ပြန်ဖွင့်ပါ");
        }finally{hide();record("session stopped");}
    }
    private void refresh() {
        if(capture!=null) capture.setText("🍒 ဖမ်းမည် ("+sessionSaved()+")");
        if(counter!=null) counter.setText(""+sessionSaved());
    }
    private void hide() {
        if(overlay!=null && manager!=null) {
            try { manager.removeViewImmediate(overlay); } catch(RuntimeException ignored) {}
        }
        overlay=null; capture=null; orb=null; counter=null;
    }
    private void captureOnce(){captureOnce(false);}
    private void captureOnce(boolean guided) {
        String source="overlay";
        if(!armed() || locked() || ownActivityVisible || selfTest || !DirectEntryJournal.hasPendingCapture(this) || CapturePermission.status(this)!=PermissionState.Status.READY) {
            recordCapture(source+": refused; session stopped, locked or test app visible");
            toast("ရွေးထားသော Chat ကို ဖွင့်ပါ"); return;
        }
        // Only the explicit capture tap scans a message timeline.
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null) {
            recordCapture(source+": no active root");
            recordWindows(source);
            toast("Chat ကို ထိပြီး ထပ်ဖမ်းပါ"); return;
        }
        try {
            String pkg=root.getPackageName()==null?"":root.getPackageName().toString();
            recordTarget("explicit tap: "+category(pkg));
            if(!CapturePolicy.allowExplicit(armed(),locked(),ownActivityVisible,selfTest,pkg) ||
                (!targetPackage.isEmpty() && !targetPackage.equals(pkg))) {
                recordCapture(source+": active root not target: "+category(pkg));
                toast("ရွေးထားသော Chat ကို ဖွင့်ပါ"); return;
            }
            if(!MessengerStructure.previewSupported(pkg))return;
            boolean smart=DirectEntryJournal.captureToken(this).startsWith("si_");
            if(guided&&!smart)return;
            if(smart&&(SmartCompare.targetTitle(this,pkg).isEmpty()||root.getWindowId()<0||
                (importWindow!=-1&&importWindow!=root.getWindowId()))){
                toast("Chat ပြတင်းပေါက် ပြောင်းသွားပါတယ်။ ပြန်စပါ။");interruptImport();return;
            }
            JSONArray nodes=new JSONArray();
            JSONObject messengerCaptureDiagnostic=null;
            JSONObject viberCaptureDiagnostic=null;
            if(MessengerStructure.PKG.equals(pkg)){
                Rect viewport=new Rect();root.getBoundsInScreen(viewport);
                MessengerDiagnostics evidence=new MessengerDiagnostics();
                JSONArray nodeDump=new JSONArray();
                int[] budget=new int[]{0,0,0};
                recordMessenger("Messenger structure: attempt started");
                JSONArray markers=smart?new JSONArray():null;
                collectMessenger(root,nodes,nodeDump,budget,0,"0",evidence,"","",viewport,markers);
                MessengerStructure.Result result=MessengerStructure.filter(nodes,viewport.left,viewport.top,viewport.right,viewport.bottom);
                recordMessenger(evidence.report(result.reason,result.messages.length(),viewport.width(),viewport.height())+"\nexcludedMediaOrLink="+result.excludedMedia);
                recordCapture(source+": messenger "+result.reason+"; candidates="+result.messages.length());
                messengerCaptureDiagnostic=new JSONObject()
                    .put("viewport",new JSONArray().put(viewport.left).put(viewport.top).put(viewport.right).put(viewport.bottom))
                    .put("node_dump",nodeDump).put("visited_nodes",budget[0])
                    .put("node_dump_truncated",budget[2]>0)
                    .put("filter_reason",result.reason).put("filtered_message_count",result.messages.length())
                    .put("excluded_media_or_link",result.excludedMedia);
                if(markers!=null)messengerCaptureDiagnostic.put("session_markers",markers);
                if(result.messages.length()==0){toast("Chat စာစောင် အတည်မပြုနိုင်ပါ — မူရင်း Chat ကို ပြန်စစ်ပါ");return;}
                if(!observedTitle.isEmpty()&&!observedTitle.equals(result.title)){
                    toast("Chat အမည် မတူပါ။ ယခု Chat မှ မဖမ်းပါ");return;
                }
                nodes=result.messages;
            }else{
                Rect viewport=new Rect();root.getBoundsInScreen(viewport);
                JSONArray metadata=new JSONArray();
                int[] budget=new int[]{0,0,0};
                scan(root,pkg,nodes,budget,0,"0","","",metadata);
                viberCaptureDiagnostic=new JSONObject()
                    .put("viewport",new JSONArray().put(viewport.left).put(viewport.top).put(viewport.right).put(viewport.bottom))
                    .put("window_id",root.getWindowId()).put("visited_nodes",budget[0])
                    .put("node_metadata",metadata).put("node_metadata_incomplete",budget[2]>0);
            }
            if(nodes.length()==0) { recordCapture(source+": no visible text nodes"); toast("မြင်ရသောစာသား မရရှိပါ"); return; }
            if(!CapturePolicy.allowExplicit(armed(),locked(),ownActivityVisible,selfTest,pkg)) {
                recordCapture(source+": cancelled"); return;
            }
            AccessibilityNodeInfo check=getRootInActiveWindow();
            if(check==null) {recordCapture(source+": root lost before save");return;}
            try {
                if(check.getPackageName()==null || !pkg.contentEquals(check.getPackageName()) ||
                    check.getWindowId()!=root.getWindowId()) {
                    recordCapture(source+": active window changed before save"); return;
                }
            } finally {check.recycle();}
            if(smart&&(!armed()||locked()||CapturePermission.status(this)!=PermissionState.Status.READY)){
                interruptImport();return;
            }
            SmartSessionPage.Page page=null;
            final String targetTitle=guided?SmartCompare.targetTitle(this,pkg):"";
            if(guided){
                JSONObject diagnostic=ViberStructure.PKG.equals(pkg)?viberCaptureDiagnostic:messengerCaptureDiagnostic;
                page=pageCursor.inspect(this,pkg,targetTitle,nodes,diagnostic);
                if(page==null){
                    toast("Chat၊ ရက်နဲ့အချိန် သို့မဟုတ် စာမျက်နှာ မသေချာပါ။ စစ်ပြီး 🍒 နဲ့ ကိုယ်တိုင်ဖမ်းပါ။");return;
                }
                int window=root.getWindowId();
                AccessibilityNodeInfo current=getRootInActiveWindow();
                if(current==null)return;
                try{
                    if(!smartReady(pkg,targetTitle,window)||!SmartNavigation.sameChat(current,pkg,targetTitle,window))return;
                }finally{current.recycle();}
                SmartSessionPage.Decision decision=page.getDecision();
                if(decision.getIndices().isEmpty()){
                    if(decision.getMove()==SmartSessionPage.Move.STOP)toast(decision.getReason());
                    else handlePage(page,pkg,targetTitle,window);
                    return;
                }
                diagnostic.put("session_indices",new JSONArray(decision.getIndices()));
            }
            if(ViberStructure.PKG.equals(pkg)){
                JSONObject snapshot=new JSONObject();snapshot.put("nodes",nodes);
                ViberStructure.Screen screen=ViberReview.screen(snapshot);
                if(screen.messages.isEmpty()){toast("Chat စာသား မတွေ့ပါ");return;}
                if(!observedTitle.isEmpty()&&!screen.title.isEmpty()&&!observedTitle.equals(screen.title)){
                    toast("Chat မတူပါ။ Stop နှိပ်ပြီး ပြန်စပါ");return;
                }
                if(!SmartCompare.allows(this,pkg,screen.title)){toast("ရွေးထားတဲ့ Chat အမည်နဲ့ မကိုက်ပါ။ မဖမ်းပါ။");return;}
                if(!store.canAppendCapture(sessionId,nodes,viberCaptureDiagnostic)){toast("ဖမ်းယူမှု အကန့်အသတ်ပြည့်ပါပြီ။ Stop နှိပ်ပါ");return;}
                long savedId=store.saveBatchCapture(sessionId,pkg,nodes,viberCaptureDiagnostic);
                if(!screen.title.isEmpty())observedTitle=screen.title;
                recordCapture(source+": saved "+pkg+"; id="+savedId+"; nodes="+nodes.length());
            }else{
                if(!SmartCompare.allows(this,pkg,MessengerStructure.titleFromNodes(nodes))){toast("ရွေးထားတဲ့ Chat အမည်နဲ့ မကိုက်ပါ။ မဖမ်းပါ။");return;}
                if(!store.canAppendCapture(sessionId,nodes,messengerCaptureDiagnostic)){toast("ဖမ်းယူမှု အကန့်အသတ်ပြည့်ပါပြီ။ Stop နှိပ်ပါ");return;}
                long savedId=store.saveBatchCapture(sessionId,pkg,nodes,messengerCaptureDiagnostic);
                if(MessengerStructure.PKG.equals(pkg))observedTitle=MessengerStructure.titleFromNodes(nodes);
                recordCapture(source+": saved "+pkg+"; id="+savedId+"; nodes="+nodes.length());
            }
            if(smart)importWindow=root.getWindowId();
            refresh();
            if(orb!=null){orb.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);orb.setAlpha(.65f);orb.animate().alpha(1f).setDuration(220).start();}
            if(counter!=null){counter.setText("✓ "+sessionSaved());handler.postDelayed(()->refresh(),850);}
            if(page!=null)handlePage(page,pkg,targetTitle,root.getWindowId());
            else toast("သိမ်းပြီး — ယခုအကြိမ် "+sessionSaved()+" ကြိမ်");
        } catch(Exception e) { recordCapture(source+": failed "+e.getClass().getSimpleName()); toast("မသိမ်းနိုင်ပါ — ထပ်စမ်းပါ"); }
        finally { root.recycle(); }
    }
    // Messenger: only retain matching message/header labels and composer geometry in memory.
    // Do not persist raw accessibility trees or inbox text.
    // Optional source node ID, only on explicit user capture; never used alone
    // as a message identity and never written into diagnostic logs.
    private static String sourceNodeId(AccessibilityNodeInfo node){
        if(Build.VERSION.SDK_INT<33)return "";
        String id=node.getUniqueId();
        return id==null||id.length()>256?"":id;
    }
    private static void appendMessengerDiagnostic(JSONArray dump,AccessibilityNodeInfo node,String path,
            String text,String desc,String label,boolean media,boolean composer,
            String parentId,String parentClass,Rect bounds,Rect viewport,int[] budget)throws Exception{
        String cls=String.valueOf(node.getClassName());
        String view=node.getViewIdResourceName()==null?"":node.getViewIdResourceName();
        String lower=view.toLowerCase(java.util.Locale.ROOT);
        boolean structural=node.getChildCount()>0&&(
            cls.contains("ViewGroup")||cls.contains("RecyclerView")||
            lower.contains("message")||lower.contains("thread")||lower.contains("bubble")||
            lower.contains("chat")||lower.contains("list")||lower.contains("recycler"));
        AccessibilityNodeInfo.CollectionItemInfo item=node.getCollectionItemInfo();
        if(!(composer||media||!label.isEmpty()||item!=null||structural))return;
        if(dump.length()>=800){budget[2]=1;return;}
        boolean intersects=bounds.right>viewport.left&&bounds.left<viewport.right&&
            bounds.bottom>viewport.top&&bounds.top<viewport.bottom;
        JSONObject row=new JSONObject()
            .put("path",path).put("class",cls).put("view_id",view)
            .put("parent_id",parentId).put("parent_class",parentClass)
            .put("bounds",new JSONArray().put(bounds.left).put(bounds.top).put(bounds.right).put(bounds.bottom))
            .put("intersects_viewport",intersects)
            .put("clipped_left",bounds.left<viewport.left).put("clipped_top",bounds.top<viewport.top)
            .put("clipped_right",bounds.right>viewport.right).put("clipped_bottom",bounds.bottom>viewport.bottom)
            .put("visible",node.isVisibleToUser()).put("clickable",node.isClickable())
            .put("scrollable",node.isScrollable()).put("selected",node.isSelected())
            .put("long_clickable",node.isLongClickable()).put("focusable",node.isFocusable())
            .put("editable",node.isEditable()).put("child_count",node.getChildCount())
            .put("window_id",node.getWindowId()).put("node_unique_id",sourceNodeId(node));
        if(item!=null){
            row.put("collection_row_index",item.getRowIndex()).put("collection_row_span",item.getRowSpan())
                .put("collection_column_index",item.getColumnIndex()).put("collection_column_span",item.getColumnSpan());
            row.put("collection_heading",item.isHeading());
            if(Build.VERSION.SDK_INT>=21)row.put("collection_selected",item.isSelected());
        }
        if(composer)row.put("composer",true);
        if(media)row.put("media_node",true);
        if(!label.isEmpty()){
            boolean fromText=!MessengerStructure.relevantLabel(text,"").isEmpty();
            boolean fromDescription=!MessengerStructure.relevantLabel("",desc).isEmpty();
            row.put("label",label).put("raw_text",fromText?text:"").put("raw_content_description",fromDescription?desc:"")
                .put("label_source",fromText&&fromDescription?"text+description":fromText?"text":"content_description")
                .put("label_kind",MessengerStructure.isHeaderLabel(label)?"HEADER":"MESSAGE");
        }
        dump.put(row);
    }
    private static void collectMessenger(AccessibilityNodeInfo node,JSONArray out,JSONArray dump,
            int[] budget,int depth,String path,MessengerDiagnostics evidence,String parentId,
            String parentClass,Rect viewport,JSONArray markers)throws Exception{
        if(depth>100||++budget[0]>5000)throw new IllegalStateException("Tree limit");
        if(!node.isVisibleToUser()||node.isPassword()||node.getPackageName()==null||
            !MessengerStructure.PKG.contentEquals(node.getPackageName()))return;
        Rect b=new Rect();node.getBoundsInScreen(b);
        if(b.width()>0&&b.height()>0){
            String className=String.valueOf(node.getClassName()),viewId=node.getViewIdResourceName();
            if(node.isEditable()){
                // Preserve baseline composer handling: never read or export unsent text.
                evidence.observe("","",true,path,viewId,className,b.left,b.top,b.right,b.bottom);
                out.put(new JSONObject().put("composer",true).put("path",path)
                    .put("bounds",new JSONArray().put(b.left).put(b.top).put(b.right).put(b.bottom)));
                appendMessengerDiagnostic(dump,node,path,"","","",false,true,parentId,parentClass,b,viewport,budget);
                return;
            }
            String text=node.getText()==null?"":node.getText().toString();
            String desc=node.getContentDescription()==null?"":node.getContentDescription().toString();
            boolean media=DirectEntryTextPolicy.isMediaNode(viewId,className,text,desc,parentId,parentClass);
            String label=MessengerStructure.relevantLabel(text,desc);
            if(markers!=null&&!media&&label.isEmpty()&&viewport.contains(b)){
                String marker=SessionEvidence.marker(viewId,text,desc);
                if(marker!=null){
                    if(markers.length()>=200)throw new IllegalStateException("Marker limit");
                    markers.put(new JSONObject().put("text",marker).put("path",path).put("view_id",viewId)
                        .put("bounds",new JSONArray().put(b.left).put(b.top).put(b.right).put(b.bottom)));
                }
            }
            evidence.observe(text,desc,false,path,viewId,className,b.left,b.top,b.right,b.bottom);
            if(media){
                out.put(new JSONObject().put("media_node",true).put("path",path)
                    .put("view_id",viewId).put("class",className)
                    .put("parent_id",parentId).put("parent_class",parentClass)
                    .put("bounds",new JSONArray().put(b.left).put(b.top).put(b.right).put(b.bottom)));
            }
            if(!label.isEmpty()){
                budget[1]+=label.length();
                if(budget[1]>100000)throw new IllegalStateException("Text limit");
                out.put(new JSONObject().put("label",label).put("path",path)
                    .put("node_unique_id",sourceNodeId(node))
                    .put("view_id",viewId).put("class",className)
                    .put("parent_id",parentId).put("parent_class",parentClass)
                    .put("bounds",new JSONArray().put(b.left).put(b.top).put(b.right).put(b.bottom)));
            }
            appendMessengerDiagnostic(dump,node,path,text,desc,label,media,false,
                parentId,parentClass,b,viewport,budget);
        }
        for(int i=0;i<node.getChildCount();i++){
            AccessibilityNodeInfo child=node.getChild(i);
            if(child!=null)try{collectMessenger(child,out,dump,budget,depth+1,path+"/"+i,evidence,
                node.getViewIdResourceName()==null?"":node.getViewIdResourceName(),String.valueOf(node.getClassName()),viewport,markers);}
            finally{child.recycle();}
        }
    }
    // No content is read on an accessibility event. Only this explicit click traverses the tree.
    // Preserve raw parent/child candidates and duplicates for feasibility review, not message counts.
    private static void scan(AccessibilityNodeInfo node,String pkg,JSONArray out,int[] budget,int depth,String path,String parentId,String parentClass,JSONArray metadata) throws Exception {
        if(depth>100 || ++budget[0]>5000) throw new IllegalStateException("Tree limit");
        if(!node.isVisibleToUser() || node.isPassword() || node.isEditable()) return;
        if(node.getPackageName()==null || !pkg.contentEquals(node.getPackageName())) return;
        String text=node.getText()==null?"":node.getText().toString();
        String desc=node.getContentDescription()==null?"":node.getContentDescription().toString();
        String viewId=node.getViewIdResourceName()==null?"":node.getViewIdResourceName();
        String className=String.valueOf(node.getClassName());
        boolean mediaNode=DirectEntryTextPolicy.isMediaNode(viewId,className,text,desc,parentId,parentClass);
        // Metadata is kept separately from the unchanged engine input. No extra traversal.
        if(ViberStructure.PKG.equals(pkg))try{
            AccessibilityNodeInfo.CollectionItemInfo item=node.getCollectionItemInfo();
            AccessibilityNodeInfo.CollectionInfo collection=node.getCollectionInfo();
            boolean relevant=(ViberStructure.ID+"textMessageView").equals(viewId)||
                (ViberStructure.ID+"timestampView").equals(viewId)||mediaNode||item!=null||collection!=null||node.isScrollable();
            if(relevant){
                if(metadata.length()>=100)budget[2]=1;
                else{
                    Rect b=new Rect();node.getBoundsInScreen(b);
                    JSONObject m=new JSONObject().put("path",path).put("view_id",viewId)
                        .put("node_unique_id",sourceNodeId(node)).put("window_id",node.getWindowId())
                        .put("bounds",new JSONArray().put(b.left).put(b.top).put(b.right).put(b.bottom))
                        .put("scrollable",node.isScrollable());
                    if(item!=null)m.put("collection_row_index",item.getRowIndex())
                        .put("collection_row_span",item.getRowSpan()).put("collection_column_index",item.getColumnIndex())
                        .put("collection_column_span",item.getColumnSpan());
                    if(collection!=null)m.put("collection_row_count",collection.getRowCount())
                        .put("collection_column_count",collection.getColumnCount());
                    metadata.put(m);
                }
            }
        }catch(Exception diagnosticFailure){budget[2]=1;}
        // Keep a bounded structural marker for an attachment even when Android exposes
        // no text/contentDescription for its image/video node.
        if(!text.isEmpty() || !desc.isEmpty() || mediaNode) {
            budget[1]+=text.length()+desc.length();
            if(budget[1]>100000) throw new IllegalStateException("Text limit");
            Rect r=new Rect(); node.getBoundsInScreen(r);
            if(r.width()>0 && r.height()>0) {
                JSONObject n=new JSONObject();
                n.put("text",text); n.put("description",desc);
                n.put("view_id",viewId);
                if(ViberStructure.PKG.equals(pkg)&& (ViberStructure.ID+"textMessageView").equals(viewId))
                    n.put("node_unique_id",sourceNodeId(node));
                n.put("class",className);
                n.put("media_node",mediaNode);
                n.put("depth",depth);
                n.put("path",path);
                n.put("parent_id",parentId);
                n.put("parent_class",parentClass);
                n.put("child_count",node.getChildCount());
                n.put("scrollable",node.isScrollable());
                n.put("bounds",new JSONArray().put(r.left).put(r.top).put(r.right).put(r.bottom));
                out.put(n);
            }
        }
        for(int i=0;i<node.getChildCount();i++) {
            AccessibilityNodeInfo child=node.getChild(i);
            if(child!=null) try { scan(child,pkg,out,budget,depth+1,path+"/"+i,
                node.getViewIdResourceName()==null?"":node.getViewIdResourceName(),String.valueOf(node.getClassName()),metadata); } finally { child.recycle(); }
        }
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }
    @Override public void onInterrupt() {
        // Feedback interruption is not an unbind. No feedback stream to stop.
        record("feedback interrupted; session "+(session?"armed":"stopped"));
    }
    private void disconnect() {
        SmartCompare.invalidate(this);
        session=false; closeBatch(); if(selfTest) finishSelfTest("cancelled: service disconnected");
        handler.removeCallbacksAndMessages(null); hide();
        if(screenReceiverRegistered) {
            unregisterReceiver(screenReceiver);
            screenReceiverRegistered=false;
        }
        if(instance==this) instance=null;
        record("service disconnected; session stopped");
    }
    static String lifecycleDiagnostic(Context c){
        android.content.SharedPreferences p=c.getSharedPreferences("capture_health",MODE_PRIVATE);
        return "connections="+p.getInt("connected_count",0)+"; task removed="+p.getInt("task_removed_count",0)+"; unbind="+p.getInt("unbind_count",0)+"; destroyed="+p.getInt("destroy_count",0)+"; last="+p.getString("lifecycle_last","none");
    }
    private void lifecycle(String event){
        android.content.SharedPreferences p=getSharedPreferences("capture_health",MODE_PRIVATE);
        p.edit().putInt(event+"_count",p.getInt(event+"_count",0)+1).putString("lifecycle_last",event+" @ "+System.currentTimeMillis()).apply();
    }
    @Override public void onTaskRemoved(Intent rootIntent){
        lifecycle("task_removed");interruptImport();super.onTaskRemoved(rootIntent);
    }
    @Override public boolean onUnbind(Intent intent) {
        lifecycle("unbind");disconnect(); return super.onUnbind(intent);
    }
    @Override public void onDestroy() {
        lifecycle("destroy");disconnect();
        if(store!=null) {store.close(); store=null;}
        super.onDestroy();
    }
}
