package com.myanmar.cherrydirectcapture;
import org.junit.Test;
import static org.junit.Assert.*;
public class SmartSetupPolicyTest {
    @Test public void basicCode(){SetupRequest r=SetupRequest.parse("012345");assertNotNull(r);assertEquals("012345",r.code);assertEquals(0,r.pairPort);}
    @Test public void manualPorts(){SetupRequest r=SetupRequest.parse("012345 37123 44321");assertNotNull(r);assertEquals(37123,r.pairPort);assertEquals(44321,r.connectPort);}
    @Test public void invalidInput(){for(String s:new String[]{"12345","123456 123","123456 0 234","123456 65536 234","123456 123 123","123456 123 4;id","123456 1.2.3.4 123"})assertNull(s,SetupRequest.parse(s));}
    @Test public void classifyDenial(){assertEquals("GRANT_DENIED",SetupProgress.classify("java.lang.SecurityException: GRANT_RUNTIME_PERMISSIONS\nCHERRY_EXIT:1\n"));}
    @Test public void classifyManifest(){assertEquals("MANIFEST_ERROR",SetupProgress.classify("has not requested permission\nCHERRY_EXIT:1\n"));}
    @Test public void classifyPackage(){assertEquals("PACKAGE_ERROR",SetupProgress.classify("Unknown package: foo\nCHERRY_EXIT:1\n"));}
    @Test public void shellExitNotPermission(){assertEquals("VERIFY_FAILED",SetupProgress.classify("CHERRY_EXIT:0\n"));assertEquals("GRANT_FAILED",SetupProgress.classify("CHERRY_EXIT:1\n"));}
    @Test public void emptyStream(){assertEquals("STREAM_FAILED",SetupProgress.classify(""));assertFalse(SetupProgress.hasExit("CHERRY_EXIT:"));}
}
