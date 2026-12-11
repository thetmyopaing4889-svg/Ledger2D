@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.myanmar.ledger2d.feature.main

import android.content.Context
import com.myanmar.ledger2d.core.design.AppColors
import com.myanmar.ledger2d.core.domain.CherrySuccessSnapshot
import com.myanmar.ledger2d.core.domain.CherrySuccessEngine
import com.myanmar.ledger2d.core.domain.CherryVerifiedHistory
import com.myanmar.ledger2d.core.domain.HistoricDraw
import com.myanmar.ledger2d.core.model.DrawSession
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed as listItemsIndexed
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class RulesShelfCategory(val id: String, val mm: String, val en: String)
private val shelfCategories = listOf(
    RulesShelfCategory("digits", "0–9 ဂဏန်းမူ", "0–9 digit rules"),
    RulesShelfCategory("double", "အပူးမူ", "Doubles"),
    RulesShelfCategory("born", "မွေးဂဏန်း", "Born pairs"),
    RulesShelfCategory("groups", "အုပ်စု / ဘရိတ်", "Groups / BK"),
    RulesShelfCategory("days", "နေ့ / အချိန်", "Days / sessions"),
    RulesShelfCategory("special", "အသေ / အထူး", "Cut / special"),
)

private data class BookColors(
    val page: Color,
    val paper: Color,
    val panel: Color,
    val ink: Color,
    val softInk: Color,
    val accent: Color,
    val border: Color,
    val spine: Color,
)

@Composable
private fun readerColors(): BookColors =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) BookColors(
        page = Color(0xFF181114),
        paper = Color(0xFF24191E),
        panel = Color(0xFF3B252E),
        ink = Color(0xFFFFF5F7),
        softInk = Color(0xFFD8BFC7),
        accent = Color(0xFFFF9CB3),
        border = Color(0xFF6E394B),
        spine = AppColors.Primary,
    ) else BookColors(
        page = Color(0xFFFFF6F8),
        paper = Color.White,
        panel = AppColors.Blush,
        ink = AppColors.Ink,
        softInk = Color(0xFF6D5D64),
        accent = AppColors.Accent,
        border = Color(0xFFF3D2DE),
        spine = AppColors.Primary,
    )

/**
 * A source-accurate, book-first Rules library.
 *
 * Book mode: ORIGINAL titled source subsections -> book-cover shelf -> same-screen
 * expanded paper with the COMPLETE source text. No new navigation destination.
 *
 * Number mode: the original digit-first design. Select a digit and read ALL
 * five original table-column rules together; doubles / born pairs have their
 * own category and selectors. Never reinterpret the source percentages.
 */
