package com.cherryai.pilot;

import java.util.*;

/** One cloud-planned step. The host owns turn state. No callback can dispatch a tool. */
public final class ShadowFlow {
    private ShadowFlow(){}
    public interface Local {
        String propose(Bridge.Goal goal, Map<String,Object> trusted) throws Exception;
    }
    public static final class Outcome {
        public final String next,raw;
        public final Bridge.Result result;
        Outcome(String next,String raw,Bridge.Result result){this.next=next;this.raw=raw;this.result=result;}
    }
    // Copy trusted scalar and identity fields before passing them to an untrusted callback.
    private static Map<String,Object> snapshot(Map<String,Object> fields) {
        Map<String,Object> copy=new LinkedHashMap<>();
        for(Map.Entry<String,Object> item:fields.entrySet()) {
            Object v=item.getValue();
            if(v instanceof Map<?,?>)v=Collections.unmodifiableMap(new LinkedHashMap<>((Map<?,?>)v));
            else if(!(v instanceof String||v instanceof Integer||v instanceof Boolean))throw new IllegalArgumentException();
            copy.put(item.getKey(),v);
        }
        return Collections.unmodifiableMap(copy);
    }
    public static Outcome step(Bridge.Turn turn, Bridge.Goal goal, Map<String,Object> phone, Local local) throws Exception {
        String blocked=turn.enter();
        if(blocked!=null)return new Outcome(blocked,null,null);
        try { return guarded(turn,goal,phone,local); }
        finally {turn.leave();}
    }
    private static Outcome guarded(Bridge.Turn turn, Bridge.Goal goal, Map<String,Object> phone, Local local) throws Exception {
        if(goal==null)return new Outcome("CHAT_ONLY",null,null);
        if(local==null)return new Outcome(turn.fallback(),null,null);
        Map<String,Object> state=snapshot(phone);
        String raw=local.propose(goal,state);
        String blocked=turn.terminal();
        if(blocked!=null)return new Outcome(blocked,null,null);
        Bridge.Result result=Bridge.inspect(goal,state,raw);
        String next;
        switch(result.status) {
            case "MALFORMED": next=turn.fallback();break;
            case "BLOCK": next="STOP";break;
            case "ABSTAIN":
                Object reason=result.prediction.get("no_call");
                if("return_to_cloud".equals(reason))next=turn.fallback();
                else if("clarify".equals(reason))next="ASK";
                else {turn.cancel();next="STOP";}
                break;
            default:next=result.status;
        }
        return new Outcome(next,raw,result);
    }
}
