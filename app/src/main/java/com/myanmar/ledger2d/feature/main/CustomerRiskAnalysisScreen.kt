@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.myanmar.ledger2d.feature.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myanmar.ledger2d.core.design.AppColors
import com.myanmar.ledger2d.core.domain.AnalysisResult
import com.myanmar.ledger2d.core.domain.CustomerRiskDecision
import com.myanmar.ledger2d.core.domain.CustomerRiskPlanner
import com.myanmar.ledger2d.core.domain.RiskHedgePlan
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import java.text.NumberFormat
import java.util.Locale

private fun Long.riskMoney(): String = NumberFormat.getIntegerInstance(Locale.US).format(this)
private fun signedRiskMoney(value: Long): String =
    (if (value > 0L) "+" else if (value < 0L) "−" else "") + kotlin.math.abs(value).riskMoney()

private data class RiskUiLoaded(val source: AnalysisResult, val decision: CustomerRiskDecision, val customerWarnings: List<com.myanmar.ledger2d.core.domain.CustomerLimitWarning>, val savedRates: List<Long>)

// A null result means the async calculation has not finished; a null plan means
// it finished but no feasible hedge exists under the requested loss limit.
private data class RiskBudgetResult(val requestedBudget: Long, val plan: RiskHedgePlan?)

