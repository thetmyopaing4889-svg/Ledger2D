package com.cherryai.pilot;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.io.*;
import java.util.*;
public class LabChecks {
    interface Job {void run()throws Exception;}
    static void reject(Job task)throws Exception{
        try {task.run();throw new AssertionError("Accepted invalid input");} catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        StringBuilder b=new StringBuilder("CherryV9a\t40\n");
        for(int i=1;i<=40;i++){
            String text=LabProtocol.HEAD+"test"+LabProtocol.BREAK+"fixture"+i+LabProtocol.TAIL;
            b.append(String.format(Locale.ROOT,"F%03d\t",i)).append(Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8))).append('\n');
        }
        byte[] mock=b.toString().getBytes(StandardCharsets.US_ASCII);
        Suite.require(Suite.decode(mock).size()==40);
        reject(()->new Suite(mock));
        reject(()->Suite.decode(Arrays.copyOf(mock,mock.length-20)));
        reject(()->Suite.decode((b+"extra\n").getBytes(StandardCharsets.US_ASCII)));
        reject(()->Suite.decode(b.toString().replace("F012","F011").getBytes(StandardCharsets.US_ASCII)));
        reject(()->Suite.decode(b.toString().replace("V9a","55b").getBytes(StandardCharsets.US_ASCII)));
        reject(()->Suite.read(new ByteArrayInputStream(new byte[2000001])));
        Suite.require(!V9Decision.matchesExport(new ByteArrayInputStream(mock)));
        Suite.require(V9Decision.shape("bad")==null && V9Decision.parse("bad","stop")==null);
        if(args.length>0){
            Suite suite=new Suite(Files.readAllBytes(Paths.get(args[0])));
            Suite.require(suite.prompts.size()==40);
            reject(()->new Suite(Files.readAllBytes(Paths.get(args[1]))));
            byte[] changed=Files.readAllBytes(Paths.get(args[0]));changed[500]^=1;
            reject(()->new Suite(changed));
            Path dir=Files.createTempDirectory("lab-verification");
            Path saved=Files.write(dir.resolve("old"),new byte[]{9});
            reject(()->suite.install(new ByteArrayInputStream(mock),saved.toFile(),()->false));
            reject(()->suite.install(new ByteArrayInputStream(mock),saved.toFile(),()->true));
            Suite.require(Arrays.equals(Files.readAllBytes(saved),new byte[]{9}));
            Files.delete(saved);Files.delete(dir);
            System.out.println("PASS private 40 prompts, old suite rejected, changed byte rejected, bad and cancelled imports preserve old file");
        }
        System.out.println("PASS header, row IDs, truncation, extra rows, pin, size, bad model and malformed frame");
    }
}
