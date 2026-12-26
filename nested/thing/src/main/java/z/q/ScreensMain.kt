package com.mineogo.jidutool

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private val KnownCmds = listOf(
    "uname -a",
    "uptime",
    "free -m",
    "df -h",
    "ps",
    "ls -la /etc/config",
    "logread | tail -n 40",
    "dmesg | tail -n 40",
    "uci show wireless",
    "uci show network",
    "iptables -S FORWARD",
    "iptables -t nat -S PREROUTING",
    "cat /tmp/dhcp.leases",
    "cat /proc/net/dev",
    "/etc/init.d/idu-ssh status",
    "/etc/init.d/dnsmasq restart"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OverviewScreen(
    state: JiduState,
    listState: LazyListState,
    isActiveTab: Boolean,
    topPad: Dp,
    bottomPad: Dp
) {
    var connDetailsOpen by remember { mutableStateOf(false) }
    var customizeOpen by remember { mutableStateOf(false) }
    var jailbreakShake by remember { mutableIntStateOf(0) }
    var logExpanded by remember { mutableStateOf(false) }
    var copyAck by remember { mutableStateOf(false) }
    val logScroll = rememberScrollState()
    var sessionSec by remember { mutableLongStateOf(0L) }

    LaunchedEffect(state.isVerified, state.connectedSinceMs, isActiveTab) {
        while (state.isVerified && state.connectedSinceMs > 0L && isActiveTab) {
            sessionSec = ((System.currentTimeMillis() - state.connectedSinceMs) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }
    LaunchedEffect(state.logs.size) {
        if (isActiveTab) logScroll.animateScrollTo(logScroll.maxValue)
    }
    LaunchedEffect(copyAck) {
        if (copyAck) {
            delay(1500)
            copyAck = false
        }
    }

    PullToRefreshBox(
        isRefreshing = state.refreshingOverview,
        onRefresh = { state.verify(fromPull = true) },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = topPad, bottom = bottomPad),
            verticalArrangement = Arrangement.spacedBy(if (state.compactDashboard) 9.dp else 12.dp)
        ) {
            item(key = "dash_toolbar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        JiduPillButton(
                            label = if (state.compactDashboard) "Standard" else "Compact",
                            icon = Icons.Rounded.Compress,
                            tint = if (state.compactDashboard) ThemeTokens.FiberBlue else ThemeTokens.InkMuted,
                            accentFill = state.compactDashboard,
                            onClick = {
                                state.compactDashboard = !state.compactDashboard
                                state.saveDashPrefs()
                            }
                        )
                        JiduPillButton(
                            label = "Widgets",
                            icon = Icons.Rounded.DashboardCustomize,
                            tint = if (customizeOpen) ThemeTokens.FiberBlue else ThemeTokens.InkMuted,
                            accentFill = customizeOpen,
                            onClick = { customizeOpen = !customizeOpen }
                        )
                    }
                    JiduIconButton(
                        icon = Icons.Rounded.Refresh,
                        tint = ThemeTokens.FiberBlue,
                        spinning = isActiveTab && (state.verifying || state.refreshingOverview),
                        onClick = { state.verify(fromPull = true) }
                    )
                }
                AnimatedVisibility(
                    visible = customizeOpen,
                    enter = expandVertically(MotionSystem.spatialSpring()) + fadeIn(),
                    exit = shrinkVertically(MotionSystem.spatialSpring()) + fadeOut()
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        JiduPillButton(
                            label = "Telemetry Charts",
                            tint = if (state.showChartWidget) ThemeTokens.RootGreen else ThemeTokens.InkMuted,
                            accentFill = state.showChartWidget,
                            verified = state.showChartWidget,
                            onClick = { state.showChartWidget = !state.showChartWidget; state.saveDashPrefs() }
                        )
                        JiduPillButton(
                            label = "Flash Storage",
                            tint = if (state.showStorageWidget) ThemeTokens.RootGreen else ThemeTokens.InkMuted,
                            accentFill = state.showStorageWidget,
                            verified = state.showStorageWidget,
                            onClick = { state.showStorageWidget = !state.showStorageWidget; state.saveDashPrefs() }
                        )
                        JiduPillButton(
                            label = "Jailbreak Exploit",
                            tint = if (state.showUnlockWidget) ThemeTokens.RootGreen else ThemeTokens.InkMuted,
                            accentFill = state.showUnlockWidget,
                            verified = state.showUnlockWidget,
                            onClick = { state.showUnlockWidget = !state.showUnlockWidget; state.saveDashPrefs() }
                        )
                    }
                }
            }

            item(key = "router_conn") {
                JiduSectionCard(
                    index = 0,
                    title = "Router Connection",
                    subtitle = if (state.isVerified) "${state.modelText} • ${state.targetHost}" else state.targetHost,
                    compact = state.compactDashboard,
                    trailing = {
                        JiduPillButton(
                            label = if (state.verifying) "Checking" else if (state.isVerified) "Verified" else "Verify",
                            icon = Icons.Rounded.Security,
                            tint = ThemeTokens.FiberBlue,
                            accentFill = true,
                            busy = state.verifying,
                            verified = state.isVerified && !state.verifying,
                            onClick = { state.verify() }
                        )
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(ThemeTokens.Surface2)
                                    .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Router,
                                    null,
                                    tint = if (state.isVerified) ThemeTokens.RootGreen else if (state.isJailbroken) ThemeTokens.WarmAmber else ThemeTokens.InkMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                JiduStatusBadge(
                                    label = state.statusText,
                                    color = when {
                                        state.isVerified -> ThemeTokens.RootGreen
                                        state.verifying || state.isJailbroken -> ThemeTokens.WarmAmber
                                        else -> ThemeTokens.SystemRed
                                    },
                                    breathing = isActiveTab && (state.isVerified || state.verifying)
                                )
                                if (state.isVerified) {
                                    val mins = sessionSec / 60
                                    val secs = sessionSec % 60
                                    val qLabel = if (state.latencyMs in 1..40) "Strong" else if (state.latencyMs <= 120) "Fair" else "Slow"
                                    Text(
                                        text = String.format(Locale.ROOT, "Session %02d:%02d • %dms (%s)", mins, secs, state.latencyMs, qLabel),
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = ThemeTokens.InkMuted
                                    )
                                }
                            }
                        }
                        JiduIconButton(
                            icon = Icons.Rounded.ExpandMore,
                            tint = ThemeTokens.InkMuted,
                            onClick = { connDetailsOpen = !connDetailsOpen }
                        )
                    }

                    AnimatedVisibility(visible = state.verifyError != null && !state.isVerified) {
                        state.verifyError?.let { err ->
                            JiduErrorBanner(message = err, actionLabel = "Retry", onAction = { state.verify() })
                        }
                    }

                    AnimatedVisibility(
                        visible = connDetailsOpen,
                        enter = expandVertically(MotionSystem.spatialSpring()) + fadeIn(),
                        exit = shrinkVertically(MotionSystem.spatialSpring()) + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            JiduDivider()
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Target Gateway", fontSize = 12.sp, color = ThemeTokens.InkMuted)
                                Text(state.targetHost, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = ThemeTokens.InkPrimary)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Router Model", fontSize = 12.sp, color = ThemeTokens.InkMuted)
                                Text(state.modelText, fontSize = 12.sp, color = ThemeTokens.InkPrimary)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Root Account", fontSize = 12.sp, color = ThemeTokens.InkMuted)
                                Text(if (state.isVerified) "uid=0 (root)" else "Unverified", fontSize = 12.sp, color = if (state.isVerified) ThemeTokens.RootGreen else ThemeTokens.InkDim)
                            }
                        }
                    }

                    InteractiveRowCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (state.bootSsh) ThemeTokens.RootGreen else ThemeTokens.Surface3),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.PowerSettingsNew, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("SSH on Boot", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
                                    Text("Auto-start dropbear daemon", fontSize = 11.sp, color = ThemeTokens.InkMuted)
                                }
                            }
                            JiduSwitch(
                                checked = state.bootSsh,
                                enabled = state.isVerified,
                                onCheckedChange = { enable -> state.toggleBootSsh(enable) }
                            )
                        }
                    }
                }
            }

            if (state.showChartWidget) {
                item(key = "telemetry_card") {
                    TelemetryDashboardCard(state = state, isActiveTab = isActiveTab)
                }
            }

            if (state.showStorageWidget) {
                item(key = "storage_card") {
                    StorageCard(state = state, isActiveTab = isActiveTab)
                }
            }

            if (state.showUnlockWidget) {
                item(key = "unlock_card") {
                    JiduSectionCard(
                        index = 3,
                        title = "Jailbreak Exploit",
                        collapsible = true,
                        compact = state.compactDashboard,
                        trailing = {
                            if (state.busy) {
                                JiduStatusBadge(label = "${(state.exploitProgress * 100f).roundToInt()}%", color = ThemeTokens.FiberBlue, breathing = isActiveTab)
                            }
                        }
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            JiduField(
                                label = "Router URL",
                                value = state.urlInput,
                                onValueChange = { state.urlInput = it },
                                placeholder = "https://192.168.31.1",
                                shakeTrigger = jailbreakShake,
                                modifier = Modifier.weight(1.15f)
                            )
                            JiduField(
                                label = "Admin Pass",
                                value = state.passInput,
                                onValueChange = { state.passInput = it },
                                isPassword = true,
                                shakeTrigger = jailbreakShake,
                                modifier = Modifier.weight(0.85f)
                            )
                        }
                        JiduPrimaryButton(
                            label = if (state.busy) "Running Exploit…" else "Start Jailbreak",
                            icon = Icons.Rounded.Bolt,
                            color = ThemeTokens.SystemRed,
                            busy = state.busy,
                            onClick = {
                                if (state.urlInput.isBlank() || state.passInput.isBlank()) {
                                    jailbreakShake += 1
                                    return@JiduPrimaryButton
                                }
                                state.startExploit()
                            }
                        )
                        AnimatedVisibility(visible = state.busy && state.exploitProgress > 0f) {
                            JiduLinearProgress(progress = state.exploitProgress, accent = ThemeTokens.SystemRed)
                        }
                        val consoleH by animateDpAsState(
                            targetValue = if (logExpanded) 230.dp else 130.dp,
                            animationSpec = MotionSystem.spatialSpring(),
                            label = "logH"
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(ThemeTokens.RadiusMd))
                                .background(ThemeTokens.ConsoleSurface)
                                .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(ThemeTokens.RadiusMd))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ThemeTokens.Surface2)
                                    .clickable { logExpanded = !logExpanded }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Exploit Console", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = ThemeTokens.InkMuted)
                                Text("${state.logs.size} lines • Tap to resize", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = ThemeTokens.InkDim)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(consoleH)
                                    .padding(10.dp)
                                    .verticalScroll(logScroll)
                            ) {
                                val logJoined = remember(state.logs.size, state.logs.lastOrNull()) {
                                    state.logs.joinToString("\n")
                                }
                                Text(
                                    text = logJoined,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF86EFAC),
                                    lineHeight = 15.sp
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = state.isJailbroken || state.isVerified,
                            enter = expandVertically(MotionSystem.spatialSpring()) + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ThemeTokens.Surface2)
                                    .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(12.dp))
                                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "ssh root@${state.targetHost}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = ThemeTokens.SignalCyan,
                                    modifier = Modifier.weight(1f)
                                )
                                JiduIconButton(
                                    icon = Icons.Rounded.ContentCopy,
                                    tint = ThemeTokens.InkPrimary,
                                    showCheck = copyAck,
                                    onClick = {
                                        state.copyText("ssh", "ssh root@${state.targetHost}", "SSH command copied")
                                        copyAck = true
                                    }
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
private fun TelemetryDashboardCard(state: JiduState, isActiveTab: Boolean) {
    var expandSys by remember { mutableStateOf(false) }
    var expandNet by remember { mutableStateOf(false) }

    val animCpu by animateFloatAsState(state.cpuRaw, tween(420), label = "aCpu")
    val animRamPct by animateFloatAsState(state.ramPct.toFloat(), tween(420), label = "aRam")
    val animDl by animateFloatAsState(state.dlRawKb, tween(420), label = "aDl")
    val animUl by animateFloatAsState(state.ulRawKb, tween(420), label = "aUl")

    val cpuPoints = remember(state.telemetryPulse, state.telemetryRangeIdx) { state.visibleSamples(state.cpuHist).map { it.value } }
    val ramPoints = remember(state.telemetryPulse, state.telemetryRangeIdx) { state.visibleSamples(state.ramHist).map { it.value } }
    val dlSamples = remember(state.telemetryPulse, state.telemetryRangeIdx) { state.visibleSamples(state.dlHist) }
    val ulSamples = remember(state.telemetryPulse, state.telemetryRangeIdx) { state.visibleSamples(state.ulHist) }
    val dlPoints = remember(dlSamples) { dlSamples.map { it.value } }
    val ulPoints = remember(ulSamples) { ulSamples.map { it.value } }

    val isLiveActive = isActiveTab && state.isVerified && !state.telemetryPaused

    JiduSectionCard(
        index = 1,
        title = "System Telemetry",
        subtitle = ulSamples.lastOrNull()?.let { "Updated ${it.timeLabel}" } ?: if (state.isVerified) "Sampling…" else "Connect SSH to stream",
        compact = state.compactDashboard,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                JiduIconButton(
                    icon = if (state.telemetryPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    tint = if (state.telemetryPaused) ThemeTokens.WarmAmber else ThemeTokens.InkMuted,
                    onClick = { state.telemetryPaused = !state.telemetryPaused }
                )
                JiduIconButton(
                    icon = Icons.Rounded.Refresh,
                    tint = ThemeTokens.FiberBlue,
                    spinning = isActiveTab && (state.refreshingCpuRam || state.refreshingNet),
                    enabled = state.isVerified,
                    onClick = { state.fetchTelemetryOnce(cpuRamOnly = true, netOnly = true) }
                )
            }
        }
    ) {
        SegmentedBar(
            options = listOf("30s Live", "2m Window", "10m History"),
            selected = state.telemetryRangeIdx,
            onSelect = { state.telemetryRangeIdx = it }
        )

        if (state.verifying && state.telemetryPulse == 0) {
            ShimmerPlaceholder(height = 20.dp, widthFraction = 0.5f)
            ShimmerPlaceholder(height = 68.dp, widthFraction = 1f)
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InteractiveRowCard(
                    onClick = { expandSys = !expandSys },
                    modifier = Modifier.weight(1f)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Memory, null, tint = ThemeTokens.SignalCyan, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("CPU", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = ThemeTokens.InkMuted)
                        }
                        if (state.refreshingCpuRam && isActiveTab) {
                            PulseStatusDot(ThemeTokens.SignalCyan, true)
                        }
                    }
                    Text(
                        text = if (state.telemetryPulse > 0) String.format(Locale.ROOT, "%.1f%%", animCpu) else state.cpuText,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = ThemeTokens.InkPrimary
                    )
                    LiveAreaChart(
                        points = cpuPoints,
                        accent = ThemeTokens.SignalCyan,
                        isLive = isLiveActive,
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    )
                }
                InteractiveRowCard(
                    onClick = { expandSys = !expandSys },
                    modifier = Modifier.weight(1f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Speed, null, tint = ThemeTokens.FiberBlue, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Memory", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = ThemeTokens.InkMuted)
                    }
                    Text(
                        text = if (state.telemetryPulse > 0) "${state.ramUsedLabel} (${animRamPct.roundToInt()}%)" else state.ramText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = ThemeTokens.InkPrimary,
                        maxLines = 1
                    )
                    LiveAreaChart(
                        points = ramPoints,
                        accent = ThemeTokens.FiberBlue,
                        isLive = isLiveActive,
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expandSys) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ThemeTokens.Surface2)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("RAM Total: ${state.ramTotalLabel}", fontSize = 11.sp, color = ThemeTokens.InkMuted)
                    Text("Load Avg: ${state.loadText}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = ThemeTokens.InkPrimary)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InteractiveRowCard(
                    onClick = { expandNet = !expandNet },
                    modifier = Modifier.weight(1f)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Download", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = ThemeTokens.RootGreen)
                        Text(dlSamples.firstOrNull()?.timeLabel ?: "", fontSize = 9.sp, color = ThemeTokens.InkDim)
                    }
                    Text(
                        text = if (state.telemetryPulse > 0) fmtBytes((animDl * 1024f).toLong()) + "/s" else state.dlText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = ThemeTokens.InkPrimary
                    )
                    LiveAreaChart(
                        points = dlPoints,
                        accent = ThemeTokens.RootGreen,
                        isLive = isLiveActive,
                        modifier = Modifier.fillMaxWidth().height(38.dp)
                    )
                    Text("Uptime ${state.uptimeText}", fontSize = 10.sp, color = ThemeTokens.InkMuted, maxLines = 1)
                }
                InteractiveRowCard(
                    onClick = { expandNet = !expandNet },
                    modifier = Modifier.weight(1f)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Upload", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = ThemeTokens.WarmAmber)
                        Text(ulSamples.lastOrNull()?.timeLabel ?: "", fontSize = 9.sp, color = ThemeTokens.InkDim)
                    }
                    Text(
                        text = if (state.telemetryPulse > 0) fmtBytes((animUl * 1024f).toLong()) + "/s" else state.ulText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = ThemeTokens.InkPrimary
                    )
                    LiveAreaChart(
                        points = ulPoints,
                        accent = ThemeTokens.WarmAmber,
                        isLive = isLiveActive,
                        modifier = Modifier.fillMaxWidth().height(38.dp)
                    )
                    Text("Samples: ${dlPoints.size}", fontSize = 10.sp, color = ThemeTokens.InkMuted)
                }
            }

            AnimatedVisibility(visible = expandNet) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ThemeTokens.Surface2)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Range: ${listOf("Last 30s", "Last 2m", "Last 10m")[state.telemetryRangeIdx]}", fontSize = 11.sp, color = ThemeTokens.InkMuted)
                    JiduPillButton(
                        label = "Sample Now",
                        tint = ThemeTokens.FiberBlue,
                        onClick = { state.fetchTelemetryOnce(netOnly = true) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageCard(state: JiduState, isActiveTab: Boolean) {
    var expandDisk by remember { mutableStateOf(false) }
    val animPct by animateFloatAsState(state.diskPct.toFloat(), tween(420), label = "diskP")
    val warnLow = state.diskPct >= 85
    val warnAlpha = if (warnLow && isActiveTab && !MotionSystem.reducedMotion) {
        val warnInf = rememberInfiniteTransition(label = "dWarn")
        val a by warnInf.animateFloat(
            initialValue = 1f,
            targetValue = 0.45f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "dWarnA"
        )
        a
    } else 1f
    JiduSectionCard(
        index = 2,
        title = "Flash Storage",
        subtitle = if (state.diskAvailText != "—") "${state.diskText} • ${state.diskAvailText}" else "Root filesystem",
        compact = state.compactDashboard,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (warnLow) {
                    Icon(
                        Icons.Rounded.WarningAmber,
                        null,
                        tint = ThemeTokens.SystemRed,
                        modifier = Modifier.size(18.dp).graphicsLayer { alpha = warnAlpha }
                    )
                }
                Text(
                    text = "${animPct.roundToInt()}%",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (warnLow) ThemeTokens.SystemRed else ThemeTokens.InkPrimary
                )
            }
        }
    ) {
        JiduLinearProgress(
            progress = (animPct / 100f).coerceIn(0f, 1f),
            accent = if (warnLow) ThemeTokens.SystemRed else if (state.diskPct > 65) ThemeTokens.WarmAmber else ThemeTokens.FiberBlue,
            height = 8.dp
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expandDisk = !expandDisk },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (warnLow) "Low flash storage remaining" else "Tap for partition breakdown",
                fontSize = 11.sp,
                color = if (warnLow) ThemeTokens.SystemRed else ThemeTokens.InkMuted
            )
            Text(if (expandDisk) "Hide" else "Details", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.FiberBlue)
        }
        AnimatedVisibility(visible = expandDisk && state.diskDetails.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ThemeTokens.ConsoleSurface)
                    .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(10.dp))
                    .padding(10.dp)
                    .horizontalScroll(rememberScrollState())
            ) {
                Text(
                    text = state.diskDetails,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = ThemeTokens.InkMuted
                )
            }
        }
    }
}

