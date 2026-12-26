package com.mineogo.jidutool

import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.view.Choreographer
import android.view.Display
import android.view.WindowManager
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.rememberGraphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.net.URI
import java.nio.charset.StandardCharsets
import kotlin.math.abs
import kotlin.math.roundToInt

class Entry : ComponentActivity() {
    private var appStateRef: JiduState? = null
    private var lastFrameNs: Long = 0L
    private var frameMonitorRunning: Boolean = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!frameMonitorRunning) return
            if (lastFrameNs != 0L) {
                val dtMs = (frameTimeNanos - lastFrameNs) / 1_000_000f
                MotionSystem.recordFrameDurationMs(dtMs)
            }
            lastFrameNs = frameTimeNanos
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun enableHighRefreshRate() {
        val disp: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        }
        disp?.let { d ->
            val cur = d.mode
            var bestId = cur.modeId
            var maxHz = cur.refreshRate
            for (m in d.supportedModes) {
                if (m.physicalWidth == cur.physicalWidth && m.physicalHeight == cur.physicalHeight && m.refreshRate > maxHz) {
                    maxHz = m.refreshRate
                    bestId = m.modeId
                }
            }
            if (bestId != cur.modeId) {
                val lp = window.attributes
                lp.preferredDisplayModeId = bestId
                window.attributes = lp
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enableHighRefreshRate()
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        MotionSystem.syncPreferences(this)
        val prefs = getSharedPreferences("jidu_prefs", MODE_PRIVATE)
        Lamp.sshPassword = prefs.getString("ssh_password", "") ?: ""
        setContent {
            val sfFont = remember { FontFamily(Font(R.font.sf)) }
            val baseTypo = MaterialTheme.typography
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = ThemeTokens.FiberBlue,
                    secondary = ThemeTokens.SignalCyan,
                    tertiary = ThemeTokens.RootGreen,
                    background = ThemeTokens.BgRoot,
                    surface = ThemeTokens.Surface1,
                    surfaceVariant = ThemeTokens.Surface2,
                    onBackground = ThemeTokens.InkPrimary,
                    onSurface = ThemeTokens.InkPrimary,
                    onPrimary = Color.White
                ),
                typography = baseTypo.copy(
                    displayLarge = baseTypo.displayLarge.copy(fontFamily = sfFont),
                    headlineLarge = baseTypo.headlineLarge.copy(fontFamily = sfFont),
                    titleLarge = baseTypo.titleLarge.copy(fontFamily = sfFont),
                    titleMedium = baseTypo.titleMedium.copy(fontFamily = sfFont),
                    bodyLarge = baseTypo.bodyLarge.copy(fontFamily = sfFont),
                    bodyMedium = baseTypo.bodyMedium.copy(fontFamily = sfFont),
                    labelLarge = baseTypo.labelLarge.copy(fontFamily = sfFont),
                    labelMedium = baseTypo.labelMedium.copy(fontFamily = sfFont),
                    labelSmall = baseTypo.labelSmall.copy(fontFamily = sfFont)
                )
            ) {
                val appState = remember { JiduState(this@Entry, prefs).also { appStateRef = it } }
                JiduRootShell(
                    state = appState,
                    sfFont = sfFont,
                    onResumeFrameMonitor = {
                        if (!frameMonitorRunning) {
                            frameMonitorRunning = true
                            lastFrameNs = 0L
                            Choreographer.getInstance().postFrameCallback(frameCallback)
                        }
                    },
                    onPauseFrameMonitor = {
                        frameMonitorRunning = false
                        Choreographer.getInstance().removeFrameCallback(frameCallback)
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        frameMonitorRunning = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        appStateRef?.dispose()
        appStateRef = null
        super.onDestroy()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JiduRootShell(
    state: JiduState,
    sfFont: FontFamily,
    onResumeFrameMonitor: () -> Unit,
    onPauseFrameMonitor: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 5 })
    val tabHistory = remember { mutableStateListOf<Int>() }
    var lastRecordedTab by remember { mutableIntStateOf(0) }

    val homeScroll = rememberLazyListState()
    val netScroll = rememberLazyListState()
    val fmScroll = rememberLazyListState()
    val ctrlScroll = rememberLazyListState()

    val contentLayer = rememberGraphicsLayer()
    val backProgress = remember { mutableFloatStateOf(0f) }
    var dockEntered by remember { mutableStateOf(false) }
    var reselectTick by remember { mutableStateOf(-1 to 0) }
    val pagerVelocity = remember { mutableFloatStateOf(0f) }

    DisposableEffect(state.activity) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    state.isAppForeground = true
                    MotionSystem.syncPreferences(state.activity)
                    onResumeFrameMonitor()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    state.isAppForeground = false
                    onPauseFrameMonitor()
                }
                else -> {}
            }
        }
        state.activity.lifecycle.addObserver(observer)
        onDispose {
            state.activity.lifecycle.removeObserver(observer)
            onPauseFrameMonitor()
        }
    }

    LaunchedEffect(Unit) {
        dockEntered = true
        if (state.isJailbroken) state.verify()
    }

    LaunchedEffect(pagerState) {
        var prev = pagerState.currentPage + pagerState.currentPageOffsetFraction
        var lastMoveMs = 0L
        snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction }
            .collect { frac ->
                val d = abs(frac - prev)
                prev = frac
                if (d > 0.0005f) {
                    val v = (d * 11f).coerceIn(0f, 1f)
                    pagerVelocity.floatValue = v
                    lastMoveMs = System.currentTimeMillis()
                }
                if (pagerState.currentPageOffsetFraction == 0f || System.currentTimeMillis() - lastMoveMs > 45L) {
                    pagerVelocity.floatValue = 0f
                }
            }
    }

    LaunchedEffect(pagerState.isScrollInProgress) {
        if (!pagerState.isScrollInProgress) pagerVelocity.floatValue = 0f
    }

    LaunchedEffect(pagerState.currentPage) {
        val cur = pagerState.currentPage
        if (cur != lastRecordedTab) {
            if (tabHistory.lastOrNull() != lastRecordedTab) tabHistory.add(lastRecordedTab)
            if (tabHistory.size > 12) tabHistory.removeAt(0)
            lastRecordedTab = cur
        }
        delay(80)
        if (cur == 2) {
            if (state.devices.isEmpty() && !state.loadingDevices) state.loadDevices()
            if (state.fwRules.isEmpty() && !state.loadingFw) state.loadFwAndRedir()
        }
        if (cur == 3 && state.fmEntries.isEmpty() && !state.loadingFiles) {
            state.loadDir(state.fmPath)
        }
    }

    LaunchedEffect(pagerState.currentPage, state.isVerified, state.isAppForeground, state.telemetryPaused) {
        while (pagerState.currentPage == 0 && state.isVerified && state.isAppForeground && !state.telemetryPaused) {
            state.fetchTelemetryOnce()
            delay(2500)
        }
    }

    LaunchedEffect(state.banner) {
        if (state.banner != null) {
            delay(2400)
            state.banner = null
        }
    }

    PredictiveBackHandler(enabled = pagerState.currentPage != 0 || tabHistory.isNotEmpty()) { flow: Flow<BackEventCompat> ->
        try {
            flow.collect { ev -> backProgress.floatValue = ev.progress }
            backProgress.floatValue = 0f
            val prev = if (tabHistory.isNotEmpty()) tabHistory.removeAt(tabHistory.lastIndex) else 0
            lastRecordedTab = prev
            pagerState.animateScrollToPage(prev, animationSpec = MotionSystem.spatialSpring())
        } catch (e: CancellationException) {
            backProgress.floatValue = 0f
            throw e
        }
    }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val botInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeVisible = WindowInsets.isImeVisible
    val contentTop = topInset + 68.dp
    val contentBottom = if (imeVisible) 16.dp else (botInset + 88.dp)

    val activeScrollOffset by remember {
        derivedStateOf {
            val active = when (pagerState.currentPage) {
                0 -> homeScroll
                2 -> netScroll
                3 -> fmScroll
                4 -> ctrlScroll
                else -> homeScroll
            }
            if (active.firstVisibleItemIndex == 0) -(active.firstVisibleItemScrollOffset * 0.05f).coerceAtMost(12f) else -12f
        }
    }

    val sectionNames = remember { listOf("Overview", "Terminal", "Network", "Files", "Controls") }
    val dockIcons = remember {
        listOf(
            Icons.Rounded.Bolt,
            Icons.Rounded.Terminal,
            Icons.Rounded.Wifi,
            Icons.Rounded.Folder,
            Icons.Rounded.Tune
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(ThemeTokens.BgRoot)) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pagerState,
                snapAnimationSpec = MotionSystem.spatialSpring()
            ),
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (size.width >= 1f && size.height >= 1f) {
                        contentLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(contentLayer)
                    } else {
                        drawContent()
                    }
                }
                .graphicsLayer {
                    val bp = backProgress.floatValue
                    if (bp > 0f && !MotionSystem.reducedMotion) {
                        val s = 1f - bp * 0.055f
                        scaleX = s
                        scaleY = s
                        translationX = bp * 32.dp.toPx()
                    }
                }
        ) { page ->
            val isActive = pagerState.currentPage == page && state.isAppForeground
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (!MotionSystem.reducedMotion) {
                            val off = abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                            val s = 1f - off * 0.022f
                            scaleX = s
                            scaleY = s
                            alpha = 1f - off * 0.14f
                        }
                    }
                    .directionalMotionBlur(
                        velocityXProvider = { pagerVelocity.floatValue * 0.75f },
                        maxDp = 5f
                    )
            ) {
                when (page) {
                    0 -> OverviewScreen(state, homeScroll, isActive, contentTop, contentBottom)
                    1 -> TerminalScreen(state, isActive, contentTop, contentBottom)
                    2 -> NetworkScreen(state, netScroll, isActive, contentTop, contentBottom)
                    3 -> FilesScreen(state, fmScroll, isActive, contentTop, contentBottom)
                    else -> ControlsScreen(state, ctrlScroll, isActive, contentTop, contentBottom)
                }
            }
        }

        TopAtmosphericEdge(
            topInset = topInset,
            contentLayer = contentLayer,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .height(54.dp)
                .padding(horizontal = 16.dp)
                .graphicsLayer { translationY = activeScrollOffset * 0.25f },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = sectionNames[pagerState.currentPage],
                    transitionSpec = {
                        (slideInVertically(MotionSystem.spatialSpring()) { it / 2 } + fadeIn(tween(150)) + scaleIn(initialScale = 0.94f)) togetherWith
                            (slideOutVertically(tween(130)) { -it / 2 } + fadeOut(tween(120)) + scaleOut(targetScale = 0.96f))
                    },
                    label = "hdrTitle"
                ) { label ->
                    Text(
                        text = label,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp,
                        color = ThemeTokens.InkPrimary,
                        fontFamily = sfFont
                    )
                }
            }
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .shadow(8.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(ThemeTokens.Surface2)
                    .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(18.dp))
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 32.dp, height = 28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { state.verify() },
                    contentAlignment = Alignment.Center
                ) {
                    PulseStatusDot(
                        color = if (state.isVerified) ThemeTokens.RootGreen else if (state.verifying || state.isJailbroken) ThemeTokens.WarmAmber else ThemeTokens.SystemRed,
                        active = state.isAppForeground && (state.isVerified || state.verifying)
                    )
                }
                val st = state.updateState
                Box(
                    modifier = Modifier
                        .size(width = 32.dp, height = 28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (st is UpdateState.Ready) state.installApk(st.file)
                            else state.checkAndDownloadUpdate()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (st is UpdateState.Checking || st is UpdateState.Downloading) {
                        CircularProgressIndicator(color = ThemeTokens.FiberBlue, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Updates",
                            tint = if (st is UpdateState.Ready) ThemeTokens.RootGreen else ThemeTokens.InkPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = state.banner != null,
            enter = slideInVertically(MotionSystem.bouncySpring()) { -it } + fadeIn(tween(150)),
            exit = slideOutVertically(tween(140)) { -it } + fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 10.dp)
        ) {
            state.banner?.let { msg ->
                Row(
                    modifier = Modifier
                        .shadow(12.dp, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .background(ThemeTokens.Surface2)
                        .border(0.8.dp, ThemeTokens.BorderStrong, RoundedCornerShape(18.dp))
                        .clickable { state.banner = null }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (msg.isSuccess) {
                        SuccessCheckStroke(color = msg.color, modifier = Modifier.size(15.dp))
                    } else {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(msg.color))
                    }
                    Text(msg.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
                }
            }
        }

        FloatingDockBar(
            icons = dockIcons,
            currentPage = pagerState.currentPage,
            pageFractionProvider = { (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 4f) },
            dragVelocityProvider = { pagerVelocity.floatValue },
            visible = dockEntered && !imeVisible && !state.termExpanded,
            reselectTick = reselectTick,
            contentLayer = contentLayer,
            onSelect = { idx ->
                if (pagerState.currentPage == idx) {
                    reselectTick = idx to (reselectTick.second + 1)
                    scope.launch {
                        when (idx) {
                            0 -> homeScroll.animateScrollToItem(0)
                            2 -> netScroll.animateScrollToItem(0)
                            3 -> fmScroll.animateScrollToItem(0)
                            4 -> ctrlScroll.animateScrollToItem(0)
                        }
                    }
                } else {
                    scope.launch {
                        pagerState.animateScrollToPage(idx, animationSpec = MotionSystem.spatialSpring())
                    }
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    JiduOverlayHost(
        visible = state.sshPassPrompt,
        asBottomSheet = false,
        onDismiss = { state.sshPassPrompt = false }
    ) {
        var sshShake by remember { mutableIntStateOf(0) }
        Text("SSH Password Required", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
        JiduField(label = "Root password", value = state.sshPassDraft, onValueChange = { state.sshPassDraft = it }, isPassword = true, shakeTrigger = sshShake)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            JiduPillButton(label = "Cancel", tint = ThemeTokens.InkMuted, onClick = { state.sshPassPrompt = false })
            Spacer(Modifier.width(8.dp))
            JiduPillButton(
                label = "Connect",
                tint = ThemeTokens.FiberBlue,
                accentFill = true,
                onClick = {
                    if (state.sshPassDraft.isEmpty()) { sshShake += 1; return@JiduPillButton }
                    Lamp.sshPassword = state.sshPassDraft
                    state.prefs.edit().putString("ssh_password", state.sshPassDraft).apply()
                    state.sshPassPrompt = false
                    state.verify()
                }
            )
        }
    }

    JiduOverlayHost(
        visible = state.speedTarget != null,
        asBottomSheet = true,
        onDismiss = { state.speedTarget = null }
    ) {
        state.speedTarget?.let { dev ->
            val rates = listOf("Unlimited" to "0", "1 Mbps" to "125kb/s", "5 Mbps" to "625kb/s", "10 Mbps" to "1250kb/s", "25 Mbps" to "3125kb/s")
            Text("Limit Speed • ${dev.name}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
            rates.forEach { (lbl, rate) ->
                JiduPillButton(
                    label = lbl,
                    tint = if (rate == "0") ThemeTokens.RootGreen else ThemeTokens.WarmAmber,
                    accentFill = true,
                    onClick = {
                        val ip = dev.ip.replace(Regex("[^0-9.]"), "")
                        val clean = "iptables -D FORWARD -d $ip -m hashlimit --hashlimit-name jidu_${ip.replace(".", "_")} --hashlimit-above 1kb/s --hashlimit-mode dstip -j ACCEPT 2>/dev/null || true; iptables -D FORWARD -d $ip -j DROP 2>/dev/null || true; "
                        val apply = if (rate == "0") "echo cleared" else "iptables -I FORWARD 1 -d $ip -j DROP && iptables -I FORWARD 1 -d $ip -m hashlimit --hashlimit-name jidu_${ip.replace(".", "_")} --hashlimit-above $rate --hashlimit-mode dstip -j ACCEPT 2>&1"
                        state.runIo {
                            try {
                                val res = Lamp.ssh(state.targetHost, clean + apply)
                                state.activity.runOnUiThread {
                                    state.netOut = res.ifEmpty { "Applied $lbl" }
                                    state.showBanner("${dev.name} limit: $lbl", ThemeTokens.RootGreen)
                                }
                            } catch (_: Exception) {}
                        }
                        state.speedTarget = null
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                JiduPillButton(label = "Close", tint = ThemeTokens.InkMuted, onClick = { state.speedTarget = null })
            }
        }
    }

    JiduOverlayHost(
        visible = state.detailDevice != null,
        asBottomSheet = true,
        onDismiss = { state.detailDevice = null }
    ) {
        state.detailDevice?.let { dev ->
            Text(dev.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("IP Address", fontSize = 12.sp, color = ThemeTokens.InkMuted)
                Text(dev.ip, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = ThemeTokens.InkPrimary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("MAC Address", fontSize = 12.sp, color = ThemeTokens.InkMuted)
                Text(dev.mac, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = ThemeTokens.InkPrimary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("History", fontSize = 12.sp, color = ThemeTokens.InkMuted)
                Text(state.deviceHistory[dev.mac] ?: "Active", fontSize = 12.sp, color = ThemeTokens.InkPrimary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JiduPillButton(
                    label = "Speed Limit",
                    tint = ThemeTokens.WarmAmber,
                    accentFill = true,
                    onClick = {
                        state.detailDevice = null
                        state.speedTarget = dev
                    },
                    modifier = Modifier.weight(1f)
                )
                JiduPillButton(
                    label = "Copy MAC",
                    tint = ThemeTokens.FiberBlue,
                    onClick = { state.copyText("mac", dev.mac, "Copied MAC ${dev.mac}") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    JiduOverlayHost(
        visible = state.showBlockDialog,
        asBottomSheet = true,
        onDismiss = { state.showBlockDialog = false }
    ) {
        var ip by remember { mutableStateOf("") }
        var port by remember { mutableStateOf("") }
        var blkShake by remember { mutableIntStateOf(0) }
        Text("Block IP / Port", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
        JiduField(label = "IP Address", value = ip, onValueChange = { ip = it }, placeholder = "192.168.31.50", shakeTrigger = blkShake)
        JiduField(label = "Port (optional)", value = port, onValueChange = { port = it }, placeholder = "443")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            JiduPillButton(label = "Cancel", tint = ThemeTokens.InkMuted, onClick = { state.showBlockDialog = false })
            Spacer(Modifier.width(8.dp))
            JiduPillButton(
                label = "Block",
                tint = ThemeTokens.SystemRed,
                accentFill = true,
                onClick = {
                    val sIp = ip.replace(Regex("[^0-9./]"), "")
                    val sPt = port.replace(Regex("[^0-9]"), "")
                    if (sIp.isEmpty()) { blkShake += 1; return@JiduPillButton }
                    val cmd = if (sPt.isEmpty()) "iptables -I FORWARD 1 -d $sIp -j DROP 2>&1" else "iptables -I FORWARD 1 -d $sIp -p tcp --dport $sPt -j DROP 2>&1"
                    state.runIo {
                        try {
                            Lamp.ssh(state.targetHost, cmd)
                            state.loadFwAndRedir()
                            state.showBanner("Blocked $sIp", ThemeTokens.SystemRed)
                        } catch (_: Exception) {}
                    }
                    state.showBlockDialog = false
                }
            )
        }
    }

    JiduOverlayHost(
        visible = state.showFwdDialog,
        asBottomSheet = true,
        onDismiss = { state.showFwdDialog = false }
    ) {
        var ep by remember { mutableStateOf("") }
        var ii by remember { mutableStateOf("") }
        var ip by remember { mutableStateOf("") }
        var fwdShake by remember { mutableIntStateOf(0) }
        Text("Add Port Forward (TCP)", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
        JiduField(label = "External port", value = ep, onValueChange = { ep = it }, placeholder = "8080", shakeTrigger = fwdShake)
        JiduField(label = "Internal IP", value = ii, onValueChange = { ii = it }, placeholder = "192.168.31.100", shakeTrigger = fwdShake)
        JiduField(label = "Internal port", value = ip, onValueChange = { ip = it }, placeholder = "80", shakeTrigger = fwdShake)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            JiduPillButton(label = "Cancel", tint = ThemeTokens.InkMuted, onClick = { state.showFwdDialog = false })
            Spacer(Modifier.width(8.dp))
            JiduPillButton(
                label = "Add",
                tint = ThemeTokens.FiberBlue,
                accentFill = true,
                onClick = {
                    if (ep.isBlank() || ii.isBlank() || ip.isBlank()) { fwdShake += 1; return@JiduPillButton }
                    val cmd = "uci add firewall redirect >/dev/null && uci set firewall.@redirect[-1].src='wan' && uci set firewall.@redirect[-1].proto='tcp' && uci set firewall.@redirect[-1].src_dport='$ep' && uci set firewall.@redirect[-1].dest='lan' && uci set firewall.@redirect[-1].dest_ip='$ii' && uci set firewall.@redirect[-1].dest_port='$ip' && uci set firewall.@redirect[-1].target='DNAT' && uci commit firewall && /etc/init.d/firewall reload 2>&1"
                    state.runIo {
                        try {
                            val r = Lamp.ssh(state.targetHost, cmd)
                            state.activity.runOnUiThread { state.netOut = r.ifEmpty { "Added" } }
                            state.showBanner("Forward $ep -> $ii:$ip added", ThemeTokens.RootGreen)
                        } catch (_: Exception) {}
                    }
                    state.showFwdDialog = false
                }
            )
        }
    }

    JiduOverlayHost(
        visible = state.showRedirDialog,
        asBottomSheet = true,
        onDismiss = { state.showRedirDialog = false }
    ) {
        var src by remember { mutableStateOf("ALL") }
        var sp by remember { mutableStateOf("80") }
        var dst by remember { mutableStateOf("") }
        var redirShake by remember { mutableIntStateOf(0) }
        Text("Add Traffic Redirect", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
        JiduField(label = "ALL or device IP", value = src, onValueChange = { src = it }, placeholder = "ALL")
        JiduField(label = "Source port (80/53/443)", value = sp, onValueChange = { sp = it }, placeholder = "80")
        JiduField(label = "URL or IP:port", value = dst, onValueChange = { dst = it }, placeholder = "https://example.com", shakeTrigger = redirShake)
        Text("HTTPS (443) redirects show a TLS warning unless the destination serves a trusted cert.", fontSize = 11.sp, color = ThemeTokens.WarmAmber)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            JiduPillButton(label = "Cancel", tint = ThemeTokens.InkMuted, onClick = { state.showRedirDialog = false })
            Spacer(Modifier.width(8.dp))
            JiduPillButton(
                label = "Apply",
                tint = ThemeTokens.WarmAmber,
                accentFill = true,
                onClick = {
                    val raw = dst.trim()
                    if (raw.isEmpty()) { redirShake += 1; return@JiduPillButton }
                    val match = if (src.trim().equals("ALL", true)) "-i br-lan" else "-s ${src.replace(Regex("[^0-9.]"), "")}"
                    state.runIo {
                        try {
                            var h = raw; var p = sp
                            if (raw.startsWith("http://") || raw.startsWith("https://")) {
                                val u = URI(raw)
                                h = u.host ?: raw
                                p = if (u.port > 0) u.port.toString() else if (raw.startsWith("https://")) "443" else "80"
                            } else if (raw.contains(":")) {
                                h = raw.substringBeforeLast(":")
                                p = raw.substringAfterLast(":")
                            }
                            var ip = h
                            if (!ip.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$"))) {
                                ip = Lamp.ssh(state.targetHost, "nslookup '$h' 2>/dev/null | grep -oE '([0-9]{1,3}\\.){3}[0-9]{1,3}' | tail -n 1").trim()
                            }
                            if (ip.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$"))) {
                                val res = Lamp.ssh(state.targetHost, "iptables -t nat -I PREROUTING 1 $match -p tcp --dport $sp -j DNAT --to-destination $ip:$p 2>&1; iptables -t nat -C POSTROUTING -d $ip -j MASQUERADE 2>/dev/null || iptables -t nat -A POSTROUTING -d $ip -j MASQUERADE 2>&1")
                                state.activity.runOnUiThread {
                                    state.netOut = res.ifEmpty { "Redirect -> $ip:$p" }
                                    state.loadFwAndRedir()
                                    state.showBanner("Redirect applied -> $ip:$p", ThemeTokens.RootGreen)
                                }
                            } else {
                                state.activity.runOnUiThread {
                                    state.netOut = "Could not resolve $h"
                                    state.showBanner("Could not resolve $h", ThemeTokens.SystemRed, false)
                                }
                            }
                        } catch (e: Exception) {
                            state.activity.runOnUiThread { state.netOut = "[err] ${e.message}" }
                        }
                    }
                    state.showRedirDialog = false
                }
            )
        }
    }

    JiduOverlayHost(
        visible = state.pendingDeleteFw != null,
        asBottomSheet = false,
        onDismiss = { state.pendingDeleteFw = null }
    ) {
        state.pendingDeleteFw?.let { (isNat, rule) ->
            Text("Delete Firewall Rule?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
            Text(rule, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = ThemeTokens.InkMuted)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                JiduPillButton(label = "Cancel", tint = ThemeTokens.InkMuted, onClick = { state.pendingDeleteFw = null })
                Spacer(Modifier.width(8.dp))
                JiduPillButton(
                    label = "Delete",
                    tint = ThemeTokens.SystemRed,
                    accentFill = true,
                    onClick = {
                        state.deleteRuleConfirmed(isNat, rule)
                        state.pendingDeleteFw = null
                    }
                )
            }
        }
    }

    JiduOverlayHost(
        visible = state.editingFile != null,
        asBottomSheet = false,
        onDismiss = { state.editingFile = null }
    ) {
        state.editingFile?.let { (path, initial) ->
            var text by remember(path) { mutableStateOf(initial) }
            Text(path, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ThemeTokens.ConsoleSurface)
                    .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    textStyle = TextStyle(color = ThemeTokens.InkPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(ThemeTokens.FiberBlue),
                    modifier = Modifier.fillMaxSize()
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                JiduPillButton(label = "Close", tint = ThemeTokens.InkMuted, onClick = { state.editingFile = null })
                Spacer(Modifier.width(8.dp))
                JiduPillButton(
                    label = "Save",
                    tint = ThemeTokens.FiberBlue,
                    accentFill = true,
                    onClick = {
                        val b64 = Base64.encodeToString(text.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                        val safe = path.replace("'", "'\\''")
                        state.runIo {
                            try {
                                Lamp.ssh(state.targetHost, "echo '$b64' | base64 -d > '$safe' 2>&1")
                                state.loadDir(state.fmPath)
                                state.showBanner("Saved $path", ThemeTokens.RootGreen)
                            } catch (_: Exception) {}
                        }
                        state.editingFile = null
                    }
                )
            }
        }
    }

    JiduOverlayHost(
        visible = state.propsEntry != null,
        asBottomSheet = true,
        onDismiss = { state.propsEntry = null }
    ) {
        state.propsEntry?.let { entry ->
            Text("Properties • ${entry.name}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Path", fontSize = 12.sp, color = ThemeTokens.InkMuted)
                Text(entry.path, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = ThemeTokens.InkPrimary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Size", fontSize = 12.sp, color = ThemeTokens.InkMuted)
                Text(if (entry.isDir) "Directory" else fmtBytes(entry.sizeBytes), fontSize = 12.sp, color = ThemeTokens.InkPrimary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Permissions", fontSize = 12.sp, color = ThemeTokens.InkMuted)
                Text(entry.perms, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = ThemeTokens.InkPrimary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Owner", fontSize = 12.sp, color = ThemeTokens.InkMuted)
                Text(entry.owner, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = ThemeTokens.InkPrimary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Modified", fontSize = 12.sp, color = ThemeTokens.InkMuted)
                Text(entry.modified, fontSize = 12.sp, color = ThemeTokens.InkPrimary)
            }
            JiduPillButton(
                label = "Copy Full Path",
                tint = ThemeTokens.FiberBlue,
                accentFill = true,
                onClick = {
                    state.copyText("fpath", entry.path, "Copied ${entry.path}")
                    state.propsEntry = null
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    JiduOverlayHost(
        visible = state.confirmReboot,
        asBottomSheet = false,
        onDismiss = { state.confirmReboot = false }
    ) {
        Text("Reboot Router?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
        Text("Active Wi-Fi and SSH sessions will disconnect briefly while the router restarts.", fontSize = 12.sp, color = ThemeTokens.InkMuted)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            JiduPillButton(label = "Cancel", tint = ThemeTokens.InkMuted, onClick = { state.confirmReboot = false })
            Spacer(Modifier.width(8.dp))
            JiduPillButton(
                label = "Reboot",
                tint = ThemeTokens.SystemRed,
                accentFill = true,
                onClick = {
                    state.confirmReboot = false
                    state.runServiceOp("Reboot Router", "reboot")
                }
            )
        }
    }

    JiduOverlayHost(
        visible = state.showRootPwDialog,
        asBottomSheet = false,
        onDismiss = { state.showRootPwDialog = false }
    ) {
        var pw by remember { mutableStateOf("") }
        var pwShake by remember { mutableIntStateOf(0) }
        Text("Set Root Password", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
        JiduField(label = "New password", value = pw, onValueChange = { pw = it }, isPassword = true, shakeTrigger = pwShake)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            JiduPillButton(label = "Cancel", tint = ThemeTokens.InkMuted, onClick = { state.showRootPwDialog = false })
            Spacer(Modifier.width(8.dp))
            JiduPillButton(
                label = "Set",
                tint = ThemeTokens.FiberBlue,
                accentFill = true,
                onClick = {
                    if (pw.isEmpty()) { pwShake += 1; return@JiduPillButton }
                    val safe = pw.replace("'", "'\\''")
                    state.runIo {
                        try {
                            val r = Lamp.ssh(state.targetHost, "printf '%s\\n%s\\n' '$safe' '$safe' | passwd root 2>&1")
                            state.activity.runOnUiThread {
                                state.svcOut = r.ifEmpty { "Password updated" }
                                state.showBanner("Root password updated", ThemeTokens.RootGreen)
                            }
                        } catch (_: Exception) {}
                    }
                    state.showRootPwDialog = false
                }
            )
        }
    }

    val upd = state.updateState
    JiduOverlayHost(
        visible = upd is UpdateState.Downloading || upd is UpdateState.Ready || upd is UpdateState.Failed,
        asBottomSheet = false,
        onDismiss = {
            if (upd is UpdateState.Downloading) state.updateCancelled = true
            else state.updateState = UpdateState.Idle
        }
    ) {
        when (upd) {
            is UpdateState.Downloading -> {
                Text("Downloading ${upd.tag}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
                JiduLinearProgress(progress = upd.progress, accent = ThemeTokens.FiberBlue, height = 8.dp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (upd.total > 0L) "${fmtBytes(upd.downloaded)} / ${fmtBytes(upd.total)}" else fmtBytes(upd.downloaded),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = ThemeTokens.InkMuted
                    )
                    Text(
                        text = "${(upd.progress * 100f).roundToInt()}%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ThemeTokens.FiberBlue
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    JiduPillButton(label = "Cancel", tint = ThemeTokens.SystemRed, onClick = { state.updateCancelled = true })
                }
            }
            is UpdateState.Ready -> {
                Text("Update Ready (${upd.tag})", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
                Text("The signed APK finished downloading and is ready to install.", fontSize = 13.sp, color = ThemeTokens.InkMuted)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    JiduPillButton(label = "Later", tint = ThemeTokens.InkMuted, onClick = { state.updateState = UpdateState.Idle })
                    Spacer(Modifier.width(8.dp))
                    JiduPillButton(label = "Install", tint = ThemeTokens.RootGreen, accentFill = true, onClick = { state.installApk(upd.file) })
                }
            }
            is UpdateState.Failed -> {
                Text("Update Error", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.SystemRed)
                Text(upd.message, fontSize = 12.sp, color = ThemeTokens.InkMuted)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    JiduPillButton(label = "Dismiss", tint = ThemeTokens.InkMuted, onClick = { state.updateState = UpdateState.Idle })
                    Spacer(Modifier.width(8.dp))
                    JiduPillButton(label = "Retry", tint = ThemeTokens.FiberBlue, accentFill = true, onClick = { state.checkAndDownloadUpdate() })
                }
            }
            else -> {}
        }
    }
}
