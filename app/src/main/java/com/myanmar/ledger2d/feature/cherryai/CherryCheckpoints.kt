package com.myanmar.ledger2d.feature.cherryai

import java.util.UUID

/** Authored by the owner. Only an explicit composer send can share a copy.
 * These notes are never instructions for the native writer or recovery journal. */
internal enum class CherryCheckpointKind(val label: String) {
    DECISION("ဆုံးဖြတ်ချက်"), TASK("လုပ်လက်စ")
}

internal data class CherryCheckpoint(
    val id: String,
    val kind: CherryCheckpointKind,
    val goal: String,
    val progress: String = "",
    val nextStep: String = "",
    val done: Boolean = false,
    val revision: Long = 1
) {
    fun validate() {
        require(UUID.fromString(id).toString() == id && revision > 0)
        require(goal.isNotBlank() && goal == goal.trim())
        require(listOf(goal, progress, nextStep).all { it.toByteArray().size <= FIELD_BYTES })
        if (kind == CherryCheckpointKind.DECISION) {
            require(!done && progress.isEmpty() && nextStep.isEmpty())
        } else {
            require(nextStep.isNotBlank())
        }
    }

    fun draft(current: String): String {
        validate()
        require(current.isBlank() && !done)
        return buildString {
            appendLine("အောက်က မှတ်စုကို နောက်ခံအချက်အလက်အဖြစ်ပဲ သုံးပါ။")
            appendLine(kind.label + " — " + goal)
            if (progress.isNotBlank()) appendLine("ပြီးထားတာ — " + progress)
            if (nextStep.isNotBlank()) appendLine("ဆက်လုပ်ရန် — " + nextStep)
            append("လက်ရှိအခြေအနေကို ပြန်စစ်ပြီး ဘယ်လိုဆက်လုပ်ရမလဲ အကြံပေးပါ။ စာရင်းမပြောင်းပါနဲ့။")
        }
    }

    companion object {
        const val FIELD_BYTES = 1200
        const val MAX_COUNT = 32
    }
}
