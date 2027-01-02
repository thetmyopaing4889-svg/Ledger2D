package com.cherryai.pilot;

import java.util.Arrays;

final class PreviewStream {
    final StopReceiver receiver=new StopReceiver();
    String stop(DecodeBudget budget,boolean cancelled,boolean timeout) {
        DecodeStream.Outcome checked=receiver.finishLab(true,budget,cancelled,timeout);
        if(!"done".equals(checked.transport))return "V2 / discarded";
        int[] packet=receiver.diagnosticPacket();
        return "V2 / "+(checked.completeFrame()?"candidate":"unverified")+
            " / id="+StopReceiver.candidateId(packet)+" / sequences="+Arrays.toString(packet);
    }
}
