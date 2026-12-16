package com.myanmar.cherrydirectcapture;

import android.app.*;
import android.content.*;
import android.os.*;
import android.content.pm.PackageManager;
import io.github.muntashirakon.adb.AbsAdbConnectionManager;
import io.github.muntashirakon.adb.AdbStream;
import io.github.muntashirakon.adb.android.AdbMdns;
import java.security.*;
import java.security.cert.Certificate;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

/**
 * Temporary, isolated user-started setup process. No general-purpose shell UI,
 * no remote host selection, no stored ADB key, no capture or chat access.
 * ADB runs one fixed permission grant for this app package.
 */
public final class SmartSetupService extends Service {
    private static final int ID=7181, RESULT=7182;
    private static final String CHANNEL="cherry_smart_setup";
    private static SmartSetupService active;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private String token;
    private boolean running;
    private boolean setupOnly;
    private volatile boolean done;
    private volatile String stage="START";
    private final Runnable timeout=()->finish(false,"TIMEOUT_"+stage,"Setup အချိန်ပြည့်ပါပြီ။");
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        // This isolated service is reached only from the foreground Smart Setup screen
        // after an explicit user action; it performs one fixed grant for this app only.
        if(done)return START_NOT_STICKY;
        if(active==this)return START_NOT_STICKY;
        active=this;token=UUID.randomUUID().toString();
        setupOnly=intent!=null&&intent.getBooleanExtra("setup_only",false);
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Cherry Smart Setup",NotificationManager.IMPORTANCE_HIGH));
        nm.cancel(RESULT);
        startForeground(ID,notification("Wireless debugging မှ Pairing code ၆ လုံးကို ထည့်ပါ။",true));
        progress("WAIT_CODE");
        main.postDelayed(timeout,95000);
        if(Build.VERSION.SDK_INT<30||CapturePermission.special(this))
            finish(CapturePermission.special(this),CapturePermission.special(this)?"GRANTED":"UNSUPPORTED","အထူး Permission အခြေအနေ စစ်ဆေးပြီးပါပြီ။");
        return START_NOT_STICKY;
    }
    private PendingIntent action(String name,boolean reply){
        Intent i=new Intent(this,SmartSetupReply.class).setAction(name).putExtra("token",token);
        int flags=PendingIntent.FLAG_CANCEL_CURRENT|(reply&&Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:reply?0:PendingIntent.FLAG_IMMUTABLE);
        return PendingIntent.getBroadcast(this,reply?7183:7184,i,flags);
    }
    private PendingIntent home(){
        Intent home=new Intent(this,BatchActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if(setupOnly)home.setAction(BatchActivity.SETUP_ACTION);
        return PendingIntent.getActivity(this,7185,home,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private Notification notification(String message,boolean input){
        Notification.Builder b=new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_lock).setContentTitle("Cherry Smart Setup")
            .setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message))
            .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(home()).setOngoing(true);
        if(input){
            RemoteInput r=new RemoteInput.Builder("pair_code").setLabel("Code ၆ လုံး (လိုအပ်မှ port များ)").build();
            b.addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_send,"Code ထည့်ရန်",action("pair",true)).addRemoteInput(r).build());
        }
        b.addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"ပယ်ဖျက်ရန်",action("cancel",false)).build());
        return b.build();
    }
    static void cancel(String token){
        SmartSetupService s=active;
        if(s!=null&&s.token.equals(token))s.finish(false,"CANCELLED","Setup ပယ်ဖျက်ပြီးပါပြီ။");
    }
    static void submit(String token,String raw){
        SmartSetupService s=active;
        if(s==null||s.done||s.running||!s.token.equals(token))return;
        SetupRequest request=SetupRequest.parse(raw);
        if(request==null){
            s.getSystemService(NotificationManager.class).notify(ID,s.notification("Code ၆ လုံး၊ သို့မဟုတ် code pairing-port connect-port ထည့်ပါ။",true));return;
        }
        s.running=true;
        s.getSystemService(NotificationManager.class).notify(ID,s.notification("ဖုန်းအတွင်း ချိတ်ဆက်နေပါသည်…",false));
        s.main.removeCallbacks(s.timeout);s.main.postDelayed(s.timeout,75000);
        s.worker.execute(()->s.pairAndGrant(request));
    }
    private int discover(String type) throws Exception{
        CountDownLatch latch=new CountDownLatch(1);
        AtomicInteger port=new AtomicInteger(-1);
        AdbMdns mdns=new AdbMdns(getApplicationContext(),type,(address,p)->{
            if(address!=null&&p>0&&p<=65535&&port.compareAndSet(-1,p))latch.countDown();
        });
        mdns.start();
        try{if(!latch.await(8000,TimeUnit.MILLISECONDS))throw new java.io.IOException("Discovery timeout");return port.get();}
        finally{mdns.stop();}
    }
    private synchronized void progress(String value){
        if(done)return;
        stage=value;SetupProgress.write(this,value);
    }
    private void pairAndGrant(SetupRequest request){
        String result="PAIR_FAILED";
        try(LocalConnection adb=new LocalConnection()){
            progress("PAIR_DISCOVERY");
            int pairing=request.pairPort>0?request.pairPort:discover(AdbMdns.SERVICE_TYPE_TLS_PAIRING);
            progress("PAIR");
            if(!adb.pair("127.0.0.1",pairing,request.code))throw new java.io.IOException("Pair failed");
            progress("PAIRED");
            result="CONNECT_FAILED";
            for(int attempt=1;attempt<=3&&!done&&!Thread.currentThread().isInterrupted();attempt++){
                if(CapturePermission.special(this)){result="GRANTED";break;}
                try{
                    progress("CONNECT_"+attempt);
                    int connect=request.connectPort>0?request.connectPort:discover(AdbMdns.SERVICE_TYPE_TLS_CONNECT);
                    if(!adb.connect("127.0.0.1",connect)&&!adb.isConnected())
                        throw new java.io.IOException("Connect failed");
                    progress("GRANT_"+attempt);
                    String packageName=getPackageName();
                    if(!"com.myanmar.ledger2d".equals(packageName)&&
                        !"com.myanmar.ledger2d.messengerevidence".equals(packageName)&&
                        !(com.myanmar.ledger2d.BuildConfig.CHERRY_AI_PREVIEW&&
                            "com.myanmar.ledger2d.cherryailite".equals(packageName)))
                        throw new SecurityException("Unexpected package");
                    result=grant(adb);
                    if("GRANTED".equals(result)||"GRANT_DENIED".equals(result)||"MANIFEST_ERROR".equals(result)
                        ||"PACKAGE_ERROR".equals(result)||"GRANT_TIMEOUT".equals(result))break;
                }catch(Exception|LinkageError e){
                    result=CapturePermission.special(this)?"GRANTED":stage.startsWith("GRANT")?"STREAM_FAILED":"CONNECT_FAILED";
                    if("GRANTED".equals(result))break;
                }
                if(attempt<3&&!done){adb.disconnect();Thread.sleep(350);}
            }
        }catch(Exception|LinkageError e){
            if(CapturePermission.special(this))result="GRANTED";
            else if(stage.startsWith("PAIR"))result=stage.equals("PAIR_DISCOVERY")?"PAIR_DISCOVERY_FAILED":"PAIR_FAILED";
            else if(stage.startsWith("CONNECT"))result="CONNECT_FAILED";
        }
        // Actual Android permission is the authority, not shell output or pairing success.
        final boolean granted=CapturePermission.special(this);
        final String finalResult=granted?"GRANTED":("GRANTED".equals(result)?"VERIFY_FAILED":result);
        main.post(()->finish(granted,finalResult,SetupProgress.message(finalResult)));
    }
    private String grant(LocalConnection adb) throws Exception{
        ExecutorService reader=Executors.newSingleThreadExecutor();
        Future<String> future=reader.submit(()->{
            StringBuilder output=new StringBuilder();
            // Fixed user-authorized local grant only. No user data reaches the shell.
            try(AdbStream stream=adb.openStream("shell:pm grant "+getPackageName()+" android.permission.WRITE_SECURE_SETTINGS 2>&1; echo CHERRY_EXIT:$?")){
                byte[] bytes=new byte[512];
                while(output.length()<8192&&!Thread.currentThread().isInterrupted()){
                    int n;
                    try{n=stream.read(bytes,0,bytes.length);}
                    catch(java.io.IOException e){break;} // upstream 3.1.1 may report peer CLSE as an exception
                    if(n<=0)break;
                    output.append(new String(bytes,0,n,java.nio.charset.StandardCharsets.UTF_8));
                    if(SetupProgress.hasExit(output.toString()))break;
                }
            }catch(java.io.IOException e){/* local check still decides actual success */}
            return output.toString();
        });
        try{
            String output;
            try{output=future.get(10,TimeUnit.SECONDS);}
            catch(TimeoutException e){future.cancel(true);return CapturePermission.special(this)?"GRANTED":"GRANT_TIMEOUT";}
            for(int i=0;i<10&&!CapturePermission.special(this);i++)Thread.sleep(150);
            if(CapturePermission.special(this))return "GRANTED";
            return SetupProgress.classify(output);
        }finally{future.cancel(true);reader.shutdownNow();}
    }
    private synchronized void finish(boolean success,String result,String message){
        if(done)return;done=true;active=null;main.removeCallbacksAndMessages(null);worker.shutdownNow();
        // Never persist raw shell output, credentials, ports or pairing code.
        boolean verified=success&&CapturePermission.special(this);
        if(success&&!verified){result="VERIFY_FAILED";message=SetupProgress.message(result);}
        SetupProgress.write(this,result);
        NotificationManager nm=getSystemService(NotificationManager.class);
        stopForeground(STOP_FOREGROUND_REMOVE);
        nm.notify(RESULT,new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(verified?"Cherry Setup အောင်မြင်ပါပြီ":"Cherry Setup • "+result).setContentText(message)
            .setStyle(new Notification.BigTextStyle().bigText(message)).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(home()).setAutoCancel(true).build());
        stopSelf();
    }
    @Override public void onDestroy(){
        active=null;done=true;main.removeCallbacksAndMessages(null);worker.shutdownNow();
        super.onDestroy();
        // This dedicated, non-sticky setup process owns no ledger/capture state.
        // Termination closes any stalled upstream socket and drops the ephemeral key.
        android.os.Process.killProcess(android.os.Process.myPid());
    }
    private static final class LocalConnection extends AbsAdbConnectionManager {
        private final PrivateKey key;
        private final Certificate cert;
        LocalConnection() throws Exception{
            setApi(Build.VERSION.SDK_INT);setTimeout(8,TimeUnit.SECONDS);setThrowOnUnauthorised(true);
            KeyPairGenerator g=KeyPairGenerator.getInstance("RSA");
            g.initialize(2048,new SecureRandom());java.security.KeyPair pair=g.generateKeyPair();
            key=pair.getPrivate();
            X500Name name=new X500Name("CN=Cherry Smart Setup");
            long now=System.currentTimeMillis();
            cert=new JcaX509CertificateConverter().getCertificate(
                new JcaX509v3CertificateBuilder(name,new java.math.BigInteger(128,new SecureRandom()).add(java.math.BigInteger.ONE),
                    new Date(now-60000),new Date(now+86400000),name,pair.getPublic())
                    .build(new JcaContentSignerBuilder("SHA256withRSA").build(key)));
        }
        @Override protected PrivateKey getPrivateKey(){return key;}
        @Override protected Certificate getCertificate(){return cert;}
        @Override protected String getDeviceName(){return "Cherry Smart Setup";}
    }
}
