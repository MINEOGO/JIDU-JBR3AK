package com.mineogo.jidutool

import android.graphics.Color as AColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkPing
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private fun deviceIconFor(name: String): ImageVector {
    val n = name.lowercase(Locale.ROOT)
    return when {
        n.contains("iphone") || n.contains("android") || n.contains("pixel") || n.contains("galaxy") || n.contains("redmi") || n.contains("oneplus") || n.contains("phone") -> Icons.Rounded.PhoneAndroid
        n.contains("desktop") || n.contains("laptop") || n.contains("mac") || n.contains("pc") || n.contains("linux") -> Icons.Rounded.Computer
        n.contains("tv") || n.contains("roku") || n.contains("chromecast") || n.contains("fire") -> Icons.Rounded.Tv
        n.contains("router") || n.contains("ap") || n.contains("mesh") -> Icons.Rounded.Router
        else -> Icons.Rounded.DevicesOther
    }
}

private fun fileIconFor(entry: FileEntry): ImageVector {
    if (entry.isDir) return Icons.Rounded.Folder
    val n = entry.name.lowercase(Locale.ROOT)
    return when {
        n.endsWith(".sh") || n.endsWith(".lua") || n.endsWith(".py") || n.endsWith(".json") -> Icons.Rounded.Code
        n.endsWith(".conf") || n.endsWith(".cfg") || n.endsWith(".ini") -> Icons.Rounded.Settings
        n.endsWith(".log") || n.endsWith(".txt") || n.endsWith(".md") -> Icons.Rounded.Description
        else -> Icons.Rounded.InsertDriveFile
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NetworkScreen(
    state: JiduState,
    listState: LazyListState,
    isActiveTab: Boolean,
    topPad: Dp,
    bottomPad: Dp
) {
    var expandedDevMac by remember { mutableStateOf<String?>(null) }
    var expandedRule by remember { mutableStateOf<String?>(null) }
    var showHttpsTooltip by remember { mutableStateOf(false) }
    var diagCopyAck by remember { mutableStateOf(false) }
    var expandedDiagIdx by remember { mutableIntStateOf(-1) }

    LaunchedEffect(diagCopyAck) {
        if (diagCopyAck) {
            delay(1500)
            diagCopyAck = false
        }
    }

    val filteredDevices = remember(state.devicesVersion, state.deviceQuery, state.deviceSortIdx, state.deviceFilterBlocked) {
        val base = state.devices.filter { d ->
            val qMatch = state.deviceQuery.isBlank() ||
                d.name.contains(state.deviceQuery, true) ||
                d.ip.contains(state.deviceQuery, true) ||
                d.mac.contains(state.deviceQuery, true)
            val bMatch = !state.deviceFilterBlocked || d.blocked
            qMatch && bMatch
        }
        when (state.deviceSortIdx) {
            0 -> base.sortedBy { it.name.lowercase(Locale.ROOT) }
            1 -> base.sortedBy { it.ip }
            else -> base.sortedByDescending { it.blocked }
        }
    }

    val fwFiltered = remember(state.fwVersion, state.fwQuery) {
        state.fwRules.filter { state.fwQuery.isBlank() || it.contains(state.fwQuery, true) }
    }
    val natFiltered = remember(state.fwVersion, state.fwQuery) {
        state.redirRules.filter { state.fwQuery.isBlank() || it.contains(state.fwQuery, true) }
    }

    val devCountAnim by animateFloatAsState(filteredDevices.size.toFloat(), MotionSystem.snappySpring(), label = "devC")

    PullToRefreshBox(
        isRefreshing = state.loadingDevices || state.loadingFw,
        onRefresh = {
            if (state.netSection == 0) state.loadDevices()
            else if (state.netSection == 1) state.loadFwAndRedir()
            else state.runDiagnostic("Ping", "ping -c 4")
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = topPad, bottom = bottomPad),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "net_seg") {
                SegmentedBar(
                    options = listOf("Devices (${devCountAnim.roundToInt()})", "Firewall", "Diagnostics"),
                    selected = state.netSection,
                    onSelect = { state.netSection = it }
                )
            }

            when (state.netSection) {
                0 -> {
                    item(key = "net_devices") {
                        JiduSectionCard(
                            index = 0,
                            title = "Connected Devices",
                            subtitle = "${state.devices.count { !it.blocked }} active • ${state.devices.count { it.blocked }} blocked",
                            trailing = {
                                JiduIconButton(
                                    icon = Icons.Rounded.Refresh,
                                    tint = ThemeTokens.FiberBlue,
                                    spinning = isActiveTab && state.loadingDevices,
                                    onClick = { state.loadDevices() }
                                )
                            }
                        ) {
                            JiduField(
                                label = "",
                                value = state.deviceQuery,
                                onValueChange = { state.deviceQuery = it },
                                placeholder = "Search hostname, IP, or MAC…",
                                leadingIcon = Icons.Rounded.Search
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val sorts = listOf("Name", "IP", "Status")
                                JiduPillButton(
                                    label = "Sort: ${sorts[state.deviceSortIdx]}",
                                    icon = Icons.Rounded.Sort,
                                    tint = ThemeTokens.FiberBlue,
                                    onClick = { state.deviceSortIdx = (state.deviceSortIdx + 1) % sorts.size }
                                )
                                JiduPillButton(
                                    label = "Blocked Only",
                                    icon = Icons.Rounded.Block,
                                    tint = if (state.deviceFilterBlocked) ThemeTokens.SystemRed else ThemeTokens.InkMuted,
                                    accentFill = state.deviceFilterBlocked,
                                    onClick = { state.deviceFilterBlocked = !state.deviceFilterBlocked }
                                )
                            }

                            if (state.loadingDevices && state.devices.isEmpty()) {
                                ShimmerPlaceholder(height = 56.dp)
                                ShimmerPlaceholder(height = 56.dp)
                            } else if (filteredDevices.isEmpty()) {
                                JiduEmptyState(
                                    icon = Icons.Rounded.DevicesOther,
                                    title = "No devices matched",
                                    subtitle = if (state.devices.isEmpty()) "Tap scan to query /tmp/dhcp.leases." else "Try clearing search or filter.",
                                    actionLabel = "Scan Devices",
                                    onAction = { state.loadDevices() }
                                )
                            } else {
                                filteredDevices.forEach { d ->
                                    val isExp = expandedDevMac == d.mac
                                    InteractiveRowCard(
                                        onClick = { expandedDevMac = if (isExp) null else d.mac },
                                        onLongClick = { state.detailDevice = d },
                                        selected = isExp
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(ThemeTokens.Surface3),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        deviceIconFor(d.name),
                                                        null,
                                                        tint = if (d.blocked) ThemeTokens.SystemRed else ThemeTokens.SignalCyan,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Spacer(Modifier.width(10.dp))
                                                Column {
                                                    Text(d.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = ThemeTokens.InkPrimary)
                                                    Text("${d.ip} • ${d.mac}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = ThemeTokens.InkMuted)
                                                }
                                            }
                                            JiduStatusBadge(
                                                label = if (d.blocked) "BLOCKED" else "ONLINE",
                                                color = if (d.blocked) ThemeTokens.SystemRed else ThemeTokens.RootGreen,
                                                breathing = isActiveTab && !d.blocked
                                            )
                                        }

                                        AnimatedVisibility(visible = isExp) {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                JiduDivider()
                                                Text(
                                                    text = state.deviceHistory[d.mac] ?: "Active DHCP lease",
                                                    fontSize = 11.sp,
                                                    color = ThemeTokens.InkMuted
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                                    JiduPillButton(
                                                        label = if (d.blocked) "Unblock" else "Block",
                                                        icon = Icons.Rounded.Block,
                                                        tint = if (d.blocked) ThemeTokens.FiberBlue else ThemeTokens.SystemRed,
                                                        accentFill = true,
                                                        onClick = {
                                                            val mac = d.mac.replace(Regex("[^0-9a-fA-F:]"), "")
                                                            val cmd = if (d.blocked) "iptables -D FORWARD -m mac --mac-source $mac -j DROP 2>&1 || true" else "iptables -I FORWARD 1 -m mac --mac-source $mac -j DROP 2>&1"
                                                            state.runIo {
                                                                try {
                                                                    Lamp.ssh(state.targetHost, cmd)
                                                                    state.loadDevices()
                                                                    state.showBanner(if (d.blocked) "Unblocked ${d.name}" else "Blocked ${d.name}", ThemeTokens.FiberBlue)
                                                                } catch (e: Exception) {
                                                                    state.handleSshError(e)
                                                                }
                                                            }
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    JiduPillButton(
                                                        label = "Limit",
                                                        icon = Icons.Rounded.Speed,
                                                        tint = ThemeTokens.WarmAmber,
                                                        onClick = { state.speedTarget = d },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    JiduPillButton(
                                                        label = "Details",
                                                        icon = Icons.Rounded.Info,
                                                        tint = ThemeTokens.SignalCyan,
                                                        onClick = { state.detailDevice = d },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item(key = "net_fw") {
                        JiduSectionCard(
                            index = 0,
                            title = "Firewall & Traffic Redirect",
                            subtitle = "${state.fwRules.size} filter • ${state.redirRules.size} NAT redirect",
                            trailing = {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    JiduIconButton(
                                        icon = Icons.Rounded.Info,
                                        tint = ThemeTokens.WarmAmber,
                                        onClick = { showHttpsTooltip = !showHttpsTooltip }
                                    )
                                    JiduIconButton(
                                        icon = Icons.Rounded.Refresh,
                                        tint = ThemeTokens.FiberBlue,
                                        spinning = isActiveTab && state.loadingFw,
                                        onClick = { state.loadFwAndRedir() }
                                    )
                                }
                            }
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                JiduActionTile(
                                    label = "Block IP",
                                    icon = Icons.Rounded.Block,
                                    badgeColor = ThemeTokens.SystemRed,
                                    danger = true,
                                    onClick = { state.showBlockDialog = true },
                                    modifier = Modifier.weight(1f)
                                )
                                JiduActionTile(
                                    label = "Forward",
                                    icon = Icons.Rounded.Route,
                                    badgeColor = ThemeTokens.FiberBlue,
                                    onClick = { state.showFwdDialog = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            JiduActionTile(
                                label = "Add HTTP / HTTPS Traffic Redirect",
                                icon = Icons.Rounded.Add,
                                badgeColor = ThemeTokens.WarmAmber,
                                onClick = { state.showRedirDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                            AnimatedVisibility(
                                visible = showHttpsTooltip,
                                enter = expandVertically() + fadeIn(tween(220, delayMillis = 60)),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ThemeTokens.WarmAmber.copy(alpha = 0.14f))
                                        .border(0.8.dp, ThemeTokens.WarmAmber.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = "HTTPS (443) redirects trigger a browser TLS warning unless the destination serves a trusted certificate.",
                                        fontSize = 11.sp,
                                        color = ThemeTokens.WarmAmber
                                    )
                                }
                            }
                            JiduField(
                                label = "",
                                value = state.fwQuery,
                                onValueChange = { state.fwQuery = it },
                                placeholder = "Filter rules (IP, port, MAC)…",
                                leadingIcon = Icons.Rounded.Search
                            )
                            state.fwError?.let { err ->
                                JiduErrorBanner(message = err, actionLabel = "Retry", onAction = { state.loadFwAndRedir() })
                            }
                            if (state.loadingFw && fwFiltered.isEmpty() && natFiltered.isEmpty()) {
                                ShimmerPlaceholder(height = 44.dp)
                                ShimmerPlaceholder(height = 44.dp)
                            } else if (fwFiltered.isEmpty() && natFiltered.isEmpty()) {
                                JiduEmptyState(
                                    icon = Icons.Rounded.Shield,
                                    title = "No matching rules",
                                    subtitle = "Add a block, port forward, or redirect rule above."
                                )
                            } else {
                                fwFiltered.forEach { r ->
                                    val isExp = expandedRule == r
                                    InteractiveRowCard(onClick = { expandedRule = if (isExp) null else r }, selected = isExp) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("FILTER DROP/REJECT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ThemeTokens.SystemRed)
                                                Text(r, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = ThemeTokens.InkPrimary, maxLines = if (isExp) 4 else 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (r.startsWith("-A ")) {
                                                JiduIconButton(
                                                    icon = Icons.Rounded.DeleteOutline,
                                                    tint = ThemeTokens.SystemRed,
                                                    onClick = { state.pendingDeleteFw = false to r }
                                                )
                                            }
                                        }
                                    }
                                }
                                natFiltered.forEach { r ->
                                    val isExp = expandedRule == r
                                    InteractiveRowCard(onClick = { expandedRule = if (isExp) null else r }, selected = isExp) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("NAT PREROUTING DNAT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ThemeTokens.SignalCyan)
                                                Text(r, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = ThemeTokens.InkPrimary, maxLines = if (isExp) 4 else 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (r.startsWith("-A ")) {
                                                JiduIconButton(
                                                    icon = Icons.Rounded.DeleteOutline,
                                                    tint = ThemeTokens.WarmAmber,
                                                    onClick = { state.pendingDeleteFw = true to r }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    item(key = "net_diag") {
                        JiduSectionCard(
                            index = 0,
                            title = "Network Diagnostics",
                            subtitle = if (state.activeDiagTool != null) "Running ${state.activeDiagTool}…" else if (state.lastDiagMs > 0L) "Last run in ${state.lastDiagMs}ms" else "ICMP, Traceroute & DNS",
                            trailing = {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    state.lastDiagOk?.let { ok ->
                                        JiduStatusBadge(
                                            label = if (ok) "OK • ${state.lastDiagMs}ms" else "FAILED",
                                            color = if (ok) ThemeTokens.RootGreen else ThemeTokens.SystemRed
                                        )
                                    }
                                    JiduIconButton(
                                        icon = Icons.Rounded.ContentCopy,
                                        tint = ThemeTokens.InkMuted,
                                        showCheck = diagCopyAck,
                                        onClick = {
                                            state.copyText("diag", state.netOut, "Diagnostic output copied")
                                            diagCopyAck = true
                                        }
                                    )
                                }
                            }
                        ) {
                            JiduField(
                                label = "Target Host or IP",
                                value = state.netHost,
                                onValueChange = { state.netHost = it },
                                placeholder = "1.1.1.1"
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    Triple("Ping", "ping -c 4", Icons.Rounded.NetworkPing),
                                    Triple("Trace", "traceroute -m 12", Icons.Rounded.Route),
                                    Triple("DNS", "nslookup", Icons.Rounded.Dns)
                                ).forEach { (lbl, base, ico) ->
                                    JiduPillButton(
                                        label = lbl,
                                        icon = ico,
                                        tint = ThemeTokens.FiberBlue,
                                        accentFill = true,
                                        busy = state.activeDiagTool == lbl,
                                        onClick = { state.runDiagnostic(lbl, base) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            AnimatedVisibility(visible = state.activeDiagTool != null) {
                                ShimmerPlaceholder(height = 3.dp)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ThemeTokens.ConsoleSurface)
                                    .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(12.dp))
                                    .padding(11.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(state.netOut, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color(0xFFBAE6FD))
                            }
                        }
                    }

                    if (state.diagHistory.isNotEmpty()) {
                        item(key = "net_diag_hist") {
                            JiduSectionCard(index = 1, title = "Diagnostic History", collapsible = true) {
                                state.diagHistory.forEachIndexed { idx, entry ->
                                    val isExp = expandedDiagIdx == idx
                                    InteractiveRowCard(onClick = { expandedDiagIdx = if (isExp) -1 else idx }, selected = isExp) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${entry.tool} • ${entry.target}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
                                            JiduStatusBadge(
                                                label = "${entry.durationMs}ms",
                                                color = if (entry.ok) ThemeTokens.RootGreen else ThemeTokens.SystemRed
                                            )
                                        }
                                        AnimatedVisibility(visible = isExp) {
                                            Text(entry.output, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = ThemeTokens.InkMuted)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    state: JiduState,
    listState: LazyListState,
    isActiveTab: Boolean,
    topPad: Dp,
    bottomPad: Dp
) {
    var showSearch by remember { mutableStateOf(false) }
    var pathCopyAck by remember { mutableStateOf(false) }

    LaunchedEffect(pathCopyAck) {
        if (pathCopyAck) {
            delay(1500)
            pathCopyAck = false
        }
    }

    val visibleEntries = remember(state.filesVersion, state.fmSearch, state.fmSortIdx) {
        val base = state.fmEntries.filter { state.fmSearch.isBlank() || it.name.contains(state.fmSearch, true) }
        when (state.fmSortIdx) {
            0 -> base.sortedWith(compareBy<FileEntry> { !it.isDir }.thenBy { it.name.lowercase(Locale.ROOT) })
            1 -> base.sortedWith(compareBy<FileEntry> { !it.isDir }.thenByDescending { it.sizeBytes })
            else -> base.sortedBy { it.name.lowercase(Locale.ROOT) }
        }
    }

    PullToRefreshBox(
        isRefreshing = state.loadingFiles,
        onRefresh = { state.loadDir(state.fmPath) },
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 14.dp, top = topPad, bottom = bottomPad),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ThemeTokens.RadiusMd))
                    .background(ThemeTokens.Surface1)
                    .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(ThemeTokens.RadiusMd))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        if (state.fmBackStack.isNotEmpty() || state.fmPath != "/") {
                            JiduIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                tint = ThemeTokens.FiberBlue,
                                onClick = {
                                    if (state.fmBackStack.isNotEmpty()) {
                                        val prev = state.fmBackStack.removeAt(state.fmBackStack.lastIndex)
                                        state.loadDir(prev)
                                    } else {
                                        val parent = state.fmPath.substringBeforeLast('/').ifEmpty { "/" }
                                        state.loadDir(parent)
                                    }
                                }
                            )
                        }
                        Text(
                            text = state.fmPath,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = ThemeTokens.SignalCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        JiduIconButton(icon = Icons.Rounded.ContentCopy, tint = ThemeTokens.InkMuted, showCheck = pathCopyAck, onClick = {
                            state.copyText("path", state.fmPath, "Copied path ${state.fmPath}")
                            pathCopyAck = true
                        })
                        JiduIconButton(icon = Icons.Rounded.Search, tint = if (showSearch) ThemeTokens.FiberBlue else ThemeTokens.InkMuted, onClick = { showSearch = !showSearch })
                        JiduIconButton(
                            icon = Icons.Rounded.Sort,
                            tint = ThemeTokens.InkMuted,
                            onClick = { state.fmSortIdx = (state.fmSortIdx + 1) % 3 }
                        )
                        JiduIconButton(icon = Icons.Rounded.Refresh, tint = ThemeTokens.FiberBlue, spinning = isActiveTab && state.loadingFiles, onClick = { state.loadDir(state.fmPath) })
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    JiduPillButton(label = "/", tint = ThemeTokens.FiberBlue, accentFill = state.fmPath == "/", onClick = { state.loadDir("/", pushBack = true) })
                    val segs = state.fmPath.removePrefix("/").split("/").filter { it.isNotEmpty() }
                    var acc = ""
                    segs.forEach { s ->
                        acc += "/$s"
                        val tgt = acc
                        JiduPillButton(label = s, tint = ThemeTokens.InkPrimary, accentFill = tgt == state.fmPath, onClick = { state.loadDir(tgt, pushBack = true) })
                    }
                }
                AnimatedVisibility(visible = showSearch) {
                    JiduField(
                        label = "",
                        value = state.fmSearch,
                        onValueChange = { state.fmSearch = it },
                        placeholder = "Filter files in ${state.fmPath}…",
                        leadingIcon = Icons.Rounded.Search
                    )
                }
                AnimatedVisibility(visible = state.fmSelectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ThemeTokens.FiberBlue.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${state.fmSelectedPaths.size} selected", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.FiberBlue)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            JiduPillButton(
                                label = "Copy Paths",
                                tint = ThemeTokens.FiberBlue,
                                onClick = {
                                    state.copyText("paths", state.fmSelectedPaths.joinToString("\n"), "Copied ${state.fmSelectedPaths.size} path(s)")
                                    state.fmSelectionMode = false
                                    state.fmSelectedPaths.clear()
                                }
                            )
                            JiduIconButton(
                                icon = Icons.Rounded.Close,
                                tint = ThemeTokens.InkMuted,
                                onClick = {
                                    state.fmSelectionMode = false
                                    state.fmSelectedPaths.clear()
                                }
                            )
                        }
                    }
                }
            }

            state.fmError?.let { err ->
                JiduErrorBanner(message = err, actionLabel = "Retry", onAction = { state.loadDir(state.fmPath) })
            }

            if (state.loadingFiles && state.fmEntries.isEmpty()) {
                ShimmerPlaceholder(height = 52.dp)
                ShimmerPlaceholder(height = 52.dp)
                ShimmerPlaceholder(height = 52.dp)
            } else if (visibleEntries.isEmpty()) {
                JiduEmptyState(
                    icon = Icons.Rounded.FolderOpen,
                    title = "Directory is empty",
                    subtitle = if (state.fmSearch.isNotEmpty()) "No items match '${state.fmSearch}'." else "No files or subdirectories in ${state.fmPath}.",
                    actionLabel = "Refresh",
                    onAction = { state.loadDir(state.fmPath) }
                )
            } else {
                LazyColumn(state = listState, modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(visibleEntries.size, key = { visibleEntries[it].path }) { idx ->
                        val item = visibleEntries[idx]
                        val selected = state.fmSelectedPaths.contains(item.path)
                        InteractiveRowCard(
                            selected = selected,
                            onClick = {
                                if (state.fmSelectionMode) {
                                    if (selected) state.fmSelectedPaths.remove(item.path) else state.fmSelectedPaths.add(item.path)
                                    if (state.fmSelectedPaths.isEmpty()) state.fmSelectionMode = false
                                } else if (item.isDir) {
                                    state.loadDir(item.path, pushBack = true)
                                } else {
                                    state.runIo {
                                        try {
                                            val c = Lamp.ssh(state.targetHost, "head -c 32768 '${item.path.replace("'", "'\\''")}' 2>&1")
                                            state.activity.runOnUiThread { state.editingFile = item.path to c }
                                        } catch (e: Exception) {
                                            state.handleSshError(e)
                                        }
                                    }
                                }
                            },
                            onLongClick = {
                                state.fmSelectionMode = true
                                if (!selected) state.fmSelectedPaths.add(item.path)
                            },
                            backgroundColor = ThemeTokens.Surface1
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                if (state.fmSelectionMode) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        null,
                                        tint = if (selected) ThemeTokens.FiberBlue else ThemeTokens.InkDim,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Icon(
                                    fileIconFor(item),
                                    null,
                                    tint = if (item.isDir) ThemeTokens.WarmAmber else ThemeTokens.SignalCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = ThemeTokens.InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (item.isDir) "${item.perms} • ${item.modified}" else "${fmtBytes(item.sizeBytes)} • ${item.perms}",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = ThemeTokens.InkMuted
                                    )
                                }
                                JiduIconButton(
                                    icon = Icons.Rounded.Info,
                                    tint = ThemeTokens.InkMuted,
                                    onClick = { state.propsEntry = item }
                                )
                                if (item.isDir) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Rounded.ChevronRight, null, tint = ThemeTokens.InkDim, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ControlsScreen(
    state: JiduState,
    listState: LazyListState,
    isActiveTab: Boolean,
    topPad: Dp,
    bottomPad: Dp
) {
    val previewColor by animateColorAsState(
        targetValue = Color(state.ledAppliedColor),
        animationSpec = MotionSystem.spatialSpring(),
        label = "ledPrev"
    )
    val presets = remember {
        listOf(
            Color(0xFF00E5FF),
            Color(0xFF2F81F7),
            Color(0xFF8B5CF6),
            Color(0xFFEF4444),
            Color(0xFFF59E0B),
            Color(0xFF22C55E),
            Color(0xFFFFFFFF)
        )
    }
    var expandSvcHistory by remember { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = topPad, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "ctrl_led") {
            JiduSectionCard(
                index = 0,
                title = "RGB LED Controller",
                subtitle = if (state.ledEnabled) "Brightness ${(state.ledBrightness * 100f).roundToInt()}%" else "LED Off",
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(previewColor)
                                .border(1.dp, ThemeTokens.BorderStrong, CircleShape)
                        )
                        JiduSwitch(
                            checked = state.ledEnabled,
                            onCheckedChange = { on -> state.applyLed(state.ledBaseColor, state.ledBrightness, on) }
                        )
                    }
                }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            state.getOrCreateWheel(ctx).apply {
                                setPick { c -> state.applyLed(c, state.ledBrightness, true) }
                            }
                        },
                        update = { w ->
                            w.setPick { c -> state.applyLed(c, state.ledBrightness, true) }
                        },
                        modifier = Modifier.size(210.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Brightness", fontSize = 12.sp, color = ThemeTokens.InkMuted)
                            Text("${(state.ledBrightness * 100f).roundToInt()}%", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = ThemeTokens.InkPrimary)
                        }
                        JiduSlider(
                            value = state.ledBrightness,
                            onValueChange = { b -> state.ledBrightness = b },
                            accent = Color(state.ledBaseColor)
                        )
                        JiduPillButton(
                            label = if (state.ledBusy) "Applying…" else "Apply Brightness",
                            icon = Icons.Rounded.Lightbulb,
                            tint = ThemeTokens.FiberBlue,
                            accentFill = true,
                            busy = state.ledBusy,
                            onClick = { state.applyLed(state.ledBaseColor, state.ledBrightness, true) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Presets", fontSize = 11.sp, color = ThemeTokens.InkMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            presets.forEach { sw ->
                                val argb = AColor.rgb((sw.red * 255).toInt(), (sw.green * 255).toInt(), (sw.blue * 255).toInt())
                                val isSel = state.ledEnabled && state.ledBaseColor == argb
                                val swScale by animateFloatAsState(if (isSel) 1.18f else 1f, MotionSystem.bouncySpring(), label = "swS")
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .graphicsLayer { scaleX = swScale; scaleY = swScale }
                                        .clip(CircleShape)
                                        .background(sw)
                                        .border(if (isSel) 2.dp else 0.8.dp, if (isSel) Color.White else ThemeTokens.BorderHair, CircleShape)
                                        .clickable { state.applyLed(argb, state.ledBrightness, true) }
                                )
                            }
                        }
                    }
                    AnimatedVisibility(visible = state.ledHistory.isNotEmpty()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Recent", fontSize = 11.sp, color = ThemeTokens.InkMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                state.ledHistory.forEach { cInt ->
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color(cInt))
                                            .border(0.8.dp, ThemeTokens.BorderHair, CircleShape)
                                            .clickable { state.applyLed(cInt, state.ledBrightness, true) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "ctrl_svc") {
            JiduSectionCard(
                index = 1,
                title = "Service Management",
                subtitle = "${state.svcHistory.size} operations recorded",
                trailing = {
                    JiduPillButton(
                        label = if (expandSvcHistory) "Hide Log" else "History",
                        tint = ThemeTokens.InkMuted,
                        onClick = { expandSvcHistory = !expandSvcHistory }
                    )
                }
            ) {
                val ops = remember {
                    listOf(
                        Triple("Restart SSH", Icons.Rounded.RestartAlt, Pair(ThemeTokens.FiberBlue, "/etc/init.d/idu-ssh restart 2>&1 || /etc/init.d/dropbear restart 2>&1")),
                        Triple("Restart DNS", Icons.Rounded.Dns, Pair(ThemeTokens.SignalCyan, "/etc/init.d/dnsmasq restart 2>&1 && echo ok")),
                        Triple("Backup /etc", Icons.Rounded.Archive, Pair(ThemeTokens.WarmAmber, "tar -czf /tmp/etc-config-backup.tar.gz /etc/config 2>&1 && ls -lh /tmp/etc-config-backup.tar.gz")),
                        Triple("System Log", Icons.Rounded.Terminal, Pair(ThemeTokens.RootGreen, "logread 2>/dev/null | tail -n 60")),
                        Triple("Kernel Log", Icons.Rounded.Memory, Pair(Color(0xFF6366F1), "dmesg | tail -n 50")),
                        Triple("Reboot Router", Icons.Rounded.PowerSettingsNew, Pair(ThemeTokens.SystemRed, "reboot"))
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ops.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (lbl, ico, spec) ->
                                val st = state.svcStatusMap[lbl] ?: ServiceStatus.IDLE
                                val stTxt = when (st) {
                                    ServiceStatus.RUNNING -> "Running…"
                                    ServiceStatus.SUCCESS -> "Done"
                                    ServiceStatus.ERROR -> "Failed"
                                    ServiceStatus.IDLE -> null
                                }
                                JiduActionTile(
                                    label = lbl,
                                    icon = ico,
                                    badgeColor = spec.first,
                                    danger = spec.first == ThemeTokens.SystemRed,
                                    busy = st == ServiceStatus.RUNNING,
                                    statusLabel = stTxt,
                                    onClick = {
                                        if (lbl == "Reboot Router") state.confirmReboot = true
                                        else state.runServiceOp(lbl, spec.second)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JiduActionTile(
                        label = "Root Password",
                        icon = Icons.Rounded.Lock,
                        badgeColor = ThemeTokens.FiberBlue,
                        onClick = { state.showRootPwDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                    JiduActionTile(
                        label = "Clear Saved Pass",
                        icon = Icons.Rounded.Key,
                        badgeColor = Color(0xFF4B5563),
                        onClick = {
                            Lamp.sshPassword = ""
                            state.prefs.edit().remove("ssh_password").apply()
                            state.svcOut = "Saved SSH password cleared."
                            state.showBanner("Saved SSH password cleared", ThemeTokens.FiberBlue)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                AnimatedVisibility(visible = expandSvcHistory && state.svcHistory.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.svcHistory.take(6).forEach { rec ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${rec.time} • ${rec.name}", fontSize = 11.sp, color = ThemeTokens.InkPrimary)
                                Text(rec.status, fontSize = 11.sp, color = if (rec.ok) ThemeTokens.RootGreen else ThemeTokens.SystemRed)
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ThemeTokens.ConsoleSurface)
                        .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(state.svcOut, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = ThemeTokens.InkMuted)
                }
            }
        }

        item(key = "ctrl_app") {
            val st = state.updateState
            JiduSectionCard(index = 2, title = "Application & Updates") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("airfiber jbr3ak", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
                        Text("v${installedVer(state.activity)} • JIDU 6j01 / 6j11", fontSize = 12.sp, color = ThemeTokens.InkMuted)
                    }
                    JiduPillButton(
                        label = when (st) {
                            is UpdateState.Checking -> "Checking"
                            is UpdateState.Downloading -> "${(st.progress * 100f).roundToInt()}%"
                            is UpdateState.Ready -> "Install"
                            else -> "Check Updates"
                        },
                        icon = Icons.Rounded.Download,
                        tint = ThemeTokens.FiberBlue,
                        accentFill = true,
                        busy = st is UpdateState.Checking || st is UpdateState.Downloading,
                        onClick = {
                            if (st is UpdateState.Ready) state.installApk(st.file)
                            else state.checkAndDownloadUpdate()
                        }
                    )
                }
                AnimatedVisibility(visible = st is UpdateState.Downloading) {
                    if (st is UpdateState.Downloading) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            JiduLinearProgress(progress = st.progress, accent = ThemeTokens.FiberBlue, height = 7.dp)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = if (st.total > 0L) "${fmtBytes(st.downloaded)} / ${fmtBytes(st.total)}" else fmtBytes(st.downloaded),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = ThemeTokens.InkMuted
                                )
                                Text(
                                    text = "${(st.progress * 100f).roundToInt()}%",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ThemeTokens.FiberBlue
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
