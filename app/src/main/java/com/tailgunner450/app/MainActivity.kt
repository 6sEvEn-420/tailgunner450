package com.tailgunner450.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.BatteryManager
import android.view.HapticFeedbackConstants
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.tailgunner450.app.ui.AccentRule
import com.tailgunner450.app.ui.AppGlyph
import com.tailgunner450.app.ui.Bad
import com.tailgunner450.app.ui.BatteryThermalMeter
import com.tailgunner450.app.ui.BrandMark
import com.tailgunner450.app.ui.Bullet
import com.tailgunner450.app.ui.CardBox
import com.tailgunner450.app.ui.Chip
import com.tailgunner450.app.ui.ChromeAutoHide
import com.tailgunner450.app.ui.DashedArchPlus
import com.tailgunner450.app.ui.DividerLine
import com.tailgunner450.app.ui.Dot
import com.tailgunner450.app.ui.GaugeScale
import com.tailgunner450.app.ui.GdMotion
import com.tailgunner450.app.ui.GhostButton
import com.tailgunner450.app.ui.Good
import com.tailgunner450.app.ui.TailGunnerTheme
import com.tailgunner450.app.ui.InfoDot
import com.tailgunner450.app.ui.InkText
import com.tailgunner450.app.ui.InfoRow
import com.tailgunner450.app.ui.KeyValueRow
import com.tailgunner450.app.ui.Label
import com.tailgunner450.app.ui.LocalReduceMotion
import com.tailgunner450.app.ui.metricArcDiameter
import com.tailgunner450.app.ui.rememberSystemReduceMotion
import com.tailgunner450.app.ui.MetricArc
import com.tailgunner450.app.ui.Muted
import com.tailgunner450.app.ui.Pill
import com.tailgunner450.app.ui.PlayPauseGlyph
import com.tailgunner450.app.ui.PrimaryButton
import com.tailgunner450.app.ui.SectionHead
import com.tailgunner450.app.ui.SettingField
import com.tailgunner450.app.ui.ReadinessMeter
import com.tailgunner450.app.ui.SquareIconButton
import com.tailgunner450.app.ui.Sky
import com.tailgunner450.app.ui.StatTile
import com.tailgunner450.app.ui.StatusPill
import com.tailgunner450.app.ui.Surface1
import com.tailgunner450.app.ui.Surface2
import com.tailgunner450.app.ui.TabGlyph
import com.tailgunner450.app.ui.ThemedBackdrop
import com.tailgunner450.app.ui.ThinBarStat
import com.tailgunner450.app.ui.ToggleRow
import com.tailgunner450.app.ui.UiPalette
import com.tailgunner450.app.ui.drawMotifMark
import com.tailgunner450.app.ui.drawStudioCardPreview
import com.tailgunner450.app.ui.drawThemeCardScene
import com.tailgunner450.app.ui.entranceReveal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            AppRoot()
        }
    }
}

