package com.cherryai.pilot;

import com.google.ai.edge.litertlm.ResponseCallback;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Streaming transport status and V9 frame status are independent of native EOS. */
final class DecodeStream implements ResponseCallback {
    private final CountDownLatch complete = new CountDownLatch(1);
    private final StringBuilder text = new StringBuilder();
    private String event;
    private boolean overflow;
    private boolean protocolError;

    private final Runnable cancelFirst;
    private boolean requested;
    DecodeStream(){this(null);}
    DecodeStream(Runnable cancelFirst){this.cancelFirst=cancelFirst;}
    synchronized boolean cancelRequested(){return requested;}
    @Override public void onNext(String part) {
        boolean request;
        synchronized(this){
            append(part);
            request=cancelFirst!=null && !requested && event==null && text.length()>0;
            if(request)requested=true;
        }
        // The runtime may deliver a terminal callback during cancelProcess.
        if(request)try{cancelFirst.run();}catch(RuntimeException failure){end("protocol_error");}
    }
    private void append(String part) {
        if (event != null) { protocolError = true; return; }
        if (part == null || part.length() > 512 - text.length()) overflow = true;
        if (!overflow) text.append(part);
    }
    @Override public void onDone() { end("done"); }
    @Override public void onError(Throwable error) {
        end(error instanceof CancellationException ? "cancelled" : "error");
    }
    private synchronized void end(String state) {
        if (event != null) { protocolError = true; return; }
        event = state;
        complete.countDown();
    }
    void await(long millis) throws InterruptedException {
        if (!complete.await(millis,TimeUnit.MILLISECONDS)) end("timeout");
    }
    static final class Outcome {
        final String transport, frame, raw;
        Outcome(String transport,String frame,String raw){
            this.transport=transport;this.frame=frame;this.raw=raw;
        }
        boolean completeFrame() { return "done".equals(transport) && "complete".equals(frame); }
    }
    // Call after session close. An exact frame can advance a synthetic fixture
    // only. Neither a callback nor a wire delimiter asserts a stop reason.
    synchronized Outcome outcome(boolean cancelled,boolean timedOut) {
        String terminal=timedOut?"timeout":cancelled?"cancelled":protocolError?"protocol_error":
            event==null?"missing":event;
        if (requested || !"done".equals(terminal)) return new Outcome(terminal,"discarded","");
        if (overflow) return new Outcome(terminal,"overflow","");
        String raw=text.toString();
        String frame=V9Decision.shape(raw)!=null?"complete":raw.isEmpty()?"empty":
            raw.startsWith("<start_function_call>")&&!raw.contains("<end_function_call>")?
            "incomplete":"invalid";
        return new Outcome(terminal,frame,raw);
    }
}