@Composable
internal fun CustomerRiskAnalysisWorkspace(
    vm: LedgerViewModel,
    agentId: Long,
    customerId: Long,
    date: LocalDate,
    session: DrawSession,
) {
    val revision by vm.revision.collectAsStateWithLifecycle()
    val loaded by produceState<RiskUiLoaded?>(null, agentId, customerId, date, session, revision) {
        value = null
        val result = if (customerId == -1L) vm.aggregateAnalysis(agentId, date, session)
                     else vm.analysis(customerId, date, session)
        val rate = vm.agentRateForDraw(agentId, date, session) ?: 0L
        val warnings = if (customerId == -1L) vm.customerLimitWarnings(agentId,date,session) else emptyList()
        val plan = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            CustomerRiskPlanner(hedgeStep = 50L).calculate(result, rate)
        }
        val savedRates = vm.analysisSavedPayoutRates(agentId,customerId,date,session)
        value = RiskUiLoaded(result, plan, warnings, savedRates)
    }
    val winner by vm.winner(date, session).collectAsStateWithLifecycle(initialValue = null)
    var tab by rememberSaveable(agentId, customerId, date.toString(), session.name) { mutableStateOf("current") }
    var planId by rememberSaveable(agentId, customerId, date.toString(), session.name) { mutableStateOf("balance") }
    var details by rememberSaveable(agentId, customerId, date.toString(), session.name) { mutableStateOf(false) }
    var budgetText by rememberSaveable(agentId, customerId, date.toString(), session.name) { mutableStateOf("") }
    var budgetError by remember(agentId, customerId, date, session) { mutableStateOf("") }
    var budgetRequest by remember(agentId, customerId, date, session, revision) {
        mutableStateOf<Long?>(null)
    }
    val budgetResult by produceState<RiskBudgetResult?>(
        null, agentId, customerId, date, session, revision, loaded, budgetRequest
    ) {
        value = null
        val request = budgetRequest
        val data = loaded
        if (request != null && data != null) {
            val plan = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                CustomerRiskPlanner(hedgeStep = 50L).planForLossBudget(
                    data.source, data.decision.hedgeRate, request
                )
            }
            value = RiskBudgetResult(request, plan)
        }
    }
    val custom = budgetResult?.takeIf { it.requestedBudget == budgetRequest }?.plan
    var expandedWarnings by rememberSaveable(agentId, customerId, date.toString(), session.name) {
        mutableStateOf(false)
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (customerId == -1L) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Customer အားလုံး၏ Analysis") else com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Customer Analysis"),
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("${date} • ${session.label} • ကော်မရှင်မပါ", "${date} • ${com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(session.label)} • Excludes commission"),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        val data = loaded
        if (data == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            val source = data.source
            val decision = data.decision
            val base = decision.baseline
            val savedRates = data.savedRates
            val differentRates = savedRates.size > 1 || savedRates.any { it != decision.hedgeRate }
            if (decision.missingHedgeRate) {
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒီ Session ရဲ့ ဒိုင်လျော်ကြေးအဆ မရသေးလို့ အရှုံး/အမြတ် Analysis ကို အတည်မပြုနိုင်ပါ။"),
                    color = MaterialTheme.colorScheme.error)
            } else if (base.totalStake <= 0L) {
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒီ Session မှာ ထိုးစာရင်းမရှိသေးပါ။"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စုစုပေါင်းထိုးကြေး"), style = MaterialTheme.typography.labelSmall)
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("${base.totalStake.riskMoney()} ကျပ်", "${base.totalStake.riskMoney()} MMK"),
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထိုးကွက်"), style = MaterialTheme.typography.labelSmall)
                            Text("${base.coveredDigits}/100",
                                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Surface(color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မူလစာရင်းနှင့် ကာမည့်အဆ"), fontWeight = FontWeight.Bold)
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မူလစာရင်း၏ သိမ်းထားသော လျော်ကြေးအဆ: ") +
                            savedRates.joinToString(", ") { it.toString() + " ဆ" }
                                .ifBlank { "ထိုးစာရင်းမရှိ" },
                            style = MaterialTheme.typography.bodySmall)
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မူလအများဆုံးလျော်ကြေး ") + source.worstCasePayout.riskMoney() + " ကျပ်",
                            style = MaterialTheme.typography.bodySmall)
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အသစ်ကာမည့် ဒိုင်လျော်ကြေးအဆ ") + decision.hedgeRate + " ဆ",
                            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        if (differentRates) Text(
                            "မူလစာရင်း၏ သိမ်းထားသောအဆနှင့် ကာမည့်အဆ မတူနိုင်ပါ။ " +
                                "မူလလျော်ကြေးကို ထိုးစာရင်းတစ်ကြောင်းချင်း၏ သိမ်းထားသောအဆအတိုင်း တွက်ထားသည်။",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (customerId == -1L) {
                    val warnings = data.customerWarnings
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Customer တစ်ယောက်ချင်း Limit သတိပေးချက်"),
                                fontWeight = FontWeight.Bold)
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Agent/Customer Limit နှစ်ခုထဲမှ သက်ဆိုင်ရာ အနိမ့်ဆုံး Limit ကို ") +
                                "Customer တစ်ယောက်ချင်းစီအတွက် သီးခြားစစ်ထားသည်။",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (warnings.isEmpty()) {
                                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Limit 80% နှင့်အထက် ရောက်နေသော Customer မရှိပါ။"),
                                    style = MaterialTheme.typography.bodySmall)
                            } else {
                                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("သတိပေးချက်ရှိသော Customer ") + warnings.size + " ယောက်",
                                    style = MaterialTheme.typography.bodySmall)
                                warnings.take(if (expandedWarnings) warnings.size else 10).forEach { warning ->
                                    Text(warning.name + " • 80–89%: " + warning.warningDigits.size +
                                        "၊ 90–99%: " + warning.nearDigits.size +
                                        "၊ 100%+: " + warning.fullDigits.size,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodySmall)
                                    val important = warning.fullDigits + warning.nearDigits
                                    if (important.isNotEmpty()) {
                                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဂဏန်း: ") + important.joinToString(", "),
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                if (warnings.size > 10) {
                                    Cherry3DCompactSecondaryButton(onClick = { expandedWarnings = !expandedWarnings }) {
                                        Text(if (expandedWarnings) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပထမ ၁၀ ယောက်သာ ပြရန်")
                                            else com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ကျန် " + (warnings.size - 10) + " ယောက်ကိုပါ ကြည့်ရန်", "Show remaining " + (warnings.size - 10) + " customers"))
                                    }
                                }
                            }
                        }
                    }
                }
                if (winner != null) {
                    val actual = source.scenarios.firstOrNull { it.digit == winner?.digit }?.profitLoss
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("တကယ်ထွက်သောဂဏန်း: ${winner?.digit}", "Actual winning digit: ${winner?.digit}"), fontWeight = FontWeight.Bold)
                            if (actual != null) {
                                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("မကာထားဟု ယူဆသည့် စာရင်းအရ ", "Without cover: ") + (if (actual < 0L) com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ရှုံး", "Loss") else if (actual == 0L) com.myanmar.ledger2d.core.design.LocalLanguage.current.text("အရင်းကျေ", "Break-even") else com.myanmar.ledger2d.core.design.LocalLanguage.current.text("မြတ်", "Profit")),
                                    style = MaterialTheme.typography.labelSmall)
                                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("${signedRiskMoney(actual)} ကျပ်", "${signedRiskMoney(actual)} MMK"),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Black,
                                    color = if (actual < 0L) MaterialTheme.colorScheme.error else AppColors.Success)
                            }
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အောက်ပါ Analysis သုံးပိုင်းသည် အရင်စာရင်း၏ ဖြစ်နိုင်ခြေကို နှိုင်းယှဉ်ပြသော နမူနာများသာ ဖြစ်သည်။"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    RiskTab("လက်ရှိ", tab == "current", Modifier.weight(1f)) { tab = "current"; details = false }
                    RiskTab("50/50 မျှခြေ", tab == "balance", Modifier.weight(1f)) { tab = "balance"; details = false }
                    RiskTab("အမြတ်သေချာ", tab == "guarantee", Modifier.weight(1f)) { tab = "guarantee"; details = false }
                }
                // After a saved winning number, the actual result above takes priority.
                when (tab) {
                    "current" -> {
                        RiskMoneyPair(base.bestProfit, base.worstLoss)
                        val warning = when {
                            base.worstLoss == 0L -> "အရှုံးဖြစ်မယ့်ဂဏန်း မရှိပါ"
                            base.worstLoss > base.totalStake -> "ရောင်းရငွေထက် ပိုရှုံးနိုင်သည်"
                            else -> "အရှုံးဖြစ်နိုင်သော ဂဏန်းများရှိသည်"
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(if (base.worstLoss == 0L) Icons.Default.CheckCircle else Icons.Default.Warning,
                                null, tint = if (base.worstLoss == 0L) AppColors.Success else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp))
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(warning), fontWeight = FontWeight.SemiBold)
                        }
                        RiskOutcomeCounts(base.profitableDigits, base.losingDigits, base.breakEvenDigits)
                        Surface(shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Icon(Icons.Default.Lightbulb, null, modifier = Modifier.size(19.dp))
                                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("လုပ်ဆောင်ရန် အကြံပြုချက်"), fontWeight = FontWeight.Bold)
                                }
                                if (decision.alreadyGuaranteed) {
                                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဘယ်ဂဏန်းပေါက်ပေါက် အမြတ်ကျန်ပြီးသားဖြစ်လို့ ထပ်မကာလည်းရသည်။"))
                                } else {
                                    val riskReducing = decision.plans.any { it.upstreamTotal > 0L && it.worstLoss < base.worstLoss }
                                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("အန္တရာယ်အများဆုံးဂဏန်း: ${base.riskDigits.take(10).joinToString(", ")}။ ", "Highest-risk digits: ${base.riskDigits.take(10).joinToString(", ")}. ") +
                                        if (riskReducing) com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ကာနည်းရွေးပြီး အများဆုံးရှုံးငွေ လျှော့နိုင်သည်။", "A cover plan may reduce the worst loss.")
                                        else com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ဒီလျော်ကြေးအဆဖြင့် အရှုံးလျော့မည့် ကာနည်းမတွေ့ပါ။", "No loss-reducing cover is available at this payout rate."))
                                    val suggested = decision.plans.firstOrNull { it.id == "balance" }
                                    if (suggested != null && suggested.upstreamTotal > 0L && suggested.worstLoss < base.worstLoss) {
                                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("မျှခြေနီးစပ်ရန်: ${suggested.upstreamTotal.riskMoney()} ကျပ် ကာလျှင် ", "To approach balance, cover ${suggested.upstreamTotal.riskMoney()} MMK: ") +
                                            com.myanmar.ledger2d.core.design.LocalLanguage.current.text("အများဆုံး ${signedRiskMoney(suggested.bestProfit)} / −${suggested.worstLoss.riskMoney()} ကျပ်", "Best ${signedRiskMoney(suggested.bestProfit)} / worst −${suggested.worstLoss.riskMoney()} MMK"),
                                            style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                        if (!decision.alreadyGuaranteed && winner == null) {
                            Cherry3DActionButton(onClick = { tab = "balance"; details = false }, Modifier.fillMaxWidth()) {
                                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကာနည်းတွေ နှိုင်းယှဉ်ကြည့်ရန်"))
                                Spacer(Modifier.width(7.dp))
                                Icon(Icons.Default.ArrowForward, null, Modifier.size(17.dp))
                            }
                        }
                        Cherry3DCompactSecondaryButton(onClick = { details = !details }) {
                            Text(if (details) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အချက်အလက်အသေးစိတ် ပိတ်ရန်") else com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဂဏန်းနှင့် Limit အသေးစိတ်"))
                            Icon(if (details) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                        }
                        if (details) {
                            RiskDetailRow("အများဆုံးလျော်ကြေး", source.worstCasePayout.riskMoney())
                            RiskDetailRow("ထိုးကြေးအများဆုံးဂဏန်း", source.highest.joinToString(" • ") {
                                "${it.first}=${it.second.riskMoney()}"
                            }.ifBlank { "မရှိ" })
                            RiskDetailRow("ပိတ်ဂဏန်း", source.closedDigits.sorted().joinToString(", ").ifBlank { "မရှိ" })
                            RiskDetailRow("Limit 80% နှင့်အထက်", "${source.warningDigits} ကွက်")
                            RiskDetailRow("Limit 90% နှင့်အထက်", "${source.nearDigits} ကွက်")
                            RiskDetailRow("Limit 100% နှင့်အထက်", "${source.fullDigits} ကွက်")
                            RiskDetailRow("ထပ်မလက်ခံသင့်သောဂဏန်း", source.rejectDigits.sorted().joinToString(", ").ifBlank { "မရှိ" })
                        }
                    }
                    "balance" -> {
                        if (decision.missingHedgeRate) {
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒီ Session ရဲ့ ဒိုင်လျော်ကြေးအဆ မရသေးသဖြင့် ကာနည်းမတွက်နိုင်ပါ။"))
                        } else if (decision.alreadyGuaranteed) {
                            RiskGuaranteedAlready(base.worstProfit)
                        } else {
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("50/50 ဆိုသည်မှာ မြတ်/ရှုံးနိုင်သည့် ငွေပမာဏမျှခြေဖြစ်ပြီး ပေါက်နိုင်ခြေ 50% မဟုတ်ပါ။"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                decision.plans.forEach { plan ->
                                    Cherry3DSelectionChip(planId == plan.id, onClick = { planId = plan.id; details = false },
                                        label = { Text(plan.title) })
                                }
                                Cherry3DSelectionChip(planId == "budget", onClick = { planId = "budget"; details = false },
                                    label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စိတ်ကြိုက်အရှုံးကန့်သတ်")) })
                            }
                            if (planId == "budget") {
                                OutlinedTextField(
                                    value = budgetText,
                                    onValueChange = {
                                        budgetText = it.filter { c -> c.isDigit() }
                                        budgetError = ""
                                        budgetRequest = null
                                    },
                                    label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အများဆုံး ရှုံးခံနိုင်ငွေ (ကျပ်)")) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth())
                                Cherry3DActionButton(onClick = {
                                    val budget = budgetText.toLongOrNull()
                                    if (budget == null) {
                                        budgetRequest = null
                                        budgetError = "ကန့်သတ်ငွေကို မှန်မှန်ထည့်ပါ"
                                    } else {
                                        budgetError = ""
                                        budgetRequest = budget
                                    }
                                }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အဲဒီငွေအတွင်း ကာနည်းတွက်ရန်")) }
                                if (budgetRequest != null && budgetResult?.requestedBudget != budgetRequest) {
                                    LinearProgressIndicator(Modifier.fillMaxWidth())
                                }
                                if (budgetRequest != null && budgetResult?.requestedBudget == budgetRequest &&
                                    budgetResult?.plan == null) {
                                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒီလျော်ကြေးစာရင်းအတွက် သတ်မှတ်ထားတဲ့ အရှုံးအတွင်း ကာနည်းမရနိုင်ပါ။"),
                                        color = MaterialTheme.colorScheme.error)
                                }
                                if (budgetError.isNotBlank()) Text(budgetError, color = MaterialTheme.colorScheme.error)
                            }
                            val picked = if (planId == "budget") custom
                                         else decision.plans.firstOrNull { it.id == planId } ?: decision.plans.firstOrNull()
                            if (picked != null) {
                                RiskPlanSummary(base.bestProfit, base.worstLoss, base.profitableDigits, picked)
                                Cherry3DCompactSecondaryButton(onClick = { details = !details }) {
                                    Text(if (details) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကာစာရင်းပိတ်ရန်") else com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဘယ်ဂဏန်းကို ဘယ်လောက်ကာရမလဲ"))
                                    Icon(if (details) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                                }
                                if (details) RiskHedgeDetails(picked, allowCopy = winner == null)
                            }
                        }
                    }
                    else -> {
                        if (decision.alreadyGuaranteed) {
                            RiskGuaranteedAlready(base.worstProfit)
                        } else if (decision.missingHedgeRate) {
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒီ Session ရဲ့ ဒိုင်လျော်ကြေးအဆ မရသေးလို့ အမြတ်သေချာ Plan ကို မတွက်နိုင်သေးပါ။"),
                                style = MaterialTheme.typography.bodyMedium)
                        } else {
                            val guaranteed = decision.guaranteedPlan
                            if (guaranteed == null) {
                                Surface(shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.error)
                                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အမြတ်သေချာကျန်အောင် မကာနိုင်ပါ"), fontWeight = FontWeight.Bold)
                                        }
                                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မူလထိုးထားသောဂဏန်းတွေကိုပဲ ပြန်ကာပြီး ") +
                                            "ဘယ်ဂဏန်းပေါက်ပေါက် အမြတ်ကျန်အောင်လုပ်မရပါ။ " +
                                            "စာရင်းအားလုံးကို ပြန်ကာလိုက်ခြင်းကလည်း အမြတ်သေချာမကျန်စေပါ။",
                                            style = MaterialTheme.typography.bodySmall)
                                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ထိုးထားသော ${base.coveredDigits} ကွက် • ဒိုင်လျော်ကြေး ${decision.hedgeRate} ဆ", "Staked digits: ${base.coveredDigits} • Payout rate: ${decision.hedgeRate}x"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Cherry3DSecondaryActionButton(onClick = { tab = "balance" }, modifier = Modifier.fillMaxWidth()) {
                                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အစားထိုး 50/50 ကာနည်းကြည့်ရန်"))
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Icon(Icons.Default.Verified, null, tint = AppColors.Success)
                                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဂဏန်း 100 လုံးမှာ အမြတ်ကျန်နိုင်သည့် ကာနည်းရှိသည်"),
                                        fontWeight = FontWeight.Bold)
                                }
                                RiskMoneyPair(guaranteed.bestProfit, guaranteed.worstLoss,
                                    "အများဆုံးမြတ်ငွေ", "အများဆုံးရှုံးငွေ")
                                RiskDetailRow("အနည်းဆုံးသေချာမြတ်ငွေ", "+${guaranteed.worstProfit.riskMoney()} ကျပ်")
                                RiskDetailRow("ဒိုင်ဆီကာရန်", "${guaranteed.upstreamTotal.riskMoney()} ကျပ်")
                                RiskDetailRow("ကိုယ်တိုင်ကျန်ငွေ", "${guaranteed.keptCash.riskMoney()} ကျပ်")
                                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒီ Plan သည် ဂဏန်း 100 လုံး အမြတ်ကျန်နိုင်သည့်နည်းများထဲမှ ကာကြေးအနည်းဆုံးနည်းဖြစ်သည်။"),
                                    style = MaterialTheme.typography.bodySmall)
                                Cherry3DCompactSecondaryButton(onClick = { details = !details }) {
                                    Text(if (details) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကာစာရင်းပိတ်ရန်") else com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အမြတ်သေချာကာစာရင်းကြည့်ရန်"))
                                    Icon(if (details) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                                }
                                if (details) RiskHedgeDetails(guaranteed, allowCopy = winner == null)
                            }
                        }
                    }
                }
                if (tab != "current" && !decision.alreadyGuaranteed) {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကာနည်းများသည် တွက်ချက်မှု Preview သာဖြစ်သည်။ ဒိုင်လက်ခံမည့် အနည်းဆုံးကာကြေး၊ ပိတ်ဂဏန်းနှင့် Limit ကို စစ်ပြီးမှ တကယ်တင်ပါ။"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable private fun RiskTab(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
        Box(Modifier.padding(horizontal = 5.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(label), style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable private fun RiskMoneyPair(
    bestProfit: Long, worstLoss: Long,
    bestLabel: String = "အများဆုံးမြတ်ငွေ", lossLabel: String = "အများဆုံးရှုံးငွေ",
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RiskMoneyBox(bestLabel, signedRiskMoney(bestProfit), AppColors.Success, Modifier.weight(1f))
        RiskMoneyBox(lossLabel, if (worstLoss == 0L) "0" else "−${worstLoss.riskMoney()}",
            MaterialTheme.colorScheme.error, Modifier.weight(1f))
    }
}

@Composable private fun RiskMoneyBox(label: String, amount: String, tint: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(label), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(amount, style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black, color = tint, maxLines = 1)
            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကျပ်"), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable private fun RiskOutcomeCounts(profit: Int, loss: Int, equal: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("မြတ်မယ့်ဂဏန်း ${profit} ကွက် • ရှုံးမယ့်ဂဏန်း ${loss} ကွက်", "Profitable digits: ${profit} • Loss digits: ${loss}") +
            if (equal > 0) com.myanmar.ledger2d.core.design.LocalLanguage.current.text(" • အရင်းကျေ ${equal} ကွက်", " • Break-even digits: ${equal}") else "",
            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        Row(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(6.dp))) {
            if (profit > 0) Box(Modifier.weight(profit.toFloat()).fillMaxHeight().background(AppColors.Success))
            if (equal > 0) Box(Modifier.weight(equal.toFloat()).fillMaxHeight().background(MaterialTheme.colorScheme.tertiary))
            if (loss > 0) Box(Modifier.weight(loss.toFloat()).fillMaxHeight().background(MaterialTheme.colorScheme.error))
        }
        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("00–99 ဂဏန်းအားလုံး ပေါက်နိုင်ခြေတူသည်ဟု ယူဆထားသည်။"),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun RiskPlanSummary(
    oldProfit: Long, oldLoss: Long, oldWinning: Int, plan: RiskHedgePlan,
) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        RiskMoneyPair(plan.bestProfit, plan.worstLoss)
        RiskOutcomeCounts(plan.profitableDigits, plan.losingDigits, plan.breakEvenDigits)
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RiskDetailRow("ဒိုင်ဆီကာရန်", "${plan.upstreamTotal.riskMoney()} ကျပ်")
                RiskDetailRow("ကိုယ်တိုင်ကျန်ငွေ", "${plan.keptCash.riskMoney()} ကျပ်")
                RiskDetailRow("ငွေကြေးမျှခြေ", plan.balanceRatioLabel)
            }
        }
        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("မကာခင် ${signedRiskMoney(oldProfit)} / −${oldLoss.riskMoney()} → ", "Before cover: ${signedRiskMoney(oldProfit)} / −${oldLoss.riskMoney()} → ") +
            com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ကာပြီး ${signedRiskMoney(plan.bestProfit)} / ${if (plan.worstLoss == 0L) "0" else "−${plan.worstLoss.riskMoney()}"} ကျပ်", "After cover: ${signedRiskMoney(plan.bestProfit)} / ${if (plan.worstLoss == 0L) "0" else "−${plan.worstLoss.riskMoney()}"} MMK"),
            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        val reduction = oldLoss - plan.worstLoss
        val lossChange = when {
            reduction > 0L -> com.myanmar.ledger2d.core.design.LocalLanguage.current.text("အများဆုံးရှုံးငွေ ${reduction.riskMoney()} ကျပ် လျော့မည်။","Maximum loss decreases by ${reduction.riskMoney()} MMK.")
            reduction < 0L -> com.myanmar.ledger2d.core.design.LocalLanguage.current.text("အများဆုံးရှုံးငွေ ${(-reduction).riskMoney()} ကျပ် ပိုတိုးမည်။","Maximum loss increases by ${(-reduction).riskMoney()} MMK.")
            else -> com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အများဆုံးရှုံးငွေ မပြောင်းပါ။")
        }
        Text(lossChange + com.myanmar.ledger2d.core.design.LocalLanguage.current.text(" အမြတ်ဖြစ်မယ့်ဂဏန်း ${oldWinning} → ${plan.profitableDigits} ကွက်။"," Profitable digits: ${oldWinning} → ${plan.profitableDigits}."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun RiskGuaranteedAlready(minimumProfit: Long) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Default.Verified, null, tint = AppColors.Success)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဘယ်ဂဏန်းပေါက်ပေါက် အမြတ်ကျန်ပြီးသား"),
                    fontWeight = FontWeight.Bold)
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("အနည်းဆုံး +${minimumProfit.riskMoney()} ကျပ်မြတ်မည်။ ", "Minimum profit: +${minimumProfit.riskMoney()} MMK. ") +
                    com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မလိုအပ်ဘဲ ဒိုင်ဆီထပ်ကာရန်မလိုပါ။"))
            }
        }
    }
}

