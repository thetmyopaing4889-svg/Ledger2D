package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** C03/C04 source contracts. Existing JPEG and monetary tests remain independent. */
class SettlementAndGalleryHomeChromeContractTest {
    private fun source(name: String) = File("src/main/java/com/myanmar/ledger2d/feature/main/" + name).readText()

    @Test fun customerSelectorAndRebateRetainOriginalMoneyInputs() {
        val s = source("CustomerSettlementJpegScreen.kt")
        val selector = s.substringBefore("private fun CustomerSettlementJpegPreview(")
        assertFalse(selector.contains("CherryFinancialPanel {"))
        assertTrue(selector.contains("PremiumScopeDropdown("))
        assertTrue(selector.contains("PremiumSelectionChip("))
        assertTrue(selector.contains("enabled = agentId > 0L && !busy"))
        assertTrue(selector.contains("agentId = it; customerId = -1L; error = null"))
        assertTrue(selector.contains("enabled = !busy && chosenCustomer != null && range != null"))
        assertTrue(selector.contains("StatementRange(customStart, customEnd)"))
        assertTrue(selector.contains("vm.prepareCustomerRebateStatement("))
        assertTrue(selector.contains("vm.recoverCustomerRebateExports"))
        assertTrue(selector.contains("&& !recovering"))
        assertTrue(selector.contains("snapshot.records"))
        assertTrue(selector.contains("snapshot.winners.mapValues { it.value.digit }"))
        assertTrue(selector.contains("CustomerSettlementCalculator.build(prepared, null)"))
        assertFalse(selector.contains("vm.customerEntries(customer.id).first()"))
        val preview = s.substringAfter("private fun CustomerSettlementJpegPreview(")
        assertFalse(preview.contains("CherryFinancialPanel {"))
        assertTrue(preview.contains("horizontalArrangement = Arrangement.SpaceBetween"))
        assertTrue(preview.contains("enabled = !exporting && !permissionPending &&"))
        assertTrue(preview.contains("customerRebateBasisPoints(percentText)"))
        assertTrue(preview.contains("CustomerSettlementCalculator.build(source, basisPoints)"))
        assertTrue(preview.contains("savedRates"))
        assertTrue(preview.contains("choiceConfirmed"))
        assertTrue(preview.contains("vm.validateCustomerRebateAllocation("))
        assertTrue(preview.contains("vm.exportCustomerRebateStatement("))
        assertTrue(preview.contains("preparation?.takeIf { it.first === document }?.second"))
        assertTrue(preview.contains("contentScale = ContentScale.Fit"))
        assertTrue(preview.contains("image.recycle()"))
        assertFalse(preview.contains("ContentScale.Crop"))
        assertTrue(preview.contains("enabled = !exporting && !reviewedFinished && renderer != null && !invalidPercent && !permissionPending"))
    }

    @Test fun allGalleryPreviewsGuardPermissionAndShowLocalizedFeedback() {
        for (name in listOf("VoucherPreviewPlaceholderScreen.kt", "AgentSettlementJpegScreen.kt", "CustomerSettlementJpegScreen.kt")) {
            val s = source(name)
            assertTrue(s.contains("var permissionPending by remember"))
            assertTrue(s.contains("permissionPending = true"))
            assertTrue(s.contains("permissionPending = false"))
            val exportAction = s.substringBefore("if (exporting || permissionPending || reviewedFinished) return@Cherry3DActionButton")
                .substringAfterLast("Cherry3DActionButton(")
            assertTrue(name, s.contains("if (exporting || permissionPending || reviewedFinished) return@Cherry3DActionButton"))
            assertTrue(name, exportAction.contains("onClick = {"))
            assertTrue(name, exportAction.contains("enabled = !exporting &&"))
            assertTrue(name, exportAction.contains("!permissionPending"))
            assertTrue(name, exportAction.contains("!reviewedFinished"))
            val reviewed = s.substringAfter("if(reviewedExport!=null){").substringBefore("return@launch")
            assertTrue(name, reviewed.contains("reviewedFinished=true"))
            assertTrue(name, reviewed.contains("onReceipt(receipt)"))
            assertTrue(name, s.indexOf("if (exporting || permissionPending || reviewedFinished) return@Cherry3DActionButton") <
                s.indexOf("permissionPending = true", s.indexOf("if (exporting || permissionPending || reviewedFinished) return@Cherry3DActionButton")))
            assertTrue(s.contains("BackHandler(enabled = exporting)"))
            assertTrue(s.contains("BackHandler(enabled = permissionPending)"))
            assertTrue(s.contains("if (!exporting && !permissionPending) onBack()"))
            assertTrue(s.contains("message = result.fold("))
            assertTrue(s.contains("Saving to Gallery"))
            assertTrue(s.contains("Waiting for permission"))
            assertTrue(s.contains("Storage permission is required to save images on Android 8/9."))
            assertTrue(s.contains("JPEG export"))
            assertTrue(s.contains("language.text(\"အဆင်ပြေ\", \"OK\")"))
        }
    }

    @Test fun originalExportersAndAgentFreshnessGuardRemain() {
        assertTrue(source("VoucherPreviewPlaceholderScreen.kt").contains("VoucherGalleryExporter.save(context.applicationContext, renderer)"))
        val agent = source("AgentSettlementJpegScreen.kt")
        assertTrue(agent.contains("check(latest == document)"))
        assertTrue(agent.contains("AgentSettlementJpegExporter.save(context.applicationContext, ready)"))
        assertTrue(source("CustomerSettlementJpegScreen.kt").contains("CustomerSettlementJpegExporter.save(context.applicationContext, current, base)"))
    }
}
