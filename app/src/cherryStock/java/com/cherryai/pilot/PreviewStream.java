package com.cherryai.pilot;

/** A stock callback cannot distinguish native stop from a capped generation. */
final class PreviewStream {
    final DecodeStream receiver=new DecodeStream();
    String stop(DecodeBudget budget,boolean cancelled,boolean timeout) {
        return "stock / unverified";
    }
}
