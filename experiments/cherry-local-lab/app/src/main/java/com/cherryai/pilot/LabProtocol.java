package com.cherryai.pilot;

import java.io.IOException;
import java.util.Locale;

/** Split a verified, pre-rendered fixture. No interpretation of its text. */
final class LabProtocol {
    static final String HEAD="<bos><start_of_turn>developer\n";
    static final String BREAK="<end_of_turn>\n<start_of_turn>user\n";
    static final String TAIL="<end_of_turn>\n<start_of_turn>model\n";
    final String system,user;
    LabProtocol(String wire)throws IOException {
        int mid=wire.indexOf(BREAK);
        Suite.require(wire.startsWith(HEAD) && mid>HEAD.length() && mid==wire.lastIndexOf(BREAK)
            && wire.endsWith(TAIL) && mid+BREAK.length()<wire.length()-TAIL.length());
        system=wire.substring(HEAD.length(),mid);
        user=wire.substring(mid+BREAK.length(),wire.length()-TAIL.length());
        Suite.require(!system.contains("<start_of_turn>")&&!user.contains("<start_of_turn>") &&
            !system.contains("<end_of_turn>")&&!user.contains("<end_of_turn>"));
    }
    static boolean rawRetry(int index,String stage,boolean stopped) {
        return !stopped && index==0 && ("conversation.create".equals(stage)
            || "conversation.send".equals(stage) || "conversation.format".equals(stage));
    }
    static String detail(Throwable t) {
        StringBuilder out=new StringBuilder();
        for(int n=0;t!=null && n<3;n++,t=t.getCause()){
            String line=t.getMessage();
            if(n>0)out.append("\n");
            out.append(t.getClass().getSimpleName());
            if(line==null)continue;
            for(String token:line.split("\\s+")){
                String low=token.toLowerCase(Locale.ROOT);
                if(token.contains("/")||token.contains("\\")||low.contains("content:"))token="[path]";
                if(low.contains("prompt")||low.contains("instruction")||low.contains("<start_")
                    ||low.contains("<bos>")||low.contains("{")||low.contains("payload")
                    ||low.contains("input text")||low.contains("goal")||low.contains("evidence")
                    ||!token.matches("[ -~]*")){out.append(" [omitted]");break;}
                if(token.length()>80) token="[omitted]";
                if(out.length()+token.length()>=460)break;
                out.append(' ').append(token);
            }
        }
        return out.toString();
    }
}
