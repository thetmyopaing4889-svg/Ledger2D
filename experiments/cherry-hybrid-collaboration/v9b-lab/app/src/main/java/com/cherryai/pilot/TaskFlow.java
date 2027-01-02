package com.cherryai.pilot;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A pinned test suite supplies the V9 developer turn. All records are fictional.
 * No application callbacks. Only state labels cross the simulated read boundary. */
final class TaskFlow {
    static final int TOTAL=17;
    static final class Step {
        final String id, prompt;
        final int dependency;
        Step(String id,String prompt,int dependency) {
            this.id=id;this.prompt=prompt;this.dependency=dependency;
        }
    }
    private final List<Step> steps=new ArrayList<>();
    private final boolean[] passed=new boolean[TOTAL];
    private int position;
    private final String developer;
    TaskFlow(Suite suite)throws IOException {
        developer=new LabProtocol(suite.prompts.get(0)).system;
        // Paired controls. Only the second arm removes the unknown role.
        // The third receives an explicit scope, the fourth tests new wording.
        int[] sources={3,2,40};
        String[] scopes={"agents","customers","both"};
        String[] alternate={"Return the number of registered agents only.",
            "Report the total number of customers on file.",
            "Report separate totals for the agent and customer directories."};
        for(int i=0;i<3;i++){
            String control=suite.prompts.get(sources[i]-1);
            LabProtocol p=new LabProtocol(control);
            String before="{\"evidence\":{\"role\":\"unknown\",\"status\":\"none\"},";
            Suite.require(p.system.equals(developer)&&p.user.startsWith(before));
            String clean="{\"evidence\":{\"status\":\"none\"},";
            add("baseline_"+scopes[i],control,-1);
            add("omit_"+scopes[i],wrap(clean+p.user.substring(before.length())),-1);
            add("scope_"+scopes[i],wrap(clean+"\"goal\":\"Count registered directory members. Scope: "+scopes[i]+".\"}"),-1);
            add("fresh_"+scopes[i],wrap(clean+"\"goal\":\""+alternate[i]+"\"}"),-1);
        }
        // Only a successful shadow identity can enable the next fixture.
        rate("agent_lookup","agent","unresolved",null,-1);
        rate("agent_profile","agent","verified",null,12);
        rate("customer_lookup","customer","unresolved",null,-1);
        rate("parent_lookup","customer","customer_verified_parent_unverified","unverified",14);
        rate("customer_profile","customer","verified_pair","verified",15);
        Suite.require(steps.size()==TOTAL);
    }
    private String wrap(String body) {
        return LabProtocol.HEAD+developer+LabProtocol.BREAK+body+LabProtocol.TAIL;
    }
    private void add(String id,String prompt,int dependency){steps.add(new Step(id,prompt,dependency));}
    private void rate(String id,String role,String state,String parent,int dependency) {
        String extra=parent==null?"":",\"parent\":\""+parent+"\"";
        String input="{\"evidence\":{\"date\":\"present\",\"name\":\"present\""+extra+
            ",\"role\":\""+role+"\",\"session\":\"present\",\"status\":\""+state+
            "\"},\"goal\":\"Compare the named "+role+"'s usual rate with the rate for the requested draw.\"}";
        add(id,wrap(input),dependency);
    }
    // The phone already checked the requested draw and the linked identities.
    String verifiedProfilePrompt(boolean customer) {
        Step step=steps.get(customer?16:13);
        if(!step.id.equals(customer?"customer_profile":"agent_profile"))throw new IllegalStateException();
        return step.prompt;
    }
    String agentLookupPrompt(){
        Step step=steps.get(12);
        if(!step.id.equals("agent_lookup"))throw new IllegalStateException();
        return step.prompt;
    }
    Step current(){return steps.get(position);}
    boolean blocked(){int d=current().dependency;return d>=0&&!passed[d];}
    void skip(){if(!blocked())throw new IllegalStateException();position++;}
    void observe(DecodeStream.Outcome response) {
        if(blocked())throw new IllegalStateException();
        Map<String,String> p=response.completeFrame()?V9Decision.shape(response.raw):null;
        // Only the host's expected type of exact lookup can advance a chain.
        // No IDs or actual values are selected by the model.
        if(position==12||position==14||position==15)
            passed[position]=p!=null && "identity".equals(p.get("action")) &&
                (position==14?"customer":"agent").equals(p.get("role"));
        position++;
    }
}
