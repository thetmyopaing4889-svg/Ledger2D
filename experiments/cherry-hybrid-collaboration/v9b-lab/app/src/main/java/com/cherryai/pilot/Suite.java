package com.cherryai.pilot;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.nio.file.*;

public final class Suite {
    static final String PIN="1a085f3e9dcf57aedf015abdb8d543ba2c4cd45f03c06c69aa82ece80742fd5d";
    static final int COUNT=40;
    public final String modelHash=V9Decision.MODEL_SHA256;
    public final String fileHash;
    public final long bytes=V9Decision.MODEL_BYTES;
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
    public Suite(byte[] data)throws IOException {
        fileHash=hash(data);
        require(PIN.equals(fileHash));
        prompts=decode(data);
    }
    static List<String> decode(byte[] data)throws IOException {
        BufferedReader in=new BufferedReader(new InputStreamReader(new ByteArrayInputStream(data),StandardCharsets.US_ASCII));
        require(("CherryV9a\t"+COUNT).equals(in.readLine()));
        ArrayList<String> all=new ArrayList<>();
        for(int i=1;i<=COUNT;i++){
            String line=in.readLine();
            require(line!=null && line.startsWith(String.format(Locale.ROOT,"F%03d\t",i)) && line.length()<12000);
            byte[] b;
            try{b=Base64.getDecoder().decode(line.substring(5));}
            catch(IllegalArgumentException ex){throw new IOException("Invalid encoding");}
            String prompt=new String(b,StandardCharsets.UTF_8);
            require(b.length<8192 && prompt.indexOf(0)<0 && Arrays.equals(b,prompt.getBytes(StandardCharsets.UTF_8)));
            new LabProtocol(prompt);
            require(!all.contains(prompt));
            all.add(prompt);
        }
        require(in.readLine()==null);
        return Collections.unmodifiableList(all);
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
