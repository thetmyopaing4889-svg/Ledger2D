package com.myanmar.cherrydirectcapture;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conservative general-purpose review defaults; never edits or deletes a message. */
final class ReviewFormatFilter {
    enum Reason { KEEP, FORMAT, BLACKLIST, POSSIBLE_SENSITIVE_ID }
    private static final int FLAGS=Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE;
    private static final Pattern DATE=Pattern.compile("(?:(?:date|ရက်စွဲ)[ \\t]*:?[ \\t]+)?([12][0-9]{3})-([0-9]{2})-([0-9]{2})",FLAGS);
    private static final Pattern CLOCK=Pattern.compile("(?:(?:time|အချိန်)[ \\t]*:?[ \\t]+)?(?:0?[1-9]|1[0-2]):[0-5][0-9][ \\t]*(?:am|pm)",FLAGS);
    private static final Pattern PHONE=Pattern.compile("(?:phone(?: number)?|mobile(?: number)?|tel|contact number|ဖုန်း(?:နံပါတ်)?)[ \\t]*[:：][ \\t]*\\+?[0-9][0-9 ()-]{5,26}[0-9]",FLAGS);
    private static final Pattern ACCOUNT=Pattern.compile("(?:account number|bank account(?: number)?|အကောင့်နံပါတ်|ဘဏ်အကောင့်နံပါတ်)[ \\t]*[:：][ \\t]*[0-9]{6,30}",FLAGS);
    private static final Pattern OTP=Pattern.compile("(?:otp|verification code|အတည်ပြုကုဒ်)[ \\t]*[:：][ \\t]*[0-9]{4,8}",FLAGS);
    // Whole-field matches only. These are privacy review defaults, not bank identification.
    private static final Pattern REFERENCE=Pattern.compile("(?:transaction id|transaction number|reference id|reference number|end to end id|end-to-end id)[ \\t]*[:：][ \\t]*([A-Z0-9][A-Z0-9-]{5,63})",FLAGS);
    private static final Pattern RECEIPT_FIELD=Pattern.compile("(amount|fee|transaction id|transaction number|reference id|reference number|end to end id|end-to-end id|date & time|date and time|account number|bank account number)[ \\t]*[:：][ \\t]*([^\\r\\n]+)",FLAGS);
    static Reason classify(String body){
        if(body==null)return Reason.KEEP;
        String value=normalize(body.trim());
        if(value.length()>=16&&digitsOnly(value))return Reason.POSSIBLE_SENSITIVE_ID;
        if(isReceipt(value))return Reason.BLACKLIST;
        if(body.length()>128||body.indexOf('\n')>=0||body.indexOf('\r')>=0)return Reason.KEEP;
        if(CLOCK.matcher(value).matches())return Reason.FORMAT;
        Matcher date=DATE.matcher(value);
        if(date.matches()&&validDate(Integer.parseInt(date.group(1)),Integer.parseInt(date.group(2)),Integer.parseInt(date.group(3))))return Reason.FORMAT;
        if(ACCOUNT.matcher(value).matches()||OTP.matcher(value).matches())return Reason.BLACKLIST;
        Matcher reference=REFERENCE.matcher(value);
        if(reference.matches()&&hasAsciiDigit(reference.group(1)))return Reason.BLACKLIST;
        if(PHONE.matcher(value).matches()){
            int digits=0;
            for(int i=0;i<value.length();i++)if(value.charAt(i)>='0'&&value.charAt(i)<='9')digits++;
            if(digits>=7&&digits<=15)return Reason.BLACKLIST;
        }
        return Reason.KEEP;
    }
    private static boolean digitsOnly(String value){
        for(int i=0;i<value.length();i++)if(value.charAt(i)<'0'||value.charAt(i)>'9')return false;
        return !value.isEmpty();
    }
    private static boolean hasAsciiDigit(String value){
        for(int i=0;i<value.length();i++)if(value.charAt(i)>='0'&&value.charAt(i)<='9')return true;
        return false;
    }
    private static boolean isReceipt(String value){
        if(value.length()>2048||value.indexOf('\n')<0)return false;
        boolean amount=false,reference=false,other=false;
        for(String line:value.split("\\r?\\n")){
            if(line.trim().isEmpty())continue;
            Matcher field=RECEIPT_FIELD.matcher(line.trim());
            if(!field.matches()||!hasAsciiDigit(field.group(2)))return false;
            String name=field.group(1).toLowerCase(java.util.Locale.ROOT);
            if(name.equals("amount"))amount=true;
            else if(name.contains("id")||name.contains("number"))reference=true;
            else other=true;
        }
        // Require an amount, an identifier, and another independent field.
        return amount&&reference&&other;
    }
    private static String normalize(String value){
        StringBuilder out=null;
        for(int i=0;i<value.length();i++){
            char c=value.charAt(i);
            if(c>='\u1040'&&c<='\u1049'){
                if(out==null)out=new StringBuilder(value);
                out.setCharAt(i,(char)('0'+c-'\u1040'));
            }
        }
        return out==null?value:out.toString();
    }
    private static boolean validDate(int y,int m,int d){
        if(m<1||m>12||d<1)return false;
        int max=m==2?(y%4==0&&(y%100!=0||y%400==0)?29:28):((m==4||m==6||m==9||m==11)?30:31);
        return d<=max;
    }
    private ReviewFormatFilter(){}
}
