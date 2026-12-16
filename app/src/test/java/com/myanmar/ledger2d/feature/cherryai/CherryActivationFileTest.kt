package com.myanmar.ledger2d.feature.cherryai

import java.io.ByteArrayInputStream
import org.junit.Assert.*
import org.junit.Test

class CherryActivationFileTest {
    private val grant="a".repeat(64)
    @Test fun acceptsOnlyVersionedPrivateInvitation() {
        assertEquals(grant,CherryActivationFile.parse("CHERRY_ACTIVATION_V1\n$grant\n".toByteArray()))
        assertEquals(grant,CherryActivationFile.parse("CHERRY_ACTIVATION_V1\r\n$grant".toByteArray()))
        for(invalid in listOf(grant,"CHERRY_ACTIVATION_V2\n$grant","CHERRY_ACTIVATION_V1\n$grant\nextra","CHERRY_ACTIVATION_V1\n"+"z".repeat(64),"CHERRY_ACTIVATION_V1\n"+"a".repeat(1000))){
            val failure=assertThrows(CherryFailure::class.java){CherryActivationFile.parse(invalid.toByteArray())}
            assertEquals("invalid_activation_file",failure.code)
        }
    }
    @Test fun fileReadIsBoundedAndDoesNotEchoContents() {
        val value="CHERRY_ACTIVATION_V1\n$grant"
        val bytes=ByteArrayInputStream(value.toByteArray()).use{
            CherryActivationFile.read(it,CherryActivationFile.MAX_FILE_BYTES,"invalid_activation_file")
        }
        assertEquals(grant,CherryActivationFile.parse(bytes))
        val error=assertThrows(CherryFailure::class.java){
            ByteArrayInputStream(ByteArray(1024)).use{CherryActivationFile.read(it,128,"invalid_activation_file")}
        }
        assertEquals("invalid_activation_file",error.code)
    }
    @Test fun activationReceiptLogsOnlyObservableStages() {
        val d=CherryDiagnostic(100,"connection",false)
        d.observe(CherryEvent("activation_file"),101)
        d.observe(CherryEvent("activation_http",httpStatus=409),110)
        val receipt=d.receipt("failed",111,"activation_used")
        assertTrue(receipt.contains("Activation HTTP | 409"))
        assertTrue(receipt.contains("activation_used"))
        assertTrue(receipt.contains("Chat POST attempts (device): 0"))
        assertFalse(receipt.contains(grant))
    }
}
