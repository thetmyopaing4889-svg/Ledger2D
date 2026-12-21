@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.animation.ExperimentalAnimationApi::class)
package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.feature.cherryai.CherryPage
import com.myanmar.ledger2d.feature.cherryai.CherryScreen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collect
import com.myanmar.ledger2d.core.database.*
import com.myanmar.ledger2d.core.design.*
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.repository.DirectEntryDraft
import com.myanmar.ledger2d.core.repository.DirectBatchPreview
import com.myanmar.ledger2d.core.repository.DirectDraftState
import com.myanmar.ledger2d.core.repository.historicalClosureHints
import com.myanmar.ledger2d.core.profile.ProfileKind
import com.myanmar.ledger2d.core.profile.ProfilePhotoChange
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

fun Long.mmk()="${NumberFormat.getIntegerInstance(Locale.US).format(this)} MMK"
fun LocalDate.displayDate(): String = format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
val LocalQuickEntryAction = compositionLocalOf<(() -> Unit)? > { null }
// Profile form destinations retain their approved header and canvas.
internal val LocalCherryOperationalChrome = compositionLocalOf { true }

fun inputFormatDisplay(value: String): String = when (value.uppercase()) {
    "COMBINATION" -> "အခွေ"
    "COMBINATION_DOUBLES" -> "အခွေပူး"
    "ROUND" -> "ပတ်သီး"
    "DOUBLES" -> "အပူး"
    "SIBLINGS" -> "ညီအကို"
    "POWER" -> "ပါဝါ"
    "ASTROLOGY" -> "နက္ခတ်"
    "HEAD" -> "ထိပ်စည်း"
    "TAIL" -> "နောက်ပိတ်"
    "EVEN_ODD" -> "စုံမ"
    "ODD_EVEN" -> "မစုံ"
    "EVEN_EVEN" -> "စုံစုံ"
    "ODD_ODD" -> "မမ"
    else -> "လက်ဖြင့်ထည့်သွင်းမှု"
}
fun transactionDisplayText(format: String, raw: String): String {
    val original = raw.trim()
    if (format.equals("MANUAL", ignoreCase = true)) return original
    // A Messenger paste can contain several individually labeled formats even
    // when a single quick-format chip was selected. Never add a misleading label.
    val explicitLabels = listOf(
        "အခွေပူး", "အခေပူး", "ခွေပူး", "ခေပူး", "အခွေ", "အခေ", "ခွေ", "ခေ",
        "ပတ်သီး", "ပတ်", "အပါ", "ပါ", "ပါဝါ", "Power", "နက္ခတ်", "နက်ခတ်",
        "အပူး", "ပူး", "ညီအကို", "ညီကို", "ထိပ်စည်း", "ထိပ်",
        "နောက်ပိတ်", "နောက်", "စုံမ", "မစုံ", "စုံစုံ", "မမ",
    )
    val reverseParser = com.myanmar.ledger2d.core.domain.BetParser()
    // A chip is only a fallback. Explicit labels and reverse commands win per line.
    // Keep each original Messenger line intact instead of assigning the fallback
    // chip to a different format that was explicitly typed in the same paste.
    return original.split("\n").joinToString("\n") { line ->
        val value = line.trim()
        if (value.isEmpty() ||
            explicitLabels.any { value.contains(it, ignoreCase = true) } ||
            reverseParser.isExplicitReverse(value)
        ) line
        else "${inputFormatDisplay(format)} $value"
    }
}
@Composable private fun UiText(my:String, en:String){ Text(if(LocalLanguage.current.code=="en") en else my) }
@Composable private fun BilingualText(text:String, modifier:Modifier=Modifier, primaryStyle:androidx.compose.ui.text.TextStyle=MaterialTheme.typography.titleMedium, secondaryStyle:androidx.compose.ui.text.TextStyle=MaterialTheme.typography.labelMedium, color:Color=MaterialTheme.colorScheme.onSurface){
    val language=LocalLanguage.current
    val titlePart=com.myanmar.ledger2d.core.design.UiLabelCatalog.preferredTitlePart(language.code, text)
    Text(language.translate(titlePart), modifier, style=primaryStyle, color=color)
}
@Composable fun AppScaffold(title:String,onBack:(()->Unit)?=null,action:(@Composable RowScope.() -> Unit)?=null,fab:(@Composable () -> Unit)?=null,includeQuickEntryFab:Boolean=true,boldTitle:Boolean=false,cherryPage:CherryPage?=null,content:@Composable (PaddingValues) -> Unit){
    OperationalScaffold(title,onBack,action,fab,content,null,includeQuickEntryFab,boldTitle,cherryPage)
}
@Composable fun OperationalScaffold(title:String,onBack:(()->Unit)?=null,action:(@Composable RowScope.() -> Unit)?=null,fab:(@Composable () -> Unit)?=null,content:@Composable (PaddingValues) -> Unit,bottomBar:(@Composable () -> Unit)?=null,includeQuickEntryFab:Boolean=true,boldTitle:Boolean=false,cherryPage:CherryPage?=null){
    val globalQuickEntry = LocalQuickEntryAction.current
    val quickEntry = globalQuickEntry.takeIf { includeQuickEntryFab }
    val premiumChrome = LocalCherryOperationalChrome.current
    val headerColor = if (premiumChrome) Color(0xFFFFF3F7) else Color.White
    val headerInk = if (premiumChrome) AppColors.PrimaryDeep else MaterialTheme.colorScheme.onBackground
    // One stable screen root. Bubble visibility does not replace the scaffold.
    Box(Modifier.fillMaxSize().then(if (premiumChrome) Modifier.cherryFinancialBackground() else Modifier)) {
        Scaffold(
            containerColor=if (premiumChrome) Color.Transparent else MaterialTheme.colorScheme.background,
            contentColor=MaterialTheme.colorScheme.onBackground,
            topBar={
                CenterAlignedTopAppBar(
                    colors=TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor=headerColor, scrolledContainerColor=headerColor, navigationIconContentColor=AppColors.PrimaryDeep, titleContentColor=if (premiumChrome) AppColors.PrimaryDeep else AppColors.Ink),
                    title={BilingualText(title, primaryStyle=if(boldTitle)
                        MaterialTheme.typography.titleLarge.copy(fontWeight=FontWeight.Bold)
                    else MaterialTheme.typography.titleLarge,
                        color=headerInk)},
                    navigationIcon={
                        Row(verticalAlignment=Alignment.CenterVertically){
                            if(onBack!=null)Cherry3DIconButton(onClick=onBack){
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription=LocalLanguage.current.translate("နောက်သို့"))
                            }
                            cherryPage?.let { com.myanmar.ledger2d.feature.cherryai.CherryPageEntry(it) }
                        }
                    },
                    actions={
                        action?.invoke(this)
                        if (quickEntry != null) Spacer(Modifier.width(QuickEntryBubbleHeaderSlot))
                    }
                )
            },
            floatingActionButton={fab?.invoke()},
            bottomBar={bottomBar?.invoke()},
            content={padding->AnimatedVisibility(visible=true,enter=fadeIn(tween(AppMotion.Medium))+slideInVertically(tween(AppMotion.Medium)){it/12}){content(padding)}}
        )
        if (quickEntry != null) QuickEntryFab(quickEntry, Modifier.matchParentSize())
    }
}
@Composable private fun DarkStatusBarsEffect(){
    val view=LocalView.current
    DisposableEffect(view){
        val window=(view.context as? android.app.Activity)?.window
        val controller=window?.let{androidx.core.view.WindowCompat.getInsetsController(it,it.decorView)}
        controller?.isAppearanceLightStatusBars=false
        onDispose{controller?.isAppearanceLightStatusBars=true}
    }
}
@Composable fun HomeScreen(vm:LedgerViewModel,onQuickEntry:()->Unit,onAgents:()->Unit,onWinning:()->Unit,onLive:()->Unit,onClosedDays:()->Unit,onSettings:()->Unit,onLedger:()->Unit,onAddAgent:()->Unit,onAddCustomer:()->Unit,onAgentDashboard:()->Unit,onCustomerDashboard:()->Unit,onCommissionDetails:()->Unit,onAnalysis:()->Unit,onBetterData:()->Unit,onNavigate:(String)->Unit={} ){
    val l=LocalLanguage.current
    val agents by vm.agents.collectAsStateWithLifecycle()
    DarkStatusBarsEffect()
    val revision by vm.revision.collectAsStateWithLifecycle()
    val today=DeviceCalendar.today()
    val customerCount by produceState(0, agents, revision) { value=agents.sumOf { vm.customers(it.id).first().size } }
    // Give the illustrated header enough breathing room for title, tagline,
    // and the real date; Build 1826's 172dp/36dp stack hid the date.
    val heroHeight=((LocalConfiguration.current.screenWidthDp*.53f).dp - 10.dp).coerceIn(184.dp,208.dp)
    val sheetOverlap=24.dp
    Scaffold(
        containerColor=Color(0xFFFCEEF3),
        contentWindowInsets=WindowInsets(0,0,0,0),
        bottomBar={HomeBottomBar(onAgentDashboard,onCustomerDashboard,onQuickEntry,onClosedDays,onWinning)},
        // Scaffold lays out the floating button outside the NavigationBar's
        // clipping/measurement bounds, then draws it above the bar.
        floatingActionButton={
            QuickCenterFab(onQuickEntry, Modifier.offset(y=60.dp))
        },
        floatingActionButtonPosition=FabPosition.Center,
    ){p->
        BoxWithConstraints(Modifier.fillMaxSize().padding(p)) {
            // Keep the original header, live, weekly grid and both 76dp feature rows.
            // Reserve the real visible height (above NavigationBar), not an infinite scroll.
            Box(Modifier.fillMaxSize()) {
                HomeHeader(today,onSettings,Modifier.align(Alignment.TopCenter),heroHeight)
                Box(
                    Modifier.fillMaxWidth().padding(top=heroHeight-sheetOverlap)
                        .height(this@BoxWithConstraints.maxHeight-(heroHeight-sheetOverlap))
                        .clip(RoundedCornerShape(topStart=30.dp,topEnd=30.dp))
                        .background(Brush.verticalGradient(listOf(
                            Color(0xFFF6DCE5), Color(0xFFF9E3EB), Color(0xFFFCEEF3)
                        )))
                ) {
                    // Actual frosted layers need a visible soft backdrop.
                    // Apply blur ONLY to two tiny, static brand silhouettes;
                    // never blur scrolling text, result digits or the whole UI.
                    HomeCherryWatermarks(Modifier.matchParentSize())
                    Column(
                        Modifier.fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start=14.dp,end=14.dp,top=18.dp,bottom=18.dp),
                        verticalArrangement=Arrangement.spacedBy(8.dp),
                    ) {
                        HomeLiveAndSummary(agents.size,customerCount,onLive,onWinning)
                        HomeWeeklyResults(vm)
                        HomeCommissionCard(vm, onCommissionDetails)
                        HomeQuickActionsRow(onAddAgent, onAddCustomer, onAnalysis, onBetterData)
                        HomeFooter()
                    }
                }
            }
        }
    }
}

@Composable private fun HomeHeader(
    today: LocalDate,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 188.dp,
) {
    val l = LocalLanguage.current
    val dateText = today.format(
        java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)
    )
    // Keep the original illustrated header as a background asset. Header
    // controls, legible branding and the display-only date are real Compose UI.
    // NO rounded bottom crop: the overlapping sheet owns the only corner.
    Box(modifier.fillMaxWidth().height(height)) {
        Image(
            painter = painterResource(com.myanmar.ledger2d.R.drawable.cherry_header_art),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(listOf(
                    Color(0xFF210612).copy(alpha = .12f),
                    Color.Transparent,
                    Color(0xFF270514).copy(alpha = .08f),
                ))
            )
        )
        // Decorative animation stays clipped to the illustrated header.
        HomeDriftingPetals(Modifier.matchParentSize())
        Column(
            modifier = Modifier.fillMaxWidth().statusBarsPadding()
                .padding(top = 17.dp, start = 47.dp, end = 47.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                "Cherry 2D",
                color = Color.White,
                fontSize = 28.sp,
                lineHeight = 33.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1, softWrap = false,
            )
            Text(
                l.text("မြန်မာ 2D ဒိုင်များအတွက်", "For Myanmar 2D Agents"),
                color = Color(0xFFFFDCE8),
                fontSize = 12.sp, lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                dateText,
                color = Color.White.copy(alpha = .88f),
                fontSize = 11.sp, lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1, softWrap = false,
            )
        }
        com.myanmar.ledger2d.feature.cherryai.CherryAiHomeEntry(
            Modifier.align(Alignment.TopStart).height(height - 24.dp).statusBarsPadding().padding(top = 2.dp, start = 4.dp)
        )
        // A working More/Settings control. No fake notification badge,
        // no large white gear covering the cherry blossom artwork.
        IconButton(
            onClick = onSettings,
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding()
                .padding(top = 2.dp, end = 9.dp)
                .size(48.dp),
        ) {
            Icon(
                Icons.Default.MoreHoriz,
                contentDescription = l.translate("ဆက်တင်များ"),
                tint = Color(0xFFFFE6EF),
                modifier = Modifier.size(23.dp),
            )
        }
    }
}

/** Faint cherry motifs with soft radial halos; no blur-layer rectangles. */
@Composable private fun HomeCherryWatermarks(modifier: Modifier = Modifier) {
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val upper = Offset(w*.82f,h*.23f)
            val lower = Offset(w*.08f,h*.80f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0x2FD94D82),Color.Transparent),
                    center=upper,radius=w*.50f),
                radius=w*.50f,center=upper
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0x21C73366),Color.Transparent),
                    center=lower,radius=w*.46f),
                radius=w*.46f,center=lower
            )
        }
        Image(
            painter=painterResource(com.myanmar.ledger2d.R.drawable.ic_cherry_mark),
            contentDescription=null,
            modifier=Modifier.align(Alignment.TopEnd)
                .offset(x=34.dp,y=72.dp).size(195.dp),
            alpha=.09f,
        )
        Image(
            painter=painterResource(com.myanmar.ledger2d.R.drawable.ic_cherry_mark),
            contentDescription=null,
            modifier=Modifier.align(Alignment.BottomStart)
                .offset(x=(-45).dp,y=(-93).dp).size(176.dp),
            alpha=.08f,
        )
    }
}

@Composable private fun CherryBrandMark(modifier:Modifier){
    Image(painterResource(com.myanmar.ledger2d.R.drawable.ic_cherry_mark),"Cherry 2D",modifier,contentScale=ContentScale.Fit)
}

@Composable private fun HomeLiveAndSummary(
    agentCount: Int, customerCount: Int, onLive: () -> Unit, onResults: () -> Unit,
) {
    val l = LocalLanguage.current
    val compact = LocalConfiguration.current.screenWidthDp < 360
    // Animate only this tiny indicator; the wave image is a static resource.
    val pulse = rememberInfiniteTransition(label = "homeLiveGlow")
    val liveGlowAlpha by pulse.animateFloat(
        initialValue = .78f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(1700), repeatMode = RepeatMode.Reverse),
        label = "homeLiveGlowAlpha",
    )
    val (liveInteraction, liveScale) = rememberHomePressScale("liveCard")
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ElevatedCard(
            onClick = onLive,
            interactionSource = liveInteraction,
            modifier = Modifier.weight(1.35f).height(88.dp)
                .shadow(
                    12.dp, RoundedCornerShape(23.dp),
                    ambientColor = Color(0x66B71C1C), spotColor = Color(0x66B71C1C)
                )
                .graphicsLayer { scaleX = liveScale; scaleY = liveScale },
            shape = RoundedCornerShape(23.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = Color.Transparent),
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
        ) {
            Box(
                Modifier.fillMaxSize()
                    .clip(RoundedCornerShape(23.dp))
                    .drawWithContent {
                        drawContent()
                        // Beveled highlight follows the rounded glass edge, not a rectangle.
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xCCFFFFFF),
                                    Color(0x66FFFFFF),
                                    Color(0x1AFFFFFF),
                                ),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height),
                            ),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(23.dp.toPx()),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
            ) {
                // Exact Gemini Liquid Silk artwork: no hand-drawn ribbons or disks.
                Image(
                    painter = painterResource(com.myanmar.ledger2d.R.drawable.bg_live_wave),
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(Modifier.matchParentSize().background(
                    Brush.horizontalGradient(listOf(
                        Color(0x440F0010), Color(0x1C36001B), Color(0x360F0010)
                    ))
                ))
                // Acrylic sheen stays over the silk, below all labels and controls.
                Box(Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0f to Color(0x22FFFFFF),
                        .40f to Color.Transparent,
                        1f to Color.Transparent,
                    )
                ))
                // Rare light sweep; already clipped to the 2D LIVE card.
                HomeLiveLightSweep(Modifier.matchParentSize())
                Row(
                    Modifier.fillMaxSize().padding(horizontal = if (compact) 8.dp else 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
                ) {
                    // A border-free glowing live indicator, not a white outline ring.
                    Canvas(Modifier.size(if (compact) 31.dp else 40.dp).graphicsLayer { alpha = liveGlowAlpha }) {
                        val mid = Offset(size.width * .5f, size.height * .5f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                0f to Color.White,
                                .19f to Color(0xFFFFF5FA),
                                .40f to Color(0xFFFFA7C9),
                                .72f to Color(0x88FF4E93),
                                1f to Color.Transparent,
                                center = mid, radius = size.minDimension * .50f
                            ),
                            radius = size.minDimension * .50f,
                            center = mid,
                        )
                        drawCircle(
                            color = Color(0xFFFFFAFD),
                            radius = size.minDimension * .19f,
                            center = mid,
                        )
                    }
                    Text(
                        "2D LIVE",
                        fontSize = if (compact) 16.sp else 19.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1, softWrap = false,
                    )
                }
            }
        }
        HomeCountCard(
            Icons.Default.Person, l.translate("ဒိုင်"), agentCount,
            AppColors.PrimaryDeep, Modifier.weight(.95f),
        )
        HomeCountCard(
            Icons.Default.People, l.translate("ထိုးသား"), customerCount,
            AppColors.Secondary, Modifier.weight(.95f),
        )
    }
}

