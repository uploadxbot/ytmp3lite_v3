package com.rty.ytmp3

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.TextureView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/* Green brand palette matching the app icon (#5FD261) */
private val BrandGreen = Color(0xFF5FD261)
private val BrandGreenDark = Color(0xFF46AD6E)
private val BrandPlayLight = Color(0xFFB2F5C1)
private val BrandPlayHighlight = Color(0xFFD5FCE0)
private val OkGreen = Color(0xFF16A34A)
private val ErrRed = Color(0xFFDC2626)

/* Player dark surface tokens */
private val PlayerBg = Color(0xFF161618)
private val PlayerQueueBg = Color(0xFF1C1C1F)
private val PlayerActiveRow = Color(0xFF26262A)
private val PlayerText = Color(0xFFF5F5F7)
private val PlayerMuted = Color(0xFF9E9EA6)

private data class UiTokens(
    val bg: Color,
    val card: Color,
    val soft: Color,
    val tx: Color,
    val tx2: Color,
    val tx3: Color,
    val border: Color,
    val inputBorder: Color,
    val placeholder: Color,
    val brandText: Color
)

private val LightTokens = UiTokens(
    bg = Color(0xFFFFFFFF),
    card = Color(0xFFFFFFFF),
    soft = Color(0xFFEFEFEF),
    tx = Color(0xFF18181B),
    tx2 = Color(0xFF52525B),
    tx3 = Color(0xFF71717A),
    border = Color(0xFFE4E4E7),
    inputBorder = Color(0xFFD4D4D8),
    placeholder = Color(0xFF9CA3AF),
    brandText = Color(0xFF141414)
)

private val DarkTokens = UiTokens(
    bg = Color(0xFF0F0F12),
    card = Color(0xFF18181B),
    soft = Color(0xFF27272A),
    tx = Color(0xFFFAFAFA),
    tx2 = Color(0xFFD4D4D8),
    tx3 = Color(0xFFA1A1AA),
    border = Color(0xFF27272A),
    inputBorder = Color(0xFF3F3F46),
    placeholder = Color(0xFF71717A),
    brandText = Color(0xFFFFFFFF)
)

private tailrec fun Context.findActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class MainActivity : ComponentActivity() {

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        setContent {
            var dark by remember { mutableStateOf(prefs.getBoolean("dark", false)) }

            val ui = if (dark) DarkTokens else LightTokens
            val scheme = if (dark) {
                darkColorScheme(
                    primary = BrandGreen,
                    onPrimary = Color.White,
                    background = ui.bg,
                    surface = ui.card,
                    onBackground = ui.tx,
                    onSurface = ui.tx,
                    error = ErrRed
                )
            } else {
                lightColorScheme(
                    primary = BrandGreen,
                    onPrimary = Color.White,
                    background = ui.bg,
                    surface = ui.card,
                    onBackground = ui.tx,
                    onSurface = ui.tx,
                    error = ErrRed
                )
            }

            MaterialTheme(colorScheme = scheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = ui.bg) {
                    MainScreen(
                        ui = ui,
                        dark = dark,
                        onDark = {
                            dark = it
                            prefs.edit().putBoolean("dark", it).apply()
                        },
                        onSystemBarsDark = { forceDarkBars ->
                            enableEdgeToEdge(
                                statusBarStyle = if (forceDarkBars) {
                                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                                } else {
                                    SystemBarStyle.light(
                                        android.graphics.Color.TRANSPARENT,
                                        android.graphics.Color.TRANSPARENT
                                    )
                                },
                                navigationBarStyle = if (forceDarkBars) {
                                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                                } else {
                                    SystemBarStyle.light(
                                        android.graphics.Color.TRANSPARENT,
                                        android.graphics.Color.TRANSPARENT
                                    )
                                }
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MainScreen(
    ui: UiTokens,
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    onSystemBarsDark: (Boolean) -> Unit,
    vm: AppViewModel = viewModel()
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val scope = rememberCoroutineScope()
    val activeDownloads by DlState.items.collectAsState()
    var downloadSheetItem by remember { mutableStateOf<SearchItem?>(null) }

    val playerVisible = vm.playerExpanded && vm.currentEntry != null

    LaunchedEffect(dark, playerVisible, vm.fullscreenVideo) {
        onSystemBarsDark(dark || playerVisible || vm.fullscreenVideo)
    }

    // Load native YouTube feed automatically when swiping or tapping into page 1
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage == 1) {
            vm.ensureFeedLoaded()
        }
    }

    // Keep timeline ticking while media is loaded
    LaunchedEffect(vm.currentEntry?.id, vm.isPlaying, playerVisible, vm.fullscreenVideo) {
        if (vm.currentEntry != null) {
            while (true) {
                vm.syncProgress()
                delay(if (vm.isPlaying || playerVisible || vm.fullscreenVideo) 350L else 1100L)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = ui.bg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                Column(Modifier.background(ui.bg)) {
                    if (vm.currentEntry != null && !playerVisible) {
                        MiniPlayerBar(
                            vm = vm,
                            ui = ui,
                            onExpand = { vm.playerExpanded = true }
                        )
                    }
                    AppBottomBar(
                        selected = pagerState.currentPage,
                        activeCount = activeDownloads.count { !it.error },
                        ui = ui,
                        onSelect = { idx ->
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        }
                    )
                }
            }
        ) { pad ->
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
            ) { page ->
                when (page) {
                    0 -> HomeScreen(
                        vm = vm,
                        ui = ui,
                        activeDownloads = activeDownloads,
                        onOpenFeedTab = { scope.launch { pagerState.animateScrollToPage(1) } },
                        onRequestDownload = { downloadSheetItem = it }
                    )
                    1 -> YouTubeFeedScreen(
                        vm = vm,
                        ui = ui,
                        onGoSearch = { scope.launch { pagerState.animateScrollToPage(0) } },
                        onRequestDownload = { downloadSheetItem = it }
                    )
                    2 -> DownloadsScreen(vm, ui, activeDownloads)
                    else -> SettingsScreen(vm, ui, dark, onDark)
                }
            }
        }

        // Unified Player (portrait with Up Next queue OR landscape fullscreen video)
        if (playerVisible) {
            if (vm.fullscreenVideo) {
                FullscreenVideoOverlay(
                    vm = vm,
                    onExitFullscreen = { vm.fullscreenVideo = false }
                )
            } else {
                UnifiedPlayerOverlay(
                    vm = vm,
                    ui = ui,
                    onMinimize = { vm.playerExpanded = false },
                    onRequestDownload = { downloadSheetItem = it }
                )
            }
        }

        // Shared MP3 / MP4 download quality sheet
        downloadSheetItem?.let { item ->
            QualitySheet(
                item = item,
                ui = ui,
                onDismiss = { downloadSheetItem = null },
                onPick = { idx ->
                    vm.download(item, idx)
                    downloadSheetItem = null
                }
            )
        }
    }
}

/* ============================================================================
 * HOME SCREEN (your green #5FD261 UI preserved as-is)
 * ============================================================================ */

@Composable
private fun HomeScreen(
    vm: AppViewModel,
    ui: UiTokens,
    activeDownloads: List<DlItem>,
    onOpenFeedTab: () -> Unit,
    onRequestDownload: (SearchItem) -> Unit
) {
    val clip = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var modeTab by remember { mutableIntStateOf(0) }

    val modes = listOf(
        "Search" to "Search to download",
        "YouTube" to "Paste a YouTube link",
        "Music" to "Type a song name"
    )
    val isUrl = vm.query.trim().startsWith("http://", true) ||
        vm.query.trim().startsWith("https://", true)

    Box(Modifier.fillMaxSize().background(ui.bg)) {
        HeroBackdrop(ui.bg, Modifier.fillMaxWidth().height(245.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "tabs") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    modes.forEachIndexed { idx, (label, _) ->
                        val selected = modeTab == idx
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    if (idx == 1 && modeTab == 1) {
                                        onOpenFeedTab()
                                    } else {
                                        modeTab = idx
                                    }
                                }
                                .padding(vertical = 6.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) ui.tx else ui.tx3
                            )
                            Spacer(Modifier.height(5.dp))
                            Box(
                                modifier = Modifier
                                    .width(if (selected) 36.dp else 0.dp)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) BrandGreen else Color.Transparent)
                            )
                        }
                    }
                }
            }

            item(key = "brand") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 34.dp, bottom = 30.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrandLogoIcon(Modifier.size(34.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "ytmp3pro",
                        color = ui.brandText,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1.1).sp
                    )
                }
            }

            item(key = "search") {
                PillSearchBar(
                    query = vm.query,
                    placeholder = modes[modeTab].second,
                    isUrl = isUrl,
                    loading = vm.loading,
                    ui = ui,
                    onQueryChange = { vm.query = it },
                    onPaste = {
                        val pasted = clip.getText()?.text?.trim().orEmpty()
                        if (pasted.isNotEmpty()) {
                            vm.query = pasted
                            keyboard?.hide()
                            vm.search()
                        }
                    },
                    onClear = { vm.clear() },
                    onGo = {
                        keyboard?.hide()
                        vm.search()
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            item(key = "status") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    if (vm.loading) {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape),
                            color = BrandGreen,
                            trackColor = ui.border
                        )
                    }
                    if (vm.message.isNotBlank()) {
                        val statusColor = when {
                            vm.messageError -> ErrRed
                            vm.messageSuccess -> OkGreen
                            else -> ui.tx3
                        }
                        Text(
                            text = vm.message,
                            color = statusColor,
                            fontSize = 12.sp,
                            fontWeight = if (vm.messageSuccess) FontWeight.SemiBold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        )
                    }
                }
            }

            if (activeDownloads.isNotEmpty()) {
                item(key = "active_spacer") { Spacer(Modifier.height(12.dp)) }
                items(activeDownloads, key = { "home_${it.key}" }) { d ->
                    ActiveDownloadCard(
                        item = d,
                        ui = ui,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }

            if (vm.results.size == 1 && isUrl) {
                item(key = "single_card") {
                    val item = vm.results.first()
                    SingleVideoCard(
                        item = item,
                        ui = ui,
                        onPlayAudio = { vm.openOnline(item, preferVideo = false, openFull = true) },
                        onWatchVideo = { vm.openOnline(item, preferVideo = true, openFull = true) },
                        onDownload = { onRequestDownload(item) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            } else if (vm.results.isNotEmpty()) {
                item(key = "res_spacer") { Spacer(Modifier.height(12.dp)) }
                items(vm.results, key = { it.id }) { item ->
                    ResultCard(
                        item = item,
                        ui = ui,
                        onPlayAudio = { vm.openOnline(item, preferVideo = false, openFull = true) },
                        onWatchVideo = { vm.openOnline(item, preferVideo = true, openFull = true) },
                        onDownload = { onRequestDownload(item) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            } else if (!vm.loading) {
                item(key = "intro_cards") {
                    FeatureOverviewSection(
                        ui = ui,
                        onPasteClick = {
                            val pasted = clip.getText()?.text?.trim().orEmpty()
                            if (pasted.isNotEmpty()) {
                                vm.query = pasted
                                vm.search()
                            } else {
                                modeTab = 1
                            }
                        },
                        onBrowseFeed = onOpenFeedTab
                    )
                }
            }
        }
    }
}

/* ============================================================================
 * NATIVE YOUTUBE FEED SCREEN (100% Compose, geo + cookies + watch history)
 * ============================================================================ */

@Composable
private fun YouTubeFeedScreen(
    vm: AppViewModel,
    ui: UiTokens,
    onGoSearch: () -> Unit,
    onRequestDownload: (SearchItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ui.bg)
            .statusBarsPadding()
    ) {
        // Header bar: Logo + YouTube + Country pill + Search + Refresh
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandLogoIcon(Modifier.size(26.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "YouTube",
                color = ui.tx,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp
            )
            if (vm.feedCountry.isNotBlank()) {
                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = BrandGreen.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = vm.feedCountry,
                        color = BrandGreenDark,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(ui.soft)
                    .clickable(onClick = onGoSearch),
                contentAlignment = Alignment.Center
            ) {
                SearchIcon(color = ui.tx, size = 16.dp, strokeWidth = 2.1f)
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(ui.soft)
                    .clickable(enabled = !vm.feedLoading) { vm.refreshFeed() },
                contentAlignment = Alignment.Center
            ) {
                RefreshIcon(color = if (vm.feedLoading) BrandGreenDark else ui.tx, size = 16.dp)
            }
        }

        // Scrollable category chips (For You, Music, Trending, Gaming, Movies, News, Sports)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(YtFeed.CATEGORIES, key = { _, c -> c.id }) { idx, cat ->
                val selected = vm.feedCategoryIndex == idx
                Surface(
                    shape = CircleShape,
                    color = if (selected) BrandGreen else ui.soft,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { vm.selectFeedCategory(idx) }
                ) {
                    Text(
                        text = cat.label,
                        color = if (selected) Color.White else ui.tx,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        if (vm.feedLoading && vm.feedItems.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = BrandGreen,
                trackColor = ui.border
            )
        } else {
            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = ui.border, thickness = 1.dp)
        }

        // Feed content list
        when {
            vm.feedLoading && vm.feedItems.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = BrandGreen, strokeWidth = 3.dp)
                        Spacer(Modifier.height(12.dp))
                        Text("Loading YouTube feed…", color = ui.tx3, fontSize = 13.sp)
                    }
                }
            }
            vm.feedError.isNotBlank() && vm.feedItems.isEmpty() -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = vm.feedError,
                            color = ui.tx2,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { vm.refreshFeed() },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = Color.White)
                        ) {
                            Text("Retry", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            else -> {
                val listState = rememberLazyListState()
                LaunchedEffect(vm.feedCategoryIndex) {
                    listState.scrollToItem(0)
                }
                val shouldLoadMore by remember(listState) {
                    derivedStateOf {
                        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                        val total = listState.layoutInfo.totalItemsCount
                        total > 0 && lastVisible >= total - 4
                    }
                }
                LaunchedEffect(shouldLoadMore, vm.feedItems.size) {
                    if (shouldLoadMore && !vm.feedLoading && !vm.feedLoadingMore) {
                        vm.loadMoreFeed()
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(vm.feedItems, key = { it.id }) { item ->
                        YouTubeFeedCard(
                            item = item,
                            ui = ui,
                            onWatch = { vm.openFeedItem(item, preferVideo = true) },
                            onListenAudio = { vm.openFeedItem(item, preferVideo = false) },
                            onDownload = { onRequestDownload(item.toSearchItem()) }
                        )
                    }

                    if (vm.feedLoadingMore) {
                        item(key = "load_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    color = BrandGreen,
                                    strokeWidth = 2.5.dp
                                )
                            }
                        }
                    }
                }
            }
              
        }
    }
}

