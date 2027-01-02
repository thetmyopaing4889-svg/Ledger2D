package com.cherryai.pilot;

import com.google.ai.edge.litertlm.CherryStopCallback;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CancellationException;

/** Offline V9 lab only. This never authorizes ledger access. */
final class StopReceiver implements CherryStopCallback {
    private final DecodeStream stream;
    StopReceiver() { this(null); }
    StopReceiver(Runnable cancelFirst) { stream=new DecodeStream(cancelFirst); }
    void await(long ms) throws InterruptedException { stream.await(ms); }
    boolean cancelRequested() { return stream.cancelRequested(); }
    DecodeStream.Outcome outcome(boolean cancelled,boolean timeout) {
        return stream.outcome(cancelled,timeout);
    }
    private int[] evidence;
    private boolean sealed;
    @Override public void onNext(String text) { stream.onNext(text); }
    @Override public synchronized void onDone() { stream.onDone(); }
    @Override public synchronized void onError(Throwable error) { stream.onError(error); }
    @Override public synchronized void onCherryStopV2(int[] packet) {
        evidence = packet!=null && packet.length<=580 ? packet.clone() : null;
        stream.onDone();
    }
    // Direct JVM harness stands in for Kotlin Session.StreamCallback.
    public void onError(int status, String message) {
        onError(status == 1 ? new CancellationException(message) : new IllegalStateException(message));
    }

    // Only registered sequences, with a match flag for each. Never include decoded text.
    synchronized int[] diagnosticPacket() { return evidence==null?new int[0]:evidence.clone(); }

    // V9, file format 1.9.0. The owner verified three explicit singleton entries.
    // The fourteen strings may tokenize differently or collapse to duplicates.
    static int candidateId(int[] a) {
        if(a==null||a.length<11||a.length>580||a[0]!=2||a[1]<3||a[1]>17)return -1;
        Set<String> seen=new HashSet<>();
        int pos=2, matches=0, found=-1, mask=0;
        for(int n=0;n<a[1];n++) {
            if(pos+2>a.length)return -1;
            int hit=a[pos++],len=a[pos++];
            if((hit!=0&&hit!=1)||len<1||len>32||pos+len>a.length)return -1;
            for(int j=pos;j<pos+len;j++)if(a[j]<0)return -1;
            if(!seen.add(Arrays.toString(Arrays.copyOfRange(a,pos,pos+len))))return -1;
            int bit=len!=1?0:a[pos]==1?1:a[pos]==106?2:a[pos]==50?4:0;
            mask|=bit;
            if(hit==1){
                matches++;
                if(bit!=0)found=a[pos];
            }
            pos+=len;
        }
        return pos==a.length && mask==7 && matches==1?found:-1;
    }

    // Called once after close by the offline activity. Record diagnostic data
    // separately so a complete-looking frame cannot advance a dependency.
    synchronized DecodeStream.Outcome finishLab(boolean pinnedV9, DecodeBudget budget,
                                                  boolean cancelled, boolean expired) {
        DecodeStream.Outcome out=stream.outcome(cancelled,expired);
        String qualified=take(pinnedV9,budget,cancelled,expired);
        if(qualified!=null || !"done".equals(out.transport))return out;
        return new DecodeStream.Outcome(out.transport,"unconfirmed","");
    }

    // The caller verifies the private export independently before the session.
    synchronized String take(boolean pinnedV9, DecodeBudget budget, boolean cancelled, boolean expired) {
        if(sealed)return null;
        sealed=true;
        DecodeStream.Outcome out=stream.outcome(cancelled,expired);
        if(!pinnedV9||candidateId(evidence)<0||budget==null||
           !"below_limits".equals(budget.status)||!out.completeFrame())return null;
        return out.raw;
    }
}
