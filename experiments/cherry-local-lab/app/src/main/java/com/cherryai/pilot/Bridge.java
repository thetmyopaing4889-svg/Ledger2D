package com.cherryai.pilot;

import java.util.*;
import java.time.LocalDate;
import java.math.BigDecimal;

/** One shadow step. No dispatch API, storage, authority or natural-language intent rules. */
public final class Bridge {
    private Bridge() {}
    public static final class Goal {
        final String instruction;
        final Map<String,Object> slots;
        public Goal(String text, Map<String,Object> slots) {
            check(text != null && !text.trim().isEmpty() && text.length() <= 1024);
            for (String key : slots.keySet()) {
                check(in(key,"agent","customer","agentId","customerId","rate","commissionBasisPoints","session","date","quotedText"));
                Object v=slots.get(key);
                check(key.equals("commissionBasisPoints") ? v instanceof Integer : v instanceof String);
            }
            instruction=text;
            this.slots=Collections.unmodifiableMap(new HashMap<>(slots));
        }
    }
    public static final class Result {
        public final String status;
        public final Map<String,Object> prediction;
        Result(String s, Map<String,Object> p) {status=s;prediction=p;}
    }
    // These are terminal decisions. The owner of the turn can consume a single fallback.
    public static final class Turn {
        private boolean used, uncertain, cancelled, inFlight;
        public synchronized void cancel() { cancelled=true; }
        synchronized String terminal() {
            if(uncertain)return "CHECK_RECEIPT";
            return cancelled||used?"STOP":null;
        }
        synchronized String enter() {
            String end=terminal();
            if(end!=null)return end;
            if(inFlight)return "BUSY";
            inFlight=true;
            return null;
        }
        synchronized void leave(){inFlight=false;}
        public synchronized void operationStarted() { uncertain=true; }
        public synchronized String fallback() {
            if(uncertain)return "CHECK_RECEIPT";
            if(used||cancelled)return "STOP";
            used=true;
            return "CLOUD_ONCE";
        }
    }
    private static void check(boolean b) {if(!b) throw new IllegalArgumentException();}
    private static boolean in(Object v,String... values) {return Arrays.asList(values).contains(v);}
    private static void keys(Map<String,Object> m,String... names) {
        check(m.size()==names.length && m.keySet().containsAll(Arrays.asList(names)));
    }
    private static String ident(String s) {
        check(s.length()>0 && s.length()<=64);
        for(int i=0;i<s.length();i++) {
            char c=s.charAt(i);
            check((c>='a'&&c<='z')||(c>='A'&&c<='Z')||(i>0&&(c=='_'||(c>='0'&&c<='9'))));
        }
        return s;
    }
    private static String digits(Object value) {
        check(value instanceof String);
        String v=(String)value;
        check(v.length()>0 && v.length()<=19 && (v.length()==1 || v.charAt(0)!='0'));
        for(int j=0;j<v.length();j++)check(v.charAt(j)>='0' && v.charAt(j)<='9');
        return v;
    }
    private static String id(Object value) {
        String v=digits(value);
        check(Long.parseLong(v)>0);return v;
    }
    // Only normalize a numeric rate slot. Never rewrite a personal name or a message.
    private static String rateSlot(String value) {
        StringBuilder out=new StringBuilder();
        for(char ch:value.toCharArray())out.append(ch>='၀' && ch<='၉' ? (char)('0'+ch-'၀') : ch);
        return out.toString();
    }
    private static String literal(String v) {
        check(!v.trim().isEmpty() && v.length()<=512);
        for(int j=0;j<v.length();j++)check(v.charAt(j)!='<' && v.charAt(j)!='>' && !Character.isISOControl(v.charAt(j)));
        return v;
    }
    private static String parse(String raw,Map<String,Object> args) {
        check(raw!=null && raw.length()<=8192);
        String start="<start_function_call>call:", end="}<end_function_call>", esc="<escape>";
        String x=raw.trim();
        for(String suffix:new String[]{"<eos>","<end_of_turn>"})
            if(x.endsWith(suffix))x=x.substring(0,x.length()-suffix.length());
        check(x.startsWith(start)&&x.endsWith(end));
        x=x.substring(start.length(),x.length()-end.length());
        int k=x.indexOf('{');check(k>0);
        String tool=ident(x.substring(0,k));
        x=x.substring(k+1);
        do {
            k=x.indexOf(':');check(k>0 && args.size()<8);
            String key=ident(x.substring(0,k));check(!args.containsKey(key));
            x=x.substring(k+1);
            if(x.startsWith(esc)) {
                k=x.indexOf(esc,esc.length());check(k>esc.length());
                args.put(key,literal(x.substring(esc.length(),k)));
                x=x.substring(k+esc.length());
            } else {
                check(key.equals("commissionBasisPoints"));
                k=x.indexOf(',');if(k<0)k=x.length();
                check(k<=5);
                args.put(key,Integer.valueOf(digits(x.substring(0,k))));
                x=x.substring(k);
            }
            if(x.isEmpty())break;
            check(x.startsWith(",")&&x.length()>1);x=x.substring(1);
        } while(true);
        return tool;
    }
    public static Result inspect(Goal goal,Map<String,Object> phone,String raw) {
        Map<String,Object> a=new LinkedHashMap<>(), prediction=new LinkedHashMap<>();
        String name;
        try {
            name=parse(raw,a);
            if(name.equals("no_call")) {
                Object reason=a.get("reason");
                check(reason instanceof String);ident((String)reason);
                prediction.put("no_call",reason);
                if("clarify".equals(reason)) {
                    keys(a,"reason","field");prediction.put("field",ident((String)a.get("field")));
                } else keys(a,"reason");
                return new Result("ABSTAIN",prediction);
            }
            Map<String,Object> call=new LinkedHashMap<>();
            call.put("name",name);call.put("arguments",a);prediction.put("call",call);
        } catch(RuntimeException e){return new Result("MALFORMED",Collections.emptyMap());}
        try {return new Result(validate(name,a,goal.slots,phone),prediction);}
        catch(RuntimeException e){return new Result("BLOCK",prediction);}
    }
    private static void parent(Map<String,Object> a,Map<String,Object> s,Map<String,Object> p) {
        String i=id(a.get("agentId"));
        check(i.equals(s.get("agentId")) && i.equals(((Map<?,?>)p.get("verifiedAgent")).get("id")));
    }
    // Validate only the identity evidence actually supplied by the phone.
    // An initial lookup may have no prior record. Names remain exact literals.
    private static void identityEvidence(Map<String,Object> slots, Map<String,Object> phone) {
        for (String role : new String[]{"agent", "customer"}) {
            String field = role.equals("agent") ? "verifiedAgent" : "verifiedCustomer";
            if (!phone.containsKey(field)) continue;
            check(phone.get(field) instanceof Map<?,?>);
            Map<?,?> record = (Map<?,?>)phone.get(field);
            String recordId = id(record.get("id"));
            if (slots.containsKey(role+"Id")) check(recordId.equals(slots.get(role+"Id")));
            if (record.containsKey("name")) {
                check(record.get("name") instanceof String);
                if (slots.containsKey(role)) check(record.get("name").equals(slots.get(role)));
            }
            if (role.equals("customer") && record.containsKey("agentId")) {
                String parentId = id(record.get("agentId"));
                if (slots.containsKey("agentId")) check(parentId.equals(slots.get("agentId")));
            }
        }
    }
    private static String validate(String tool,Map<String,Object> a,Map<String,Object> s,Map<String,Object> p) {
        for(String k:p.keySet())check(in(k,"verifiedAgent","verifiedCustomer","agentExists","agentMatches","customerMatches","nameMatches","pendingTask","pendingName")||(tool.equals("read_directory_identity")&&k.equals("customerExists")&&Boolean.TRUE.equals(p.get(k))));
        check(!s.containsKey("quotedText"));
        if(p.containsKey("agentExists"))check(Boolean.TRUE.equals(p.get("agentExists")));
        for(String k:new String[]{"agentMatches","customerMatches"})
            if(p.containsKey(k))check(Integer.valueOf(1).equals(p.get(k)));
        if(p.containsKey("pendingTask")||p.containsKey("pendingName"))
            check(tool.equals("prepare_directory_profile") && "create_agent".equals(p.get("pendingTask")) && "agent".equals(a.get("kind")));
        if(tool.equals("read_directory_count")) {
            keys(a,"scope");keys(s);check(in(a.get("scope"),"agents","customers","both"));
            return "SHADOW_READ";
        }
        if(tool.equals("read_dashboard_detail")) {
            parent(a,s,p);
            String d=(String)a.get("date");
            check(d.length()==10 && LocalDate.parse(d).toString().equals(d) && d.equals(s.get("date")));
            check(in(a.get("session"),"MORNING","EVENING") && a.get("session").equals(s.get("session")));
            if("CUSTOMER_PROFILE".equals(a.get("view"))) {
                keys(a,"view","agentId","customerId","date","session");
                keys(s,"agentId","customerId","date","session");
                Map<?,?> c=(Map<?,?>)p.get("verifiedCustomer");
                check(id(a.get("customerId")).equals(c.get("id")) && c.get("id").equals(s.get("customerId")) && a.get("agentId").equals(c.get("agentId")));
            } else {
                check("AGENT_PROFILE".equals(a.get("view")));
                keys(a,"view","agentId","date","session");keys(s,"agentId","date","session");
            }
            return "SHADOW_READ";
        }
        String kind=(String)a.get("kind");check(in(kind,"agent","customer"));
        if(tool.equals("read_directory_identity")) {
            identityEvidence(s,p);
            String key=a.containsKey("name")?"name":"id",slot=key.equals("name")?kind:kind+"Id";
            if(key.equals("id"))id(a.get(key));
            check(a.get(key)!=null && a.get(key).equals(s.get(slot)));
            if(a.containsKey("agentId")) {
                check(kind.equals("customer"));keys(a,"kind",key,"agentId");parent(a,s,p);
                keys(s,slot,"agentId");
            } else {
                keys(a,"kind",key);
                if(s.size()!=1){
                    keys(s,slot,"date","session");
                    String day=(String)s.get("date");
                    check(day.length()==10 && LocalDate.parse(day).toString().equals(day));
                    check(in(s.get("session"),"MORNING","EVENING"));
                }
                else keys(s,slot);
            }
            return "SHADOW_READ";
        }
        check(tool.equals("prepare_directory_profile") && "create".equals(a.get("operation")));
        if(p.containsKey("nameMatches"))check(Integer.valueOf(0).equals(p.get("nameMatches")));
        if(kind.equals("agent")) {
            keys(a,"kind","operation","name","rate");
            if(p.containsKey("pendingTask")) {
                keys(s,"rate");check(a.get("name").equals(p.get("pendingName")));
            } else {keys(s,"agent","rate");check(a.get("name").equals(s.get("agent")));}
            String r=(String)a.get("rate");
            check(r.equals(rateSlot((String)s.get("rate"))) && r.length()<=18 && new BigDecimal(r).signum()>0);
            for(char ch:r.toCharArray())check((ch>='0'&&ch<='9')||ch=='.');
        } else {
            keys(a,"kind","operation","name","agentId","commissionBasisPoints");
            keys(s,"agentId","customer","commissionBasisPoints");
            parent(a,s,p);
            check(a.get("name").equals(s.get("customer")));
            int b=(Integer)a.get("commissionBasisPoints");
            check(b>=0 && b<=10000 && Integer.valueOf(b).equals(s.get("commissionBasisPoints")));
        }
        return p.containsKey("nameMatches")?"SHADOW_PREVIEW":"NEEDS_COLLISION_CHECK";
    }
}
