package com.mineogo.jidutool

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color as AColor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

data class DeviceInfo(
    val name: String,
    val ip: String,
    val mac: String,
    val blocked: Boolean,
    val expiryEpoch: Long = 0L
)

data class TelemetrySample(val value: Float, val timeLabel: String)

data class DiagEntry(val tool: String, val target: String, val durationMs: Long, val ok: Boolean, val output: String, val time: String)

data class FileEntry(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val sizeBytes: Long,
    val perms: String,
    val owner: String,
    val modified: String
)

data class SvcOpRecord(val name: String, val status: String, val ok: Boolean, val time: String)

enum class ServiceStatus { IDLE, RUNNING, SUCCESS, ERROR }

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Downloading(val tag: String, val progress: Float, val downloaded: Long, val total: Long) : UpdateState
    data class Ready(val tag: String, val file: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

fun fmtBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.ROOT, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.ROOT, "%.1f MB", mb)
    return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0)
}

fun parseVer(v: String): IntArray {
    val clean = v.trim().removePrefix("v").removePrefix("V")
    val nums = clean.split(Regex("[^0-9]+")).filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
    return if (nums.isEmpty()) intArrayOf(0) else nums.toIntArray()
}

fun cmpVer(a: String, b: String): Int {
    val va = parseVer(a)
    val vb = parseVer(b)
    val n = maxOf(va.size, vb.size)
    for (i in 0 until n) {
        val ai = if (i < va.size) va[i] else 0
        val bi = if (i < vb.size) vb[i] else 0
        if (ai != bi) return ai.compareTo(bi)
    }
    return 0
}

fun hostOf(raw: String): String {
    val s = raw.trim().let { if (it.startsWith("http")) it else "https://$it" }
    return try {
        URI(s).host?.takeIf { it.isNotEmpty() } ?: "192.168.31.1"
    } catch (_: Exception) {
        "192.168.31.1"
    }
}

fun isAuthErr(e: Throwable): Boolean {
    val m = (e.message ?: "").lowercase(Locale.ROOT)
    return m.contains("auth fail") || m.contains("userauth") || m.contains("authentication") || m.contains("password")
}

fun installedVer(ctx: Context): String = try {
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.6"
} catch (_: Exception) {
    "1.6"
}

@Stable
class JiduState(val activity: ComponentActivity, val prefs: SharedPreferences) {
    private val ioPool: ExecutorService = Executors.newFixedThreadPool(4)
    private var cachedWheel: Lamp.Wheel? = null

    var isAppForeground by mutableStateOf(true)
    var targetHost by mutableStateOf(prefs.getString("jailbroken_host", "192.168.31.1") ?: "192.168.31.1")
    var urlInput by mutableStateOf(prefs.getString("last_url", "https://192.168.31.1") ?: "https://192.168.31.1")
    var passInput by mutableStateOf("Jiocentrum")
    var isJailbroken by mutableStateOf(prefs.getBoolean("is_jailbroken", false))
    var isVerified by mutableStateOf(false)
    var verifying by mutableStateOf(false)
    var verifyError by mutableStateOf<String?>(null)
    var statusText by mutableStateOf(if (isJailbroken) "Verifying SSH…" else "Ready")
    var modelText by mutableStateOf("JIDU 6j01 / 6j11")
    var latencyMs by mutableLongStateOf(0L)
    var connectedSinceMs by mutableLongStateOf(0L)
    var bootSsh by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var exploitProgress by mutableFloatStateOf(0f)

    var compactDashboard by mutableStateOf(prefs.getBoolean("compact_dash", false))
    var showChartWidget by mutableStateOf(prefs.getBoolean("w_charts", true))
    var showStorageWidget by mutableStateOf(prefs.getBoolean("w_storage", true))
    var showUnlockWidget by mutableStateOf(prefs.getBoolean("w_unlock", true))

    val logs = mutableStateListOf("[boot] ready")
    var telemetryPaused by mutableStateOf(false)
    var telemetryRangeIdx by mutableIntStateOf(0)
    var refreshingOverview by mutableStateOf(false)
    var refreshingCpuRam by mutableStateOf(false)
    var refreshingNet by mutableStateOf(false)
    var telemetryPulse by mutableIntStateOf(0)

    var cpuText by mutableStateOf("—")
    var cpuRaw by mutableFloatStateOf(0f)
    var ramText by mutableStateOf("—")
    var ramPct by mutableIntStateOf(0)
    var ramUsedLabel by mutableStateOf("—")
    var ramTotalLabel by mutableStateOf("—")
    var dlText by mutableStateOf("—")
    var dlRawKb by mutableFloatStateOf(0f)
    var ulText by mutableStateOf("—")
    var ulRawKb by mutableFloatStateOf(0f)
    var uptimeText by mutableStateOf("—")
    var loadText by mutableStateOf("—")
    var diskText by mutableStateOf("—")
    var diskAvailText by mutableStateOf("—")
    var diskPct by mutableIntStateOf(0)
    var diskDetails by mutableStateOf("")