@Composable
private fun YouTubeFeedCard(
    item: FeedItem,
    ui: UiTokens,
    onWatch: () -> Unit,
    onListenAudio: () -> Unit,
    onDownload: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onWatch)
            .padding(bottom = 14.dp)
    ) {
        // Full-width 16:9 YouTube thumbnail with duration badge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(ui.soft)
        ) {
            AsyncImage(
                model = item.thumb,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (item.duration.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.80f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = item.duration,
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Metadata row: channel initial avatar + title/meta + audio & download actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            val initial = item.channel.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "Y"
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(BrandGreen.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    color = BrandGreenDark,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = ui.tx,
                    fontSize = 14.5.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = item.metaLine.ifBlank { item.channel }
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = meta,
                        color = ui.tx3,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            // Play Audio-only directly
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ui.soft)
                    .clickable(onClick = onListenAudio),
                contentAlignment = Alignment.Center
            ) {
                MusicNoteIcon(color = ui.tx, size = 15.dp)
            }
            Spacer(Modifier.width(6.dp))
            // Quick MP3 / MP4 download
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(BrandGreen.copy(alpha = 0.16f))
                    .clickable(onClick = onDownload),
                contentAlignment = Alignment.Center
            ) {
                DownloadIcon(color = BrandGreenDark, size = 16.dp, strokeWidth = 2.2f)
            }
        }
    }
}

/* ============================================================================
 * HOME COMPONENTS
 * ============================================================================ */

@Composable
private fun PillSearchBar(
    query: String,
    placeholder: String,
    isUrl: Boolean,
    loading: Boolean,
    ui: UiTokens,
    onQueryChange: (String) -> Unit,
    onPaste: () -> Unit,
    onClear: () -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = CircleShape,
        color = ui.card,
        shadowElevation = if (focused) 5.dp else 2.dp,
        border = BorderStroke(1.dp, if (focused) BrandGreenDark else ui.inputBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPaste),
                contentAlignment = Alignment.Center
            ) {
                DownloadIcon(color = ui.placeholder, size = 19.dp)
            }

            Spacer(Modifier.width(6.dp))

            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { focused = it.isFocused },
                singleLine = true,
                textStyle = TextStyle(
                    color = ui.tx,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal
                ),
                cursorBrush = SolidColor(BrandGreen),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onGo() }),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = ui.placeholder,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        inner()
                    }
                }
            )

            if (query.isNotEmpty() || loading) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClear),
                    contentAlignment = Alignment.Center
                ) {
                    CloseIcon(color = ui.tx3, size = 14.dp)
                }
                Spacer(Modifier.width(4.dp))
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (loading) BrandGreen.copy(alpha = 0.55f) else BrandGreen)
                    .clickable(enabled = !loading, onClick = onGo),
                contentAlignment = Alignment.Center
            ) {
                if (isUrl) {
                    DownloadIcon(color = Color.White, size = 16.dp, strokeWidth = 2.4f)
                } else {
                    SearchIcon(color = Color.White, size = 16.dp, strokeWidth = 2.5f)
                }
            }
        }
    }
}