private fun highlightShellOutput(raw: String, accentText: Color, query: String): AnnotatedString {
    val sliced = if (raw.length > 10000) raw.takeLast(10000) else raw
    return buildAnnotatedString {
        sliced.lines().forEachIndexed { idx, line ->
            if (idx > 0) append("\n")
            val trim = line.trimStart()
            val baseStyle = when {
                trim.startsWith("$ ") -> SpanStyle(color = ThemeTokens.SignalCyan, fontWeight = FontWeight.Bold)
                trim.startsWith("[err]") || line.contains("error", true) || line.contains("failed", true) -> SpanStyle(color = ThemeTokens.SystemRed)
                line.contains("warn", true) -> SpanStyle(color = ThemeTokens.WarmAmber)
                trim == "(ok)" || trim == "ok" -> SpanStyle(color = ThemeTokens.RootGreen, fontWeight = FontWeight.SemiBold)
                else -> SpanStyle(color = accentText)
            }
            if (query.isNotBlank() && line.contains(query, ignoreCase = true)) {
                var pos = 0
                val low = line.lowercase(Locale.ROOT)
                val q = query.lowercase(Locale.ROOT)
                while (pos < line.length) {
                    val found = low.indexOf(q, pos)
                    if (found < 0) {
                        withStyle(baseStyle) { append(line.substring(pos)) }
                        break
                    }
                    if (found > pos) withStyle(baseStyle) { append(line.substring(pos, found)) }
                    withStyle(SpanStyle(color = Color.Black, background = ThemeTokens.WarmAmber, fontWeight = FontWeight.Bold)) {
                        append(line.substring(found, found + query.length))
                    }
                    pos = found + query.length
                }
            } else {
                withStyle(baseStyle) { append(line) }
            }
        }
    }
}

