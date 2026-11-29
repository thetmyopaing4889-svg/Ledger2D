package com.myanmar.cherrydirectcapture;
import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
/** Small cross-process status record, never credentials or shell output. */
final class SetupProgress {
    static void write(Context c,String value){
        if(value==null||!value.matches("[A-Z0-9_]{1,64}"))return;
        AtomicFile file=new AtomicFile(new File(c.getNoBackupFilesDir(),"smart_setup_stage"));
        FileOutputStream out=null;
        try{out=file.startWrite();out.write(value.getBytes(StandardCharsets.US_ASCII));file.finishWrite(out);}
        catch(IOException e){if(out!=null)file.failWrite(out);}
    }
    static String read(Context c){
        try{
            String s=new String(new AtomicFile(new File(c.getNoBackupFilesDir(),"smart_setup_stage")).readFully(),StandardCharsets.US_ASCII);
            return s.matches("[A-Z0-9_]{1,64}")?s:"UNKNOWN";
        }catch(IOException|RuntimeException e){return "NOT_STARTED";}
    }
    static boolean hasExit(String output){return output.matches("(?s).*CHERRY_EXIT:[0-9]+\\s+.*");}
    static String classify(String output){
        String s=output.toLowerCase(Locale.ROOT);
        if(s.contains("has not requested permission")||s.contains("not a changeable permission type"))return "MANIFEST_ERROR";
        if(s.contains("unknown package")||s.contains("unknown user"))return "PACKAGE_ERROR";
        if(s.contains("grant_runtime_permissions")||s.contains("securityexception")||s.contains("permission denial")||s.contains("not allowed"))return "GRANT_DENIED";
        if(s.contains("cherry_exit:0")&&hasExit(output))return "VERIFY_FAILED";
        if(hasExit(output))return "GRANT_FAILED";
        return "STREAM_FAILED";
    }
    static String message(String stage){
        if("GRANTED".equals(stage))return "အထူး Permission ရရှိပြီ။ Cherry ထဲတွင် GRANTED ပြန်စစ်ပါ။ Wireless debugging ပိတ်ပြီး Cherry pairing ကို Forget လုပ်ပါ။";
        if("GRANT_DENIED".equals(stage))return "Android က အထူး Permission ငြင်းပယ်ပါသည်။ Redmi/HyperOS တွင် USB debugging (Security settings) ကို စစ်ပါ။ ခွင့်မပြုနိုင်ပါက ပုံမှန် Settings နည်းကို သုံးပါ။";
        if("PAIR_DISCOVERY_FAILED".equals(stage)||"PAIR_FAILED".equals(stage))return "Pairing မအောင်မြင်ပါ။ Pairing code အသစ်သုံးပါ။ Auto discovery မရပါက port နှစ်ခု ထည့်နိုင်ပါသည်။";
        if("CONNECT_FAILED".equals(stage))return "Pairing ပြီးသော်လည်း ADB ချိတ်ဆက်မရပါ။ Wireless debugging ရဲ့ connect port ကို စစ်ပါ။";
        if("STREAM_FAILED".equals(stage)||"GRANT_TIMEOUT".equals(stage))return "ADB command stream ပြတ်တောက်ပါသည်။ အထူး Permission မရရှိသေးပါ။";
        if("VERIFY_FAILED".equals(stage))return "System အထူး Permission ကို အတည်မပြုနိုင်သေးပါ။";
        return "Setup မပြီးသေးပါ။ အခြေအနေ: "+stage;
    }
    private SetupProgress(){}
}