@Composable
private fun SingleVideoCard(
    item: SearchItem,
    ui: UiTokens,
    onPlayAudio: () -> Unit,
    onWatchVideo: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ui.card,
        border = BorderStroke(1.dp, ui.border)
    ) {
        Column(Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ui.soft)
                    .clickable(onClick = onWatchVideo),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = item.thumb,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    PlayTriangleIcon(color = Color.White, size = 18.dp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = item.title,
                color = ui.tx,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val meta = listOf(item.channel, item.duration).filter { it.isNotBlank() }.joinToString(" • ")
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(text = meta, color = ui.tx3, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onWatchVideo,
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(1.dp, ui.border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ui.tx)
                ) {
                    VideoIcon(color = ui.tx, size = 14.dp)
                    Spacer(Modifier.width(5.dp))
                    Text("Watch", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                }
                OutlinedButton(
                    onClick = onPlayAudio,
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(1.dp, ui.border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ui.tx)
                ) {
                    MusicNoteIcon(color = ui.tx, size = 14.dp)
                    Spacer(Modifier.width(5.dp))
                    Text("Audio", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                }
                Button(
                    onClick = onDownload,
                    modifier = Modifier.weight(1.25f).height(42.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = Color.White)
                ) {
                    DownloadIcon(color = Color.White, size = 14.dp, strokeWidth = 2.2f)
                    Spacer(Modifier.width(5.dp))
                    Text("Save", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun ResultCard(
    item: SearchItem,
    ui: UiTokens,
    onPlayAudio: () -> Unit,
    onWatchVideo: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onPlayAudio),
        shape = RoundedCornerShape(12.dp),
        color = ui.card,
        border = BorderStroke(1.dp, ui.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(92.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ui.soft)
                    .clickable(onClick = onWatchVideo),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = item.thumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    PlayTriangleIcon(color = Color.White, size = 10.dp)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = ui.tx,
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOf(item.channel, item.duration).filter { it.isNotBlank() }.joinToString(" • ")
                if (meta.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = meta,
                        color = ui.tx3,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ui.soft)
                    .clickable(onClick = onPlayAudio),
                contentAlignment = Alignment.Center
            ) {
                MusicNoteIcon(color = ui.tx, size = 15.dp)
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(BrandGreen.copy(alpha = 0.16f))
                    .clickable(onClick = onDownload),
                contentAlignment = Alignment.Center
            ) {
                DownloadIcon(color = BrandGreenDark, size = 16.dp, strokeWidth = 2.2f)
            }
        }
    }
}

@Composable
private fun ActiveDownloadCard(
    item: DlItem,
    ui: UiTokens,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (item.progress / 100f).coerceIn(0f, 1f),
        label = "dl_progress"
    )
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = item.error) { DlState.remove(item.key) },
        shape = RoundedCornerShape(12.dp),
        color = ui.card,
        border = BorderStroke(1.dp, if (item.error) ErrRed.copy(alpha = 0.45f) else ui.border)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.title,
                    color = ui.tx,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!item.error) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${item.progress}%",
                        color = ui.tx,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (item.error) {
                Text(
                    text = "${item.status} • Tap to dismiss",
                    color = ErrRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(ui.border)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(BrandGreen)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(text = item.status, color = ui.tx3, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun FeatureOverviewSection(
    ui: UiTokens,
    onPasteClick: () -> Unit,
    onBrowseFeed: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp)
    ) {
        HorizontalDivider(color = ui.border, thickness = 1.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Quick start",
                    color = ui.tx,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = BrandGreen.copy(alpha = 0.16f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onBrowseFeed)
                    ) {
                        Text(
                            text = "YouTube Feed →",
                            color = BrandGreenDark,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = ui.soft,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onPasteClick)
                    ) {
                        Text(
                            text = "Paste link",
                            color = ui.tx,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            FeatureCard(
                accent = Color(0xFF9B51E0),
                title = "Swipe left for native YouTube Feed",
                body = "Browse geo-localized trending, music, and personalized recommendations in your own UI with zero ads.",
                ui = ui
            ) { VideoIcon(color = Color(0xFF9B51E0), size = 18.dp) }

            FeatureCard(
                accent = BrandGreenDark,
                title = "MP3 audio & MP4 video",
                body = "Download 128–320 kbps MP3 music or 360p–1080p HD MP4 videos directly on your phone.",
                ui = ui
            ) { DownloadIcon(color = BrandGreenDark, size = 18.dp, strokeWidth = 2.1f) }

            FeatureCard(
                accent = Color(0xFFD97706),
                title = "Switch Video & Audio-only live",
                body = "Switch between Audio-only and 360p–1080p video without restarting, with an Up Next queue and offline playback.",
                ui = ui
            ) { MusicNoteIcon(color = Color(0xFFD97706), size = 18.dp) }
        }
    }
}

@Composable
private fun FeatureCard(
    accent: Color,
    title: String,
    body: String,
    ui: UiTokens,
    icon: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ui.card,
        border = BorderStroke(1.dp, ui.border)
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    icon()
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    color = ui.tx,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(text = body, color = ui.tx2, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QualitySheet(
    item: SearchItem,
    ui: UiTokens,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit
) {
    val audioFormats = FORMATS.mapIndexedNotNull { idx, f -> if (!f.isVideo) idx to f else null }
    val videoFormats = FORMATS.mapIndexedNotNull { idx, f -> if (f.isVideo) idx to f else null }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ui.card,
        contentColor = ui.tx
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = item.thumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(76.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ui.soft)
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        color = ui.tx,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(text = "Choose Audio (MP3) or Video (MP4)", color = ui.tx3, fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(2.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                MusicNoteIcon(color = BrandGreenDark, size = 15.dp)
                Spacer(Modifier.width(6.dp))
                Text("Audio (MP3)", color = ui.tx2, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                audioFormats.forEach { (idx, f) ->
                    val highlighted = idx == 1
                    val shortLabel = "${f.kbps}k"
                    if (highlighted) {
                        Button(
                            onClick = { onPick(idx) },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandGreen,
                                contentColor = Color.White
                            )
                        ) {
                            Text(shortLabel, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onPick(idx) },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            border = BorderStroke(1.dp, ui.border),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ui.tx)
                        ) {
                            Text(shortLabel, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                VideoIcon(color = BrandGreenDark, size = 15.dp)
                Spacer(Modifier.width(6.dp))
                Text("Video (MP4)", color = ui.tx2, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                videoFormats.forEach { (idx, f) ->
                    val highlighted = f.maxHeight == 720
                    val shortLabel = "${f.maxHeight}p"
                    if (highlighted) {
                        Button(
                            onClick = { onPick(idx) },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandGreen,
                                contentColor = Color.White
                            )
                        ) {
                            Text(shortLabel, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onPick(idx) },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            border = BorderStroke(1.dp, ui.border),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ui.tx)
                        ) {
                            Text(shortLabel, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        }
                    }
                }
            }
        }
    }
}

/* ============================================================================
 * DOWNLOADS SCREEN
 * ============================================================================ */

@Composable
private fun DownloadsScreen(
    vm: AppViewModel,
    ui: UiTokens,
    active: List<DlItem>
) {
    val ctx = LocalContext.current
    val tick by DlState.tick.collectAsState()
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }

    LaunchedEffect(tick) {
        tracks = withContext(Dispatchers.IO) { loadTracks(ctx) }
    }

    val mp3Count = tracks.count { !it.isVideo }
    val mp4Count = tracks.count { it.isVideo }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ui.bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "dl_header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Downloads",
                    color = ui.tx,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp
                )
                Surface(shape = CircleShape, color = ui.soft) {
                    Text(
                        text = "$mp3Count MP3 • $mp4Count MP4",
                        color = ui.tx2,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (active.isNotEmpty()) {
            item(key = "active_lbl") {
                Text("In progress", color = ui.tx3, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            items(active, key = { it.key }) { d ->
                ActiveDownloadCard(item = d, ui = ui)
            }
            item(key = "sep") { Spacer(Modifier.height(6.dp)) }
        }

        if (tracks.isEmpty()) {
            item(key = "empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = ui.card,
                    border = BorderStroke(1.dp, ui.border)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        MusicNoteIcon(color = ui.tx3, size = 28.dp)
                        Spacer(Modifier.height(10.dp))
                        Text("No downloads yet", color = ui.tx, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Search a song or browse YouTube Feed to save MP3 or MP4 files here.",
                            color = ui.tx3,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        itemsIndexed(tracks, key = { _, t -> t.uri.toString() }) { idx, t ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { vm.playLocalQueue(tracks, idx) },
                shape = RoundedCornerShape(12.dp),
                color = ui.card,
                border = BorderStroke(1.dp, ui.border)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(BrandGreen.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (t.isVideo) {
                            VideoIcon(color = BrandGreenDark, size = 16.dp)
                        } else {
                            PlayTriangleIcon(color = BrandGreenDark, size = 12.dp)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = t.title,
                            color = ui.tx,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = BrandGreen.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (t.isVideo) "MP4" else "MP3",
                                    color = BrandGreenDark,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            Text(
                                text = "${fmtTime(t.durationMs)} • ${"%.1f".format(t.sizeBytes / 1048576.0)} MB",
                                color = ui.tx3,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable {
                                try {
                                    ctx.contentResolver.delete(t.uri, null, null)
                                } catch (_: Exception) {
                                }
                                DlState.refresh()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        TrashIcon(color = ui.tx3, size = 17.dp)
                    }
                }
            }
        }
    }
}

/* ============================================================================
 * SETTINGS SCREEN
 * ============================================================================ */

@Composable
private fun SettingsScreen(
    vm: AppViewModel,
    ui: UiTokens,
    dark: Boolean,
    onDark: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ui.bg)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Settings",
            color = ui.tx,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.4).sp
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = ui.card,
            border = BorderStroke(1.dp, ui.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Dark theme", color = ui.tx, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Switch between light and night mode", color = ui.tx3, fontSize = 12.sp)
                }
                Switch(
                    checked = dark,
                    onCheckedChange = onDark,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = BrandGreen
                    )
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = ui.card,
            border = BorderStroke(1.dp, ui.border)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("YouTube Feed & Cookies", color = ui.tx, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Region detected: ${vm.feedCountry.ifBlank { "Auto" }}. Recommendations adapt to your saved YouTube cookies and watch history.",
                    color = ui.tx2,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                OutlinedButton(
                    onClick = { vm.clearFeedHistoryAndCookies() },
                    shape = CircleShape,
                    border = BorderStroke(1.dp, ui.border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ui.tx)
                ) {
                    Text("Clear cookies & feed history", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                if (vm.feedResetMsg.isNotBlank()) {
                    Text(vm.feedResetMsg, color = OkGreen, fontSize = 12.sp)
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = ui.card,
            border = BorderStroke(1.dp, ui.border)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("App updates", color = ui.tx, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "If search or download stops working, check for a newer version.",
                    color = ui.tx2,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Button(
                    onClick = { vm.checkUpdate() },
                    enabled = !vm.updating,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = Color.White)
                ) {
                    Text(
                        text = if (vm.updating) "Checking…" else "Check for updates",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                if (vm.engineMsg.isNotBlank()) {
                    Text(vm.engineMsg, color = ui.tx3, fontSize = 12.sp)
                }
            }
        }
    }
}

/* ============================================================================
 * UNIFIED VIDEO + AUDIO PLAYER (YouTube Feed UI + Snaptube-style Action Bar)
 * ============================================================================ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnifiedPlayerOverlay(
    vm: AppViewModel,
    ui: UiTokens,
    onMinimize: () -> Unit,
    onRequestDownload: (SearchItem) -> Unit
) {
    BackHandler { onMinimize() }

    val entry = vm.currentEntry ?: return
    var showControls by remember { mutableStateOf(true) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }
    var showActionMenu by remember { mutableStateOf(false) }

    var dragging by remember { mutableStateOf(false) }
    var dragMs by remember { mutableLongStateOf(0L) }
    var seekFlashLabel by remember { mutableStateOf<String?>(null) }
    var seekFlashRight by remember { mutableStateOf(false) }

    LaunchedEffect(seekFlashLabel) {
        if (seekFlashLabel != null) {
            delay(650L)
            seekFlashLabel = null
        }
    }

    fun seekSide(forward: Boolean) {
        val delta = if (forward) 10_000L else -10_000L
        vm.seekBy(delta)
        seekFlashRight = forward
        seekFlashLabel = if (forward) "+10s" else "-10s"
        showControls = true
    }

    // Auto-hide video overlay controls while playing in video mode
    LaunchedEffect(showControls, vm.isPlaying, vm.isVideoActive, dragging) {
        if (showControls && vm.isPlaying && vm.isVideoActive && !dragging) {
            delay(3200L)
            showControls = false
        }
    }

    fun toggleAudioVideoMode() {
        if (entry.isLocal || vm.streamOptions.isEmpty()) return
        if (vm.isVideoActive) {
            vm.streamOptions.firstOrNull { it.isAudioOnly }?.let { vm.selectStreamOption(it) }
        } else {
            val vid = vm.streamOptions
                .filter { !it.isAudioOnly }
                .filter { it.height <= 720 }
                .maxByOrNull { it.height }
                ?: vm.streamOptions.firstOrNull { !it.isAudioOnly }
            vid?.let { vm.selectStreamOption(it) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ui.bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
            .navigationBarsPadding()
    ) {
        // 1. Top Black 16:9 Video / Audio Stage (stays pinned while feed scrolls below)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .statusBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val w = size.width.toFloat()
                            when {
                                offset.x < w * 0.30f -> seekSide(forward = false)
                                offset.x > w * 0.70f -> seekSide(forward = true)
                                else -> showControls = !showControls
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (vm.isVideoActive) {
                    val exo = vm.exoPlayer
                    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val boxRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else 16f / 9f
                        val vidMod = if (boxRatio > vm.videoAspectRatio) {
                            Modifier.fillMaxHeight().aspectRatio(vm.videoAspectRatio)
                        } else {
                            Modifier.fillMaxWidth().aspectRatio(vm.videoAspectRatio)
                        }
                        AndroidView(
                            factory = { c ->
                                TextureView(c).apply {
                                    keepScreenOn = true
                                    exo?.setVideoTextureView(this)
                                }
                            },
                            update = { tv -> exo?.setVideoTextureView(tv) },
                            onRelease = { tv -> exo?.clearVideoTextureView(tv) },
                            modifier = vidMod
                        )
                    }
                } else {
                    // Audio-only blurred artwork stage
                    if (entry.thumbUrl != null) {
                        AsyncImage(
                            model = entry.thumbUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .blur(22.dp)
                        )
                    } else {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Brush.linearGradient(listOf(Color(0xFF1C2E20), Color(0xFF111512))))
                        )
                    }
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxHeight(0.70f)
                                .aspectRatio(1f),
                            shape = RoundedCornerShape(10.dp),
                            color = PlayerActiveRow,
                            shadowElevation = 6.dp
                        ) {
                            if (entry.thumbUrl != null) {
                                AsyncImage(
                                    model = entry.thumbUrl,
                                    contentDescription = entry.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    BrandLogoIcon(Modifier.size(48.dp))
                                }
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Surface(
                            shape = CircleShape,
                            color = BrandGreen.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, BrandGreen)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HeadphonesIcon(color = BrandGreen, size = 14.dp)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Audio-only",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Left / right -10s / +10s tap feedback badge
                seekFlashLabel?.let { lbl ->
                    Box(
                        modifier = Modifier
                            .align(if (seekFlashRight) Alignment.CenterEnd else Alignment.CenterStart)
                            .padding(horizontal = 24.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = lbl,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                
                        // Left / right -10s / +10s tap feedback badge
        seekFlashLabel?.let { lbl ->
            Box(
                modifier = Modifier
                    .align(if (seekFlashRight) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = lbl,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Loading / error overlay
        if (vm.playerError.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(vm.playerError, color = Color.White, fontSize = 12.5.sp, textAlign = TextAlign.Center)
                    }
                } else if (vm.isResolving || vm.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(38.dp),
                        color = BrandGreen,
                        strokeWidth = 3.dp
                    )
                }

                // Video Overlay Controls (exact screenshot layout)
                val controlsVisible = showControls || !vm.isVideoActive || !vm.isPlaying || vm.playerError.isNotBlank()
                if (controlsVisible) {
                    // Subtle scrim for legibility over bright video frames
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = if (vm.isVideoActive) 0.34f else 0.12f))
                    )

                    // Top Row: Back arrow | spacer | Mini-player icon | 3-dots
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onMinimize),
                            contentAlignment = Alignment.Center
                        ) {
                            BackArrowIcon(color = Color.White, size = 20.dp)
                        }
                        Spacer(Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onMinimize),
                            contentAlignment = Alignment.Center
                        ) {
                            MiniPlayerIcon(color = Color.White, size = 19.dp)
                        }
                        Box {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { showTopMenu = true },
                                contentAlignment = Alignment.Center
                            ) {
                                MoreDotsIcon(color = Color.White, size = 18.dp)
                            }
                            DropdownMenu(
                                expanded = showTopMenu,
                                onDismissRequest = { showTopMenu = false },
                                containerColor = ui.card
                            ) {
                                if (!entry.isLocal && vm.streamOptions.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Quality (${vm.currentQualityLabel})", color = ui.tx) },
                                        onClick = { showTopMenu = false; showQualitySheet = true }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Playback speed (${formatSpeed(vm.playbackSpeed)})", color = ui.tx) },
                                    onClick = { showTopMenu = false; showSpeedSheet = true }
                                )
                                DropdownMenuItem(
                                    text = {
                                        val lbl = if (vm.sleepRemainingSec > 0) {
                                            "Sleep timer (${fmtTime(vm.sleepRemainingSec * 1000L)})"
                                        } else "Sleep timer"
                                        Text(lbl, color = ui.tx)
                                    },
                                    onClick = { showTopMenu = false; showSleepSheet = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Close player", color = ErrRed) },
                                    onClick = { showTopMenu = false; vm.stopPlayer() }
                                )
                            }
                        }
                    }

                    // Center Row: |<  Play/Pause  >|
                    if (!vm.isResolving && !vm.isBuffering && vm.playerError.isBlank()) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(42.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable { vm.playPrevious() },
                                contentAlignment = Alignment.Center
                            ) {
                                SkipIcon(color = Color.White, forward = false, size = 24.dp)
                            }

                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .clickable { vm.togglePlayPause() },
                                contentAlignment = Alignment.Center
                            ) {
                                if (vm.isPlaying) {
                                    PauseIcon(color = Color.White, size = 34.dp)
                                } else {
                                    PlayTriangleIcon(color = Color.White, size = 36.dp)
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable { vm.playNext() },
                                contentAlignment = Alignment.Center
                            ) {
                                SkipIcon(color = Color.White, forward = true, size = 24.dp)
                            }
                        }
                    }

                    // Bottom Row: 00:00  [Seekbar]  18:12  [Fullscreen]
                    val shownPos = if (dragging) dragMs else vm.positionMs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = fmtTime(shownPos),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            PlayerSeekBar(
                                positionMs = shownPos,
                                bufferedMs = vm.bufferedMs,
                                durationMs = vm.durationMs,
                                accentColor = BrandGreen,
                                onScrub = { ms -> dragging = true; dragMs = ms },
                                onScrubFinished = { ms -> dragging = false; vm.seekTo(ms) }
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = fmtTime(vm.durationMs),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (!entry.isLocal || entry.isLocalVideo) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable { vm.ensureVideoForFullscreen() },
                                contentAlignment = Alignment.Center
                            ) {
                                FullscreenIcon(color = Color.White, exit = false, size = 17.dp)
                            }
                        }
                    }
                }
            }
        }

        // 2. Scrollable YouTube-Feed Area Below the Player
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(ui.bg),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Avatar + Title + Channel (matches screenshot)
            item(key = "player_title_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    val initial = entry.subtitle.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "Y"
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(BrandGreen.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            color = BrandGreenDark,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            color = ui.tx,
                            fontSize = 16.sp,
                            lineHeight = 21.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (entry.subtitle.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = entry.subtitle,
                                color = ui.tx3,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Big Pill Download Button + Headphones (Audio-only toggle) + 3-dots (matches screenshot)
            item(key = "player_action_row") {
                val searchItem = entry.toSearchItem()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (searchItem != null) {
                                onRequestDownload(searchItem)
                            } else {
                                vm.togglePlayPause()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandGreen,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = if (searchItem != null) "Download" else if (vm.isPlaying) "Pause" else "Play",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(Modifier.width(14.dp))

                    // Headphones button: switches live between Audio-only and Video
                    val audioModeActive = !vm.isVideoActive
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (audioModeActive && !entry.isLocal) BrandGreen.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable(enabled = !entry.isLocal && vm.streamOptions.isNotEmpty()) {
                                toggleAudioVideoMode()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        HeadphonesIcon(
                            color = if (audioModeActive && !entry.isLocal) BrandGreenDark else ui.tx,
                            size = 22.dp
                        )
                    }

                    Spacer(Modifier.width(4.dp))

                    // 3-dots menu for all extra player controls
                    Box {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { showActionMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            MoreDotsIcon(color = ui.tx, size = 20.dp)
                        }
                        DropdownMenu(
                            expanded = showActionMenu,
                            onDismissRequest = { showActionMenu = false },
                            containerColor = ui.card
                        ) {
                            if (!entry.isLocal && vm.streamOptions.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("Video quality / Audio-only", color = ui.tx) },
                                    onClick = { showActionMenu = false; showQualitySheet = true }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Playback speed (${formatSpeed(vm.playbackSpeed)})", color = ui.tx) },
                                onClick = { showActionMenu = false; showSpeedSheet = true }
                            )
                            DropdownMenuItem(
                                text = {
                                    val lbl = if (vm.sleepRemainingSec > 0) {
                                        "Sleep timer (${fmtTime(vm.sleepRemainingSec * 1000L)})"
                                    } else "Sleep timer"
                                    Text(lbl, color = ui.tx)
                                },
                                onClick = { showActionMenu = false; showSleepSheet = true }
                            )
                            DropdownMenuItem(
                                text = {
                                    val rep = when (vm.repeatMode) {
                                        QueueRepeatMode.OFF -> "Repeat: Off"
                                        QueueRepeatMode.ALL -> "Repeat: All"
                                        QueueRepeatMode.ONE -> "Repeat: One"
                                    }
                                    Text(rep, color = ui.tx)
                                },
                                onClick = { showActionMenu = false; vm.toggleRepeat() }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (vm.shuffleEnabled) "Shuffle: On" else "Shuffle: Off",
                                        color = ui.tx
                                    )
                                },
                                onClick = { showActionMenu = false; vm.toggleShuffle() }
                            )
                            DropdownMenuItem(
                                text = { Text("Close player", color = ErrRed) },
                                onClick = { showActionMenu = false; vm.stopPlayer() }
                            )
                        }
                    }
                }
            }

            item(key = "player_divider") {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = ui.border, thickness = 1.dp)
            }

            // Up Next Feed Header
            item(key = "up_next_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Up next",
                        color = ui.tx,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${(vm.currentIndex + 1).coerceAtLeast(1)} / ${vm.queue.size.coerceAtLeast(1)}",
                        color = ui.tx3,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // YouTube Feed-style Up Next Cards
            itemsIndexed(vm.queue, key = { idx, q -> "${idx}_${q.id}" }) { idx, qItem ->
                if (idx != vm.currentIndex) {
                    QueueFeedCard(
                        entry = qItem,
                        ui = ui,
                        onClick = { vm.playQueueIndex(idx) },
                        onDownload = qItem.toSearchItem()?.let { s -> { onRequestDownload(s) } }
                    )
                }
            }
        }
    }

    // Bottom Sheet: Quality / Audio-only Switcher
    if (showQualitySheet) {
        ModalBottomSheet(
            onDismissRequest = { showQualitySheet = false },
            containerColor = ui.card,
            contentColor = ui.tx
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Playback quality", color = ui.tx, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "Switch between Audio-only and Video resolution instantly",
                    color = ui.tx3,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(4.dp))
                vm.streamOptions.forEach { opt ->
                    val selected = vm.selectedOption?.label == opt.label
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                vm.selectStreamOption(opt)
                                showQualitySheet = false
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) BrandGreen.copy(alpha = 0.16f) else ui.soft,
                        border = BorderStroke(1.dp, if (selected) BrandGreen else ui.border)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (opt.isAudioOnly) {
                                    HeadphonesIcon(color = if (selected) BrandGreenDark else ui.tx2, size = 17.dp)
                                } else {
                                    VideoIcon(color = if (selected) BrandGreenDark else ui.tx2, size = 17.dp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = opt.label,
                                    color = if (selected) BrandGreenDark else ui.tx,
                                    fontSize = 14.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                            if (selected) {
                                Text("Active", color = BrandGreenDark, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Bottom Sheet: Playback Speed
    if (showSpeedSheet) {
        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        ModalBottomSheet(
            onDismissRequest = { showSpeedSheet = false },
            containerColor = ui.card,
            contentColor = ui.tx
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Playback speed", color = ui.tx, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                speeds.forEach { sp ->
                    val selected = vm.playbackSpeed == sp
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                vm.setSpeed(sp)
                                showSpeedSheet = false
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) BrandGreen.copy(alpha = 0.16f) else ui.soft,
                        border = BorderStroke(1.dp, if (selected) BrandGreen else ui.border)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (sp == 1.0f) "1.0x (Normal)" else formatSpeed(sp),
                                color = if (selected) BrandGreenDark else ui.tx,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                            if (selected) {
                                Text("Active", color = BrandGreenDark, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Bottom Sheet: Sleep Timer
    if (showSleepSheet) {
        val options = listOf(0 to "Off", 10 to "10 minutes", 15 to "15 minutes", 30 to "30 minutes", 45 to "45 minutes", 60 to "60 minutes")
        ModalBottomSheet(
            onDismissRequest = { showSleepSheet = false },
            containerColor = ui.card,
            contentColor = ui.tx
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sleep timer", color = ui.tx, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (vm.sleepRemainingSec > 0) {
                        Text(
                            text = "${fmtTime(vm.sleepRemainingSec * 1000L)} left",
                            color = BrandGreenDark,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                options.forEach { (mins, label) ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                vm.setSleepTimer(mins)
                                showSleepSheet = false
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = ui.soft,
                        border = BorderStroke(1.dp, ui.border)
                    ) {
                        Text(
                            text = label,
                            color = if (mins == 0 && vm.sleepRemainingSec > 0) ErrRed else ui.tx,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueFeedCard(
    entry: QueueEntry,
    ui: UiTokens,
    onClick: () -> Unit,
    onDownload: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(bottom = 14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(ui.soft),
            contentAlignment = Alignment.Center
        ) {
            if (entry.thumbUrl != null) {
                AsyncImage(
                    model = entry.thumbUrl,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (entry.isLocalVideo) {
                VideoIcon(color = BrandGreenDark, size = 38.dp)
            } else {
                MusicNoteIcon(color = BrandGreenDark, size = 38.dp)
            }
            if (entry.duration.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.80f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = entry.duration,
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            val initial = entry.subtitle.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "Y"
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(BrandGreen.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    color = BrandGreenDark,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    color = ui.tx,
                    fontSize = 14.5.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = entry.subtitle,
                        color = ui.tx3,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onDownload != null) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(BrandGreen.copy(alpha = 0.16f))
                        .clickable(onClick = onDownload),
                    contentAlignment = Alignment.Center
                ) {
                    DownloadIcon(color = BrandGreenDark, size = 16.dp, strokeWidth = 2.2f)
                }
            }
        }
    }
}

/* ============================================================================
 * FULLSCREEN LANDSCAPE VIDEO OVERLAY
 * ============================================================================ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullscreenVideoOverlay(
    vm: AppViewModel,
    onExitFullscreen: () -> Unit
) {
    val ctx = LocalContext.current
    val activity = remember(ctx) { ctx.findActivity() }
    val entry = vm.currentEntry ?: return

    var showControls by remember { mutableStateOf(true) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var dragMs by remember { mutableLongStateOf(0L) }
    var seekFlashLabel by remember { mutableStateOf<String?>(null) }
    var seekFlashRight by remember { mutableStateOf(false) }

    LaunchedEffect(seekFlashLabel) {
        if (seekFlashLabel != null) {
            delay(650L)
            seekFlashLabel = null
        }
    }

    fun seekSide(forward: Boolean) {
        val delta = if (forward) 10_000L else -10_000L
        vm.seekBy(delta)
        seekFlashRight = forward
        seekFlashLabel = if (forward) "+10s" else "-10s"
        showControls = true
    }

    DisposableEffect(Unit) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    BackHandler { onExitFullscreen() }

    LaunchedEffect(showControls, vm.isPlaying, dragging) {
        if (showControls && vm.isPlaying && !dragging) {
            delay(3200L)
            showControls = false
        }
    }

    val exo = vm.exoPlayer

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat()
                    when {
                        offset.x < w * 0.30f -> seekSide(forward = false)
                        offset.x > w * 0.70f -> seekSide(forward = true)
                        else -> showControls = !showControls
                    }
                }
            }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val boxRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else 16f / 9f
            val vidMod = if (boxRatio > vm.videoAspectRatio) {
                Modifier.fillMaxHeight().aspectRatio(vm.videoAspectRatio)
            } else {
                Modifier.fillMaxWidth().aspectRatio(vm.videoAspectRatio)
            }
            AndroidView(
                factory = { c ->
                    TextureView(c).apply {
                        keepScreenOn = true
                        exo?.setVideoTextureView(this)
                    }
                },
                update = { tv -> exo?.setVideoTextureView(tv) },
                onRelease = { tv -> exo?.clearVideoTextureView(tv) },
                modifier = vidMod
            )
        }

        if (vm.isResolving || vm.isBuffering) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center).size(42.dp),
                color = BrandGreen,
                strokeWidth = 3.5.dp
            )
        }

        if (showControls) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onExitFullscreen),
                    contentAlignment = Alignment.Center
                ) {
                    BackArrowIcon(color = Color.White, size = 18.dp)
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = entry.title,
                    color = Color.White,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!entry.isLocal && vm.streamOptions.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = Color.Black.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, BrandGreen),
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .clickable { showQualitySheet = true }
                    ) {
                        Text(
                            text = vm.currentQualityLabel,
                            color = BrandGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onExitFullscreen),
                    contentAlignment = Alignment.Center
                ) {
                    FullscreenIcon(color = Color.White, exit = true, size = 17.dp)
                }
            }

            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { vm.seekBy(-10_000L) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("-10s", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(BrandGreen.copy(alpha = 0.92f))
                        .clickable { vm.togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    if (vm.isPlaying) {
                        PauseIcon(color = Color.White, size = 22.dp)
                    } else {
                        PlayTriangleIcon(color = Color.White, size = 22.dp)
                    }
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable { vm.seekBy(10_000L) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("+10s", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            val shownPos = if (dragging) dragMs else vm.positionMs
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))))
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                PlayerSeekBar(
                    positionMs = shownPos,
                    bufferedMs = vm.bufferedMs,
                    durationMs = vm.durationMs,
                    accentColor = BrandGreen,
                    onScrub = { dragging = true; dragMs = it },
                    onScrubFinished = { dragging = false; vm.seekTo(it) }
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(fmtTime(shownPos), color = Color.White, fontSize = 12.sp)
                    Text(fmtTime(vm.durationMs), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                }
            }
        }
    }

    if (showQualitySheet) {
        ModalBottomSheet(
            onDismissRequest = { showQualitySheet = false },
            containerColor = PlayerActiveRow,
            contentColor = PlayerText
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Select resolution", color = PlayerText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                vm.streamOptions.forEach { opt ->
                    val selected = vm.selectedOption?.label == opt.label
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                vm.selectStreamOption(opt)
                                showQualitySheet = false
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) BrandGreen.copy(alpha = 0.18f) else PlayerQueueBg
                    ) {
                        Text(
                            text = opt.label,
                            color = if (selected) BrandGreen else PlayerText,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

/* ============================================================================
 * CUSTOM BUFFERED SEEKBAR
 * ============================================================================ */

@Composable
private fun PlayerSeekBar(
    positionMs: Long,
    bufferedMs: Long,
    durationMs: Long,
    accentColor: Color,
    onScrub: (Long) -> Unit,
    onScrubFinished: (Long) -> Unit
) {
    val safeDur = durationMs.coerceAtLeast(1L)
    val posFrac = (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
    val bufFrac = (bufferedMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().height(26.dp),
        contentAlignment = Alignment.Center
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        var lastScrubMs by remember { mutableLongStateOf(positionMs) }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(safeDur, widthPx) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / widthPx).coerceIn(0f, 1f)
                        onScrubFinished((frac * safeDur).toLong())
                    }
                }
                .pointerInput(safeDur, widthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val frac = (offset.x / widthPx).coerceIn(0f, 1f)
                            lastScrubMs = (frac * safeDur).toLong()
                            onScrub(lastScrubMs)
                        },
                        onHorizontalDrag = { change, _ ->
                            val frac = (change.position.x / widthPx).coerceIn(0f, 1f)
                            lastScrubMs = (frac * safeDur).toLong()
                            onScrub(lastScrubMs)
                        },
                        onDragEnd = { onScrubFinished(lastScrubMs) },
                        onDragCancel = { onScrubFinished(lastScrubMs) }
                    )
                }
        ) {
            val cy = size.height / 2f
            val trackH = 3.5.dp.toPx()
            val thumbR = 6.5.dp.toPx()

            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(0f, cy),
                end = Offset(size.width, cy),
                strokeWidth = trackH,
                cap = StrokeCap.Round
            )
            if (bufFrac > 0f) {
                drawLine(
                    color = Color.White.copy(alpha = 0.42f),
                    start = Offset(0f, cy),
                    end = Offset(size.width * bufFrac, cy),
                    strokeWidth = trackH,
                    cap = StrokeCap.Round
                )
            }
            val playX = size.width * posFrac
            drawLine(
                color = accentColor,
                start = Offset(0f, cy),
                end = Offset(playX, cy),
                strokeWidth = trackH,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = accentColor,
                radius = thumbR,
                center = Offset(playX.coerceIn(thumbR, (size.width - thumbR).coerceAtLeast(thumbR)), cy)
            )
        }
    }
}

private fun formatSpeed(speed: Float): String {
    return if (speed % 1f == 0f) "${speed.toInt()}x" else "${speed}x"
}

/* ============================================================================
 * MINI PLAYER & 4-TAB SWIPEABLE BOTTOM BAR
 * ============================================================================ */

@Composable
private fun MiniPlayerBar(
    vm: AppViewModel,
    ui: UiTokens,
    onExpand: () -> Unit
) {
    val entry = vm.currentEntry ?: return
    val progress = if (vm.durationMs > 0L) {
        (vm.positionMs.toFloat() / vm.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(Modifier.fillMaxWidth().background(ui.card)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(ui.border)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .background(BrandGreen)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onExpand)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(BrandGreen.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                if (entry.thumbUrl != null) {
                    AsyncImage(
                        model = entry.thumbUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (entry.isLocalVideo) {
                    VideoIcon(color = BrandGreenDark, size = 16.dp)
                } else {
                    MusicNoteIcon(color = BrandGreenDark, size = 16.dp)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    color = ui.tx,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = if (vm.durationMs > 0L) {
                    "${vm.currentQualityLabel} • ${fmtTime(vm.positionMs)} / ${fmtTime(vm.durationMs)}"
                } else {
                    "${vm.currentQualityLabel} • ${entry.subtitle}"
                }
                Text(
                    text = sub,
                    color = ui.tx3,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(BrandGreen)
                    .clickable { vm.togglePlayPause() },
                contentAlignment = Alignment.Center
            ) {
                if (vm.isPlaying) {
                    PauseIcon(color = Color.White, size = 12.dp)
                } else {
                    PlayTriangleIcon(color = Color.White, size = 12.dp)
                }
            }
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable { vm.stopPlayer() },
                contentAlignment = Alignment.Center
            ) {
                CloseIcon(color = ui.tx3, size = 13.dp)
            }
        }
    }
}

@Composable
private fun AppBottomBar(
    selected: Int,
    activeCount: Int,
    ui: UiTokens,
    onSelect: (Int) -> Unit
) {
    HorizontalDivider(color = ui.border, thickness = 1.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ui.bg)
            .navigationBarsPadding()
            .height(58.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val tabs = listOf("Home", "YouTube", "Downloads", "Settings")
        tabs.forEachIndexed { idx, label ->
            val isSelected = selected == idx
            val tint = if (isSelected) BrandGreenDark else ui.tx3
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable { onSelect(idx) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box {
                    when (idx) {
                        0 -> HomeIcon(color = tint, size = 20.dp)
                        1 -> FeedPlayIcon(color = tint, size = 20.dp)
                        2 -> DownloadIcon(color = tint, size = 20.dp, strokeWidth = 2.0f)
                        else -> SettingsIcon(color = tint, size = 20.dp)
                    }
                    if (idx == 2 && activeCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(BrandGreen)
                                .border(1.dp, ui.bg, CircleShape)
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = label,
                    color = tint,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

/* ============================================================================
 * CUSTOM VECTOR GRAPHICS
 * ============================================================================ */

@Composable
private fun HeroBackdrop(bgColor: Color, modifier: Modifier = Modifier) {
    val tileColors = remember {
        listOf(
            Color(0xFFFFCC00), Color.Transparent, Color(0xFFE1306C), Color(0xFF25D366),
            Color(0xFF000000), Color(0xFF7C4DFF), Color(0xFFFFCC00), Color(0xFFFF4500),
            Color(0xFF25D366), Color(0xFF1877F2), Color(0xFFFF0000), Color(0xFFE60023),
            Color.Transparent, Color(0xFFE1306C), Color(0xFF000000), Color(0xFF2F7BFF),
            Color(0xFFFF4444), Color(0xFFE1306C), Color(0xFF25D366), Color(0xFF000000),
            Color(0xFFFF4500), Color.Transparent, Color(0xFF000000), Color(0xFFE60023)
        )
    }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val tile = 56.dp.toPx()
            val gap = 14.dp.toPx()
            val step = tile + gap
            val corner = 8.dp.toPx()
            rotate(degrees = -26f, pivot = Offset(0f, 0f)) {
                var idx = 0
                for (row in 0 until 5) {
                    for (col in -1 until 9) {
                        val c = tileColors[idx % tileColors.size]
                        idx++
                        if (c != Color.Transparent) {
                            drawRoundRect(
                                color = c.copy(alpha = 0.14f),
                                topLeft = Offset(col * step - 20f, row * step + 10f),
                                size = Size(tile, tile),
                                cornerRadius = CornerRadius(corner, corner)
                            )
                        }
                    }
                }
            }
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.35f to bgColor.copy(alpha = 0.12f),
                    0.95f to bgColor
                )
            )
        }
    }
}

@Composable
private fun BrandLogoIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val k = s / 512f

        val circleClip = Path().apply { addOval(Rect(0f, 0f, s, s)) }
        clipPath(circleClip) {
            drawCircle(color = BrandGreenDark, radius = 256f * k, center = Offset(256f * k, 256f * k))
            drawCircle(color = BrandGreen, radius = 256f * k, center = Offset(222f * k, 222f * k))
        }

        val playPath = Path().apply {
            moveTo(180f * k, 164f * k)
            quadraticTo(180f * k, 136f * k, 203.7f * k, 150.9f * k)
            lineTo(354.3f * k, 245.1f * k)
            quadraticTo(378f * k, 260f * k, 354.3f * k, 274.9f * k)
            lineTo(203.7f * k, 369.1f * k)
            quadraticTo(180f * k, 384f * k, 180f * k, 356f * k)
            close()
        }
        drawPath(playPath, color = BrandPlayLight)

        val highlight = Path().apply {
            moveTo(180f * k, 168f * k)
            cubicTo(216f * k, 192f * k, 262f * k, 216f * k, 262f * k, 260f * k)
            cubicTo(262f * k, 304f * k, 216f * k, 328f * k, 180f * k, 352f * k)
            close()
        }
        clipPath(playPath) {
            drawPath(highlight, color = BrandPlayHighlight)
        }
    }
}

@Composable
private fun FeedPlayIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 1.9.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.08f, h * 0.20f),
            size = Size(w * 0.84f, h * 0.60f),
            cornerRadius = CornerRadius(w * 0.18f, w * 0.18f),
            style = Stroke(sw)
        )
        val tri = Path().apply {
            moveTo(w * 0.42f, h * 0.36f)
            lineTo(w * 0.66f, h * 0.50f)
            lineTo(w * 0.42f, h * 0.64f)
            close()
        }
        drawPath(tri, color)
    }
}

@Composable
private fun RefreshIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val sw = 1.9.dp.toPx()
        val pad = w * 0.18f
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 295f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2f, w - pad * 2f),
            style = Stroke(sw, cap = StrokeCap.Round)
        )
        val head = Path().apply {
            moveTo(w * 0.72f, w * 0.14f)
            lineTo(w * 0.84f, w * 0.32f)
            lineTo(w * 0.64f, w * 0.34f)
        }
        drawPath(head, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun SpeedBadgeIcon(color: Color, speed: Float, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .border(1.7.dp, color, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (speed == 1.0f) "1x" else formatSpeed(speed),
            color = color,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
private fun SleepTimerIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 1.8.dp.toPx()
        drawCircle(color, radius = w * 0.36f, center = Offset(w * 0.50f, h * 0.55f), style = Stroke(sw))
        drawLine(color, Offset(w * 0.40f, h * 0.12f), Offset(w * 0.60f, h * 0.12f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.22f, h * 0.24f), Offset(w * 0.32f, h * 0.16f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.78f, h * 0.24f), Offset(w * 0.68f, h * 0.16f), sw, StrokeCap.Round)
        val z = Path().apply {
            moveTo(w * 0.40f, h * 0.44f)
            lineTo(w * 0.60f, h * 0.44f)
            lineTo(w * 0.40f, h * 0.66f)
            lineTo(w * 0.60f, h * 0.66f)
        }
        drawPath(z, color, style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun MoreDotsIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val cx = this.size.width / 2f
        val r = 1.6.dp.toPx()
        drawCircle(color, r, Offset(cx, this.size.height * 0.22f))
        drawCircle(color, r, Offset(cx, this.size.height * 0.50f))
        drawCircle(color, r, Offset(cx, this.size.height * 0.78f))
    }
}

@Composable
private fun QueueHandleIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 1.8.dp.toPx()
        drawLine(color, Offset(w * 0.12f, h * 0.36f), Offset(w * 0.88f, h * 0.36f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.12f, h * 0.64f), Offset(w * 0.88f, h * 0.64f), sw, StrokeCap.Round)
    }
}

@Composable
private fun FastSeekIcon(color: Color, forward: Boolean, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        if (forward) {
            drawPath(Path().apply { moveTo(w * 0.10f, h * 0.22f); lineTo(w * 0.50f, h * 0.50f); lineTo(w * 0.10f, h * 0.78f); close() }, color)
            drawPath(Path().apply { moveTo(w * 0.50f, h * 0.22f); lineTo(w * 0.90f, h * 0.50f); lineTo(w * 0.50f, h * 0.78f); close() }, color)
        } else {
            drawPath(Path().apply { moveTo(w * 0.90f, h * 0.22f); lineTo(w * 0.50f, h * 0.50f); lineTo(w * 0.90f, h * 0.78f); close() }, color)
            drawPath(Path().apply { moveTo(w * 0.50f, h * 0.22f); lineTo(w * 0.10f, h * 0.50f); lineTo(w * 0.50f, h * 0.78f); close() }, color)
        }
    }
}

@Composable
private fun ShuffleIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 1.9.dp.toPx()
        drawLine(color, Offset(w * 0.16f, h * 0.26f), Offset(w * 0.82f, h * 0.74f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.16f, h * 0.74f), Offset(w * 0.82f, h * 0.26f), sw, StrokeCap.Round)
        drawPath(Path().apply { moveTo(w * 0.66f, h * 0.22f); lineTo(w * 0.84f, h * 0.24f); lineTo(w * 0.80f, h * 0.42f) }, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(Path().apply { moveTo(w * 0.66f, h * 0.78f); lineTo(w * 0.84f, h * 0.76f); lineTo(w * 0.80f, h * 0.58f) }, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun SearchIcon(color: Color, size: Dp, strokeWidth: Float = 2.2f) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val sw = strokeWidth.dp.toPx()
        drawCircle(color = color, radius = w * 0.30f, center = Offset(w * 0.43f, w * 0.43f), style = Stroke(sw))
        drawLine(color, Offset(w * 0.65f, w * 0.65f), Offset(w * 0.88f, w * 0.88f), sw, StrokeCap.Round)
    }
}

@Composable
private fun DownloadIcon(color: Color, size: Dp, strokeWidth: Float = 1.9f) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = strokeWidth.dp.toPx()
        drawLine(color, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.68f), sw, StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(w * 0.27f, h * 0.46f)
            lineTo(w * 0.5f, h * 0.69f)
            lineTo(w * 0.73f, h * 0.46f)
        }
        drawPath(arrow, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.16f, h * 0.86f), Offset(w * 0.84f, h * 0.86f), sw, StrokeCap.Round)
    }
}