@Composable private fun HomeCountCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String, value: Int, iconTint: Color, modifier: Modifier,
) {
    // One painted glass surface: no nested Material3 Surface behind the count.
    Box(
        modifier.height(88.dp)
            .homeRubyShadow(radius = 23.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(Color(0xEBFFFFFF))
            .border(1.5.dp, Color.White, RoundedCornerShape(23.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth().background(Color.Transparent)
                .padding(horizontal = 7.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                label, style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp, fontWeight = FontWeight.Bold,
                color = AppColors.Ink, maxLines = 1,
                overflow = TextOverflow.Ellipsis, softWrap = false,
            )
            Row(
                Modifier.padding(top = 5.dp).background(Color.Transparent),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    Modifier.size(24.dp)
                        .background(Color(0xFFFFE5EE), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = iconTint, modifier = Modifier.size(14.dp))
                }
                Text(
                    rememberHomeRollingCount(value).toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    color = AppColors.PrimaryDeep,
                    maxLines = 1, softWrap = false,
                )
            }
        }
    }
}

@Composable private fun HomeWeeklyResults(vm:LedgerViewModel,modifier:Modifier=Modifier){
    val l=LocalLanguage.current
    val winners by vm.winners.collectAsStateWithLifecycle(); val history by vm.historyResults.collectAsStateWithLifecycle(); val closedDays by vm.closedDays.collectAsStateWithLifecycle()
    val recoveredDaily by vm.dailyResults.collectAsStateWithLifecycle()
    val recoveryLocks by vm.historyManualLocks.collectAsStateWithLifecycle()
    val displayToday=java.time.LocalDate.now(java.time.ZoneId.of("Asia/Yangon"))
    val projection = remember(history, recoveredDaily, winners, recoveryLocks, closedDays, displayToday) {
        projectHomeWeeklyResults(history, recoveredDaily, winners, recoveryLocks,
            closedDays.map { it.date }.toSet(), displayToday)
    }
    val currentMonday=DeviceCalendar.today().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)); var weekOffset by remember{mutableIntStateOf(0)}; val monday=currentMonday.plusWeeks(weekOffset.toLong())
    val winnerMap = projection.winners; val closedSet = projection.closed; val revision by vm.revision.collectAsStateWithLifecycle()
    var selectedDraw by remember { mutableStateOf<Pair<LocalDate, DrawSession>?>(null) }
    val weekEnd=monday.plusDays(4); val weekLabel="${monday.format(java.time.format.DateTimeFormatter.ofPattern("d MMM",Locale.ENGLISH))} – ${weekEnd.format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy",Locale.ENGLISH))}"
    // Draw the transparent weekly grid on one glass pane, not a nested Card surface.
    Box(
        modifier.fillMaxWidth()
            .pointerInput(Unit) {
                var distance = 0f
                detectDragGestures(
                    onDragStart = { distance = 0f },
                    onDrag = { change, amount -> change.consume(); distance += amount.x },
                    onDragEnd = { if (kotlin.math.abs(distance) > 72f) weekOffset += if (distance < 0) 1 else -1 },
                )
            }
            .homeRubyShadow(radius = 24.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xEBFFFFFF))
            .border(1.5.dp, Color.White, RoundedCornerShape(24.dp)),
    ) {
        Column(Modifier.background(Color.Transparent).padding(horizontal=10.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Surface(Modifier.size(42.dp),shape=CircleShape,color=AppColors.Blush){Icon(Icons.Default.BarChart,null,tint=AppColors.PrimaryDeep,modifier=Modifier.padding(9.dp))};Column(Modifier.weight(1f).padding(start=8.dp)){Text(l.translate("အပတ်စဉ် ရလဒ်အချက်အလက်"),style=HomeTypography.weeklyHeading(l.code),color=AppColors.Ink);Text(weekLabel,style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold,color=AppColors.PrimaryDeep)};HomeWeekArrows({weekOffset--},{weekOffset++})}
            AnimatedContent(targetState=monday,transitionSpec={val forward=targetState.isAfter(initialState);(slideInHorizontally(tween(260)){if(forward)it else -it}+fadeIn(tween(180))) togetherWith(slideOutHorizontally(tween(260)){if(forward)-it else it}+fadeOut(tween(180)))},label="weekly-page"){pageMonday->HomeWeeklyPage(pageMonday,winnerMap,closedSet){date,session->selectedDraw=date to session}}
        }
    }
    selectedDraw?.let { (date, session) ->
        val closed = date in closedSet
        val visibleWinner = projection.visibleWinner(date,session)
        HomeWeeklyQuickSummaryDialog(vm, date, session, visibleWinner, closed, revision) {
            selectedDraw = null
        }
    }
}

@Composable private fun HomeWeekArrows(onPrev:()->Unit,onNext:()->Unit){Surface(shape=RoundedCornerShape(22.dp),color=Color.White.copy(alpha=.70f),border=BorderStroke(1.dp,Color.White.copy(alpha=.95f)),shadowElevation=3.dp){Row(verticalAlignment=Alignment.CenterVertically){HomeWeekArrow(Icons.Default.ChevronLeft,onPrev);Box(Modifier.size(1.dp,18.dp).background(AppColors.Stone.copy(alpha=.8f)));HomeWeekArrow(Icons.Default.ChevronRight,onNext)}}}
@Composable private fun HomeWeekArrow(icon:androidx.compose.ui.graphics.vector.ImageVector,onClick:()->Unit){
    val (interaction, scale) = rememberHomePressScale("homeWeekArrow")
    Box(Modifier.size(38.dp).clickable(interactionSource=interaction, indication=null, onClick=onClick),
        contentAlignment=Alignment.Center) {
        Icon(icon,null,tint=AppColors.PrimaryDeep,modifier=Modifier.size(22.dp).graphicsLayer { scaleX=scale; scaleY=scale })
    }
}

