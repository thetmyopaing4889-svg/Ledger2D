package com.myanmar.cherrydirectcapture;
import org.junit.Test;
import static org.junit.Assert.*;
public class MessengerDiagnosticsTest{
    @Test public void reportIncludesMarkerMetadataButNotPrivateStrings(){
        MessengerDiagnostics d=new MessengerDiagnostics();
        d.observe("Private name"+MessengerStructure.HEADER,"",false,"0/1","com.facebook.orca:id/title","android.widget.TextView",0,10,100,50);
        d.observe("","Sender secret, CHERRY_TEST_A"+MessengerStructure.TAIL,false,"0/2","com.facebook.orca:id/body","android.view.View",0,100,100,150);
        d.observe("","unrelated private content",false,"0/3","unsafe private identifier","private class",0,200,100,240);
        d.observe("","",true,"0/4",null,"android.widget.EditText",0,700,100,750);
        String report=d.report("scoped candidates",1,500,800);
        assertTrue(report.contains("header=1 composer=1 wrapper=1 markerNodes=1"));
        assertTrue(report.contains("AD"));assertTrue(report.contains("com.facebook.orca:id/body"));
        assertFalse(report.contains("Private name"));assertFalse(report.contains("Sender secret"));
        assertFalse(report.contains("unrelated private content"));assertFalse(report.contains("CHERRY_TEST_A"));
        assertFalse(report.contains("unsafe private identifier"));assertFalse(report.contains("private class"));
    }
    @Test public void unknownReasonAndMalformedMetadataAreNotCopied(){
        MessengerDiagnostics d=new MessengerDiagnostics();
        d.observe("CHERRY_TEST_B","",false,"private path","private id","private class",0,1,3,4);
        String report=d.report("private failure details",0,10,20);
        assertTrue(report.contains("BT"));assertTrue(report.contains("result=unknown"));
        assertFalse(report.contains("private"));
    }
}
