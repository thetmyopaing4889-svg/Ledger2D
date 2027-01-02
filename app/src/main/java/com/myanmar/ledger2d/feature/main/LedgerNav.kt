package com.myanmar.ledger2d.feature.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.design.LocalLanguage
import com.myanmar.ledger2d.core.domain.DrawSchedule
import com.myanmar.ledger2d.feature.live.LiveScreen
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import com.myanmar.ledger2d.core.model.DrawSession

@Composable fun LedgerNav(container:AppContainer,modifier:Modifier=Modifier,startAtWelcome:Boolean=false){
    val nav=rememberNavController()
    val smart=remember{androidx.compose.runtime.mutableStateOf<com.myanmar.ledger2d.feature.cherryai.ImportTarget?>(null)}
    val language = LocalLanguage.current
    val vm:LedgerViewModel=viewModel { LedgerViewModel(container) }
    LaunchedEffect(Unit) {
        val closedDays = container.closedDays.observeAll().first().map { it.date }.toSet()
        language.initializeWorkingContext(DrawSchedule.defaultWorkingContext(LocalDateTime.now(), closedDays))
    }
    if (!language.workingContextReady) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    // The outgoing destination keeps its bubble until its own composition leaves.
    val quickEntryAction: () -> Unit = remember(nav) { { nav.navigate("quickEntry") } }
    val goTab:(String)->Unit={route->nav.navigate(route){popUpTo("home"){saveState=true};launchSingleTop=true;restoreState=true}}
    val openVoucherPreview: (Long, LocalDate, DrawSession, List<Long>) -> Unit =
        { customerId, date, session, selectedIds ->
            if (customerId > 0L && selectedIds.isNotEmpty()) {
                nav.currentBackStackEntry?.savedStateHandle?.set("voucherSelectedIds", ArrayList(selectedIds))
                nav.navigate("voucherPreview/$customerId/$date/${session.name}")
            }
        }
    CompositionLocalProvider(
        com.myanmar.ledger2d.feature.cherryai.LocalCherryOrigin provides remember(nav) {
            com.myanmar.ledger2d.feature.cherryai.CherryOrigin()
        },
        com.myanmar.ledger2d.feature.cherryai.LocalCherryAiAction provides
            if (com.myanmar.ledger2d.BuildConfig.CHERRY_AI_PREVIEW) ({ if(nav.currentDestination?.route!="cherryAi") nav.navigate("cherryAi"){launchSingleTop=true} }) else null
    ) {
    CompositionLocalProvider(LocalQuickEntryAction provides quickEntryAction) {
    NavHost(
        nav,
        if (startAtWelcome || !language.onboardingComplete) "welcome" else "home",
        modifier,
        enterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(0)) },
        exitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(0)) },
        popEnterTransition = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(0)) },
        popExitTransition = { androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(0)) }
    ){
        composable("welcome"){CompositionLocalProvider(LocalQuickEntryAction provides null) { WelcomeScreen{language.completeOnboarding(); nav.navigate("home"){popUpTo("welcome"){inclusive=true}}} }}
        composable("live"){LiveScreen(container.history.observeAll(),container.liveResults.observeAll(),container.winners.observeAll(),container.database.manualWinnerLockDao().observeAll()){nav.popBackStack()}}
        composable("home"){CompositionLocalProvider(LocalQuickEntryAction provides null) { HomeScreen(vm,onQuickEntry={nav.navigate("quickEntry")},onAgents={nav.navigate("agentDashboard")},onWinning={nav.navigate("winning")},onLive={nav.navigate("live")},onClosedDays={nav.navigate("closedDays")},onSettings={nav.navigate("settings")},onLedger={goTab("todayLedger")},onAddAgent={nav.navigate("agentForm/0")},onAddCustomer={nav.navigate("addCustomerHome")},onAgentDashboard={nav.navigate("agentDashboard")},onCustomerDashboard={nav.navigate("customerDashboard")},onCommissionDetails={nav.navigate("commissionReview")},onAnalysis={nav.navigate("historical2d")},onBetterData={nav.navigate("betterData")},onNavigate={route->when(route){"home"->goTab("home");"agentDashboard"->nav.navigate("agentDashboard");"customerDashboard"->nav.navigate("customerDashboard");"closedDays"->nav.navigate("closedDays");"winning"->nav.navigate("winning");"settings"->nav.navigate("settings")}}) }}
        if (com.myanmar.ledger2d.BuildConfig.CHERRY_AI_PREVIEW) {
            composable("smartImport") {
                CompositionLocalProvider(LocalQuickEntryAction provides null) {
                    SmartEntryScreen(container,vm,smart.value){smart.value=null;nav.popBackStack()}
                }
            }
            composable("cherryAi") { cherryEntry ->
                val origin=com.myanmar.ledger2d.feature.cherryai.LocalCherryOrigin.current
                CompositionLocalProvider(LocalQuickEntryAction provides null) {
                    com.myanmar.ledger2d.core.design.LedgerTheme(
                        darkTheme = androidx.compose.foundation.isSystemInDarkTheme(), languageCode = language.code
                    ) {
                        com.myanmar.ledger2d.feature.cherryai.CherryAiScreen(
                            nativeRead = remember(container, language, vm) {
                                com.myanmar.ledger2d.feature.cherryai.CherryNativeRead(container) {
                                    com.myanmar.ledger2d.feature.cherryai.CherrySettingsSnapshot(
                                        language.code, language.defaultAgentId, language.defaultCustomerId,
                                        vm.historyUpdate.value, vm.lastHistoryRecovery,
                                    )
                                }
                            },
                            voucherVm = vm,
                            onImport = { target -> smart.value=target; nav.navigate("smartImport"){launchSingleTop=true} },
                            onHandoff = { destination -> nav.navigate(destination.route) { launchSingleTop = true } }
                        ) {
                            // An outgoing composition must never pop Home or another caller.
                            if(nav.currentBackStackEntry === cherryEntry){
                                val caller=nav.previousBackStackEntry
                                val fallback=caller==null || !nav.popBackStack()
                                if(fallback){
                                    nav.navigate("home"){
                                        popUpTo("cherryAi"){inclusive=true}
                                        launchSingleTop=true
                                    }
                                }
                                origin?.lastBack=when {
                                    nav.currentDestination?.route=="home" -> if(fallback)"home fallback" else "home"
                                    caller!=null && nav.currentBackStackEntry===caller -> "caller"
                                    else -> "unconfirmed"
                                }
                            }
                        }
                    }
                }
            }
        }
        composable("commissionReview"){CommissionReviewScreen(vm){nav.popBackStack()}}
        composable("betterData"){BetterDataScreen(container) { nav.popBackStack() }}
        composable("historical2d"){Historical2DTimelineScreen(container, {nav.popBackStack()}, {nav.navigate("settings")}, {nav.navigate("historical2dLegacy")})}
        composable("historical2dLegacy"){Historical2DAnalysisScreen(container, {nav.popBackStack()}, {nav.navigate("settings")})}
        composable("todayLedger"){TodayLedgerScreen(vm,{nav.popBackStack()},{route->when(route){"home"->goTab("home");"ledger"->goTab("todayLedger");"manage"->goTab("agents");"quick"->nav.navigate("quickEntry")}})}
        composable("quickEntry"){QuickEntryScreen(vm){nav.popBackStack()}}
        composable("agents"){AgentDashboardScreen(vm,{nav.popBackStack()},{},{nav.navigate("agentForm/0")},{feature->when(feature){"agentList"->nav.navigate("agentList");"statementJpeg"->nav.navigate("agentSettlementJpeg");"total"->nav.navigate("agentWorkspace/total");else->nav.navigate("agentScope/$feature")}})}
        composable("agentDashboard"){AgentDashboardScreen(vm,{nav.popBackStack()},{},{nav.navigate("agentForm/0")},{feature->when(feature){"agentList"->nav.navigate("agentList");"statementJpeg"->nav.navigate("agentSettlementJpeg");else->nav.navigate("agentWorkspace/$feature")}})}
        composable("agentWorkspace/{feature}",listOf(navArgument("feature"){type=NavType.StringType})){e->val feature=e.arguments!!.getString("feature") ?: "total";if(feature=="winning") WinningNumberScreen(vm,"view"){nav.popBackStack()} else AgentFeatureWorkspaceScreen(vm,feature,{nav.popBackStack()})}
        composable("agentList"){AgentListWorkspaceScreen(vm,{nav.popBackStack()},{nav.navigate("agentInfo/$it")},{nav.navigate("agentForm/0")})}
        composable("agentInfo/{id}",listOf(navArgument("id"){type=NavType.LongType})){e->
            AgentInformationScreen(vm,e.arguments!!.getLong("id"),
                {nav.popBackStack()},
                {nav.navigate("agentForm/$it")},
                {nav.navigate("report/agent/$it")},
                {nav.navigate("customerListForAgent/$it")})
        }
        composable("agentScope/{feature}",listOf(navArgument("feature"){type=NavType.StringType})){e->AgentScopeScreen(vm,e.arguments!!.getString("feature") ?: "total",{nav.popBackStack()}){feature,id->when(feature){"total"->if(id==-1L)nav.navigate("allAgentFeature/total") else nav.navigate("total/$id");"report"->if(id==-1L)nav.navigate("allAgentFeature/report") else nav.navigate("report/agent/$id");"closed"->if(id==-1L)nav.navigate("allAgentFeature/closed") else nav.navigate("closed/$id");"winning"->nav.navigate("winning/view");"limit"->if(id==-1L)nav.navigate("allAgentFeature/limit") else nav.navigate("agentLimit/$id")}}}
        composable("allAgentFeature/{feature}",listOf(navArgument("feature"){type=NavType.StringType})){e->AllAgentFeatureScreen(vm,e.arguments!!.getString("feature") ?: "total",{nav.popBackStack()})}
        composable("customerDashboard"){CustomerDashboardScreen(vm,{nav.popBackStack()},{},{feature->when(feature){"customerList"->nav.navigate("customerList");"statementJpeg"->nav.navigate("customerSettlementJpeg");else->nav.navigate("customerWorkspace/$feature")}})}
        composable("customerSettlementJpeg"){CustomerSettlementJpegScreen(vm){nav.popBackStack()}}
        composable("agentSettlementJpeg"){AgentSettlementJpegScreen(vm){nav.popBackStack()}}
        composable("customerList"){CustomerListWorkspaceScreen(vm,{nav.popBackStack()},{nav.navigate("customerInfo/$it")},{agentId->nav.navigate("customerForm/$agentId/0")})}
        composable("customerListForAgent/{agentId}",listOf(navArgument("agentId"){type=NavType.LongType})){e->
            CustomerListWorkspaceScreen(vm,
                {nav.popBackStack()},
                {nav.navigate("customerInfo/$it")},
                {agentId->nav.navigate("customerForm/$agentId/0")},
                initialAgentId=e.arguments!!.getLong("agentId"))
        }
        composable("customerInfo/{id}",listOf(navArgument("id"){type=NavType.LongType})){e->CustomerInformationScreen(vm,e.arguments!!.getLong("id"),{nav.popBackStack()}){agentId,id->nav.navigate("customerForm/$agentId/$id")}}
        composable("customerWorkspace/{feature}",listOf(navArgument("feature"){type=NavType.StringType})){e->val feature=e.arguments!!.getString("feature") ?: "history";if(feature=="winning") WinningNumberScreen(vm,"view"){nav.popBackStack()} else CustomerFeatureWorkspaceScreen(vm,feature,{nav.popBackStack()},{entryId->nav.navigate("betEdit/$entryId")},openVoucherPreview)}
        composable("customerScope/{feature}",listOf(navArgument("feature"){type=NavType.StringType})){e->CustomerScopeScreen(vm,e.arguments!!.getString("feature") ?: "history",{nav.popBackStack()}){feature,agentId,customerId->if(feature=="winning")nav.navigate("winning/view") else if(customerId==-1L)nav.navigate("allCustomerScope/$agentId/$feature") else when(feature){"history"->nav.navigate("betHistory/$customerId");"report"->nav.navigate("report/customer/$customerId");"analysis"->nav.navigate("analysis/$customerId");"digits"->nav.navigate("digitList/$agentId/$customerId");"commission"->nav.navigate("commission/$customerId")}}}
        composable("allCustomerScope/{agentId}/{feature}",listOf(navArgument("agentId"){type=NavType.LongType},navArgument("feature"){type=NavType.StringType})){e->AllCustomerScopeScreen(vm,e.arguments!!.getLong("agentId"),e.arguments!!.getString("feature") ?: "history",{nav.popBackStack()})}
        composable("addCustomerHome"){AddCustomerFromHomeScreen(vm,{nav.popBackStack()}){nav.navigate("customerForm/$it/0")}}
        composable("agentForm/{id}",listOf(navArgument("id"){type=NavType.LongType})){e->CompositionLocalProvider(LocalCherryOperationalChrome provides false) { AgentFormScreen(vm,e.arguments!!.getLong("id")){nav.popBackStack()} }}
        composable("customerForm/{agentId}/{id}",listOf(navArgument("agentId"){type=NavType.LongType},navArgument("id"){type=NavType.LongType})){e->CompositionLocalProvider(LocalCherryOperationalChrome provides false) { CustomerFormScreen(vm,e.arguments!!.getLong("id"),e.arguments!!.getLong("agentId")){nav.popBackStack()} }}
        composable("analysis/{id}",listOf(navArgument("id"){type=NavType.LongType})){e->AnalysisScreen(vm,e.arguments!!.getLong("id")){nav.popBackStack()}}
        composable("bet/{agentId}/{customerId}",listOf(navArgument("agentId"){type=NavType.LongType},navArgument("customerId"){type=NavType.LongType})){e->BettingScreen(vm,e.arguments!!.getLong("agentId"),e.arguments!!.getLong("customerId"),onBack={nav.popBackStack()})}
        composable("betHistory/{customerId}",listOf(navArgument("customerId"){type=NavType.LongType})){e->BetHistoryScreen(vm,e.arguments!!.getLong("customerId"),{nav.navigate("betEdit/${it.entry.id}")},{nav.popBackStack()}) { date, session, selectedIds ->
            openVoucherPreview(e.arguments!!.getLong("customerId"), date, session, selectedIds)
        }}
        composable(
            "voucherPreview/{customerId}/{date}/{session}",
            listOf(
                navArgument("customerId") { type = NavType.LongType },
                navArgument("date") { type = NavType.StringType },
                navArgument("session") { type = NavType.StringType },
            ),
        ) { entry ->
            val selectedIds = nav.previousBackStackEntry?.savedStateHandle
                ?.get<ArrayList<Long>>("voucherSelectedIds")
            val customerId = entry.arguments!!.getLong("customerId")
            val date = entry.arguments!!.getString("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val session = entry.arguments!!.getString("session")?.let { name ->
                DrawSession.entries.firstOrNull { it.name == name }
            }
            if (customerId > 0L && date != null && session != null && !selectedIds.isNullOrEmpty()) {
                VoucherPreviewScreen(vm, customerId, date, session, selectedIds) { nav.popBackStack() }
            } else {
                LaunchedEffect(Unit) { nav.popBackStack() }
            }
        }
        composable("betEdit/{entryId}",listOf(navArgument("entryId"){type=NavType.LongType})){e->val entryId=e.arguments!!.getLong("entryId");val entry by vm.betEntry(entryId).collectAsStateWithLifecycle(initialValue=null);entry?.let{BettingScreen(vm,it.entry.agentId,it.entry.customerId,onBack={nav.popBackStack()},entryId=entryId)}}
        composable("digitList/{agentId}/{customerId}",listOf(navArgument("agentId"){type=NavType.LongType},navArgument("customerId"){type=NavType.LongType})){e->DigitListScreen(vm,e.arguments!!.getLong("agentId"),e.arguments!!.getLong("customerId")){nav.popBackStack()}}
        composable("total/{agentId}",listOf(navArgument("agentId"){type=NavType.LongType})){e->TotalListScreen(vm,e.arguments!!.getLong("agentId")){nav.popBackStack()}}
        composable("closed/{agentId}",listOf(navArgument("agentId"){type=NavType.LongType})){e->ClosedNumberScreen(vm,e.arguments!!.getLong("agentId")){nav.popBackStack()}}
        composable("format"){FormatScreen{nav.popBackStack()}}
        composable("commission/{id}",listOf(navArgument("id"){type=NavType.LongType})){e->CommissionScreen(vm,e.arguments!!.getLong("id")){nav.popBackStack()}}
        composable("limit/{id}",listOf(navArgument("id"){type=NavType.LongType})){e->LimitScreen(vm,e.arguments!!.getLong("id")){nav.popBackStack()}}
        composable("agentLimit/{id}",listOf(navArgument("id"){type=NavType.LongType})){e->AgentLimitScreen(vm,e.arguments!!.getLong("id")){nav.popBackStack()}}
        composable("winning"){WinningHubScreen({ nav.navigate("winning/input") }, { nav.navigate("winning/view") }, { nav.popBackStack() })}
        composable("winning/input"){WinningNumberScreen(vm, "input"){nav.popBackStack()}}
        composable("winning/view"){WinningNumberScreen(vm, "view"){nav.popBackStack()}}
        composable("closedDays"){ClosedDayScreen(vm){nav.popBackStack()}}
        composable("settings"){SettingsScreen(vm) { nav.popBackStack() }}
        composable("winning/{scope}/{id}"){WinningNumberScreen(vm,"view"){nav.popBackStack()}}
        composable("report/{scope}/{id}"){e->val scope=e.arguments?.getString("scope")?:"agent";val id=e.arguments?.getString("id")?.toLongOrNull()?:0;ReportScreen(vm,scope,id){nav.popBackStack()}}
    }
    }
    }
}