@Composable
private fun CloseIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val sw = 2.1.dp.toPx()
        drawLine(color, Offset(w * 0.18f, w * 0.18f), Offset(w * 0.82f, w * 0.82f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.82f, w * 0.18f), Offset(w * 0.18f, w * 0.82f), sw, StrokeCap.Round)
    }
}

@Composable
private fun BackArrowIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 2.1.dp.toPx()
        drawLine(color, Offset(w * 0.80f, h * 0.50f), Offset(w * 0.22f, h * 0.50f), sw, StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.48f, h * 0.24f)
            lineTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.48f, h * 0.76f)
        }
        drawPath(head, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun ChevronDownIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 2.2.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.20f, h * 0.36f)
            lineTo(w * 0.50f, h * 0.68f)
            lineTo(w * 0.80f, h * 0.36f)
        }
        drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun PlayTriangleIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val p = Path().apply {
            moveTo(w * 0.22f, h * 0.12f)
            lineTo(w * 0.88f, h * 0.50f)
            lineTo(w * 0.22f, h * 0.88f)
            close()
        }
        drawPath(p, color)
    }
}

@Composable
private fun PauseIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val barW = w * 0.26f
        val r = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        drawRoundRect(color, Offset(w * 0.18f, h * 0.12f), Size(barW, h * 0.76f), r)
        drawRoundRect(color, Offset(w * 0.56f, h * 0.12f), Size(barW, h * 0.76f), r)
    }
}

