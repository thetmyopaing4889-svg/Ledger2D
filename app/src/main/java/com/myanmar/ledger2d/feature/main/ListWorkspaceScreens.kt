package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.feature.cherryai.CherryPage
import com.myanmar.ledger2d.feature.cherryai.CherryScreen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myanmar.ledger2d.core.database.AgentEntity
import com.myanmar.ledger2d.core.database.CustomerEntity
import com.myanmar.ledger2d.core.profile.ProfileKind
import com.myanmar.ledger2d.core.design.AppColors
import com.myanmar.ledger2d.core.design.LocalLanguage
import com.myanmar.ledger2d.core.domain.DrawSchedule
import com.myanmar.ledger2d.core.model.DrawIdentity
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime

// Follow the Home-first design standard, but keep effects static and lightweight in
// long scrolling lists: one translucent glass pane, a white rim and a small ruby shadow.
private val managementBlushBackground = Brush.verticalGradient(
    listOf(Color(0xFFF6DCE5), Color(0xFFF9E3EB), Color(0xFFFCEEF3))
)
private val managementListShape = RoundedCornerShape(20.dp)
private val managementProfileShape = RoundedCornerShape(24.dp)

private fun Modifier.managementGlassPane(
    shape: RoundedCornerShape,
    shadowDepth: androidx.compose.ui.unit.Dp = 3.dp,
): Modifier = this
    .shadow(
        elevation = shadowDepth, shape = shape,
        ambientColor = Color(0x26880E4F), spotColor = Color(0x35880E4F),
    )
    .clip(shape)
    .background(Color(0xEBFFFFFF))
    .background(Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color.Transparent, Color(0x14D81B60))))
    .border(1.5.dp, Color.White.copy(alpha = 0.95f), shape)

@Composable
private fun ManagementListGlassCard(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier.fillMaxWidth()
            .managementGlassPane(managementListShape)
            .clickable(onClick = onClick),
    ) {
        content()
    }
}

/**
 * Search the existing agent records only; never merges the same customer name
 * across independent agents and never changes stored payout rates.
 */
internal fun filterAgentsForList(agents: List<AgentEntity>, rawQuery: String): List<AgentEntity> {
    val query = rawQuery.trim()
    if (query.isEmpty()) return agents
    return agents.filter { agent ->
        agent.name.contains(query, ignoreCase = true) ||
            agent.phone.contains(query, ignoreCase = true) ||
            agent.address.contains(query, ignoreCase = true)
    }
}

@Composable
fun AgentListWorkspaceScreen(
    vm: LedgerViewModel, onBack: () -> Unit, onInfo: (Long) -> Unit, onAdd: () -> Unit,
) {
    val agents by vm.agents.collectAsStateWithLifecycle()
    val l = LocalLanguage.current
    var search by rememberSaveable { mutableStateOf("") }
    val visible = remember(agents, search) { filterAgentsForList(agents, search) }

    AppScaffold(l.translate("Agent List"), onBack, cherryPage=CherryPage(CherryScreen.AgentList)) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).background(managementBlushBackground),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ဒိုင်စာရင်း • ${agents.size} ယောက်", "Agent list • ${agents.size}"),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (agents.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = search, onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်အမည် / ဖုန်း / လိပ်စာ ရှာရန်")) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        shape = premiumSelectorShape,
                        colors = premiumSelectorColors(),
                        trailingIcon = {
                            if (search.isNotEmpty()) Cherry3DIconButton(onClick = { search = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "ရှာဖွေမှုရှင်းရန်")
                            }
                        },
                    )
                }
                if (search.isNotBlank()) item {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("တွေ့ရှိသောဒိုင် ${visible.size} ယောက်", "Agents found: ${visible.size}"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            when {
                agents.isEmpty() -> item {
                    EmptyState(l.translate("ဒိုင်မရှိသေးပါ"),
                        l.translate("ဒိုင်အသစ်ထည့်ရန်ကို အသုံးပြုပါ"))
                }
                visible.isEmpty() -> item {
                    EmptyState(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရှာဖွေမှုနှင့်ကိုက်ညီသောဒိုင် မရှိပါ"),
                        "ဒိုင်အမည်၊ ဖုန်း သို့မဟုတ် လိပ်စာ ပြန်စစ်ပါ")
                }
                else -> items(visible, key = { it.id }) { agent ->
                    AgentListRow(vm, agent, onInfo = { onInfo(agent.id) })
                }
            }
            item {
                Cherry3DSecondaryActionButton(
                    onClick = onAdd,
                    modifier = Modifier.fillMaxWidth(),
                    shape = premiumSelectorShape,
                    border = BorderStroke(1.dp, AppColors.PrimaryDeep),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xEBFFFFFF),
                        contentColor = AppColors.PrimaryDeep,
                    ),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(l.translate("ဒိုင်အသစ်ထည့်ရန်"))
                }
            }
        }
    }
}