    val cpuHist = mutableStateListOf<TelemetrySample>()
    val ramHist = mutableStateListOf<TelemetrySample>()
    val dlHist = mutableStateListOf<TelemetrySample>()
    val ulHist = mutableStateListOf<TelemetrySample>()

    private var prevCpuTotal = 0L
    private var prevCpuIdle = 0L
    private var prevRx = 0L
    private var prevTx = 0L
    private var prevNetMs = 0L

    var sshPassPrompt by mutableStateOf(false)
    var sshPassDraft by mutableStateOf("")

    var termOut by mutableStateOf("SSH session ready.\n")
    var termCmd by mutableStateOf("")
    var termCmdRunning by mutableStateOf(false)
    var termCancelFlag = false
    var termExecDurationMs by mutableLongStateOf(0L)
    var termExpanded by mutableStateOf(false)
    var termFontSizeSp by mutableIntStateOf(prefs.getInt("term_font_sp", 12))
    var termThemeIdx by mutableIntStateOf(prefs.getInt("term_theme_idx", 0))
    var termSearchQuery by mutableStateOf("")
    val termHistory = mutableStateListOf<String>()

    var netSection by mutableIntStateOf(0)
    val devices = mutableStateListOf<DeviceInfo>()
    var devicesVersion by mutableIntStateOf(0)
    val deviceHistory = mutableStateMapOf<String, String>()
    var loadingDevices by mutableStateOf(false)
    var deviceQuery by mutableStateOf("")
    var deviceSortIdx by mutableIntStateOf(0)
    var deviceFilterBlocked by mutableStateOf(false)
    var detailDevice by mutableStateOf<DeviceInfo?>(null)
    var speedTarget by mutableStateOf<DeviceInfo?>(null)

    val fwRules = mutableStateListOf<String>()
    val redirRules = mutableStateListOf<String>()
    var fwVersion by mutableIntStateOf(0)
    var fwQuery by mutableStateOf("")
    var fwError by mutableStateOf<String?>(null)
    var loadingFw by mutableStateOf(false)
    var showBlockDialog by mutableStateOf(false)
    var showFwdDialog by mutableStateOf(false)
    var showRedirDialog by mutableStateOf(false)
    var pendingDeleteFw by mutableStateOf<Pair<Boolean, String>?>(null)

    var netOut by mutableStateOf("Run Ping, Traceroute, or DNS lookup to inspect connectivity.")
    var netHost by mutableStateOf("1.1.1.1")
    var activeDiagTool by mutableStateOf<String?>(null)
    var lastDiagOk by mutableStateOf<Boolean?>(null)
    var lastDiagMs by mutableLongStateOf(0L)
    val diagHistory = mutableStateListOf<DiagEntry>()

    var fmPath by mutableStateOf("/")
    val fmBackStack = mutableStateListOf<String>()
    val fmEntries = mutableStateListOf<FileEntry>()
    var filesVersion by mutableIntStateOf(0)
    val fmSelectedPaths = mutableStateListOf<String>()
    var fmSelectionMode by mutableStateOf(false)
    var loadingFiles by mutableStateOf(false)
    var fmError by mutableStateOf<String?>(null)
    var fmSearch by mutableStateOf("")
    var fmSortIdx by mutableIntStateOf(0)
    var editingFile by mutableStateOf<Pair<String, String>?>(null)
    var propsEntry by mutableStateOf<FileEntry?>(null)

    var ledBaseColor by mutableIntStateOf(AColor.CYAN)
    var ledAppliedColor by mutableIntStateOf(AColor.BLACK)
    var ledBrightness by mutableFloatStateOf(1f)
    var ledEnabled by mutableStateOf(false)
    var ledBusy by mutableStateOf(false)
    val ledHistory = mutableStateListOf<Int>()

    var svcOut by mutableStateOf("Service output appears here.")
    val svcStatusMap = mutableStateMapOf<String, ServiceStatus>()
    val svcHistory = mutableStateListOf<SvcOpRecord>()
    var confirmReboot by mutableStateOf(false)
    var showRootPwDialog by mutableStateOf(false)

    var updateState by mutableStateOf<UpdateState>(UpdateState.Idle)
    var updateCancelled = false

    var banner by mutableStateOf<BannerState?>(null)

    init {
        val rawHist = prefs.getString("term_hist", "") ?: ""
        rawHist.split("\n").filter { it.isNotBlank() }.forEach { termHistory.add(it) }
    }

    fun runIo(task: () -> Unit) {
        if (!ioPool.isShutdown) ioPool.execute(task)
    }

    fun getOrCreateWheel(ctx: Context): Lamp.Wheel {
        val existing = cachedWheel
        if (existing != null) return existing
        return Lamp.Wheel(ctx.applicationContext).also { cachedWheel = it }
    }

