package com.cherryai.pilot;
import static com.cherryai.pilot.Demo.*;
import java.util.Map;

public class IdentityChecks {
    public static void main(String[] args) {
        Map<String,Object> s=m("customerId","4","agentId","2");
        String req=call("read_directory_identity{kind:<escape>customer<escape>,id:<escape>4<escape>,agentId:<escape>2<escape>}");
        Map<String,Object> parent=m("id","2");
        verify("SHADOW_READ",s,m("verifiedAgent",parent,"verifiedCustomer",m("id","4","agentId","2")),req);
        verify("BLOCK",s,m("verifiedAgent",parent,"verifiedCustomer",m("id","4","agentId","3")),req);
        verify("BLOCK",s,m("verifiedAgent",parent,"verifiedCustomer",m("id",4,"agentId","2")),req);
        verify("BLOCK",s,m("verifiedAgent",parent,"verifiedCustomer",m("id","4","agentId",true)),req);
        verify("BLOCK",s,m("verifiedAgent",parent,"customerExists",false),req);
        verify("BLOCK",m("agent","Test"),m("verifiedAgent",m("id","2","name","Other")),
            call("read_directory_identity{kind:<escape>agent<escape>,name:<escape>Test<escape>}"));
        System.out.println("6 independent identity checks passed");
    }
}
