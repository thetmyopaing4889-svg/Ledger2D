package com.myanmar.cherrydirectcapture;
import org.junit.Test;
import static org.junit.Assert.*;
public class SourceExpansionPolicyTest {
 @Test public void fixedCatalogAndExplicitGate(){
  for(CaptureApps.App app:CaptureApps.ALL){
   assertTrue(CapturePolicy.target(app.pkg));
   assertTrue(CapturePolicy.allowExplicit(true,false,false,false,app.pkg));
   assertFalse(CapturePolicy.allowExplicit(false,false,false,false,app.pkg));
   assertFalse(CapturePolicy.allowExplicit(true,true,false,false,app.pkg));
   assertFalse(CapturePolicy.allowExplicit(true,false,true,false,app.pkg));
  }
  assertFalse(CapturePolicy.target("com.android.settings"));
  assertFalse(CapturePolicy.target("com.example.other"));
  assertTrue(CaptureApps.observed("com.viber.voip"));
  assertFalse(CaptureApps.observed("com.facebook.orca"));
 }
}
