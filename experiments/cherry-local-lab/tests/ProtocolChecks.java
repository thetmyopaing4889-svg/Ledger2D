package com.cherryai.pilot;

import java.io.IOException;
import static com.cherryai.pilot.LabProtocol.*;

final class ProtocolChecks {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception {
        String s="role\n  next",u=" ၈၀\n80 ";
        String valid=HEAD+s+BREAK+u+TAIL;
        LabProtocol parts=new LabProtocol(valid);
        check(parts.system.equals(s)&&parts.user.equals(u));
        for(String invalid:new String[]{valid+TAIL,valid+BREAK,valid.substring(1),valid.trim(),HEAD+BREAK+u+TAIL,HEAD+s+BREAK+TAIL,valid+valid}){
            try {new LabProtocol(invalid);throw new AssertionError();}catch(IOException expected){}
        }
        for(String stage:new String[]{"conversation.create","conversation.send","conversation.format"}){
            check(rawRetry(0,stage,false)&&!rawRetry(1,stage,false)&&!rawRetry(0,stage,true));
        }
        check(!rawRetry(0,"conversation.close",false)&&!rawRetry(0,"raw.create",false));
        String d=detail(new IOException("FAILED /test/private.litertlm",new RuntimeException("invalid input {secret}")));
        check(d.contains("FAILED")&&d.contains("invalid")&&!d.contains("private")&&!d.contains("secret"));
        System.out.println("Turn framing, bounded retry and diagnostic checks passed");
    }
}