@Composable
fun TerminalScreen(
    state: JiduState,
    isActiveTab: Boolean,
    topPad: Dp,
    bottomPad: Dp
) {
    val scope = rememberCoroutineScope()
    val termScroll = rememberScrollState()
    var showSearch by remember { mutableStateOf(false) }
    var showStylePanel by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var cmdShake by remember { mutableIntStateOf(0) }
    var copyAck by remember { mutableStateOf(false) }

    val termColors = remember {
        listOf(
            Color(0xFFA7F3D0),
            Color(0xFFBAE6FD),
            Color(0xFFFDE68A)
        )
    }
    val activeInk = termColors.getOrElse(state.termThemeIdx) { termColors[0] }
    val highlightedOutput = remember(state.termOut, activeInk, state.termSearchQuery) {
        highlightShellOutput(state.termOut, activeInk, state.termSearchQuery)
    }

    val suggestions by remember {
        derivedStateOf {
            val q = state.termCmd.trim()
            if (q.isEmpty()) emptyList()
            else KnownCmds.filter { it.startsWith(q, true) || it.contains(q, true) }.take(5)
        }
    }
    val showScrollBtn by remember {
        derivedStateOf {
            termScroll.maxValue > 36 && termScroll.value < termScroll.maxValue - 24
        }
    }
    val cursorAlpha = if (isActiveTab && !MotionSystem.reducedMotion) {
        val cursorInf = rememberInfiniteTransition(label = "curT")
        val a by cursorInf.animateFloat(
            initialValue = 1f,
            targetValue = 0.08f,
            animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
            label = "curA"
        )
        a
    } else 1f
    val cornerMorph by animateDpAsState(
        targetValue = if (state.termExpanded) 22.dp else 16.dp,
        animationSpec = MotionSystem.spatialSpring(),
        label = "termR"
    )

    LaunchedEffect(state.termOut.length, isActiveTab) {
        if (isActiveTab) termScroll.animateScrollTo(termScroll.maxValue)
    }
    LaunchedEffect(copyAck) {
        if (copyAck) {
            delay(1500)
            copyAck = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = if (state.termExpanded) 6.dp else 14.dp,
                end = if (state.termExpanded) 6.dp else 14.dp,
                top = topPad,
                bottom = bottomPad
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(visible = showSearch) {
            JiduField(
                label = "",
                value = state.termSearchQuery,
                onValueChange = { state.termSearchQuery = it },
                placeholder = "Search terminal output…",
                leadingIcon = Icons.Rounded.Search
            )
        }

        AnimatedVisibility(visible = showStylePanel) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ThemeTokens.Surface1)
                    .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${state.termFontSizeSp}sp", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = ThemeTokens.InkMuted)
                    JiduPillButton(
                        label = "A-",
                        onClick = {
                            state.termFontSizeSp = (state.termFontSizeSp - 1).coerceAtLeast(10)
                            state.prefs.edit().putInt("term_font_sp", state.termFontSizeSp).apply()
                        }
                    )
                    JiduPillButton(
                        label = "A+",
                        onClick = {
                            state.termFontSizeSp = (state.termFontSizeSp + 1).coerceAtMost(16)
                            state.prefs.edit().putInt("term_font_sp", state.termFontSizeSp).apply()
                        }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Mint", "Blue", "Amber").forEachIndexed { idx, lbl ->
                        JiduPillButton(
                            label = lbl,
                            tint = termColors[idx],
                            accentFill = state.termThemeIdx == idx,
                            onClick = {
                                state.termThemeIdx = idx
                                state.prefs.edit().putInt("term_theme_idx", idx).apply()
                            }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showHistory && state.termHistory.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ThemeTokens.Surface1)
                    .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(12.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Recent Commands", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkMuted)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.termHistory.forEach { cmd ->
                        JiduPillButton(
                            label = cmd,
                            tint = ThemeTokens.FiberBlue,
                            onClick = {
                                state.termCmd = cmd
                                showHistory = false
                            }
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(cornerMorph))
                    .background(ThemeTokens.ConsoleSurface)
                    .border(0.9.dp, ThemeTokens.BorderHair, RoundedCornerShape(cornerMorph))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ThemeTokens.Surface2)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        PulseStatusDot(
                            color = if (state.termCmdRunning) ThemeTokens.FiberBlue else if (state.isVerified) ThemeTokens.RootGreen else ThemeTokens.WarmAmber,
                            active = isActiveTab && (state.isVerified || state.termCmdRunning)
                        )
                        Spacer(Modifier.width(6.dp))
                        val statusStr = when {
                            state.termCmdRunning -> "running…"
                            state.termExecDurationMs > 0L -> "${state.targetHost} • ${state.termExecDurationMs}ms"
                            else -> "root@${state.targetHost}"
                        }
                        Text(statusStr, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = ThemeTokens.InkMuted, maxLines = 1)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (state.termCmdRunning) {
                            JiduIconButton(
                                icon = Icons.Rounded.Stop,
                                tint = ThemeTokens.SystemRed,
                                onClick = { state.termCancelFlag = true; state.termCmdRunning = false }
                            )
                        }
                        JiduIconButton(icon = Icons.Rounded.Search, tint = if (showSearch) ThemeTokens.FiberBlue else ThemeTokens.InkMuted, onClick = { showSearch = !showSearch })
                        JiduIconButton(icon = Icons.Rounded.History, tint = if (showHistory) ThemeTokens.FiberBlue else ThemeTokens.InkMuted, onClick = { showHistory = !showHistory })
                        JiduIconButton(icon = Icons.Rounded.Tune, tint = if (showStylePanel) ThemeTokens.FiberBlue else ThemeTokens.InkMuted, onClick = { showStylePanel = !showStylePanel })
                        JiduIconButton(icon = if (state.termExpanded) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull, tint = ThemeTokens.InkMuted, onClick = { state.termExpanded = !state.termExpanded })
                        JiduIconButton(
                            icon = Icons.Rounded.ContentCopy,
                            tint = ThemeTokens.InkMuted,
                            showCheck = copyAck,
                            onClick = {
                                state.copyText("term", state.termOut, "Terminal output copied")
                                copyAck = true
                            }
                        )
                        JiduIconButton(icon = Icons.Rounded.Save, tint = ThemeTokens.InkMuted, onClick = { state.saveTerminalOutput() })
                        JiduIconButton(icon = Icons.Rounded.ClearAll, tint = ThemeTokens.InkMuted, onClick = { state.termOut = "SSH session ready.\n" })
                    }
                }
                AnimatedVisibility(visible = state.termCmdRunning) {
                    ShimmerPlaceholder(height = 2.dp)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp)
                        .verticalScroll(termScroll)
                        .horizontalScroll(rememberScrollState())
                ) {
                    Column {
                        SelectionContainer {
                            Text(
                                text = highlightedOutput,
                                fontFamily = FontFamily.Monospace,
                                fontSize = state.termFontSizeSp.sp,
                                lineHeight = (state.termFontSizeSp + 5).sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .padding(top = 3.dp)
                                .size(width = 7.dp, height = 14.dp)
                                .graphicsLayer { alpha = cursorAlpha }
                                .background(ThemeTokens.RootGreen)
                        )
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showScrollBtn,
                enter = scaleIn(MotionSystem.bouncySpring()) + fadeIn(),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
            ) {
                JiduIconButton(
                    icon = Icons.Rounded.KeyboardArrowDown,
                    tint = ThemeTokens.FiberBlue,
                    onClick = { scope.launch { termScroll.animateScrollTo(termScroll.maxValue) } }
                )
            }
        }

        AnimatedVisibility(
            visible = suggestions.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestions.forEach { sug ->
                    JiduPillButton(
                        label = sug,
                        tint = ThemeTokens.SignalCyan,
                        accentFill = true,
                        onClick = { state.termCmd = sug }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("uname -a", "uptime", "free -m", "df -h", "ps", "ls /etc", "logread | tail -n 30").forEach { c ->
                JiduPillButton(
                    label = c,
                    tint = ThemeTokens.SignalCyan,
                    onClick = { state.runTerminalCommand(c) }
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            JiduField(
                label = "",
                value = state.termCmd,
                onValueChange = { state.termCmd = it },
                placeholder = "Enter SSH command…",
                shakeTrigger = cmdShake,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f)
            )
            JiduPrimaryButton(
                label = if (state.termCmdRunning) "…" else "Run",
                icon = Icons.Rounded.PlayArrow,
                color = ThemeTokens.FiberBlue,
                busy = state.termCmdRunning,
                onClick = {
                    if (state.termCmd.isBlank()) {
                        cmdShake += 1
                        return@JiduPrimaryButton
                    }
                    state.runTerminalCommand(state.termCmd)
                },
                modifier = Modifier.width(100.dp)
            )
        }
    }
}