@Composable private fun RiskDetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(label), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(com.myanmar.ledger2d.core.design.UiLabelCatalog.reportValue(com.myanmar.ledger2d.core.design.LocalLanguage.current.code, value), Modifier.weight(1.15f), style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
    }
}

@Composable private fun RiskHedgeDetails(plan: RiskHedgePlan, allowCopy: Boolean) {
    val clipboard = LocalClipboardManager.current
    val copyText = plan.hedges.joinToString("\n") { "${it.digit}=${it.amount}" }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ပြန်ကာရမယ့်ဂဏန်း (${plan.hedges.size} ကွက်)", "Digits to cover (${plan.hedges.size})"),
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (plan.hedges.isEmpty()) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကာရန်မလိုပါ"))
            else {
                plan.hedges.forEach { hedge ->
                    RiskDetailRow(hedge.digit, "${hedge.amount.riskMoney()} ကျပ်")
                }
                Cherry3DSecondaryActionButton(onClick = { clipboard.setText(AnnotatedString(copyText)) },
                    enabled = allowCopy,
                    modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.ContentCopy, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကာစာရင်း Copy ယူရန်"))
                }
            }
            Text(if (allowCopy) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Copy ယူထားသည့်စာရင်းသည် ဒိုင်ဆီ တင်ပြီးသားစာရင်း မဟုတ်ပါ။")
                 else com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပေါက်ဂဏန်းထွက်ပြီးပြီ။ ဤကာစာရင်းသည် အတိတ်ကာနည်း နမူနာသာဖြစ်၍ တကယ်ကာရန် မဟုတ်ပါ။"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