internal enum class Tab(val label: String) { RIDE("Ride"), DASH("Dash"), MEDIA("Media"), SETUP("Setup") }

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var dashVisited by rememberSaveable { mutableStateOf(false) }
    val pagerState = rememberPagerState(initialPage = tab, pageCount = { Tab.entries.size })
    val reduceMotion = rememberSystemReduceMotion()
    var navTarget by remember { mutableStateOf<Int?>(null) }
    fun goToTab(index: Int) {
        val target = index.coerceIn(0, Tab.entries.lastIndex)
        if (target == pagerState.settledPage) return
        navTarget = target
        scope.launch {
            if (reduceMotion) pagerState.scrollToPage(target) else pagerState.animateScrollToPage(target)
            if (navTarget == target) navTarget = null
        }
    }
    LaunchedEffect(pagerState, view) {
        var firstSeen = true
        snapshotFlow { pagerState.settledPage }.collect { settled ->
            val fromNav = navTarget == settled
            if (fromNav) navTarget = null
            if (tab != settled) tab = settled
            // A swipe that settles on a new page gets a light tick; tab taps already ticked.
            if (!firstSeen && !fromNav) view.gdHaptic(HapticFeedbackConstants.CLOCK_TICK)
            firstSeen = false
        }
    }
    LaunchedEffect(tab) {
        if (Tab.entries[tab] == Tab.DASH) dashVisited = true
    }
    var tick by remember { mutableIntStateOf(0) }
    var wallpaperTick by remember { mutableIntStateOf(0) }
    var toast by remember { mutableStateOf<String?>(null) }
    var showQuickAppPicker by rememberSaveable { mutableStateOf(false) }

    val settings by AppSettings.flow.collectAsStateWithLifecycle()
    val ride by RideSession.state.collectAsStateWithLifecycle()
    val shizukuStep by ShizukuBridge.step.collectAsStateWithLifecycle()
    val shizukuDenied by ShizukuBridge.denied.collectAsStateWithLifecycle()
    val media by CompanionBus.media.collectAsStateWithLifecycle()
    val albumArtState by CompanionBus.albumArt.collectAsStateWithLifecycle()
    val call by CompanionBus.call.collectAsStateWithLifecycle()
    val nav by CompanionBus.nav.collectAsStateWithLifecycle()
    val simStats by FakeDash.stats.collectAsStateWithLifecycle()

    val mediaCenter = remember { MediaCenter(context) }
    DisposableEffect(mediaCenter) { onDispose { mediaCenter.close() } }
    val lifecycleOwner = LocalLifecycleOwner.current
    // Poll the phone's media session only while this screen is actually visible. During a ride
    // the service already owns a MediaCenter and publishes through CompanionBus.media, so the UI
    // does not run a second poller alongside it.
    LaunchedEffect(lifecycleOwner, mediaCenter) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                if (!RideSession.state.value.running) mediaCenter.refresh()
                delay(2000)
            }
        }
    }
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(4200)
            toast = null
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    RideSession.uiVisible.set(true)
                    tick++
                    ShizukuBridge.refresh()
                    AppSettings.refresh()
                }
                Lifecycle.Event.ON_PAUSE -> RideSession.uiVisible.set(false)
                // Drop the ten decoded card previews (~7.7 MiB) while the app is not visible (for
                // example while Maps or the dash is in front); they reload lazily on return.
                Lifecycle.Event.ON_STOP -> {
                    ThemeStudioCardArt.release()
                    // Free the two album stage bitmaps while the UI is hidden unless a ride is
                    // running; they reload lazily through the existing media poll on return.
                    if (!RideSession.state.value.running) AlbumArtStore.dropStages()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            RideSession.uiVisible.set(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        tick++
    }
    val wallpaperPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(WallpaperPlayback.MAX_ITEMS)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val wasEmpty = !AppSettings.current.hasWallpaper
            val result = withContext(Dispatchers.IO) { WallpaperStore.importPhotos(context, uris) }
            if (result.isSuccess) {
                if (wasEmpty) AppSettings.setWallpaperTransform(0.5f, 0.5f, 1f) else AppSettings.refresh()
                wallpaperTick++
                tick++
                val added = result.getOrDefault(0)
                toast = when {
                    added < uris.size -> "Added $added of ${uris.size} photos (${WallpaperPlayback.MAX_ITEMS} max)"
                    added == 1 -> "Photo added to the dash wallpaper library"
                    else -> "Added $added photos to the dash wallpaper library"
                }
            } else {
                AppSettings.refresh()
                toast = "Couldn't import those photos: ${result.exceptionOrNull()?.message ?: "unknown error"}"
            }
        }
    }
    val wallpaperVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val wasEmpty = !AppSettings.current.hasWallpaper
            val result = withContext(Dispatchers.IO) { WallpaperStore.importVideo(context, uri) }
            if (result.isSuccess) {
                if (wasEmpty) AppSettings.setWallpaperTransform(0.5f, 0.5f, 1f) else AppSettings.refresh()
                wallpaperTick++
                tick++
                toast = "Video added to the dash wallpaper library"
            } else {
                AppSettings.refresh()
                toast = "Couldn't add that video: ${result.exceptionOrNull()?.message ?: "unknown error"}"
            }
        }
    }

    val notifAccess = remember(tick) { hasNotificationAccess(context) }
    val fineLocation = remember(tick) { granted(context, Manifest.permission.ACCESS_FINE_LOCATION) }
    val postNotifications = remember(tick) { granted(context, Manifest.permission.POST_NOTIFICATIONS) }
    val phoneState = remember(tick) { granted(context, Manifest.permission.READ_PHONE_STATE) }
    val answerCalls = remember(tick) { granted(context, Manifest.permission.ANSWER_PHONE_CALLS) }
    val batteryExempt = remember(tick) {
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true
    }
    val mapsLayersAccess = remember(tick) { MapsLayersAccessibilityService.isEnabled(context) }
    val shizukuReady = shizukuStep == ShizukuStep.READY

    val theme = remember(settings.themeId) { DashThemes.byId(settings.themeId) }
    // Only ever show art that belongs to the current track (a new track shows its placeholder
    // immediately, never the previous cover while its own art is still loading).
    val visibleArt = if (AlbumArtPolicy.matches(albumArtState.trackKey, albumArtState.bitmap != null, media)) {
        albumArtState.bitmap
    } else {
        null
    }
    // The Media tab's full-bleed header uses the HD stage (never the 128 px dash tile).
    val visibleStage = if (AlbumArtPolicy.matches(albumArtState.trackKey, albumArtState.stage != null, media)) {
        albumArtState.stage
    } else {
        null
    }
    val idleRenderer = remember { DashRenderer() }
    // One serial worker for the idle preview so a cancelled render can never overlap the next one.
    val idleDispatcher = remember { Dispatchers.Default.limitedParallelism(1) }
    // Load the local wallpaper library whenever it changes; all decoding stays off the UI thread.
    val wallpaperLibrary by produceState<List<WallpaperItem>>(
        initialValue = emptyList(),
        settings.hasWallpaper,
        wallpaperTick
    ) {
        value = withContext(Dispatchers.IO) {
            if (AppSettings.current.hasWallpaper) {
                runCatching { WallpaperStore.library(context.applicationContext) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
        }
    }
    // Decode the first wallpaper's still only when the library content changes, not on every
    // focus/zoom slider tick. This still backs the static preview and a video's poster fallback.
    val wallpaper by produceState<Bitmap?>(
        initialValue = null,
        settings.hasWallpaper,
        wallpaperLibrary.firstOrNull()?.id,
        wallpaperTick
    ) {
        val first = wallpaperLibrary.firstOrNull()
        value = withContext(Dispatchers.IO) {
            if (first == null) null else runCatching { WallpaperStore.loadStill(context.applicationContext, first) }.getOrNull()
        }
    }
    var minuteTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(lifecycleOwner, ride.running) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(60_000L - (System.currentTimeMillis() % 60_000L) + 50L)
                minuteTick++
            }
        }
    }
    // One 1 Hz tick only while album art is actually driving the dash preview and a track is
    // playing, so the progress hairline advances without waking anything in the other states.
    var playTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(lifecycleOwner, settings.albumArtOnDash, media.available, media.playing, ride.running) {
        if (settings.albumArtOnDash && media.available && media.playing && !ride.running) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(1000L)
                    playTick++
                }
            }
        }
    }
    val idlePreview by produceState<Bitmap?>(
        initialValue = null,
        theme.id, settings.dashMode, settings.liveDashWallpaper, settings.clock24h, settings.showDate, wallpaper, wallpaperLibrary,
        settings.wallpaperFocusX, settings.wallpaperFocusY, settings.wallpaperZoom,
        media, visibleArt, call, settings.simulator, ride.running, minuteTick,
        settings.albumArtOnDash, albumArtState, playTick
    ) {
        // While riding, the service publishes its own preview; don't render a second canvas.
        if (RideSession.state.value.running) return@produceState
        val snapshot = AppSettings.current
        val frame = withContext(idleDispatcher) {
            ensureActive()
            renderIdleFrame(
                idleRenderer, context.applicationContext, theme, snapshot, wallpaper, wallpaperLibrary,
                media, visibleArt, call, albumArtState
            )
        }
        ensureActive()
        value = frame
    }
    // While a ride is running the visor shows only the service's actual published frame, never a
    // stale idle render; if the first service frame has not arrived yet the glass stays neutral.
    val preview = if (ride.running) ride.preview else idlePreview
    // Full mode with motion on layers the live backdrop (theme film, or the rider's own video /
    // photo slideshow) under the overlay-only preview bitmap.
    val previewLive = if (ride.running) {
        ride.previewLiveBackdrop
    } else {
        val idleNp = NowPlayingState.snapshot(
            media, albumArtState, settings.albumArtOnDash, System.currentTimeMillis()
        ).active
        val customLive = WallpaperPlayback.livePreview(
            wallpaperLibrary, settings.liveDashWallpaper, settings.dashMode, idleNp, navigating = false
        )
        val themeLive = liveThemeBackdrop(theme, settings, wallpaper, idleNp) &&
            (LiquidChromeArt.isTheme(theme.id) || theme.id == "bluehour" ||
                ThemeStudioArt.peek(theme.id) != null)
        customLive || themeLive
    }

    // Does the one thing the Shizuku setup card asks for at the current step.
    fun runShizukuAction() {
        when (ShizukuBridge.guide(shizukuStep, shizukuDenied).action) {
            ShizukuAction.GET_SHIZUKU, ShizukuAction.OPEN_SHIZUKU -> openShizuku(context)
            ShizukuAction.ALLOW -> ShizukuBridge.requestPermission()
            ShizukuAction.NONE -> Unit
        }
    }

    fun startRide() {
        if (!settings.simulator) {
            if (!shizukuReady) {
                // Start ride always moves setup one step forward instead of dead-ending on a toast.
                runShizukuAction()
                toast = when (shizukuStep) {
                    ShizukuStep.NOT_INSTALLED -> "Install Shizuku first, then come back and start the ride"
                    ShizukuStep.STOPPED -> "Start Shizuku, then come back and start the ride"
                    else -> "Allow TailGunner when Shizuku asks"
                }
                return
            }
            if (!notifAccess) {
                goToTab(Tab.SETUP.ordinal)
                toast = "Allow notification access so Maps turns can reach the dash"
                return
            }
        }
        RideService.start(context, settings.simulator)
    }

    fun stopRide() = RideService.stop(context)

    /**
     * Opens the quick-launch app from the phone UI. While a ride is running its Shizuku helper
     * opens it; otherwise a one-shot Shizuku helper does, falling back to a plain startActivity
     * only when Shizuku isn't ready. Both avoid the system Personal/Work chooser that a direct
     * startActivity shows when the app also exists in Dual Apps / a work profile.
     */
    fun openQuickApp() {
        val pkg = AppSettings.current.quickLaunchPackage
        if (RideSession.state.value.running) {
            RideService.launchQuickApp(context)
            return
        }
        val component = QuickLaunchApps.componentFor(context, pkg)
        val viaHelper = component != null && ShizukuBridge.launchComponent(context, component) { ok ->
            if (!ok) QuickLaunchApps.open(context, pkg)
        }
        if (!viaHelper) QuickLaunchApps.open(context, pkg)
    }

    fun openMusicApp() {
        val settingsNow = AppSettings.current
        if (QuickLaunchApps.resolve(context, settingsNow.quickLaunchPackage, settingsNow.quickLaunchLabel) != null) {
            openQuickApp()
            return
        }
        val intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isFailure) {
            toast = "Open your music app and start a track"
        }
    }

    TailGunnerTheme(theme) {
        Box(Modifier.fillMaxSize()) {
            ThemedBackdrop(theme, Modifier.fillMaxSize())
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .imePadding()
            ) {
                val wideLayout = maxWidth >= 600.dp
                val compactWidth = maxWidth < 360.dp
                val pagerFling = if (reduceMotion) {
                    PagerDefaults.flingBehavior(state = pagerState, snapAnimationSpec = tween(0))
                } else {
                    PagerDefaults.flingBehavior(state = pagerState)
                }
                val currentTab = Tab.entries[tab]
                var barHidden by remember { mutableStateOf(false) }
                Column(Modifier.fillMaxSize()) {
                    AppHeader(
                        running = ride.running,
                        projectionActive = ride.projectionActive,
                        simulator = settings.simulator,
                        shizukuReady = shizukuReady,
                        compact = wideLayout
                    )
                    val rideScroll = rememberScrollState()
                    val dashListState = rememberLazyListState()
                    val mediaScroll = rememberScrollState()
                    val setupScroll = rememberScrollState()
                    val scrollState: ScrollState = when (currentTab) {
                        Tab.RIDE -> rideScroll
                        Tab.DASH -> rideScroll
                        Tab.MEDIA -> mediaScroll
                        Tab.SETUP -> setupScroll
                    }
                    val hideThreshold = with(LocalDensity.current) { 18.dp.toPx() }
                    val chromeHide = remember(hideThreshold) { ChromeAutoHide(hideThreshold) }
                    LaunchedEffect(currentTab, scrollState, dashListState, wideLayout) {
                        if (wideLayout) {
                            if (barHidden) barHidden = false
                            return@LaunchedEffect
                        }
                        val onDash = currentTab == Tab.DASH
                        if (onDash) {
                            chromeHide.reset(
                                (dashListState.firstVisibleItemIndex * 100_000f + dashListState.firstVisibleItemScrollOffset)
                            )
                        } else {
                            chromeHide.reset(scrollState.value.toFloat())
                        }
                        if (barHidden) barHidden = false
                        if (onDash) {
                            snapshotFlow {
                                val base = dashListState.firstVisibleItemIndex * 100_000f +
                                    dashListState.firstVisibleItemScrollOffset
                                val max = if (dashListState.canScrollForward) base + 100_000f else base
                                base to max
                            }.collect { (value, max) ->
                                val hidden = chromeHide.onScroll(value, max)
                                if (hidden != barHidden) barHidden = hidden
                            }
                        } else {
                            snapshotFlow { scrollState.value to scrollState.maxValue }.collect { (value, max) ->
                                val hidden = chromeHide.onScroll(value.toFloat(), max.toFloat())
                                if (hidden != barHidden) barHidden = hidden
                            }
                        }
                    }
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        if (wideLayout) {
                            SideTabs(
                                selected = currentTab,
                                onSelect = { goToTab(it.ordinal) },
                                modifier = Modifier
                                    .width(84.dp)
                                    .fillMaxHeight()
                                    .padding(start = 12.dp, top = 4.dp, bottom = 12.dp)
                            )
                        }
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                flingBehavior = pagerFling,
                                modifier = Modifier.fillMaxSize()
                            ) { pageIndex ->
                                val pageTab = Tab.entries[pageIndex]
                                // Each tab owns its scroll state inside the pager, so neighbouring pages
                                // keep their offsets while the swipe tracks the finger 1:1.
                                val tabScroll: ScrollState = when (pageTab) {
                                    Tab.RIDE -> rideScroll
                                    Tab.DASH -> rideScroll
                                    Tab.MEDIA -> mediaScroll
                                    Tab.SETUP -> setupScroll
                                }
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .semantics { paneTitle = "${pageTab.label} tab" },
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    when (pageTab) {
                                        Tab.RIDE -> {
                                            val rideContent: @Composable (Modifier, Boolean) -> Unit = { rideModifier, wideMode ->
                                                RideTab(
                                                    settings = settings,
                                                    theme = theme,
                                                    ride = ride,
                                                    nav = nav,
                                                    media = media,
                                                    call = call,
                                                    preview = preview,
                                                    previewLive = previewLive,
                                                    wallpaperItems = wallpaperLibrary,
                                                    simStats = simStats,
                                                    shizukuStep = shizukuStep,
                                                    shizukuDenied = shizukuDenied,
                                                    notifAccess = notifAccess,
                                                    batteryExempt = batteryExempt,
                                                    onShizukuAction = { runShizukuAction() },
                                                    onOpenShizuku = { openShizuku(context) },
                                                    onStart = ::startRide,
                                                    onStop = ::stopRide,
                                                    onSimulator = { AppSettings.setSimulator(it) },
                                                    onSetup = { goToTab(Tab.SETUP.ordinal) },
                                                    onSimButton = { FakeDash.sendButton(it) },
                                                    onSimTheme = { dark -> FakeDash.sendTheme(dark) },
                                                    onRing = {
                                                        TestCalls.ringing(context)
                                                        toast = "Simulated incoming call from ${TestCalls.DEFAULT_CALLER}"
                                                    },
                                                    onTestEnd = { TestCalls.clear(context) },
                                                    onPlayPause = { mediaCenter.playPause() },
                                                    onNext = { mediaCenter.next() },
                                                    onPrev = { mediaCenter.previous() },
                                                    onProjectMaps = { RideService.projectMaps(context) },
                                                    onReturnMaps = { RideService.returnMaps(context) },
                                                    onTestLock = { RideService.testRideLock(context) },
                                                    modifier = rideModifier,
                                                    wide = wideMode
                                                )
                                            }
                                            if (wideLayout) {
                                                Column(
                                                    Modifier
                                                        .fillMaxHeight()
                                                        .widthIn(max = 840.dp)
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 18.dp)
                                                ) {
                                                    if (toast != null && pageTab == currentTab) {
                                                        ToastCard(toast!!) { toast = null }
                                                        Spacer(Modifier.height(10.dp))
                                                    }
                                                    Box(Modifier.weight(1f).fillMaxWidth()) {
                                                        rideContent(Modifier.fillMaxSize(), true)
                                                    }
                                                }
                                            } else {
                                                Column(
                                                    Modifier
                                                        .fillMaxSize()
                                                        .verticalScroll(tabScroll)
                                                        .padding(horizontal = 18.dp)
                                                ) {
                                                    if (toast != null && pageTab == currentTab) {
                                                        ToastCard(toast!!) { toast = null }
                                                        Spacer(Modifier.height(12.dp))
                                                    }
                                                    rideContent(Modifier.fillMaxWidth(), false)
                                                    Spacer(Modifier.height(108.dp))
                                                }
                                            }
                                        }
                                        Tab.DASH -> {
                                            val shownToast = toast
                                            val dashHeader: (@Composable () -> Unit)? =
                                                if (shownToast != null && pageTab == currentTab) {
                                                    { ToastCard(shownToast) { toast = null } }
                                                } else {
                                                    null
                                                }
                                            DashTab(
                                                settings = settings,
                                                theme = theme,
                                                preview = preview,
                                                previewLive = previewLive,
                                                animateEntrance = !dashVisited,
                                                columns = when {
                                                    wideLayout -> 3
                                                    compactWidth -> 1
                                                    else -> 2
                                                },
                                                listState = dashListState,
                                                header = dashHeader,
                                                bottomPadding = if (wideLayout) 24.dp else 108.dp,
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .then(
                                                        if (wideLayout) {
                                                            Modifier.widthIn(max = 900.dp).fillMaxWidth()
                                                        } else {
                                                            Modifier.fillMaxSize()
                                                        }
                                                    )
                                                    .padding(horizontal = 18.dp),
                                                wallpaperItems = wallpaperLibrary,
                                                onPickWallpaper = {
                                                    if (wallpaperLibrary.size >= WallpaperPlayback.MAX_ITEMS) {
                                                        toast = "Wallpaper library is full (${WallpaperPlayback.MAX_ITEMS} items). Remove one first."
                                                    } else {
                                                        wallpaperPhotoPicker.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                        )
                                                    }
                                                },
                                                onPickVideo = {
                                                    if (wallpaperLibrary.size >= WallpaperPlayback.MAX_ITEMS) {
                                                        toast = "Wallpaper library is full (${WallpaperPlayback.MAX_ITEMS} items). Remove one first."
                                                    } else {
                                                        wallpaperVideoPicker.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                                        )
                                                    }
                                                },
                                                onRemoveWallpaper = { id ->
                                                    scope.launch {
                                                        val removed = withContext(Dispatchers.IO) {
                                                            runCatching { WallpaperStore.remove(context.applicationContext, id) }.getOrDefault(false)
                                                        }
                                                        AppSettings.refresh()
                                                        wallpaperTick++
                                                        tick++
                                                        if (removed) toast = "Wallpaper removed"
                                                    }
                                                },
                                                onClearWallpaper = {
                                                    scope.launch {
                                                        withContext(Dispatchers.IO) { WallpaperStore.clear(context.applicationContext) }
                                                        AppSettings.refresh()
                                                        wallpaperTick++
                                                        tick++
                                                        toast = "Wallpapers removed"
                                                    }
                                                }
                                            )
                                        }
                                        Tab.MEDIA -> {
                                            val mediaContent: @Composable (Modifier, Boolean) -> Unit = { mediaModifier, wideMode ->
                                                MediaTab(
                                                    media = media,
                                                    albumArt = visibleStage,
                                                    theme = theme,
                                                    call = call,
                                                    notifAccess = notifAccess,
                                                    phoneState = phoneState,
                                                    answerCalls = answerCalls,
                                                    albumArtOnDash = settings.albumArtOnDash,
                                                    onAlbumArtOnDash = { on ->
                                                        AppSettings.setAlbumArtOnDash(on)
                                                        mediaCenter.refresh()
                                                    },
                                                    onPlayPause = { mediaCenter.playPause() },
                                                    onNext = { mediaCenter.next() },
                                                    onPrev = { mediaCenter.previous() },
                                                    onOpenMusic = ::openMusicApp,
                                                    onOpenNotificationAccess = { openNotificationAccess(context) },
                                                    onRequestPhoneState = { permissionLauncher.launch(arrayOf(Manifest.permission.READ_PHONE_STATE)) },
                                                    onRequestAnswerCalls = { permissionLauncher.launch(arrayOf(Manifest.permission.ANSWER_PHONE_CALLS)) },
                                                    onRing = {
                                                        TestCalls.ringing(context)
                                                        toast = "Simulated incoming call"
                                                    },
                                                    onAnswer = {
                                                        TestCalls.ongoing(context)
                                                        toast = "Simulated call answered"
                                                    },
                                                    onTestEnd = { TestCalls.clear(context) },
                                                    onAnswerReal = { RideService.sendAnswer(context) },
                                                    onEndReal = { RideService.sendEndCall(context) },
                                                    quickLaunchEnabled = settings.quickLaunchEnabled,
                                                    quickLaunchPackage = settings.quickLaunchPackage,
                                                    quickLaunchLabel = settings.quickLaunchLabel,
                                                    onQuickLaunchEnabled = { AppSettings.setQuickLaunchEnabled(it) },
                                                    onQuickLaunchApp = { pkg, label -> AppSettings.setQuickLaunchApp(pkg, label) },
                                                    onOpenQuickLaunchPicker = { showQuickAppPicker = true },
                                                    onOpenQuickLaunch = { openQuickApp() },
                                                    modifier = mediaModifier,
                                                    wide = wideMode
                                                )
                                            }
                                            if (wideLayout) {
                                                Column(
                                                    Modifier
                                                        .fillMaxHeight()
                                                        .widthIn(max = 960.dp)
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 18.dp)
                                                ) {
                                                    if (toast != null && pageTab == currentTab) {
                                                        ToastCard(toast!!) { toast = null }
                                                        Spacer(Modifier.height(10.dp))
                                                    }
                                                    Box(Modifier.weight(1f).fillMaxWidth()) {
                                                        mediaContent(Modifier.fillMaxSize(), true)
                                                    }
                                                }
                                            } else {
                                                Column(
                                                    Modifier
                                                        .fillMaxSize()
                                                        .verticalScroll(tabScroll)
                                                        .padding(horizontal = 18.dp)
                                                ) {
                                                    if (toast != null && pageTab == currentTab) {
                                                        ToastCard(toast!!) { toast = null }
                                                        Spacer(Modifier.height(12.dp))
                                                    }
                                                    mediaContent(Modifier.fillMaxWidth(), false)
                                                    Spacer(Modifier.height(108.dp))
                                                }
                                            }
                                        }
                                        Tab.SETUP -> {
                                            val setupContent: @Composable (Modifier, Boolean) -> Unit = { setupModifier, wideMode ->
                                                SetupTab(
                                                    settings = settings,
                                                    shizukuStep = shizukuStep,
                                                    shizukuDenied = shizukuDenied,
                                                    notifAccess = notifAccess,
                                                    fineLocation = fineLocation,
                                                    postNotifications = postNotifications,
                                                    phoneState = phoneState,
                                                    answerCalls = answerCalls,
                                                    batteryExempt = batteryExempt,
                                                    mapsLayersAccess = mapsLayersAccess,
                                                    onShizukuAction = { runShizukuAction() },
                                                    onOpenShizuku = { openShizuku(context) },
                                                    onRefreshShizuku = {
                                                        ShizukuBridge.refresh()
                                                        tick++
                                                    },
                                                    onOpenNotificationAccess = { openNotificationAccess(context) },
                                                    onOpenAccessibility = { openAccessibilitySettings(context) },
                                                    onRequestLocation = {
                                                        permissionLauncher.launch(
                                                            arrayOf(
                                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                                                Manifest.permission.NEARBY_WIFI_DEVICES
                                                            )
                                                        )
                                                    },
                                                    onRequestNotifications = {
                                                        permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                                    },
                                                    onRequestPhoneState = { permissionLauncher.launch(arrayOf(Manifest.permission.READ_PHONE_STATE)) },
                                                    onRequestAnswerCalls = { permissionLauncher.launch(arrayOf(Manifest.permission.ANSWER_PHONE_CALLS)) },
                                                    onBattery = { requestBatteryExemption(context) },
                                                    onForgetDash = {
                                                        AppSettings.forgetDash()
                                                        toast = "Forget the dash Wi-Fi to pair the next ride from scratch"
                                                    },
                                                    modifier = setupModifier,
                                                    wide = wideMode
                                                )
                                            }
                                            if (wideLayout) {
                                                Column(
                                                    Modifier
                                                        .fillMaxHeight()
                                                        .widthIn(max = 960.dp)
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 18.dp)
                                                ) {
                                                    if (toast != null && pageTab == currentTab) {
                                                        ToastCard(toast!!) { toast = null }
                                                        Spacer(Modifier.height(10.dp))
                                                    }
                                                    Box(Modifier.weight(1f).fillMaxWidth()) {
                                                        setupContent(Modifier.fillMaxSize(), true)
                                                    }
                                                }
                                            } else {
                                                Column(
                                                    Modifier
                                                        .fillMaxSize()
                                                        .verticalScroll(tabScroll)
                                                        .padding(horizontal = 18.dp)
                                                ) {
                                                    if (toast != null && pageTab == currentTab) {
                                                        ToastCard(toast!!) { toast = null }
                                                        Spacer(Modifier.height(12.dp))
                                                    }
                                                    setupContent(Modifier.fillMaxWidth(), false)
                                                    Spacer(Modifier.height(108.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val reduceChrome = LocalReduceMotion.current
                if (!wideLayout) {
                    AnimatedVisibility(
                        visible = !barHidden,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        enter = slideInVertically(tween(if (reduceChrome) 0 else GdMotion.STATE_MS)) { it / 2 } +
                            fadeIn(tween(if (reduceChrome) 0 else GdMotion.STATE_MS)),
                        exit = slideOutVertically(tween(if (reduceChrome) 0 else GdMotion.STATE_MS)) { it / 2 } +
                            fadeOut(tween(if (reduceChrome) 0 else GdMotion.STATE_MS))
                    ) {
                        BottomTabs(
                            selected = currentTab,
                            onSelect = { goToTab(it.ordinal) },
                            modifier = Modifier
                                .padding(horizontal = 18.dp)
                                .padding(top = 6.dp, bottom = 10.dp),
                            pagerState = pagerState
                        )
                    }
                }
            }
            if (showQuickAppPicker) {
                QuickLaunchAppPickerSheet(
                    currentPackage = settings.quickLaunchPackage,
                    onPick = { pkg, label ->
                        AppSettings.setQuickLaunchApp(pkg, label)
                        showQuickAppPicker = false
                    },
                    onDismiss = { showQuickAppPicker = false }
                )
            }
        }
    }
}

// ================================================================== header + tabs