@Composable
internal fun TwoDRulesLibraryScreen(
    en: Boolean,
    confirmedHistory: List<HistoricDraw>,
    historyReady: Boolean,
    successSnapshots: List<CherrySuccessSnapshot>?,
    archiveError: Boolean,
    modifier: Modifier = Modifier,
) {
    fun tr(mm: String, english: String) = if (en) english else mm
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = readerColors()
    val source = remember(context) {
        runCatching {
            context.assets.open("two_d_rules_source.txt")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()
    }
    // Source remains immutable and powers the existing number-first catalog.
    // The curated reader asset only controls book titles, tables and examples.
    val readerSource = remember(context) {
        runCatching {
            context.assets.open("two_d_rules_reader.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()
    }
    val library = remember(source, readerSource) {
        if (source == null || readerSource == null) null else runCatching {
            Pair(TwoDReaderCatalog.booksFromJson(readerSource), TwoDRulesCatalog.fromSource(source))
        }.getOrNull()
    }
    val books = library?.first.orEmpty()
    val catalog = library?.second
    val successReady = successSnapshots != null && historyReady
    val successPeriod = remember(context) { CherrySuccessPeriodPreference.read(context) }
    val confirmedLatest = remember(confirmedHistory) {
        CherryVerifiedHistory.normalize(confirmedHistory).asReversed()
    }
    val confirmedByTarget = remember(confirmedLatest) {
        confirmedLatest.associate {
            com.myanmar.ledger2d.core.model.DrawIdentity(it.date,it.session) to it.digit
        }
    }
    val allCompletedEvidence = remember(confirmedByTarget, successSnapshots, successReady) {
        if (!successReady) emptyList()
        else CherrySuccessEngine.completed(successSnapshots.orEmpty(), confirmedByTarget)
    }
    val completedByTarget = remember(allCompletedEvidence) {
        allCompletedEvidence.associateBy { it.snapshot.target }
    }
    val periodCompletedEvidence = remember(confirmedLatest, completedByTarget, successPeriod) {
        confirmedLatest.take(successPeriod).mapNotNull {
            completedByTarget[com.myanmar.ledger2d.core.model.DrawIdentity(it.date,it.session)]
        }
    }
    val allowedIds = remember(books) { books.flatMap { it.rules }.map { it.id }.toSet() }
    // Draw and math marks use the exact 10/20 confirmed-draw window selected in Better Data.
    val scores = remember(periodCompletedEvidence, allowedIds) {
        CherryLibrarySuccessBridge.scoredCompleted(periodCompletedEvidence, allowedIds)
    }
    val periodSourceEvidence = remember(periodCompletedEvidence, allowedIds) {
        CherryLibraryPresentation.projected(CherryLibrarySourceEvidence.scoredCompleted(periodCompletedEvidence, allowedIds))
    }
    val allSourceEvidence = remember(allCompletedEvidence, allowedIds) {
        CherryLibraryPresentation.projected(CherryLibrarySourceEvidence.scoredCompleted(allCompletedEvidence, allowedIds))
    }
    // Born lifetimes and weekly coverage remain complete; draw/cut evidence follows the selected period.
    val sourceEvidence = remember(periodSourceEvidence, allSourceEvidence) {
        CherryLibraryPresentation.mergeForPresentation(periodSourceEvidence, allSourceEvidence)
    }
    val originalByScoreKey = remember(books) {
        books.flatMap { book -> book.rules.map { rule ->
            CherryLibraryPresentation.key(book.id, rule) to rule
        } }.toMap()
    }
    val periodEngineRecords = remember(periodCompletedEvidence, originalByScoreKey) {
        CherryLibraryArchive.build(periodCompletedEvidence, originalByScoreKey.keys)
    }
    val engineRecords = remember(allCompletedEvidence, originalByScoreKey) {
        CherryLibraryArchive.build(allCompletedEvidence, originalByScoreKey.keys)
    }
    val rankEngineRecords = remember(periodEngineRecords, engineRecords) {
        CherryLibraryArchive.mergeForPresentation(periodEngineRecords, engineRecords)
    }
    // The success shelf includes every linked success in the active Better Data period,
    // plus complete born/weekly lifetimes. All historical evidence remains in History.
    val engineExtras = remember(rankEngineRecords) {
        CherryLibraryArchive.successfulExtras(rankEngineRecords)
    }
    val successEntries = remember(books,scores,sourceEvidence,rankEngineRecords,originalByScoreKey,engineExtras) {
        val canonical = CherrySuccessfulShelf.entries(books, scores, sourceEvidence) { book, entry ->
            CherryLibraryPresentation.key(book.id, entry)
        }
        val known = canonical.map { it.key }.toSet()
        val more = originalByScoreKey.keys.filterNot { it in known }.mapNotNull { key ->
            val kinds = rankEngineRecords[key].orEmpty().mapNotNull(CherryLibraryArchive::sourceKind).toSet()
            if (kinds.isEmpty()) null else CherrySuccessfulShelf.Entry(key,kinds)
        }
        val extraEntries = engineExtras.mapNotNull { (key,record) ->
            CherryLibraryArchive.sourceKind(record)?.let { CherrySuccessfulShelf.Entry(key,setOf(it)) }
        }
        CherryLibraryPresentation.ranked(canonical + more + extraEntries, scores, sourceEvidence, rankEngineRecords)
    }
    val successItems = remember(successEntries, engineExtras, originalByScoreKey) {
        val extrasByKey = engineExtras.toMap()
        successEntries.mapNotNull { entry ->
            originalByScoreKey[entry.key]?.let { entry.key to it } ?: extrasByKey[entry.key]?.let { record ->
                // A record-only row is not inserted into or saved as a canonical source formula.
                val source = TwoDReaderRule(entry.key,record.name,0,"",emptyList(),null)
                entry.key to TwoDReaderBookEntry(source,record.name,"",null,emptyList())
            }
        }
    }
    val shelfBooks = remember(books, successItems) {
        if (books.isEmpty()) emptyList()
        else listOf(TwoDReaderBook(
            id = "category-success", title = "အောင်ခဲ့သောမူများ",
            pastel = "#FADDE5", legacyBookIds = emptyList(),
            rules = successItems.map { it.second },
        )) + books
    }
    val prefs = remember(context) {
        context.getSharedPreferences("two_d_rules_favorites", Context.MODE_PRIVATE)
    }
    var favorites by remember {
        mutableStateOf(prefs.getStringSet("ids", emptySet())?.toSet().orEmpty())
    }
    // Older builds saved the 16 source-topic cover IDs. Convert those IDs to
    // the nine category shelves rather than silently losing saved references.
    LaunchedEffect(books) {
        if (books.isNotEmpty()) {
            val upgraded = TwoDReaderCatalog.migrateSavedBookIds(favorites, books)
            if (upgraded != favorites) {
                favorites = upgraded
                prefs.edit().putStringSet("ids", upgraded).apply()
            }
        }
    }
    fun toggleFavorite(id: String) {
        val changed = if (id in favorites) favorites - id else favorites + id
        favorites = changed
        prefs.edit().putStringSet("ids", changed).apply()
    }

    var view by rememberSaveable { mutableStateOf("books") }
    var openedBookId by rememberSaveable { mutableStateOf<String?>(null) }
    var numberCategory by rememberSaveable { mutableStateOf("digits") }
    // New number-first overview. Keep all older category screens available.
    var numberExperience by rememberSaveable { mutableStateOf("lookup") }
    var lookupKind by rememberSaveable { mutableStateOf("digit") }
    var lookupPairInput by rememberSaveable { mutableStateOf("00") }
    var digit by rememberSaveable { mutableStateOf("0") }
    var doublePair by rememberSaveable { mutableStateOf("00") }
    var bornPair by rememberSaveable { mutableStateOf("01") }
    var bornInput by rememberSaveable { mutableStateOf("01") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // Only an explicit search navigation highlights/scrolls the opened book.
    var focusedRuleIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var highlightedQuery by rememberSaveable { mutableStateOf("") }
    var sheet by remember { mutableStateOf<String?>(null) }
    var selectedScoreRuleId by remember { mutableStateOf<String?>(null) }
    var selectedSourceEvidence by remember { mutableStateOf<String?>(null) }
    val successRuleKeys = remember(successItems) { successItems.map { it.first } }
    var selectedEngineEvidence by remember { mutableStateOf<String?>(null) }
    var selectedMarkKey by remember { mutableStateOf<String?>(null) }
    var showEngineArchive by remember { mutableStateOf(false) }
    val openedBook = shelfBooks.firstOrNull { it.id == openedBookId }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    if (sheet != null) {
        ModalBottomSheet(
            onDismissRequest = { sheet = null },
            sheetState = sheetState,
            containerColor = colors.paper,
        ) {
            when (sheet) {
                "search" -> {
                    Text(
                        tr("မူဝါဒ ရှာဖွေရန်", "Search rules"),
                        color = colors.ink,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it.take(80) },
                        label = { Text(tr("မူခေါင်းစဉ်၊ စာသား သို့မဟုတ် ဂဏန်း",
                            "Rule title, content, or number")) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                Cherry3DIconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close,
                                        tr("ရှာဖွေမှုရှင်းရန်", "Clear search"))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    )
                    val matches = remember(books, searchQuery) {
                        TwoDReaderSearch.find(books, searchQuery)
                    }
                    if (searchQuery.isNotBlank()) {
                        Text(
                            tr("တွေ့ရှိသော မူ ${matches.size} ခု",
                                "${matches.size} matching rules"),
                            color = colors.softInk,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp),
                        contentPadding = PaddingValues(vertical = 10.dp),
                    ) {
                        if (searchQuery.isBlank()) {
                            item {
                                Text(
                                    tr("မူခေါင်းစဉ်၊ စာသား သို့မဟုတ် 77 ကဲ့သို့ ဂဏန်းတစ်ခု ရိုက်ရှာပါ။",
                                        "Type a rule title, phrase, or a number such as 77."),
                                    modifier = Modifier.padding(20.dp),
                                    color = colors.softInk,
                                )
                            }
                        } else {
                            listItems(matches, key = { "${it.bookId}:${it.entryIndex}" }) { hit ->
                                Surface(
                                    onClick = {
                                        view = "books"
                                        openedBookId = hit.bookId
                                        focusedRuleIndex = hit.entryIndex
                                        highlightedQuery = searchQuery.trim()
                                        sheet = null
                                        keyboard?.hide()
                                    },
                                    color = Color.Transparent,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(
                                            horizontal = 20.dp, vertical = 12.dp,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Default.MenuBook, null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(20.dp))
                                        Column(
                                            Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(
                                                hit.bookTitle,
                                                color = colors.accent,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            ReaderDigitsText(
                                                value = hit.ruleTitle,
                                                color = colors.ink,
                                                fontSize = 16.sp,
                                                lineHeight = 24.sp,
                                                highlightQuery = searchQuery,
                                            )
                                            if (hit.excerpt.isNotBlank()) {
                                                ReaderDigitsText(
                                                    value = hit.excerpt,
                                                    color = colors.softInk,
                                                    fontSize = 14.sp,
                                                    lineHeight = 22.sp,
                                                    highlightQuery = searchQuery,
                                                )
                                            }
                                        }
                                        Icon(Icons.Default.ChevronRight, null,
                                            tint = colors.softInk)
                                    }
                                }
                                HorizontalDivider(color = colors.border)
                            }
                            if (matches.isEmpty()) {
                                item {
                                    Text(tr("သက်ဆိုင်သော မူ မတွေ့ပါ။", "No matching rule."),
                                        modifier = Modifier.padding(20.dp),
                                        color = colors.softInk)
                                }
                            }
                        }
                    }
                }
                "saved" -> {
                    Text(
                        tr("မှတ်သားထားသော မူဝါဒများ", "Saved rules"),
                        color = colors.ink,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                    val saved = shelfBooks.filter { "book:" + it.id in favorites }
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 450.dp),
                        contentPadding = PaddingValues(bottom = 20.dp),
                    ) {
                        if (saved.isEmpty()) {
                            item {
                                Text(tr("မှတ်သားထားသော စာအုပ် မရှိသေးပါ။",
                                    "No saved books yet."),
                                    color = colors.softInk, modifier = Modifier.padding(20.dp))
                            }
                        }
                        listItems(saved, key = { it.id }) { book ->
                            Surface(
                                onClick = {
                                    view = "books"
                                    openedBookId = book.id
                                    focusedRuleIndex = null
                                    highlightedQuery = ""
                                    sheet = null
                                }, color = Color.Transparent,
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(18.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Default.Bookmark, null, tint = colors.accent)
                                    Text(book.title, modifier = Modifier.weight(1f),
                                        color = colors.ink)
                                }
                            }
                            HorizontalDivider(color = colors.border)
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = modifier.background(colors.page)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        // First visible layer: title plus the compact opt-in search action.
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.AutoStories, null, tint = colors.accent,
                modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(9.dp))
            Text(
                tr("မူဝါဒ ရွေးချယ်ရန်", "Choose a rules reference"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            Surface(
                onClick = { sheet = "search" },
                shape = RoundedCornerShape(10.dp),
                color = colors.panel,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(tr("ရှာဖွေရန်", "Search"), color = colors.accent,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold)
                    Icon(Icons.Default.Search,
                        tr("မူဝါဒ ရှာဖွေရန်", "Search"),
                        tint = colors.accent, modifier = Modifier.size(18.dp))
                }
            }
            Cherry3DIconButton(onClick = { sheet = "saved" }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.BookmarkBorder,
                    tr("မှတ်သားထားသော မူများ", "Saved rules"),
                    tint = colors.accent, modifier = Modifier.size(21.dp))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth()
                .background(colors.panel, RoundedCornerShape(12.dp)).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                "books" to tr("မူဝါဒအလိုက်", "By rule"),
                "numbers" to tr("ဂဏန်းအလိုက်", "By number"),
            ).forEach { (mode, label) ->
                Surface(
                    onClick = { view = mode },
                    color = if (view == mode) colors.accent else Color.Transparent,
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        Modifier.height(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            color = if (view == mode) colors.paper else colors.ink,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        if (archiveError) {
            Text(
                tr("အောင်ချက်မှတ်တမ်း ဖတ်၍မရပါ။ မူအမှတ်ကို ယာယီမပြပါ။",
                    "Success archive unavailable; scores are hidden."),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
            )
        } else if (!successReady) {
            Text(
                tr("အောင်ချက်မှတ်တမ်း ဖတ်နေသည်…", "Reading success archive…"),
                color = colors.softInk,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        if (library == null) {
            Surface(
                modifier = Modifier.fillMaxWidth().weight(1f),
                shape = RoundedCornerShape(16.dp),
                color = colors.paper,
            ) {
                Box(Modifier.padding(18.dp), contentAlignment = Alignment.Center) {
                    Text(tr("မူရင်းစာတမ်းကို ဖတ်မရပါ။ မူအတု မပြပါ။",
                        "Original source unavailable. No invented rules displayed."),
                        color = colors.ink)
                }
            }
        } else if (view == "books") {
            if (openedBook == null) {
                // Shelves of ORIGINAL source subsection titles, not synthetic
                // mini-rules or five artificially split table columns.
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 15.dp, top = 3.dp),
                ) {
                    shelfBooks.firstOrNull { it.id == "category-success" }?.let { success ->
                        item(key = success.id, span = { GridItemSpan(maxLineSpan) }) {
                            RulesSuccessCover(success.title) {
                                openedBookId = success.id
                                focusedRuleIndex = null
                                highlightedQuery = ""
                            }
                        }
                    }
                    gridItems(shelfBooks.filterNot { it.id == "category-success" }, key = { it.id }) { book ->
                        RulesBookCover(
                            book = book, colors = colors,
                            onClick = {
                                openedBookId = book.id
                                focusedRuleIndex = null
                                highlightedQuery = ""
                            },
                        )
                    }
                }
            } else {
                // The cover opens INTO the same screen, replacing the shelf.
                RulesOpenedBook(
                    book = openedBook,
                    colors = colors,
                    scores = scores,
                    sourceEvidence = sourceEvidence,
                    allSourceEvidence = allSourceEvidence,
                    onSourceEvidence = { selectedSourceEvidence=it },
                    successReady = successReady,
                    archiveError = archiveError,
                    successPeriod = successPeriod,
                    successRuleKeys = successRuleKeys,
                    engineRecords = engineRecords,
                    rankEngineRecords = rankEngineRecords,
                    onEngineEvidence = { selectedEngineEvidence = it },
                    onAllEvidence = { showEngineArchive = true },
                    onScoreSelected = { selectedScoreRuleId = it },
                    onMarkSelected = { selectedMarkKey = it },
                    en = en,
                    favorite = "book:" + openedBook.id in favorites,
                    onClose = {
                        openedBookId = null
                        focusedRuleIndex = null
                        highlightedQuery = ""
                    },
                    highlightedQuery = highlightedQuery,
                    focusedRuleIndex = focusedRuleIndex,
                    onFavorite = { toggleFavorite("book:" + openedBook.id) },
                    onCopy = { clipboard.setText(AnnotatedString(openedBook.originalText)) },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
        } else {
            val catalog = library.second
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "lookup" to tr("ဂဏန်းရွေး၍ကြည့်ရန်", "Number lookup"),
                        "original" to tr("မူရင်းအုပ်စုများ", "Original categories"),
                    ).forEach { (id, label) ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            onClick = { numberExperience = id },
                            color = if (numberExperience == id)
                                colors.accent else colors.panel,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Box(
                                Modifier.height(38.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (numberExperience == id)
                                        colors.paper else colors.ink,
                                )
                            }
                        }
                    }
                }
                if (numberExperience == "lookup") {
                    NumberFirstLookupScreen(
                        catalog = catalog,
                        addedBooks = books,
                        onOpenAddedRule = { hit ->
                            view = "books"
                            openedBookId = hit.bookId
                            focusedRuleIndex = hit.entryIndex
                            highlightedQuery = if (lookupKind=="digit") digit
                                else lookupPairInput
                        },
                        en = en,
                        colors = colors,
                        selectedDigit = digit,
                        onDigitSelected = { digit = it },
                        kind = lookupKind,
                        onKindSelected = { lookupKind = it },
                        pairInput = lookupPairInput,
                        onPairInputChanged = { lookupPairInput = it },
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                } else {
                    // Preserve the whole prior six-category number reader,
                    // including its selector state and copy-original action.
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    shelfCategories.forEach { category ->
                        Surface(
                            onClick = { numberCategory = category.id },
                            color = if (numberCategory == category.id)
                                colors.accent else colors.panel,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                if (en) category.en else category.mm,
                                color = if (numberCategory == category.id)
                                    colors.paper else colors.ink,
                                modifier = Modifier.padding(
                                    horizontal = 13.dp, vertical = 10.dp),
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                when (numberCategory) {
                    "digits", "double" -> {
                        val doubleMode = numberCategory == "double"
                        val selected = if (doubleMode) doublePair else digit
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            (0..1).forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    (0..4).forEach { col ->
                                        val n = row * 5 + col
                                        val option = if (doubleMode) "$n$n" else "$n"
                                        Surface(
                                            onClick = {
                                                if (doubleMode) doublePair = option
                                                else digit = option
                                            },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected == option) colors.accent
                                                else colors.panel,
                                        ) {
                                            Box(
                                                Modifier.height(43.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    option,
                                                    color = if (selected == option)
                                                        colors.paper else colors.ink,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 18.sp,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "born" -> {
                        val triggerPairs = remember(catalog) {
                            catalog.groupsIn("born").flatMap { it.items }
                                .flatMap { it.sourceNumbers }.distinct().sorted()
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = bornInput,
                                onValueChange = { s ->
                                    if (s.length <= 2 && s.all { it in '0'..'9' }) {
                                        bornInput = s
                                        if (s.length == 2) bornPair = s
                                    }
                                },
                                singleLine = true,
                                label = { Text(tr("ဂဏန်းတွဲ", "Two digits")) },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    if (bornInput.length == 2) bornPair = bornInput
                                    keyboard?.hide()
                                }),
                                modifier = Modifier.width(150.dp),
                            )
                            Text(
                                tr("မွေးဂဏန်းမူ ရှာရန်", "Look up pair triggers"),
                                color = colors.softInk,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            triggerPairs.forEach { pair ->
                                Surface(
                                    onClick = { bornPair = pair; bornInput = pair },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (bornPair == pair) colors.accent
                                        else colors.panel,
                                ) {
                                    Text(
                                        pair,
                                        color = if (bornPair == pair)
                                            colors.paper else colors.ink,
                                        modifier = Modifier.padding(
                                            horizontal = 12.dp, vertical = 9.dp),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }

                val categoryGroups = catalog.groupsIn(numberCategory)
                val digitRules = if (numberCategory == "digits") {
                    categoryGroups.mapNotNull { g ->
                        g.items.firstOrNull { digit in it.sourceNumbers }
                            ?.let { g.title to it }
                    }
                } else emptyList()
                val pairRules = if (numberCategory == "double" ||
                    numberCategory == "born") {
                    val chosen = if (numberCategory == "double")
                        doublePair else bornPair
                    categoryGroups.flatMap { group ->
                        group.items.filter { chosen in it.sourceNumbers }
                            .map { group.title to it }
                    }
                } else emptyList()

                Surface(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    shape = RoundedCornerShape(17.dp),
                    color = colors.paper,
                    border = BorderStroke(1.dp, colors.border),
                ) {
                    Column {
                        Column(
                            modifier = Modifier.weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 15.dp),
                            verticalArrangement = Arrangement.spacedBy(13.dp),
                        ) {
                            Text(
                                when (numberCategory) {
                                    "digits" -> tr("ဂဏန်း ", "Digit ") + digit
                                    "double" -> tr("အပူး ", "Double ") + doublePair
                                    "born" -> tr("မွေးဂဏန်း ", "Pair ") + bornPair
                                    else -> {
                                        val category = shelfCategories.first {
                                            it.id == numberCategory
                                        }
                                        if (en) category.en else category.mm
                                    }
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold, color = colors.accent,
                            )
                            HorizontalDivider(color = colors.border)

                            if (numberCategory in listOf("digits", "double", "born")) {
                                val rules = if (numberCategory == "digits")
                                    digitRules else pairRules
                                if (rules.isEmpty()) {
                                    Text(
                                        tr("သက်ဆိုင်သော မူရင်းမူ မတွေ့ပါ။",
                                            "No original source rule for this selection."),
                                        color = colors.softInk,
                                    )
                                } else {
                                    rules.forEachIndexed { index, (title, entry) ->
                                        SourceRuleCell(
                                            title = title, body = entry.original,
                                            colors = colors,
                                        )
                                        if (index != rules.lastIndex)
                                            HorizontalDivider(color = colors.border)
                                    }
                                }
                            } else {
                                categoryGroups.forEachIndexed { index, group ->
                                    Text(
                                        group.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp, lineHeight = 28.sp,
                                        color = colors.accent,
                                    )
                                    group.items.forEach { entry ->
                                        ReaderDigitsText(
                                            value = entry.original,
                                            fontSize = 17.sp, lineHeight = 29.sp,
                                            color = colors.ink,
                                        )
                                    }
                                    if (index != categoryGroups.lastIndex)
                                        HorizontalDivider(color = colors.border)
                                }
                            }
                        }
                        HorizontalDivider(color = colors.border)
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .padding(horizontal = 15.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                tr("မူရင်းစာသား", "Original source"),
                                color = colors.softInk,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f),
                            )
                            Cherry3DIconButton(
                                onClick = {
                                    val lines = if (numberCategory == "digits") digitRules
                                    else pairRules
                                    val copyText = if (numberCategory in
                                        listOf("digits", "double", "born")) {
                                        lines.joinToString("\n\n") {
                                            it.first + "\n" + it.second.original
                                        }
                                    } else categoryGroups.joinToString("\n\n") { group ->
                                        group.title + "\n" +
                                            group.items.joinToString("\n") { it.original }
                                    }
                                    clipboard.setText(AnnotatedString(copyText))
                                },
                            ) {
                                Icon(Icons.Default.ContentCopy,
                                    tr("မူရင်းကူးယူရန်", "Copy original"),
                                    tint = colors.accent)
                            }
                        }
                    }
                }
                    }
                }
            }
        }
    }

    if (showEngineArchive) {
        RulesEngineArchiveDialog(engineRecords, originalByScoreKey, colors, en,
            onSelect = { showEngineArchive = false; selectedEngineEvidence = it },
            onClose = { showEngineArchive = false })
    }
    selectedMarkKey?.let { key ->
        val mark = CherryLibraryPresentation.displayEvidence(
            scores[key], sourceEvidence[key].orEmpty(), rankEngineRecords[key].orEmpty())
        if (mark != null) {
            val record = CherryLibraryPresentation.matchingArchive(mark,rankEngineRecords[key].orEmpty())
            val component = CherryLibraryPresentation.matchingComponent(mark,sourceEvidence[key].orEmpty())
            if (mark.component == null) {
                // The direct offered-score dialog already uses the selected period.
                LaunchedEffect(key) {
                    selectedMarkKey = null
                    selectedScoreRuleId = key
                }
            } else {
                AlertDialog(
                    onDismissRequest = { selectedMarkKey = null },
                    title = { Text(originalByScoreKey[key]?.title ?: record?.name ?: key,color=colors.accent) },
                    text = {
                        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text(tr("ပြထားသောအမှတ်","Displayed score") + "  " +
                                mark.correct + "/" + mark.evaluated,
                                color=colors.accent,fontWeight=FontWeight.Bold)
                            Text(if (mark.kind == CherrySuccessfulShelf.Kind.BIRTH)
                                tr("သက်တမ်းမှတ်တမ်းအပြည့်အစုံ","Complete lifetime evidence")
                                else tr("နောက်ဆုံး " + successPeriod + " ပွဲ","Latest " + successPeriod + " confirmed draws"),
                                color=colors.softInk,style=MaterialTheme.typography.labelSmall)
                            if (record != null) {
                                RulesEngineRecordList(listOf(record),colors,en,Modifier.heightIn(max=330.dp))
                            } else if (component != null) {
                                Column(Modifier.heightIn(max=330.dp).verticalScroll(rememberScrollState()),
                                    verticalArrangement=Arrangement.spacedBy(6.dp)) {
                                    Text(component.name,color=colors.ink,fontWeight=FontWeight.SemiBold)
                                    Text(when(component.metric) {
                                        CherryLibrarySourceEvidence.Metric.DRAW -> tr("မူရင်း ပွဲအလိုက်","Raw per draw")
                                        CherryLibrarySourceEvidence.Metric.BIRTH -> tr("မူရင်း မွေးမူသက်တမ်း","Raw birth lifetime")
                                        CherryLibrarySourceEvidence.Metric.CUT -> tr("အသေမူ","Exclusion")
                                        CherryLibrarySourceEvidence.Metric.WEEK -> tr("အပတ်စဉ်","Weekly coverage")
                                    },color=colors.softInk)
                                    component.events.forEach { event ->
                                        Text(event.date.toString() + " • " + event.label + " • " + event.detail,
                                            color=colors.ink,style=MaterialTheme.typography.bodySmall)
                                        HorizontalDivider(color=colors.border)
                                    }
                                }
                            }
                            Cherry3DCompactSecondaryButton(onClick={
                                selectedMarkKey=null
                                if (engineRecords[key].orEmpty().isNotEmpty()) selectedEngineEvidence=key
                                else selectedSourceEvidence=key
                            }) { Text(tr("မှတ်တမ်းအားလုံး","All history"),color=colors.accent) }
                        }
                    },
                    confirmButton={Cherry3DCompactPrimaryButton(onClick={selectedMarkKey=null}){Text(tr("ပိတ်","Close"))}},
                )
            }
        } else {
            LaunchedEffect(key) { selectedMarkKey = null }
        }
    }
    selectedEngineEvidence?.let { key ->
        AlertDialog(onDismissRequest={selectedEngineEvidence=null},
            title={Text(originalByScoreKey[key]?.title ?: engineRecords[key]?.firstOrNull()?.name.orEmpty(),color=colors.accent)},
            text={ RulesEngineRecordList(engineRecords[key].orEmpty(), colors, en, Modifier.heightIn(max=450.dp)) },
            confirmButton={Cherry3DCompactPrimaryButton(onClick={selectedEngineEvidence=null}){Text(tr("ပိတ်","Close"))}})
    }
    selectedSourceEvidence?.let { key ->
        val original=books.flatMap{book->book.rules.map{rule->
            CherryLibraryPresentation.key(book.id, rule) to rule
        }}.firstOrNull{it.first==key}?.second
        AlertDialog(onDismissRequest={selectedSourceEvidence=null},
            title={Text(original?.title?:key,color=colors.accent)},
            text={
                Column(Modifier.heightIn(max=430.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    if (engineRecords[key].orEmpty().isNotEmpty())
                        Cherry3DCompactSecondaryButton(onClick={selectedSourceEvidence=null;selectedEngineEvidence=key}) {
                            Text(tr("အောင်ချက်မှတ်တမ်းအပြည့်အစုံ","All linked success records"),color=colors.accent)
                        }
                    Text(tr("မူရင်းမူခွဲအလိုက် မှတ်တမ်း","Original component evidence"),
                        fontWeight=FontWeight.Bold,color=colors.ink)
                    if (allSourceEvidence[key].orEmpty().size > 1)
                        Text(tr("* အမှတ်သည် မူခွဲတစ်ခု၏ အောင်ချက်ဖြစ်သည်။",
                            "* Score is one component, not a combined rule score."),
                            color=colors.softInk,style=MaterialTheme.typography.labelSmall)
                    allSourceEvidence[key].orEmpty().forEach{component->
                        Text(component.name,fontWeight=FontWeight.SemiBold,color=colors.ink)
                        val metric=when(component.metric) {
                            CherryLibrarySourceEvidence.Metric.DRAW->tr("တစ်ပွဲချင်း","Per draw")
                            CherryLibrarySourceEvidence.Metric.BIRTH->tr("မွေးမူသက်တမ်း","Birth lifetime")
                            CherryLibrarySourceEvidence.Metric.WEEK->tr("အပတ်စဉ် မှတ်တမ်း","Weekly coverage")
                            CherryLibrarySourceEvidence.Metric.CUT->tr("အသေမူ","Exclusion")
                        }
                        Text(metric + if(component.metric==CherryLibrarySourceEvidence.Metric.WEEK) ""
                            else " • ${component.correct}/${component.evaluated}"+
                                if(component.unresolved>0) " • ${component.unresolved} "+tr("မဆုံးဖြတ်ရသေး","unresolved") else "",
                            color=colors.softInk,style=MaterialTheme.typography.bodySmall)
                        component.events.forEach{event->
                            Text("${event.date} • ${event.label} • ${event.detail}",
                                color=colors.ink,style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },confirmButton={Cherry3DCompactPrimaryButton(onClick={selectedSourceEvidence=null}){Text(tr("ပိတ်","Close"))}})
    }
    selectedScoreRuleId?.let { id ->
        scores[id]?.let { score ->
            val original = books.flatMap { book ->
                book.rules.map { entry ->
                    CherryLibraryPresentation.key(book.id, entry) to entry
                }
            }.firstOrNull { it.first == id }?.second
            AlertDialog(
                onDismissRequest = { selectedScoreRuleId = null },
                title = {
                    Text(original?.title ?: id, color = colors.accent)
                },
                text = {
                    Column(
                        Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (engineRecords[id].orEmpty().isNotEmpty())
                            Cherry3DCompactSecondaryButton(onClick={selectedScoreRuleId=null;selectedEngineEvidence=id}) {
                                Text(tr("အောင်ချက်မှတ်တမ်းအပြည့်အစုံ","All linked success records"),color=colors.accent)
                            }
                        Text(
                            tr("နောက်ဆုံး " + successPeriod + " ပွဲ • ဖြတ်ပြီးအောင်ချက်",
                                "Latest " + successPeriod + " confirmed draws • Offered-pair checks") +
                                "  ${score.correct}/${score.eligible}  (${score.percent}%)",
                            fontWeight = FontWeight.Bold, color = colors.ink,
                        )
                        score.events.forEach { event ->
                            Column(
                                Modifier.fillMaxWidth()
                                    .background(colors.panel, RoundedCornerShape(8.dp))
                                    .padding(9.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    "${event.target.date} • " +
                                        (if (event.target.session == DrawSession.MORNING)
                                            tr("မနက်", "AM") else tr("ညနေ", "PM")) +
                                        " • ${event.winning}",
                                    color = colors.ink,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    (if (event.correct) tr("မှန်", "Hit") else tr("လွဲ", "Miss")) +
                                        " • ${event.pairCount} " +
                                        tr("ကွက်", "pairs"),
                                    color = if (event.correct) Color(0xFF16854E) else colors.softInk,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Cherry3DCompactPrimaryButton(onClick = { selectedScoreRuleId = null }) {
                        Text(tr("ပိတ်", "Close"))
                    }
                },
            )
        }
    }
}

/**
 * Primary number-first experience. Every card renders ORIGINAL source text;
 * inferred mentions are clearly separated from source/trigger conditions.
 */
@Composable
private fun NumberFirstLookupScreen(
    catalog: TwoDRulesCatalog,
    addedBooks: List<TwoDReaderBook>,
    onOpenAddedRule: (TwoDReaderSearchHit) -> Unit,
    en: Boolean,
    colors: BookColors,
    selectedDigit: String,
    onDigitSelected: (String) -> Unit,
    kind: String,
    onKindSelected: (String) -> Unit,
    pairInput: String,
    onPairInputChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    fun tr(mm: String, english: String) = if (en) english else mm
    val clipboard = LocalClipboardManager.current
    val picked = if (kind == "digit") selectedDigit
        else pairInput.takeIf { it.length == 2 }
    val result = remember(catalog, picked) {
        picked?.let { catalog.lookup(it) }
    }
    // Use exact-token source mentions, not guesses about rule triggers.
    val addedReferences = remember(addedBooks, picked) {
        picked?.let { number ->
            TwoDReaderSearch.find(addedBooks, number).filter {
                it.sourceRuleId.startsWith("new-")
            }
        }.orEmpty()
    }
    var showMentions by rememberSaveable { mutableStateOf(false) }
    val scrollState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(picked) {
        showMentions = false
        scrollState.scrollToItem(0)
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            listOf(
                "digit" to tr("0–9 တစ်လုံး", "0–9 digits"),
                "pair" to tr("00–99 နှစ်လုံး", "00–99 pairs"),
            ).forEach { (id, label) ->
                Surface(
                    onClick = { onKindSelected(id) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (kind == id) colors.accent.copy(alpha = 0.15f)
                        else colors.panel,
                    border = BorderStroke(
                        1.dp, if (kind == id) colors.accent else colors.border,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = label,
                        color = colors.ink,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 10.dp),
                        fontSize = 14.sp,
                    )
                }
            }
        }

        if (kind == "digit") {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                (0..1).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        (0..4).forEach { column ->
                            val number = (row * 5 + column).toString()
                            Surface(
                                onClick = { onDigitSelected(number) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(9.dp),
                                color = if (number == selectedDigit)
                                    colors.accent else colors.panel,
                            ) {
                                Box(
                                    Modifier.height(43.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        number,
                                        color = if (number == selectedDigit)
                                            colors.paper else colors.ink,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = pairInput,
                onValueChange = { value ->
                    if (value.length <= 2 && value.all { it in '0'..'9' }) {
                        onPairInputChanged(value)
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                label = { Text(tr("ဂဏန်းတွဲ ၂ လုံး ရိုက်ရန်", "Enter a two-digit pair")) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (pairInput.isNotEmpty()) {
                        Cherry3DIconButton(onClick = { onPairInputChanged("") }) {
                            Icon(Icons.Default.Close,
                                tr("ဂဏန်းတွဲရှင်းရန်", "Clear pair"))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (0..9).forEach { number ->
                    val pair = number.toString().repeat(2)
                    Surface(
                        onClick = { onPairInputChanged(pair) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (pairInput == pair) colors.accent else colors.panel,
                    ) {
                        Text(
                            pair,
                            color = if (pairInput == pair) colors.paper else colors.ink,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(
                                horizontal = 12.dp, vertical = 9.dp,
                            ),
                        )
                    }
                }
            }
        }

        if (result == null) {
            Text(
                tr("00 မှ 99 အတွင်း ဂဏန်းတွဲ နှစ်လုံးပြည့်အောင် ရိုက်ပါ။",
                    "Type exactly two digits between 00 and 99."),
                color = colors.softInk,
                modifier = Modifier.padding(12.dp),
            )
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth().weight(1f),
                color = colors.paper,
                shape = RoundedCornerShape(15.dp),
                border = BorderStroke(1.dp, colors.border),
            ) {
                LazyColumn(
                    state = scrollState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(
                        horizontal = 12.dp, vertical = 13.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    item(key = "selection-header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    tr("ရွေးထားသော ဂဏန်း", "Selected number"),
                                    color = colors.softInk,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                                Text(
                                    result.number,
                                    color = colors.accent,
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Cherry3DIconButton(onClick = {
                                val oldText = (result.direct + result.mentioned)
                                    .joinToString("\n\n") {
                                        it.groupTitle + "\n" + it.rule.original
                                    }
                                val addedText = addedReferences.mapNotNull { hit ->
                                    addedBooks.firstOrNull { it.id == hit.bookId }
                                        ?.rules?.getOrNull(hit.entryIndex)?.let { entry ->
                                            hit.bookTitle + "\n" + entry.originalText
                                        }
                                }.joinToString("\n\n")
                                clipboard.setText(AnnotatedString(
                                    listOf(oldText, addedText)
                                        .filter { it.isNotBlank() }.joinToString("\n\n")
                                ))
                            }) {
                                Icon(
                                    Icons.Default.ContentCopy,
                                    tr("သက်ဆိုင်သော မူရင်းစာသားများကူးရန်", "Copy matched rules"),
                                    tint = colors.accent,
                                )
                            }
                        }
                    }
                    item(key = "direct-title") {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                tr("တိုက်ရိုက်သက်ဆိုင်သော မူများ", "Direct source rules"),
                                color = colors.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                            )
                            Text(
                                tr("ထွက်ခဲ့သည့်ဂဏန်း / ရှေ့ခံဂဏန်းအဖြစ် မူရင်းတွင် ဖော်ပြထားသည်",
                                    "The original lists this number as an input or trigger"),
                                color = colors.softInk,
                                fontSize = 12.sp,
                                lineHeight = 19.sp,
                            )
                        }
                    }
                    if (result.direct.isEmpty()) {
                        item(key = "empty-direct") {
                            Text(
                                tr("ဒီဂဏန်းကို ရှေ့ခံအဖြစ် ဖော်ပြထားသော မူ မတွေ့ပါ။",
                                    "No direct source rule for this number."),
                                color = colors.softInk,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        }
                    } else {
                        listItems(result.direct, key = { "direct:" + it.rule.id }) { entry ->
                            NumberLookupSourceCard(
                                entry = entry,
                                selectedNumber = result.number,
                                colors = colors,
                                en = en,
                            )
                        }
                    }
                    if (addedReferences.isNotEmpty()) {
                        item(key = "added-number-references") {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                HorizontalDivider(color = colors.border)
                                Text(
                                    tr("မူအသစ်များတွင် ပါဝင်သောဂဏန်း",
                                        "Numbers mentioned in new rules"),
                                    color = colors.accent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                )
                                Text(
                                    tr("စာသားထဲ ပါဝင်ရုံဖြင့် မူ၏ရှေ့ခံဂဏန်း မဟုတ်ပါ။",
                                        "Mentioned in source does not imply a rule trigger."),
                                    color = colors.softInk,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        listItems(addedReferences, key = {
                            "added:" + it.bookId + ":" + it.entryIndex
                        }) { hit ->
                            Surface(
                                onClick = { onOpenAddedRule(hit) },
                                color = colors.panel,
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(hit.bookTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.softInk)
                                    Text(hit.ruleTitle,
                                        fontWeight = FontWeight.Bold, color = colors.ink)
                                    ReaderDigitsText(
                                        value = hit.excerpt,
                                        color = colors.softInk,
                                        fontSize = 14.sp,
                                        lineHeight = 21.sp,
                                        highlightQuery = result.number,
                                    )
                                }
                            }
                        }
                    }
                    item(key = "related-toggle") {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            HorizontalDivider(color = colors.border)
                            Surface(
                                onClick = { showMentions = !showMentions },
                                shape = RoundedCornerShape(10.dp),
                                color = colors.panel,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(
                                        horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            tr("အခြားမူများတွင် ပါဝင်သောဂဏန်း",
                                                "Other source mentions"),
                                            color = colors.ink,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            tr("ဆက်စပ်မှုသာဖြစ်ပြီး ထွက်လာမည့်ရလဒ်ဟု မဆိုလိုပါ",
                                                "Mentioned in source; not necessarily a result"),
                                            color = colors.softInk,
                                            fontSize = 12.sp,
                                        )
                                    }
                                    Text(
                                        result.mentioned.size.toString(),
                                        color = colors.accent,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Icon(
                                        if (showMentions) Icons.Default.ExpandLess
                                            else Icons.Default.ExpandMore,
                                        null, tint = colors.accent,
                                    )
                                }
                            }
                        }
                    }
                    if (showMentions) {
                        if (result.mentioned.isEmpty()) {
                            item(key = "empty-mentions") {
                                Text(
                                    tr("အခြားဆက်စပ်ဖော်ပြချက် မရှိပါ။", "No other source mentions."),
                                    color = colors.softInk,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        } else {
                            listItems(result.mentioned, key = { "related:" + it.rule.id }) { entry ->
                                NumberLookupSourceCard(
                                    entry = entry,
                                    selectedNumber = result.number,
                                    colors = colors,
                                    en = en,
                                )
                            }
                        }
                    }
                    item(key = "lookup-note") {
                        Text(
                            tr("မူရင်းစာတမ်းအရ ဖော်ပြထားခြင်းဖြစ်ပြီး ဂဏန်းထွက်မည် / မထွက်မည်ကို အာမခံခြင်းမဟုတ်ပါ။",
                                "These are source rules, not guarantees of any future result."),
                            color = colors.softInk,
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberLookupSourceCard(
    entry: TwoDNumberLookupEntry,
    selectedNumber: String,
    colors: BookColors,
    en: Boolean,
) {
    val rule = entry.rule
    val title = when (entry.kind) {
        "digit" -> when (rule.id.substringAfter("s2-").substringBefore("-")) {
            "0" -> if (en) "Dead ending (+7)" else "နောက်ပိတ်အသေ (+7) မူ"
            "1" -> if (en) "Follow digit (+4)" else "ပတ်သီး (+4) မူ"
            "2" -> if (en) "Leading digits" else "တည်ဘော / ထိပ်စီးမူ"
            "3" -> if (en) "Returning digits" else "ပျောက်ပြီးပြန်လာမူ"
            else -> if (en) "Following pairs" else "လိုက်ရမည့်အတွဲမူ"
        }
        "double" -> if (en) "Double / rotation / born pairs"
            else "အပူး / အပြီးခွေ / မွေးဂဏန်းမူ"
        "born" -> if (en) "Born-pair formula" else "မွေးဂဏန်းမူ"
        else -> when (rule.section) {
            1 -> if (en) "Morning / evening comparison" else "မနက်၊ ညနေ နှိုင်းယှဉ်မူ"
            3 -> if (en) "Groups / break" else "အုပ်စုနှင့် ဘရိတ်မူ"
            5 -> if (en) "Day-based formula" else "နေ့ရက်အလိုက်မူ"
            8 -> if (en) "Dead / special formula" else "အသေဂဏန်းနှင့် အထူးမူ"
            9 -> if (en) "Special formula" else "အထူးတွက်နည်းမူ"
            else -> if (en) "Related original rule" else "ဆက်စပ်မူရင်းမူ"
        }
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.panel.copy(alpha = 0.60f),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(
                title,
                color = colors.accent,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
            )
            if (entry.kind == "double" && rule.original.lines().size == 3) {
                val lines = rule.original.lines()
                ReaderDigitsText(
                    value = lines[0],
                    color = colors.ink,
                    fontSize = 15.sp,
                    lineHeight = 24.sp,
                    highlightQuery = selectedNumber,
                )
                Text(
                    if (en) "4-digit rotation" else "အပြီးခွေ",
                    fontSize = 12.sp, color = colors.softInk,
                )
                ReaderDigitsText(
                    value = lines[1],
                    color = colors.ink,
                    fontSize = 16.sp, lineHeight = 25.sp,
                    highlightQuery = selectedNumber,
                )
                Text(
                    if (en) "Born pairs" else "မွေးဂဏန်း",
                    fontSize = 12.sp, color = colors.softInk,
                )
                ReaderDigitsText(
                    value = lines[2],
                    color = colors.ink,
                    fontSize = 16.sp, lineHeight = 25.sp,
                    highlightQuery = selectedNumber,
                )
            } else {
                ReaderDigitsText(
                    value = rule.original,
                    color = colors.ink,
                    fontSize = 16.sp,
                    lineHeight = 26.sp,
                    highlightQuery = selectedNumber,
                )
            }
        }
    }
}

@Composable
private fun RulesBookCover(
    book: TwoDReaderBook,
    colors: BookColors,
    onClick: () -> Unit,
) {
    // The SOURCE rule title is always displayed on the cover. Never use the
    // section number as its stand-in. The earlier weighted title could collapse
    // to zero height inside the two-column grid on small-screen devices.
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(
            topStart = 5.dp, topEnd = 14.dp,
            bottomStart = 5.dp, bottomEnd = 14.dp,
        ),
        color = remember(book.pastel) {
            Color(android.graphics.Color.parseColor(book.pastel))
        },
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, Color(0x33E11D48)),
        modifier = Modifier.fillMaxWidth().height(158.dp),
    ) {
        Row {
            Box(
                modifier = Modifier.width(6.dp).fillMaxHeight()
                    .background(colors.spine),
            )
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight()
                    .padding(horizontal = 9.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    Icons.Default.MenuBook, contentDescription = null,
                    tint = AppColors.Accent,
                    modifier = Modifier.size(27.dp),
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = book.title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = Color(0xFF352B39),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RulesEngineRecordList(
    records: List<CherryLibraryArchive.Record>,
    colors: BookColors,
    en: Boolean,
    modifier: Modifier = Modifier,
) {
    fun tr(mm: String, english: String) = if (en) english else mm
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        if (records.isEmpty()) item { Text(tr("မှတ်တမ်းမရှိသေးပါ။","No recorded evidence."),color=colors.softInk) }
        records.forEachIndexed { index, r ->
            item(key="engine-header-$index") {
                Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(r.name,color=colors.ink,fontWeight=FontWeight.SemiBold)
                    val label = when(r.mode) {
                        CherryLibraryArchive.Mode.OFFERED_DRAW -> tr("ဖြတ်ပြီး ပွဲအလိုက်","Offered draw")
                        CherryLibraryArchive.Mode.RAW_DRAW -> tr("မူရင်း ပွဲအလိုက်","Raw draw")
                        CherryLibraryArchive.Mode.CUT_DRAW -> tr("အသေမူ","Exclusion")
                        CherryLibraryArchive.Mode.OFFERED_BIRTH -> tr("ဖြတ်ပြီး မွေးမူသက်တမ်း","Offered birth lifetime")
                        CherryLibraryArchive.Mode.RAW_BIRTH -> tr("မူရင်း မွေးမူသက်တမ်း","Raw birth lifetime")
                        CherryLibraryArchive.Mode.OFFERED_WEEK -> tr("ဖြတ်ပြီး အပတ်စဉ်","Offered weekly coverage")
                        CherryLibraryArchive.Mode.RAW_WEEK -> tr("မူရင်း အပတ်စဉ်","Raw weekly coverage")
                    }
                    Text(label + (if (r.tab == "MATH") " • " + r.criterion else "") +
                        if(r.weekly) "" else " • ${r.correct}/${r.evaluated}",
                        color=colors.accent,style=MaterialTheme.typography.bodySmall,fontWeight=FontWeight.Bold)
                    if (!r.current) Text(tr("ယခင်မူဗားရှင်း • ","Previous rule version • ")+r.version,
                        color=colors.softInk,style=MaterialTheme.typography.labelSmall)
                }
            }
            listItemsIndexed(r.events,key={i,_->"engine-$index-$i"}) { _,event ->
                Column(Modifier.fillMaxWidth().padding(bottom=5.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    val status = when(event.status) {
                        true -> tr("မှန်","Hit")
                        false -> tr("လွဲ","Miss")
                        null -> if (event.coverage.isNotBlank()) event.coverage else tr("မဆုံးဖြတ်ရသေး","Unresolved")
                    }
                    Text(event.date+" • "+status+(if(event.result.isNotBlank()) " • "+event.result else ""),
                        color=colors.accent,style=MaterialTheme.typography.bodySmall,fontWeight=FontWeight.SemiBold)
                    if(event.detail.isNotBlank()) ReaderDigitsText(event.detail,colors.ink,13.sp,21.sp,digitColor=colors.accent)
                    HorizontalDivider(color=colors.border)
                }
            }
        }
    }
}

@Composable
private fun RulesEngineArchiveDialog(
    records: Map<String,List<CherryLibraryArchive.Record>>,
    canonical: Map<String,TwoDReaderBookEntry>,
    colors: BookColors,
    en: Boolean,
    onSelect: (String) -> Unit,
    onClose: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val keys = remember(records,canonical,query) {
        records.keys.filter { key ->
            val name = canonical[key]?.title ?: records[key]?.firstOrNull()?.name.orEmpty()
            query.isBlank() || name.contains(query,ignoreCase=true) || key.contains(query,ignoreCase=true)
        }.sortedWith(compareBy<String>{it.startsWith("legacy:")}.thenBy{canonical[it]?.title ?: records[it]?.firstOrNull()?.name.orEmpty()})
    }
    AlertDialog(onDismissRequest=onClose,
        title={Text(if(en) "All success records" else "အောင်ချက်မှတ်တမ်းအားလုံး",color=colors.accent)},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value=query,onValueChange={query=it},singleLine=true,
                    placeholder={Text(if(en) "Search" else "ရှာရန်")},modifier=Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max=380.dp)) {
                    if(keys.isEmpty()) item { Text(if(en) "No record" else "မှတ်တမ်းမရှိပါ။",color=colors.softInk) }
                    listItems(keys,key={it}) { key ->
                        val group=records[key].orEmpty()
                        val name=canonical[key]?.title ?: group.firstOrNull()?.name.orEmpty()
                        Row(Modifier.fillMaxWidth().clickable{onSelect(key)}.padding(vertical=11.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(name,color=colors.ink,fontWeight=FontWeight.Medium)
                                if(key.startsWith("legacy:")) Text(if(en)"Previous version" else "ယခင်မူဗားရှင်း",
                                    color=colors.softInk,style=MaterialTheme.typography.labelSmall)
                            }
                            Icon(Icons.Default.ChevronRight,null,tint=colors.accent)
                        }
                        HorizontalDivider(color=colors.border)
                    }
                }
            }
        },confirmButton={Cherry3DCompactPrimaryButton(onClick=onClose){Text(if(en)"Close" else "ပိတ်")}})
}

@Composable
private fun RulesSuccessCover(title: String, onClick: () -> Unit) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "success cover press")
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF8F1236),
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth().scale(scale).clickable(
            interactionSource = interaction, indication = null,
        ) {
            view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            onClick()
        },
    ) {
        Row(
            Modifier.background(Brush.linearGradient(listOf(Color(0xFF79102E), Color(0xFFCC2450))))
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(Icons.Default.Star, null, tint = Color(0xFFFFDFA1), modifier = Modifier.size(34.dp))
            Text(title, color = Color(0xFFFFE8BB), fontSize = 19.sp,
                lineHeight = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, null, tint = Color(0xFFFFE8BB))
        }
    }
}

@Composable
private fun RulesOpenedBook(
    book: TwoDReaderBook,
    colors: BookColors,
    en: Boolean,
    scores: Map<String, CherryLibrarySuccessScore>,
    sourceEvidence: Map<String,List<CherryLibrarySourceEvidence.Component>>,
    onSourceEvidence: (String)->Unit,
    successReady: Boolean,
    archiveError: Boolean,
    successPeriod: Int,
    successRuleKeys: List<String>,
    engineRecords: Map<String,List<CherryLibraryArchive.Record>>,
    rankEngineRecords: Map<String,List<CherryLibraryArchive.Record>>,
    allSourceEvidence: Map<String,List<CherryLibrarySourceEvidence.Component>>,
    onEngineEvidence: (String) -> Unit,
    onAllEvidence: () -> Unit,
    onScoreSelected: (String) -> Unit,
    onMarkSelected: (String) -> Unit,
    favorite: Boolean,
    onClose: () -> Unit,
    highlightedQuery: String,
    focusedRuleIndex: Int?,
    onFavorite: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSuccess = book.id == "category-success"
    val readerListState = rememberLazyListState()
    var selectedKey by rememberSaveable(book.id) { mutableStateOf<String?>(null) }
    val view = LocalView.current
    val dark = colors.paper.luminance() < 0.5f
    val readerInk = if (dark) Color(0xFFBBD6FF) else Color(0xFF234C7D)
    val digits = if (dark) Color(0xFFFF9CB3) else Color(0xFFC81140)
    val readingColors = colors.copy(ink = readerInk, accent = digits)
    fun keyAt(index: Int): String = if (isSuccess)
        successRuleKeys.getOrNull(index) ?: book.rules[index].id
    else CherryLibraryPresentation.key(book.id, book.rules[index])
    LaunchedEffect(book.id, focusedRuleIndex) {
        focusedRuleIndex?.takeIf { it in book.rules.indices }?.let { selectedKey = keyAt(it) }
    }
    val selected = book.rules.indices.firstOrNull { keyAt(it) == selectedKey } ?: -1
    BackHandler(enabled = selected >= 0) { selectedKey = null }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = colors.paper,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cherry3DIconButton(onClick = { if (selected >= 0) selectedKey = null else onClose() }) {
                    Icon(Icons.Default.ArrowBack, if (en) "Back" else "နောက်သို့", tint = colors.accent)
                }
                Text(book.title, Modifier.weight(1f), color = colors.accent,
                    fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp,
                    textAlign = TextAlign.Center)
                Cherry3DIconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, if (en) "Close" else "ပိတ်ရန်", tint = colors.accent)
                }
            }
            HorizontalDivider(color = colors.border)
            AnimatedContent(
                targetState = selectedKey,
                modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(),
                transitionSpec = {
                    val forward = targetState != null
                    slideInHorizontally(tween(400)) { if (forward) it else -it } togetherWith
                        slideOutHorizontally(tween(400)) { if (forward) -it else it }
                },
                label = "rule reader horizontal slide",
            ) { pageKey ->
                val page = book.rules.indices.firstOrNull { keyAt(it) == pageKey } ?: -1
                val rule = book.rules.getOrNull(page)
                if (rule == null) {
                    val pulse = rememberInfiniteTransition(label = "decorative cherry pulse")
                    val alpha by pulse.animateFloat(
                        initialValue = 0.45f, targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(1000), RepeatMode.Reverse),
                        label = "live dot alpha",
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = readerListState,
                        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 8.dp),
                    ) {
                        if (isSuccess && book.rules.isEmpty() && successReady && !archiveError) {
                            item {
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=26.dp),
                                    horizontalAlignment=Alignment.CenterHorizontally,
                                    verticalArrangement=Arrangement.spacedBy(9.dp),
                                ) {
                                    Icon(Icons.Default.EmojiEvents,null,tint=colors.accent,modifier=Modifier.size(34.dp))
                                    Text(if(en) "No success record yet." else "အောင်ချက် မရှိသေးပါ။",
                                        color=colors.accent,fontWeight=FontWeight.SemiBold)
                                    Text(if(en) "Draw-based marks use the latest " + successPeriod + " confirmed draws."
                                        else "ပွဲအလိုက် အမှတ်များကို နောက်ဆုံး " + successPeriod + " ပွဲဖြင့် တွက်ထားသည်။",
                                        color=colors.softInk,style=MaterialTheme.typography.labelSmall,
                                        textAlign=TextAlign.Center)
                                    Text(if(en) "Older records remain available in History."
                                        else "ယခင်မှတ်တမ်းများကို History မှာ ဆက်ကြည့်နိုင်သည်။",
                                        color=colors.softInk,style=MaterialTheme.typography.labelSmall,
                                        textAlign=TextAlign.Center)
                                }
                            }
                        }
                        if (isSuccess && book.rules.isNotEmpty()) item {
                            Text(if(en) "Ranked within comparable evidence; not across different units."
                                else "အောင်ချက်အမျိုးအစားတူများကိုသာ အဆင့်စီထားသည်။",
                                color=colors.softInk,style=MaterialTheme.typography.labelSmall,
                                modifier=Modifier.padding(vertical=5.dp))
                        }
                        listItemsIndexed(book.rules, key = { index, entry -> "$index:${entry.id}" }) { index, entry ->
                            val key = keyAt(index)
                            val score = scores[key]
                            val components = sourceEvidence[key].orEmpty()
                            val records = rankEngineRecords[key].orEmpty()
                            val allComponents = allSourceEvidence[key].orEmpty()
                            val allRecords = engineRecords[key].orEmpty()
                            val display = CherryLibraryPresentation.displayEvidence(score,components,records)
                            val count = display?.let { it.correct.toString() + "/" + it.evaluated }
                            val componentMark = display?.component != null
                            val hasPeriodEvidence = (score?.eligible ?: 0) > 0 ||
                                components.any { it.evaluated > 0 || it.events.isNotEmpty() || it.unresolved > 0 } ||
                                records.any { it.events.isNotEmpty() }
                            val hasAnyEvidence = allComponents.any {
                                it.evaluated > 0 || it.events.isNotEmpty() || it.unresolved > 0
                            } || allRecords.any { it.events.isNotEmpty() }
                            val noRecordLabel = if (!isSuccess && successReady && !archiveError) {
                                when {
                                    !hasAnyEvidence -> if(en) "No record yet" else "မှတ်တမ်းမရှိသေး"
                                    !hasPeriodEvidence -> if(en) "No record in selected period" else "ရွေးထားသောကာလအတွင်း မှတ်တမ်းမရှိသေး"
                                    else -> null
                                }
                            } else null
                            val interaction = remember { MutableInteractionSource() }
                            val pressed by interaction.collectIsPressedAsState()
                            val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "rule press")
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 57.dp).scale(scale)
                                    .clickable(interactionSource = interaction, indication = null) {
                                        view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                                        selectedKey = key
                                    }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(Modifier.size(7.dp).background(digits.copy(alpha = alpha), CircleShape))
                                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                                    ReaderDigitsText(entry.title, readerInk, 15.sp, 24.sp,
                                        modifier = Modifier.fillMaxWidth(), fontWeight = FontWeight.SemiBold,
                                        highlightQuery = highlightedQuery)
                                    noRecordLabel?.let {
                                        Text(it,color=colors.softInk,style=MaterialTheme.typography.labelSmall)
                                    }
                                }
                                if (count != null) {
                                    Cherry3DCompactSecondaryButton(onClick = { onMarkSelected(key) },
                                        contentPadding = PaddingValues(horizontal = 3.dp)) {
                                        Text(count + if (componentMark) "*" else "", color = digits, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    }
                                } else if (allComponents.isNotEmpty() || allRecords.isNotEmpty()) {
                                    Cherry3DIconButton(onClick = {
                                        if (allComponents.isNotEmpty()) onSourceEvidence(key) else onEngineEvidence(key)
                                    }, modifier = Modifier.size(36.dp)) {
                                        Icon(Icons.Default.History, if (en) "Evidence" else "အောင်ချက်မှတ်တမ်း", tint = digits)
                                    }
                                }
                                Icon(Icons.Default.ChevronRight, null, tint = colors.softInk,
                                    modifier = Modifier.size(18.dp))
                            }
                            HorizontalDivider(color = colors.border.copy(alpha = 0.65f))
                        }
                    }
                } else {
                    val key = keyAt(page)
                    if (key.startsWith("engine:")) {
                        RulesEngineRecordList(engineRecords[key].orEmpty(), readingColors, en, Modifier.fillMaxSize().padding(12.dp))
                    } else Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                            .padding(horizontal = 17.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Source text is immutable, including any heading embedded in it.
                        // The reader adds no duplicate heading.
                        if (rule.text.isNotBlank()) ReaderDigitsText(
                            value = rule.text, color = readerInk, fontSize = 16.sp,
                            lineHeight = 28.sp, highlightQuery = highlightedQuery, digitColor = digits,
                        )
                        rule.table?.let { ReaderRuleTable(it, readingColors, highlightedQuery, digits) }
                        if (rule.exampleLines.isNotEmpty())
                            ReaderRuleExample(rule.exampleLines, readingColors, highlightedQuery)
                        if (scores[key] != null || allSourceEvidence[key].orEmpty().isNotEmpty() || engineRecords[key].orEmpty().isNotEmpty()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (scores[key] != null) Cherry3DCompactSecondaryButton(onClick = { onScoreSelected(key) }) {
                                    Text(if (en) "Offered record" else "အောင်ချက်", color = digits)
                                }
                                if (allSourceEvidence[key].orEmpty().isNotEmpty() || engineRecords[key].orEmpty().isNotEmpty())
                                    Cherry3DIconButton(onClick = { if (allSourceEvidence[key].orEmpty().isNotEmpty()) onSourceEvidence(key) else onEngineEvidence(key) }) {
                                        Icon(Icons.Default.History, if (en) "Evidence" else "အောင်ချက်မှတ်တမ်း", tint = digits)
                                    }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = colors.border)
            Row(
                Modifier.fillMaxWidth().height(49.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selected >= 0) Cherry3DCompactSecondaryButton(onClick = { selectedKey = null }) {
                    Text(if (en) "Rules" else "မူစာရင်း", color = colors.accent)
                }
                Spacer(Modifier.weight(1f))
                if (isSuccess) Cherry3DIconButton(onClick = onAllEvidence) {
                    Icon(Icons.Default.History, if (en) "All success records" else "အောင်ချက်မှတ်တမ်းအားလုံး", tint = colors.accent)
                }
                Cherry3DIconButton(onClick = onFavorite) {
                    Icon(if (favorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        if (en) "Save book" else "စာအုပ်မှတ်သားရန်", tint = colors.accent)
                }
                Cherry3DIconButton(onClick = onCopy) {
                    Icon(Icons.Default.ContentCopy, if (en) "Copy full book" else "မူအပြည့်အစုံ ကူးယူရန်",
                        tint = colors.accent)
                }
            }
        }
    }
}

@Composable
private fun OriginalDigitColumn(book: TwoDRulesBook, colors: BookColors) {
    // This book uses ONE original formula-column title and all ten cells
    // from the original 0–9 source table. The exact cell wording is unchanged.
    val lines = book.lines.map { it.trim() }
    if (lines.size != 21) {
        book.lines.forEach { line ->
            Text(line, color = colors.ink, fontSize = 17.sp, lineHeight = 28.sp)
        }
        return
    }
    val digitHeading = lines.first()
    val rows = lines.drop(1).chunked(2)
    rows.forEachIndexed { index, row ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.panel,
            ) {
                Text(
                    digitHeading + " " + row.first(),
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = colors.accent,
                )
            }
            Text(
                row[1],
                modifier = Modifier.weight(1f),
                fontSize = 19.sp, lineHeight = 31.sp,
                color = colors.ink,
            )
        }
        if (index != rows.lastIndex) {
            HorizontalDivider(color = colors.border)
        }
    }
}

@Composable
private fun OriginalDoubleTable(book: TwoDRulesBook, colors: BookColors) {
    // Each original table row is three consecutive source lines.
    val lines = book.lines.map { it.trim() }
    if (lines.size != 33) {
        book.lines.forEach { line ->
            Text(line, color = colors.ink, fontSize = 17.sp, lineHeight = 28.sp)
        }
        return
    }
    val headings = lines.take(3)
    val rows = lines.drop(3).chunked(3)
    rows.forEachIndexed { index, row ->
        Surface(color = colors.panel, shape = RoundedCornerShape(9.dp)) {
            Text(
                headings[0] + "  " + row[0],
                color = colors.accent, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            )
        }
        (1..2).forEach { col ->
            Text(
                headings[col],
                color = colors.softInk,
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                row[col],
                fontSize = 18.sp, lineHeight = 30.sp,
                color = colors.ink,
            )
        }
        if (index != rows.lastIndex) {
            HorizontalDivider(color = colors.border)
        }
    }
}

@Composable
private fun SourceRuleCell(title: String, body: String, colors: BookColors) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            title,
            color = colors.accent,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium,
            lineHeight = 24.sp,
        )
        ReaderDigitsText(
            value = body,
            color = colors.ink,
            fontSize = 19.sp,
            lineHeight = 31.sp,
        )
    }
}

/** Bold all source digits; search terms also receive a readable warm highlight. */
@Composable
private fun ReaderDigitsText(
    value: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    lineHeight: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
    highlightQuery: String = "",
    digitColor: Color = Color.Unspecified,
) {
    val styled = remember(value, highlightQuery, digitColor) {
        buildAnnotatedString {
            append(value)
            Regex("""[0-9၀-၉]+""").findAll(value).forEach { match ->
                addStyle(
                    SpanStyle(fontWeight = FontWeight.Bold, color = digitColor),
                    match.range.first, match.range.last + 1,
                )
            }
            TwoDReaderSearch.pattern(highlightQuery)?.findAll(value)?.forEach { match ->
                addStyle(
                    SpanStyle(
                        background = Color(0xFFFFDA8A),
                        color = Color(0xFF30202A),
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    match.range.first, match.range.last + 1,
                )
            }
        }
    }
    Text(
        text = styled,
        color = color,
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontWeight = fontWeight,
        modifier = modifier,
    )
}

/**
 * True compact table: 0–9 is always a two-column, ten-row chart rather than
 * ten stacked cards. Wider original tables scroll sideways without truncation.
 */
@Composable
private fun ReaderRuleTable(table: TwoDReaderTable, colors: BookColors, highlightQuery: String = "", digitColor: Color = Color.Unspecified) {
    val twoColumns = table.headings.size == 2
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.border),
        color = colors.paper,
    ) {
        if (twoColumns) {
            Column {
                Row(Modifier.fillMaxWidth().background(colors.panel)) {
                    table.headings.forEachIndexed { i, heading ->
                        ReaderTableCell(
                            heading, colors.ink,
                            true, Modifier.weight(if (i == 0) 0.34f else 0.66f), highlightQuery, digitColor,
                        )
                    }
                }
                table.rows.forEachIndexed { rowIndex, row ->
                    HorizontalDivider(color = colors.border)
                    Row(
                        modifier = Modifier.fillMaxWidth().background(
                            if (rowIndex % 2 == 0) colors.paper else colors.panel.copy(alpha = 0.55f),
                        ),
                    ) {
                        row.forEachIndexed { i, value ->
                            ReaderTableCell(
                                if (value == "—") "—" else value,
                                if (i == 0) colors.accent else colors.ink,
                                i == 0,
                                Modifier.weight(if (i == 0) 0.34f else 0.66f), highlightQuery, digitColor,
                            )
                        }
                    }
                }
            }
        } else {
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                Row(Modifier.background(colors.panel)) {
                    table.headings.forEachIndexed { i, heading ->
                        ReaderTableCell(
                            heading, colors.ink, true,
                            Modifier.width(if (i == 0) 105.dp else 205.dp), highlightQuery, digitColor,
                        )
                    }
                }
                table.rows.forEachIndexed { rowIndex, row ->
                    HorizontalDivider(color = colors.border)
                    Row(
                        modifier = Modifier.background(
                            if (rowIndex % 2 == 0) colors.paper else colors.panel.copy(alpha = 0.55f),
                        ),
                    ) {
                        row.forEachIndexed { i, value ->
                            ReaderTableCell(
                                value, if (i == 0) colors.accent else colors.ink,
                                i == 0,
                                Modifier.width(if (i == 0) 105.dp else 205.dp), highlightQuery, digitColor,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderTableCell(
    text: String,
    color: Color,
    emphasized: Boolean,
    modifier: Modifier = Modifier,
    highlightQuery: String = "",
    digitColor: Color = Color.Unspecified,
) {
    // Layout weight belongs to the parent Row; no source value is dropped.
    ReaderDigitsText(
        value = text,
        color = color,
        fontSize = if (emphasized) 14.sp else 15.sp,
        lineHeight = 23.sp,
        modifier = modifier.padding(horizontal = 9.dp, vertical = 9.dp),
        highlightQuery = highlightQuery,
        digitColor = digitColor,
    )
}

/** Markers [[number]] highlight only the key digit in Cherry red. */
@Composable
private fun ReaderRuleExample(lines: List<String>, colors: BookColors, highlightQuery: String = "") {
    val marker = remember { Regex("""\[\[(.*?)\]\]""") }
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = colors.panel,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 13.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "ဥပမာ",
                color = colors.softInk,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            lines.forEach { line ->
                val formatted = remember(line, colors.accent, highlightQuery) {
                    buildAnnotatedString {
                        var cursor = 0
                        marker.findAll(line).forEach { match ->
                            append(line.substring(cursor, match.range.first))
                            withStyle(SpanStyle(
                                color = colors.accent,
                                fontWeight = FontWeight.ExtraBold,
                            )) { append(match.groupValues[1]) }
                            cursor = match.range.last + 1
                        }
                        append(line.substring(cursor))
                        val plain = line.replace("[[", "").replace("]]", "")
                        TwoDReaderSearch.pattern(highlightQuery)?.findAll(plain)
                            ?.forEach { match ->
                                addStyle(
                                    SpanStyle(
                                        background = Color(0xFFFFDA8A),
                                        color = Color(0xFF30202A),
                                        fontWeight = FontWeight.ExtraBold,
                                    ),
                                    match.range.first, match.range.last + 1,
                                )
                            }
                    }
                }
                Text(
                    text = formatted,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    color = colors.ink,
                    fontSize = 16.sp,
                    lineHeight = 27.sp,
                )
            }
        }
    }
}