@Composable
private fun SkipIcon(color: Color, forward: Boolean, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 2.2.dp.toPx()
        if (forward) {
            val tri = Path().apply {
                moveTo(w * 0.20f, h * 0.18f)
                lineTo(w * 0.68f, h * 0.50f)
                lineTo(w * 0.20f, h * 0.82f)
                close()
            }
            drawPath(tri, color)
            drawLine(color, Offset(w * 0.78f, h * 0.20f), Offset(w * 0.78f, h * 0.80f), sw, StrokeCap.Round)
        } else {
            val tri = Path().apply {
                moveTo(w * 0.80f, h * 0.18f)
                lineTo(w * 0.32f, h * 0.50f)
                lineTo(w * 0.80f, h * 0.82f)
                close()
            }
            drawPath(tri, color)
            drawLine(color, Offset(w * 0.22f, h * 0.20f), Offset(w * 0.22f, h * 0.80f), sw, StrokeCap.Round)
        }
    }
}

@Composable
private fun RepeatIcon(color: Color, one: Boolean, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 1.9.dp.toPx()
        val top = Path().apply {
            moveTo(w * 0.18f, h * 0.44f)
            lineTo(w * 0.18f, h * 0.32f)
            lineTo(w * 0.80f, h * 0.32f)
        }
        drawPath(top, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val topArrow = Path().apply {
            moveTo(w * 0.68f, h * 0.20f)
            lineTo(w * 0.82f, h * 0.32f)
            lineTo(w * 0.68f, h * 0.44f)
        }
        drawPath(topArrow, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val bot = Path().apply {
            moveTo(w * 0.82f, h * 0.56f)
            lineTo(w * 0.82f, h * 0.68f)
            lineTo(w * 0.20f, h * 0.68f)
        }
        drawPath(bot, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val botArrow = Path().apply {
            moveTo(w * 0.32f, h * 0.56f)
            lineTo(w * 0.18f, h * 0.68f)
            lineTo(w * 0.32f, h * 0.80f)
        }
        drawPath(botArrow, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))

        if (one) {
            drawCircle(color, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.50f))
        }
    }
}

