package com.myanmar.cherrydirectcapture;
import com.myanmar.ledger2d.feature.main.DirectEntryTextPolicy;
/** Shared policy keeps Messenger and Viber text-only decisions consistent. */
final class MessengerContentPolicy {
    static boolean exclude(String sender,String body){
        return DirectEntryTextPolicy.exclude(sender,body);
    }
    private MessengerContentPolicy(){}
}