@Composable
internal fun AppHeader(
    running: Boolean,
    projectionActive: Boolean,
    simulator: Boolean,
    shizukuReady: Boolean,
    compact: Boolean = false
) {
    val stacked = !compact && LocalDensity.current.fontScale > 1.4f
    val headlineStyle = if (compact || stacked) {
        MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
    } else {
        MaterialTheme.typography.headlineMedium
    }
    val headline: @Composable (Modifier) -> Unit = { m ->
        Text(
            "TailGunner",
            style = headlineStyle,
            color = InkText,
            maxLines = if (stacked) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            modifier = m
        )
    }
    val status: @Composable () -> Unit = {
        val (label, color) = when {
            // "On dash" only while video is really projecting, not after the rider exits nav on the dash.
            running && projectionActive -> "On dash" to Good
            running -> "Linking" to MaterialTheme.colorScheme.primary
            // Short status words keep the headline whole even on 360 dp / large font scales.
            simulator -> "Sim" to Sky
            shizukuReady -> "Ready" to Good
            else -> "Setup" to Muted
        }
        val reduceStatus = LocalReduceMotion.current
        val statusColor by animateColorAsState(
            targetValue = color,
            animationSpec = tween(if (reduceStatus) 0 else 220),
            label = "statusColor"
        )
        Row(
            Modifier
                .clip(CircleShape)
                .background(statusColor.copy(alpha = 0.13f))
                .border(1.dp, statusColor.copy(alpha = 0.30f), CircleShape)
                .padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Dot(statusColor, 6)
            Spacer(Modifier.width(7.dp))
            AnimatedContent(
                targetState = label,
                transitionSpec = {
                    fadeIn(tween(if (reduceStatus) 0 else GdMotion.STATE_MS)) togetherWith
                        fadeOut(tween(if (reduceStatus) 0 else 120))
                },
                label = "statusLabel"
            ) { shown ->
                Text(shown.uppercase(), style = MaterialTheme.typography.labelSmall, color = statusColor, maxLines = 1)
            }
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .padding(top = if (compact) 6.dp else 12.dp, bottom = if (compact) 6.dp else 12.dp)
    ) {
        if (stacked) {
            // 200%+ font at narrow widths: brand + status share one row, title gets its own full-width row.
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(tile = 38.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    "GUERRILLA 450",
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                status()
            }
            Spacer(Modifier.height(4.dp))
            headline(Modifier.fillMaxWidth())
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(tile = if (compact) 32.dp else 38.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "ROYAL ENFIELD · GUERRILLA 450",
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted,
                        letterSpacing = 1.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        headline(Modifier.weight(1f, fill = false))
                        if (!compact) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "TRIPPER",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(bottom = 5.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                status()
            }
        }
    }
}

@Composable
internal fun BottomTabs(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
    pagerState: PagerState? = null
) {
    val shell = RoundedCornerShape(26.dp)
    val pill = RoundedCornerShape(20.dp)
    val view = LocalView.current
    val density = LocalDensity.current
    val reduce = LocalReduceMotion.current
    val primary = MaterialTheme.colorScheme.primary
    val bounds = remember { mutableStateMapOf<Tab, Pair<Float, Float>>() }
    var indicatorReady by remember { mutableStateOf(false) }
    LaunchedEffect(selected, bounds[selected]) {
        if (bounds[selected] != null) indicatorReady = true
    }
    val targetX = bounds[selected]?.first ?: 0f
    val targetW = bounds[selected]?.second ?: 0f
    val indicatorMs = if (reduce || !indicatorReady) 0 else GdMotion.TAB_SLIDE_MS
    val indicatorX by animateDpAsState(
        targetValue = with(density) { targetX.toDp() },
        animationSpec = tween(indicatorMs, easing = GdMotion.Easing),
        label = "tabIndicatorX"
    )
    val indicatorW by animateDpAsState(
        targetValue = with(density) { targetW.toDp() },
        animationSpec = tween(indicatorMs, easing = GdMotion.Easing),
        label = "tabIndicatorW"
    )
    // While a pager drives the tabs, the pill follows the drag progress continuously so the
    // selection reads as one physical control with the pages.
    val pagerPosition: Float? = pagerState?.let { pager ->
        pager.currentPage + pager.currentPageOffsetFraction
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(shell)
            .background(Brush.verticalGradient(listOf(Surface2.copy(alpha = 0.94f), Surface1)))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shell)
            .padding(6.dp)
    ) {
        val livePosition = pagerPosition
        val allBoundsReady = Tab.entries.all { bounds[it] != null }
        if (livePosition != null && allBoundsReady) {
            val pos = livePosition.coerceIn(0f, (Tab.entries.size - 1).toFloat())
            val index = pos.toInt().coerceIn(0, Tab.entries.size - 2)
            val fraction = (pos - index).coerceIn(0f, 1f)
            val a = bounds[Tab.entries[index]] ?: (0f to 0f)
            val b = bounds[Tab.entries[index + 1]] ?: a
            val x = a.first + (b.first - a.first) * fraction
            val w = a.second + (b.second - a.second) * fraction
            Box(
                Modifier
                    .offset { IntOffset(x.roundToInt(), 0) }
                    .width(with(density) { w.toDp() })
                    .fillMaxHeight()
                    .clip(pill)
                    .background(
                        Brush.verticalGradient(
                            listOf(primary.copy(alpha = 0.26f), primary.copy(alpha = 0.11f))
                        )
                    )
                    .border(1.dp, primary.copy(alpha = 0.48f), pill)
            )
        } else if (pagerPosition == null && targetW > 0f) {
            Box(
                Modifier
                    .offset { IntOffset(indicatorX.roundToPx(), 0) }
                    .width(indicatorW)
                    .fillMaxHeight()
                    .clip(pill)
                    .background(
                        Brush.verticalGradient(
                            listOf(primary.copy(alpha = 0.26f), primary.copy(alpha = 0.11f))
                        )
                    )
                    .border(1.dp, primary.copy(alpha = 0.48f), pill)
            )
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (t in Tab.entries) {
                val active = t == selected
                val iconColor by animateColorAsState(
                    if (active) primary else Muted,
                    tween(if (reduce) 0 else GdMotion.STATE_MS), label = "tabIcon"
                )
                val labelColor by animateColorAsState(
                    if (active) InkText else Muted,
                    tween(if (reduce) 0 else GdMotion.STATE_MS), label = "tabLabel"
                )
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onGloballyPositioned { coords ->
                            val x = coords.positionInParent().x
                            val w = coords.size.width.toFloat()
                            val current = bounds[t]
                            if (current == null || current.first != x || current.second != w) {
                                bounds[t] = x to w
                            }
                        }
                        .clip(pill)
                        .semantics(mergeDescendants = true) {}
                        .selectable(selected = active, onClick = {
                            view.gdHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
                            onSelect(t)
                        }, role = Role.Tab),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    TabGlyph(
                        glyph = when (t) {
                            Tab.RIDE -> AppGlyph.RIDE
                            Tab.DASH -> AppGlyph.DASH
                            Tab.MEDIA -> AppGlyph.MEDIA
                            Tab.SETUP -> AppGlyph.SETUP
                        },
                        tint = iconColor
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        t.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = labelColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Vertical navigation rail used by landscape and large-screen layouts instead of the bottom bar. */
@Composable
internal fun SideTabs(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier
) {
    val shell = RoundedCornerShape(26.dp)
    val pill = RoundedCornerShape(20.dp)
    val view = LocalView.current
    val reduce = LocalReduceMotion.current
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier
            .clip(shell)
            .background(Brush.verticalGradient(listOf(Surface2.copy(alpha = 0.94f), Surface1)))
            .border(1.dp, Color.White.copy(alpha = 0.10f), shell)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (t in Tab.entries) {
            val active = t == selected
            val bg by animateColorAsState(
                if (active) primary.copy(alpha = 0.18f) else Color.Transparent,
                tween(if (reduce) 0 else GdMotion.STATE_MS),
                label = "sideTabBg"
            )
            val border by animateColorAsState(
                if (active) primary.copy(alpha = 0.48f) else Color.Transparent,
                tween(if (reduce) 0 else GdMotion.STATE_MS),
                label = "sideTabBorder"
            )
            val iconColor by animateColorAsState(
                if (active) primary else Muted,
                tween(if (reduce) 0 else GdMotion.STATE_MS),
                label = "sideTabIcon"
            )
            val labelColor by animateColorAsState(
                if (active) InkText else Muted,
                tween(if (reduce) 0 else GdMotion.STATE_MS),
                label = "sideTabLabel"
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(pill)
                    .background(bg)
                    .border(1.dp, border, pill)
                    .selectable(
                        selected = active,
                        onClick = {
                            view.gdHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
                            onSelect(t)
                        },
                        role = Role.Tab
                    )
                    .semantics(mergeDescendants = true) {}
                    .testTag("sideTab-${t.name}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                TabGlyph(
                    glyph = when (t) {
                        Tab.RIDE -> AppGlyph.RIDE
                        Tab.DASH -> AppGlyph.DASH
                        Tab.MEDIA -> AppGlyph.MEDIA
                        Tab.SETUP -> AppGlyph.SETUP
                    },
                    tint = iconColor
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    t.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ToastCard(text: String, onDismiss: () -> Unit) {
    CardBox(padding = 14) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = InkText, modifier = Modifier.weight(1f))
            IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Muted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

// ================================================================== ride tab

@Composable
internal fun RideTab(
    settings: SettingsSnapshot,
    theme: DashTheme,
    ride: RideState,
    nav: NavInfo,
    media: MediaInfo,
    call: CallInfo,
    preview: Bitmap?,
    simStats: SimStats,
    shizukuStep: ShizukuStep,
    shizukuDenied: Boolean,
    notifAccess: Boolean,
    batteryExempt: Boolean,
    onShizukuAction: () -> Unit,
    onOpenShizuku: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onSimulator: (Boolean) -> Unit,
    onSetup: () -> Unit,
    onSimButton: (Int) -> Unit,
    onSimTheme: (Boolean) -> Unit,
    onRing: () -> Unit,
    onTestEnd: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onProjectMaps: () -> Unit,
    onReturnMaps: () -> Unit,
    onTestLock: () -> Unit,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    previewLive: Boolean = false,
    wallpaperItems: List<WallpaperItem> = emptyList()
) {
    val shizukuReady = shizukuStep == ShizukuStep.READY
    val readyGates = if (settings.simulator) {
        3
    } else {
        (if (shizukuReady) 1 else 0) + (if (notifAccess) 1 else 0) + (if (batteryExempt) 1 else 0)
    }
    val projectionReady = !settings.simulator && shizukuReady
    val mapsProjectionHint = when {
        settings.simulator -> "Start a real ride to move Google Maps between the phone and the dash."
        !shizukuReady -> "Set up Shizuku to move Google Maps onto the dash."
        ride.mapsOnDash -> "Navigation is on the dash. Switch to This phone to bring Google Maps back."
        nav.active -> "Navigation is on your phone. Move it to the dash when you're ready."
        else -> if (settings.autoProject) {
            "Open Google Maps on your phone and start a route. Once guidance begins it moves to the dash on its own."
        } else {
            "Open Google Maps on your phone and start a route, then move it to the dash when you're ready."
        }
    }
    val leftScroll = rememberScrollState()
    val rightScroll = rememberScrollState()
    val errorCard: @Composable () -> Unit = {
        if (ride.error != null) {
            CardBox {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Bad, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Ride stopped", style = MaterialTheme.typography.titleMedium, color = InkText)
                        Spacer(Modifier.height(3.dp))
                        Text(ride.error, style = MaterialTheme.typography.bodyMedium, color = Muted)
                    }
                }
            }
        }
    }
    val heroPane: @Composable () -> Unit = {
        RidePreviewHero(
            preview = preview,
            previewLive = previewLive,
            theme = theme,
            settings = settings,
            wallpaperItems = wallpaperItems,
            readyGates = readyGates,
            running = ride.running,
            phase = ride.phase,
            detail = ride.detail,
            simulator = settings.simulator,
            fps = ride.fps,
            measuredKbps = ride.measuredKbps
        )
    }
    val actionPane: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (ride.running) {
                HoldToEndButton(onEnd = onStop, modifier = Modifier.weight(1f))
            } else {
                PrimaryButton(
                    text = "Start ride",
                    onClick = onStart,
                    modifier = Modifier.weight(1f),
                )
            }
            SquareIconButton(
                onClick = onSetup,
                contentDescription = "Setup"
            ) {
                TabGlyph(AppGlyph.SETUP, tint = InkText)
            }
        }
    }
    val statusPane: @Composable () -> Unit = {
        if (!settings.simulator && !shizukuReady) {
            ShizukuCard(
                step = shizukuStep,
                denied = shizukuDenied,
                onAction = onShizukuAction,
                onOpenShizuku = onOpenShizuku
            )
        }

        if (!notifAccess) {
            CardBox {
                InfoRow(
                    icon = { Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp)) },
                    title = "Notification access is off",
                    detail = "Google Maps turns, media titles and caller names can't reach the dash without it.",
                    trailing = { StatusPill(false) }
                )
                Spacer(Modifier.height(12.dp))
                GhostButton("Fix in setup", onSetup, Modifier.fillMaxWidth())
            }
        }

        CardBox {
            ToggleRow(
                title = "Simulator mode",
                subtitle = "A fake dash on loopback: exercises the link, video and stick buttons with no bike",
                checked = settings.simulator,
                onCheckedChange = onSimulator,
                enabled = !ride.running
            )
            if (settings.simulator) {
                DividerLine()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(simStats.handshake, okText = "Handshake", offText = "Waiting")
                    StatusPill(simStats.projectionOn, okText = "Projection", offText = "Idle")
                    StatusPill(simStats.spsOk, okText = "SPS 42 00 29", offText = "No SPS")
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Video frames", "${simStats.videoFrames}", modifier = Modifier.weight(1f))
                    StatTile("Keyframes", "${simStats.videoKeyframes}", modifier = Modifier.weight(1f))
                    StatTile("RTP", "${simStats.rtpPackets}", modifier = Modifier.weight(1f), hint = "packets")
                }
                Spacer(Modifier.height(12.dp))
                Label("Send a stick press to the fake dash")
                Spacer(Modifier.height(8.dp))
                // Row 1: the codes the dash sends while the stick is in its own map mode.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Zoom in", false, { onSimButton(0x14) }, Modifier.weight(1f))
                    Chip("Zoom out", false, { onSimButton(0x13) }, Modifier.weight(1f))
                    Chip("Down (15)", false, { onSimButton(0x15) }, Modifier.weight(1f))
                    Chip("Stick in", false, { onSimButton(0x18) }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                // Row 2: the codes the dash sends only in its native media screen, plus Back.
                // Media mode: Next/Prev skip, Up (06) plays/pauses, Centre (05) is inert (never
                // pauses), Down enters volume mode.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Centre (05)", false, { onSimButton(0x05) }, Modifier.weight(1f))
                    Chip("Next", false, { onSimButton(0x09) }, Modifier.weight(1f))
                    Chip("Prev", false, { onSimButton(0x0A) }, Modifier.weight(1f))
                    Chip("Back", false, { onSimButton(0x12) }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                // Media screen Up/Down: Up is play/pause in media mode and returns to media mode
                // from volume; Down enters volume mode (in volume mode Next/Prev are volume +/-).
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Up=Play (06)", false, { onSimButton(0x06) }, Modifier.weight(1f))
                    Chip("Down (07)", false, { onSimButton(0x07) }, Modifier.weight(1f))
                    Chip("Waypoint", false, { onSimButton(0x20) }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Label("Fake dash theme (reported in 03 05)")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Auto (55)", simStats.themeDark == false, { onSimTheme(false) }, Modifier.weight(1f))
                    Chip("Dark (AA)", simStats.themeDark == true, { onSimTheme(true) }, Modifier.weight(1f))
                }
                if (simStats.spsHex.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Dash sees SPS ${simStats.spsHex}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (simStats.spsOk) Good else Bad
                    )
                }
                if (simStats.lastError.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Simulator: ${simStats.lastError}", style = MaterialTheme.typography.bodySmall, color = Bad)
                }
            }
        }

        if (!ride.running) {
            CardBox {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Screen off? Navigation keeps going.",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkText
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "Once the dash is live, the phone can lock or sleep in your pocket while Google Maps keeps streaming. Ride Lock turns the screen off for you after the chosen delay. The phone stays powered on and connected to the dash Wi-Fi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                    }
                }
            }
        }

        if (ride.running) {
            CardBox {
                SectionHead(
                    title = "On the dash",
                    subtitle = ride.linkDetail.ifBlank { ride.phase },
                    trailing = {
                        val label = when {
                            ride.projectionActive -> "live"
                            ride.streaming -> "connected"
                            else -> ride.linkState.lowercase()
                        }
                        Pill(label, color = if (ride.projectionActive) Good else MaterialTheme.colorScheme.primary)
                    }
                )
                Spacer(Modifier.height(12.dp))
                MapsProjectionControl(
                    mapsOnDash = ride.mapsOnDash,
                    canProject = projectionReady && nav.active && !ride.mapsOnDash,
                    canReturn = projectionReady && ride.mapsOnDash,
                    hint = mapsProjectionHint,
                    onProject = onProjectMaps,
                    onReturn = onReturnMaps,
                    modifier = Modifier.fillMaxWidth()
                )
                DividerLine()
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        MetricArc(
                            "FPS",
                            "${ride.fps}",
                            GaugeScale.fraction(ride.fps.toFloat(), GaugeScale.FPS_MAX),
                            MaterialTheme.colorScheme.primary,
                            size = 58.dp
                        )
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        MetricArc(
                            "TARGET",
                            "${ride.bitrateKbps}",
                            GaugeScale.fraction(ride.bitrateKbps.toFloat(), GaugeScale.BITRATE_MAX_KBPS),
                            MaterialTheme.colorScheme.primary,
                            size = 58.dp
                        )
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        MetricArc(
                            "LIVE",
                            "${ride.measuredKbps}",
                            GaugeScale.fraction(ride.measuredKbps.toFloat(), GaugeScale.BITRATE_MAX_KBPS),
                            MaterialTheme.colorScheme.secondary,
                            size = 58.dp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("RIDE LOCK", style = MaterialTheme.typography.labelSmall, color = Muted, maxLines = 1)
                        Spacer(Modifier.height(1.dp))
                        Text(
                            if (ride.locked) "On" else "Off",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (ride.locked) Good else InkText,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                BatteryThermalMeter(
                    label = "Battery thermal · ${ride.thermalLevel}",
                    value = if (ride.thermalC > 0f) "${ride.thermalC.roundToInt()}°C" else "-",
                    fraction = GaugeScale.fraction(ride.thermalC, GaugeScale.THERMAL_MAX_C),
                    color = when {
                        ride.thermalC >= 45f -> Bad
                        ride.thermalC >= 38f -> MaterialTheme.colorScheme.primary
                        else -> Good
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val sent = ride.framesSent.coerceAtLeast(1L).toFloat()
                    ThinBarStat("Sent", "${ride.framesSent}", 1f, Modifier.weight(1f), MaterialTheme.colorScheme.primary)
                    ThinBarStat("Key acks", "${ride.dashKeyAcks}", ride.dashKeyAcks / sent, Modifier.weight(1f), Good)
                    ThinBarStat("Frame acks", "${ride.dashFrameAcks}", ride.dashFrameAcks / sent, Modifier.weight(1f), Good)
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("Outside", modifier = Modifier.weight(1f))
                    Text(
                        "${ride.outsideC}°C",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = InkText
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    AmbientWeatherCore.sourceDetail(
                        ride.outsideSource, ride.outsideUpdatedAtMs, System.currentTimeMillis()
                    ) + " · sent to the dash",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )

                if (BuildConfig.DEBUG && !settings.simulator && shizukuReady) {
                    Spacer(Modifier.height(12.dp))
                    GhostButton("Debug: sleep phone now (Ride Lock test)", onTestLock, Modifier.fillMaxWidth())
                }

                if (nav.active) {
                    DividerLine()
                    Label("Next turn")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        nav.instruction.ifBlank { "Following Google Maps" },
                        style = MaterialTheme.typography.titleLarge,
                        color = InkText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    val minutes = NavParser.minutesLeft(nav.etaEpochMs, System.currentTimeMillis())
                    Text(
                        listOfNotNull(
                            nav.road.takeIf { it.isNotBlank() },
                            minutes.takeIf { it.isNotBlank() },
                            nav.remainingMeters?.let { if (it >= 1000) "%.1f km left".format(it / 1000.0) else "$it m left" }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted
                    )
                }

                if (call.phase != CallPhase.IDLE) {
                    DividerLine()
                    Label("Call")
                    Spacer(Modifier.height(4.dp))
                    Text(call.caller.ifBlank { "Unknown caller" }, style = MaterialTheme.typography.titleLarge, color = InkText)
                    Text(
                        if (call.phase == CallPhase.RINGING) "Ringing · Up answers, Down declines" else "In call · Down ends",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted
                    )
                }

                DividerLine()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton("Previous", onPrev, Modifier.weight(1f))
                    GhostButton(if (media.playing) "Pause" else "Play", onPlayPause, Modifier.weight(1f))
                    GhostButton("Next", onNext, Modifier.weight(1f))
                }
                if (settings.simulator) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostButton("Test call", onRing, Modifier.weight(1f))
                        GhostButton("End test call", onTestEnd, Modifier.weight(1f))
                    }
                }
            }
        }
    }
    if (wide) {
        // Landscape / large-screen layout: visor on the left, ride actions and status/simulator/
        // live dash diagnostics on the right, each pane scrolling independently.
        Column(modifier.fillMaxSize()) {
            errorCard()
            if (ride.error != null) Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("rideWideLayout"),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(leftScroll)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    heroPane()
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rightScroll)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    actionPane()
                    statusPane()
                }
            }
        }
    } else {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            errorCard()
            heroPane()
            actionPane()
            statusPane()
        }
    }
}

/**
 * Deliberate end-ride control: press and hold for 0.8 s while a ring fills, with a CONFIRM haptic.
 * Early release cancels cleanly. TalkBack's click action still ends in one step; reduce-motion
 * skips the hold animation.
 */
@Composable
internal fun HoldToEndButton(onEnd: () -> Unit, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val progress = remember { Animatable(0f) }
    var completed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (pressed && !reduce) 0.985f else 1f,
        tween(if (reduce) 0 else GdMotion.PRESS_MS),
        label = "holdEndScale"
    )
    LaunchedEffect(pressed) {
        if (pressed) {
            completed = false
            if (reduce) {
                progress.snapTo(1f)
                completed = true
                view.gdHaptic(HapticFeedbackConstants.CONFIRM)
                onEnd()
                return@LaunchedEffect
            }
            progress.snapTo(0f)
            progress.animateTo(1f, tween(800, easing = androidx.compose.animation.core.LinearEasing))
            if (progress.value >= 0.999f) {
                completed = true
                view.gdHaptic(HapticFeedbackConstants.CONFIRM)
                onEnd()
            }
        } else if (!completed) {
            if (progress.value > 0f) {
                progress.animateTo(0f, tween(140, easing = GdMotion.Easing))
            }
            progress.snapTo(0f)
        }
    }
    val shape = RoundedCornerShape(18.dp)
    val accent = Bad
    Box(
        modifier = modifier
            .scale(scale)
            .height(54.dp)
            .shadow(7.dp, shape, clip = false, ambientColor = accent.copy(alpha = 0.5f), spotColor = accent.copy(alpha = 0.6f))
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.94f), accent.copy(alpha = 0.80f))))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        val press = PressInteraction.Press(Offset.Zero)
                        interaction.emit(press)
                        val released = tryAwaitRelease()
                        interaction.emit(
                            if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press)
                        )
                    }
                )
            }
            .semantics(mergeDescendants = true) {
                contentDescription = "End ride, hold to confirm"
                role = Role.Button
                onClick(label = "End ride") {
                    onEnd()
                    true
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Hold progress wipes from left to right inside the button's rounded clip.
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                .background(Color.White.copy(alpha = 0.22f))
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(18.dp)) {
                val stroke = 2.2.dp.toPx()
                val r = (size.minDimension - stroke) / 2f
                drawCircle(Color.White.copy(alpha = 0.28f), radius = r, style = Stroke(stroke))
                if (progress.value > 0.01f) {
                    drawArc(
                        color = Color.White,
                        startAngle = -90f,
                        sweepAngle = 360f * progress.value.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = Offset(center.x - r, center.y - r),
                        size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    completed -> "Ending…"
                    progress.value > 0.35f -> "Keep holding…"
                    else -> "Hold to end"
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

/**
 * Maps projection action shown while riding: says where Maps is now and offers the one move
 * that is possible, or explains what is needed before that move can happen.
 */
@Composable
internal fun MapsProjectionControl(
    mapsOnDash: Boolean,
    canProject: Boolean,
    canReturn: Boolean,
    hint: String,
    onProject: () -> Unit,
    onReturn: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("Maps projection", modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Pill(
                text = if (mapsOnDash) "On dash" else "On phone",
                color = if (mapsOnDash) Good else Muted
            )
        }
        Spacer(Modifier.height(10.dp))
        GhostButton(
            text = if (mapsOnDash) "Return maps to phone" else "Move maps to the dash",
            onClick = if (mapsOnDash) onReturn else onProject,
            modifier = Modifier.fillMaxWidth(),
            enabled = if (mapsOnDash) canReturn else canProject
        )
        Spacer(Modifier.height(8.dp))
        Text(hint, style = MaterialTheme.typography.bodySmall, color = Muted)
    }
}

/**
 * Ride preview: the visor is only the raw 526x300 dash frame clipped to the same circle as the
 * bike's glass. Everything else — readiness, phase, live FPS/bitrate — lives in its own panel
 * below so nothing ever covers what the dash is showing.
 */
@Composable
internal fun RidePreviewHero(
    preview: Bitmap?,
    theme: DashTheme,
    readyGates: Int,
    running: Boolean,
    phase: String,
    detail: String,
    simulator: Boolean,
    fps: Int,
    measuredKbps: Int,
    previewLive: Boolean = false,
    settings: SettingsSnapshot? = null,
    wallpaperItems: List<WallpaperItem> = emptyList()
) {
    val gaugeSlot = metricArcDiameter(42.dp)
    val largeFont = LocalDensity.current.fontScale > 1.35f
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // The visor keeps its exact 526x300 frame and glass clip, inset inside the rounded card.
        // The Preview/Live pill rides on the visor card's empty top-right corner; readiness sits
        // in the info panel on its own line, so nothing covers the transmitted frame.
        CardBox(padding = 14, modifier = Modifier.testTag("rideVisorCard")) {
            Box(Modifier.fillMaxWidth()) {
                RoundDash(
                    preview,
                    theme,
                    Modifier.testTag("rideVisor"),
                    liveBackdrop = previewLive,
                    settings = settings,
                    wallpaperItems = wallpaperItems
                )
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 2.dp)
                ) {
                    Pill(
                        text = if (running) "Live" else "Preview",
                        color = if (running) Good else Muted
                    )
                }
            }
        }
        CardBox(padding = 14) {
            if (largeFont) {
                Column {
                    Label("Dash preview")
                    Spacer(Modifier.height(4.dp))
                    ReadinessMeter(ready = readyGates, total = 3)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("Dash preview", modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    ReadinessMeter(ready = readyGates, total = 3)
                }
            }
            Spacer(Modifier.height(10.dp))
            val statusText: @Composable () -> Unit = {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (running) phase else "Standing by",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        when {
                            running && detail.isNotBlank() -> detail
                            running -> "Google Maps and the dash are warming up"
                            simulator -> "Simulator is on — start a ride to test without the bike"
                            else -> "526 × 300 stream cropped to the round glass"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        maxLines = if (largeFont) 2 else 1,
                        minLines = if (largeFont) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            val gauges: @Composable () -> Unit = {
                if (running) {
                    MetricArc(
                        "FPS",
                        "$fps",
                        GaugeScale.fraction(fps.toFloat(), GaugeScale.FPS_MAX),
                        MaterialTheme.colorScheme.primary,
                        size = 42.dp
                    )
                    Spacer(Modifier.width(4.dp))
                    MetricArc(
                        "KBPS",
                        "$measuredKbps",
                        GaugeScale.fraction(measuredKbps.toFloat(), GaugeScale.BITRATE_MAX_KBPS),
                        MaterialTheme.colorScheme.secondary,
                        size = 42.dp
                    )
                }
            }
            if (largeFont) {
                // Large fonts get the full card width for the status text; the gauge row keeps a
                // fixed footprint in both idle and live states so the card height never changes.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(if (running) Good else MaterialTheme.colorScheme.primary, 6)
                    Spacer(Modifier.width(9.dp))
                    statusText()
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = gaugeSlot),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (running) {
                        gauges()
                    } else {
                        Spacer(Modifier.size(gaugeSlot))
                        Spacer(Modifier.width(4.dp))
                        Spacer(Modifier.size(gaugeSlot))
                    }
                }
            } else {
                Row(
                    Modifier.heightIn(min = gaugeSlot),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Dot(if (running) Good else MaterialTheme.colorScheme.primary, 6)
                    Spacer(Modifier.width(9.dp))
                    statusText()
                    Spacer(Modifier.width(8.dp))
                    gauges()
                }
            }
        }
    }
}

// ================================================================== dash tab

@Composable
internal fun DashTab(
    settings: SettingsSnapshot,
    theme: DashTheme,
    preview: Bitmap?,
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    animateEntrance: Boolean = true,
    columns: Int = 2,
    listState: LazyListState = rememberLazyListState(),
    header: (@Composable () -> Unit)? = null,
    bottomPadding: Dp = 108.dp,
    modifier: Modifier = Modifier,
    previewLive: Boolean = false,
    wallpaperItems: List<WallpaperItem> = emptyList(),
    onPickVideo: () -> Unit = {},
    onRemoveWallpaper: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var themeInfoOpen by remember { mutableStateOf(false) }
    // One shelf open at a time keeps the Dash tab short; the grid rows are real LazyColumn items
    // so cards and their preview decodes only happen as they approach the viewport.
    var openShelf by rememberSaveable { mutableStateOf("") }
    // Monotonic token: only the latest tap may commit, so quick taps never land on a stale theme.
    val themeRequest = remember { AtomicInteger(0) }
    // ThemeStudioArt has one decoded slot. Serialising loads keeps a slower earlier tap from
    // overwriting the newest choice's artwork after it has already been cached.
    val themeLoadLock = remember { Mutex() }
    fun chooseTheme(id: String) {
        val request = themeRequest.incrementAndGet()
        val needsStudio = ThemeStudioArt.supports(id) && ThemeStudioArt.peek(id) == null
        val needsBlueHour = id == "bluehour"
        if (!needsStudio && !needsBlueHour) {
            AppSettings.setTheme(id)
            return
        }
        // Decode the next hero's artwork off the UI thread and only then switch the theme. The
        // hero therefore appears with its full studio art on the first frame and never flashes
        // the vector fallback. The selected card updates as soon as the art is ready.
        scope.launch {
            withContext(Dispatchers.IO) {
                themeLoadLock.withLock {
                    if (request != themeRequest.get()) return@withLock
                    runCatching {
                        if (ThemeStudioArt.supports(id)) ThemeStudioArt.entry(id)
                        if (needsBlueHour) {
                            BlueHourStudioArt.stageBitmap
                            BlueHourStudioArt.cardBitmap
                            BlueHourStudioArt.markBitmap
                        }
                    }
                }
            }
            if (request != themeRequest.get()) return@launch
            if (ThemeStudioArt.supports(id) && ThemeStudioArt.peek(id) == null) {
                // A racing preload evicted the pair again; reload once before committing.
                withContext(Dispatchers.IO) {
                    themeLoadLock.withLock {
                        if (request == themeRequest.get()) runCatching { ThemeStudioArt.entry(id) }
                    }
                }
            }
            if (request == themeRequest.get()) AppSettings.setTheme(id)
        }
    }
    val cardOrder = remember { DashThemes.all.withIndex().associate { it.value.id to it.index } }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = bottomPadding)
    ) {
        if (header != null) {
            item(key = "header") { header() }
        }
        // Gallery-first: the active theme leads as its own full-width piece, then the shelves.
        item(key = "hero") {
            ActiveThemeHero(
                theme,
                live = settings.dashMode == DashMode.FULL && settings.liveDashWallpaper
            )
        }
        item(key = "themes") {
            CardBox {
                SectionHead(
                    "Themes",
                    trailing = {
                        InfoDot(expanded = themeInfoOpen, onClick = { themeInfoOpen = !themeInfoOpen }, description = "About themes")
                    }
                )
                if (themeInfoOpen) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${DashThemes.all.size} palettes: eleven Guerrilla 450 factory colours and five Heritage editions. Each one restyles the phone and the round dash.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted
                    )
                }
                Spacer(Modifier.height(4.dp))
                for (collection in ThemeCollection.entries) {
                    val themes = DashThemes.inCollection(collection)
                    if (themes.isEmpty()) continue
                    ThemeShelfHeader(
                        collection = collection,
                        count = themes.size,
                        expanded = openShelf == collection.name,
                        onToggle = {
                            openShelf = if (openShelf == collection.name) "" else collection.name
                        },
                        modifier = Modifier.testTag("themeShelf-${collection.name}")
                    )
                }
            }
        }
        for (collection in ThemeCollection.entries) {
            if (openShelf != collection.name) continue
            val themes = DashThemes.inCollection(collection)
            for (row in themes.chunked(columns)) {
                item(key = "row-${collection.name}-${row.first().id}") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (t in row) {
                            val order = cardOrder[t.id] ?: 0
                            ThemeCard(
                                theme = t,
                                selected = settings.themeId == t.id,
                                onClick = { chooseTheme(t.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .entranceReveal(
                                        index = order + 1,
                                        key = "theme-card-${t.id}",
                                        animate = animateEntrance
                                    )
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        item(key = "home-detail") {
            CardBox {
                SectionHead("Home detail", "What the dash home draws. Maps, turns, calls and toasts stay the same")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (mode in DashMode.entries) {
                        Chip(
                            text = mode.label,
                            selected = settings.dashMode == mode,
                            onClick = { AppSettings.setDashMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(settings.dashMode.blurb, style = MaterialTheme.typography.bodySmall, color = Muted)
                if (settings.dashMode == DashMode.FULL) {
                    DividerLine()
                    ToggleRow(
                        title = "Animated wallpaper on the dash",
                        subtitle = "Plays the theme's 16-second film, or your own video and photo playlist, in Full mode. Off streams a still frame instead (less GPU and battery).",
                        checked = settings.liveDashWallpaper,
                        onCheckedChange = { AppSettings.setLiveDashWallpaper(it) }
                    )
                }
            }
        }
        item(key = "wallpaper") {
            CardBox {
                val photoCount = wallpaperItems.count { it.kind == WallpaperKind.PHOTO }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("Wallpaper")
                    Spacer(Modifier.weight(1f))
                    when {
                        wallpaperItems.isEmpty() -> Pill("None", Muted)
                        wallpaperItems.size == 1 -> Pill("1 saved", Good)
                        else -> Pill("${wallpaperItems.size} saved", Good)
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (wallpaperItems.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                            DashedArchPlus(
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                                modifier = Modifier.size(52.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("No custom wallpaper yet", style = MaterialTheme.typography.titleMedium, color = InkText)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "Add photos for a slideshow or a short MP4 for a live wallpaper. Or keep the theme's own artwork.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                RoundDash(
                    preview,
                    theme,
                    liveBackdrop = previewLive,
                    settings = settings,
                    wallpaperItems = wallpaperItems
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "In Full mode your library replaces the theme film. With Animated wallpaper on it runs as a live playlist: photos hold for the interval, videos play their full length. Off shows the first entry as a still. City and Minimal keep the theme art.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(
                        text = "Add photos",
                        onClick = onPickWallpaper,
                        modifier = Modifier.weight(1f)
                    )
                    GhostButton(
                        text = "Add video",
                        onClick = onPickVideo,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (wallpaperItems.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (item in wallpaperItems) {
                            WallpaperTile(
                                item = item,
                                onRemove = { onRemoveWallpaper(item.id) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Playlist order is left to right. Photos are downscaled to about 1.5× dash size; videos are capped at 1080p, 30 s and 80 MB. Everything stays on this phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted
                    )
                    if (photoCount > 0 && wallpaperItems.size > 1) {
                        Spacer(Modifier.height(12.dp))
                        Label("Photo hold")
                        Spacer(Modifier.height(7.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (sec in WallpaperPlayback.INTERVAL_OPTIONS) {
                                Chip(
                                    text = "${sec}s",
                                    selected = settings.wallpaperIntervalSec == sec,
                                    onClick = { AppSettings.setWallpaperInterval(sec) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("wallpaperInterval-$sec")
                                )
                            }
                        }
                    }
                    if (photoCount > 0) {
                        DividerLine()
                        SliderLine(
                            label = "Horizontal focus",
                            value = settings.wallpaperFocusX,
                            range = 0f..1f,
                            onChange = { AppSettings.setWallpaperTransform(it, settings.wallpaperFocusY, settings.wallpaperZoom) }
                        )
                        SliderLine(
                            label = "Vertical focus",
                            value = settings.wallpaperFocusY,
                            range = 0f..1f,
                            onChange = { AppSettings.setWallpaperTransform(settings.wallpaperFocusX, it, settings.wallpaperZoom) }
                        )
                        SliderLine(
                            label = "Zoom",
                            value = settings.wallpaperZoom,
                            range = 1f..2.2f,
                            onChange = { AppSettings.setWallpaperTransform(settings.wallpaperFocusX, settings.wallpaperFocusY, it) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    GhostButton("Remove all wallpapers", onClearWallpaper, Modifier.fillMaxWidth(), contentColor = Bad)
                }
            }
        }
        item(key = "clock") {
            CardBox {
                SectionHead("Clock")
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = "24-hour clock",
                    subtitle = "Show 18:40 instead of 6:40",
                    checked = settings.clock24h,
                    onCheckedChange = { AppSettings.setClock24h(it) }
                )
                DividerLine()
                ToggleRow(
                    title = "Show the date",
                    subtitle = "Weekday and day under the clock",
                    checked = settings.showDate,
                    onCheckedChange = { AppSettings.setShowDate(it) }
                )
            }
        }
    }
}

/** One thumbnail in the custom wallpaper strip, with a small remove control. */
@Composable
private fun WallpaperTile(
    item: WallpaperItem,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val thumb by produceState<Bitmap?>(initialValue = null, item.id) {
        value = withContext(Dispatchers.IO) {
            runCatching { WallpaperStore.loadThumb(context.applicationContext, item) }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .size(width = 112.dp, height = 64.dp)
            .clip(shape)
            .background(Surface2)
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .testTag("wallpaperTile-${item.id}")
    ) {
        val bmp = thumb
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = if (item.kind == WallpaperKind.VIDEO) "Video wallpaper" else "Photo wallpaper",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        val tag = if (item.kind == WallpaperKind.VIDEO) {
            "VIDEO · ${WallpaperPlayback.clock(item.durationMs)}"
        } else {
            "PHOTO"
        }
        Text(
            tag,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.6.sp),
            color = Color.White,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 6.dp, bottom = 5.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.58f))
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.64f))
                .clickable(role = Role.Button) { onRemove() }
                .semantics { contentDescription = "Remove ${if (item.kind == WallpaperKind.VIDEO) "video" else "photo"} wallpaper" }
                .testTag("removeWallpaper-${item.id}"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/** Expandable shelf header for the compact Themes card: one shelf opens at a time. */
@Composable
internal fun ThemeShelfHeader(
    collection: ThemeCollection,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val reduce = LocalReduceMotion.current
    val chevron by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(if (reduce) 0 else GdMotion.STATE_MS),
        label = "shelfChevron"
    )
    val chevronTint = Muted
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button) {
                view.gdHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
                onToggle()
            }
            .semantics(mergeDescendants = true) {
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }
            .padding(horizontal = 2.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccentRule(width = 14, toAccent2 = false)
                Spacer(Modifier.width(8.dp))
                Label(collection.label, Modifier.weight(1f))
            }
            Spacer(Modifier.height(3.dp))
            Text(
                "$count palettes · ${collection.note}",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
        }
        Spacer(Modifier.width(10.dp))
        Canvas(
            Modifier
                .size(24.dp)
                .graphicsLayer { rotationZ = chevron }
        ) {
            val sw = 2.dp.toPx()
            drawLine(
                chevronTint,
                Offset(size.width * 0.24f, size.height * 0.38f),
                Offset(size.width * 0.5f, size.height * 0.64f),
                sw,
                cap = StrokeCap.Round
            )
            drawLine(
                chevronTint,
                Offset(size.width * 0.5f, size.height * 0.64f),
                Offset(size.width * 0.76f, size.height * 0.38f),
                sw,
                cap = StrokeCap.Round
            )
        }
    }
}

/** Left and bottom legibility scrims for the hero: keeps copy clear while the art stays open right. */
private fun DrawScope.drawHeroScrims(scrim: Color) {
    drawRect(
        Brush.horizontalGradient(
            listOf(scrim.copy(alpha = 0.80f), scrim.copy(alpha = 0.42f), Color.Transparent),
            startX = 0f,
            endX = size.width * 0.84f
        )
    )
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, scrim.copy(alpha = 0.88f)),
            startY = size.height * 0.30f,
            endY = size.height
        )
    )
}

/** Hero panel for the active palette: scene, name, blurb, full colour strip and studio chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActiveThemeHero(theme: DashTheme, live: Boolean = true) {
    val palette = remember(theme) { UiPalette.from(theme) }
    val shape = RoundedCornerShape(22.dp)
    val ink = Color(theme.ink)
    val muted = Color(theme.muted)
    val scrim = Color(theme.scrim)
    val studio = ThemeStudioArt.supports(theme.id)
    val atelier = theme.id == "bluehour"
    val procedural = LiquidChromeArt.isTheme(theme.id)
    val richArt = atelier || studio || procedural
    // Decode the full studio stage off the UI thread. Until it arrives the hero draws the cheap
    // palette scene, so opening the Dash tab or tapping a theme never blocks on bitmap decoding.
    val studioEntry by produceState<ThemeStudioArt.Entry?>(
        initialValue = if (studio) ThemeStudioArt.peek(theme.id) else null,
        key1 = theme.id
    ) {
        value = if (!studio) null else {
            ThemeStudioArt.peek(theme.id) ?: withContext(Dispatchers.IO) { ThemeStudioArt.entry(theme.id) }
        }
    }
    val entry = if (studio && studioEntry?.id == theme.id) studioEntry else null
    // Every theme change fades the new hero in over 220 ms; artwork is already decoded by the
    // time the theme commits and the hero height is theme-invariant, so nothing moves or jumps.
    // Swatches and chips follow with a 30 ms / 60 ms offset for a single coordinated entrance.
    val reduce = LocalReduceMotion.current
    val reveal = remember(theme.id) { Animatable(0f) }
    val swatchesIn = remember(theme.id) { Animatable(0f) }
    val chipsIn = remember(theme.id) { Animatable(0f) }
    LaunchedEffect(theme.id) {
        launch {
            reveal.animateTo(1f, tween(durationMillis = if (reduce) 0 else 220, easing = GdMotion.Easing))
        }
        launch {
            swatchesIn.animateTo(
                1f,
                tween(
                    durationMillis = if (reduce) 0 else 180,
                    delayMillis = if (reduce) 0 else 30,
                    easing = GdMotion.Easing
                )
            )
        }
        launch {
            chipsIn.animateTo(
                1f,
                tween(
                    durationMillis = if (reduce) 0 else 190,
                    delayMillis = if (reduce) 0 else 60,
                    easing = GdMotion.Easing
                )
            )
        }
    }
    // Reserve three chip rows for every theme (using the live font scale) so switching themes
    // never changes the hero height and never shifts the scroll position under the rider's thumb.
    val chipRow = with(LocalDensity.current) { 13.sp.toDp() } + 10.dp
    val chipAreaMin = chipRow * 3 + 6.dp * 2
    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = reveal.value
                val s = 0.985f + 0.015f * reveal.value
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
            .clip(shape)
            .then(
                if (procedural || atelier || (studio && entry != null)) {
                    Modifier
                } else {
                    Modifier.drawWithCache {
                        onDrawBehind {
                            drawThemeCardScene(theme, palette, entry)
                            drawHeroScrims(scrim)
                        }
                    }
                }
            )
            .border(1.dp, palette.accent.copy(alpha = 0.5f), shape)
    ) {
        val heroClip = ThemeVideoClip.Rounded(with(LocalDensity.current) { 22.dp.toPx() })
        if (studio && entry != null) {
            // The theme's 16-second loop (or its poster when Animated wallpaper is off), with scrims above.
            ThemeVideoBackdrop(theme.id, entry.stageImage, Modifier.matchParentSize(), live = live, clip = heroClip)
            Box(Modifier.matchParentSize().drawBehind { drawHeroScrims(scrim) })
        } else if (procedural) {
            ThemeVideoBackdrop(theme.id, LiquidChromeArt.heroImage, Modifier.matchParentSize(), live = live, clip = heroClip)
            Box(Modifier.matchParentSize().drawBehind { drawHeroScrims(scrim) })
        } else if (atelier) {
            ThemeVideoBackdrop("bluehour", BlueHourStudioArt.stageImage, Modifier.matchParentSize(), live = live, clip = heroClip)
            Box(Modifier.matchParentSize().drawBehind { drawHeroScrims(scrim) })
        }
        // One oversized editorial moment per screen: a ghosted 450 behind the live theme stage.
        Text(
            "450",
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 118.sp,
                lineHeight = 118.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-3).sp
            ),
            color = ink.copy(alpha = 0.11f),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 0.dp, end = 8.dp)
        )
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    "ON THE DASH · " + if (theme.collection == ThemeCollection.GUERRILLA) "GUERRILLA 450" else theme.collection.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.subInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    theme.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    theme.blurb,
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Canvas(Modifier.size(if (richArt) 64.dp else 56.dp)) {
                drawMotifMark(theme, size.width / 2f, size.height / 2f, size.minDimension * 0.94f, entry)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.graphicsLayer {
                alpha = swatchesIn.value
                translationY = (1f - swatchesIn.value) * 6.dp.toPx()
            },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (c in listOfNotNull(
                theme.bgTop, theme.bgMid, theme.bgBottom, theme.glow, theme.glow2,
                theme.accent, theme.accent2, theme.horizon, theme.horizon2
            )) {
                Box(
                    Modifier
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(Color(c))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        // Wraps cleanly at any width/font scale instead of clipping the longest combinations.
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = chipAreaMin)
                .graphicsLayer {
                    alpha = chipsIn.value
                    translationY = (1f - chipsIn.value) * 6.dp.toPx()
                },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (procedural) {
                // Liquid Chrome is a 16-second film of brushed-titanium airfoil louvres.
                StudioChip("HDR Film", ink, palette.line)
                StudioChip("16s Loop", ink, palette.line)
                StudioChip("Brushed Titanium", ink, palette.line)
                StudioChip("Infinite Chrome", ink, palette.line)
            } else if (studio) {
                // Each bespoke infinite-flow film has four descriptors plus its loop chip.
                for (chip in ThemeStudioArt.chips(theme.id)) StudioChip(chip, ink, palette.line)
                StudioChip(ThemeVideo.motionLabel(theme.id), ink, palette.line)
            } else if (richArt) {
                // Blue Hour's Optical Gyroid descriptors plus its loop chip.
                StudioChip("Optical Gyroid", ink, palette.line)
                StudioChip("Abbe Dispersion", ink, palette.line)
                StudioChip("Raytraced Glass", ink, palette.line)
                StudioChip("Thin-Film Gold", ink, palette.line)
                StudioChip(ThemeVideo.motionLabel("bluehour"), ink, palette.line)
            } else {
                StudioChip("Motif ${theme.motif.label}", ink, palette.line)
                StudioChip("Horizon ${theme.horizonStyle.label}", ink, palette.line)
                StudioChip("Texture ${theme.pattern.label}", ink, palette.line)
                StudioChip("Rings ${theme.rings.label}", ink, palette.line)
            }
            StudioChip("Type ${theme.face.label}", ink, palette.line)
        }
        }
    }
}

@Composable
internal fun StudioChip(text: String, ink: Color, border: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.30f))
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = ink.copy(alpha = 0.92f),
            maxLines = 1
        )
    }
}

/** One shelf heading inside the Themes card: accent rule, collection label, count and note. */
@Composable
internal fun ThemeShelfHead(collection: ThemeCollection, count: Int) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccentRule(width = 14, toAccent2 = false)
            Spacer(Modifier.width(8.dp))
            Label(collection.label)
            Spacer(Modifier.weight(1f))
            Label("$count palettes")
        }
        Spacer(Modifier.height(3.dp))
        Text(collection.note, style = MaterialTheme.typography.bodySmall, color = Muted)
    }
}

@Composable
internal fun ThemeCard(theme: DashTheme, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    val palette = remember(theme) { UiPalette.from(theme) }
    val ink = Color(theme.ink)
    val muted = Color(theme.muted)
    val scrim = Color(theme.scrim)
    val studio = ThemeStudioArt.supports(theme.id)
    val atelier = theme.id == "bluehour"
    val procedural = LiquidChromeArt.isTheme(theme.id)
    // Card previews are also decoded off the UI thread. The pair keeps the owning theme id so a
    // recycled slot can never draw another colour's art; the palette scene fills the gap.
    val studioPreview by produceState<Pair<String, ImageBitmap>?>(
        initialValue = if (studio) ThemeStudioCardArt.peek(theme.id)?.let { theme.id to it } else null,
        key1 = theme.id
    ) {
        value = if (!studio) null else {
            val cached = ThemeStudioCardArt.peek(theme.id)
            theme.id to (cached ?: withContext(Dispatchers.IO) { ThemeStudioCardArt.image(theme.id) })
        }
    }
    val preview = studioPreview?.takeIf { it.first == theme.id }?.second
    val richArt = studio || atelier || procedural
    val view = LocalView.current
    val reduce = LocalReduceMotion.current
    val cardHeight = 166.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.35f)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (pressed && !reduce) 0.97f else 1f,
        tween(if (reduce) 0 else GdMotion.PRESS_MS),
        label = "themeCardPress"
    )
    val edge by animateColorAsState(
        if (selected) palette.accent else palette.line,
        tween(if (reduce) 0 else GdMotion.STATE_MS),
        label = "themeCardEdge"
    )
    Box(
        modifier
            .scale(pressScale)
            .height(cardHeight)
            .clip(shape)
            // Preview scene and scrim are drawn once per size/theme change. Every Guerrilla card
            // shows its studio, selected or not; Blue Hour keeps its Optical Gyroid path, Liquid Chrome draws
            // the procedural studio and Heritage keeps its vector sky.
            .then(
                if (procedural) {
                    Modifier
                } else {
                    Modifier.drawWithCache {
                        val cardPreview = preview
                        onDrawBehind {
                            if (cardPreview != null) {
                                drawStudioCardPreview(cardPreview, size.width, size.height)
                            } else if (atelier) {
                                drawStudioCardPreview(BlueHourStudioArt.cardImage, size.width, size.height)
                            } else {
                                drawThemeCardScene(theme, palette)
                            }
                            drawRect(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, scrim.copy(alpha = 0.84f)),
                                    startY = size.height * 0.46f,
                                    endY = size.height
                                )
                            )
                        }
                    }
                }
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = edge,
                shape = shape
            )
            .semantics(mergeDescendants = true) { this.selected = selected }
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                role = Role.RadioButton
            ) {
                view.gdHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .padding(12.dp)
    ) {
        if (procedural) {
            // Static poster on cards; only the active hero plays the film.
            Canvas(Modifier.matchParentSize()) { drawLiquidChromeCard() }
            Box(
                Modifier.matchParentSize().drawBehind {
                    drawRect(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, scrim.copy(alpha = 0.84f)),
                            startY = size.height * 0.46f,
                            endY = size.height
                        )
                    )
                }
            )
        }
        // Card tag: "STUDIO" on bespoke studio cards, "LIVE" on the procedural Liquid Chrome card,
        // otherwise the palette's motif name.
        Row(Modifier.align(Alignment.TopStart), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(3.dp)
                    .height(12.dp)
                    .clip(CircleShape)
                    .background(palette.subInk)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                when {
                    procedural -> "LIVE"
                    richArt -> "STUDIO"
                    else -> theme.motif.label.uppercase()
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.subInk,
                maxLines = 1
            )
        }
        // Signature mark, top-right, kept clear of the selected badge. Studio, Blue Hour and
        // procedural Liquid Chrome cards already carry the artwork itself, so only the remaining
        // cards draw a mark.
        if (!studio && !procedural && !atelier) {
            Canvas(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = if (atelier) 14.dp else 18.dp)
                    .size(if (atelier) 72.dp else 54.dp)
            ) {
                drawMotifMark(theme, size.width / 2f, size.height / 2f, size.minDimension * 0.94f)
            }
        }
        Column(Modifier.align(Alignment.BottomStart)) {
            AccentRule(width = 24, palette = palette)
            Spacer(Modifier.height(6.dp))
            Text(
                theme.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                theme.blurb,
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(palette.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = palette.onAccent,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun SliderLine(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Muted, modifier = Modifier.width(122.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = Surface2,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            )
        )
        Spacer(Modifier.width(6.dp))
        Text("%.2f".format(value), style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.width(38.dp), textAlign = TextAlign.End)
    }
}

// ================================================================== media + calls tab

@Composable
internal fun MediaTab(
    media: MediaInfo,
    albumArt: Bitmap?,
    theme: DashTheme,
    call: CallInfo,
    notifAccess: Boolean,
    phoneState: Boolean,
    answerCalls: Boolean,
    albumArtOnDash: Boolean,
    onAlbumArtOnDash: (Boolean) -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestPhoneState: () -> Unit,
    onRequestAnswerCalls: () -> Unit,
    onRing: () -> Unit,
    onAnswer: () -> Unit,
    onTestEnd: () -> Unit,
    onAnswerReal: () -> Unit,
    onEndReal: () -> Unit,
    quickLaunchEnabled: Boolean,
    quickLaunchPackage: String,
    quickLaunchLabel: String,
    onQuickLaunchEnabled: (Boolean) -> Unit,
    onQuickLaunchApp: (String, String) -> Unit,
    onOpenQuickLaunchPicker: () -> Unit,
    onOpenQuickLaunch: () -> Unit,
    modifier: Modifier = Modifier,
    wide: Boolean = false
) {
    val context = LocalContext.current
    val quickTarget = remember(quickLaunchEnabled, quickLaunchPackage, quickLaunchLabel) {
        if (quickLaunchEnabled) {
            QuickLaunchApps.resolve(context, quickLaunchPackage, quickLaunchLabel)
        } else {
            null
        }
    }
    val quickLabel = quickTarget?.label ?: quickLaunchLabel.ifBlank { QuickLaunchApps.DEFAULT_LABEL }
    val quickIcon = remember(quickLaunchPackage, quickTarget != null) {
        if (quickTarget != null) QuickLaunchApps.icon(context, quickLaunchPackage) else null
    }
    val leftScroll = rememberScrollState()
    val rightScroll = rememberScrollState()
    val playerPane: @Composable () -> Unit = {
        NowPlayingCard(
            media = media,
            albumArt = albumArt,
            theme = theme,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onPrev = onPrev,
            onOpenMusic = onOpenMusic
        )
    }
    val statusPane: @Composable () -> Unit = {
        CardBox {
            SectionHead("On the dash", "Automatic while media is active")
            Spacer(Modifier.height(12.dp))
            ToggleRow(
                title = "Album art on the dash",
                subtitle = "While music or podcasts play, the dash shows the cover, title · artist and progress. Your chosen home detail returns when media stops.",
                checked = albumArtOnDash,
                onCheckedChange = onAlbumArtOnDash
            )
            DividerLine()
            ToggleRow(
                title = "Quick-launch from the stick",
                subtitle = if (quickLaunchEnabled) {
                    "Stick down on the dash map screen opens your quick-launch app."
                } else {
                    "Off — stick down keeps the map re-centre action."
                },
                checked = quickLaunchEnabled,
                onCheckedChange = onQuickLaunchEnabled
            )
            if (quickLaunchEnabled) {
                Spacer(Modifier.height(6.dp))
                QuickLaunchGlassRow(
                    label = quickLabel,
                    installed = quickTarget != null,
                    icon = quickIcon,
                    onClick = {
                        if (quickTarget != null) {
                            onOpenQuickLaunch()
                        } else {
                            onOpenQuickLaunchPicker()
                        }
                    },
                    onChange = onOpenQuickLaunchPicker
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (quickTarget != null) {
                        "Tap the row to open ${quickTarget.label}. Change picks any installed app."
                    } else {
                        "Not installed. Tap Change to pick any installed app."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
        }

        CardBox {
            SectionHead("Calls on the dash", "Caller name, ringing alert and the in-call timer")
            Spacer(Modifier.height(12.dp))
            if (call.phase != CallPhase.IDLE) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (call.phase == CallPhase.RINGING) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Good.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = if (call.phase == CallPhase.RINGING) MaterialTheme.colorScheme.primary else Good, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(call.caller.ifBlank { "Unknown caller" }, style = MaterialTheme.typography.titleLarge, color = InkText)
                        Text(
                            if (call.phase == CallPhase.RINGING) "Incoming call" else "In call",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                    }
                    Pill(if (call.phase == CallPhase.RINGING) "Ringing" else "Live", color = if (call.phase == CallPhase.RINGING) MaterialTheme.colorScheme.primary else Good)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(
                        if (call.phase == CallPhase.RINGING) "Answer" else "On call",
                        onAnswerReal,
                        Modifier.weight(1f),
                        enabled = call.phase == CallPhase.RINGING,
                        accent = Good
                    )
                    GhostButton("End call", onEndReal, Modifier.weight(1f), contentColor = Bad)
                }
                DividerLine()
            }

            PermissionRow("Notification access", "Maps turns, caller names, media metadata", notifAccess, "Allow", onOpenNotificationAccess)
            Spacer(Modifier.height(12.dp))
            PermissionRow("Phone state", "Faster ringing / in-call detection", phoneState, "Allow", onRequestPhoneState)
            Spacer(Modifier.height(12.dp))
            PermissionRow("Answer calls", "System fallback when the stick key isn't delivered", answerCalls, "Allow", onRequestAnswerCalls)

            DividerLine()
            Label("Test the call card")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton("Ring", onRing, Modifier.weight(1f))
                GhostButton("Answer", onAnswer, Modifier.weight(1f))
                GhostButton("End", onTestEnd, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Bullet("Up answers an incoming call; Down declines it or ends an active call.")
            Spacer(Modifier.height(6.dp))
            Bullet("Caller names come from call notifications, so they work even without the contacts permission.")
        }

        StickControlsCard(
            quickLaunchEnabled = quickLaunchEnabled,
            quickTarget = quickTarget,
            quickIcon = quickIcon
        )
    }
    if (wide) {
        // Landscape / large-screen layout: the player on the left, dash and call/stick details on
        // the right, each pane scrolling independently.
        Row(
            modifier.fillMaxSize().testTag("mediaWideLayout"),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(leftScroll)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                playerPane()
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rightScroll)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                statusPane()
            }
        }
    } else {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            playerPane()
            statusPane()
        }
    }
}

/** Snapshot used only for track-change crossfades; play state and progress stay live outside it. */
private data class NowPlayingSlice(
    val available: Boolean,
    val title: String,
    val artist: String,
    val album: String,
    val packageName: String,
    val art: Bitmap?
)

@Composable
internal fun NowPlayingCard(
    media: MediaInfo,
    albumArt: Bitmap?,
    theme: DashTheme,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onOpenMusic: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val reduce = LocalReduceMotion.current
    if (!media.available) {
        EmptyNowPlayingCard(onOpenMusic)
        return
    }
    val accent2 = Color(theme.accent2)
    val headerHeight = 338.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.25f)
    val slice = NowPlayingSlice(media.available, media.title, media.artist, media.album, media.packageName, albumArt)
    val shortSource = media.packageName.substringAfterLast('.').replace('_', ' ').uppercase()
    // Advance the hairline every second only while music is actually playing and the screen is
    // resumed; the media poll also updates it twice a second.
    val lifecycleOwner = LocalLifecycleOwner.current
    var progressTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(lifecycleOwner, media.available, media.playing) {
        if (media.available && media.playing) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(1000L)
                    progressTick++
                }
            }
        }
    }
    val progress = remember(media, progressTick) {
        NowPlayingProgress.fraction(media, System.currentTimeMillis())
    }
    // Smooth hairline: extrapolate every ~33 ms only while playing; read in the draw lambda
    // below so only the Canvas redraws, never the whole card.
    val liveProgress = remember { mutableFloatStateOf(if (progress >= 0f) progress else 0f) }
    LaunchedEffect(media, progressTick) {
        liveProgress.floatValue = if (progress >= 0f) progress else 0f
        if (progress >= 0f && media.playing) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(33L)
                    liveProgress.floatValue = NowPlayingProgress.fraction(media, System.currentTimeMillis())
                }
            }
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(theme.bgBottom))
            .border(
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color(theme.accent).copy(alpha = 0.68f),
                            accent2.copy(alpha = 0.30f),
                            Color.White.copy(alpha = 0.14f)
                        )
                    )
                ),
                shape
            )
    ) {
        Crossfade(
            targetState = slice,
            animationSpec = tween(if (reduce) 0 else GdMotion.STATE_MS),
            label = "nowPlaying"
        ) { s ->
            // Sample each slice's own cover off the UI thread so the outgoing header keeps its
            // accent for the whole crossfade while the incoming one samples its new artwork.
            val accent by produceState(initialValue = Color(theme.accent), s.art, theme.id) {
                value = if (s.art == null || s.art.isRecycled) {
                    Color(theme.accent)
                } else {
                    withContext(Dispatchers.Default) {
                        Color(runCatching { sampleCoverAccent(s.art) }.getOrDefault(theme.accent))
                    }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().height(headerHeight)) {
                // Full-bleed album art header; without cover art, the adaptive accent still fills it.
                if (s.art != null && !s.art.isRecycled) {
                    Image(
                        bitmap = s.art.asImageBitmap(),
                        contentDescription = "Album art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(accent.copy(alpha = 0.24f), Color.Transparent, Color(theme.scrim).copy(alpha = 0.42f))
                                )
                            )
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        accent.copy(alpha = 0.72f),
                                        Color(theme.bgMid ?: theme.bgBottom),
                                        Color(theme.bgBottom)
                                    )
                                )
                            )
                    )
                }
                // Top and bottom scrims keep the header label and title readable over any cover.
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.34f),
                                0.24f to Color.Transparent,
                                0.50f to Color.Transparent,
                                0.80f to Color(theme.scrim).copy(alpha = 0.82f),
                                1f to Color(theme.bgBottom).copy(alpha = 0.98f)
                            )
                        )
                )
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (shortSource.isBlank()) "NOW PLAYING" else "NOW PLAYING · $shortSource",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Pill(if (media.playing) "Playing" else "Paused", color = if (media.playing) Good else Color.White.copy(alpha = 0.88f))
                }
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 114.dp)
                ) {
                    Text(
                        s.title.ifBlank { "Unknown title" },
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = listOf(s.artist, s.album).filter { it.isNotBlank() }.joinToString(" · ")
                    if (sub.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            sub,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                // Liquid-glass controls only: no enclosing panel. Each button sits directly on
                // the cover and shows a blurred copy of the exact artwork underneath it, so the
                // glass reads as refraction while the timeline hairline stays bare on the header.
                val playSize = 62.dp
                val sideSize = 48.dp
                val gap = 18.dp
                val rowBottom = 12.dp
                val controlsWidth = sideSize * 2 + playSize + gap * 2
                val prevX = (maxWidth - controlsWidth) / 2
                val playX = prevX + sideSize + gap
                val nextX = playX + playSize + gap
                val playY = headerHeight - rowBottom - playSize
                val sideY = playY + (playSize - sideSize) / 2
                if (progress >= 0f) {
                    Canvas(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .padding(bottom = 94.dp)
                            .height(3.dp)
                            .semantics {
                                contentDescription = "Playback progress"
                                progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                            }
                    ) {
                        val r = size.height / 2f
                        drawRoundRect(Color.White.copy(alpha = 0.24f), cornerRadius = CornerRadius(r, r))
                        val shown = liveProgress.floatValue.coerceIn(0f, 1f)
                        val w = size.width * shown
                        if (w > 0f) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(listOf(Color.White, accent2)),
                                size = Size(w.coerceAtLeast(size.height), size.height),
                                cornerRadius = CornerRadius(r, r)
                            )
                        }
                    }
                }
                LiquidGlassButton(
                    art = s.art,
                    headerWidth = maxWidth,
                    headerHeight = headerHeight,
                    x = prevX,
                    y = sideY,
                    size = sideSize,
                    description = "Previous",
                    strong = false,
                    onClick = onPrev
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
                LiquidGlassButton(
                    art = s.art,
                    headerWidth = maxWidth,
                    headerHeight = headerHeight,
                    x = playX,
                    y = playY,
                    size = playSize,
                    description = if (media.playing) "Pause" else "Play",
                    strong = true,
                    onClick = onPlayPause
                ) {
                    Crossfade(
                        targetState = media.playing,
                        animationSpec = tween(if (reduce) 0 else 90),
                        label = "playPause"
                    ) { isPlaying ->
                        PlayPauseGlyph(isPlaying, MaterialTheme.colorScheme.onPrimary, Modifier.size(26.dp))
                    }
                }
                LiquidGlassButton(
                    art = s.art,
                    headerWidth = maxWidth,
                    headerHeight = headerHeight,
                    x = nextX,
                    y = sideY,
                    size = sideSize,
                    description = "Next",
                    strong = false,
                    onClick = onNext
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyNowPlayingCard(onOpenMusic: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    CardBox {
        SectionHead("Now playing", trailing = { Pill("Idle", Muted) })
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(primary.copy(alpha = 0.38f), Color(0xFF081A33))
                        )
                    )
                    .border(1.dp, primary.copy(alpha = 0.26f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(32.dp)) {
                    drawMusicNote(center, size.minDimension * 0.88f, Color.White.copy(alpha = 0.92f))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Nothing playing", style = MaterialTheme.typography.titleLarge, color = InkText)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Start a track in your music app. It appears here and on the dash.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        PrimaryButton("Open music app", onOpenMusic, Modifier.fillMaxWidth())
    }
}

/**
 * One liquid-glass quick-launch row: app icon + name + sublabel + Change pill on the same glass
 * surface. The left area opens the app; Change opens the any-app picker.
 */
@Composable
internal fun QuickLaunchGlassRow(
    label: String,
    installed: Boolean,
    icon: ImageBitmap?,
    onClick: () -> Unit,
    onChange: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    val primary = MaterialTheme.colorScheme.primary
    val ink = InkText
    val view = LocalView.current
    val reduce = LocalReduceMotion.current
    val leftInteraction = remember { MutableInteractionSource() }
    val leftPressed by leftInteraction.collectIsPressedAsState()
    val leftScale by animateFloatAsState(
        if (leftPressed && !reduce) 0.985f else 1f,
        tween(if (reduce) 0 else GdMotion.PRESS_MS),
        label = "quickRowPress"
    )
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.16f),
                        primary.copy(alpha = 0.11f),
                        Color.White.copy(alpha = 0.04f)
                    )
                )
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.52f),
                            Color.White.copy(alpha = 0.08f),
                            primary.copy(alpha = 0.42f),
                            Color.White.copy(alpha = 0.18f)
                        )
                    )
                ),
                shape
            )
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier
                .weight(1f)
                .scale(leftScale)
                .clip(RoundedCornerShape(14.dp))
                .clickable(
                    interactionSource = leftInteraction,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    role = Role.Button
                ) {
                    view.gdHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
                    onClick()
                }
                .semantics(mergeDescendants = true) {
                    contentDescription = if (installed) "Open $label" else "$label, not installed"
                }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(appLabel = label, icon = icon, size = 42.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    if (installed) "Quick launch · tap to open" else "Not installed · tap Change",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (installed) primary else Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        val pillShape = RoundedCornerShape(50)
        Row(
            Modifier
                .clip(pillShape)
                .background(Color.White.copy(alpha = 0.10f))
                .border(1.dp, Color.White.copy(alpha = 0.26f), pillShape)
                .clickable(role = Role.Button) {
                    view.gdHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
                    onChange()
                }
                .semantics { contentDescription = "Change quick-launch app" }
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Change",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = ink,
                maxLines = 1
            )
            Spacer(Modifier.width(4.dp))
            Canvas(Modifier.size(10.dp)) {
                val sw = 1.6.dp.toPx()
                drawLine(ink, Offset(size.width * 0.25f, size.height * 0.2f), Offset(size.width * 0.72f, size.height * 0.5f), sw, StrokeCap.Round)
                drawLine(ink, Offset(size.width * 0.72f, size.height * 0.5f), Offset(size.width * 0.25f, size.height * 0.8f), sw, StrokeCap.Round)
            }
        }
    }
}

