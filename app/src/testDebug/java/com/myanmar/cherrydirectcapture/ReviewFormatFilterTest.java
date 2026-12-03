package com.myanmar.cherrydirectcapture;

import org.junit.Test;
import static org.junit.Assert.*;

public class ReviewFormatFilterTest {
    private static final String[] FORMAT={"2026-12-01","Date 2026-12-01","၂၀၂၄-၀၂-၂၉","3:10 PM","အချိန်: ၃:၁၀ PM"};
    private static final String[] BLACKLIST={"Phone: +1 202 555 0100","Account number: 0000000000","OTP: ၁၂၃၄၅၆","ဖုန်းနံပါတ်: ၀၉၀၀၀၀၀၀၀၀"};
    private static final String[] KEEP={"42","12/34/56","123456789012","2026-02-29","12:30","Phone: 1234","OTP: 123456\nSample 42","2026-12-01 Sample 42","Sample ၄၂","Phone: +1 202 555 0100 extra"};
    @Test public void conservativeWholeMessageClassification(){
        for(String s:FORMAT)assertEquals(s,ReviewFormatFilter.Reason.FORMAT,ReviewFormatFilter.classify(s));
        for(String s:BLACKLIST)assertEquals(s,ReviewFormatFilter.Reason.BLACKLIST,ReviewFormatFilter.classify(s));
        for(String s:KEEP)assertEquals(s,ReviewFormatFilter.Reason.KEEP,ReviewFormatFilter.classify(s));
        assertEquals(ReviewFormatFilter.Reason.KEEP,ReviewFormatFilter.classify(null));
    }
    @Test public void privacyDefaultsRecognizePossibleIdentifiersWithoutClaimingBankIdentity(){
        assertEquals(ReviewFormatFilter.Reason.POSSIBLE_SENSITIVE_ID,ReviewFormatFilter.classify("0000000000000000"));
        assertEquals(ReviewFormatFilter.Reason.POSSIBLE_SENSITIVE_ID,ReviewFormatFilter.classify("၀၀၀၀၀၀၀၀၀၀၀၀၀၀၀၀၀"));
        assertEquals(ReviewFormatFilter.Reason.KEEP,ReviewFormatFilter.classify("000000000000000"));
        assertEquals(ReviewFormatFilter.Reason.BLACKLIST,ReviewFormatFilter.classify("Transaction ID: TEST-000001"));
        assertEquals(ReviewFormatFilter.Reason.BLACKLIST,ReviewFormatFilter.classify("Amount: 25\nFee: 0\nReference ID: TEST-000001"));
        assertEquals(ReviewFormatFilter.Reason.KEEP,ReviewFormatFilter.classify("Amount: 25\nReference ID: TEST-000001"));
        assertEquals(ReviewFormatFilter.Reason.KEEP,ReviewFormatFilter.classify("Amount: 25\nFee: 0\nReference ID: TEST-000001\nOrdinary note"));
        assertEquals(ReviewFormatFilter.Reason.KEEP,ReviewFormatFilter.classify("Example reference 0000000000000000"));
    }
    @Test public void hostBenchmarkReportsTimingWithoutFlakyDeviceThreshold(){
        String[][] groups={FORMAT,BLACKLIST,KEEP};
        int checksum=0;
        long[] times=new long[15];
        for(int j=-5;j<15;j++){
            long start=System.nanoTime();
            for(int i=0;i<1000;i++){
                String[] group=groups[i%3];
                checksum+=ReviewFormatFilter.classify(group[i%group.length]).ordinal();
            }
            if(j>=0)times[j]=System.nanoTime()-start;
        }
        java.util.Arrays.sort(times);
        assertEquals(20000,checksum);
        System.out.printf("Review filter host benchmark: 1000 synthetic messages median %.3f ms max %.3f ms%n",times[7]/1e6,times[14]/1e6);
    }
}