@Composable private fun HomeWeeklyPage(monday:LocalDate,winnerMap:Map<Pair<LocalDate,DrawSession>,String>,closedSet:Set<LocalDate>,onSelect:(LocalDate,DrawSession)->Unit){
    val l=LocalLanguage.current
    val today=DeviceCalendar.today()
    val dates=(0L..4L).map(monday::plusDays); val dateFormat=java.time.format.DateTimeFormatter.ofPattern("d",Locale.ENGLISH)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(38.dp),verticalAlignment=Alignment.CenterVertically){
            Spacer(Modifier.width(48.dp))
            dates.forEach { date ->
                Column(Modifier.weight(1f).fillMaxHeight().background(if(date==today) Color(0xFFFFF1F6) else Color.Transparent).border(1.dp,AppColors.Stone.copy(alpha=.35f)),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                    Row(horizontalArrangement=Arrangement.spacedBy(2.dp),verticalAlignment=Alignment.CenterVertically){Text(date.format(dateFormat),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Black,color=if(date==today) AppColors.PrimaryDeep else AppColors.Ink);Text(date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT,Locale.ENGLISH),style=MaterialTheme.typography.labelSmall,color=if(date==today) AppColors.Primary else MaterialTheme.colorScheme.onSurfaceVariant)}
                    Box(Modifier.padding(top=1.dp).size(4.dp).background(if(date==today) AppColors.Primary else Color.Transparent,CircleShape))
                }
            }
        }
        listOf(DrawSession.MORNING,DrawSession.EVENING).forEach { session ->
            Row(Modifier.fillMaxWidth().height(56.dp),verticalAlignment=Alignment.CenterVertically){
                Text(l.translate(if(session == DrawSession.MORNING) "မနက်" else "ညနေ"),Modifier.width(48.dp).padding(start=2.dp),style=HomeTypography.drawLabel(l.code),maxLines=1,softWrap=false)
                dates.forEach { date ->
                    val digit=winnerMap[date to session] ?: "--"; val shown=if(date in closedSet) l.translate("ပိတ်") else digit
                    val morning=session == DrawSession.MORNING
                    val digitColor=when { date in closedSet -> AppColors.PrimaryDeep; digit=="--" -> MaterialTheme.colorScheme.onSurfaceVariant; morning -> AppColors.Primary; else -> AppColors.Ink }
                    val (digitInteraction, digitScale) = rememberHomePressScale("weeklyDigit")
                    Box(Modifier.weight(1f).fillMaxHeight().background(if(date==today) Color(0xFFFFF3F7) else Color.Transparent).border(1.dp,AppColors.Stone.copy(alpha=.35f)).clickable(interactionSource=digitInteraction,indication=null){onSelect(date,session)},contentAlignment=Alignment.Center){
                        Box(Modifier.size(40.dp).graphicsLayer { scaleX=digitScale; scaleY=digitScale }, contentAlignment=Alignment.Center) {
                            Canvas(Modifier.matchParentSize()) {
                                val radius=size.minDimension/2f-1.dp.toPx()
                                // Match the original Nov 6 Home screen precisely:
                                // completed AM: light-pink filled circle and red digits;
                                // completed PM: white circle and black digits;
                                // pending: neutral grey; today's pending: rose outline.
                                val isPending = digit=="--" && date !in closedSet
                                val isTodayPending = date==today && isPending
                                val dayTint=when {
                                    date in closedSet -> Color(0xFFFFE1EA)
                                    isPending -> Color(0xFFF3F0F1)
                                    morning -> Color(0xFFFFF0F5)
                                    else -> Color.White
                                }
                                drawCircle(dayTint,radius=radius)
                                if(!isPending && date !in closedSet) {
                                    drawCircle(
                                        Brush.radialGradient(
                                            listOf(Color(0x55FFFFFF), Color.Transparent),
                                            center=Offset(size.width*.29f,size.height*.24f),
                                            radius=size.minDimension*.72f),
                                        radius=radius)
                                }
                                drawCircle(
                                    if(isTodayPending) Color(0xFFEA93B0)
                                    else if(isPending) Color(0x2FC2185B)
                                    else if(morning) Color(0x21F4A2BF)
                                    else Color(0x4CE7CAD6),
                                    radius=radius,style=Stroke(width=1.dp.toPx()))
                            }
                            Text(shown,style=if(shown.length>2) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Black,color=digitColor,maxLines=1,softWrap=false,textAlign=TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun HomeBottomBar(
    onAgentDashboard: () -> Unit,
    onCustomerDashboard: () -> Unit,
    onQuickEntry: () -> Unit,
    onClosedDays: () -> Unit,
    onWinning: () -> Unit,
) {
    val l = LocalLanguage.current
    // One frosted Surface, one rounded edge: no separate rounded Box behind NavigationBar.
    // The glass gradient is on NavigationBar itself; no secondary dock wrapper.
    val barShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    NavigationBar(
        modifier = Modifier.fillMaxWidth()
            .homeRubyShadow(
                radius = 26.dp, blur = 12.dp, offsetY = (-4).dp,
                tint = Color(0x26880E4F),
            )
            .clip(barShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF5FFFFFF), Color(0xFFFCE8F0))
                ), barShape
            )
            .border(1.5.dp, Color.White, barShape),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
    ) {
        HomeNavItem(l.translate("ဒိုင်"), Icons.Default.Store, onAgentDashboard)
        HomeNavItem(l.translate("ထိုးသား"), Icons.Default.People, onCustomerDashboard)
        NavigationBarItem(
            selected = false, onClick = onQuickEntry,
            colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
            icon = { Spacer(Modifier.size(42.dp)) },
            label = {
                Text(l.translate("အမြန်"), maxLines = 1, softWrap = false,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold, color = AppColors.PrimaryDeep)
            },
        )
        HomeNavItem(l.translate("ပိတ်"), Icons.Default.EventBusy, onClosedDays)
        HomeNavItem(l.translate("ရလဒ်"), Icons.Default.EmojiEvents, onWinning)
    }
}
@Composable private fun RowScope.HomeNavItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    // No destination is selected on Home. Give a real pressed tab
    // a soft-pink pill, rather than claiming a destination is active.
    val tabInteraction = remember { MutableInteractionSource() }
    val tabPressed by tabInteraction.collectIsPressedAsState()
    val iconShape = if (tabPressed) RoundedCornerShape(17.dp) else CircleShape
    NavigationBarItem(
        selected = false,
        onClick = onClick,
        interactionSource = tabInteraction,
        colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
        icon = {
            Box(
                Modifier.size(42.dp)
                    // Press feedback is translucent; no circular halo shadows.
                    .background(
                        if (tabPressed) Color(0x40D81B60) else Color(0x28FFFFFF),
                        iconShape
                    )
                    .border(1.dp, Color(0x95FFFFFF), iconShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null,
                    tint = AppColors.PrimaryDeep, modifier = Modifier.size(22.dp))
            }
        },
        label = {
            Text(label, maxLines = 1, softWrap = false,
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.PrimaryDeep)
        },
    )
}

/**
 * A glass sphere with curved specular reflection and edge depth; unlike a
 * one-pass flat radial-gradient disk, this is rendered in stacked optical
 * layers. The FAB stays in Scaffold's floating layer to avoid nav clipping.
 */
@Composable private fun QuickCenterFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (interaction, scale) = rememberHomePressScale("quickFab")
    // Keep this in Scaffold's FAB layer so neither the bottom bar nor card clips it.
    Box(modifier.size(82.dp), contentAlignment = Alignment.Center) {
        // Offset, diffused colored halo physically separates the ruby sphere
        // from the lower frosted navigation glass.
        Box(
            Modifier.offset(y = 7.dp).size(72.dp)
                .shadow(
                    16.dp, CircleShape,
                    ambientColor = Color(0x77D81B60), spotColor = Color(0x77D81B60)
                )
                // Near-clear host is enough for the shadow; an opaque extra disk
                // caused the pink/white sticker halo in Build 1832.
                .background(Color(0x15D81B60), CircleShape)
        )
        Surface(
            onClick = onClick,
            interactionSource = interaction,
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color(0x80FFFFFF)),
            shadowElevation = 0.dp,
            modifier = Modifier.size(78.dp).graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        ) {
            // Already-3D Gemini artwork; circular crop removes all JPEG white corners.
            Image(
                painter = painterResource(com.myanmar.ledger2d.R.drawable.btn_cherry_orb),
                contentDescription = LocalLanguage.current.translate("အမြန်စာရင်းသွင်းရန်"),
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer { scaleX = 1.13f; scaleY = 1.13f }
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        }
        HomeOrbBubbles(Modifier.size(74.dp).clip(CircleShape))
    }
}

@Composable private fun HomeMetric(label:String,value:String,modifier:Modifier=Modifier)=Surface(modifier,color=MaterialTheme.colorScheme.surface.copy(alpha=.72f),shape=MaterialTheme.shapes.medium){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){Text(label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(value,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}}
/**
 * KBZPay-style four-across icon shortcuts. Keeping the icon and label in one
 * touch target frees a whole 76dp card row for the Home commission summary.
 */
@Composable private fun HomeQuickActionsRow(onAddAgent: () -> Unit, onAddCustomer: () -> Unit, onAnalysis: () -> Unit, onBetterData: () -> Unit) {
    val language = LocalLanguage.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        HomeQuickAction(
            Icons.Default.PersonAdd,
            language.translate("ဒိုင်အသစ်"),
            onClick = onAddAgent,
            modifier = Modifier.weight(1f),
        )
        HomeQuickAction(
            Icons.Default.GroupAdd,
            language.translate("ထိုးသားအသစ်"),
            onClick = onAddCustomer,
            modifier = Modifier.weight(1f),
        )
        HomeQuickAction(
            Icons.Default.PieChart,
            "2D Analysis",
            onClick = onAnalysis,
            modifier = Modifier.weight(1f),
        )
        HomeQuickAction(
            Icons.Default.Storage,
            "Better Data",
            onClick = onBetterData,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable private fun HomeQuickAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    comingSoon: Boolean = false,
) {
    val (pressInteraction, pressScale) = rememberHomePressScale("homeQuickAction")
    val tapModifier = if (onClick == null) Modifier else Modifier.clickable(
        interactionSource = pressInteraction,
        indication = null, // Only the round icon sinks in; no rectangular stock ripple.
        onClick = onClick,
    )
    Column(
        modifier.then(tapModifier).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.size(45.dp).graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                },
                shape = CircleShape,
                color = Color(0xFFFEEDF3),
                border = BorderStroke(1.dp, Color.White.copy(alpha = .95f)),
                shadowElevation = 3.dp,
            ) {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(
                            Color.White.copy(alpha = .78f), Color(0xFFFFDDE9).copy(alpha = .32f),
                        ))
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = AppColors.PrimaryDeep, modifier = Modifier.size(23.dp))
                }
            }
            if (comingSoon) {
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp),
                    shape = RoundedCornerShape(5.dp),
                    color = AppColors.PrimaryDeep,
                ) {
                    Text(
                        if (LocalLanguage.current.code == "en") "Soon" else "မကြာမီ",
                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
                        style = HomeTypography.comingSoon(LocalLanguage.current.code),
                        color = Color.White,
                    )
                }
            }
        }
        Text(
            label,
            modifier = Modifier.fillMaxWidth().heightIn(min = 30.dp),
            style = HomeTypography.quickAction(LocalLanguage.current.code),
            color = AppColors.Ink,
            maxLines = 3, textAlign = TextAlign.Center,
        )
    }
}
@Composable private fun HomeFooter(){
    // Pull the footer above the Ruby button's floating footprint.
    Row(Modifier.fillMaxWidth().offset(y=(-20).dp).padding(top=2.dp,bottom=2.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
        CherryBrandMark(Modifier.size(15.dp))
        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("Cherry 2D • မြန်မာ 2D ဒိုင်များအတွက်", "Cherry 2D • For Myanmar 2D Agents"),Modifier.padding(start=6.dp),style=HomeTypography.footer(LocalLanguage.current.code),color=Color(0xFFB98DA0),maxLines=2,softWrap=true,textAlign=TextAlign.Center)
    }
}
@Composable fun QuickEntryScreen(vm: LedgerViewModel, onBack: () -> Unit) {
    BettingScreen(vm, 0L, 0L, onBack = onBack, quickEntry = true)
}
@Composable fun AgentListScreen(vm:LedgerViewModel,onAgent:(Long)->Unit,onAdd:()->Unit,onEdit:(Long)->Unit,onWinning:()->Unit,onClosedDays:()->Unit,onSettings:()->Unit){
    val agents by vm.agents.collectAsStateWithLifecycle()
    AppScaffold(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်များ"), action={
        Cherry3DIconButton(onClick=onSettings){Icon(Icons.Default.Settings, "ဆက်တင်များ")}
    }, fab={Cherry3DActionButton(onClick=onAdd, modifier=Modifier.padding(horizontal=8.dp, vertical=8.dp)){Icon(Icons.Default.Add, null);Spacer(Modifier.width(8.dp));Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်အသစ်ထည့်ရန်"), style=MaterialTheme.typography.labelLarge)}}){padding->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding=PaddingValues(horizontal=16.dp, vertical=10.dp), verticalArrangement=Arrangement.spacedBy(14.dp)){
            item{Column(Modifier.padding(horizontal=4.dp)){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("လုပ်ငန်းအခြေအနေ"), style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.Bold);Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်များနှင့် စာရင်းများကို စီမံပါ"), style=MaterialTheme.typography.bodyMedium, color=MaterialTheme.colorScheme.onSurfaceVariant)}}
            if(agents.isEmpty()) item{Surface(color=MaterialTheme.colorScheme.surface, shape=MaterialTheme.shapes.large, tonalElevation=2.dp){EmptyState(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်မရှိသေးပါ"), "အောက်က ခလုတ်ကိုနှိပ်၍ ပထမဆုံးဒိုင်ကို စတင်ထည့်ပါ")}} else {
                item{Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်စာရင်း"), style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold)}
                items(agents,key={it.id}){agent->ElevatedCard(onClick={onAgent(agent.id)}, modifier=Modifier.fillMaxWidth(), shape=MaterialTheme.shapes.large){ListItem(headlineContent={Text(agent.name,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)}, supportingContent={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("နှုန်းထား ${agent.rate}", "Rate: ${agent.rate}x") + if(agent.phone.isNotBlank()) "  •  ${agent.phone}" else "",style=MaterialTheme.typography.bodySmall)}, leadingContent={CherryProfileAvatar(vm.profilePhotos,ProfileKind.AGENT,agent.id,Modifier.size(42.dp))}, trailingContent={Cherry3DIconButton({onEdit(agent.id)}){Icon(Icons.Default.Edit, "ပြင်မည်")}})}}
            }
            item{Spacer(Modifier.height(84.dp))}
        }
    }
}
@Composable fun EmptyState(title:String,subtitle:String){Column(Modifier.fillMaxWidth().padding(vertical=52.dp),horizontalAlignment=Alignment.CenterHorizontally){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(title),style=MaterialTheme.typography.headlineSmall,textAlign=TextAlign.Center);Spacer(Modifier.height(8.dp));Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(subtitle),color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=TextAlign.Center)}}
@Composable
fun AgentFormScreen(vm:LedgerViewModel,id:Long,onBack:()->Unit){
    val existing by vm.agent(id).collectAsState(initial=null)
    val revision by vm.revision.collectAsStateWithLifecycle()
    val active=remember { com.myanmar.ledger2d.core.domain.DrawRatePolicy.currentSession(LocalDateTime.now()) }
    val activeRate by produceState<Long?>(null,id,revision) {
        value=if(id>0)vm.agentRateForDraw(id,active.date,active.session)else null
    }
    var saveError by rememberSaveable(id){mutableStateOf("")}
    var name by rememberSaveable(id){mutableStateOf("")}
    var address by rememberSaveable(id){mutableStateOf("")}
    var phone by rememberSaveable(id){mutableStateOf("")}
    var rate by rememberSaveable(id){mutableStateOf("")}
    var remark by rememberSaveable(id){mutableStateOf("")}
    var mode by rememberSaveable(id){mutableStateOf("FORWARD")}
    var effectiveDateText by rememberSaveable(id){mutableStateOf(active.date.toString())}
    var effectiveSession by rememberSaveable(id){mutableStateOf(active.session)}
    var pendingRateChange by rememberSaveable(id){mutableStateOf(false)}
    var selectedPhoto by rememberSaveable(id){mutableStateOf<String?>(null)}
    var photoRemoved by rememberSaveable(id){mutableStateOf(false)}
    var saving by remember(id){mutableStateOf(false)}
    var picking by remember { mutableStateOf(false) }
    var cropOpen by rememberSaveable(id) { mutableStateOf(false) }
    val photoScope=rememberCoroutineScope()
    val draftKey=remember(id){vm.profilePhotos.draftToken(ProfileKind.AGENT,id)}
    LaunchedEffect(draftKey) {
        if (!photoRemoved && (selectedPhoto == null || !vm.profilePhotos.hasDraft(selectedPhoto!!)) &&
            vm.profilePhotos.hasDraft(draftKey)) selectedPhoto=draftKey
        else if (selectedPhoto != null && !vm.profilePhotos.hasDraft(selectedPhoto!!)) selectedPhoto=null
        if (vm.profilePhotos.hasStaged(draftKey)) cropOpen=true
    }
    fun cancelForm(){
        // Navigation disposes the composable scope; delete before leaving.
        vm.profilePhotos.discardDraft(draftKey)
        onBack()
    }
    val picker=androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri->
        if(uri!=null) photoScope.launch {
            picking=true
            try {
                vm.profilePhotos.stageGallery(uri,draftKey)
                cropOpen=true
                saveError=""
            } catch(error:Exception) {saveError=error.message?:"Gallery ပုံ မဖတ်နိုင်ပါ"}
            finally {picking=false}
        }
    }
    if(cropOpen) {
        CherryProfileCropDialog(
            stagedPhoto=vm.profilePhotos.stagedFile(draftKey),
            onCancel={
                vm.profilePhotos.discardStaged(draftKey)
                cropOpen=false
            },
            onConfirm={zoom,panX,panY ->
                if(!picking) photoScope.launch {
                    picking=true
                    try {
                        selectedPhoto=vm.profilePhotos.cropStaged(draftKey,zoom,panX,panY)
                        photoRemoved=false
                        cropOpen=false
                        saveError=""
                    } catch(failure:Exception) {
                        saveError=failure.message?:"ပုံဖြတ်၍ မရပါ"
                    } finally { picking=false }
                }
            },
        )
    }
    LaunchedEffect(existing){
        existing?.let {name=it.name;address=it.address;phone=it.phone;rate=it.rate.toString();remark=it.remark}
    }
    val rateIsChanging=existing!=null && (rate.toLongOrNull()!=existing?.rate || mode=="DRAW")
    val selectedDate=runCatching{LocalDate.parse(effectiveDateText)}.getOrNull()
    val selectedRate by produceState<Long?>(null,id,selectedDate,effectiveSession,revision) {
        value=if(id>0L && selectedDate!=null)vm.agentRateForDraw(id,selectedDate,effectiveSession)else null
    }
    val selectedKey=selectedDate?.let{com.myanmar.ledger2d.core.domain.DrawRatePolicy.key(it,effectiveSession)}
    val activeKey=com.myanmar.ledger2d.core.domain.DrawRatePolicy.key(active.date,active.session)
    val validDate=!rateIsChanging || (selectedDate!=null &&
        com.myanmar.ledger2d.core.domain.DrawSchedule.isWeekday(selectedDate) &&
        (mode=="DRAW" || (selectedKey!=null && selectedKey>=activeKey)))
    val canSave=name.trim().isNotEmpty() && rate.toLongOrNull()?.let{it>0}==true && validDate
    fun applyChange(){
        if(!canSave||saving||picking)return
        val photo=when {
            selectedPhoto!=null -> ProfilePhotoChange.ReplaceDraft(selectedPhoto!!)
            photoRemoved -> ProfilePhotoChange.Remove
            else -> ProfilePhotoChange.Keep
        }
        saving=true
        vm.saveAgentWithPhoto(id,name,address,phone,rate,remark,
            selectedDate?:active.date,effectiveSession,mode=="DRAW",photo,
            onDone={saving=false;onBack()},
            onError={saving=false;saveError=it})
    }
    if(pendingRateChange) AlertDialog(
        onDismissRequest={pendingRateChange=false},
        title={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒိုင်လျော်ကြေးအဆ ပြောင်းလဲမည်လား"))},
        text={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ဒိုင်: $name\nSession: $effectiveDateText • ${effectiveSession.label}\n", "Agent: $name\\nSession: $effectiveDateText • ${com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(effectiveSession.label)}\\n") +
            com.myanmar.ledger2d.core.design.LocalLanguage.current.text("အဆ: ${selectedRate?:existing?.rate} → $rate ဆ\n", "Rate: ${selectedRate?:existing?.rate} → ${rate}x\\n") +
            if(mode=="DRAW") com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရွေးထားသော Session တစ်ခုတည်းကိုသာ ပြန်တွက်မည်။")
            else com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရွေးထားသော Session ကစပြီး နောက်ပိုင်းသက်ဆိုင်ရာစာရင်းတွေကို ပြန်တွက်မည်။"))},
        confirmButton={Cherry3DCompactPrimaryButton({pendingRateChange=false;applyChange()}){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပြောင်းမည်"))}},
        dismissButton={Cherry3DCompactSecondaryButton({pendingRateChange=false}){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မလုပ်တော့ပါ"))}}
    )
    CherryProfileFormPage(
        if(id==0L)"ဒိုင်အသစ်ထည့်ရန်" else "ဒိုင်အချက်အလက်ပြင်ရန်",
        ::cancelForm,vm.profilePhotos,ProfileKind.AGENT,id,selectedPhoto,photoRemoved,
        onPick={picker.launch(androidx.activity.result.PickVisualMediaRequest(
            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))},
        onRemove={
            selectedPhoto=null
            photoRemoved=true
            vm.profilePhotos.discardDraft(draftKey)
        },
        canSave=canSave&&!picking,saving=saving,
        onSave={if(rateIsChanging)pendingRateChange=true else applyChange()},
    ) {
        CherryProfileField(name,{name=it},"အမည်",Icons.Default.Person,true)
        CherryProfileField(address,{address=it},"လိပ်စာ",Icons.Default.Place)
        CherryProfileField(phone,{phone=it},"ဖုန်း",Icons.Default.Phone,keyboard=KeyboardType.Phone)
        CherryProfileField(rate,{rate=it.filter(Char::isDigit)},"နှုန်းထား",Icons.Default.Numbers,true,KeyboardType.Number)
        if(id>0L && activeRate!=null && activeRate!=existing?.rate)
            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("လက်ရှိသက်ရောက်နေသောအဆ: ${activeRate} ဆ • သတ်မှတ်ထားသောအဆ: ${existing?.rate} ဆ", "Effective rate: ${activeRate}x • Configured rate: ${existing?.rate}x"),
                color=MaterialTheme.colorScheme.secondary)
        if(id>0L) {
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Cherry3DSelectionChip(mode=="FORWARD",{mode="FORWARD";saveError=""},label={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပုံမှန်နှုန်းပြောင်းရန်"))})
                Cherry3DSelectionChip(mode=="DRAW",{mode="DRAW";saveError=""},label={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Session သီးသန့်ပြင်ရန်"))})
            }
        }
        if(rateIsChanging) {
            DateInput(effectiveDateText,{effectiveDateText=it},"အဆစတင်မည့်ရက်")
            Row { DrawSession.entries.forEach{draw->
                Cherry3DSelectionChip(effectiveSession==draw,{effectiveSession=draw},label={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(draw.label))})
            } }
        }
        CherryProfileField(remark,{remark=it},"မှတ်ချက်",Icons.Default.Description)
        if(saveError.isNotBlank())Text(saveError,color=MaterialTheme.colorScheme.error)
    }
}
@Composable
fun CustomerFormScreen(vm:LedgerViewModel,id:Long,agentId:Long,onBack:()->Unit){
    val existing by vm.customer(id).collectAsState(initial=null)
    var name by rememberSaveable(id){mutableStateOf("")}
    var address by rememberSaveable(id){mutableStateOf("")}
    var phone by rememberSaveable(id){mutableStateOf("")}
    var remark by rememberSaveable(id){mutableStateOf("")}
    var commission by rememberSaveable(id){mutableStateOf("")}
    var error by rememberSaveable(id){mutableStateOf("")}
    var selectedPhoto by rememberSaveable(id){mutableStateOf<String?>(null)}
    var photoRemoved by rememberSaveable(id){mutableStateOf(false)}
    var saving by remember(id){mutableStateOf(false)}
    var picking by remember { mutableStateOf(false) }
    var cropOpen by rememberSaveable(id) { mutableStateOf(false) }
    val photoScope=rememberCoroutineScope()
    val draftKey=remember(id,agentId){
        vm.profilePhotos.draftToken(ProfileKind.CUSTOMER,id,agentId)
    }
    LaunchedEffect(draftKey) {
        if (!photoRemoved && (selectedPhoto == null || !vm.profilePhotos.hasDraft(selectedPhoto!!)) &&
            vm.profilePhotos.hasDraft(draftKey)) selectedPhoto=draftKey
        else if (selectedPhoto != null && !vm.profilePhotos.hasDraft(selectedPhoto!!)) selectedPhoto=null
        if (vm.profilePhotos.hasStaged(draftKey)) cropOpen=true
    }
    fun cancelForm(){
        // Navigation disposes the composable scope; delete before leaving.
        vm.profilePhotos.discardDraft(draftKey)
        onBack()
    }
    val picker=androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri->
        if(uri!=null) photoScope.launch {
            picking=true
            try {
                vm.profilePhotos.stageGallery(uri,draftKey)
                cropOpen=true
                error=""
            } catch(failure:Exception) {error=failure.message?:"Gallery ပုံ မဖတ်နိုင်ပါ"}
            finally {picking=false}
        }
    }
    if(cropOpen) {
        CherryProfileCropDialog(
            stagedPhoto=vm.profilePhotos.stagedFile(draftKey),
            onCancel={
                vm.profilePhotos.discardStaged(draftKey)
                cropOpen=false
            },
            onConfirm={zoom,panX,panY ->
                if(!picking) photoScope.launch {
                    picking=true
                    try {
                        selectedPhoto=vm.profilePhotos.cropStaged(draftKey,zoom,panX,panY)
                        photoRemoved=false
                        cropOpen=false
                        error=""
                    } catch(failure:Exception) {
                        error=failure.message?:"ပုံဖြတ်၍ မရပါ"
                    } finally { picking=false }
                }
            },
        )
    }
    LaunchedEffect(existing){
        existing?.let { name=it.name; address=it.address; phone=it.phone; remark=it.remark }
    }
    val rate=commission.trim().toBigDecimalOrNull()
    val validCommission=rate!=null && rate>=java.math.BigDecimal.ZERO &&
        rate<=java.math.BigDecimal(100) && rate.movePointRight(2).stripTrailingZeros().scale()<=0
    val canSave=name.trim().isNotEmpty() && (id>0L||validCommission)
    fun applyChange(){
        if(!canSave||saving||picking)return
        val photo=when {
            selectedPhoto!=null -> ProfilePhotoChange.ReplaceDraft(selectedPhoto!!)
            photoRemoved -> ProfilePhotoChange.Remove
            else -> ProfilePhotoChange.Keep
        }
        saving=true
        vm.saveCustomerWithPhoto(id,agentId,name,address,phone,remark,commission,photo,
            onDone={saving=false;error="";onBack()},
            onError={saving=false;error=it})
    }
    CherryProfileFormPage(
        if(id==0L)"ထိုးသားအသစ်ထည့်ရန်" else "ထိုးသားအချက်အလက်ပြင်ရန်",
        ::cancelForm,vm.profilePhotos,ProfileKind.CUSTOMER,id,selectedPhoto,photoRemoved,
        onPick={picker.launch(androidx.activity.result.PickVisualMediaRequest(
            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))},
        onRemove={
            selectedPhoto=null
            photoRemoved=true
            vm.profilePhotos.discardDraft(draftKey)
        },
        canSave=canSave&&!picking,saving=saving,onSave={applyChange()},
    ) {
        CherryProfileField(name,{name=it},"အမည်",Icons.Default.Person,true)
        CherryProfileField(address,{address=it},"လိပ်စာ",Icons.Default.Place)
        CherryProfileField(phone,{phone=it},"ဖုန်း",Icons.Default.Phone,keyboard=KeyboardType.Phone)
        if(id==0L) CherryProfileField(
            commission,{commission=it.filter{ch->ch.isDigit()||ch=='.'};error=""},
            "ကော်မရှင် (%)",Icons.Default.Percent,true,KeyboardType.Decimal)
        CherryProfileField(remark,{remark=it},"မှတ်ချက်",Icons.Default.Description)
        if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
    }
}
@Composable private fun FormColumn(p: PaddingValues, content: @Composable ColumnScope.() -> Unit) =
    Column(
        Modifier.fillMaxSize().padding(p).verticalScroll(rememberScrollState())
            .padding(AppDimens.screen).padding(bottom = com.myanmar.ledger2d.core.design.LedgerControlDimensions.fabSafeBottom),
        verticalArrangement = Arrangement.spacedBy(14.dp), content = content
    )
@Composable fun Input(
    value: String, onValue: (String) -> Unit, label: String,
    required: Boolean = false, keyboard: KeyboardType = KeyboardType.Text,
) {
    val language = LocalLanguage.current
    val display = language.translate(label)
    val isSingleLine = label != "မှတ်ချက်"
    OutlinedTextField(
        value = value, onValueChange = onValue,
        modifier = if (isSingleLine) Modifier.fillMaxWidth() .heightIn(min = com.myanmar.ledger2d.core.design.LedgerControlDimensions.selectorMinHeight) else Modifier.fillMaxWidth(),
        label = { Text(display + (if (required) " *" else ""),
            style = LedgerTypographyStandard.style(LedgerTextRole.DROPDOWN_LABEL, language.code)) },
        singleLine = isSingleLine,
        textStyle = LedgerTypographyStandard.style(LedgerTextRole.BODY, language.code),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = MaterialTheme.shapes.medium,
    )
}
@Composable fun DateInput(value:String,onValue:(String)->Unit,label:String,modifier:Modifier=Modifier,enabled:Boolean=true){
    var open by rememberSaveable{mutableStateOf(false)}
    val display=runCatching{LocalDate.parse(value).displayDate()}.getOrElse{value}
    val language = LocalLanguage.current
    OutlinedTextField(
        value = display, onValueChange = {},
        modifier = modifier.fillMaxWidth() .heightIn(min = com.myanmar.ledger2d.core.design.LedgerControlDimensions.selectorMinHeight),
        label = { Text(language.translate(label),
            style = LedgerTypographyStandard.style(LedgerTextRole.DROPDOWN_LABEL, language.code).copy(fontSize = com.myanmar.ledger2d.core.design.LedgerControlDimensions.selectorLabelSize)) },
        textStyle = LedgerTypographyStandard.style(LedgerTextRole.DROPDOWN_VALUE, language.code)
            .copy(fontSize = com.myanmar.ledger2d.core.design.LedgerControlDimensions.selectorValueSize, lineHeight = 20.sp),
        singleLine = true,
        readOnly = true,
        enabled = enabled,
        trailingIcon = { if (enabled) Cherry3DCompactSecondaryButton(onClick = { open = true }) {
            Text(language.translate("ရွေး"), style = LedgerTypographyStandard.style(LedgerTextRole.BUTTON, language.code))
        } },
        shape = if (LocalPremiumSelector.current) premiumSelectorShape else MaterialTheme.shapes.medium,
        colors = if (LocalPremiumSelector.current) premiumSelectorColors() else OutlinedTextFieldDefaults.colors(),
    )
    if(open){val initial=runCatching{DatePickerDatePolicy.toPickerMillis(LocalDate.parse(value))}.getOrNull();val state=rememberDatePickerState(initialSelectedDateMillis=initial);DatePickerDialog(onDismissRequest={open=false},confirmButton={Cherry3DCompactPrimaryButton(onClick={state.selectedDateMillis?.let{var picked=DatePickerDatePolicy.fromPickerMillis(it);while(!DrawSchedule.isWeekday(picked)) picked=picked.plusDays(1);onValue(picked.toString())};open=false}){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရွေးမည်"))}},dismissButton={Cherry3DCompactSecondaryButton(onClick={open=false}){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မလုပ်ပါ"))}}){DatePicker(state)}}
}
@Composable private fun FormActions(cancel:()->Unit,save:()->Unit,enabled:Boolean){val l=LocalLanguage.current;Spacer(Modifier.height(10.dp));Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){Cherry3DSecondaryActionButton(cancel,Modifier.weight(1f)){Text(l.text("မလုပ်တော့ပါ","Cancel"))};Cherry3DActionButton(save,Modifier.weight(1f),enabled=enabled){Text(l.text("သိမ်းမည်","Save"))}}}
@Composable fun AgentDetailScreen(vm: LedgerViewModel, id: Long, onBack: () -> Unit, onRoute: (String) -> Unit) {
    val agent by vm.agent(id).collectAsState(initial = null); val profile=agent ?: return
    val revision by vm.revision.collectAsStateWithLifecycle()
    val upcoming=remember{DrawSchedule.nextDraw(LocalDateTime.now())}
    val activeRate by produceState<Long?>(null,id,profile.rate,revision) {
        value=vm.agentRateForDraw(id,upcoming.date,upcoming.session)
    }
    AppScaffold(profile.name,onBack,action={Cherry3DIconButton({onRoute("agentForm/$id")}){Icon(Icons.Default.Edit,"ပြင်ရန်")}}){p->
        LazyColumn(Modifier.fillMaxSize().padding(p),contentPadding=PaddingValues(horizontal=16.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
            item{Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=MaterialTheme.shapes.large){Row(Modifier.fillMaxWidth().padding(20.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){CherryProfileAvatar(vm.profilePhotos,ProfileKind.AGENT,id,Modifier.size(64.dp));Column{Text(profile.name,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("လက်ရှိလျော်ကြေးအဆ ${activeRate?:profile.rate} ဆ","Effective payout rate: ${activeRate?:profile.rate}x"),style=MaterialTheme.typography.bodyMedium);if(activeRate!=null&&activeRate!=profile.rate) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("သတ်မှတ်ထားသော နောက်အဆ ${profile.rate} ဆ","Configured next rate: ${profile.rate}x"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.secondary);if(profile.phone.isNotBlank())Text(profile.phone,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}}
            item{Cherry3DActionButton(onClick={onRoute("customers/$id")},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=MaterialTheme.shapes.medium){Icon(Icons.Default.People,null);Spacer(Modifier.width(10.dp));Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထိုးသားများ"),style=MaterialTheme.typography.titleMedium)}}
            item{Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စီမံခန့်ခွဲရန်"),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}
            item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){Column(Modifier.weight(1f)){ActionTile(Icons.Default.ReceiptLong,"စုစုပေါင်းစာရင်း","total/$id",onRoute)};Column(Modifier.weight(1f)){ActionTile(Icons.Default.Assessment,"အစီရင်ခံစာ","report/agent/$id",onRoute)}}}
            item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){Column(Modifier.weight(1f)){ActionTile(Icons.Default.Lock,"ပိတ်ဂဏန်း","closed/$id",onRoute)};Column(Modifier.weight(1f)){ActionTile(Icons.Default.EmojiEvents,"ထီပေါက်စဉ်","winning/agent/$id",onRoute)}}}
            item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){Column(Modifier.weight(1f)){ActionTile(Icons.Default.Tune,"ကန့်သတ်ပမာဏ","agentLimit/$id",onRoute)};Column(Modifier.weight(1f)){ActionTile(Icons.Default.MenuBook,"လမ်းညွှန်","format",onRoute)}}}
            item{Spacer(Modifier.height(16.dp))}
        }
    }
}
@Composable private fun ActionTile(icon: androidx.compose.ui.graphics.vector.ImageVector, title:String, route:String, onRoute:(String)->Unit) {
    val interaction=remember{MutableInteractionSource()}; val pressed by interaction.collectIsPressedAsState(); val scale by animateFloatAsState(if(pressed) .965f else 1f, tween(AppMotion.Short), label="actionTileScale")
    ElevatedCard(onClick={onRoute(route)}, interactionSource=interaction, modifier=Modifier.fillMaxWidth().graphicsLayer{scaleX=scale;scaleY=scale}, shape=MaterialTheme.shapes.large, elevation=CardDefaults.elevatedCardElevation(defaultElevation=AppDimens.cardElevation, pressedElevation=AppDimens.featuredElevation)){
        Column(Modifier.fillMaxWidth().padding(vertical=16.dp,horizontal=10.dp), horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Surface(shape=MaterialTheme.shapes.medium, color=MaterialTheme.colorScheme.secondaryContainer){Box(Modifier.size(46.dp),contentAlignment=Alignment.Center){Icon(icon, null, tint=MaterialTheme.colorScheme.secondary)}}
            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(title), style=MaterialTheme.typography.labelLarge, textAlign=TextAlign.Center, maxLines=2)
        }
    }
}
@Composable fun CustomerListScreen(vm:LedgerViewModel,agentId:Long,onBack:()->Unit,onCustomer:(Long)->Unit,onAdd:()->Unit,onEdit:(Long)->Unit){
    val list by vm.customers(agentId).collectAsState(initial=emptyList())
    AppScaffold(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထိုးသားများ"),onBack,fab={ExtendedFloatingActionButton(onClick=onAdd){Icon(Icons.Default.Add,null);Spacer(Modifier.width(6.dp));Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထိုးသားအသစ်ထည့်ရန်"))}}){padding->LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(AppDimens.screen),verticalArrangement=Arrangement.spacedBy(12.dp)){
        item{Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒီအေးဂျင့်အောက်ရှိ ထိုးသားများ"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        if(list.isEmpty())item{EmptyState(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထိုးသားမရှိသေးပါ"),"အောက်က + ခလုတ်ကိုနှိပ်၍ စတင်ပါ")} else items(list,key={it.id}){customer->ListItem(headlineContent={Text(customer.name,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)}, supportingContent={if(customer.phone.isNotBlank()) Text(customer.phone,style=MaterialTheme.typography.bodySmall)}, leadingContent={CherryProfileAvatar(vm.profilePhotos,ProfileKind.CUSTOMER,customer.id,Modifier.size(42.dp))}, trailingContent={Cherry3DIconButton({onEdit(customer.id)}){Icon(Icons.Default.Edit, "ပြင်မည်")}}, modifier=Modifier.fillMaxWidth().clickable{onCustomer(customer.id)})}
    }}
}
@Composable fun CustomerDetailScreen(vm: LedgerViewModel, id: Long, onBack: () -> Unit, onRoute: (String) -> Unit) {
    val customer by vm.customer(id).collectAsState(initial=null); val profile=customer ?: return
    AppScaffold(profile.name,onBack,action={Cherry3DIconButton({onRoute("customerForm/${profile.agentId}/$id")}){Icon(Icons.Default.Edit,"ပြင်ရန်")}}){padding->
        LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(horizontal=16.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
            item{ElevatedCard(shape=MaterialTheme.shapes.large){Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){CherryProfileAvatar(vm.profilePhotos,ProfileKind.CUSTOMER,id,Modifier.size(90.dp));Text(profile.name,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဖောက်သည်အချက်အလက်"),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary);if(profile.phone.isNotBlank())Text(profile.phone,style=MaterialTheme.typography.bodyMedium);if(profile.address.isNotBlank())Text(profile.address,color=MaterialTheme.colorScheme.onSurfaceVariant);if(profile.remark.isNotBlank())Text(profile.remark,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}
            item{Cherry3DActionButton(onClick={onRoute("bet/${profile.agentId}/$id")},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=MaterialTheme.shapes.medium){Icon(Icons.Default.Add,null);Spacer(Modifier.width(8.dp));Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စာရင်းသွင်းရန်"),style=MaterialTheme.typography.titleMedium)}}
            item{Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("လုပ်ငန်းဆောင်တာများ"),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}
            item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){Column(Modifier.weight(1f)){ActionTile(Icons.Default.ReceiptLong,"သွင်းထားသောစာရင်း","betHistory/$id",onRoute)};Column(Modifier.weight(1f)){ActionTile(Icons.Default.Insights,"အမြန်သုံးသပ်ချက်","analysis/$id",onRoute)}}}
            item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){Column(Modifier.weight(1f)){ActionTile(Icons.Default.Assessment,"အစီရင်ခံစာ","report/customer/$id",onRoute)};Column(Modifier.weight(1f)){ActionTile(Icons.Default.Tune,"ကန့်သတ်ပမာဏ","limit/$id",onRoute)}}}
            item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){Column(Modifier.weight(1f)){ActionTile(Icons.Default.GridView,"အကွက်စာရင်း","digitList/${profile.agentId}/$id",onRoute)};Column(Modifier.weight(1f)){ActionTile(Icons.Default.Percent,"ကော်မရှင်","commission/$id",onRoute)}}}
            item{ActionTile(Icons.Default.EmojiEvents,"ထီပေါက်စဉ်","winning/customer/$id",onRoute)}
            item{Spacer(Modifier.height(16.dp))}
        }
    }
}
@Composable
fun BettingScreen(vm: LedgerViewModel, initialAgentId: Long, initialCustomerId: Long, onBack: () -> Unit, entryId: Long = 0L, quickEntry: Boolean = false) {
    if (useDirectQuickEntry(quickEntry, entryId, com.myanmar.ledger2d.BuildConfig.DEBUG,
            com.myanmar.ledger2d.BuildConfig.APPLICATION_ID)) {
        DirectQuickEntryScreen(vm,onBack)
        return
    }
    val language = LocalLanguage.current
    var agentId by rememberSaveable(initialAgentId, quickEntry) { mutableStateOf(if (quickEntry) language.defaultAgentId else initialAgentId) }
    var customerId by rememberSaveable(initialCustomerId, quickEntry) { mutableStateOf(if (quickEntry) language.defaultCustomerId else initialCustomerId) }
    val agents by vm.agents.collectAsStateWithLifecycle()
    val customers = if (quickEntry) key(agentId) {
        val scoped by remember(agentId) { vm.customers(agentId) }.collectAsStateWithLifecycle(initialValue = emptyList())
        scoped.filter { it.agentId == agentId }
    } else emptyList()
    val nextDraw = remember { DrawSchedule.nextDraw(LocalDateTime.now()) }
    var dateText by rememberSaveable(entryId) { mutableStateOf(if (entryId == 0L) language.selectedDate else nextDraw.date.toString()) }
    var session by rememberSaveable(entryId) { mutableStateOf(if (entryId == 0L) language.selectedSession else nextDraw.session) }
    var raw by rememberSaveable(entryId) { mutableStateOf("") }
    var format by rememberSaveable(entryId) { mutableStateOf(QuickFormat.MANUAL) }
    var backdated by rememberSaveable(entryId) { mutableStateOf(entryId > 0L) }
    var showLateError by rememberSaveable { mutableStateOf(false) }
    var receiptId by rememberSaveable { mutableStateOf(0L) }
    var receiptTotal by rememberSaveable { mutableStateOf("-") }
    val agentProfile by remember(agentId) { vm.agent(agentId) }.collectAsStateWithLifecycle(initialValue = null)
    val customerProfile by remember(customerId) { vm.customer(customerId) }.collectAsStateWithLifecycle(initialValue = null)
    val scopeReady = if (quickEntry) agents.any { it.id == agentId } && customers.any { it.id == customerId && it.agentId == agentId }
        else agentId > 0L && customerId > 0L && agentProfile?.id == agentId && customerProfile?.id == customerId && customerProfile?.agentId == agentId
    val existing by vm.betEntry(entryId).collectAsStateWithLifecycle(initialValue = null)
    val submit by vm.submit.collectAsStateWithLifecycle()
    val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
    val now = LocalDateTime.now()
    val pastDraw = date?.let {
        it.isBefore(now.toLocalDate()) ||
            (it == now.toLocalDate() && !DrawSchedule.isSessionOpenForToday(session,now))
    } ?: false
    val busy = submit is SubmitState.Working || submit is SubmitState.Success || receiptId > 0L
    // A changed scope/input must never reuse a successful preview from the previous request.
    val previewKey = listOf(agentId, customerId, entryId, raw, format, date, session, backdated, scopeReady)
    var requestedKey by remember { mutableStateOf<List<Any?>?>(null) }
    // Reset immediately on a key change, before the new effect starts collecting.
    var requestedPreview by remember(previewKey) {
        mutableStateOf(BetPreview(emptyInput = raw.isBlank(), loading = scopeReady && raw.isNotBlank()),
            referentialEqualityPolicy())
    }
    val currentPreview = if (scopeReady && requestedKey == previewKey) requestedPreview
        else BetPreview(emptyInput = raw.isBlank(), loading = scopeReady && raw.isNotBlank())
    val visiblePreview = if (pastDraw && !backdated) null else currentPreview
    LaunchedEffect(existing) { existing?.let { backdated = true; dateText = it.entry.drawDate.toString(); session = it.entry.drawSession; raw = it.entry.sourceText; format = QuickFormat.entries.firstOrNull { selected -> selected.name == it.entry.inputFormat } ?: QuickFormat.MANUAL } }
    LaunchedEffect(previewKey) {
        requestedKey = null
        if (scopeReady && date != null) {
            vm.refreshPreview(customerId, agentId, date, session, raw, format, entryId, backdated)
            // refreshPreview synchronously publishes loading/empty state before
            // launching validation. Collect only after that request has started.
            vm.preview.collect { result ->
                requestedPreview = result
                requestedKey = previewKey
            }
        }
    }
    LaunchedEffect(submit) {
        if (submit is SubmitState.Success) {
            receiptId = (submit as SubmitState.Success).id
            if (entryId == 0L) {
                raw = ""
                format = QuickFormat.MANUAL
            }
            vm.resetSubmit()
        }
    }
    androidx.activity.compose.BackHandler(enabled = submit is SubmitState.Working || submit is SubmitState.Success) {}

    if (showLateError) AlertDialog(
        onDismissRequest = { showLateError = false },
        title = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စာရင်းသွင်း၍ မရပါ")) },
        text = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒီ Session အတွက် ပုံမှန်စာရင်းလက်ခံချိန် ကျော်လွန်ပါပြီ။ လက်ကျန်စာရင်းကို နောက်ကြောင်းပြန်သွင်းရန် လိုအပ်ပါက သီးခြားအတည်ပြုပါ။")) },
        confirmButton = { Cherry3DCompactPrimaryButton({ showLateError = false }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("OK")) } },
        dismissButton = { Cherry3DCompactSecondaryButton({ showLateError = false }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မလုပ်တော့ပါ")) } }
    )
    if (receiptId>0L && entryId>0L) AlertDialog(onDismissRequest={receiptId=0L;onBack()},title={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စာရင်းပြင်ပြီးပါပြီ"))},text={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မူရင်း Entry ကို ပြင်ဆင်သိမ်းဆည်းပြီးပါပြီ။"))},confirmButton={Cherry3DCompactPrimaryButton({receiptId=0L;onBack()}){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပြီးပါပြီ"))}})
    if (receiptId>0L && entryId==0L) AlertDialog(onDismissRequest={receiptId=0L;onBack()},title={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စာရင်းသွင်းပြီးပါပြီ"))},text={Column(verticalArrangement=Arrangement.spacedBy(6.dp)){Text("ဒိုင် • ထိုးသား • ${session.label}",fontWeight=FontWeight.Bold);Text("ရက်စွဲ • $dateText");Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စာရင်းစုစုပေါင်း • ") + receiptTotal);Text("Entry #$receiptId",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}},confirmButton={Cherry3DCompactPrimaryButton({receiptId=0L;raw="";format=QuickFormat.MANUAL}){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒီထိုးသားအတွက် ဆက်သွင်းရန်"))}},dismissButton={Cherry3DCompactSecondaryButton({receiptId=0L;onBack()}){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပြီးပါပြီ"))}})
    AppScaffold(if (entryId == 0L) "2D Form\nစာရင်းသွင်းရန်" else "2D Form\nစာရင်းပြင်ရန်", { if (!busy) onBack() }, includeQuickEntryFab = !quickEntry && !busy) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).cherryFinancialBackground().imePadding()) {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = AppDimens.screen, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    if (quickEntry) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            PremiumScopeDropdown(
                                language.translate("ဒိုင်ရွေးပါ"),
                                agents.firstOrNull { it.id == agentId }?.name ?: language.translate("ဒိုင်မရွေးရသေးပါ"),
                                agents.map { it.id to it.name }, agentId, Modifier.weight(1f), enabled = !busy,
                                avatar = { photoId -> CherryProfileAvatar(vm.profilePhotos, ProfileKind.AGENT, photoId, Modifier.size(32.dp)) },
                            ) { selected ->
                                if (selected != agentId) {
                                    customerId = 0L
                                    agentId = selected
                                }
                            }
                            PremiumScopeDropdown(
                                language.translate("ထိုးသားရွေးပါ"),
                                customers.firstOrNull { it.id == customerId }?.name ?: language.translate("ထိုးသားရွေးပါ"),
                                customers.map { it.id to it.name }, customerId, Modifier.weight(1f),
                                enabled = !busy && agents.any { it.id == agentId },
                                avatar = { photoId -> CherryProfileAvatar(vm.profilePhotos, ProfileKind.CUSTOMER, photoId, Modifier.size(32.dp)) },
                            ) { customerId = it }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                            CherryProfileIdentity(vm,ProfileKind.AGENT,agentId,agentProfile?.name ?: "ဒိုင်",Modifier.weight(1f),avatarSize=34.dp)
                            CherryProfileIdentity(vm,ProfileKind.CUSTOMER,customerId,customerProfile?.name ?: "ထိုးသား",Modifier.weight(1f),avatarSize=34.dp)
                        }
                    }
                }
                item {
                    BetEntryDateSessionRow(
                        dateText = dateText, session = session, enabled = !busy,
                        onDate = { dateText = it; language.setDate(it) },
                        onSession = { session = it; language.setSession(it) },
                    )
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = backdated, onCheckedChange = { backdated = it }, enabled = !busy)
                        Text(language.translate("နောက်ကြောင်းပြန်စာရင်းသွင်းခြင်း"),
                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
                if(backdated&&entryId==0L)item {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("နောက်ကြောင်းပြန်စာရင်းကို ရွေးထားသော Session ၏ ဒိုင်အဆနဲ့ Customer ကော်မရှင်အတိုင်း အလိုအလျောက်တွက်မည်။ နှုန်းပြောင်းရန် Dashboard မှ Session ရွေးပြီး ပြင်ပါ။"),
                        style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item { OutlinedTextField(raw, { raw = it }, Modifier.fillMaxWidth().heightIn(min = 130.dp), label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စာရင်းထည့်ရန်")) }, placeholder = { Text(if (format == QuickFormat.MANUAL) "ဥပမာ 456ခွေပူး1000၊ 20.39R2000၊ 9ပါ1000" else if (format == QuickFormat.COMBINATION || format == QuickFormat.COMBINATION_DOUBLES) "ဥပမာ 345 100၊ 456 100" else if (format in listOf(QuickFormat.EVEN_ODD, QuickFormat.ODD_EVEN, QuickFormat.EVEN_EVEN, QuickFormat.ODD_ODD)) "ဥပမာ ${format.label}1000" else "ပုံစံအတိုင်း ထည့်ပါ") }, enabled = !busy, shape = premiumSelectorShape, colors = premiumSelectorColors()) }
                item { BetEntryFormatGrid(format, enabled = !busy, onSelect = { format = it }) }
                item { if (!scopeReady) UnavailableState(language.text("ဒိုင်နှင့် ထိုးသား ရွေးပါ", "Select an agent and customer")) else if (visiblePreview == null && pastDraw && !backdated) UnavailableState(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဂဏန်းထွက်ပြီးချိန်ဖြစ်ပါသဖြင့် Preview မပြနိုင်သေးပါ။\nနောက်ကြောင်းပြန်စာရင်းသွင်းခြင်းကို အမှန်ခြစ်ပါ။")) else PreviewCard(visiblePreview ?: BetPreview(emptyInput=true)) }
                item { (submit as? SubmitState.Error)?.let { UnavailableState(it.message) } }
            }
            Surface(color = Color(0xFFFCEEF3), shadowElevation = 10.dp) {
                BetEntryConfirmButton(
                    onClick = {
                        // Re-check the exact current preview as well as the visible enabled state.
                        if (!scopeReady || requestedKey != previewKey || currentPreview !== vm.preview.value ||
                            !currentPreview.canConfirm || vm.submit.value is SubmitState.Working || busy) return@BetEntryConfirmButton
                        if (pastDraw && !backdated) showLateError = true
                        else date?.let {
                            receiptTotal = (currentPreview.parse as? ParseResult.Success)?.total?.mmk() ?: "-"
                            if (entryId == 0L) vm.confirm(customerId, agentId, it, session, raw, format, backdated)
                            else existing?.let { item -> vm.editConfirm(item, it, session, raw, format) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(AppDimens.screen),
                    enabled = scopeReady && currentPreview.canConfirm && !busy && date != null,
                    saving = submit is SubmitState.Working,
                )
            }
        }
    }
}

/** Isolated preview. Existing single-entry and edit paths remain unchanged. */
@Composable internal fun DirectQuickEntryScreen(vm:LedgerViewModel,onBack:()->Unit){
    val language=LocalLanguage.current
    val context=androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner=androidx.lifecycle.compose.LocalLifecycleOwner.current
    val coroutine=rememberCoroutineScope()
    val initial=remember{DirectForm(language.defaultAgentId,language.defaultCustomerId,language.selectedDate,language.selectedSession)}
    val loaded=remember{runCatching{DirectEntryJournal.load(context)?:initial}}
    var readError by remember{mutableStateOf(loaded.isFailure)}
    var form by remember{mutableStateOf(loaded.getOrDefault(initial))}
    var error by remember{mutableStateOf("")}
    var saving by remember{mutableStateOf(false)}
    var receipt by remember{mutableStateOf<List<Long>>(emptyList())}
    var deleteId by remember{mutableStateOf<String?>(null)}
    var clearAll by remember{mutableStateOf(false)}
    val agents by vm.agents.collectAsStateWithLifecycle()
    val customers by remember(form.agent){vm.customers(form.agent)}.collectAsStateWithLifecycle(initialValue=emptyList())
    val scoped=customers.filter{it.agentId==form.agent}
    val scopeReady=agents.any{it.id==form.agent}&&scoped.any{it.id==form.customer}
    val date=runCatching{LocalDate.parse(form.date)}.getOrNull()
    val locked=saving||form.captureToken!=null||form.saveToken!=null||receipt.isNotEmpty()||readError
    val scopeLocked=locked||form.drafts.any{it.origin!="manual"}
    val active=form.drafts.first{it.id==form.active}
    val revision by vm.revision.collectAsStateWithLifecycle()
    fun persist(next:DirectForm):Boolean{
        if(readError)return false
        return runCatching{DirectEntryJournal.save(context,next);form=next;true}
            .getOrElse{error="စာရင်း ယာယီသိမ်း၍ မရပါ။";false}
    }
    DisposableEffect(lifecycleOwner){
        val observer=androidx.lifecycle.LifecycleEventObserver{_,event->
            if(event==androidx.lifecycle.Lifecycle.Event.ON_RESUME){
                runCatching{DirectEntryJournal.load(context)}.onSuccess{if(it!=null)form=it}
                    .onFailure{readError=true}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose{lifecycleOwner.lifecycle.removeObserver(observer)}
    }
    val previewKey=listOf(form.agent,form.customer,form.date,form.session,form.backdated,form.drafts,revision,scopeReady)
    var preview by remember(previewKey){mutableStateOf<DirectBatchPreview?>(null)}
    LaunchedEffect(previewKey){
        if(scopeReady&&date!=null&&form.drafts.any{it.body.isNotBlank()}){
            kotlinx.coroutines.delay(180)
            val frozen=form
            preview=runCatching{vm.directBatchPreview(frozen.scope(),frozen.drafts)}.getOrElse{
                if(it is kotlinx.coroutines.CancellationException)throw it
                DirectBatchPreview(ParseResult.Error("စာရင်း ပြန်စစ်ပါ။"))
            }
        }
    }
    fun launchImport(source:String?){
        if(!scopeReady||date==null||!DrawSchedule.isWeekday(date)||form.saveToken!=null||readError||saving||receipt.isNotEmpty()||form.reviewed.isNotEmpty())return
        val fresh=form.captureToken==null
        if(source!=null){
            if(!fresh||com.myanmar.cherrydirectcapture.DirectImportPlatform.snapshot(context).state!=ImportPermissionState.READY)return
        }else if(fresh)return
        if(fresh&&!persist(form.copy(captureToken=directId())))return
        val launched=runCatching{
            if(source!=null)com.myanmar.cherrydirectcapture.DirectImportPlatform.startSource(context,source)
            else {
                context.startActivity(android.content.Intent().setClassName(context,"com.myanmar.cherrydirectcapture.BatchActivity"))
                true
            }
        }.getOrDefault(false)
        if(!launched){
            if(fresh)persist(form.copy(captureToken=null))
            error="Import ဖွင့်၍ မရပါ။ အသုံးပြုခွင့်နှင့် App ကို ပြန်စစ်ပါ။"
        }
    }
    fun submitBatch(){
        if(saving||readError||form.captureToken!=null||date==null)return
        if(form.saveToken==null){
            if(!scopeReady||preview?.canConfirm!=true)return
            if(!persist(form.copy(saveToken=directId())))return
        }
        val frozen=form
        val token=checkNotNull(frozen.saveToken)
        saving=true;error=""
        coroutine.launch{
            try{
                val result=vm.directBatchConfirm(token,frozen.scope(),frozen.drafts)
                val empty=DirectEntryDraft(directId(),"")
                if(persist(frozen.copy(drafts=listOf(empty),active=empty.id,saveToken=null)))receipt=result.ids
                else error="သိမ်းပြီးသား ရလဒ် ပြန်ရယူရန် အတည်ပြုမည် နှိပ်ပါ။"
            }catch(e:kotlinx.coroutines.CancellationException){throw e}
            catch(e:Exception){
                // If Room positively confirms there is no receipt after failure,
                // permit correction; otherwise keep the immutable retry token.
                val absent=runCatching{!vm.directBatchReceiptExists(token)}.getOrDefault(false)
                if(absent)persist(frozen.copy(saveToken=null))
                error=e.message?:"စာရင်းသွင်း၍ မရပါ။"
            }finally{saving=false}
        }
    }
    androidx.activity.compose.BackHandler(enabled=saving){}
    if(form.reviewed.isNotEmpty()){
        var selectedAgent by remember(form.captureToken){mutableStateOf(if(form.captureToken?.startsWith("si_")==true)form.agent else 0L)}
        var selectedCustomer by remember(form.captureToken){mutableStateOf(if(form.captureToken?.startsWith("si_")==true)form.customer else 0L)}
        var mismatch by remember(form.captureToken){mutableStateOf(false)}
        val targetCustomers by remember(selectedAgent){vm.customers(selectedAgent)}.collectAsStateWithLifecycle(initialValue=emptyList())
        val valid=agents.any{it.id==selectedAgent}&&targetCustomers.any{it.id==selectedCustomer&&it.agentId==selectedAgent}
        fun accept(){
            if(!valid)return
            val existing=form.drafts.filter{it.body.isNotBlank()}
            val next=existing+form.reviewed
            if(persist(form.copy(agent=selectedAgent,customer=selectedCustomer,drafts=next,active=form.reviewed.first().id,
                captureToken=null,reviewed=emptyList(),reviewedChat="")))mismatch=false
        }
        val oldAgent=agents.firstOrNull{it.id==form.agent}?.name?:"—"
        val oldCustomer=scoped.firstOrNull{it.id==form.customer}?.name?:"—"
        val newAgent=agents.firstOrNull{it.id==selectedAgent}?.name?:"—"
        val newCustomer=targetCustomers.firstOrNull{it.id==selectedCustomer}?.name?:"—"
        AlertDialog(onDismissRequest={},title={Text(if(mismatch)"ဒိုင် / ထိုးသား မတူပါ" else "ဒိုင်နှင့် ထိုးသား အတည်ပြုရန်")},
            text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("${form.reviewedChat} • ${form.reviewed.size} စောင်")
                Text("${form.date} • ${form.session.label}")
                Text("မူလ • $oldAgent / $oldCustomer")
                if(form.captureToken?.startsWith("si_")==true){
                    Text("Smart Import · မူလ ဒိုင်နဲ့ ထိုးသားအတွက်သာ")
                }else if(mismatch){
                    Text("အသစ် • $newAgent / $newCustomer")
                    Text("Input Box ရှိ မူလစာများပါ ဒိုင်/ထိုးသားအသစ်သို့ ပြောင်းမည်။")
                }else{
                    PremiumScopeDropdown("ဒိုင်ရွေးပါ",newAgent,agents.map{it.id to it.name},selectedAgent,Modifier.fillMaxWidth(),enabled=true){selectedAgent=it;selectedCustomer=0L}
                    PremiumScopeDropdown("ထိုးသားရွေးပါ",newCustomer,targetCustomers.filter{it.agentId==selectedAgent}.map{it.id to it.name},selectedCustomer,Modifier.fillMaxWidth(),enabled=selectedAgent>0){selectedCustomer=it}
                }
            }},
            confirmButton={Cherry3DCompactPrimaryButton(enabled=valid,onClick={
                if(!mismatch&&(selectedAgent!=form.agent||selectedCustomer!=form.customer))mismatch=true else accept()
            }){Text(if(mismatch)"ပြောင်းမည်" else "အတည်ပြုမည်")}},
            dismissButton={Cherry3DCompactSecondaryButton(onClick={
                if(mismatch)mismatch=false
                else persist(form.copy(captureToken=null,reviewed=emptyList(),reviewedChat=""))
            }){Text(if(mismatch)"ပြန်ရွေးမည်" else "မထည့်တော့ပါ")}})
    }
    deleteId?.let{id->AlertDialog(onDismissRequest={deleteId=null},title={Text("စာစောင် ဖယ်ရှားရန်")},
        text={Text("ရွေးထားသောစာကို ဖယ်ရှားမည်။")},confirmButton={Cherry3DCompactPrimaryButton(onClick={
            val remain=form.drafts.filterNot{it.id==id}.ifEmpty{listOf(DirectEntryDraft(directId(),""))}
            persist(form.copy(drafts=remain,active=remain.first().id));deleteId=null
        }){Text("ဖယ်ရှားမည်")}},dismissButton={Cherry3DCompactSecondaryButton(onClick={deleteId=null}){Text("မဖယ်ပါ")}})}
    if(clearAll)AlertDialog(onDismissRequest={clearAll=false},title={Text(language.text("စာစောင်အားလုံး ဖျက်ရန်","All Clear"))},
        text={Text(language.text("Input Box ထဲရှိ မသိမ်းရသေးသော စာစောင်အားလုံးကို ဖျက်မည်။","Clear all unsaved Input Box entries?"))},
        confirmButton={Cherry3DCompactPrimaryButton(onClick={
            if(!locked)clearedDirectForm(form)?.let{persist(it)}
            clearAll=false
        }){Text(language.text("ဖျက်မည်","Clear"))}},
        dismissButton={Cherry3DCompactSecondaryButton(onClick={clearAll=false}){Text(language.text("မဖျက်ပါ","Cancel"))}})
    if(receipt.isNotEmpty())AlertDialog(onDismissRequest={receipt=emptyList()},title={Text("စာရင်းသွင်းပြီးပါပြီ")},
        text={Text("စာ ${receipt.size} စောင် သိမ်းပြီးပါပြီ။")},confirmButton={Cherry3DCompactPrimaryButton(onClick={receipt=emptyList()}){Text("ဆက်သွင်းရန်")}},
        dismissButton={Cherry3DCompactSecondaryButton(onClick={receipt=emptyList();onBack()}){Text("ပြီးပါပြီ")}})
    AppScaffold("2D Form\nစာရင်းသွင်းရန်",{if(!saving)onBack()},includeQuickEntryFab=false){padding->
        Column(Modifier.fillMaxSize().padding(padding).cherryFinancialBackground().imePadding()){
            LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(horizontal=AppDimens.screen,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                item{
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        PremiumScopeDropdown(language.translate("ဒိုင်ရွေးပါ"),agents.firstOrNull{it.id==form.agent}?.name?:"—",
                            agents.map{it.id to it.name},form.agent,Modifier.weight(1f),enabled=!scopeLocked,
                            avatar={id->CherryProfileAvatar(vm.profilePhotos,ProfileKind.AGENT,id,Modifier.size(32.dp))}){id->
                            if(id!=form.agent)persist(form.copy(agent=id,customer=0L))
                        }
                        PremiumScopeDropdown(language.translate("ထိုးသားရွေးပါ"),scoped.firstOrNull{it.id==form.customer}?.name?:"—",
                            scoped.map{it.id to it.name},form.customer,Modifier.weight(1f),enabled=!scopeLocked&&agents.any{it.id==form.agent},
                            avatar={id->CherryProfileAvatar(vm.profilePhotos,ProfileKind.CUSTOMER,id,Modifier.size(32.dp))}){persist(form.copy(customer=it))}
                    }
                }
                item{BetEntryDateSessionRow(form.date,form.session,!scopeLocked,{if(persist(form.copy(date=it)))language.setDate(it)},
                    {if(persist(form.copy(session=it)))language.setSession(it)})}
                item{Row(verticalAlignment=Alignment.CenterVertically){
                    Checkbox(checked=form.backdated,onCheckedChange={persist(form.copy(backdated=it))},enabled=!locked)
                    Text(language.translate("နောက်ကြောင်းပြန်စာရင်းသွင်းခြင်း"),style=MaterialTheme.typography.bodyMedium)
                }}
                item{
                    DirectPremiumInputBox(
                        drafts=form.drafts, activeId=form.active, states=preview?.states.orEmpty(),
                        errorLines=preview?.errorLines.orEmpty(),
                        editable=!locked,
                        importEnabled=scopeReady&&date!=null&&DrawSchedule.isWeekday(date)&&!saving&&!readError&&receipt.isEmpty()&&form.saveToken==null&&form.reviewed.isEmpty(),
                        resuming=form.captureToken!=null, onImport={launchImport(it)},
                        onSelect={id->persist(form.copy(active=id))},
                        onAdd={
                            val d=DirectEntryDraft(directId(),"")
                            persist(form.copy(drafts=form.drafts+d,active=d.id))
                        },
                        onDelete={deleteId=active.id},
                        onClear={if(!locked)clearAll=true},
                        onEdit={value->
                            if(value.length<=250000)persist(form.copy(drafts=form.drafts.map{if(it.id==active.id)it.copy(body=value)else it}))
                        },
                    )
                }
                item{BetEntryFormatGrid(active.format,!locked){f->persist(form.copy(drafts=form.drafts.map{if(it.id==active.id)it.copy(format=f)else it}))}}
                item{
                    if(!scopeReady)UnavailableState(language.text("ဒိုင်နှင့် ထိုးသား ရွေးပါ","Select an agent and customer"))
                    else if(preview==null&&form.drafts.any{it.body.isNotBlank()})LinearProgressIndicator(Modifier.fillMaxWidth())
                    else PreviewCard(preview?.let{BetPreview(it.parse,it.validation,issues=it.issues)}?:BetPreview(emptyInput=true))
                }
                if(error.isNotBlank())item{UnavailableState(error)}
                if(readError)item{UnavailableState("ယာယီစာရင်း ဖိုင်ကို မဖတ်နိုင်ပါ။ မူရင်းဖိုင်ကို မဖျက်ထားပါ။")}
                if(form.saveToken!=null&&!saving)item{Text("ယခင်အတည်ပြုချက် ရလဒ်ကို ပြန်ရယူရန် အတည်ပြုမည် နှိပ်ပါ။")}
            }
            Surface(color=Color(0xFFFCEEF3),shadowElevation=10.dp){
                BetEntryConfirmButton(onClick={submitBatch()},modifier=Modifier.fillMaxWidth().padding(AppDimens.screen),
                    enabled=!saving&&!readError&&receipt.isEmpty()&&form.captureToken==null&&date!=null&&(form.saveToken!=null||(scopeReady&&preview?.canConfirm==true)),saving=saving)
            }
        }
    }
}

@Composable private fun PreviewCard(preview:BetPreview){
    ElevatedCard{
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အကြိုကြည့်ရှုရန်"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                if (!preview.emptyInput) when(val parsed=preview.parse){
                    is ParseResult.Error -> Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မပြည့်စုံသေးပါ"),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.labelMedium)
                    is ParseResult.Success -> Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("${parsed.bets.size} ကွက် • ${parsed.total.mmk()}", "${parsed.bets.size} digits • ${parsed.total.mmk()} MMK"),color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold)
                }
            }
            if (preview.emptyInput) {
                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Messenger စာရင်းကို အပေါ်မှာ ကူးထည့်ပါ။ ဂဏန်း၊ ထိုးကြေးနဲ့ Limit ကို ဒီနေရာမှာ အကြိုကြည့်နိုင်ပါတယ်။"),
                    color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodyMedium)
            } else when(val parsed=preview.parse){
                is ParseResult.Error -> Column(verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    Text(LocalLanguage.current.translate(previewError(parsed.message)),color=MaterialTheme.colorScheme.error)
                    // Keep the strict all-or-nothing rejection, but show the exact
                    // blocked digit or exceeded limit instead of just a generic error.
                    if(preview.issues.isNotEmpty()) Surface(color=MaterialTheme.colorScheme.errorContainer,shape=MaterialTheme.shapes.medium){
                        Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("လက်မခံနိုင်သော စာရင်းများ"),fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onErrorContainer)
                            preview.issues.forEach { issue->Text("• $issue",color=MaterialTheme.colorScheme.onErrorContainer) }
                        }
                    }
                }
                is ParseResult.Success -> {
                    if(preview.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(preview.issues.isNotEmpty()) Surface(color=MaterialTheme.colorScheme.errorContainer,shape=MaterialTheme.shapes.medium){Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ချန်ထားသောစာရင်း"),fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onErrorContainer);preview.issues.forEach{Text("• $it",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onErrorContainer)}}}
                    preview.validation?.rows?.let { rows ->
                        FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp),maxItemsInEachRow=2){
                            rows.forEach{r->
                                val bad=r.isClosed||r.exceedsLimit
                                Surface(modifier=Modifier.fillMaxWidth(.487f),color=if(bad)MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,shape=MaterialTheme.shapes.small){
                                    Column(Modifier.padding(horizontal=9.dp,vertical=7.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                                            Text(r.digit,fontWeight=FontWeight.Black)
                                            Text(if(r.isClosed) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပိတ်") else if(r.exceedsLimit) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကျော်") else com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အဆင်ပြေ"),color=if(bad)MaterialTheme.colorScheme.error else AppColors.Success,style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
                                        }
                                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("လက်ရှိ ${r.currentTotal} • ယခု ${r.thisInput}", "Current ${r.currentTotal} • New ${r.thisInput}"),style=MaterialTheme.typography.bodySmall)
                                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ကန့်သတ် ${r.limit?.toString() ?: "မရှိ"} • ပြီးနောက် ${r.afterInput}", "Limit ${r.limit?.toString() ?: "None"} • After ${r.afterInput}"),style=MaterialTheme.typography.labelSmall)
                                        r.remaining?.let{Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ကျန် ${it}", "Remaining ${it}"),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)}
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun previewError(message:String):String = when{
    message.contains("Input is required",ignoreCase=true) -> "ထည့်သွင်းရန် လိုအပ်ပါသည်"
    message.contains("positive MMK integer",ignoreCase=true) -> "ငွေပမာဏကို အပေါင်းကိန်းပြည့်ဖြင့် ထည့်ပါ"
    message.contains("Digit must be exactly",ignoreCase=true) -> "ဂဏန်းကို 00 မှ 99 အတွင်း ထည့်ပါ"
    message.contains("ဂဏန်းနှင့် ပမာဏ ထည့်ပါ",ignoreCase=true) -> "ဂဏန်းနှင့် ငွေပမာဏ ထည့်ပါ"
    message.contains("Closed Day",ignoreCase=true) -> "ပိတ်ရက်ဖြစ်သောကြောင့် စာရင်းသွင်း၍ မရပါ"
    else -> message
}

@Composable fun DigitListScreen(vm:LedgerViewModel,agentId:Long,customerId:Long,onBack:()->Unit){val language=LocalLanguage.current;val digitCustomer by vm.customer(customerId).collectAsStateWithLifecycle(initialValue=null);var dateText by rememberSaveable { mutableStateOf(language.selectedDate) }; var session by rememberSaveable { mutableStateOf(language.selectedSession) }
    LaunchedEffect(language.selectedDate, language.selectedSession) { dateText = language.selectedDate; session = language.selectedSession }; val selectedDate = runCatching { LocalDate.parse(dateText) }.getOrElse { LocalDate.now() }; val totals by vm.customerTotals(customerId,selectedDate,session).collectAsState(initial=emptyList());val all by vm.allLimit(customerId,selectedDate,session).collectAsState(initial=null);val special by vm.specialLimits(customerId,selectedDate,session).collectAsState(initial=emptyList());val closed by vm.closedNumbers(agentId,selectedDate,session).collectAsState(initial=emptyList());val amounts=totals.associate{it.digit to it.amount};val specialMap=special.associate{it.digit to it.amount};val closedSet=closed.map{it.digit}.toSet();AppScaffold(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အကွက်စာရင်း"),onBack){p->LazyVerticalGrid(GridCells.Fixed(5),Modifier.fillMaxSize().padding(p),contentPadding=PaddingValues(8.dp),horizontalArrangement=Arrangement.spacedBy(5.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){item(span={GridItemSpan(5)}){CherryProfileIdentity(vm,ProfileKind.CUSTOMER,customerId,digitCustomer?.name ?: "ထိုးသား",Modifier.fillMaxWidth())};item(span={GridItemSpan(5)}){Column{PremiumDateInput(dateText,{dateText=it;language.setDate(it)},"ရက်စွဲ");Row{DrawSession.entries.forEach{draw->PremiumSelectionChip(session==draw,{session=draw;language.setSession(draw)},label={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(draw.label))},modifier=Modifier.padding(end=8.dp))}}}};item(span={GridItemSpan(5)}){Text("ကန့်သတ်ချက်: ${all?.amount?:"မရှိ"}",Modifier.padding(10.dp),style=MaterialTheme.typography.titleLarge)};items((0..99).toList()){n->val digit=n.toString().padStart(2,'0');val isClosed=digit in closedSet;val isSpecial=digit in specialMap;Surface(color=when{isClosed->MaterialTheme.colorScheme.errorContainer;isSpecial->MaterialTheme.colorScheme.secondaryContainer;else->MaterialTheme.colorScheme.surfaceVariant},shape=MaterialTheme.shapes.small){Column(Modifier.aspectRatio(.84f).padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){Text(digit,fontWeight=FontWeight.Black);Text((amounts[digit]?:0L).mmk(),style=MaterialTheme.typography.labelSmall);if(isClosed)Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပိတ်"),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.error) else if(isSpecial)Text("အထူး ${specialMap[digit]!!.mmk()}",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.secondary)}}}}}}
@Composable
fun TotalListScreen(vm: LedgerViewModel, agentId: Long, onBack: () -> Unit) {
    // Legacy route now uses the same digit calculation and layout as Agent Dashboard.
    AgentDigitTotalsWorkspace(vm, onBack, initialAgentId = agentId)
}

@Composable
fun ClosedNumberScreen(vm: LedgerViewModel, agentId: Long, onBack: () -> Unit) {
    ClosedPatternStandaloneScreen(vm, agentId, onBack)
}
@Composable fun FormatScreen(onBack:()->Unit){
    val rows = listOf(
        "လက်ဖြင့် / Messenger" to "စာရင်းတစ်စောင်လုံး Paste လုပ်နိုင်သည်။ ဥပမာ 456ခွေပူး1000၊ 20.39R2000၊ 9ပါ1000",
        "ပါဝါ" to "05 50 16 61 27 72 38 83 49 94 • ပါဝါ/Power",
        "နက္ခတ်" to "07 70 18 81 24 42 35 53 69 96 • နက္ခတ်/နက်ခတ်",
        "အပူး" to "00 11 22 33 44 55 66 77 88 99 • အပူး/ပူး",
        "ညီအကို" to "20 ဆက်စပ်အတွဲဂဏန်းများ • ညီအကို/ညီကို",
        "အခွေ" to "345ခွေ1000 → 34 43 45 54 35 53 • အခွေ/ခွေ",
        "အခွေပူး" to "345ခွေပူး1000 → အခွေ 6 ကွက်နှင့် 33 44 55 • အခွေပူး/ခွေပူး",
        "ပတ်သီး" to "9ပါ1000 → 9 ပါဝင်သော 19 ကွက် • ပါ/အပါ/ပတ်/ပတ်သီး",
        "ထိပ်စည်း" to "9ထိပ်1000 → 90…99 • ထိပ်စည်း/ထိပ်",
        "နောက်ပိတ်" to "9နောက်1000 → 09…99 • နောက်ပိတ်/နောက်",
        "စုံမ" to "ရှေ့စုံ၊ နောက်မ • 25 ကွက် • စုံမ1000",
        "မစုံ" to "ရှေ့မ၊ နောက်စုံ • 25 ကွက် • မစုံ1000",
        "စုံစုံ" to "ရှေ့စုံ၊ နောက်စုံ • 25 ကွက် • စုံစုံ1000",
        "မမ" to "ရှေ့မ၊ နောက်မ • 25 ကွက် • မမ1000",
        "R / ပြောင်းပြန်" to "11R1000 → 11 တစ်ကွက် 2000 ကျပ် • R/r/ပြန်/ပြောင်းပြန်",
    )
    AppScaffold(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထည့်သွင်းပုံ"),onBack){ p->
        LazyColumn(
            Modifier.fillMaxSize().padding(p),
            contentPadding=PaddingValues(AppDimens.screen),
            verticalArrangement=Arrangement.spacedBy(10.dp)
        ) {
            item { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထည့်သွင်းပုံ လမ်းညွှန်"),style=MaterialTheme.typography.headlineSmall) }
            items(rows){(title,body)->
                OutlinedCard {
                    Column(Modifier.padding(16.dp)) {
                        Text(title,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                        Text(body,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
@Composable
fun CommissionScreen(vm: LedgerViewModel, id: Long, onBack: () -> Unit) {
    val language = LocalLanguage.current
    val customer by vm.customer(id).collectAsState(initial = null)
    var value by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(customer) {
        customer?.let {
            value = (it.commissionRateBasisPoints / 100.0).toString().removeSuffix(".0")
        }
    }
    AppScaffold(language.translate("ကော်မရှင်နှုန်းထား"), onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).cherryFinancialBackground()
                .imePadding().verticalScroll(rememberScrollState())
                .padding(AppDimens.screen).padding(bottom = LedgerControlDimensions.fabSafeBottom),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CherryProfileIdentity(
                vm, ProfileKind.CUSTOMER, id,
                customer?.name ?: "ထိုးသား", Modifier.fillMaxWidth(),
            )
            Text(
                language.translate("ဒီထိုးသားအတွက် ကော်မရှင်ရာခိုင်နှုန်းကို သတ်မှတ်ပါ"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Input(
                value, { value = it.filter { ch -> ch.isDigit() || ch == '.' }.take(6) },
                "ရာခိုင်နှုန်း", true, KeyboardType.Decimal,
            )
            // Keep the existing percentage explanation and monetary validation semantics.
            Text(
                language.translate("ဥပမာ 15 ဆိုလျှင် 15% ဖြစ်ပါသည်။ ငွေတွက်ချက်မှုကို တိကျသော basis-point စနစ်ဖြင့် ပြုလုပ်ပါသည်။"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            FormActions(
                onBack,
                { vm.updateCommission(id, value) { value = ""; onBack() } },
                value.toBigDecimalOrNull()?.let {
                    it >= java.math.BigDecimal.ZERO && it <= java.math.BigDecimal(100)
                } == true,
            )
        }
    }
}

@Composable
fun LimitScreen(vm: LedgerViewModel, id: Long, onBack: () -> Unit) {
    val language = LocalLanguage.current
    var dateText by rememberSaveable { mutableStateOf(language.selectedDate) }
    var session by rememberSaveable { mutableStateOf(language.selectedSession) }
    val date = runCatching { LocalDate.parse(dateText) }.getOrElse { LocalDate.now() }
    val limitCustomer by vm.customer(id).collectAsStateWithLifecycle(initialValue = null)
    val all by vm.allLimit(id, date, session).collectAsStateWithLifecycle(initialValue = null)
    val specials by vm.specialLimits(id, date, session).collectAsStateWithLifecycle(initialValue = emptyList())
    var allText by rememberSaveable { mutableStateOf("") }
    var digit by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var pendingSpecial by remember { mutableStateOf<SpecialLimitEntity?>(null) }
    LaunchedEffect(all, date, session) { allText = all?.amount?.toString() ?: "" }
    pendingSpecial?.let { value ->
        AlertDialog(
            onDismissRequest = { pendingSpecial = null },
            title = { Text(language.translate("အထူးကန့်သတ်ချက်ဖျက်မည်လား")) },
            text = { Text(value.digit + " အတွက် " + value.amount.mmk() + " ကန့်သတ်ချက်ကို ဖျက်မည်လား?") },
            confirmButton = {
                Cherry3DCompactPrimaryButton({ vm.removeSpecialLimit(value); pendingSpecial = null }) {
                    Text(language.translate("ဖျက်မည်"))
                }
            },
            dismissButton = {
                Cherry3DCompactSecondaryButton({ pendingSpecial = null }) { Text(language.translate("မလုပ်ပါ")) }
            },
        )
    }
    AppScaffold(language.translate("ကန့်သတ်ပမာဏ"), onBack) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).cherryFinancialBackground().imePadding(),
            contentPadding = PaddingValues(AppDimens.screen),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CherryProfileIdentity(
                    vm, ProfileKind.CUSTOMER, id,
                    limitCustomer?.name ?: "ထိုးသား", Modifier.fillMaxWidth(),
                )
            }
            item {
                PremiumDateInput(dateText, { dateText = it; language.setDate(it) }, "ရက်စွဲ")
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DrawSession.entries.forEach { draw ->
                        PremiumSelectionChip(
                            session == draw,
                            { session = draw; language.setSession(draw) },
                            label = { Text(language.translate(draw.label)) },
                        )
                    }
                }
            }
            item {
                Text(
                    language.translate("ဒီ Session အတွက် အားလုံးကန့်သတ်ချက်"),
                    style = MaterialTheme.typography.titleLarge,
                    color = AppColors.PrimaryDeep,
                )
                Input(allText, { allText = it }, "မထည့်ပါက ကန့်သတ်ချက်မရှိပါ", keyboard = KeyboardType.Number)
                PremiumSelectionButton(
                    { vm.updateAllLimit(id, date, session, allText) {} },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(language.translate("သိမ်းမည်")) }
            }
            item {
                HorizontalDivider()
                Text(
                    language.translate("ရွေးချယ်ထားသောဂဏန်းအတွက် ကန့်သတ်ချက်"),
                    style = MaterialTheme.typography.titleLarge,
                    color = AppColors.PrimaryDeep,
                )
                Input(digit, { digit = it.take(2) }, "ဂဏန်း", keyboard = KeyboardType.Number)
                Input(amount, { amount = it }, "ပမာဏ", keyboard = KeyboardType.Number)
                PremiumSelectionButton(
                    { vm.addSpecialLimit(id, date, session, digit, amount); digit = ""; amount = "" },
                    enabled = BetParser.validDigit(digit) && amount.toLongOrNull()?.let { it > 0 } == true,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(language.translate("သိမ်းမည်")) }
            }
            items(specials) { limit ->
                Row(
                    Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small)
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(limit.digit + "  →  " + limit.amount.mmk(), Modifier.weight(1f))
                    Cherry3DCompactSecondaryButton({ pendingSpecial = limit }) { Text(language.translate("ဖယ်ရှားမည်")) }
                }
            }
        }
    }
}
@Composable fun WinningHubScreen(onInput: () -> Unit, onView: () -> Unit, onBack: () -> Unit) {
    AppScaffold(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထီပေါက်စဉ်"), onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).cherryFinancialBackground().padding(AppDimens.screen), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ResultViewCard("ပေါက်ဂဏန်းထည့်ရန်", "ထွက်ဂဏန်းကို ရက်နှင့်အချိန်အလိုက် ထည့်ရန်", Icons.Default.Edit, onInput, Modifier.fillMaxWidth())
            ResultViewCard("ထီပေါက်စဉ်ကြည့်ရန်", "ရက်အလိုက်၊ အပတ်စဉ်၊ လစဉ် ကြည့်ရန်", Icons.Default.CalendarMonth, onView, Modifier.fillMaxWidth())
        }
    }
}

@Composable fun WinningNumberScreen(vm: LedgerViewModel, mode: String = "input", onBack: () -> Unit) {
    val winners by vm.winners.collectAsStateWithLifecycle()
    val historyResults by vm.historyResults.collectAsStateWithLifecycle()
    val closedDays by vm.closedDays.collectAsStateWithLifecycle()
    val language = LocalLanguage.current
    var date by rememberSaveable { mutableStateOf(language.selectedDate) }
    var session by rememberSaveable { mutableStateOf(language.selectedSession) }
    LaunchedEffect(language.selectedDate, language.selectedSession) { date = language.selectedDate; session = language.selectedSession }
    var digit by rememberSaveable { mutableStateOf("") }
    var showForm by rememberSaveable(mode) { mutableStateOf(mode == "input") }
    var resultView by rememberSaveable(mode) { mutableStateOf(if (mode == "view") "daily" else "") }
    var pendingDelete by remember { mutableStateOf<WinningNumberEntity?>(null) }
    var notice by rememberSaveable { mutableStateOf("") }
    val existing = winners.firstOrNull { it.date.toString() == date && it.session == session }
    val recoveredDaily by vm.dailyResults.collectAsStateWithLifecycle()
    val recoveryLocks by vm.historyManualLocks.collectAsStateWithLifecycle()
    val displayToday=java.time.LocalDate.now(java.time.ZoneId.of("Asia/Yangon"))
    val displayClosedDates=remember(closedDays,historyResults,recoveredDaily,winners,recoveryLocks,displayToday) {
        closedDays.map { it.date }.toSet() +
            historicalClosureHints(historyResults,recoveredDaily,winners,recoveryLocks,displayToday)
    }
    val displayWinners = remember(winners, historyResults, recoveredDaily, recoveryLocks, displayToday) {
        buildMap<Pair<LocalDate, DrawSession>, WinningNumberEntity> {
            historyResults.forEach { h ->
                if (BetParser.validDigit(h.morning2d)) put(h.date to DrawSession.MORNING, WinningNumberEntity(-h.date.toEpochDay() * 10, h.date, DrawSession.MORNING, h.morning2d, 0L, 0L))
                if (BetParser.validDigit(h.evening2d)) put(h.date to DrawSession.EVENING, WinningNumberEntity(-h.date.toEpochDay() * 10 - 1, h.date, DrawSession.EVENING, h.evening2d, 0L, 0L))
            }
            priorDailyDisplayDigits(recoveredDaily,recoveryLocks,displayToday).forEach { (key,number) ->
                val (day,draw)=key
                put(key, WinningNumberEntity(-day.toEpochDay()*10-draw.ordinal,day,draw,number,0L,0L))
            }
            recoveryLocks.forEach{remove(it.date to it.session)}
            winners.forEach { put(it.date to it.session, it) }
        }.values.toList()
    }

    pendingDelete?.let { winner ->
        AlertDialog(
            containerColor = finalPremiumDialogColor, tonalElevation = 0.dp,
            onDismissRequest = { pendingDelete = null },
            title = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပေါက်ဂဏန်းဖျက်မည်လား")) },
            text = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("${winner.date} ${winner.session.label} မှ ${winner.digit} ကို ဖျက်မလား?", "Delete ${winner.digit} for ${winner.date} • ${com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(winner.session.label)}?")) },
            confirmButton = { FinalPremiumTextButton(onClick = { vm.deleteWinner(winner) { notice = it }; pendingDelete = null }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဖျက်မည်")) } },
            dismissButton = { FinalPremiumTextButton(onClick = { pendingDelete = null }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မလုပ်ပါ")) } },
        )
    }

    AppScaffold(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထီပေါက်စဉ်"), onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).cherryFinancialBackground(), contentPadding = PaddingValues(AppDimens.screen), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရက်စွဲနှင့် အချိန်အလိုက် ရလဒ်များကို စီမံပါ"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (mode == "view") item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ResultViewCard("ရက်အလိုက်", "တစ်ရက်", Icons.Default.Today, { resultView = "daily"; showForm = false }, Modifier.weight(1f).height(108.dp))
                    ResultViewCard("အပတ်စဉ်", "တစ်ပတ်", Icons.Default.DateRange, { resultView = "weekly"; showForm = false }, Modifier.weight(1f).height(108.dp))
                    ResultViewCard("လစဉ်", "တစ်လ", Icons.Default.CalendarMonth, { resultView = "monthly"; showForm = false }, Modifier.weight(1f).height(108.dp))
                }
            }
            if (mode == "view") item {
                PremiumDateInput(date, { date = it; language.setDate(it) }, when (resultView) { "weekly" -> "ကြည့်မည့်အပတ်"; "monthly" -> "ကြည့်မည့်လ"; else -> "ကြည့်မည့်ရက်" })
            }
            if (shouldShowWinningNumberForm(showForm, resultView)) {
                item {
                    FinalPremiumPane(contentPadding = 20.dp, itemSpacing = 13.dp) {
                            Text(if (existing == null) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပေါက်ဂဏန်းအသစ်") else com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပေါက်ဂဏန်းပြင်ရန်"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            PremiumDateInput(date, { date = it; language.setDate(it) }, "ရက်စွဲ")
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DrawSession.entries.forEach { draw ->
                                    Cherry3DSelectionChip(
                                        selected = session == draw,
                                        onClick = finalPremiumFeedback { session = draw; language.setSession(draw) },
                                        modifier = Modifier.weight(1f),
                                        label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(draw.label)) },
                                    )
                                }
                            }
                            if (existing != null) {
                                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("${existing.date} ${existing.session.label} • လက်ရှိ ${existing.digit}", "${existing.date} ${com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(existing.session.label)} • Current ${existing.digit}"), color = MaterialTheme.colorScheme.primary)
                                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပေါက်ဂဏန်းအသစ် ထည့်ပြီး ပြင်ဆင်ပါ"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Input(digit, { digit = it.filter { ch -> ch in '0'..'9' }.take(2) }, "ပေါက်ဂဏန်း 00–99", true, KeyboardType.Number)
                            if (notice.isNotBlank()) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(notice), color = MaterialTheme.colorScheme.primary)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FinalPremiumOutlinedButton({ digit = "" }, Modifier.weight(1f)) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရှင်းမည်")) }
                                FinalPremiumSelectionButton(
                                    onClick = {
                                        runCatching { LocalDate.parse(date) }.getOrNull()?.let { parsedDate ->
                                            if (existing == null) vm.saveWinner(parsedDate, session, digit, { digit = ""; notice = "သိမ်းပြီးပါပြီ" }) { notice = it }
                                            else vm.updateWinner(existing, parsedDate, session, digit, { digit = ""; notice = "ပြင်ဆင်ပြီးပါပြီ" }) { notice = it }
                                        }
                                    },
                                    enabled = BetParser.validDigit(digit),
                                    modifier = Modifier.weight(1f),
                                ) { Text(if (existing == null) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("သိမ်းမည်") else com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပြင်ဆင်မည်")) }
                            }
                    }
                }
            } else if (mode == "view" && resultView.isNotBlank()) {
                val selected = runCatching { LocalDate.parse(date) }.getOrElse { LocalDate.now() }
                item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(when(resultView) { "daily" -> "ရက်အလိုက်ရလဒ်"; "weekly" -> "အပတ်စဉ်ရလဒ်"; else -> "လစဉ်ရလဒ်" }), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); FinalPremiumTextButton({ resultView = ""; showForm = true }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပြန်ထည့်ရန်")) } } }
                item {
                    when (resultView) {
                        "daily" -> WinningDayCard(selected, displayWinners.filter { it.date == selected }, selected in displayClosedDates)
                        "weekly" -> {
                            val monday = selected.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                            WinningWeekGrid(monday, displayWinners, displayClosedDates)
                        }
                        else -> {
                            val first = selected.withDayOfMonth(1)
                            val last = selected.withDayOfMonth(selected.lengthOfMonth())
                            WinningMonthGrid(first, last, displayWinners, displayClosedDates)
                        }
                    }
                }
            } else if (mode == "view" && displayWinners.isEmpty() && displayClosedDates.isEmpty()) {
                item { EmptyState(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မှတ်တမ်းမရှိသေးပါ"), "အသစ်ထည့်ရန်မှ ပေါက်ဂဏန်းကို ထည့်ပါ") }
            } else if (mode == "view") {
                (displayWinners.map { it.date } + displayClosedDates).distinct().sortedDescending().forEach { day ->
                    val dayWinners = displayWinners.filter { it.date == day }
                    item {
                        FinalPremiumPane(contentPadding = 16.dp, itemSpacing = 10.dp, elevation = 2.dp) {
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(day.displayDate(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                DrawSession.entries.forEach { draw ->
                                    val winner = dayWinners.firstOrNull { it.session == draw }
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(Modifier.weight(1f)) {
                                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(draw.label), fontWeight = FontWeight.SemiBold)
                                            Text(if (winner != null) com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ပေါက်ဂဏန်း ${winner.digit}", "Winning digit: ${winner.digit}") else if (day in displayClosedDates) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပိတ်") else com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မထည့်ရသေးပါ"), color = if (winner != null) MaterialTheme.colorScheme.primary else if (day in displayClosedDates) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (winner != null) {
                                            val isLocalWinner = winners.any { it.date == winner.date && it.session == winner.session }
                                            if (isLocalWinner) {
                                                FinalPremiumTextButton({ date = winner.date.toString(); session = winner.session; digit = winner.digit; resultView = ""; showForm = true }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပြင်မည်")) }
                                                FinalPremiumTextButton({ pendingDelete = winner }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဖျက်မည်")) }
                                            } else {
                                                Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("History Result"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable private fun ResultViewCard(title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier.finalPremiumPress(interaction)
            .finalPremiumGlass(premiumSelectorShape, 3.dp, 1.5.dp)
            .clickable(interactionSource = interaction, indication = null,
                role = androidx.compose.ui.semantics.Role.Button,
                onClick = finalPremiumFeedback(onClick)),
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, null, tint = AppColors.Primary, modifier = Modifier.size(22.dp))
            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(title), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(description), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable private fun WinningWeekGrid(monday: LocalDate, winners: List<WinningNumberEntity>, closedDays: Set<LocalDate>) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) { listOf("တနင်္လာ", "အင်္ဂါ", "ဗုဒ္ဓဟူး", "ကြာသပတေး", "သောကြာ").forEach { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(it), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) } }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) { (0L..4L).forEach { offset -> val day = monday.plusDays(offset); WinningGridCell(day, winners.filter { it.date == day }, day in closedDays) } }
    }
}

@Composable private fun WinningMonthGrid(first: LocalDate, last: LocalDate, winners: List<WinningNumberEntity>, closedDays: Set<LocalDate>) {
    val weekdays = buildList { var day = first; while (!day.isAfter(last)) { if (day.dayOfWeek.value <= 5) add(day); day = day.plusDays(1) } }
    val leading = if (first.dayOfWeek.value <= 5) first.dayOfWeek.value - 1 else 0
    val cells: List<LocalDate?> = List(leading) { null } + weekdays
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) { listOf("တနင်္လာ", "အင်္ဂါ", "ဗုဒ္ဓဟူး", "ကြာသပတေး", "သောကြာ").forEach { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(it), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) } }
        cells.chunked(5).forEach { week -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) { week.forEach { day -> if (day == null) Spacer(Modifier.weight(1f).height(112.dp)) else WinningGridCell(day, winners.filter { it.date == day }, day in closedDays) }; repeat(5 - week.size) { Spacer(Modifier.weight(1f).height(112.dp)) } } }
    }
}

@Composable private fun RowScope.WinningGridCell(date: LocalDate, winners: List<WinningNumberEntity>, closed: Boolean) {
    val dateLabel = date.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
    val shape = MaterialTheme.shapes.small
    Surface(Modifier.weight(1f).height(112.dp).clip(shape)
        .background(Brush.verticalGradient(if (closed)
            listOf(Color(0xFFFFF0F2), Color(0xFFFAD7DD))
            else listOf(Color.White, Color(0xFFFCEAF2)))),
        color = Color.Transparent, shape = shape, border = BorderStroke(1.dp, if (closed) AppColors.Stone else Color.White)) {
        Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(dateLabel, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
            DrawSession.entries.forEach { draw -> val winner = winners.firstOrNull { it.session == draw }; Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(if (draw == DrawSession.MORNING) com.myanmar.ledger2d.core.design.LocalLanguage.current.text("မနက်","AM") else com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ည","PM"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(winner?.digit ?: if (closed) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပိတ်") else "—", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = if (winner == null) MaterialTheme.colorScheme.onSurfaceVariant else AppColors.Primary) } }
        }
    }
}

@Composable private fun WinningDayCard(date: LocalDate, winners: List<WinningNumberEntity>, closed: Boolean, compact: Boolean = false) {
    val dateLabel = date.format(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH))
    ElevatedCard(
        modifier = Modifier.fillMaxWidth().finalPremiumGlass(MaterialTheme.shapes.small, 1.dp),
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.elevatedCardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = if (compact) 7.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(if (compact) 92.dp else 110.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(dateLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                if (closed) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပိတ်ရက်"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
            DrawSession.entries.forEach { draw ->
                val winner = winners.firstOrNull { it.session == draw }
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(draw.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(winner?.digit ?: if (closed) com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပိတ်") else "—", style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = if (winner != null) AppColors.Primary else if (closed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (draw == DrawSession.MORNING) Spacer(Modifier.width(8.dp))
            }
        }
    }
}
@Composable
fun ScopedWinningScreen(vm: LedgerViewModel, scope: String, id: Long, onBack: () -> Unit) {
    val language = LocalLanguage.current
    var dateText by rememberSaveable { mutableStateOf(language.selectedDate) }
    var session by rememberSaveable { mutableStateOf(language.selectedSession) }
    LaunchedEffect(language.selectedDate, language.selectedSession) { dateText = language.selectedDate; session = language.selectedSession }
    val revision by vm.revision.collectAsStateWithLifecycle()
    val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
    val history by vm.historyResults.collectAsStateWithLifecycle()
    val localWinner by vm.winner(date ?: LocalDate.now(), session).collectAsStateWithLifecycle(initialValue = null)
    val report by produceState<DrawReport?>(null, date, session, id, scope, revision) {
        value = date?.let { if (scope == "agent") vm.agentReport(id, it, session, true) else vm.customerReport(id, it, session, true) }
    }
    AppScaffold(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထီပေါက်စဉ်"), onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(AppDimens.screen), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                PremiumDateInput(dateText, { dateText = it; language.setDate(it) }, "ရက်စွဲ")
                Row { DrawSession.entries.forEach { draw -> PremiumSelectionChip(session == draw, { session = draw; language.setSession(draw) }, label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(draw.label)) }, modifier = Modifier.padding(end = 8.dp)) } }
            }
            item {
                val historicalDigit = history.firstOrNull { it.date == date }?.let { if (session == DrawSession.MORNING) it.morning2d else it.evening2d }
                val shownDigit = localWinner?.digit ?: historicalDigit?.takeIf { BetParser.validDigit(it) }
                if (report == null) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရက်စွဲကို စစ်ဆေးပါ")) else if (shownDigit == null) UnavailableState(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထီပေါက်ဂဏန်း မရှိသေးပါ")) else ReportCard(report!!.calculation, shownDigit)
            }
        }
    }
}

@Composable
fun ReportScreen(vm: LedgerViewModel, scope: String, id: Long, onBack: () -> Unit) {
    if (scope == "agent") {
        AgentStatementWorkspace(vm, onBack, initialAgentId = id.takeIf { it > 0L })
        return
    }
    if (scope == "customer") {
        CustomerReviewWorkspace(vm, "report", onBack, initialCustomerId = id)
        return
    }
    val language = LocalLanguage.current
    var dateText by rememberSaveable { mutableStateOf(language.selectedDate) }
    var session by rememberSaveable { mutableStateOf(language.selectedSession) }
    LaunchedEffect(language.selectedDate, language.selectedSession) { dateText = language.selectedDate; session = language.selectedSession }
    var after by rememberSaveable { mutableStateOf(false) }
    var weekly by rememberSaveable { mutableStateOf(false) }
    val revision by vm.revision.collectAsStateWithLifecycle()
    val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
    val report by produceState<DrawReport?>(null, date, session, id, scope, after, revision) {
        value = date?.let { if (scope == "agent") vm.agentReport(id, it, session, after) else vm.customerReport(id, it, session, after) }
    }
    val customerRows by produceState<List<AgentCustomerReportRow>>(emptyList(), date, session, id, scope, after, revision) {
        value = if (scope == "agent" && date != null) vm.agentCustomerReport(id, date, session, after) else emptyList()
    }
    val weeklyReport by produceState<WeeklyReport?>(null, date, id, after, weekly, revision) {
        value = if (scope == "customer" && weekly && date != null) vm.weeklyCustomerReport(id, date, after) else null
    }
    AppScaffold(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အစီရင်ခံစာ"), onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(AppDimens.screen), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                BilingualText(if (scope == "customer") "ရက်အလိုက်" else "ထိုးသားအလိုက်\nCustomer-by-customer", primaryStyle=MaterialTheme.typography.headlineSmall)
                PremiumDateInput(dateText, { dateText = it; language.setDate(it) }, "ရက်စွဲ")
                Row { DrawSession.entries.forEach { draw -> PremiumSelectionChip(session == draw, { session = draw; language.setSession(draw) }, label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(draw.label)) }, modifier = Modifier.padding(end = 8.dp)) } }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    PremiumSelectionChip(selected=!after, onClick={after=false}, label={BilingualText("ဂဏန်းမထွက်ခင်\nBefore", primaryStyle=MaterialTheme.typography.labelLarge, secondaryStyle=MaterialTheme.typography.labelMedium)})
                    PremiumSelectionChip(selected=after, onClick={after=true}, label={BilingualText("ဂဏန်းထွက်ပြီးချိန်\nAfter", primaryStyle=MaterialTheme.typography.labelLarge, secondaryStyle=MaterialTheme.typography.labelMedium)})
                }
                if (scope == "customer") {
                    Row { PremiumSelectionChip(!weekly, { weekly = false }, label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရက်အလိုက်")) }, modifier = Modifier.padding(end = 8.dp)); PremiumSelectionChip(weekly, { weekly = true }, label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အပတ်စဉ်")) }) }
                }
            }
            if (scope == "customer" && weekly) {
                weeklyReport?.let { report ->
                    report.rows.chunked(DrawSession.entries.size).forEach { dayRows ->
                        item { WeeklyDayCard(dayRows, after) }
                    }
                    item { AnalysisMetric("အပတ်စဉ် ထိုးကြေးစုစုပေါင်း", report.totalBet.mmk()); AnalysisMetric("အပတ်စဉ် ကော်မရှင်", report.commission.mmk()); if (after) AnalysisMetric("အပတ်စဉ် လျော်ပေးငွေ", report.payout.mmk()); AnalysisMetric("အပတ်စဉ် ရှုံး/မြတ်", report.profitLoss.mmk()) }
                }
            } else if (scope == "agent" && after && report?.winnerAvailable != true) {
                item { UnavailableState(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထီပေါက်ပြီးချိန်အတွက် ရလဒ်မရှိသေးပါ")) }
            } else if (scope == "agent") {
                item {
                    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small).padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဖောက်သည်"), Modifier.weight(1.2f), fontWeight = FontWeight.Bold)
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထိုးကြေး"), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("လျော်"), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ကော်မရှင်"), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရှုံး/မြတ်"), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    }
                }
                items(customerRows) { row ->
                    Row(Modifier.fillMaxWidth().padding(vertical=12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(row.customer.name, Modifier.weight(1.2f), fontWeight = FontWeight.SemiBold)
                            Text(row.calculation.totalBet.mmk(), Modifier.weight(1f))
                            Text(row.calculation.payout.mmk(), Modifier.weight(1f))
                            Text(row.calculation.commission.mmk(), Modifier.weight(1f))
                            Text(row.calculation.profitLoss.mmk(), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        }
                }
                if (customerRows.isNotEmpty()) item {
                    val total = customerRows.map { it.calculation }.reduce { a, b -> DrawCalculation(Math.addExact(a.totalBet,b.totalBet), 0, Math.addExact(a.winningStake,b.winningStake), Math.addExact(a.payout,b.payout), Math.addExact(a.commission,b.commission), Math.addExact(a.profitLoss,b.profitLoss)) }
                    ReportCard(total, null)
                }
            } else {
                item { if (report == null) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ရက်စွဲကို စစ်ဆေးပါ")) else if (after && !report!!.winnerAvailable) UnavailableState(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ထီပေါက်ပြီးချိန်အတွက် ရလဒ်မရှိသေးပါ")) else ReportCard(report!!.calculation, report!!.winningDigit) }
            }
        }
    }
}