/** Real app icon when available, otherwise a themed glass circle with the app's initial. */
@Composable
internal fun AppIcon(appLabel: String, icon: ImageBitmap?, size: Dp, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
        )
    } else {
        Box(
            modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(primary.copy(alpha = 0.85f), secondary.copy(alpha = 0.65f))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                appLabel.trim().take(1).uppercase().ifBlank { "?" },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

/** Liquid-glass any-app picker for quick launch, opened by the Change pill. */
@Composable
internal fun QuickLaunchAppPickerSheet(
    currentPackage: String,
    onPick: (packageName: String, label: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val allApps = remember(context) { QuickLaunchApps.launchables(context) }
    var query by remember { mutableStateOf("") }
    val filtered = remember(allApps, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            allApps
        } else {
            allApps.filter {
                it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
            }
        }
    }
    val primary = MaterialTheme.colorScheme.primary
    val muted = Muted
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    BackHandler(onBack = onDismiss)
    Box(
        Modifier
            .fillMaxSize()
            .imePadding()
            .testTag("quickLaunchPicker")
    ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.48f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onDismiss() }
            )
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .clip(sheetShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF14253F), Color(0xFF081426))
                        )
                    )
                    .border(
                        BorderStroke(
                            1.dp,
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.34f),
                                    Color.White.copy(alpha = 0.06f)
                                )
                            )
                        ),
                        sheetShape
                    )
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(horizontal = 16.dp)
                    .padding(top = 10.dp, bottom = 16.dp)
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f))
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "Choose quick-launch app",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = InkText
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "Opens when you press the stick down on the dash map screen. Pick any installed app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
                Spacer(Modifier.height(12.dp))
                val searchShape = RoundedCornerShape(16.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(searchShape)
                        .background(Color.White.copy(alpha = 0.07f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), searchShape)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Canvas(Modifier.size(16.dp)) {
                        val sw = 1.8.dp.toPx()
                        drawCircle(muted, size.minDimension * 0.32f, Offset(size.width * 0.42f, size.height * 0.42f), style = Stroke(sw))
                        drawLine(muted, Offset(size.width * 0.65f, size.height * 0.65f), Offset(size.width * 0.90f, size.height * 0.90f), sw, StrokeCap.Round)
                    }
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = InkText),
                        cursorBrush = SolidColor(primary),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) {
                                    Text("Search apps", style = MaterialTheme.typography.bodyMedium, color = muted)
                                }
                                inner()
                            }
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (filtered.isEmpty()) {
                    Text(
                        "No apps match \"${query.trim()}\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 330.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            val icon = remember(app.packageName) {
                                QuickLaunchApps.icon(context, app.packageName)
                            }
                            PickerAppRow(
                                app = app,
                                icon = icon,
                                selected = app.packageName == currentPackage,
                                onClick = { onPick(app.packageName, app.label) }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Spotify is the default until you pick another app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }
    }
}