    fun dispose() {
        updateCancelled = true
        cachedWheel?.setPick(null)
        cachedWheel = null
        ioPool.shutdownNow()
    }

    fun showBanner(text: String, color: Color = ThemeTokens.RootGreen, ok: Boolean = true) {
        activity.runOnUiThread {
            banner = BannerState(text, color, ok)
        }
    }

    fun copyText(label: String, text: String, toast: String) {
        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        showBanner(toast, ThemeTokens.RootGreen, true)
    }

    fun log(msg: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date())
        activity.runOnUiThread {
            logs.add("$stamp $msg")
            if (logs.size > 160) logs.removeAt(0)
        }
    }

    fun handleSshError(e: Exception) {
        if (isAuthErr(e)) {
            activity.runOnUiThread { sshPassPrompt = true }
        }
    }

    fun saveDashPrefs() {
        prefs.edit()
            .putBoolean("compact_dash", compactDashboard)
            .putBoolean("w_charts", showChartWidget)
            .putBoolean("w_storage", showStorageWidget)
            .putBoolean("w_unlock", showUnlockWidget)
            .apply()
    }

    private fun pushSample(list: MutableList<TelemetrySample>, value: Float, label: String) {
        list.add(TelemetrySample(value, label))
        if (list.size > 180) list.removeAt(0)
    }

    fun visibleSamples(list: List<TelemetrySample>): List<TelemetrySample> {
        val count = when (telemetryRangeIdx) {
            0 -> 14
            1 -> 48
            else -> 160
        }
        return if (list.size <= count) list else list.takeLast(count)
    }

    fun checkBoot() {
        runIo {
            try {
                val res = Lamp.ssh(targetHost, "[ -e /etc/rc.d/S99idu-ssh ] && echo ON || echo OFF").trim()
                activity.runOnUiThread { bootSsh = res == "ON" }
            } catch (e: Exception) {
                handleSshError(e)
            }
        }
    }

    fun toggleBootSsh(enable: Boolean) {
        val cmd = if (enable) {
            "if [ ! -x /etc/init.d/idu-ssh ]; then cat > /etc/init.d/idu-ssh <<'INIT'\n#!/bin/sh /etc/rc.common\nSTART=99\nSTOP=01\nstart() { passwd -d root >/dev/null 2>&1; (dropbear -B -R -p 0.0.0.0:22 || dropbear -R -p 0.0.0.0:22) >/dev/null 2>&1; return 0; }\nstop() { killall dropbear >/dev/null 2>&1; return 0; }\nreload() { start; }\nINIT\nchmod +x /etc/init.d/idu-ssh; fi; ln -sf ../init.d/idu-ssh /etc/rc.d/S99idu-ssh; ln -sf ../init.d/idu-ssh /etc/rc.d/K01idu-ssh; echo ON"
        } else {
            "rm -f /etc/rc.d/S99idu-ssh /etc/rc.d/K01idu-ssh; echo OFF"
        }
        runIo {
            try {
                val res = Lamp.ssh(targetHost, cmd).trim()
                activity.runOnUiThread {
                    bootSsh = res.endsWith("ON")
                    showBanner(if (bootSsh) "SSH on Boot enabled" else "SSH on Boot disabled", ThemeTokens.FiberBlue)
                }
            } catch (e: Exception) {
                handleSshError(e)
                showBanner("Failed to toggle Boot SSH", ThemeTokens.SystemRed, false)
            }
        }
    }

    fun verify(fromPull: Boolean = false) {
        if (urlInput.isNotBlank()) targetHost = hostOf(urlInput)
        val h = targetHost
        verifying = true
        verifyError = null
        if (fromPull) refreshingOverview = true
        statusText = "Verifying $h…"
        runIo {
            val t0 = System.currentTimeMillis()
            if (!Rig.portOpen(h, 22)) {
                activity.runOnUiThread {
                    verifying = false
                    refreshingOverview = false
                    isVerified = false
                    verifyError = "SSH port 22 closed on $h"
                    statusText = if (isJailbroken) "Saved • Offline" else "Not Jailbroken"
                }
                return@runIo
            }
            try {
                val out = Lamp.ssh(h, "id -u; echo '::'; cat /tmp/sysinfo/model 2>/dev/null || uname -m").trim()
                val rtt = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                val parts = out.split("::")
                val uid = parts.getOrNull(0)?.trim() ?: ""
                val mdl = parts.getOrNull(1)?.trim().orEmpty()
                    .replace("Qualcomm Technologies, Inc. ", "")
                    .replace("Qualcomm Technologies ", "")
                    .ifEmpty { "JIDU Router" }
                activity.runOnUiThread {
                    verifying = false
                    refreshingOverview = false
                    latencyMs = rtt
                    if (uid == "0") {
                        if (!isVerified) connectedSinceMs = System.currentTimeMillis()
                        isJailbroken = true
                        isVerified = true
                        verifyError = null
                        modelText = mdl
                        statusText = "Verified • SSH Online"
                        prefs.edit().putBoolean("is_jailbroken", true).putString("jailbroken_host", h).apply()
                        log("[chk] verified uid=0 • $mdl (${rtt}ms)")
                        showBanner("Connected • $mdl (${rtt}ms)", ThemeTokens.RootGreen)
                        checkBoot()
                        fetchTelemetryOnce()
                    } else {
                        isVerified = false
                        verifyError = "SSH connected as uid=$uid instead of root"
                        statusText = "Unverified"
                    }
                }
            } catch (e: Exception) {
                activity.runOnUiThread {
                    verifying = false
                    refreshingOverview = false
                    verifyError = e.message ?: "Authentication error"
                    statusText = "Auth Required"
                }
                log("[chk] ${e.message}")
                handleSshError(e)
            }
        }
    }

    fun startExploit() {
        busy = true
        exploitProgress = 0.08f
        prefs.edit().putString("last_url", urlInput).apply()
        runIo {
            try {
                val rig = Rig(urlInput, passInput, Rig.Sink { line ->
                    log(line)
                    val p = when {
                        line.contains("[01]") -> 0.15f
                        line.contains("[03]") -> 0.30f
                        line.contains("[04]") -> 0.50f
                        line.contains("[06]") -> 0.72f
                        line.contains("[08]") -> 0.85f
                        line.contains("SSH ONLINE") -> 1.0f
                        else -> exploitProgress
                    }
                    activity.runOnUiThread { exploitProgress = p }
                })
                targetHost = rig.host
                if (rig.unlock()) {
                    activity.runOnUiThread {
                        exploitProgress = 1f
                        isJailbroken = true
                        prefs.edit().putBoolean("is_jailbroken", true).putString("jailbroken_host", rig.host).apply()
                    }
                    verify()
                }
            } catch (e: Exception) {
                log("[err] ${e.message}")
                showBanner("Exploit failed: ${e.message}", ThemeTokens.SystemRed, false)
            } finally {
                activity.runOnUiThread {
                    busy = false
                    exploitProgress = 0f
                }
            }
        }
    }

    fun fetchTelemetryOnce(cpuRamOnly: Boolean = false, netOnly: Boolean = false) {
        if (!isVerified) return
        if (cpuRamOnly) refreshingCpuRam = true
        if (netOnly) refreshingNet = true
        runIo {
            try {
                val cmd = "echo '@@C@@'; head -n 1 /proc/stat; echo '@@M@@'; grep -E '^(MemTotal|MemAvailable|MemFree|Buffers|Cached):' /proc/meminfo; echo '@@N@@'; cat /proc/net/dev; echo '@@U@@'; uptime; echo '@@L@@'; cat /proc/loadavg; echo '@@D@@'; df -h"
                val out = Lamp.ssh(targetHost, cmd)
                val now = System.currentTimeMillis()
                val stamp = SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date(now))
                val sec = out.split("@@")
                activity.runOnUiThread {
                    refreshingCpuRam = false
                    refreshingNet = false
                    var i = 0
                    while (i < sec.size - 1) {
                        val k = sec[i].trim()
                        val v = sec[i + 1].trim()
                        when (k) {
                            "C" -> {
                                val p = v.split(Regex("\\s+"))
                                if (p.size >= 5) {
                                    val user = p[1].toLongOrNull() ?: 0L
                                    val nice = p[2].toLongOrNull() ?: 0L
                                    val sys = p[3].toLongOrNull() ?: 0L
                                    val idle = p[4].toLongOrNull() ?: 0L
                                    val tot = user + nice + sys + idle
                                    if (prevCpuTotal > 0L && tot > prevCpuTotal) {
                                        val pct = (((tot - prevCpuTotal) - (idle - prevCpuIdle)) * 100f / (tot - prevCpuTotal)).coerceIn(0f, 100f)
                                        cpuRaw = pct
                                        cpuText = String.format(Locale.ROOT, "%.1f%%", pct)
                                        pushSample(cpuHist, pct / 100f, stamp)
                                    }
                                    prevCpuTotal = tot
                                    prevCpuIdle = idle
                                }
                            }
                            "M" -> {
                                var total = 0L; var avail = 0L; var free = 0L; var buf = 0L; var cache = 0L
                                v.lines().forEach { ln ->
                                    val kb = ln.trim().split(Regex("\\s+")).getOrNull(1)?.toLongOrNull() ?: 0L
                                    when {
                                        ln.startsWith("MemTotal:") -> total = kb
                                        ln.startsWith("MemAvailable:") -> avail = kb
                                        ln.startsWith("MemFree:") -> free = kb
                                        ln.startsWith("Buffers:") -> buf = kb
                                        ln.startsWith("Cached:") -> cache = kb
                                    }
                                }
                                if (total > 0L) {
                                    val usedB = ((total - if (avail > 0L) avail else free + buf + cache).coerceAtLeast(0L)) * 1024L
                                    val totalB = total * 1024L
                                    val pct = (usedB * 100L / totalB).toInt().coerceIn(0, 100)
                                    ramPct = pct
                                    ramUsedLabel = fmtBytes(usedB)
                                    ramTotalLabel = fmtBytes(totalB)
                                    ramText = "$ramUsedLabel ($pct%)"
                                    pushSample(ramHist, pct / 100f, stamp)
                                }
                            }
                            "N" -> {
                                var rx = 0L; var tx = 0L
                                v.lines().forEach { ln ->
                                    if (ln.contains(":") && !ln.trim().startsWith("lo:")) {
                                        val cols = ln.substringAfter(":").trim().split(Regex("\\s+"))
                                        if (cols.size >= 9) {
                                            rx += cols[0].toLongOrNull() ?: 0L
                                            tx += cols[8].toLongOrNull() ?: 0L
                                        }
                                    }
                                }
                                if (prevNetMs > 0L && now > prevNetMs) {
                                    val dt = ((now - prevNetMs) / 1000f).coerceAtLeast(0.2f)
                                    val rxSpeed = ((rx - prevRx).coerceAtLeast(0L) / 1024f / dt)
                                    val txSpeed = ((tx - prevTx).coerceAtLeast(0L) / 1024f / dt)
                                    dlRawKb = rxSpeed
                                    ulRawKb = txSpeed
                                    dlText = fmtBytes((rxSpeed * 1024f).toLong()) + "/s"
                                    ulText = fmtBytes((txSpeed * 1024f).toLong()) + "/s"
                                    pushSample(dlHist, (rxSpeed / 4096f).coerceIn(0.03f, 1f), stamp)
                                    pushSample(ulHist, (txSpeed / 2048f).coerceIn(0.03f, 1f), stamp)
                                }
                                prevRx = rx; prevTx = tx; prevNetMs = now
                            }
                            "U" -> uptimeText = v.substringAfter("up ", v).substringBefore(",").trim()
                            "L" -> loadText = v.split(Regex("\\s+")).firstOrNull() ?: v
                            "D" -> {
                                diskDetails = v.lines().take(6).joinToString("\n")
                                val rootLine = v.lines().firstOrNull { it.trim().endsWith(" /") } ?: v.lines().getOrNull(1)
                                if (rootLine != null) {
                                    val p = rootLine.trim().split(Regex("\\s+"))
                                    if (p.size >= 5) {
                                        diskText = "${p[2]} / ${p[1]}"
                                        diskAvailText = "${p[3]} free"
                                        diskPct = p[4].removeSuffix("%").toIntOrNull() ?: 0
                                    }
                                }
                            }
                        }
                        i += 1
                    }
                    telemetryPulse += 1
                }
            } catch (_: Exception) {
                activity.runOnUiThread {
                    refreshingCpuRam = false
                    refreshingNet = false
                }
            }
        }
    }

    fun runTerminalCommand(raw: String) {
        val c = raw.trim()
        if (c.isEmpty() || termCmdRunning) return
        termCmd = ""
        if (termHistory.firstOrNull() != c) {
            termHistory.add(0, c)
            if (termHistory.size > 20) termHistory.removeAt(termHistory.lastIndex)
            prefs.edit().putString("term_hist", termHistory.joinToString("\n")).apply()
        }
        termCancelFlag = false
        termCmdRunning = true
        val startMs = System.currentTimeMillis()
        termOut += "\n$ $c\n"
        runIo {
            try {
                val res = Lamp.ssh(targetHost, c)
                val dt = System.currentTimeMillis() - startMs
                activity.runOnUiThread {
                    if (!termCancelFlag) {
                        termExecDurationMs = dt
                        val next = termOut + res.ifEmpty { "(ok)\n" }
                        termOut = if (next.length > 24000) next.takeLast(24000) else next
                    } else {
                        termOut += "[stopped]\n"
                    }
                    termCmdRunning = false
                }
            } catch (e: Exception) {
                val dt = System.currentTimeMillis() - startMs
                activity.runOnUiThread {
                    termExecDurationMs = dt
                    termCmdRunning = false
                    termOut += "[err] ${e.message}\n"
                }
                handleSshError(e)
            }
        }
    }

    fun saveTerminalOutput() {
        val name = "jidu-term-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date()) + ".txt"
        runIo {
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    val cv = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, name)
                        put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val uri = activity.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
                    if (uri != null) {
                        activity.contentResolver.openOutputStream(uri)?.use {
                            it.write(termOut.toByteArray(StandardCharsets.UTF_8))
                        }
                        showBanner("Saved Downloads/$name", ThemeTokens.RootGreen)
                        return@runIo
                    }
                }
                val file = File(activity.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: activity.filesDir, name)
                file.writeText(termOut)
                showBanner("Saved $name", ThemeTokens.RootGreen)
            } catch (_: Exception) {
                activity.runOnUiThread { copyText("term", termOut, "Saved to clipboard") }
            }
        }
    }

    fun loadDevices() {
        loadingDevices = true
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date())
        runIo {
            try {
                val out = Lamp.ssh(targetHost, "echo '@@L@@'; cat /tmp/dhcp.leases 2>/dev/null; echo '@@B@@'; iptables -S FORWARD 2>/dev/null | grep -i DROP || true")
                val parts = out.split("@@B@@")
                val leases = parts.getOrNull(0)?.replace("@@L@@", "")?.trim().orEmpty()
                val blocked = parts.getOrNull(1)?.lowercase(Locale.ROOT).orEmpty()
                val list = mutableListOf<DeviceInfo>()
                leases.lines().forEach { ln ->
                    val f = ln.trim().split(Regex("\\s+"))
                    if (f.size >= 4) {
                        val exp = f[0].toLongOrNull() ?: 0L
                        val mac = f[1].lowercase(Locale.ROOT)
                        val name = if (f[3] == "*") "Unknown" else f[3]
                        list.add(DeviceInfo(name, f[2], mac, blocked.contains(mac), exp))
                    }
                }
                activity.runOnUiThread {
                    devices.clear()
                    devices.addAll(list)
                    devicesVersion += 1
                    list.forEach { d ->
                        deviceHistory[d.mac] = "Seen $stamp • ${d.ip}"
                    }
                    loadingDevices = false
                }
            } catch (e: Exception) {
                activity.runOnUiThread { loadingDevices = false }
                handleSshError(e)
            }
        }
    }

    fun loadFwAndRedir() {
        loadingFw = true
        fwError = null
        runIo {
            try {
                val out = Lamp.ssh(targetHost, "echo '@@F@@'; iptables -S FORWARD 2>/dev/null | grep -E 'DROP|REJECT' || true; echo '@@R@@'; iptables -t nat -S PREROUTING 2>/dev/null | grep DNAT || true")
                val parts = out.split("@@R@@")
                val fList = parts.getOrNull(0)?.replace("@@F@@", "")?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
                val rList = parts.getOrNull(1)?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
                activity.runOnUiThread {
                    fwRules.clear(); fwRules.addAll(fList)
                    redirRules.clear(); redirRules.addAll(rList)
                    fwVersion += 1
                    loadingFw = false
                }
            } catch (e: Exception) {
                activity.runOnUiThread {
                    loadingFw = false
                    fwError = e.message ?: "Failed loading rules"
                }
                handleSshError(e)
            }
        }
    }

    fun deleteRuleConfirmed(isNat: Boolean, rule: String) {
        if (!rule.startsWith("-A ")) return
        val cmd = if (isNat) "iptables -t nat -D ${rule.substring(3)}" else "iptables -D ${rule.substring(3)}"
        runIo {
            try {
                Lamp.ssh(targetHost, cmd)
                loadFwAndRedir()
                showBanner("Rule removed", ThemeTokens.WarmAmber)
            } catch (e: Exception) {
                handleSshError(e)
                showBanner("Failed to delete rule", ThemeTokens.SystemRed, false)
            }
        }
    }

    fun runDiagnostic(tool: String, baseCmd: String) {
        val h = netHost.replace(Regex("[^a-zA-Z0-9.:_-]"), "").ifEmpty { "1.1.1.1" }
        activeDiagTool = tool
        val t0 = System.currentTimeMillis()
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date())
        runIo {
            try {
                val res = Lamp.ssh(targetHost, "$baseCmd '$h' 2>&1")
                val dt = System.currentTimeMillis() - t0
                val ok = !res.contains("bad address", true) && !res.contains("100% packet loss", true) && !res.contains("unreachable", true)
                activity.runOnUiThread {
                    activeDiagTool = null
                    lastDiagOk = ok
                    lastDiagMs = dt
                    netOut = res.ifEmpty { "(no output)" }
                    diagHistory.add(0, DiagEntry(tool, h, dt, ok, netOut, stamp))
                    if (diagHistory.size > 12) diagHistory.removeAt(diagHistory.lastIndex)
                }
            } catch (e: Exception) {
                val dt = System.currentTimeMillis() - t0
                activity.runOnUiThread {
                    activeDiagTool = null
                    lastDiagOk = false
                    lastDiagMs = dt
                    netOut = "[err] ${e.message}"
                }
                handleSshError(e)
            }
        }
    }

    fun loadDir(path: String, pushBack: Boolean = false) {
        val clean = if (path.isBlank()) "/" else path
        if (pushBack && fmPath != clean) fmBackStack.add(fmPath)
        val safe = clean.replace("'", "'\\''")
        loadingFiles = true
        fmError = null
        fmSelectionMode = false
        fmSelectedPaths.clear()
        val regex = Regex("""^([dl\-][rwxstST\-]{9}\S*)\s+\d+\s+(\S+)\s+(\S+)\s+(\d+)\s+(.{12})\s+(.+)$""")
        runIo {
            try {
                val out = Lamp.ssh(targetHost, "ls -lAp '$safe' 2>&1")
                val lines = out.lines()
                if (lines.any { it.contains("Permission denied") || it.contains("No such file") || it.contains("Not a directory") } && lines.size <= 2) {
                    activity.runOnUiThread {
                        loadingFiles = false
                        fmError = out.trim()
                    }
                    return@runIo
                }
                val parsed = mutableListOf<FileEntry>()
                lines.forEach { ln ->
                    val tr = ln.trimEnd()
                    if (tr.isEmpty() || tr.startsWith("total ")) return@forEach
                    val m = regex.matchEntire(tr)
                    if (m != null) {
                        val perms = m.groupValues[1]
                        val owner = "${m.groupValues[2]}:${m.groupValues[3]}"
                        val size = m.groupValues[4].toLongOrNull() ?: 0L
                        val mod = m.groupValues[5].trim()
                        var rawName = m.groupValues[6].trim()
                        val isDir = perms.startsWith("d") || rawName.endsWith("/")
                        if (rawName.contains(" -> ")) rawName = rawName.substringBefore(" -> ")
                        rawName = rawName.removeSuffix("/")
                        if (rawName != "." && rawName != ".." && rawName.isNotEmpty()) {
                            val full = if (clean == "/") "/$rawName" else "$clean/$rawName"
                            parsed.add(FileEntry(rawName, full, isDir, size, perms, owner, mod))
                        }
                    }
                }
                activity.runOnUiThread {
                    fmPath = clean
                    fmEntries.clear()
                    fmEntries.addAll(parsed)
                    filesVersion += 1
                    loadingFiles = false
                }
            } catch (e: Exception) {
                activity.runOnUiThread {
                    loadingFiles = false
                    fmError = e.message ?: "Failed listing directory"
                }
                handleSshError(e)
            }
        }
    }

    fun scaleColorByBrightness(color: Int, b: Float): Int {
        val factor = b.coerceIn(0f, 1f)
        val r = (AColor.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (AColor.green(color) * factor).toInt().coerceIn(0, 255)
        val bl = (AColor.blue(color) * factor).toInt().coerceIn(0, 255)
        return AColor.rgb(r, g, bl)
    }

    fun applyLed(baseColor: Int, brightness: Float, turnOn: Boolean = true) {
        ledBaseColor = baseColor
        ledBrightness = brightness
        ledEnabled = turnOn && baseColor != AColor.BLACK
        val finalColor = if (ledEnabled) scaleColorByBrightness(baseColor, brightness) else AColor.BLACK
        ledAppliedColor = finalColor
        if (ledEnabled && ledHistory.firstOrNull() != baseColor) {
            ledHistory.add(0, baseColor)
            if (ledHistory.size > 6) ledHistory.removeAt(ledHistory.lastIndex)
        }
        ledBusy = true
        runIo {
            var ok = true
            Lamp.apply(targetHost, finalColor) { msg ->
                log(msg)
                if (msg.contains("failed")) ok = false
            }
            activity.runOnUiThread {
                ledBusy = false
                showBanner(
                    if (ok) (if (ledEnabled) "LED updated" else "LED turned off") else "LED command failed",
                    if (ok) ThemeTokens.RootGreen else ThemeTokens.SystemRed,
                    ok
                )
            }
        }
    }

    fun runServiceOp(name: String, cmd: String) {
        if (svcStatusMap[name] == ServiceStatus.RUNNING) return
        svcStatusMap[name] = ServiceStatus.RUNNING
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date())
        runIo {
            try {
                val res = Lamp.ssh(targetHost, cmd)
                activity.runOnUiThread {
                    svcStatusMap[name] = ServiceStatus.SUCCESS
                    svcOut = res.ifEmpty { "(done)" }
                    svcHistory.add(0, SvcOpRecord(name, "Success", true, stamp))
                    if (svcHistory.size > 15) svcHistory.removeAt(svcHistory.lastIndex)
                    showBanner("$name completed", ThemeTokens.RootGreen)
                }
            } catch (e: Exception) {
                activity.runOnUiThread {
                    svcStatusMap[name] = ServiceStatus.ERROR
                    svcOut = "[err] ${e.message}"
                    svcHistory.add(0, SvcOpRecord(name, e.message ?: "Error", false, stamp))
                    if (svcHistory.size > 15) svcHistory.removeAt(svcHistory.lastIndex)
                }
                handleSshError(e)
            }
        }
    }

    private fun openFollowingRedirects(rawUrl: String): HttpURLConnection {
        var cur = rawUrl
        var redirects = 0
        while (redirects < 7) {
            val con = URL(cur).openConnection() as HttpURLConnection
            con.instanceFollowRedirects = false
            con.setRequestProperty("User-Agent", "airfiber-jbr3ak")
            con.connectTimeout = 12000
            con.readTimeout = 20000
            con.connect()
            val code = con.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = con.getHeaderField("Location")
                con.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Empty redirect")
                cur = URL(URL(cur), loc).toString()
                redirects += 1
                continue
            }
            return con
        }
        throw IllegalStateException("Too many redirects")
    }

    fun checkAndDownloadUpdate() {
        if (updateState is UpdateState.Checking || updateState is UpdateState.Downloading) return
        updateCancelled = false
        updateState = UpdateState.Checking
        log("[upd] checking…")
        showBanner("Checking GitHub releases…", ThemeTokens.FiberBlue, ok = false)
        runIo {
            try {
                val con = openFollowingRedirects("https://api.github.com/repos/MINEOGO/JIDU-JBR3AK/releases/latest")
                val code = con.responseCode
                if (code != 200) {
                    con.disconnect()
                    activity.runOnUiThread { updateState = UpdateState.Failed("GitHub HTTP $code") }
                    showBanner("Update check HTTP $code", ThemeTokens.SystemRed, false)
                    return@runIo
                }
                val body = con.inputStream.bufferedReader().readText()
                con.disconnect()
                val rel = JSONObject(body)
                val tag = rel.optString("tag_name", "")
                val cur = installedVer(activity)
                var url = ""
                var sizeHint = -1L
                val assets: JSONArray? = rel.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        if (a.optString("name").endsWith(".apk")) {
                            url = a.optString("browser_download_url")
                            sizeHint = a.optLong("size", -1L)
                            break
                        }
                    }
                }
                if (url.isEmpty()) {
                    activity.runOnUiThread { updateState = UpdateState.Failed("No APK asset in release") }
                    return@runIo
                }
                if (cmpVer(tag, cur) <= 0) {
                    activity.runOnUiThread { updateState = UpdateState.Idle }
                    log("[upd] up to date ($tag)")
                    showBanner("Already on latest ($tag)", ThemeTokens.RootGreen)
                    return@runIo
                }
                log("[upd] downloading $tag…")
                activity.runOnUiThread {
                    updateState = UpdateState.Downloading(tag, 0f, 0L, sizeHint)
                }
                val dl = openFollowingRedirects(url)
                if (dl.responseCode !in 200..299) {
                    val c = dl.responseCode
                    dl.disconnect()
                    activity.runOnUiThread { updateState = UpdateState.Failed("Download HTTP $c") }
                    return@runIo
                }
                val totalLen = dl.contentLengthLong.takeIf { it > 0L } ?: sizeHint
                val tmp = File(activity.cacheDir, "airfiber-jbr3ak-update.apk.tmp")
                val outApk = File(activity.cacheDir, "airfiber-jbr3ak-update.apk")
                if (tmp.exists()) tmp.delete()
                dl.inputStream.use { input ->
                    FileOutputStream(tmp).use { output ->
                        val buf = ByteArray(8192)
                        var copied = 0L
                        var lastUiMs = 0L
                        while (true) {
                            if (updateCancelled) {
                                dl.disconnect()
                                tmp.delete()
                                activity.runOnUiThread { updateState = UpdateState.Idle }
                                showBanner("Download cancelled", ThemeTokens.WarmAmber, false)
                                return@runIo
                            }
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            copied += n
                            val nowMs = System.currentTimeMillis()
                            if (nowMs - lastUiMs >= 60L || (totalLen > 0L && copied >= totalLen)) {
                                lastUiMs = nowMs
                                val frac = if (totalLen > 0L) (copied.toFloat() / totalLen.toFloat()).coerceIn(0f, 1f) else 0f
                                val snapCopied = copied
                                activity.runOnUiThread {
                                    updateState = UpdateState.Downloading(tag, frac, snapCopied, totalLen)
                                }
                            }
                        }
                    }
                }
                dl.disconnect()
                if (outApk.exists()) outApk.delete()
                tmp.renameTo(outApk)
                prefs.edit().putString("last_release_tag", tag).apply()
                activity.runOnUiThread { updateState = UpdateState.Ready(tag, outApk) }
            } catch (e: Exception) {
                log("[upd] ${e.message}")
                activity.runOnUiThread { updateState = UpdateState.Failed(e.message ?: "Download failed") }
                showBanner("Update failed: ${e.message}", ThemeTokens.SystemRed, false)
            }
        }
    }

    fun installApk(apk: File) {
        val uri: Uri = FileProvider.getUriForFile(activity, "com.mineogo.jidutool.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        activity.startActivity(intent)
        updateState = UpdateState.Idle
    }
}