@Composable private fun WeeklyDayCard(rows: List<com.myanmar.ledger2d.core.domain.WeeklyDrawRow>, after: Boolean) { OutlinedCard(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(rows.first().date.displayDate(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); rows.forEach { row -> Surface(Modifier.fillMaxWidth(), color = if (row.session == DrawSession.MORNING) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .35f) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .35f), shape = MaterialTheme.shapes.small, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) { Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(row.session.label), fontWeight = FontWeight.Bold); if (after && row.winningDigit != null) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ပေါက်ဂဏန်း ${row.winningDigit}","Winning digit: ${row.winningDigit}"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }; if (row.calculation == null) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အချက်အလက် မရှိသေးပါ"), color = MaterialTheme.colorScheme.onSurfaceVariant) else { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ထိုးကြေး ${row.calculation.totalBet.mmk()} • ကော်မရှင် ${row.calculation.commission.mmk()}","Stake: ${row.calculation.totalBet.mmk()} • Commission: ${row.calculation.commission.mmk()}")); if (after) Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("လျော် ${row.calculation.payout.mmk()} • ရှုံး/မြတ် ${row.calculation.profitLoss.mmk()}","Payout: ${row.calculation.payout.mmk()} • P/L: ${row.calculation.profitLoss.mmk()}")) } } } } } } }

@Composable fun ReportCard(c: DrawCalculation, winner: String?) {
    val profitColor = if (c.profitLoss < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    ElevatedCard(shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အစီရင်ခံစာ"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black); Text(if (winner == null) com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ဂဏန်းမထွက်ခင်","Before result") else com.myanmar.ledger2d.core.design.LocalLanguage.current.text("ပေါက်ဂဏန်း $winner","Winning digit: $winner"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            HorizontalDivider()
            FinancialMetric("စုစုပေါင်းအကွက်", "${c.distinctSlots} ကွက်")
            FinancialMetric("စုစုပေါင်းထိုးကြေး", c.totalBet.mmk())
            FinancialMetric("ပေါက်ကြေး", c.winningStake.mmk())
            FinancialMetric("လျော်ပေးငွေ", c.payout.mmk())
            HorizontalDivider()
            FinancialMetric("ကော်မရှင်ရငွေ", c.commission.mmk())
            FinancialMetric("ရှုံး / မြတ်", c.profitLoss.mmk(), valueColor = profitColor, emphasized = true)
        }
    }
}

@Composable private fun FinancialMetric(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface, emphasized: Boolean = false, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal)
        Text(value, color = valueColor, fontWeight = if (emphasized) FontWeight.Black else FontWeight.SemiBold, textAlign = TextAlign.End)
    }
}