@Composable
private fun PickerAppRow(
    app: LaunchableApp,
    icon: ImageBitmap?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(14.dp)
    val view = LocalView.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(shape)
            .background(if (selected) primary.copy(alpha = 0.16f) else Color.Transparent)
            .border(1.dp, if (selected) primary.copy(alpha = 0.42f) else Color.Transparent, shape)
            .clickable(role = Role.Button) {
                view.gdHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(appLabel = app.label, icon = icon, size = 34.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            app.label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = InkText,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (selected) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "Selected quick-launch app",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMusicNote(center: Offset, s: Float, color: Color) {
    val headW = s * 0.33f
    val headH = s * 0.23f
    val headC = Offset(center.x - s * 0.15f, center.y + s * 0.25f)
    rotate(-22f, pivot = headC) {
        drawOval(color, Offset(headC.x - headW / 2f, headC.y - headH / 2f), Size(headW, headH))
    }
    val stemX = center.x + s * 0.09f
    drawLine(
        color,
        Offset(stemX, center.y + s * 0.22f),
        Offset(stemX, center.y - s * 0.34f),
        s * 0.075f,
        StrokeCap.Round
    )
    val flag = Path().apply {
        moveTo(stemX, center.y - s * 0.34f)
        cubicTo(
            stemX + s * 0.26f, center.y - s * 0.22f,
            stemX + s * 0.30f, center.y - s * 0.02f,
            stemX + s * 0.14f, center.y + s * 0.10f
        )
    }
    drawPath(flag, color, style = Stroke(s * 0.075f, cap = StrokeCap.Round))
}

/**
 * Circular liquid-glass control. It shows a blurred copy of the album art that sits directly
 * beneath the button (positioned by its header coordinates), so the control refracts the cover
 * like Apple's glass buttons instead of sitting in a separate tinted panel.
 */
@Composable
private fun LiquidGlassButton(
    art: Bitmap?,
    headerWidth: Dp,
    headerHeight: Dp,
    x: Dp,
    y: Dp,
    size: Dp,
    description: String,
    strong: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    val reduce = LocalReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && !reduce) 0.92f else 1f,
        tween(if (reduce) 0 else GdMotion.PRESS_MS),
        label = "glassPress"
    )
    val primary = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.background
    Box(
        Modifier
            .offset(x = x, y = y)
            .scale(scale)
            .size(size)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                role = Role.Button
            ) {
                view.gdHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        if (art != null && !art.isRecycled) {
            Image(
                bitmap = art.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .requiredWidth(headerWidth)
                    .height(headerHeight)
                    .offset(x = -x, y = -y)
                    .blur(if (strong) 14.dp else 18.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
            )
        }
        Box(
            Modifier
                .matchParentSize()
                .background(
                    if (strong) {
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.22f),
                                primary.copy(alpha = 0.70f),
                                primary.copy(alpha = 0.86f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.16f),
                                background.copy(alpha = 0.20f),
                                background.copy(alpha = 0.40f)
                            )
                        )
                    }
                )
        )
        // Specular circular rim, drawn inside the clip so it reads as a polished glass edge.
        Canvas(Modifier.matchParentSize()) {
            val inset = 0.6.dp.toPx()
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(
                        Color.White.copy(alpha = 0.62f),
                        Color.White.copy(alpha = 0.10f),
                        Color.White.copy(alpha = 0.34f),
                        Color.White.copy(alpha = 0.10f),
                        Color.White.copy(alpha = 0.62f)
                    )
                ),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - inset * 2, this.size.height - inset * 2),
                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        content()
    }
}