@Composable
private fun FullscreenIcon(color: Color, exit: Boolean, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 2.0.dp.toPx()
        if (!exit) {
            drawPath(Path().apply { moveTo(w * 0.16f, h * 0.38f); lineTo(w * 0.16f, h * 0.16f); lineTo(w * 0.38f, h * 0.16f) }, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(Path().apply { moveTo(w * 0.62f, h * 0.16f); lineTo(w * 0.84f, h * 0.16f); lineTo(w * 0.84f, h * 0.38f) }, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(Path().apply { moveTo(w * 0.84f, h * 0.62f); lineTo(w * 0.84f, h * 0.84f); lineTo(w * 0.62f, h * 0.84f) }, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(Path().apply { moveTo(w * 0.38f, h * 0.84f); lineTo(w * 0.16f, h * 0.84f); lineTo(w * 0.16f, h * 0.62f) }, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        } else {
            drawPath(Path().apply { moveTo(w * 0.38f, h * 0.16f); lineTo(w * 0.38f, h * 0.38f); lineTo(w * 0.16f, h * 0.38f) }, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(Path().apply { moveTo(w * 0.62f, h * 0.16f); lineTo(w * 0.62f, h * 0.38f); lineTo(w * 0.84f, h * 0.38f) }, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(Path().apply { moveTo(w * 0.84f, h * 0.62f); lineTo(w * 0.62f, h * 0.62f); lineTo(w * 0.62f, h * 0.84f) }, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(Path().apply { moveTo(w * 0.16f, h * 0.62f); lineTo(w * 0.38f, h * 0.62f); lineTo(w * 0.38f, h * 0.84f) }, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun MusicNoteIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 1.9.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.36f, h * 0.75f)
            lineTo(w * 0.36f, h * 0.22f)
            lineTo(w * 0.82f, h * 0.14f)
            lineTo(w * 0.82f, h * 0.66f)
        }
        drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.26f, h * 0.76f))
        drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.72f, h * 0.68f))
    }
}

@Composable
private fun VideoIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 1.9.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.10f, h * 0.22f),
            size = Size(w * 0.58f, h * 0.56f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(sw)
        )
        val lens = Path().apply {
            moveTo(w * 0.68f, h * 0.42f)
            lineTo(w * 0.90f, h * 0.28f)
            lineTo(w * 0.90f, h * 0.72f)
            lineTo(w * 0.68f, h * 0.58f)
            close()
        }
        drawPath(lens, color, style = Stroke(sw, join = StrokeJoin.Round, cap = StrokeCap.Round))
    }
}

