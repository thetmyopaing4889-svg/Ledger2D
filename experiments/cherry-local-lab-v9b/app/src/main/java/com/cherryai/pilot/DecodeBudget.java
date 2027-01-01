package com.cherryai.pilot;

/** Counters describe one fresh Session. They can flag possible truncation,
 * but they never establish an EOS or permission to use a proposal. */
final class DecodeBudget {
    static final int CAP = 128;
    final int prefill, decode, context;
    final String status;
    DecodeBudget(int prefill,int decode,int context) {
        this(prefill,decode,context,CAP);
    }
    DecodeBudget(int prefill,int decode,int context,int cap) {
        if(cap<=0||cap>CAP)throw new IllegalArgumentException();
        this.prefill=prefill;
        this.decode=decode;
        this.context=context;
        // Allow one token of uncertainty in native accounting at either boundary.
        if(prefill<=0 || decode<=0 || context<=0)status="unavailable";
        else if(decode>=cap-1)status="output_boundary";
        else if((long)prefill+decode>=context-1L)status="context_boundary";
        else status="below_limits";
    }
}