/** One 24x24 downscale plus a single getPixels call feeds the pure accent extractor. */
private fun sampleCoverAccent(bitmap: Bitmap): Int {
    if (bitmap.width <= 0 || bitmap.height <= 0 || bitmap.isRecycled) return 0xFFC7C7C8.toInt()
    val n = 24
    val small = Bitmap.createScaledBitmap(bitmap, n, n, false)
    return try {
        val px = IntArray(n * n)
        small.getPixels(px, 0, n, 0, 0, n, n)
        NowPlayingAccent.fromPixels(px)
    } finally {
        if (small !== bitmap) small.recycle()
    }
}

// ================================================================== setup tab

@Composable
internal fun ShizukuCard(
    step: ShizukuStep,
    denied: Boolean,
    onAction: () -> Unit,
    onOpenShizuku: () -> Unit,
    onCheck: (() -> Unit)? = null,
    simulatorNote: Boolean = false
) {
    val guide = ShizukuBridge.guide(step, denied)
    val ready = step == ShizukuStep.READY
    CardBox {
        SectionHead(
            title = if (ready) "Shizuku helper" else "Set up Shizuku",
            subtitle = if (ready) "Creates the hidden Maps display, owns Ride Lock and answers calls"
            else "Free helper app for the hidden Maps display",
            trailing = { StatusPill(ready, offText = "Step ${step.ordinal + 1}/3") }
        )
        Spacer(Modifier.height(14.dp))
        ShizukuSteps(step)
        Spacer(Modifier.height(14.dp))
        Text(guide.title, style = MaterialTheme.typography.titleLarge, color = InkText)
        Spacer(Modifier.height(4.dp))
        Text(guide.detail, style = MaterialTheme.typography.bodyMedium, color = Muted)
        if (simulatorNote && !ready) {
            Spacer(Modifier.height(6.dp))
            Text("Simulator mode does not need Shizuku, Maps or the bike.", style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        if (!ready) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(guide.actionLabel, onAction, Modifier.weight(1f))
                if (step == ShizukuStep.PERMISSION_NEEDED) {
                    GhostButton("Open Shizuku", onOpenShizuku, Modifier.width(138.dp))
                }
            }
        }
        if (onCheck != null && !ready) {
            Spacer(Modifier.height(8.dp))
            GhostButton("Check again", onCheck, Modifier.fillMaxWidth())
        }
    }
}

