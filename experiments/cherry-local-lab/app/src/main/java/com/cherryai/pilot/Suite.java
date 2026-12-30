package com.cherryai.pilot;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.nio.file.*;

public final class Suite {
    static final String FIXTURE_SHA="1e2a04ad9f599568f67dacb3f44c78ad4c7a3724e558cbe40a7ef5e842187bd4";
    public final String fixtures;
    public final String variant,modelHash,fileHash;
    public final long bytes;
    public final List<String> prompts;
    static void require(boolean ok) throws IOException {if(!ok)throw new IOException("Invalid suite or file identity");}
    static MessageDigest sha() {
        try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    static String hex(byte[] b) {
        StringBuilder out=new StringBuilder();
        for(byte v:b)out.append(Integer.toHexString((v&255)+256).substring(1));
        return out.toString();
    }
    static String hash(byte[] b){return hex(sha().digest(b));}
    public static byte[] read(InputStream src) throws IOException {
        try(InputStream in=src;ByteArrayOutputStream b=new ByteArrayOutputStream()) {
            byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1){require(b.size()+n<=2000000);b.write(buf,0,n);}
            return b.toByteArray();
        }
    }
    public Suite(byte[] suite,String trustedHash) throws IOException {
        fileHash=hash(suite);require(fileHash.equalsIgnoreCase(trustedHash.trim()));
        BufferedReader r=new BufferedReader(new InputStreamReader(new ByteArrayInputStream(suite),StandardCharsets.US_ASCII));
        String header=r.readLine();require(header!=null);
        String[] parts=header.split("\t",-1);
        require(parts.length==5 && parts[0].equals("Cherry55b") && parts[2].equals(FIXTURE_SHA));
        variant=parts[1];require(variant.equals("A")||variant.equals("B"));
        modelHash=parts[3];require(modelHash.length()==64);
        for(char c:modelHash.toCharArray())require("0123456789abcdef".indexOf(c)>=0);
        ArrayList<String> list=new ArrayList<>();
        try {
            String encoded=r.readLine();require(encoded!=null && encoded.length()<=32768);
            byte[] input=Base64.getDecoder().decode(encoded);
            require(hash(input).equals(FIXTURE_SHA));
            fixtures=new String(input,StandardCharsets.UTF_8);
            bytes=Long.parseLong(parts[4]);require(bytes>0 && bytes<=Integer.MAX_VALUE);
            for(int i=1;i<=36;i++) {
                String line=r.readLine();require(line!=null && line.startsWith(String.format(Locale.ROOT,"F%03d\t",i)));
                byte[] data=Base64.getDecoder().decode(line.substring(5));
                require(data.length>0 && data.length<=32768);
                String text=new String(data,StandardCharsets.UTF_8);
                require(text.indexOf(0)<0 && Arrays.equals(data,text.getBytes(StandardCharsets.UTF_8)));
                list.add(text);
            }
            require(r.readLine()==null);
        } catch(IllegalArgumentException e){throw new IOException("Invalid suite encoding");}
        prompts=Collections.unmodifiableList(list);
    }
    public void verify(InputStream src,OutputStream out,BooleanSupplier stop) throws IOException {
        byte[] block=new byte[262144];MessageDigest h=sha();long size=0;int n;
        while((n=src.read(block))!=-1) {
            if(stop.getAsBoolean())throw new InterruptedIOException();
            size+=n;require(size<=bytes);h.update(block,0,n);
            if(out!=null)out.write(block,0,n);
        }
        require(size==bytes && hex(h.digest()).equals(modelHash));
    }
    public void install(InputStream src,File target,BooleanSupplier stop)throws IOException {
        File tmp=File.createTempFile("model",".partial",target.getParentFile());
        try {
            try(FileOutputStream out=new FileOutputStream(tmp)){verify(src,out,stop);out.getFD().sync();}
            if(stop.getAsBoolean())throw new InterruptedIOException();
            Files.move(tmp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally {tmp.delete();}
    }
}
