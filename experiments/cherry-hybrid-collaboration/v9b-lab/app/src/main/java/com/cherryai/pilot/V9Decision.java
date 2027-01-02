package com.cherryai.pilot;

import java.io.*;
import java.security.*;
import java.util.*;

/** Isolated lab decoder. Never grants permission or invokes app operations. */
public final class V9Decision {
    public static final long MODEL_BYTES = 293306368L;
    public static final String MODEL_SHA256 = "135dcebfa80bc63b5e8b8ca898b3f2549acfc6f8ad9caa1ad56885658af9ac11";
    private static final String EOT = "<end_of_turn>";
    private static final Map<String, Map<String,String>> forms = new HashMap<>();
    private static void add(String key,String value,String qualifier,String detail) {
        boolean stop = key.equals("no_call");
        Map<String,String> payload = new LinkedHashMap<>();
        payload.put(key,value);
        String args = (stop ? "reason" : key) + ":<escape>" + value + "<escape>";
        if (qualifier != null) {
            payload.put(qualifier,detail);
            args += "," + qualifier + ":<escape>" + detail + "<escape>";
        }
        String wire = "<start_function_call>call:" + (stop ? "no_call" : "choose")
            + "{" + args + "}<end_function_call>";
        forms.put(wire, Collections.unmodifiableMap(payload));
    }
    static {
        for (String action : Arrays.asList("identity","profile","preview"))
            for (String role : Arrays.asList("agent","customer")) add("action",action,"role",role);
        for (String scope : Arrays.asList("agents","customers","both")) add("action","count","scope",scope);
        for (String why : Arrays.asList("return_to_cloud","cancelled","unsupported_action"))
            add("no_call",why,null,null);
        for (String field : Arrays.asList("task","role","name","agentId","rate","commissionBasisPoints","date","session"))
            add("no_call","clarify","field",field);
    }
    public static Map<String,String> parse(String raw,String finish) {
        return "stop".equals(finish) ? shape(raw) : null;
    }
    static Map<String,String> shape(String raw) {
        if (raw == null || raw.length()>512) return null;
        String key = raw.endsWith(EOT) ? raw.substring(0,raw.length()-EOT.length()) : raw;
        return forms.get(key);
    }
    /** Caller owns stream. No model loading, no network. */
    public static boolean matchesExport(InputStream in) throws IOException {
        return matches(in, MODEL_BYTES, MODEL_SHA256);
    }
    static boolean matches(InputStream in,long size,String expected) throws IOException {
        MessageDigest hash;
        try { hash=MessageDigest.getInstance("SHA-256"); }
        catch(NoSuchAlgorithmException e) {throw new AssertionError(e);}
        byte[] buf=new byte[65536];
        long read=0;
        for(int n;(n=in.read(buf))!=-1;) {
            read+=n;
            if(read>size) return false;
            hash.update(buf,0,n);
        }
        StringBuilder hex=new StringBuilder();
        for(byte b:hash.digest()) hex.append(Integer.toHexString((b&255)+256).substring(1));
        return read==size && hex.toString().equals(expected);
    }
    private V9Decision(){}
}