/** Install -> Start -> Allow progress track shown at the top of [ShizukuCard]. */
@Composable
private fun ShizukuSteps(step: ShizukuStep) {
    val labels = listOf("Install", "Start", "Allow")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        labels.forEachIndexed { i, label ->
            val done = step.ordinal > i
            val current = step.ordinal == i
            val tint = when {
                done -> Good
                current -> MaterialTheme.colorScheme.primary
                else -> Muted
            }
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = if (done || current) 0.16f else 0.05f))
                        .border(1.dp, tint.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (done) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Good, modifier = Modifier.size(13.dp))
                    } else {
                        Text("${i + 1}", style = MaterialTheme.typography.labelSmall, color = tint)
                    }
                }
                Spacer(Modifier.width(7.dp))
                Text(label, style = MaterialTheme.typography.bodySmall, color = if (done || current) InkText else Muted)
            }
        }
    }
}

@Composable
internal fun SetupTab(
    settings: SettingsSnapshot,
    shizukuStep: ShizukuStep,
    shizukuDenied: Boolean,
    notifAccess: Boolean,
    fineLocation: Boolean,
    postNotifications: Boolean,
    phoneState: Boolean,
    answerCalls: Boolean,
    batteryExempt: Boolean,
    mapsLayersAccess: Boolean,
    onShizukuAction: () -> Unit,
    onOpenShizuku: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onRequestLocation: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestPhoneState: () -> Unit,
    onRequestAnswerCalls: () -> Unit,
    onBattery: () -> Unit,
    onForgetDash: () -> Unit,
    modifier: Modifier = Modifier,
    wide: Boolean = false
) {
    // Local drafts so a half-typed name or passphrase is never snapped back to its default mid-edit.
    var phoneNameDraft by remember { mutableStateOf(settings.phoneName) }
    var passphraseDraft by remember { mutableStateOf(settings.passphrase) }
    val leftScroll = rememberScrollState()
    val rightScroll = rememberScrollState()
    val setupLeft: @Composable () -> Unit = {
        ShizukuCard(
            step = shizukuStep,
            denied = shizukuDenied,
            onAction = onShizukuAction,
            onOpenShizuku = onOpenShizuku,
            onCheck = onRefreshShizuku,
            simulatorNote = true
        )

        CardBox {
            SectionHead("Permissions", "Only what the ride actually uses")
            Spacer(Modifier.height(14.dp))
            PermissionRow("Notification access", "Maps turns, media titles, caller names", notifAccess, "Allow", onOpenNotificationAccess)
            Spacer(Modifier.height(12.dp))
            PermissionRow("Location", "Read the dash Wi-Fi name and heading", fineLocation, "Allow", onRequestLocation)
            Spacer(Modifier.height(12.dp))
            PermissionRow("Notifications", "Show the ongoing ride notification", postNotifications, "Allow", onRequestNotifications)
            Spacer(Modifier.height(12.dp))
            PermissionRow("Phone state", "Optional call-state refinement", phoneState, "Allow", onRequestPhoneState)
            Spacer(Modifier.height(12.dp))
            PermissionRow("Answer calls", "Optional system answer fallback", answerCalls, "Allow", onRequestAnswerCalls)
            Spacer(Modifier.height(12.dp))
            PermissionRow("Battery unrestricted", "Keeps the ride alive on long days", batteryExempt, "Allow", onBattery)
            Spacer(Modifier.height(12.dp))
            PermissionRow(
                "Maps Layers shortcut",
                "Switches on Traffic & Raised buildings when you open Google Maps; never opens Maps itself",
                mapsLayersAccess,
                "Enable",
                onOpenAccessibility
            )
            if (!mapsLayersAccess) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Optional. Without it Google Maps is left untouched; turn those layers on once in Maps' own Layers menu. Android may grey out Accessibility for a sideloaded app: App info → ⋮ → Allow restricted settings, then enable TailGunner → Maps layers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
        }
    }
    val bikePane: @Composable () -> Unit = {
        CardBox {
            SectionHead("Bike & link", "The dash is the Wi-Fi access point; this app is the client")
            Spacer(Modifier.height(14.dp))
            SettingField(
                label = "Name shown on the dash",
                value = phoneNameDraft,
                onValueChange = { phoneNameDraft = it; AppSettings.setPhoneName(it) },
                placeholder = "TailGunner"
            )
            Spacer(Modifier.height(12.dp))
            SettingField(
                label = "Dash Wi-Fi passphrase",
                value = passphraseDraft,
                onValueChange = { passphraseDraft = it; AppSettings.setPassphrase(it) },
                placeholder = "12345678",
                keyboardType = KeyboardType.Password
            )
            Spacer(Modifier.height(12.dp))
            KeyValueRow("Known dash", settings.knownSsid.ifBlank { "Not paired yet" }, if (settings.knownSsid.isBlank()) Muted else Good)
            if (settings.knownSsid.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                GhostButton("Forget dash", onForgetDash, Modifier.fillMaxWidth(), contentColor = Bad)
            }
            DividerLine()
            ToggleRow(
                title = "Project Maps automatically",
                subtitle = "Move Google Maps to the dash once you start navigating in it (it never opens Maps for you), and hand it back when guidance ends",
                checked = settings.autoProject,
                onCheckedChange = { AppSettings.setAutoProject(it) }
            )
            DividerLine()
            ToggleRow(
                title = "Live view (3D heading-up)",
                subtitle = "Keep projected Maps in tilted 3D guidance; if it slips into 2D north-up, tap its compass back",
                checked = settings.liveView,
                onCheckedChange = { AppSettings.setLiveView(it) }
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "For raised 3D buildings, turn on Layers → Map details → 3D in Google Maps once, or enable the Maps Layers shortcut under Permissions.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
            DividerLine()
            ToggleRow(
                title = "Follow the dash's light/dark theme",
                subtitle = "Dash Dark turns phone night mode on; Dash Auto follows sunset and sunrise here. Your own night mode comes back when the ride ends",
                checked = settings.mapThemeSync,
                onCheckedChange = { AppSettings.setMapThemeSync(it) }
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Google Maps' navigation colours follow Maps' own setting, not phone night mode (which changes Maps' menus and browsing map). In Maps → Settings → Navigation → Color scheme, pick Automatic with Dash Auto, or Night with Dash Dark.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
            DividerLine()
            ToggleRow(
                title = "Ride Lock",
                subtitle = "Power the phone panel off after the dash is live; the power button toggles it",
                checked = settings.rideLock,
                onCheckedChange = { AppSettings.setRideLock(it) }
            )
            if (settings.rideLock) {
                Spacer(Modifier.height(6.dp))
                SliderLine(
                    label = "Lock after ${settings.rideLockDelaySec}s",
                    value = settings.rideLockDelaySec.toFloat(),
                    range = 5f..120f,
                    onChange = { AppSettings.setRideLockDelay(it.roundToInt()) }
                )
            }
        }
    }
    val streamingPane: @Composable () -> Unit = {
        CardBox {
            SectionHead("Streaming", "Lower settings run cooler and use less battery")
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                for (mode in StreamMode.entries) {
                    Chip(
                        text = mode.label,
                        selected = settings.streamMode == mode,
                        onClick = { AppSettings.setStreamMode(mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(settings.streamMode.blurb, style = MaterialTheme.typography.bodySmall, color = Muted)
            DividerLine()
            ToggleRow(
                title = "Adaptive thermal ladder",
                subtitle = "Steps frame rate and bitrate down as the battery warms up",
                checked = settings.adaptiveThermal,
                onCheckedChange = { AppSettings.setAdaptiveThermal(it) }
            )
        }
    }
    val accessibilityPane: @Composable () -> Unit = {
        CardBox {
            SectionHead("Accessibility", "Feedback that suits how you ride")
            Spacer(Modifier.height(12.dp))
            ToggleRow(
                title = "Haptic feedback",
                subtitle = "Vibrate on taps, tabs, sliders, hold-to-confirm and when a permission is granted. Turn off for a silent, still phone",
                checked = settings.haptics,
                onCheckedChange = { AppSettings.setHaptics(it) }
            )
        }
    }
    val aboutPane: @Composable () -> Unit = {
        CardBox {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(tile = 46.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("TailGunner", style = MaterialTheme.typography.titleLarge, color = InkText)
                    Text(
                        "Tripper companion · ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted
                    )
                }
                Pill("Local only", Good)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "A studio-built companion for the Royal Enfield Guerrilla 450 Tripper Dash. No accounts, no cloud, no ads and no telemetry.",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted
            )
            DividerLine()
            Label("Sources & credits")
            Spacer(Modifier.height(5.dp))
            Text(
                "Protocol notes and field research: TripperDash++ (PolyForm Noncommercial 1.0.0) and better-dash (Apache-2.0). Built with Kotlin, AndroidX, Material 3 and Shizuku; Robolectric for off-device tests.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Not affiliated with Royal Enfield, Google or Nothing.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
        }
    }
    val safetyPane: @Composable () -> Unit = {
        CardBox {
            SectionHead("Safety & scope")
            Spacer(Modifier.height(12.dp))
            Bullet("The bike link is read-only: standard K1G control packets and H.264 video. No firmware, ECU, ride-mode or vehicle-setting writes.")
            Spacer(Modifier.height(6.dp))
            Bullet("Personal, sideloaded build. Not affiliated with Royal Enfield or Google. Google Maps stays signed in to your own account.")
            Spacer(Modifier.height(6.dp))
            Bullet("A glanceable aid, not a substitute for the road. Keep your eyes up and ride within your limits.")
            Spacer(Modifier.height(6.dp))
            Bullet("Field research and protocol notes: TripperDash++ (PolyForm Noncommercial 1.0.0) and better-dash (Apache-2.0).")
            DividerLine()
            KeyValueRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            Spacer(Modifier.height(6.dp))
            KeyValueRow("Device", "${Build.MANUFACTURER} ${Build.MODEL}")
            Spacer(Modifier.height(6.dp))
            KeyValueRow("Android", "${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}")
            Spacer(Modifier.height(6.dp))
            KeyValueRow("Dash stream", "526 × 300 · H.264 · ${settings.streamMode.fps} fps")
        }
    }
    if (wide) {
        // Landscape / large-screen layout: setup checks and streaming on the left; bike/link,
        // about and safety on the right, each pane scrolling independently.
        Row(
            modifier.fillMaxSize().testTag("setupWideLayout"),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(leftScroll)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                setupLeft()
                streamingPane()
                accessibilityPane()
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rightScroll)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                bikePane()
                aboutPane()
                safetyPane()
            }
        }
    } else {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            setupLeft()
            bikePane()
            streamingPane()
            accessibilityPane()
            aboutPane()
            safetyPane()
        }
    }
}

@Composable
private fun PermissionRow(title: String, detail: String, granted: Boolean, action: String, onAction: () -> Unit) {
    val reduce = LocalReduceMotion.current
    val stateMs = if (reduce) 0 else GdMotion.STATE_MS
    val view = LocalView.current
    var wasGranted by remember { mutableStateOf(granted) }
    LaunchedEffect(granted) {
        if (granted && !wasGranted) {
            view.gdHaptic(HapticFeedbackConstants.CONFIRM)
        }
        wasGranted = granted
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(if (granted) Good else MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = InkText)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.width(92.dp).heightIn(min = 42.dp), contentAlignment = Alignment.CenterEnd) {
            AnimatedContent(
                targetState = granted,
                transitionSpec = {
                    (fadeIn(tween(stateMs)) + scaleIn(tween(stateMs), initialScale = 0.86f))
                        .togetherWith(fadeOut(tween(if (reduce) 0 else 120)))
                },
                label = "permissionState"
            ) { isGranted ->
                if (isGranted) {
                    // Calm confirmation: a quiet green label, never a filled primary-looking pill.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Dot(Good, 6)
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "Allowed",
                            style = MaterialTheme.typography.labelSmall,
                            color = Good,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Chip(
                        text = action,
                        selected = false,
                        onClick = onAction,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

// ================================================================== dash preview

private val DashGlassShape = GenericShape { size, _ ->
    addOval(
        Rect(
            center = Offset(
                size.width * (PreviewGlass.CX / PreviewGlass.FRAME_W),
                size.height * (PreviewGlass.CY / PreviewGlass.FRAME_H)
            ),
            radius = size.width * (PreviewGlass.R / PreviewGlass.FRAME_W)
        )
    )
}

/** Raw 526x300 dash frame clipped to the measured glass circle. No labels, rim or effects. */
@Composable
internal fun RoundDash(
    bitmap: Bitmap?,
    theme: DashTheme,
    modifier: Modifier = Modifier,
    liveBackdrop: Boolean = false,
    settings: SettingsSnapshot? = null,
    wallpaperItems: List<WallpaperItem> = emptyList()
) {
    // Custom wallpapers take priority over a theme film in Full mode. The service/idle renderer
    // only sets liveBackdrop for custom wallpapers when the library has a video or slideshow.
    val customSettings = if (liveBackdrop && wallpaperItems.isNotEmpty()) settings else null
    val customBackdrop = customSettings != null
    val liveStage = if (liveBackdrop && !customBackdrop && ThemeVideo.supports(theme.id)) {
        when {
            LiquidChromeArt.isTheme(theme.id) -> LiquidChromeArt.heroImage
            theme.id == "bluehour" -> BlueHourStudioArt.stageImage
            else -> ThemeStudioArt.peek(theme.id)?.stageImage
        }
    } else {
        null
    }
    val stageForGlass = liveStage.takeIf { liveBackdrop && !customBackdrop }
    val liveShown = customBackdrop || stageForGlass != null
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(PreviewGlass.FRAME_W / PreviewGlass.FRAME_H)
            // The measured glass circle overhangs the frame by 2 px left and 1 px top; the frame
            // edge clips those slivers exactly as the bike's bezel does.
            .clipToBounds()
            .clip(DashGlassShape)
            .background(Color.Black)
    ) {
        // Live preview: the published bitmap is only the clock/status overlay; the rider's own
        // wallpaper or the theme film runs underneath, clipped to the round glass.
        if (customSettings != null) {
            WallpaperBackdrop(
                items = wallpaperItems,
                settings = customSettings,
                live = true,
                modifier = Modifier.matchParentSize(),
                clip = ThemeVideoClip.RoundVisor
            )
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind { drawWallpaperScrims(Color(theme.scrim)) }
            )
        } else if (stageForGlass != null) {
            ThemeVideoBackdrop(
                theme.id,
                stageForGlass,
                Modifier.matchParentSize(),
                live = true,
                clip = ThemeVideoClip.RoundVisor
            )
        }
        if (bitmap != null && !bitmap.isRecycled) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Tripper Dash preview",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds
            )
        } else if (!liveShown) {
            // Neutral placeholder until the first frame is ready; never fake dash content.
            Box(Modifier.fillMaxSize().background(Color(theme.bgBottom)))
        }
    }
}

// ================================================================== helpers

@SuppressLint("UnspecifiedRegisterReceiverFlag")
private fun renderIdleFrame(
    renderer: DashRenderer,
    context: Context,
    theme: DashTheme,
    s: SettingsSnapshot,
    wallpaper: Bitmap?,
    wallpaperItems: List<WallpaperItem>,
    media: MediaInfo,
    albumArt: Bitmap?,
    call: CallInfo,
    nowArt: AlbumArt = AlbumArt()
): Bitmap {
    val bmp = createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    var level = -1
    var charging = false
    runCatching {
        val b = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (b != null) {
            val raw = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            if (raw >= 0) level = (raw * 100 / scale).coerceIn(0, 100)
            charging = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        }
    }
    val nowMs = System.currentTimeMillis()
    val np = NowPlayingState.snapshot(media, nowArt, s.albumArtOnDash, nowMs)
    val customLive = WallpaperPlayback.livePreview(
        wallpaperItems, s.liveDashWallpaper, s.dashMode, np.active, navigating = false
    )
    val themeLive = liveThemeBackdrop(theme, s, wallpaper, np.active)
    val liveBackdrop = customLive || themeLive
    if (themeLive && ThemeStudioArt.supports(theme.id)) {
        // Overlay-only previews skip background painting, so make sure the studio stage is in the
        // single-entry cache before the UI tries to compose its live FX backdrop (cold-start ride tab).
        runCatching { ThemeStudioArt.entry(theme.id) }
    }
    renderer.draw(
        canvas,
        DashRenderer.FrameState(
            theme = theme,
            wallpaper = wallpaper,
            focusX = s.wallpaperFocusX,
            focusY = s.wallpaperFocusY,
            zoom = s.wallpaperZoom,
            clock24h = s.clock24h,
            showDate = s.showDate,
            now = nowMs,
            linkLabel = if (s.simulator) "Simulator ready" else "Ready to connect",
            linkLive = false,
            simulator = s.simulator,
            batteryPct = level,
            charging = charging,
            media = media,
            albumArt = albumArt,
            nowPlaying = np.active,
            nowPlayingStage = np.stage,
            nowPlayingBackdrop = np.backdrop,
            nowPlayingAccent = np.accent,
            nowPlayingPaused = np.paused,
            nowPlayingProgress = np.progress,
            nowPlayingTitle = np.caption.title,
            nowPlayingArtist = np.caption.artist,
            nowPlayingTitleW = np.caption.titleW,
            nowPlayingSepW = np.caption.sepW,
            nowPlayingArtistW = np.caption.artistW,
            call = call,
            mode = s.dashMode,
            // The idle preview leaves the Full-mode background transparent when a live backdrop
            // (Liquid Chrome, a studio theme, or Blue Hour) is enabled; the preview UI paints the
            // animated backdrop underneath the overlay bitmap.
            transparentBackground = liveBackdrop
        )
    )
    return bmp
}

/**
 * True when the phone preview should layer the live theme film (one of the eleven Guerrilla 450
 * 16-second loops) under its overlay. A custom wallpaper library suppresses this path: custom
 * wallpapers are handled by [WallpaperPlayback] and [WallpaperBackdrop].
 */
private fun liveThemeBackdrop(
    theme: DashTheme,
    s: SettingsSnapshot,
    wallpaper: Bitmap?,
    nowPlaying: Boolean,
    navigating: Boolean = false
): Boolean = s.liveDashWallpaper && s.dashMode == DashMode.FULL && wallpaper == null && !nowPlaying && !navigating &&
    ThemeVideo.supports(theme.id)

private fun granted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun hasNotificationAccess(context: Context): Boolean {
    val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
    val target = ComponentName(context, DashNotificationListener::class.java)
    return enabled.split(':').mapNotNull { ComponentName.unflattenFromString(it) }.any { it == target }
}

private fun openNotificationAccess(context: Context) {
    val flags = Intent.FLAG_ACTIVITY_NEW_TASK
    runCatching {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(flags))
    }.onFailure {
        runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(flags)) }
    }
}

private fun openAccessibilitySettings(context: Context) {
    val flags = Intent.FLAG_ACTIVITY_NEW_TASK
    runCatching {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(flags))
    }.onFailure {
        runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(flags)) }
    }
}

private fun openShizuku(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage(ShizukuBridge.PACKAGE)
    if (launch != null) {
        runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        return
    }
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, "https://shizuku.rikka.app/download/".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

// Personal sideloaded app: the battery-optimisation exemption keeps the ride service streaming
// with the phone locked in a pocket. The Play Store policy behind this lint check does not apply.
@SuppressLint("BatteryLife")
private fun requestBatteryExemption(context: Context) {
    val pm = context.getSystemService(PowerManager::class.java)
    if (pm?.isIgnoringBatteryOptimizations(context.packageName) == true) return
    val flags = Intent.FLAG_ACTIVITY_NEW_TASK
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${context.packageName}".toUri())
                .addFlags(flags)
        )
    }.onFailure {
        runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(flags)) }
    }
}