@Composable fun UnavailableState(text: String) {
    Text(LocalLanguage.current.translate(text), Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.medium).padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer)
}

@Composable
fun AnalysisScreen(vm: LedgerViewModel, id: Long, onBack: () -> Unit) {
    CustomerReviewWorkspace(vm, "analysis", onBack, initialCustomerId = id)
}
@Composable fun AnalysisMetric(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical=10.dp), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(label), style=MaterialTheme.typography.bodyMedium); Text(value, fontWeight=FontWeight.Bold, color=MaterialTheme.colorScheme.primary) }
}
@Composable fun ClosedDayScreen(vm: LedgerViewModel, onBack: () -> Unit) {
    val days by vm.closedDays.collectAsStateWithLifecycle()
    var dateText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var notice by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<ClosedDayEntity?>(null) }
    pendingDelete?.let { day -> AlertDialog(containerColor=finalPremiumDialogColor,tonalElevation=0.dp,onDismissRequest={pendingDelete=null}, title={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပိတ်ရက်ဖျက်မည်လား"))}, text={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("${day.date.displayDate()} ကို ပြန်ဖွင့်မည်လား?","Reopen ${day.date.displayDate()}?"))}, confirmButton={FinalPremiumTextButton({vm.removeClosedDay(day);pendingDelete=null}){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဖျက်မည်"))}}, dismissButton={FinalPremiumTextButton({pendingDelete=null}){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မလုပ်ပါ"))}}) }
    AppScaffold(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပိတ်ရက်"), onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).cherryFinancialBackground().padding(AppDimens.screen), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("သတ်မှတ်ထားသော ပိတ်ရက်များတွင် စာရင်းအသစ် လက်မခံပါ"), style=MaterialTheme.typography.bodyMedium, color=MaterialTheme.colorScheme.onSurfaceVariant)
            PremiumDateInput(dateText, { dateText = it }, "ရက်စွဲ")
            FinalPremiumSelectionButton(onClick = { runCatching { LocalDate.parse(dateText) }.getOrNull()?.let { vm.addClosedDay(it) { notice = it } } }, modifier=Modifier.fillMaxWidth()) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပိတ်ရက်သတ်မှတ်မည်")) }
            if (notice.isNotBlank()) Text(notice, color = MaterialTheme.colorScheme.error)
            if(days.isEmpty()) EmptyState(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပိတ်ရက် မရှိသေးပါ"), "ရက်စွဲတစ်ခုရွေးပြီး ပိတ်ရက်သတ်မှတ်ပါ") else LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) { items(days, key = { it.id }) { day -> ElevatedCard(modifier=Modifier.fillMaxWidth().finalPremiumGlass(premiumSelectorShape, 2.dp), shape=premiumSelectorShape, colors=CardDefaults.elevatedCardColors(containerColor=Color.Transparent), elevation=CardDefaults.elevatedCardElevation(defaultElevation=0.dp)) { ListItem(colors=ListItemDefaults.colors(containerColor=Color.Transparent), headlineContent = { Text(day.date.displayDate(), fontWeight=FontWeight.Bold) }, supportingContent={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စာရင်းအသစ် လက်မခံပါ"))}, trailingContent = { FinalPremiumTextButton(onClick = { pendingDelete = day }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဖယ်ရှားမည်")) } }) } } }
        }
    }
}
@Composable fun BetHistoryScreen(
    vm: LedgerViewModel,
    customerId: Long,
    onEdit: (BetEntryWithLines) -> Unit,
    onBack: () -> Unit,
    onVoucherPreview: (LocalDate, DrawSession, List<Long>) -> Unit,
) {
    val language = LocalLanguage.current
    var dateText by rememberSaveable { mutableStateOf(language.selectedDate) }
    var session by rememberSaveable { mutableStateOf(language.selectedSession) }
    LaunchedEffect(language.selectedDate, language.selectedSession) { dateText = language.selectedDate; session = language.selectedSession }
    val selectedDate = runCatching { LocalDate.parse(dateText) }.getOrElse { LocalDate.now() }
    val historyCustomer by vm.customer(customerId).collectAsStateWithLifecycle(initialValue = null)
    val observedEntries by vm.customerEntries(customerId, selectedDate, session).collectAsState(initial = emptyList())
    val entries = remember(observedEntries) { betEntriesInSubmissionOrder(observedEntries) }
    var voucherMode by rememberSaveable(customerId, dateText, session.name) { mutableStateOf(false) }
    var voucherIds by rememberSaveable(customerId, dateText, session.name) { mutableStateOf(arrayListOf<Long>()) }
    val selectedVoucherIds = voucherSelectedEntryIds(entries, customerId, selectedDate, session, voucherIds)
    var pendingDelete by remember { mutableStateOf<BetEntryEntity?>(null) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    deleteError?.let{msg->AlertDialog(onDismissRequest={deleteError=null},title={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စာရင်းဖျက်မရပါ"))},text={Text(msg)},confirmButton={Cherry3DCompactPrimaryButton({deleteError=null}){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("OK"))}})}
    var expandedEntry by remember { mutableStateOf<BetEntryWithLines?>(null) }
    expandedEntry?.let { record ->
        AlertDialog(onDismissRequest = { expandedEntry = null }, confirmButton = { Cherry3DCompactPrimaryButton({ expandedEntry = null }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပိတ်မည်")) } }, title = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အကွက်အသေးစိတ်ကြည့်ရန်")) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(transactionDisplayText(record.entry.inputFormat, record.entry.sourceText), fontWeight = FontWeight.Bold)
                HorizontalDivider()
                LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(record.lines, key = { it.id }) { line -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(line.digit, fontWeight = FontWeight.Bold); Text(line.amount.mmk()) } }
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("Total"), fontWeight = FontWeight.Bold); Text(record.lines.sumOf { it.amount }.mmk(), fontWeight = FontWeight.Black) }
                Text(language.text("${record.lines.size} ကွက်", "${record.lines.size} entries"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        })
    }
    pendingDelete?.let { entry -> AlertDialog(onDismissRequest={pendingDelete=null}, title={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စာရင်းဖျက်မည်လား"))}, text={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဒီစာရင်းကို အပြီးဖျက်မလား?"))}, confirmButton={Cherry3DCompactPrimaryButton(onClick={vm.deleteBet(entry){deleteError=it};pendingDelete=null}){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဖျက်မည်"))}}, dismissButton={Cherry3DCompactSecondaryButton(onClick={pendingDelete=null}){Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("မလုပ်ပါ"))}}) }
    AppScaffold(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("သွင်းထားသောစာရင်း"), onBack,
        cherryPage=if(voucherMode||pendingDelete!=null||expandedEntry!=null)null else historyCustomer?.let{
            CherryPage(CherryScreen.History,it.agentId,customerId,runCatching{LocalDate.parse(dateText)}.getOrNull(),session)
        }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).cherryFinancialBackground(), contentPadding = PaddingValues(AppDimens.screen), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                CherryProfileIdentity(vm, ProfileKind.CUSTOMER, customerId, historyCustomer?.name ?: "ထိုးသား", Modifier.fillMaxWidth())
            }
            item {
                PremiumDateInput(dateText, { dateText = it; language.setDate(it) }, "ရက်စွဲ")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DrawSession.entries.forEach { draw ->
                        PremiumSelectionChip(session == draw, { session = draw; language.setSession(draw) },
                            label = { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(draw.label)) })
                    }
                }
            }
            if (entries.isNotEmpty()) item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Cherry3DCompactSecondaryButton(onClick = { voucherMode = !voucherMode; voucherIds = arrayListOf() }) {
                        Text(language.text(
                            if (voucherMode) "မလုပ်တော့ပါ" else "ဘောင်ချာထုတ်ရန်",
                            if (voucherMode) "Cancel" else "Create voucher",
                        ))
                    }
                }
                if (voucherMode) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(language.text("စာရင်းများကို ရွေးပါ", "Select transactions"))
                        Cherry3DCompactSecondaryButton(onClick = {
                            voucherIds = if (selectedVoucherIds.size == entries.size) arrayListOf()
                                else ArrayList(entries.map { it.entry.id })
                        }) {
                            Text(language.text(
                                if (selectedVoucherIds.size == entries.size) "အားလုံးဖြုတ်" else "အားလုံးရွေး",
                                if (selectedVoucherIds.size == entries.size) "Clear all" else "Select all",
                            ))
                        }
                    }
                }
            }
            if (entries.isEmpty()) item { EmptyState(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စာရင်းမရှိသေးပါ"), "အတည်ပြုထားသော စာရင်းမရှိသေးပါ") }
            items(entries, key = { it.entry.id }) { record ->
                ElevatedCard {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        if (voucherMode) {
                            Checkbox(checked = record.entry.id in selectedVoucherIds, onCheckedChange = { checked ->
                                voucherIds = ArrayList(if (checked) voucherIds + record.entry.id
                                    else voucherIds.filterNot { it == record.entry.id })
                            })
                        }
                        Column(Modifier.weight(1f)) {
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("${record.entry.drawDate} • ${record.entry.drawSession.label}", "${record.entry.drawDate} • ${com.myanmar.ledger2d.core.design.LocalLanguage.current.translate(record.entry.drawSession.label)}"), fontWeight = FontWeight.Bold)
                            Text(transactionDisplayText(record.entry.inputFormat, record.entry.sourceText), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.text("${record.lines.sumOf { it.amount }.mmk()} • ${record.lines.size} အကွက်", "${record.lines.sumOf { it.amount }.mmk()} • ${record.lines.size} digits"), fontWeight = FontWeight.Bold)
                            if (!voucherMode) Cherry3DCompactSecondaryButton(onClick = { expandedEntry = record }, contentPadding = PaddingValues(0.dp)) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("အကွက်အသေးစိတ်ကြည့်ရန်")) }
                        }
                        if (!voucherMode) Column { Cherry3DCompactSecondaryButton(onClick = { onEdit(record) }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ပြင်မည်")) }; Cherry3DCompactSecondaryButton(onClick = { pendingDelete = record.entry }) { Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ဖယ်ရှားမည်")) } }
                    }
                }
            }
            if (voucherMode && entries.isNotEmpty()) item {
                val voucherTotal = betEntriesTotal(entries.filter { it.entry.id in selectedVoucherIds })
                Text(language.text(
                    "ရွေးထားသောစာရင်း ${selectedVoucherIds.size} ခု • ထိုးကြေး ${voucherTotal.amount.mmk()}",
                    "${selectedVoucherIds.size} selected • Stake ${voucherTotal.amount.mmk()}",
                ), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Cherry3DActionButton(
                    onClick = { onVoucherPreview(selectedDate, session, selectedVoucherIds) },
                    enabled = selectedVoucherIds.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(language.text("ဘောင်ချာအကြိုကြည့်ရန်", "Preview voucher")) }
            }
        }
    }
}
@Composable fun SettingsScreen(vm: LedgerViewModel, onBack:()->Unit){
    val language = LocalLanguage.current
    val sectionTypography = LedgerTypographyStandard.style(LedgerTextRole.SECTION_TITLE, language.code)
    val helperTypography = LedgerTypographyStandard.style(LedgerTextRole.HELPER, language.code)
    val selectorFeedback = finalPremiumFeedback { }
    val agents by vm.agents.collectAsStateWithLifecycle()
    val defaultAgent = agents.firstOrNull { it.id == language.defaultAgentId }
    val customers by vm.customers(language.defaultAgentId).collectAsStateWithLifecycle(initialValue = emptyList())
    val defaultCustomer = customers.firstOrNull { it.id == language.defaultCustomerId }

    AppScaffold(language.text("ဆက်တင်များ", "Settings"), onBack) { p ->
        Column(
            Modifier.fillMaxSize().padding(p).cherryManagementScreenBackground()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(
                language.text("အမြဲပြမည့် ရွေးချယ်မှုများ", "Default workspace selection"),
                style = sectionTypography, color = AppColors.PrimaryDeep,
            )
            Text(
                language.text(
                    "ရွေးထားသော ဒိုင်၊ ထိုးသားကို အလိုအလျောက်ပြမည်။",
                    "Show the selected agent and customer automatically.",
                ),
                style = helperTypography, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FinalPremiumPane(contentPadding = 10.dp, itemSpacing = 6.dp) {
                PremiumScopeDropdown(
                    language.text("Agent ရွေးရန်", "Select agent"),
                    defaultAgent?.name ?: language.text("ဒိုင်ရွေးရန်", "Select agent"),
                    agents.map { it.id to it.name }, language.defaultAgentId,
                    Modifier.fillMaxWidth(), compact = true,
                    avatar = { photoId -> CherryProfileAvatar(vm.profilePhotos, ProfileKind.AGENT, photoId, Modifier.size(32.dp)) },
                ) { selectorFeedback(); language.setDefaultAgent(it) }
                PremiumScopeDropdown(
                    language.text("Customer ရွေးရန်", "Select customer"),
                    defaultCustomer?.name ?: if (language.defaultAgentId > 0)
                        language.text("Customer ရွေးရန်", "Select customer")
                    else language.text("Agent အရင်ရွေးပါ", "Select agent first"),
                    if (language.defaultAgentId > 0) customers.map { it.id to it.name } else emptyList(),
                    language.defaultCustomerId, Modifier.fillMaxWidth(),
                    enabled = language.defaultAgentId > 0, compact = true,
                    avatar = { photoId -> CherryProfileAvatar(vm.profilePhotos, ProfileKind.CUSTOMER, photoId, Modifier.size(32.dp)) },
                ) { selectorFeedback(); language.setDefaultCustomer(it) }
            }

            Text(
                language.text("အတိတ်ရလဒ်များ", "Historical results"),
                style = sectionTypography, color = AppColors.PrimaryDeep,
            )
            FinalPremiumPane(contentPadding = 10.dp, itemSpacing = 6.dp) {
                val historyUpdate by vm.historyUpdate.collectAsStateWithLifecycle()
                FinalPremiumSelectionButton(
                    onClick = vm::updateHistory,
                    enabled = historyUpdate !is HistoryUpdateState.Working,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(language.text("အတိတ်ရလဒ်များ အပ်ဒိတ်လုပ်ရန်", "Update historical results"))
                }
                when (val state = historyUpdate) {
                    HistoryUpdateState.Idle -> Text(
                        language.text("မနေ့အထိ လိုနေသော ရလဒ်များ ဖြည့်မည်။",
                            "Fill missing results through yesterday."),
                        style = helperTypography, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HistoryUpdateState.Working -> Text(
                        language.text("ရလဒ်မှတ်တမ်းများ ဖြည့်စွက်နေပါသည်…", "Updating history results…"),
                        style = helperTypography,
                    )
                    is HistoryUpdateState.Success -> Text(
                        state.message, style = helperTypography, color = AppColors.PrimaryDeep,
                    )
                    is HistoryUpdateState.Error -> Text(
                        state.message, style = helperTypography, color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            // Backup/restore workflow stays unchanged; only its local presentation is polished.
            CherryBackupSettings()

            Text(
                language.text("ဘာသာစကား", "Language"),
                style = sectionTypography, color = AppColors.PrimaryDeep,
            )
            FinalPremiumPane(contentPadding = 4.dp, itemSpacing = 0.dp) {
                SettingsActionPair(
                    radioGroup = true,
                    first = { modifier ->
                        SettingsLanguageChoice(language.translate("မြန်မာ"), language.code == "my",
                            modifier) { language.set("my") }
                    },
                    second = { modifier ->
                        SettingsLanguageChoice(language.translate("English"), language.code == "en",
                            modifier) { language.set("en") }
                    },
                )
            }
        }
    }
}
@Composable fun SimpleListScreen(title:String,onBack:()->Unit,subtitle:String,rows:List<String>){AppScaffold(title,onBack){p->LazyColumn(Modifier.fillMaxSize().padding(p),contentPadding=PaddingValues(AppDimens.screen),verticalArrangement=Arrangement.spacedBy(10.dp)){item{Text(subtitle,style=MaterialTheme.typography.headlineSmall)};items(rows){OutlinedCard{Text(it,Modifier.fillMaxWidth().padding(16.dp),style=MaterialTheme.typography.bodyLarge)}}}}}

@Composable fun OperationalBottomBar(selected:String,onNavigate:(String)->Unit,onQuickEntry:()->Unit){
    NavigationBar(containerColor=MaterialTheme.colorScheme.surface){
        NavigationBarItem(selected=="home",{onNavigate("home")},icon={Icon(Icons.Default.Home,null)},label={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("ယနေ့"))})
        NavigationBarItem(selected=="ledger",{onNavigate("ledger")},icon={Icon(Icons.Default.ListAlt,null)},label={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စာရင်း"))})
        NavigationBarItem(selected=="quick",onQuickEntry,icon={Icon(Icons.Default.AddCircle,null)},label={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("သွင်းရန်"))})
        NavigationBarItem(selected=="manage",{onNavigate("manage")},icon={Icon(Icons.Default.Settings,null)},label={Text(com.myanmar.ledger2d.core.design.LocalLanguage.current.translate("စီမံရန်"))})
    }
}
