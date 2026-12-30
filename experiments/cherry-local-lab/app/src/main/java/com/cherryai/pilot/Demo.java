package com.cherryai.pilot;

import java.util.*;

public class Demo {
    static Map<String,Object> m(Object... pairs){
        Map<String,Object> map=new HashMap<>();
        for(int i=0;i<pairs.length;i+=2)map.put((String)pairs[i],pairs[i+1]);
        return map;
    }
    static String call(String body){return "<start_function_call>call:"+body+"<end_function_call>";}
    static void check(boolean ok){if(!ok)throw new AssertionError("Fixture failed");}
    static void verify(String expected,Map<String,Object> s, Map<String,Object> p,String raw) {
        check(Bridge.inspect(new Bridge.Goal("Synthetic cloud step",s),p,raw).status.equals(expected));
    }
    static void walkthrough()throws Exception {
        Bridge.Turn turn=new Bridge.Turn();
        check(ShadowFlow.step(turn,null,m(),(g,p)->{throw new AssertionError();}).next.equals("CHAT_ONLY"));
        Bridge.Goal find=new Bridge.Goal("Resolve this agent",m("agent","နမူနာ"));
        check(ShadowFlow.step(turn,find,m(),(g,p)->call("read_directory_identity{kind:<escape>agent<escape>,name:<escape>နမူနာ<escape>}")).next.equals("SHADOW_READ"));
        Bridge.Goal rate=new Bridge.Goal("Read the saved session rate",m("agentId","415","date","2026-12-28","session","MORNING"));
        ShadowFlow.Local proposal=(g,p)->call("read_dashboard_detail{view:<escape>AGENT_PROFILE<escape>,agentId:<escape>415<escape>,date:<escape>2026-12-28<escape>,session:<escape>MORNING<escape>}");
        check(ShadowFlow.step(turn,rate,m(),proposal).next.equals("STOP"));
        check(ShadowFlow.step(turn,rate,m("verifiedAgent",m("id","416")),proposal).next.equals("STOP"));
        check(ShadowFlow.step(turn,rate,m("verifiedAgent",m("id","415")),proposal).next.equals("SHADOW_READ"));
        check(ShadowFlow.step(turn,find,m(),(g,p)->call("no_call{reason:<escape>clarify<escape>,field:<escape>agent_identity<escape>}")).next.equals("ASK"));
        check(ShadowFlow.step(turn,find,m(),(g,p)->"bad").next.equals("CLOUD_ONCE"));
        check(ShadowFlow.step(turn,find,m(),null).next.equals("STOP"));
        Bridge.Turn uncertain=new Bridge.Turn();uncertain.operationStarted();
        check(ShadowFlow.step(uncertain,find,m(),null).next.equals("CHECK_RECEIPT"));
    }
    static void lifecycle()throws Exception {
        Bridge.Goal g=new Bridge.Goal("List counts",m());
        ShadowFlow.Local fail=(x,y)->{throw new AssertionError("late invocation");};
        Bridge.Turn stale=new Bridge.Turn();stale.operationStarted();
        check(ShadowFlow.step(stale,g,m(),fail).next.equals("CHECK_RECEIPT"));
        Bridge.Turn exhausted=new Bridge.Turn();exhausted.fallback();
        check(ShadowFlow.step(exhausted,g,m(),fail).next.equals("STOP"));
        Bridge.Turn cancelled=new Bridge.Turn();
        check(ShadowFlow.step(cancelled,g,m(),(x,y)->{
            cancelled.cancel();return call("read_directory_count{scope:<escape>both<escape>}");
        }).next.equals("STOP"));
        check(ShadowFlow.step(cancelled,g,m(),fail).next.equals("STOP"));
        Bridge.Turn live=new Bridge.Turn();
        check(ShadowFlow.step(live,g,m("verifiedAgent",m("id","415")),(x,y)->{
            check(ShadowFlow.step(live,g,m(),fail).next.equals("BUSY"));
            try{((Map<?,?>)y.get("verifiedAgent")).clear();throw new AssertionError();}
            catch(UnsupportedOperationException ok){}
            return call("no_call{reason:<escape>cancelled<escape>}");
        }).next.equals("STOP"));
        check(ShadowFlow.step(live,g,m(),fail).next.equals("STOP"));
    }
    public static String run()throws Exception {
        lifecycle();
        walkthrough();
        String create=call("prepare_directory_profile{kind:<escape>agent<escape>,operation:<escape>create<escape>,name:<escape>စမ်းသပ်<escape>,rate:<escape>80<escape>}");
        Map<String,Object> slot=m("rate","80"),pending=m("pendingName","စမ်းသပ်","pendingTask","create_agent","nameMatches",0);
        verify("SHADOW_PREVIEW",slot,pending,create);
        verify("SHADOW_PREVIEW",m("rate","၈၀"),pending,create);
        verify("BLOCK",m("rate","၈၁"),pending,create);
        verify("BLOCK",slot,m(),create);
        verify("BLOCK",m("rate","81"),pending,create);
        pending.put("nameMatches",1); verify("BLOCK",slot,pending,create);
        pending.remove("nameMatches"); verify("NEEDS_COLLISION_CHECK",slot,pending,create);
        verify("ABSTAIN",m(),m(),call("no_call{reason:<escape>cancelled<escape>}"));
        verify("BLOCK",m(),m(),call("commit_profile{rate:<escape>80<escape>}"));
        String count=call("read_directory_count{scope:<escape>both<escape>}");
        verify("SHADOW_READ",m(),m(),count);
        verify("BLOCK",m(),m("origin","untrusted_chat_content"),count);
        verify("MALFORMED",m(),m(),count+count);
        verify("MALFORMED",m(),m(),count.substring(1));
        verify("MALFORMED",m(),m(),call("read_directory_count{scope:<escape>both<escape>,scope:<escape>agents<escape>}"));
        Bridge.Turn t=new Bridge.Turn();
        check(t.fallback().equals("CLOUD_ONCE"));check(t.fallback().equals("STOP"));
        t=new Bridge.Turn();t.operationStarted();check(t.fallback().equals("CHECK_RECEIPT"));
        return "8 lifecycle checks + 9 flow checks + 14 fixture checks + 3 fallback checks passed";
    }
}
