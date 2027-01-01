package com.cherryai.pilot;

import java.io.IOException;

/** Negative controls, never a source of executable proposals. */
final class FinishProbe {
    static final int TOTAL=6;
    final String id, prompt;
    final int cap, copies;
    final boolean cancel;
    private FinishProbe(String id,String base,int cap,int copies) {
        this.id=id;
        this.cap=cap;
        this.copies=copies;
        cancel=id.equals("cancel_first");
        StringBuilder text=new StringBuilder();
        for(int i=0;i<copies;i++)text.append(base);
        prompt=text.toString();
    }
    static String input(Suite suite)throws IOException {
        return new TaskFlow(suite).agentLookupPrompt();
    }
    static FinishProbe plan(int i,String prompt,DecodeBudget reference){
        int edge=reference!=null&&reference.decode>=3&&reference.decode<DecodeBudget.CAP
            ?reference.decode:16;
        switch(i){
            case 0:return new FinishProbe("reference",prompt,DecodeBudget.CAP,1);
            case 1:return new FinishProbe("cap_one",prompt,1,1);
            case 2:return new FinishProbe("cap_before",prompt,edge-1,1);
            case 3:return new FinishProbe("cap_at",prompt,edge,1);
            case 4:return new FinishProbe("cancel_first",prompt,DecodeBudget.CAP,1);
            case 5:
                // Bounded stress target only. The runtime may reject it, or it may still fit.
                int copies=reference!=null&&reference.context>0&&reference.prefill>0?
                    (int)Math.min(32,2L+reference.context/reference.prefill):2;
                return new FinishProbe("context_pressure",prompt,DecodeBudget.CAP,
                    Math.min(copies,Math.max(1,65536/prompt.length())));
            default:throw new IllegalArgumentException();
        }
    }
}