@Composable
private fun HomeIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 1.9.dp.toPx()
        val roof = Path().apply {
            moveTo(w * 0.14f, h * 0.46f)
            lineTo(w * 0.50f, h * 0.16f)
            lineTo(w * 0.86f, h * 0.46f)
        }
        drawPath(roof, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val body = Path().apply {
            moveTo(w * 0.24f, h * 0.42f)
            lineTo(w * 0.24f, h * 0.84f)
            lineTo(w * 0.76f, h * 0.84f)
            lineTo(w * 0.76f, h * 0.42f)
        }
        drawPath(body, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun SettingsIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val sw = 1.9.dp.toPx()
        drawCircle(color, radius = w * 0.16f, center = center, style = Stroke(sw))
        drawCircle(color, radius = w * 0.34f, center = center, style = Stroke(sw))
        for (a in 0 until 360 step 60) {
            rotate(a.toFloat(), center) {
                drawLine(color, Offset(w * 0.5f, w * 0.08f), Offset(w * 0.5f, w * 0.18f), sw, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun TrashIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 1.8.dp.toPx()
        drawLine(color, Offset(w * 0.16f, h * 0.26f), Offset(w * 0.84f, h * 0.26f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.36f, h * 0.14f), Offset(w * 0.64f, h * 0.14f), sw, StrokeCap.Round)
        val bin = Path().apply {
            moveTo(w * 0.26f, h * 0.26f)
            lineTo(w * 0.31f, h * 0.86f)
            lineTo(w * 0.69f, h * 0.86f)
            lineTo(w * 0.74f, h * 0.26f)
        }
        drawPath(bin, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun HeadphonesIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 2.0.dp.toPx()
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.14f, h * 0.16f),
            size = Size(w * 0.72f, h * 0.72f),
            style = Stroke(sw, cap = StrokeCap.Round)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.50f),
            size = Size(w * 0.18f, h * 0.34f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(sw)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.70f, h * 0.50f),
            size = Size(w * 0.18f, h * 0.34f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(sw)
        )
    }
}

@Composable
private fun MiniPlayerIcon(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = 1.9.dp.toPx()
        // Outer frame
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.10f, h * 0.14f),
            size = Size(w * 0.78f, h * 0.68f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
            style = Stroke(sw)
        )
        // Small inset mini-player box in bottom-right
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.50f, h * 0.50f),
            size = Size(w * 0.38f, h * 0.32f),
            cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
        )
        // Diagonal minimize arrow pointing down-right
        drawLine(color, Offset(w * 0.24f, h * 0.28f), Offset(w * 0.44f, h * 0.48f), sw, StrokeCap.Round)
        drawPath(
            Path().apply {
                moveTo(w * 0.32f, h * 0.48f)
                lineTo(w * 0.45f, h * 0.48f)
                lineTo(w * 0.45f, h * 0.35f)
            },
            color,
            style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
