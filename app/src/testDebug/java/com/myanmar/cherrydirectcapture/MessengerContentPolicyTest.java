package com.myanmar.cherrydirectcapture;
import org.junit.Test;
import static org.junit.Assert.*;
public class MessengerContentPolicyTest{
    @Test public void rejectsLinksAndKnownAttachmentLabels(){
        for(String s:new String[]{"https://example.org","www.facebook.com/example","fb.watch/demo","FB.ME/demo","text\nhttps://example.org","Voice message 0:05","Sent a video","Shared a photo","Forward post","Link preview"})
            assertTrue(s,MessengerContentPolicy.exclude("Sender",s));
        assertTrue(MessengerContentPolicy.exclude("Forward post example","sample"));
    }
    @Test public void preservesOrdinaryTextAndNumericPunctuation(){
        for(String s:new String[]{"12/34/56","၁၂/၃၄\nနမူနာ","78.90","1000 + 2000","0:05","Video review tomorrow","I sent a video yesterday","facebook account"})
            assertFalse(s,MessengerContentPolicy.exclude("Sender",s));
    }
}
