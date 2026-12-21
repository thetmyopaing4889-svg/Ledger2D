package com.myanmar.cherrydirectcapture;
import android.app.*;
import android.os.Bundle;
import android.os.Build;
import android.content.Intent;
import android.provider.Settings;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import com.myanmar.ledger2d.BuildConfig;
import com.myanmar.ledger2d.feature.main.DirectEntryJournal;

/** Standalone only: compare candidate text with authorized dummy chats before transfer. */
public final class BatchActivity extends Activity {
    private CaptureStore store;
    private LinearLayout panel,root,footer;
    private ScrollView scroll;
    private int page=0;
    private boolean excluded=false;
    private String batch="";
    private static final int EXPORT_EVIDENCE_REQUEST=8204;
    private String pendingEvidenceJson="";
    private final android.os.Handler permissionHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private TextView permissionLabel;
    private Button permissionButton;
    private AlertDialog connectionDialog;
    private long connectionDeadline;
    private boolean foreground;
    private final Runnable permissionTick=this::refreshPermissionUi;
    static final String REVIEW_ACTION="com.myanmar.cherrydirectcapture.REVIEW_STOPPED";
    static final String SETUP_ACTION="com.myanmar.cherrydirectcapture.PERMISSION_SETUP_ONLY";
    private boolean setupOnly(){return SETUP_ACTION.equals(getIntent().getAction());}
    private static final int CHERRY=Color.rgb(181,27,70);
    @Override public void onCreate(Bundle b){
        super.onCreate(b);store=new CaptureStore(this);
        if(b!=null){page=b.getInt("page");}
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.WHITE);
        scroll=new ScrollView(this);scroll.setFillViewport(true);panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12),dp(12),dp(12),dp(12));scroll.addView(panel);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
        footer=new LinearLayout(this);footer.setOrientation(LinearLayout.VERTICAL);footer.setPadding(dp(12),dp(6),dp(12),dp(10));root.addView(footer);
        footer.setVisibility(View.GONE);PreviewInsets.install(this,root);setContentView(root);
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("page",page);}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode!=EXPORT_EVIDENCE_REQUEST)return;
        if(resultCode!=RESULT_OK||data==null||data.getData()==null){pendingEvidenceJson="";return;}
        if(pendingEvidenceJson.isEmpty()){
            Toast.makeText(this,"စမ်းသပ်ဒေတာကို ပြန်ထုတ်ယူပါ။",Toast.LENGTH_LONG).show();
            return;
        }
        try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"w")){
            if(out==null)throw new IllegalStateException("Output unavailable");
            out.write(pendingEvidenceJson.getBytes(StandardCharsets.UTF_8));out.flush();
            Toast.makeText(this,"စမ်းသပ်ဒေတာ သိမ်းပြီးပါပြီ။",Toast.LENGTH_LONG).show();
        }catch(Exception e){error(e);}finally{pendingEvidenceJson="";}
    }
    @Override protected void onResume(){super.onResume();excluded=false;
        if(setupOnly()){
            if(DirectEntryJournal.hasPendingCapture(this)){finish();return;}
            foreground=true;drawSetupOnly();return;
        }
        if(!DirectEntryJournal.hasPendingCapture(this)){CaptureService.endSession();store.clear();finish();return;}
        String token=DirectEntryJournal.captureToken(this);
        android.content.SharedPreferences scope=getSharedPreferences("direct_capture_scope",MODE_PRIVATE);
        if(!token.equals(scope.getString("token",""))){CaptureService.endSession();store.clear();if(!scope.edit().putString("token",token).commit()){finish();return;}page=0;}
        foreground=true;CaptureService.activityVisible(true);batch=store.latestBatch();
        if(!CaptureService.armed()&&store.batchState(batch)==0)store.stopBatch(batch);
        if(REVIEW_ACTION.equals(getIntent().getAction())){
            String requested=getIntent().getStringExtra("review_batch");
            if(requested!=null&&requested.equals(batch)&&store.batchState(batch)==1&&!CaptureService.armed()){
                page=1;getSharedPreferences("capture_health",MODE_PRIVATE).edit().putString("return","review resumed").apply();
            }
            getIntent().setAction(null);
        }
        if(page==0&&store.batchState(batch)==1&&!CaptureService.armed())page=1;
        draw();}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);page=0;excluded=false;}
    @Override protected void onPause(){foreground=false;permissionHandler.removeCallbacksAndMessages(null);if(connectionDialog!=null){connectionDialog.dismiss();connectionDialog=null;}CaptureService.activityVisible(false);super.onPause();}
    @Override public void onBackPressed(){if(setupOnly()){stopService(new Intent(this,SmartSetupService.class));finish();return;}dialog().setMessage("Import ကို ပယ်ဖျက်မလား?").setNegativeButton("ဆက်လုပ်မည်",null).setPositiveButton("ပယ်ဖျက်မည်",(d,w)->cancelImport()).show();}
    private void cancelImport(){try{CaptureService.endSession();store.clear();DirectEntryJournal.cancelCapture(this);finish();}catch(Exception e){error(e);}}
    @Override protected void onDestroy(){permissionHandler.removeCallbacksAndMessages(null);store.close();super.onDestroy();}
    private boolean darkReview(){return page==1&&!CaptureService.armed()&&store.batchState(batch)==1;}
    private android.content.Context uiContext(){return darkReview()?new android.view.ContextThemeWrapper(this,android.R.style.Theme_Material):this;}
    private AlertDialog.Builder dialog(){return new AlertDialog.Builder(uiContext());}
    private void label(String s,int size){TextView t=new TextView(uiContext());t.setText(s);t.setTextSize(size);if(darkReview())t.setTextColor(0xffeeeeF4);t.setPadding(0,12,0,12);t.setTextIsSelectable(true);panel.addView(t);}
    private Button make(String s,View.OnClickListener f){Button b=new Button(uiContext());b.setAllCaps(false);b.setText(s);b.setOnClickListener(f);if(darkReview()){b.setTextColor(0xffefeff5);b.setBackground(rounded(0xff30303a,12));}return b;}
    private void button(String s,View.OnClickListener f){panel.addView(make(s,f));}
    private void error(Exception e){dialog().setMessage("မလုပ်နိုင်ပါ။ စာသားနှင့် အခြေအနေ ပြန်စစ်ပါ။").setPositiveButton("OK",null).show();}
    private void drawSetupOnly(){
        permissionHandler.removeCallbacks(permissionTick);permissionLabel=null;permissionButton=null;
        panel.removeAllViews();footer.removeAllViews();footer.setVisibility(View.GONE);
        root.setBackgroundColor(0xfffff3f7);panel.setBackgroundColor(0xfffff3f7);PreviewInsets.setDarkSurface(this,false);
        label("🍒 Cherry Smart Setup",24);
        if(CapturePermission.status(this)==PermissionState.Status.READY){
            label("စာဖမ်းယူခွင့် အဆင်ပြေပါပြီ။",16);
        }else{
            if(CapturePermission.special(this))button("စာဖမ်းယူခွင့် ဖွင့်ရန်",v->permissionAction());
            else if(android.os.Build.VERSION.SDK_INT>=30)button("Smart Setup",v->smartSetup());
            String last=SetupProgress.read(this);
            if(!"NOT_STARTED".equals(last)&&!"GRANTED".equals(last))label(SetupProgress.message(last),13);
            button("Android Accessibility Settings",v->openAccessibilitySettings());
        }
        button("Cherry သို့ ပြန်ရန်",v->onBackPressed());
    }
    private void draw(){
        if(setupOnly()){drawSetupOnly();return;}
        permissionHandler.removeCallbacks(permissionTick);permissionLabel=null;permissionButton=null;
        panel.removeAllViews();footer.removeAllViews();footer.setVisibility(View.GONE);panel.setBackgroundColor(Color.WHITE);root.setBackgroundColor(Color.WHITE);footer.setBackgroundColor(Color.WHITE);
        boolean reviewing=darkReview();PreviewInsets.setDarkSurface(this,reviewing);
        if(reviewing){review();return;}
        label("🍒 Import",24);
        label("စမ်းသပ် Chat ကိုသာ ဖမ်းယူပါ။",15);
        permissionLabel=new TextView(this);permissionLabel.setTextSize(14);
        permissionButton=make("Accessibility Setting",v->permissionAction());
        panel.addView(permissionLabel);panel.addView(permissionButton);
        connectionDeadline=android.os.SystemClock.uptimeMillis()+8000;
        refreshPermissionUi();
        if(!CaptureService.armed()&&android.os.Build.VERSION.SDK_INT>=30&&!CapturePermission.special(this)){
            String last=SetupProgress.read(this);
            if(!"NOT_STARTED".equals(last)&&!"GRANTED".equals(last))label(SetupProgress.message(last),13);
            button("Smart Permission Setup",v->smartSetup());
        }
        if(CaptureService.armed()){
            label("ဖမ်းယူမှု "+CaptureService.sessionSaved()+" ကြိမ်",16);
            button("Stop",v->{CaptureService.endSession();page=1;draw();});
        }else if(store.batchState(batch)==1)button("စာသားတိုက်စစ်ရန်",v->{page=1;draw();});
        else button("Viber",v->chooseApp());
        button("မပို့ဘဲ ပယ်ဖျက်မည်",v->onBackPressed());
    }
    private void chooseApp(){
        if(store.batchState(batch)==1){page=1;draw();return;}
        if(getPackageManager().getLaunchIntentForPackage("com.viber.voip")==null){
            dialog().setMessage("Viber မတွေ့ပါ။").setPositiveButton("OK",null).show();return;
        }
        startCapture("com.viber.voip");
    }
    private void refreshPermissionUi(){
        permissionHandler.removeCallbacks(permissionTick);
        if(!foreground||permissionLabel==null||permissionButton==null)return;
        PermissionState.Status status=CapturePermission.status(this);
        permissionLabel.setVisibility(status==PermissionState.Status.READY?View.GONE:View.VISIBLE);
        permissionButton.setVisibility(status==PermissionState.Status.READY?View.GONE:View.VISIBLE);
        if(status==PermissionState.Status.DISABLED){
            permissionLabel.setText("Accessibility Permission မဖွင့်ရသေးပါ");permissionButton.setText(CapturePermission.special(this)?"Permission ပြန်ဖွင့်မည်":"Permission ဖွင့်ရန်");
        }else if(status==PermissionState.Status.CONNECTING){
            permissionLabel.setText("Permission ဖွင့်ပြီး • Service ချိတ်ဆက်မှု စစ်ဆေးနေသည်");permissionButton.setText("ပြန်စစ်ရန်");
        }else if(status==PermissionState.Status.UNKNOWN){
            permissionLabel.setText("Permission အခြေအနေ မစစ်နိုင်သေးပါ");permissionButton.setText("ပြန်စစ်ရန်");
        }
        if(status==PermissionState.Status.CONNECTING&&android.os.SystemClock.uptimeMillis()<connectionDeadline)
            permissionHandler.postDelayed(permissionTick,400);
    }
    private void permissionAction(){
        PermissionState.Status status=CapturePermission.status(this);
        if(status==PermissionState.Status.DISABLED){if(CapturePermission.special(this))restorePermission(null);else dialog().setTitle("Permission ဖွင့်ရန်").setMessage("Smart Permission မရရှိသေးပါ။ ပုံမှန် Accessibility Settings သို့မဟုတ် Smart Setup ရွေးပါ။").setNegativeButton("မလုပ်တော့ပါ",null).setNeutralButton("Settings",(d,w)->openAccessibilitySettings()).setPositiveButton("Smart Setup",(d,w)->{if(android.os.Build.VERSION.SDK_INT>=30)smartSetup();else openAccessibilitySettings();}).show();}
        else if(status!=PermissionState.Status.READY)showConnection(null);
        else refreshPermissionUi();
    }
    private static final int NOTIFICATION_REQUEST=718;
    private void smartSetup(){
        if(CapturePermission.special(this)){draw();return;}
        dialog().setTitle("Smart Permission Setup")
            .setMessage("ကိုယ်ပိုင်ဖုန်းအတွက် Android Wireless Debugging ဖြင့် Cherry ကို System Settings ပြင်နိုင်သော အထူးအခွင့်အရေး တစ်ကြိမ်ပေးမည်။ အခွင့်အရေးကျယ်သောကြောင့် ကိုယ်ပိုင်အသုံးပြုရန် ယုံကြည်ရသော Cherry APK တွင်သာ သုံးပါ။ Wi-Fi ချိတ်ပါ။ Redmi/HyperOS တွင် ADB grant အတွက် USB debugging (Security settings) လိုနိုင်ပါသည်။ ၎င်းသည် အခွင့်အရေးကျယ်သော setting ဖြစ်ပြီး ကိုယ်တိုင်ဆုံးဖြတ်ပါ။ Developer options > Wireless debugging > Pair device with pairing code ဖွင့်ပြီး Cherry notification တွင် code ၆ လုံးထည့်ပါ။ Auto discovery မရမှ code + pairing port + connect port ကို space ခြားထည့်ပါ။ Setup ပြီးပါက Wireless debugging နှင့် ဖွင့်ခဲ့သော Security settings ကို ပိတ်ပြီး Cherry pairing ကို Forget လုပ်ပါ။ အနီရောင် Import ပြန်ဖွင့်ရန် ခလုတ်ကို ကိုယ်တိုင်နှိပ်မှ Cherry ၏ စာဖမ်းခွင့်ကို ပြန်ဖွင့်နိုင်သည်။ အလိုအလျောက် ပြန်ဖွင့်မည်မဟုတ်ပါ။ စာသားများ မပို့ပါ။")
            .setNegativeButton("မလုပ်တော့ပါ",null).setPositiveButton("စတင်မည်",(d,w)->{
                if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},NOTIFICATION_REQUEST);
                else launchSmartSetup();
            }).show();
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==NOTIFICATION_REQUEST){
            if(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)launchSmartSetup();
            else dialog().setMessage("Pairing code ထည့်ရန် Notification လိုပါသည်။ ပုံမှန် Permission နည်းလမ်းကို ဆက်သုံးနိုင်ပါသည်။").setPositiveButton("OK",null).show();
        }
    }
    private void launchSmartSetup(){
        if(android.os.Build.VERSION.SDK_INT<30||CapturePermission.special(this))return;
        if(!getSystemService(NotificationManager.class).areNotificationsEnabled()){
            dialog().setMessage("Cherry notification ကို ဖွင့်ပေးပါ။").setPositiveButton("OK",null).show();return;
        }
        try{
            startForegroundService(new Intent(this,SmartSetupService.class).putExtra("setup_only",setupOnly()));
            startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
        }catch(RuntimeException e){stopService(new Intent(this,SmartSetupService.class));error(e);}
    }
    private void restorePermission(String pkg){
        if(!foreground||CaptureService.armed())return;
        if(CapturePermission.status(this)==PermissionState.Status.READY){refreshPermissionUi();if(pkg!=null)startCapture(pkg);return;}
        if(CapturePermission.restoreOwn(this)){
            connectionDeadline=android.os.SystemClock.uptimeMillis()+8000;refreshPermissionUi();showConnection(pkg,true);
        }else dialog().setMessage("Permission ပြန်ဖွင့်မရသေးပါ။ Android Settings မှ ဖွင့်နိုင်ပါသည်။")
            .setNegativeButton("ပိတ်မည်",null).setPositiveButton("Settings",(d,w)->openAccessibilitySettings()).show();
    }
    private void openAccessibilitySettings(){
        try{startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}catch(RuntimeException e){error(e);}
    }
    private boolean requireReady(String pkg){
        PermissionState.Status status=CapturePermission.status(this);
        if(status==PermissionState.Status.READY)return true;
        if(status==PermissionState.Status.DISABLED&&CapturePermission.special(this)){
            dialog().setTitle("Accessibility Permission")
                .setMessage("Cherry စာဖမ်းရန် Permission ပြန်ဖွင့်မည်။ 🍒 နှိပ်မှသာ စာဖမ်းမည်။")
                .setNegativeButton("မလုပ်တော့ပါ",null).setPositiveButton("Permission ပြန်ဖွင့်မည်",(di,w)->restorePermission(pkg)).show();
        }else if(status==PermissionState.Status.DISABLED){
            dialog().setTitle("Accessibility Permission")
                .setMessage("စာဖမ်းယူရန် Permission ကို ပထမဆုံး ဖွင့်ပေးပါ။ ဖွင့်ပြီး App ထဲ ပြန်လာကာ Import နှိပ်နိုင်ပါသည်။")
                .setNegativeButton("မလုပ်တော့ပါ",null).setPositiveButton("ဖွင့်ရန်",(di,w)->openAccessibilitySettings()).show();
        }else showConnection(pkg);
        return false;
    }
    private void showConnection(String pkg){showConnection(pkg,false);}
    private void showConnection(String pkg,boolean fromRestore){
        if(connectionDialog!=null&&connectionDialog.isShowing())return;
        final long deadline=android.os.SystemClock.uptimeMillis()+8000;
        AlertDialog waiting=dialog().setTitle("Service ချိတ်ဆက်မှု")
            .setMessage("Permission အခြေအနေ စစ်ဆေးနေသည်။")
            .setNegativeButton("ပိတ်မည်",null)
            .setPositiveButton("ပြန်စစ်ရန်",null)
            .setNeutralButton("Settings ကြည့်ရန်",null).create();
        connectionDialog=waiting;waiting.show();
        final Runnable[] check=new Runnable[1];
        check[0]=()->{
            if(!foreground||!waiting.isShowing())return;
            PermissionState.Status current=CapturePermission.status(this);
            if(current==PermissionState.Status.READY){
                if(fromRestore){waiting.dismiss();refreshPermissionUi();if(setupOnly())drawSetupOnly();else if(pkg!=null)startCapture(pkg);return;}
                waiting.setMessage("Service ချိတ်ဆက်ပြီးပါပြီ။ Permission ထပ်ဖွင့်ရန် မလိုပါ။");
                waiting.getButton(AlertDialog.BUTTON_POSITIVE).setText(pkg==null?"ပြီးပါပြီ":"ဆက်လုပ်မည်");
            }else if(current==PermissionState.Status.DISABLED){
                waiting.setMessage("ဖုန်း၏ Accessibility Permission ပိတ်ထားပါသည်။ Settings မှ ပြန်ဖွင့်နိုင်ပါသည်။");
                waiting.getButton(AlertDialog.BUTTON_POSITIVE).setText("ပြန်စစ်ရန်");
            }else{
                waiting.setMessage(current==PermissionState.Status.UNKNOWN?"Permission အခြေအနေ မစစ်နိုင်သေးပါ။":
                    "Permission ဖွင့်ထားပြီး ဖြစ်ပါသည်။ Android Service ပြန်ချိတ်ဆက်ရန် လိုအပ်နေပါသည်။");
                waiting.getButton(AlertDialog.BUTTON_POSITIVE).setText("ပြန်စစ်ရန်");
            }
            if(current==PermissionState.Status.CONNECTING&&android.os.SystemClock.uptimeMillis()<deadline)
                permissionHandler.postDelayed(check[0],400);
        };
        waiting.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(CapturePermission.status(this)==PermissionState.Status.READY){
                waiting.dismiss();refreshPermissionUi();if(pkg!=null)startCapture(pkg);
            }else{permissionHandler.removeCallbacks(check[0]);check[0].run();}
        });
        waiting.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{waiting.dismiss();openAccessibilitySettings();});
        waiting.setOnDismissListener(di->{permissionHandler.removeCallbacks(check[0]);connectionDialog=null;});
        check[0].run();
    }
    private void startCapture(String pkg){
        if(!requireReady(pkg))return;
        dialog().setTitle("စာဖမ်းယူရန်").setMessage("ရည်ရွယ်ထားသော စမ်းသပ် Chat တစ်ခုကိုသာ ဖွင့်ပါ။ 🍒 နှိပ်မှ စာဖမ်းမည်။ Chat မပြောင်းပါနှင့်။")
          .setNegativeButton("မစတင်ပါ",null).setPositiveButton("စတင်မည်",(d,w)->{
            try{
                if(!requireReady(pkg))return;
                Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
                if(launch==null)throw new IllegalStateException("App unavailable");
                if(!CaptureService.beginSession(pkg))throw new IllegalStateException("Overlay unavailable");
                batch=store.latestBatch();page=0;draw();
                try{startActivity(launch);}catch(RuntimeException ex){CaptureService.endSession();throw ex;}
            }catch(Exception e){error(e);}
          }).show();
    }
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private android.graphics.drawable.GradientDrawable rounded(int color,int radius){
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
        bg.setColor(color);bg.setCornerRadius(dp(radius));return bg;
    }
    private TextView text(String value,int size,int color){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);return t;
    }
    private void review(){
        try{
            JSONArray rows=store.review(batch);int count=0,uncertain=0;
            final boolean legacy=store.legacyReview(batch);
            String pkg=store.batchPackage(batch);
            CaptureApps.App style=CaptureApps.find(pkg);boolean viber=CaptureApps.observed(pkg),mixed=store.mixedChats(batch);
            String suggested=store.suggestedChat(batch),confirmed=store.batchChat(batch);
            boolean usable=viber||MessengerStructure.validBatch(store.batchRaw(batch));
            final boolean smart=DirectEntryJournal.captureToken(this).startsWith("si_");
            final SmartCompare comparison=smart?SmartCompare.create(this,pkg,suggested,store.batchRaw(batch),rows):null;
            if(smart&&(CapturePermission.status(this)!=PermissionState.Status.READY||comparison==null||mixed||!confirmed.isEmpty()&&!confirmed.equals(suggested)))usable=false;
            if(!usable){
                if(smart)label("Smart Import ရပ်ထားပါတယ်။ ခွင့်ပြုချက်၊ Chat နဲ့ အချိန်ကို စစ်ပြီး ပြန်စပါ။",16);
                else label("Chat စာစောင် အတည်မပြုနိုင်ပါ။ ယခင်ဖမ်းယူမှုကို ပယ်ဖျက်ပြီး စမ်းသပ် Chat ဖြင့် ပြန်စပါ။",16);
                button("မပို့ဘဲ ပယ်ဖျက်မည်",v->onBackPressed());
                return;
            }
            for(int i=0;i<rows.length();i++){
                JSONObject r=rows.getJSONObject(i);
                if(r.optBoolean("include"))count++;
                if(r.optBoolean("unlinked_capture")||"UNRECOGNIZED_NODE".equals(r.optString("kind")))uncertain++;
            }
            // Excluded content is visible only after an explicit user request.
            int canvas=style==null?0xff14141b:style.darkBackground();
            root.setBackgroundColor(canvas);panel.setBackgroundColor(canvas);footer.setBackgroundColor(0xff191920);
            LinearLayout header=new LinearLayout(this);header.setOrientation(LinearLayout.VERTICAL);header.setPadding(dp(14),dp(12),dp(14),dp(12));
            header.setBackground(rounded(CHERRY,16));
            header.addView(text("စာသားတိုက်စစ်ရန်",21,Color.WHITE));
            header.addView(text(CaptureApps.name(pkg)+"  •  "+count+" စောင်",14,Color.WHITE));
            panel.addView(header);
            if(comparison!=null){
                label(comparison.summary(),15);
                int outside=0;
                for(int k=0;k<rows.length();k++){
                    JSONObject r=rows.getJSONObject(k);
                    if(r.optBoolean("outside_session")&&!r.optBoolean("include"))outside++;
                }
                if(outside>0)label("ပွဲချိန်ပြင်ပ "+outside+" စောင် အမှန်ခြစ်ဖြုတ်ထားပါတယ်။ ⋮ မှာ ပြန်ကြည့်နိုင်ပါတယ်။",14);
                if(comparison.exclusions()>0)button("အချိန်ပြင်ပနဲ့ သွင်းပြီးစာတူ "+comparison.exclusions()+" စောင် အမှန်ခြစ်ဖြုတ်မည်",
                    v->{excluded=true;mutate(rows,()->comparison.applyTo(rows));});
            }
            // Shared source identity card: identical visual treatment for Viber and Messenger.
            LinearLayout source=new LinearLayout(this);source.setGravity(Gravity.CENTER_VERTICAL);
            source.setPadding(dp(14),dp(10),dp(8),dp(10));
            android.graphics.drawable.GradientDrawable sourceCard=new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff61233d,0xff3b192d});
            sourceCard.setCornerRadius(dp(16));sourceCard.setStroke(dp(1),0xffa83b60);source.setBackground(sourceCard);
            LinearLayout identity=new LinearLayout(this);identity.setOrientation(LinearLayout.VERTICAL);
            identity.addView(text("မူရင်း Chat",12,0xffffb6ca));
            TextView name=text(confirmed.isEmpty()?(suggested.isEmpty()?"Chat အမည် အတည်ပြုရန်":suggested):confirmed,19,0xfff8edf2);
            name.setMaxLines(2);name.setTextIsSelectable(true);identity.addView(name);
            source.addView(identity,new LinearLayout.LayoutParams(0,-2,1f));
            Button menu=make("⋮",v->reviewMenu());menu.setContentDescription("Review options");
            source.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(44)));
            LinearLayout.LayoutParams sourceParams=new LinearLayout.LayoutParams(-1,-2);
            sourceParams.setMargins(0,dp(10),0,dp(10));panel.addView(source,sourceParams);
            if(mixed)label("Chat အမည်မတူပါ။ Chat တစ်ခုချင်း ပြန်ဖမ်းပါ။",16);
            if(!viber&&rows.length()==0)label("ဖမ်းမိသောစာသား မရှိပါ။ မူရင်း Chat ကို ပြန်စစ်ပါ။",15);
            if(legacy)label("ယခင် Review — မူရင်း Chat နှင့် တိုက်စစ်ပါ။",14);
            for(int i=0;i<rows.length();i++){
                JSONObject r=rows.getJSONObject(i);boolean included=r.optBoolean("include");
                if(!BatchLogic.visiblePreviewRow(included,excluded))continue;
                final int index=i;
                LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.TOP);
                LinearLayout bubble=new LinearLayout(this);bubble.setOrientation(LinearLayout.VERTICAL);
                bubble.setBackground(rounded(style==null?0xff262630:style.darkBubble(),style==null?14:style.radius));
                bubble.setPadding(dp(12),dp(10),dp(12),dp(8));
                if(comparison!=null)bubble.addView(text(comparison.status(index),13,0xffffbc8a));
                TextView body=text(r.getString("body"),17,0xfff1f1f6);body.setTextIsSelectable(true);bubble.addView(body);
                if(r.optBoolean("clip_overlap_candidate")&&!r.optBoolean("possible_overlap_reviewed"))
                    bubble.addView(text("ထပ်နိုင်ခြေ",11,0xffb9bac7));
                String time=r.optString("sent_time","");
                if(!viber&&time.isEmpty())time=r.optString("time_hint","");
                if(!time.isEmpty()){TextView stamp=text(time,12,0xffb9bac7);stamp.setGravity(Gravity.END);bubble.addView(stamp);}
                boolean lockedMedia=r.optBoolean("locked_excluded")||"MEDIA_EXCLUDED".equals(r.optString("kind"));
                if(lockedMedia)bubble.addView(text("Link / Media — ထည့်သွင်းခြင်းမှ ဖယ်ထားသည်",12,0xffb9bac7));
                LinearLayout.LayoutParams bubbleParams=new LinearLayout.LayoutParams(0,-2,1f);
                bubbleParams.setMargins(0,0,dp(6),dp(8));line.addView(bubble,bubbleParams);
                if(!lockedMedia){
                    Button options=make("⋮",v->messageMenu(v,rows,index));
                    options.setContentDescription("စာစောင် ပြင်ဆင်ရန်");
                    options.setMinWidth(0);options.setMinimumWidth(0);options.setPadding(0,0,0,0);
                    line.addView(options,new LinearLayout.LayoutParams(dp(44),dp(44)));
                }
                panel.addView(line);
            }
            if(uncertain>0||excluded)button("စာစောင် ထပ်ထည့်ရန်",v->editReview(rows,-1));
            if(confirmed.isEmpty()&&suggested.isEmpty())button("Chat အမည် ပြင်ဆင်ရန်",v->confirmChat());
            footer.setVisibility(View.VISIBLE);
            footer.addView(make("မူရင်း Chat ပြန်ကြည့်ရန်",v->reopenChat()));
            final int total=count;
            final boolean needsReview=viber&&DirectEntryJournal.hasUncertainViberSelection(rows);
            final boolean messengerNeedsReview=!viber&&MessengerStructure.requiresManualAcknowledgement(store.batchRaw(batch),rows);
            final boolean needsAcknowledgement=legacy||needsReview||messengerNeedsReview;
            final boolean eligible=count>0&&!mixed&&(!confirmed.isEmpty()||!suggested.isEmpty());
            final String reviewedSnapshot=rows.toString();
            final String reviewedBatch=batch;
            // A single explicit confirmation replaces the extra checkbox. Keep the
            // final review acknowledgment and stale snapshot check for both sources.
            Runnable publish=()->{
                if(!foreground)return;
                if(smart&&CapturePermission.status(this)!=PermissionState.Status.READY){SmartCompare.invalidate(this);draw();return;}
                try{
                    JSONArray current=store.review(batch);
                    if(!reviewedBatch.equals(batch)||!reviewedSnapshot.equals(current.toString())||
                        store.mixedChats(batch)||(!viber&&!MessengerStructure.validBatch(store.batchRaw(batch)))){draw();return;}
                    if(store.batchChat(batch).isEmpty()&&!suggested.isEmpty())store.saveBatchChat(batch,suggested);
                    if(!DirectEntryJournal.acceptSourceReview(this,batch,store.batchChat(batch),current,pkg,true))throw new IllegalStateException("Handoff unavailable");
                    try{store.clear();}finally{finish();}
                }catch(Exception e){error(e);}
            };
            Runnable submit=()->{if(comparison==null)publish.run();else comparison.recheck(this,publish);};
            Button confirm=make("အတည်ပြုမည်",v->{
                if(smart||needsAcknowledgement)dialog()
                    .setTitle("မူရင်း Chat နှင့် တိုက်စစ်ပြီးပြီလား?")
                    .setMessage(smart?"Chat ပိုင်ရှင်၊ ရက်၊ အချိန်နဲ့ စာတူတွေကို စစ်ပြီး ရွေးထားတဲ့ "+total+" စောင်ကို Preview ဆီ ပို့မလား?":legacy?"ယခင် Review ကို မဖျက်ဘဲ ထိန်းထားသည်။ မူရင်းနှင့် တိုက်စစ်ပြီးမှ စာ "+total+" စောင် ထည့်ပါ။":"မူရင်း Chat နှင့် စာစောင်အစီအစဉ်ကို တိုက်စစ်ပြီး စာ "+total+" စောင် ထည့်ရန် အတည်ပြုပါ။")
                    .setNegativeButton("မလုပ်သေးပါ",null)
                    .setPositiveButton("အတည်ပြုမည်",(di,w)->submit.run()).show();
                else submit.run();
            });
            android.graphics.drawable.GradientDrawable glossy=new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xffec6185,0xffb51b46,0xff801132});
            glossy.setCornerRadius(dp(16));confirm.setBackground(glossy);confirm.setTextColor(Color.WHITE);confirm.setElevation(dp(3));
            confirm.setEnabled(eligible);
            confirm.setAlpha(eligible?1f:.45f);
            footer.addView(confirm,new LinearLayout.LayoutParams(-1,dp(54)));
        }catch(Exception e){error(e);button("ပြန်သွားရန်",v->{page=0;draw();});}
    }
    private void showMessengerEvidence(){
        TextView report=text(CaptureService.messengerDiagnostic(this),13,0xffeeeeF4);
        report.setTextIsSelectable(true);report.setPadding(dp(12),dp(8),dp(12),dp(8));
        ScrollView contents=new ScrollView(uiContext());contents.addView(report);
        dialog().setTitle("Messenger စစ်ဆေးချက် — စာသားမပါ").setView(contents)
            .setPositiveButton("ပိတ်မည်",null).show();
    }
    private void exportCaptureEvidence(){
        if(!BuildConfig.DEBUG)return;
        try{
            String pkg=store.batchPackage(batch);
            if(!MessengerStructure.previewSupported(pkg)||store.batchState(batch)!=1)
                throw new IllegalStateException("Stopped supported test batch required");
            boolean viber=ViberStructure.PKG.equals(pkg);
            JSONArray captures=store.batchRaw(batch),review=store.review(batch);
            if(captures.length()==0)throw new IllegalStateException("No captures");
            JSONArray replay=viber?ViberReview.build(captures):MessengerStructure.review(captures);
            JSONObject evidence=new JSONObject()
                .put("schema","cherry-dual-import-evidence-v2")
                .put("source_package",pkg)
                .put("source_app",viber?"Viber":"Messenger")
                .put("application_id",BuildConfig.APPLICATION_ID)
                .put("version_name",BuildConfig.VERSION_NAME)
                .put("source_revision",BuildConfig.SOURCE_REVISION)
                .put("device_model",Build.MODEL)
                .put("android_release",Build.VERSION.RELEASE)
                .put("sdk_int",Build.VERSION.SDK_INT)
                .put("exported_at_ms",System.currentTimeMillis())
                .put("batch_id",batch)
                .put("chat_title",store.suggestedChat(batch))
                .put("capture_count",captures.length())
                .put("captures",captures)
                .put("review",review)
                .put("engine_replay",replay);
            if(viber)evidence.put("viber_analysis",ViberEvidence.analyze(captures));
            else evidence.put("service_diagnostic",CaptureService.messengerDiagnostic(this));
            pendingEvidenceJson=evidence.toString(2);
            Intent create=new Intent(Intent.ACTION_CREATE_DOCUMENT);
            create.addCategory(Intent.CATEGORY_OPENABLE);
            create.setType("application/json");
            create.putExtra(Intent.EXTRA_TITLE,"cherry-"+(viber?"viber":"messenger")+"-evidence-"+System.currentTimeMillis()+".json");
            startActivityForResult(create,EXPORT_EVIDENCE_REQUEST);
        }catch(Exception e){pendingEvidenceJson="";error(e);}
    }
    private void reviewMenu(){
        try{
            JSONArray rows=store.review(batch);boolean hasHidden=false;
            for(int i=0;i<rows.length();i++)if(!rows.optJSONObject(i).optBoolean("include")){hasHidden=true;break;}
            java.util.ArrayList<String> items=new java.util.ArrayList<>();
            java.util.ArrayList<Integer> actions=new java.util.ArrayList<>();
            items.add("Chat အမည် ပြင်ဆင်ရန်");actions.add(0);
            if(BuildConfig.DEBUG && MessengerStructure.previewSupported(store.batchPackage(batch))){items.add("စမ်းသပ်ဒေတာ JSON ထုတ်ယူရန်");actions.add(4);}
            items.add("စာစောင် ထပ်ထည့်ရန်");actions.add(1);
            if(hasHidden){items.add(excluded?"ဖယ်ထားသောစာများ ဖျောက်ရန်":"ဖယ်ထားသောစာများ ကြည့်ရန်");actions.add(3);}
            items.add("မပို့ဘဲ ပယ်ဖျက်မည်");actions.add(2);
            dialog().setTitle("စာသားတိုက်စစ်ရန်").setItems(items.toArray(new String[0]),(di,i)->{
                try{int action=actions.get(i);if(action==0)confirmChat();else if(action==1)editReview(rows,-1);
                    else if(action==2)onBackPressed();else if(action==4)exportCaptureEvidence();else{excluded=!excluded;draw();}}
                catch(Exception e){error(e);}
            }).show();
        }catch(Exception e){error(e);}
    }
    private void messageMenu(View anchor,JSONArray rows,int index){
        try{
            JSONObject r=rows.getJSONObject(index);boolean included=r.optBoolean("include");
            if(r.optBoolean("locked_excluded")||"MEDIA_EXCLUDED".equals(r.optString("kind")))return;
            PopupMenu menu=new PopupMenu(uiContext(),anchor);
            menu.getMenu().add(0,1,0,"ပြင်ဆင်ရန်");menu.getMenu().add(0,2,1,included?"ဖယ်ရှားရန်":"ပြန်ထည့်ရန်");
            if(included){
                menu.getMenu().add(0,3,2,"စာစောင် ခွဲရန်");
                int next=nextIncluded(rows,index,1),prev=nextIncluded(rows,index,-1);
                if(next>=0){menu.getMenu().add(0,4,3,"နောက်စာနှင့် ပေါင်းရန်");menu.getMenu().add(0,6,5,"အောက်ရွှေ့ရန်");}
                if(prev>=0)menu.getMenu().add(0,5,4,"အပေါ်ရွှေ့ရန်");
            }
            menu.setOnMenuItemClickListener(item->{
                switch(item.getItemId()){
                    case 1:editReview(rows,index);break;
                    case 2:
                        if(included)dialog().setMessage("ဒီစာကို ဖယ်ရှားမလား?").setNegativeButton("မဖယ်ပါ",null)
                            .setPositiveButton("ဖယ်မည်",(di,w)->setReviewIncluded(rows,r,false)).show();
                        else setReviewIncluded(rows,r,true);
                        break;
                    case 3:splitReview(rows,index);break;
                    case 4:mergeReview(rows,index,nextIncluded(rows,index,1));break;
                    case 5:moveReview(rows,index,-1);break;
                    case 6:moveReview(rows,index,1);break;
                    default:return false;
                }return true;
            });menu.show();
        }catch(Exception e){error(e);}
    }
    private int nextIncluded(JSONArray rows,int index,int direction){
        for(int n=index+direction;n>=0&&n<rows.length();n+=direction)if(rows.optJSONObject(n).optBoolean("include"))return n;
        return -1;
    }
    private void moveReview(JSONArray rows,int index,int direction){
        int to=nextIncluded(rows,index,direction);if(to<0)return;
        mutate(rows,()->{JSONObject r=rows.getJSONObject(index),other=rows.getJSONObject(to);rows.put(index,other);rows.put(to,r);});
    }
    private void confirmChat(){
        EditText name=new EditText(uiContext());name.setSingleLine(true);name.setText(store.batchChat(batch));
        try{if(name.getText().length()==0&&MessengerStructure.PKG.equals(store.batchPackage(batch)))name.setText(MessengerStructure.title(store.batchRaw(batch)));}catch(Exception ignored){}
        name.setHint("မူရင်း စမ်းသပ် Chat အမည်");
        dialog().setTitle("Chat အမည် ကိုယ်တိုင် အတည်ပြုရန်").setMessage("ဖမ်းယူမှုအားလုံး Chat တစ်ခုတည်းမှ ဖြစ်ကြောင်း မူရင်းနှင့် တိုက်စစ်ပါ။ အမည်တူရုံဖြင့် Chat identity အတည်မပြုနိုင်ပါ။")
            .setView(name).setNegativeButton("မပြင်ပါ",null).setPositiveButton("အတည်ပြုမည်",(di,w)->{
                try{store.saveBatchChat(batch,name.getText().toString());draw();}catch(Exception e){error(e);}
            }).show();
    }
    private void reopenChat(){
        try{
            Intent launch=getPackageManager().getLaunchIntentForPackage(store.batchPackage(batch));
            if(launch==null)throw new IllegalStateException("App unavailable");startActivity(launch);
        }catch(Exception e){error(e);}
    }
    private void setReviewIncluded(JSONArray rows,JSONObject row,boolean include){
        int position=scroll.getScrollY();
        mutate(rows,()->BatchLogic.setManualReviewIncluded(row,include));
        scroll.post(()->scroll.scrollTo(0,position));
    }
    private interface Change {void run() throws Exception;}
    private void mutate(JSONArray rows,Change change){try{change.run();store.saveReview(batch,rows);draw();}catch(Exception e){error(e);}}
    private void editReview(JSONArray rows,int i){
        try{
            EditText input=new EditText(uiContext());input.setMinLines(3);
            if(i>=0)input.setText(rows.getJSONObject(i).getString("body"));
            dialog().setTitle("စာသား ပြင်ဆင်ရန်").setView(input).setNegativeButton("မပြင်ပါ",null).setPositiveButton("သိမ်းမည်",(d,w)->mutate(rows,()->{
                String body=input.getText().toString();BatchLogic.requireBody(body);
                if(i>=0){rows.getJSONObject(i).put("body",body);rows.getJSONObject(i).put("correction","manual-edit");}
                else{JSONObject row=new JSONObject();row.put("source","manual-correction");row.put("original","");row.put("body",body);row.put("kind","MANUAL_CORRECTION");row.put("include",true);rows.put(row);}
            })).show();
        }catch(Exception e){error(e);}
    }
    private void splitReview(JSONArray rows,int index){
        try{
            JSONObject row=rows.getJSONObject(index);
            LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);
            EditText first=new EditText(uiContext()),second=new EditText(uiContext());
            first.setMinLines(2);second.setMinLines(2);first.setText(row.getString("body"));
            first.setHint("ပထမစာစောင်");second.setHint("ဒုတိယစာစောင်");fields.addView(first);fields.addView(second);
            dialog().setTitle("မူရင်း Chat အတိုင်း စာနှစ်စောင် ခွဲရန်").setView(fields).setNegativeButton("မခွဲပါ",null).setPositiveButton("ခွဲမည်",(di,w)->{
                try{
                    String one=first.getText().toString(),two=second.getText().toString();BatchLogic.requireBody(one);BatchLogic.requireBody(two);
                    JSONObject left=new JSONObject(row.toString()),right=new JSONObject(row.toString());
                    left.put("body",one);right.put("body",two);left.put("correction","manual-split-first");right.put("correction","manual-split-second");
                    JSONArray revised=new JSONArray();
                    for(int i=0;i<rows.length();i++){if(i==index){revised.put(left);revised.put(right);}else revised.put(rows.getJSONObject(i));}
                    store.saveReview(batch,revised);draw();
                }catch(Exception e){error(e);}
            }).show();
        }catch(Exception e){error(e);}
    }
    private void mergeReview(JSONArray rows,int leftIndex,int rightIndex){
        try{
            JSONObject left=rows.getJSONObject(leftIndex),right=rows.getJSONObject(rightIndex);
            EditText body=new EditText(uiContext());body.setMinLines(4);body.setText(left.getString("body")+"\n"+right.getString("body"));
            dialog().setTitle("မူရင်းစာတစ်စောင်ဖြစ်မှ ပေါင်းပါ").setView(body).setNegativeButton("မပေါင်းပါ",null).setPositiveButton("ပေါင်းမည်",(di,w)->{
                try{
                    String value=body.getText().toString();BatchLogic.requireBody(value);
                    JSONObject merged=new JSONObject(left.toString());merged.put("body",value);merged.put("correction","manual-merge");merged.put("merged_source",right.toString());
                    JSONArray revised=new JSONArray();
                    for(int i=0;i<rows.length();i++){if(i==leftIndex)revised.put(merged);else if(i!=rightIndex)revised.put(rows.getJSONObject(i));}
                    store.saveReview(batch,revised);draw();
                }catch(Exception e){error(e);}
            }).show();
        }catch(Exception e){error(e);}
    }
}