@Composable
private fun AgentListRow(vm: LedgerViewModel, agent: AgentEntity, onInfo: () -> Unit) {
    val customers by vm.customers(agent.id)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    ManagementListGlassCard(onClick = onInfo) {
        ListItem(
            headlineContent = { Text(agent.name, fontWeight = FontWeight.Bold) },
            supportingContent = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("သတ်မှတ်ထားသော လျော်ကြေးအဆ ${agent.rate} ဆ", "Payout rate: ${agent.rate}x") +
                        if (agent.phone.isNotBlank()) " • ${agent.phone}" else "")
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("အောက်ရှိထိုးသား ${customers.size} ယောက်", "Customers under agent: ${customers.size}"),
                        style = MaterialTheme.typography.labelSmall)
                }
            },
            leadingContent = {
                CherryProfileAvatar(vm.profilePhotos,ProfileKind.AGENT,agent.id,Modifier.size(42.dp))
            },
            trailingContent = {
                Icon(Icons.Default.ChevronRight, contentDescription = "ဒိုင်အချက်အလက်ကြည့်ရန်", tint = AppColors.PrimaryDeep)
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@Composable
fun CustomerListWorkspaceScreen(
    vm: LedgerViewModel, onBack: () -> Unit, onInfo: (Long) -> Unit,
    onAdd: (Long) -> Unit, initialAgentId: Long? = null,
) {
    val agents by vm.agents.collectAsStateWithLifecycle()
    val language = LocalLanguage.current
    var selectedAgent by rememberSaveable(initialAgentId) {
        mutableStateOf(initialAgentId ?: language.defaultAgentId)
    }
    LaunchedEffect(agents, language.defaultAgentId, initialAgentId) {
        // Keep the requested agent while the list is still loading. When opened
        // from Agent Information, never switch silently to the global default.
        if (agents.isNotEmpty() &&
            (selectedAgent == 0L || agents.none { it.id == selectedAgent })) {
            selectedAgent = agents.firstOrNull { it.id == initialAgentId }?.id
                ?: agents.firstOrNull { it.id == language.defaultAgentId }?.id
                ?: agents.first().id
        }
    }
    val customers by vm.customers(selectedAgent).collectAsStateWithLifecycle(initialValue = emptyList())
    val agentName = agents.firstOrNull { it.id == selectedAgent }?.name ?: "ဒိုင်ရွေးရန်"
    val l = LocalLanguage.current
    AppScaffold(l.translate("Customer List"), onBack, cherryPage=CherryPage(CherryScreen.CustomerList,selectedAgent)) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).background(managementBlushBackground), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text(l.text("ဒိုင်ကိုအရင်ရွေးပါ", "Select an agent first"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item { PremiumScopeDropdown(l.text("ဒိုင်ရွေးရန်", "Select agent"), agentName, agents.map { it.id to "${it.name} • " + l.text("${it.rate} ဆ", "${it.rate}x") }, selectedAgent,
                        avatar = { photoId -> CherryProfileAvatar(vm.profilePhotos, com.myanmar.ledger2d.core.profile.ProfileKind.AGENT, photoId, Modifier.size(32.dp)) },) { selectedAgent = it } }
            if (selectedAgent == 0L) item { UnavailableState(l.text("ထိုးသားစာရင်းကြည့်ရန် ဒိုင်တစ်ယောက်ကို ရွေးပါ", "Select an agent to view customers")) }
            else {
                item { Text(l.text("$agentName အောက်ရှိ ထိုးသားများ", "Customers under $agentName"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                if (customers.isEmpty()) item { EmptyState(l.text("ထိုးသားမရှိသေးပါ", "No customers yet"), l.text("ဒီဒိုင်အောက်မှာ ထိုးသားထည့်ပါ", "Add a customer under this agent")) }
                else items(customers, key = { it.id }) { customer ->
                    ManagementListGlassCard(onClick = { onInfo(customer.id) }) {
                        ListItem(
                            headlineContent = { Text(customer.name, fontWeight = FontWeight.Bold) },
                            supportingContent = if (customer.phone.isNotBlank()) { { Text(customer.phone) } } else null,
                            leadingContent = { CherryProfileAvatar(vm.profilePhotos,ProfileKind.CUSTOMER,customer.id,Modifier.size(42.dp)) },
                            trailingContent = { Icon(Icons.Default.ChevronRight, contentDescription = l.translate("ထိုးသားအချက်အလက်ကြည့်ရန်"), tint = AppColors.PrimaryDeep) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        )
                    }
                }
                item {
                    Cherry3DSecondaryActionButton(
                        onClick = { onAdd(selectedAgent) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = premiumSelectorShape,
                    border = BorderStroke(1.dp, AppColors.PrimaryDeep),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xEBFFFFFF),
                            contentColor = AppColors.PrimaryDeep,
                        ),
                    ) {
                        Icon(Icons.Default.Add, null)
                        Spacer(Modifier.width(8.dp))
                        Text(l.translate("ထိုးသားအသစ်ထည့်ရန်"))
                    }
                }
            }
        }
    }
}

/** Preview the next active draw without scheduling a rate change or touching old sessions. */
internal fun nextAgentListDraw(now: LocalDateTime, holidays: Set<LocalDate>): DrawIdentity =
    DrawSchedule.defaultWorkingContext(now, holidays)

@Composable
fun AgentInformationScreen(
    vm: LedgerViewModel, id: Long, onBack: () -> Unit,
    onEdit: (Long) -> Unit, onReport: (Long) -> Unit, onCustomers: (Long) -> Unit,
) {
    val agent by vm.agent(id).collectAsStateWithLifecycle(initialValue = null)
    val customers by vm.customers(id).collectAsStateWithLifecycle(initialValue = emptyList())
    val closedDays by vm.closedDays.collectAsStateWithLifecycle()
    val revision by vm.revision.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    // Refresh while the information screen remains open so the "next draw"
    // cannot stay on a completed session after the time boundary.
    LaunchedEffect(id) {
        while (true) {
            now = LocalDateTime.now()
            delay(30_000L)
        }
    }
    val upcoming = remember(now, closedDays) {
        nextAgentListDraw(now, closedDays.map { it.date }.toSet())
    }
    val upcomingRate by produceState<Long?>(null, id, upcoming.date, upcoming.session, revision) {
        value = vm.agentRateForDraw(id, upcoming.date, upcoming.session)
    }
    val l = LocalLanguage.current
    val profile = agent
    if (profile == null) {
        AppScaffold(l.translate("Agent Information"), onBack) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }
    AppScaffold(
        l.translate("Agent Information"), onBack, cherryPage=CherryPage(CherryScreen.Agent,id),
        action = {
            Cherry3DIconButton(onClick = { onEdit(id) }) {
                Icon(Icons.Default.Edit, contentDescription = l.translate("ပြင်ရန်"))
            }
        },
    ) { padding ->
        InformationCard(
            padding, profile.name,
            listOf(
                "သတ်မှတ်ထားသောအဆ" to "${profile.rate} ဆ",
                "Phone" to profile.phone,
                "Address" to profile.address,
                "Remark" to profile.remark,
            ),
            scrollContent = true,
            avatar = {
                Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                    CherryProfileAvatar(vm.profilePhotos,ProfileKind.AGENT,id,Modifier.size(104.dp))
                }
            },
        ) {
            HorizontalDivider()
            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("အောက်ရှိထိုးသား ${customers.size} ယောက်", "Customers under agent: ${customers.size}"),
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                l.text(
                    "နောက်အကြိမ် • ${upcoming.date} • ${upcoming.session.label} • " + (upcomingRate?.let { "${it} ဆ" } ?: "အဆကိုဖတ်နေသည်"),
                    "Next draw • ${upcoming.date} • ${l.translate(upcoming.session.label)} • " + (upcomingRate?.let { "${it}x" } ?: "Loading rate…"),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (upcomingRate != null && upcomingRate != profile.rate) {
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အကြိမ်အလိုက်သက်ရောက်သည့် အဆနှင့် သတ်မှတ်ထားသောအဆ ကွာခြားနေသည်။"),
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.labelSmall)
            }
            PremiumSelectionButton(onClick = { onReport(id) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.ReceiptLong, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်စာရင်းရှင်းတမ်းကြည့်ရန်"))
            }
            Cherry3DSecondaryActionButton(onClick = { onCustomers(id) }, modifier = Modifier.fillMaxWidth(), shape = premiumSelectorShape,
                border = BorderStroke(1.dp, AppColors.PrimaryDeep),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.PrimaryDeep)) {
                Icon(Icons.Default.People, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒီဒိုင်အောက်ရှိ ထိုးသားများ"))
            }
        }
    }
}

@Composable
fun CustomerInformationScreen(vm: LedgerViewModel, id: Long, onBack: () -> Unit, onEdit: (Long, Long) -> Unit) {
    val customer by vm.customer(id).collectAsStateWithLifecycle(initialValue = null)
    val l = LocalLanguage.current
    val profile = customer
    if (profile == null) {
        // Match the agent information page: keep a stable header while the profile loads.
        AppScaffold(l.translate("Customer Information"), onBack) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }
    AppScaffold(l.translate("Customer Information"), onBack, cherryPage=CherryPage(CherryScreen.Customer,profile.agentId,id), action = { Cherry3DIconButton({ onEdit(profile.agentId, id) }) { Icon(Icons.Default.Edit, l.translate("ပြင်ရန်")) } }) { padding ->
        InformationCard(padding, profile.name,
            listOf("Phone" to profile.phone, "Address" to profile.address, "Remark" to profile.remark),
            scrollContent = true,
            avatar = {
                Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                    CherryProfileAvatar(vm.profilePhotos,ProfileKind.CUSTOMER,id,Modifier.size(104.dp))
                }
            })
    }
}

@Composable
private fun InformationCard(
    padding: PaddingValues, title: String,
    fields: List<Pair<String, String>>,
    scrollContent: Boolean = false,
    avatar: (@Composable () -> Unit)? = null,
    footer: @Composable ColumnScope.() -> Unit = {},
) {
    val base = Modifier.fillMaxSize().padding(padding).background(managementBlushBackground)
    val contentModifier = if (scrollContent) base.verticalScroll(rememberScrollState()).padding(16.dp)
        else base.padding(16.dp)
    Column(contentModifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().managementGlassPane(managementProfileShape, shadowDepth = 5.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                avatar?.invoke()
                Text(title, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, color = AppColors.PrimaryDeep,
                    textAlign = if (avatar != null) TextAlign.Center else TextAlign.Start)
                fields.filter { it.second.isNotBlank() }.forEach { (label, value) ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            LocalLanguage.current.translate(label),
                            modifier = Modifier.weight(0.38f),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            value,
                            modifier = Modifier.weight(0.62f),
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.End,
                        )
                    }
                }
                footer()
            }
        }
    }
}
