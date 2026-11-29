package com.myanmar.cherrydirectcapture;
/** Input is an ephemeral six-digit code, optionally followed by two local port numbers. */
final class SetupRequest {
    final String code; final int pairPort,connectPort;
    private SetupRequest(String c,int p,int n){code=c;pairPort=p;connectPort=n;}
    static SetupRequest parse(String raw){
        if(raw==null||raw.length()>40)return null;
        String[] fields=raw.trim().split("\\s+");
        if((fields.length!=1&&fields.length!=3)||!fields[0].matches("[0-9]{6}"))return null;
        if(fields.length==1)return new SetupRequest(fields[0],0,0);
        try{
            if(!fields[1].matches("[0-9]{1,5}")||!fields[2].matches("[0-9]{1,5}"))return null;
            int p=Integer.parseInt(fields[1]),n=Integer.parseInt(fields[2]);
            return p>0&&p<=65535&&n>0&&n<=65535&&p!=n?new SetupRequest(fields[0],p,n):null;
        }catch(NumberFormatException e){return null;}
    }
}
