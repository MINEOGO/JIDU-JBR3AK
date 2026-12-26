package com.mineogo.jidutool

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Entry : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val prefs = getSharedPreferences("jidu_prefs", MODE_PRIVATE)
        Lamp.sshPassword = prefs.getString("ssh_password", "") ?: ""
        setContent {
            val sfFont = FontFamily(Font(R.font.sf))
            val baseTypo = MaterialTheme.typography
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF4EF2A6),
                    secondary = Color(0xFF7BD8FF),
                    tertiary = Color(0xFF3CE096),
                    background = Color(0xFF07140F),
                    surface = Color(0xFF0D1F18),
                    surfaceVariant = Color(0xFF132A21),
                    onBackground = Color(0xFFF0FDF6),
                    onSurface = Color(0xFFF0FDF6),
                    onPrimary = Color(0xFF04140D)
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
                JiduLiquidGlassApp(this, prefs)
            }
        }
    }
}

private data class DeviceInfo(val name: String, val ip: String, val mac: String, val blocked: Boolean)

private fun fmtBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.ROOT, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.ROOT, "%.1f MB", mb)
    return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0)
}

private fun parseVer(v: String): IntArray {
    val clean = v.trim().removePrefix("v").removePrefix("V")
    val nums = clean.split(Regex("[^0-9]+")).filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
    return if (nums.isEmpty()) intArrayOf(0) else nums.toIntArray()
}

private fun cmpVer(a: String, b: String): Int {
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

private fun hostOf(raw: String): String {
    val s = raw.trim().let { if (it.startsWith("http")) it else "https://$it" }
    return try {
        URI(s).host?.takeIf { it.isNotEmpty() } ?: "192.168.31.1"
    } catch (_: Exception) {
        "192.168.31.1"
    }
}

private fun isAuthErr(e: Throwable): Boolean {
    val m = (e.message ?: "").lowercase(Locale.ROOT)
    return m.contains("auth fail") || m.contains("userauth") || m.contains("authentication") || m.contains("password")
}

private fun installedVer(ctx: Context): String = try {
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.6"
} catch (_: Exception) {
    "1.6"
}

private fun saveShot(ctx: Context, view: View, log: (String) -> Unit) {
    if (view.width <= 0 || view.height <= 0) return
    try {
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val name = "jidu-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date()) + ".png"
        if (Build.VERSION.SDK_INT >= 29) {
            val cv = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/airfiber-jbr3ak")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)
            if (uri != null) {
                ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                log("[ui] saved Pictures/airfiber-jbr3ak/$name")
            }
        } else {
            val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: return
            FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            log("[ui] saved $name")
        }
    } catch (e: Exception) {
        log("[ui] screenshot error: ${e.message}")
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun JiduLiquidGlassApp(activity: ComponentActivity, prefs: SharedPreferences) {
    val rootView = LocalView.current
    var tab by remember { mutableIntStateOf(0) }
    var targetHost by remember { mutableStateOf(prefs.getString("jailbroken_host", "192.168.31.1") ?: "192.168.31.1") }
    var urlInput by remember { mutableStateOf(prefs.getString("last_url", "https://192.168.31.1") ?: "https://192.168.31.1") }
    var passInput by remember { mutableStateOf("Jiocentrum") }
    var isJailbroken by remember { mutableStateOf(prefs.getBoolean("is_jailbroken", false)) }
    var isVerified by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf(if (isJailbroken) "Verifying SSH…" else "Ready") }
    var modelText by remember { mutableStateOf("JIDU 6j01/6j11") }
    var bootSsh by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val logs = remember { mutableStateListOf("[boot] ready") }
    val logScrollState = rememberScrollState()
    val termScrollState = rememberScrollState()
    val hazeState = rememberHazeState()
    val barBlurStyle = remember { HazeBlurStyle { blurRadius(22.dp) } }
    var cpuText by remember { mutableStateOf("—") }
    var ramText by remember { mutableStateOf("—") }
    var ramPct by remember { mutableIntStateOf(0) }
    var dlText by remember { mutableStateOf("—") }
    var ulText by remember { mutableStateOf("—") }
    var uptimeText by remember { mutableStateOf("—") }
    var loadText by remember { mutableStateOf("—") }
    var diskText by remember { mutableStateOf("—") }
    var diskPct by remember { mutableIntStateOf(0) }

    var prevCpuTotal by remember { mutableStateOf(0L) }
    var prevCpuIdle by remember { mutableStateOf(0L) }
    var prevRx by remember { mutableStateOf(0L) }
    var prevTx by remember { mutableStateOf(0L) }
    var prevNetMs by remember { mutableStateOf(0L) }

    var sshPassPrompt by remember { mutableStateOf(false) }
    var sshPassDraft by remember { mutableStateOf("") }

    var termOut by remember { mutableStateOf("SSH session ready.\n") }
    var termCmd by remember { mutableStateOf("") }

    val devices = remember { mutableStateListOf<DeviceInfo>() }
    var netOut by remember { mutableStateOf("Diagnostic output appears here.") }
    var netHost by remember { mutableStateOf("1.1.1.1") }
    val fwRules = remember { mutableStateListOf<String>() }
    val redirRules = remember { mutableStateListOf<String>() }
    var showBlockDialog by remember { mutableStateOf(false) }
    var showFwdDialog by remember { mutableStateOf(false) }
    var showRedirDialog by remember { mutableStateOf(false) }
    var speedTarget by remember { mutableStateOf<DeviceInfo?>(null) }

    var fmPath by remember { mutableStateOf("/") }
    val fmDirs = remember { mutableStateListOf<String>() }
    val fmFiles = remember { mutableStateListOf<String>() }
    var editingFile by remember { mutableStateOf<Pair<String, String>?>(null) }

    var svcOut by remember { mutableStateOf("Service output appears here.") }
    var ledColor by remember { mutableIntStateOf(AColor.BLACK) }
    var showRootPwDialog by remember { mutableStateOf(false) }
    var updateApk by remember { mutableStateOf<File?>(null) }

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

    fun checkBoot() {
        Thread {
            try {
                val res = Lamp.ssh(targetHost, "[ -e /etc/rc.d/S99idu-ssh ] && echo ON || echo OFF").trim()
                activity.runOnUiThread { bootSsh = res == "ON" }
            } catch (e: Exception) {
                handleSshError(e)
            }
        }.start()
    }

    fun verify() {
        if (urlInput.isNotBlank()) targetHost = hostOf(urlInput)
        val h = targetHost
        statusText = "Verifying $h…"
        Thread {
            if (!Rig.portOpen(h, 22)) {
                activity.runOnUiThread {
                    isVerified = false
                    statusText = if (isJailbroken) "Saved • Offline" else "Not Jailbroken"
                }
                return@Thread
            }
            try {
                val out = Lamp.ssh(h, "id -u; echo '::'; cat /tmp/sysinfo/model 2>/dev/null || uname -m").trim()
                val parts = out.split("::")
                val uid = parts.getOrNull(0)?.trim() ?: ""
                val mdl = parts.getOrNull(1)?.trim().orEmpty()
                    .replace("Qualcomm Technologies, Inc. ", "")
                    .replace("Qualcomm Technologies ", "")
                    .ifEmpty { "JIDU Router" }
                activity.runOnUiThread {
                    if (uid == "0") {
                        isJailbroken = true
                        isVerified = true
                        modelText = mdl
                        statusText = "Verified • SSH Online"
                        prefs.edit().putBoolean("is_jailbroken", true).putString("jailbroken_host", h).apply()
                        log("[chk] verified uid=0 • $mdl")
                        checkBoot()
                    } else {
                        isVerified = false
                        statusText = "Unverified"
                    }
                }
            } catch (e: Exception) {
                activity.runOnUiThread { statusText = "Auth Required" }
                log("[chk] ${e.message}")
                handleSshError(e)
            }
        }.start()
    }

    fun loadDevices() {
        Thread {
            try {
                val out = Lamp.ssh(targetHost, "echo '@@L@@'; cat /tmp/dhcp.leases 2>/dev/null; echo '@@B@@'; iptables -S FORWARD 2>/dev/null | grep -i DROP || true")
                val parts = out.split("@@B@@")
                val leases = parts.getOrNull(0)?.replace("@@L@@", "")?.trim().orEmpty()
                val blocked = parts.getOrNull(1)?.lowercase(Locale.ROOT).orEmpty()
                val list = mutableListOf<DeviceInfo>()
                leases.lines().forEach { ln ->
                    val f = ln.trim().split(Regex("\\s+"))
                    if (f.size >= 4) {
                        val mac = f[1].lowercase(Locale.ROOT)
                        val name = if (f[3] == "*") "Unknown" else f[3]
                        list.add(DeviceInfo(name, f[2], mac, blocked.contains(mac)))
                    }
                }
                activity.runOnUiThread {
                    devices.clear()
                    devices.addAll(list)
                }
            } catch (e: Exception) {
                handleSshError(e)
            }
        }.start()
    }

    fun loadFw() {
        Thread {
            try {
                val out = Lamp.ssh(targetHost, "iptables -S FORWARD 2>/dev/null | grep -E 'DROP|REJECT' || true")
                val list = out.lines().map { it.trim() }.filter { it.isNotEmpty() }
                activity.runOnUiThread { fwRules.clear(); fwRules.addAll(list) }
            } catch (e: Exception) {
                handleSshError(e)
            }
        }.start()
    }

    fun loadRedir() {
        Thread {
            try {
                val out = Lamp.ssh(targetHost, "iptables -t nat -S PREROUTING 2>/dev/null | grep DNAT || true")
                val list = out.lines().map { it.trim() }.filter { it.isNotEmpty() }
                activity.runOnUiThread { redirRules.clear(); redirRules.addAll(list) }
            } catch (e: Exception) {
                handleSshError(e)
            }
        }.start()
    }

    fun loadDir(path: String) {
        val safe = path.replace("'", "'\\''")
        Thread {
            try {
                val out = Lamp.ssh(targetHost, "ls -1pA '$safe' 2>&1")
                val d = mutableListOf<String>()
                val f = mutableListOf<String>()
                out.lines().map { it.trim() }.filter { it.isNotEmpty() && it != "." && it != ".." }.forEach {
                    if (it.endsWith("/")) d.add(it.removeSuffix("/")) else f.add(it)
                }
                d.sort()
                f.sort()
                activity.runOnUiThread {
                    fmPath = path
                    fmDirs.clear(); fmDirs.addAll(d)
                    fmFiles.clear(); fmFiles.addAll(f)
                }
            } catch (e: Exception) {
                handleSshError(e)
            }
        }.start()
    }

    fun checkUpdates() {
        log("[upd] checking…")
        Thread {
            try {
                val con = URL("https://api.github.com/repos/MINEOGO/JIDU-JBR3AK/releases/latest").openConnection() as HttpURLConnection
                con.setRequestProperty("User-Agent", "airfiber-jbr3ak")
                con.connectTimeout = 10000
                con.readTimeout = 15000
                if (con.responseCode != 200) { log("[upd] http ${con.responseCode}"); return@Thread }
                val body = con.inputStream.bufferedReader().readText()
                con.disconnect()
                val rel = JSONObject(body)
                val tag = rel.optString("tag_name", "")
                val cur = installedVer(activity)
                val lastTag = prefs.getString("last_release_tag", "") ?: ""
                var url = ""
                val assets: JSONArray? = rel.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        if (a.optString("name").endsWith(".apk")) {
                            url = a.optString("browser_download_url")
                            break
                        }
                    }
                }
                if (url.isEmpty()) { log("[upd] no apk"); return@Thread }
                if (tag == lastTag || cmpVer(tag, cur) <= 0) {
                    log("[upd] up to date ($tag)")
                    return@Thread
                }
                log("[upd] downloading $tag…")
                val dl = URL(url).openConnection() as HttpURLConnection
                val apk = File(activity.cacheDir, "airfiber-jbr3ak-update.apk")
                dl.inputStream.use { input -> FileOutputStream(apk).use { output -> input.copyTo(output) } }
                dl.disconnect()
                prefs.edit().putString("last_release_tag", tag).apply()
                activity.runOnUiThread { updateApk = apk }
            } catch (e: Exception) {
                log("[upd] ${e.message}")
            }
        }.start()
    }

    LaunchedEffect(Unit) {
        if (isJailbroken) verify()
    }
    LaunchedEffect(logs.size) {
        logScrollState.animateScrollTo(logScrollState.maxValue)
    }
    LaunchedEffect(termOut) {
        termScrollState.animateScrollTo(termScrollState.maxValue)
    }

    LaunchedEffect(tab, isVerified) {
        while (tab == 0 && isVerified) {
            Thread {
                try {
                    val cmd = "echo '@@C@@'; head -n 1 /proc/stat; echo '@@M@@'; grep -E '^(MemTotal|MemAvailable|MemFree|Buffers|Cached):' /proc/meminfo; echo '@@N@@'; cat /proc/net/dev; echo '@@U@@'; uptime; echo '@@L@@'; cat /proc/loadavg; echo '@@D@@'; df -h / | tail -n 1"
                    val out = Lamp.ssh(targetHost, cmd)
                    val now = System.currentTimeMillis()
                    val sec = out.split("@@")
                    activity.runOnUiThread {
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
                                            val pct = ((tot - prevCpuTotal) - (idle - prevCpuIdle)) * 100f / (tot - prevCpuTotal)
                                            cpuText = String.format(Locale.ROOT, "%.1f%%", pct.coerceIn(0f, 100f))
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
                                        val pct = (usedB * 100L / (total * 1024L)).toInt()
                                        ramPct = pct
                                        ramText = "${fmtBytes(usedB)} ($pct%)"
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
                                        val dt = (now - prevNetMs) / 1000f
                                        dlText = String.format(Locale.ROOT, "%.1f KB/s", ((rx - prevRx).coerceAtLeast(0L) / 1024f / dt))
                                        ulText = String.format(Locale.ROOT, "%.1f KB/s", ((tx - prevTx).coerceAtLeast(0L) / 1024f / dt))
                                    }
                                    prevRx = rx; prevTx = tx; prevNetMs = now
                                }
                                "U" -> uptimeText = v.substringAfter("up ", v).substringBefore(",").trim()
                                "L" -> loadText = v.split(Regex("\\s+")).firstOrNull() ?: v
                                "D" -> {
                                    val p = v.split(Regex("\\s+"))
                                    if (p.size >= 5) {
                                        diskText = "${p[2]} / ${p[1]}"
                                        diskPct = p[4].removeSuffix("%").toIntOrNull() ?: 0
                                    }
                                }
                            }
                            i += 1
                        }
                    }
                } catch (_: Exception) {}
            }.start()
            delay(2500)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF123326), Color(0xFF07140F), Color(0xFF040B08)),
                    radius = 1500f
                )
            )
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .hazeBlur(
                            input = HazeInput.Sources(hazeState),
                            style = barBlurStyle
                        )
                        .background(Color(0xA60D1F18))
                ) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent
                        ),
                        title = {
                            Text(
                                text = when (tab) {
                                    0 -> "Home"
                                    1 -> "Terminal"
                                    2 -> "Network"
                                    3 -> "Files"
                                    else -> "Settings"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp
                            )
                        },
                        actions = {
                            IconButton(onClick = { checkUpdates() }) {
                                Icon(Icons.Rounded.Download, contentDescription = "Updates", tint = Color(0xFF4EF2A6))
                            }
                        }
                    )
                }
            },
            bottomBar = {
                val dockIcons = listOf(
                    Icons.Rounded.Bolt,
                    Icons.Rounded.Terminal,
                    Icons.Rounded.Wifi,
                    Icons.Rounded.Folder,
                    Icons.Rounded.Settings
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .clip(RoundedCornerShape(30.dp))
                            .hazeBlur(
                                input = HazeInput.Sources(hazeState),
                                style = barBlurStyle
                            )
                            .background(Color(0x990B1222))
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        val slotWidth = maxWidth / dockIcons.size
                        val indicatorX by animateDpAsState(
                            targetValue = slotWidth * tab,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "dockIndicator"
                        )
                        Box(
                            modifier = Modifier
                                .padding(start = indicatorX)
                                .width(slotWidth)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color(0x334EF2A6))
                        )
                        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                            dockIcons.forEachIndexed { idx, ico ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(24.dp))
                                        .clickable {
                                            tab = idx
                                            if (idx == 2 && devices.isEmpty()) loadDevices()
                                            if (idx == 3 && fmDirs.isEmpty() && fmFiles.isEmpty()) loadDir(fmPath)
                                        }
                                ) {
                                    Icon(
                                        imageVector = ico,
                                        contentDescription = null,
                                        tint = if (tab == idx) Color(0xFF4EF2A6) else Color(0xFF7D998D),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().hazeSource(hazeState)) {
            when (tab) {
                0 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Column {
                                        Text(statusText, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (isVerified) Color(0xFF6EE7B7) else Color(0xFFFCD34D))
                                        Text(modelText, fontSize = 12.sp, color = Color(0xFFA3B1CC))
                                    }
                                    OutlinedButton(onClick = { verify() }) {
                                        Icon(Icons.Rounded.Security, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Verify")
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.PowerSettingsNew, null, tint = if (bootSsh) Color(0xFF6EE7B7) else Color(0xFFA3B1CC), modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("SSH on Boot", fontSize = 14.sp)
                                    }
                                    Switch(
                                        checked = bootSsh,
                                        onCheckedChange = { enable ->
                                            val cmd = if (enable) {
                                                "if [ ! -x /etc/init.d/idu-ssh ]; then cat > /etc/init.d/idu-ssh <<'INIT'\n#!/bin/sh /etc/rc.common\nSTART=99\nSTOP=01\nstart() { dropbear -R -p 0.0.0.0:22 >/dev/null 2>&1; return 0; }\nstop() { killall dropbear >/dev/null 2>&1; return 0; }\nreload() { start; }\nINIT\nchmod +x /etc/init.d/idu-ssh; fi; ln -sf ../init.d/idu-ssh /etc/rc.d/S99idu-ssh; ln -sf ../init.d/idu-ssh /etc/rc.d/K01idu-ssh; echo ON"
                                            } else {
                                                "rm -f /etc/rc.d/S99idu-ssh /etc/rc.d/K01idu-ssh; echo OFF"
                                            }
                                            Thread {
                                                try {
                                                    val res = Lamp.ssh(targetHost, cmd).trim()
                                                    activity.runOnUiThread { bootSsh = res.endsWith("ON") }
                                                } catch (e: Exception) {
                                                    handleSshError(e)
                                                }
                                            }.start()
                                        }
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Card(modifier = Modifier.weight(1f)) {
                                Column(Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Memory, null, tint = Color(0xFF7AB8FF), modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("CPU", fontSize = 11.sp, color = Color(0xFFA3B1CC))
                                    }
                                    Text(cpuText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Card(modifier = Modifier.weight(1f)) {
                                Column(Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Bolt, null, tint = Color(0xFF6EE7B7), modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("RAM", fontSize = 11.sp, color = Color(0xFFA3B1CC))
                                    }
                                    Text(ramText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(progress = { ramPct / 100f }, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
                                }
                            }
                        }
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Card(modifier = Modifier.weight(1f)) {
                                Column(Modifier.padding(14.dp)) {
                                    Text("DOWNLOAD", fontSize = 10.sp, color = Color(0xFFA78BFA))
                                    Text(dlText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(4.dp))
                                    Text("Uptime: $uptimeText", fontSize = 11.sp, color = Color(0xFFA3B1CC))
                                }
                            }
                            Card(modifier = Modifier.weight(1f)) {
                                Column(Modifier.padding(14.dp)) {
                                    Text("UPLOAD", fontSize = 10.sp, color = Color(0xFFFCD34D))
                                    Text(ulText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(4.dp))
                                    Text("Load: $loadText", fontSize = 11.sp, color = Color(0xFFA3B1CC))
                                }
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("STORAGE", fontSize = 11.sp, color = Color(0xFFA3B1CC))
                                    Text(diskText, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                }
                                LinearProgressIndicator(progress = { diskPct / 100f }, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)))
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("UNLOCK", fontSize = 11.sp, color = Color(0xFFF87171), fontWeight = FontWeight.Bold)
                                OutlinedTextField(value = urlInput, onValueChange = { urlInput = it }, label = { Text("Router URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = passInput, onValueChange = { passInput = it }, label = { Text("Admin password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                                Button(
                                    enabled = !busy,
                                    onClick = {
                                        busy = true
                                        prefs.edit().putString("last_url", urlInput).apply()
                                        Thread {
                                            try {
                                                val rig = Rig(urlInput, passInput, Rig.Sink { line -> log(line) })
                                                targetHost = rig.host
                                                if (rig.unlock()) {
                                                    activity.runOnUiThread {
                                                        isJailbroken = true
                                                        prefs.edit().putBoolean("is_jailbroken", true).putString("jailbroken_host", rig.host).apply()
                                                    }
                                                    verify()
                                                }
                                            } catch (e: Exception) {
                                                log("[err] ${e.message}")
                                            } finally {
                                                activity.runOnUiThread { busy = false }
                                            }
                                        }.start()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Bolt, null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (busy) "Running…" else "Start Jailbreak")
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF060911))
                                        .padding(10.dp)
                                        .verticalScroll(logScrollState)
                                ) {
                                    Text(logs.joinToString("\n"), fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF6EE7B7))
                                }
                                if (isJailbroken || isVerified) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                        Text("ssh root@$targetHost", fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                        IconButton(onClick = {
                                            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("ssh", "ssh root@$targetHost"))
                                            log("[ui] copied")
                                        }) {
                                            Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 14.dp, end = 14.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("uname -a", "uptime", "free -m", "df -h", "ps", "ls /etc", "logread | tail -n 30").forEach { c ->
                            FilterChip(selected = false, onClick = {
                                termOut += "\n$ $c\n"
                                Thread {
                                    try {
                                        val res = Lamp.ssh(targetHost, c)
                                        activity.runOnUiThread { termOut += res.ifEmpty { "(ok)\n" } }
                                    } catch (e: Exception) {
                                        activity.runOnUiThread { termOut += "[err] ${e.message}\n" }
                                        handleSshError(e)
                                    }
                                }.start()
                            }, label = { Text(c, fontSize = 11.sp) })
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xE6060911))
                            .padding(12.dp)
                            .verticalScroll(termScrollState)
                            .horizontalScroll(rememberScrollState())
                    ) {
                        Text(termOut, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color(0xFF9CE6A8))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = termCmd, onValueChange = { termCmd = it }, placeholder = { Text("Command…") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(onClick = {
                            val c = termCmd.trim()
                            if (c.isEmpty()) return@Button
                            termCmd = ""
                            termOut += "\n$ $c\n"
                            Thread {
                                try {
                                    val res = Lamp.ssh(targetHost, c)
                                    activity.runOnUiThread { termOut += res.ifEmpty { "(ok)\n" } }
                                } catch (e: Exception) {
                                    activity.runOnUiThread { termOut += "[err] ${e.message}\n" }
                                    handleSshError(e)
                                }
                            }.start()
                        }) { Text("Run") }
                    }
                }

                2 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("CONNECTED DEVICES (${devices.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7AB8FF))
                                    IconButton(onClick = { loadDevices() }) { Icon(Icons.Rounded.Refresh, null) }
                                }
                                if (devices.isEmpty()) {
                                    Text("Tap refresh to scan devices.", fontSize = 12.sp, color = Color(0xFFA3B1CC))
                                } else {
                                    devices.forEach { d ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0x331E293B))
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                                Column {
                                                    Text(d.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                    Text("${d.ip} • ${d.mac}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFFA3B1CC))
                                                }
                                                Text(if (d.blocked) "BLOCKED" else "ONLINE", fontSize = 10.sp, color = if (d.blocked) Color(0xFFF87171) else Color(0xFF6EE7B7), fontWeight = FontWeight.Bold)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                FilterChip(selected = d.blocked, onClick = {
                                                    val mac = d.mac.replace(Regex("[^0-9a-fA-F:]"), "")
                                                    val cmd = if (d.blocked) "iptables -D FORWARD -m mac --mac-source $mac -j DROP 2>&1 || true" else "iptables -I FORWARD 1 -m mac --mac-source $mac -j DROP 2>&1"
                                                    Thread { try { Lamp.ssh(targetHost, cmd); loadDevices() } catch (e: Exception) { handleSshError(e) } }.start()
                                                }, label = { Text(if (d.blocked) "Unblock" else "Block", fontSize = 11.sp) })
                                                FilterChip(selected = false, onClick = { speedTarget = d }, label = { Text("Limit", fontSize = 11.sp) })
                                                FilterChip(selected = false, onClick = {
                                                    netHost = d.ip
                                                    Thread {
                                                        try {
                                                            val res = Lamp.ssh(targetHost, "ping -c 4 '${d.ip}'")
                                                            activity.runOnUiThread { netOut = res }
                                                        } catch (e: Exception) { handleSshError(e) }
                                                    }.start()
                                                }, label = { Text("Ping", fontSize = 11.sp) })
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("FIREWALL & REDIRECTS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF87171))
                                    Row {
                                        TextButton(onClick = { loadFw(); loadRedir() }) { Text("Load") }
                                    }
                                }
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(selected = false, onClick = { showBlockDialog = true }, label = { Text("+ Block") })
                                    FilterChip(selected = false, onClick = { showFwdDialog = true }, label = { Text("+ Forward") })
                                    FilterChip(selected = false, onClick = { showRedirDialog = true }, label = { Text("+ Redirect") })
                                }
                                Text("HTTPS (443) redirects trigger a TLS cert warning unless the destination serves a trusted cert.", fontSize = 10.sp, color = Color(0xFFFCD34D))
                                fwRules.forEach { r ->
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                        Text(r, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.weight(1f))
                                        if (r.startsWith("-A ")) {
                                            TextButton(onClick = { Thread { try { Lamp.ssh(targetHost, "iptables -D ${r.substring(3)}"); loadFw() } catch (e: Exception) { handleSshError(e) } }.start() }) { Text("Del") }
                                        }
                                    }
                                }
                                redirRules.forEach { r ->
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                        Text(r, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFFA78BFA), modifier = Modifier.weight(1f))
                                        if (r.startsWith("-A ")) {
                                            TextButton(onClick = { Thread { try { Lamp.ssh(targetHost, "iptables -t nat -D ${r.substring(3)}"); loadRedir() } catch (e: Exception) { handleSshError(e) } }.start() }) { Text("Del") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("DIAGNOSTICS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6EE7B7))
                                OutlinedTextField(value = netHost, onValueChange = { netHost = it }, singleLine = true, label = { Text("Host / IP") }, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("Ping" to "ping -c 4", "Trace" to "traceroute -m 12", "DNS" to "nslookup").forEach { (lbl, base) ->
                                        FilterChip(selected = false, onClick = {
                                            val h = netHost.replace(Regex("[^a-zA-Z0-9.:_-]"), "").ifEmpty { "1.1.1.1" }
                                            Thread {
                                                try {
                                                    val res = Lamp.ssh(targetHost, "$base '$h' 2>&1")
                                                    activity.runOnUiThread { netOut = res }
                                                } catch (e: Exception) { handleSshError(e) }
                                            }.start()
                                        }, label = { Text(lbl) })
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF060911))
                                        .padding(10.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(netOut, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFF9CE6A8))
                                }
                            }
                        }
                    }
                }

                3 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 14.dp, end = 14.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = fmPath == "/", onClick = { loadDir("/") }, label = { Text("/") })
                            val segs = fmPath.removePrefix("/").split("/").filter { it.isNotEmpty() }
                            var acc = ""
                            segs.forEach { s ->
                                acc += "/$s"
                                val tgt = acc
                                FilterChip(selected = tgt == fmPath, onClick = { loadDir(tgt) }, label = { Text(s) })
                            }
                            IconButton(onClick = { loadDir(fmPath) }) { Icon(Icons.Rounded.Refresh, null) }
                        }
                    }
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(fmDirs.size) { i ->
                            val name = fmDirs[i]
                            Card(modifier = Modifier.fillMaxWidth().clickable { loadDir(if (fmPath == "/") "/$name" else "$fmPath/$name") }) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                                    Icon(Icons.Rounded.Folder, null, tint = Color(0xFFFCD34D))
                                    Spacer(Modifier.width(10.dp))
                                    Text(name, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                                }
                            }
                        }
                        items(fmFiles.size) { i ->
                            val name = fmFiles[i]
                            val full = if (fmPath == "/") "/$name" else "$fmPath/$name"
                            Card(modifier = Modifier.fillMaxWidth().clickable {
                                Thread {
                                    try {
                                        val c = Lamp.ssh(targetHost, "head -c 32768 '${full.replace("'", "'\\''")}' 2>&1")
                                        activity.runOnUiThread { editingFile = full to c }
                                    } catch (e: Exception) { handleSshError(e) }
                                }.start()
                            }) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                                    Icon(Icons.Rounded.InsertDriveFile, null, tint = Color(0xFF7AB8FF))
                                    Spacer(Modifier.width(10.dp))
                                    Text(name, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.Lightbulb, null, tint = Color(0xFF7AB8FF))
                                    Spacer(Modifier.width(8.dp))
                                    Text("RGB LED", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Box(Modifier.size(22.dp).clip(CircleShape).background(Color(ledColor)))
                                }
                                AndroidView(
                                    factory = { ctx -> Lamp.Wheel(ctx).apply { setPick { c -> ledColor = c; Thread { Lamp.apply(targetHost, c) { log(it) } }.start() } } },
                                    modifier = Modifier.size(220.dp)
                                )
                                OutlinedButton(onClick = { ledColor = AColor.BLACK; Thread { Lamp.apply(targetHost, AColor.BLACK) { log(it) } }.start() }) {
                                    Icon(Icons.Rounded.PowerSettingsNew, null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("LED Off")
                                }
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("SERVICES", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6EE7B7))
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        "Restart SSH" to "/etc/init.d/idu-ssh restart 2>&1 || /etc/init.d/dropbear restart 2>&1",
                                        "Restart DNS" to "/etc/init.d/dnsmasq restart 2>&1 && echo ok",
                                        "Backup" to "tar -czf /tmp/etc-config-backup.tar.gz /etc/config 2>&1 && ls -lh /tmp/etc-config-backup.tar.gz",
                                        "logread" to "logread 2>/dev/null | tail -n 60",
                                        "dmesg" to "dmesg | tail -n 50",
                                        "Reboot" to "reboot"
                                    ).forEach { (lbl, cmd) ->
                                        FilterChip(selected = false, onClick = {
                                            Thread {
                                                try {
                                                    val res = Lamp.ssh(targetHost, cmd)
                                                    activity.runOnUiThread { svcOut = res.ifEmpty { "(done)" } }
                                                } catch (e: Exception) {
                                                    activity.runOnUiThread { svcOut = "[err] ${e.message}" }
                                                    handleSshError(e)
                                                }
                                            }.start()
                                        }, label = { Text(lbl) })
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { showRootPwDialog = true }) { Text("Root Password") }
                                    OutlinedButton(onClick = {
                                        Lamp.sshPassword = ""
                                        prefs.edit().remove("ssh_password").apply()
                                        svcOut = "Saved SSH password cleared."
                                    }) { Text("Clear Pass") }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF060911))
                                        .padding(10.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(svcOut, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFF9CE6A8))
                                }
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("VERSION ${installedVer(activity)} • JIDU 6j01 / 6j11", fontSize = 12.sp, color = Color(0xFFA3B1CC))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { checkUpdates() }) { Text("Check Updates") }
                                    OutlinedButton(onClick = { saveShot(activity, rootView, ::log) }) { Text("Screenshot") }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (sshPassPrompt) {
        AlertDialog(
            onDismissRequest = { sshPassPrompt = false },
            title = { Text("SSH password required") },
            text = { OutlinedTextField(value = sshPassDraft, onValueChange = { sshPassDraft = it }, visualTransformation = PasswordVisualTransformation(), singleLine = true, label = { Text("Root password") }) },
            confirmButton = {
                TextButton(onClick = {
                    Lamp.sshPassword = sshPassDraft
                    prefs.edit().putString("ssh_password", sshPassDraft).apply()
                    sshPassPrompt = false
                    verify()
                }) { Text("Connect") }
            },
            dismissButton = { TextButton(onClick = { sshPassPrompt = false }) { Text("Cancel") } }
        )
    }

    speedTarget?.let { dev ->
        val rates = listOf("Unlimited" to "0", "1 Mbps" to "125kb/s", "5 Mbps" to "625kb/s", "10 Mbps" to "1250kb/s", "25 Mbps" to "3125kb/s")
        AlertDialog(
            onDismissRequest = { speedTarget = null },
            title = { Text("Limit speed: ${dev.name}") },
            text = {
                Column {
                    rates.forEach { (lbl, rate) ->
                        TextButton(onClick = {
                            val ip = dev.ip.replace(Regex("[^0-9.]"), "")
                            val clean = "iptables -D FORWARD -d $ip -m hashlimit --hashlimit-name jidu_${ip.replace(".", "_")} --hashlimit-above 1kb/s --hashlimit-mode dstip -j ACCEPT 2>/dev/null || true; iptables -D FORWARD -d $ip -j DROP 2>/dev/null || true; "
                            val apply = if (rate == "0") "echo cleared" else "iptables -I FORWARD 1 -d $ip -j DROP && iptables -I FORWARD 1 -d $ip -m hashlimit --hashlimit-name jidu_${ip.replace(".", "_")} --hashlimit-above $rate --hashlimit-mode dstip -j ACCEPT 2>&1"
                            Thread { try { val res = Lamp.ssh(targetHost, clean + apply); activity.runOnUiThread { netOut = res.ifEmpty { "Applied $lbl" } } } catch (_: Exception) {} }.start()
                            speedTarget = null
                        }, modifier = Modifier.fillMaxWidth()) { Text(lbl) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { speedTarget = null }) { Text("Close") } }
        )
    }

    if (showBlockDialog) {
        var ip by remember { mutableStateOf("") }
        var port by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = { Text("Block IP / Port") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = ip, onValueChange = { ip = it }, label = { Text("IP") }, singleLine = true)
                    OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Port (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val sIp = ip.replace(Regex("[^0-9./]"), "")
                    val sPt = port.replace(Regex("[^0-9]"), "")
                    if (sIp.isNotEmpty()) {
                        val cmd = if (sPt.isEmpty()) "iptables -I FORWARD 1 -d $sIp -j DROP 2>&1" else "iptables -I FORWARD 1 -d $sIp -p tcp --dport $sPt -j DROP 2>&1"
                        Thread { try { Lamp.ssh(targetHost, cmd); loadFw() } catch (_: Exception) {} }.start()
                    }
                    showBlockDialog = false
                }) { Text("Block") }
            },
            dismissButton = { TextButton(onClick = { showBlockDialog = false }) { Text("Cancel") } }
        )
    }

    if (showFwdDialog) {
        var ep by remember { mutableStateOf("") }
        var ii by remember { mutableStateOf("") }
        var ip by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFwdDialog = false },
            title = { Text("Add Port Forward (TCP)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = ep, onValueChange = { ep = it }, label = { Text("External port") }, singleLine = true)
                    OutlinedTextField(value = ii, onValueChange = { ii = it }, label = { Text("Internal IP") }, singleLine = true)
                    OutlinedTextField(value = ip, onValueChange = { ip = it }, label = { Text("Internal port") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cmd = "uci add firewall redirect >/dev/null && uci set firewall.@redirect[-1].src='wan' && uci set firewall.@redirect[-1].proto='tcp' && uci set firewall.@redirect[-1].src_dport='$ep' && uci set firewall.@redirect[-1].dest='lan' && uci set firewall.@redirect[-1].dest_ip='$ii' && uci set firewall.@redirect[-1].dest_port='$ip' && uci set firewall.@redirect[-1].target='DNAT' && uci commit firewall && /etc/init.d/firewall reload 2>&1"
                    Thread { try { val r = Lamp.ssh(targetHost, cmd); activity.runOnUiThread { netOut = r.ifEmpty { "Added" } } } catch (_: Exception) {} }.start()
                    showFwdDialog = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showFwdDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRedirDialog) {
        var src by remember { mutableStateOf("ALL") }
        var sp by remember { mutableStateOf("80") }
        var dst by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRedirDialog = false },
            title = { Text("Add Traffic Redirect") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = src, onValueChange = { src = it }, label = { Text("ALL or device IP") }, singleLine = true)
                    OutlinedTextField(value = sp, onValueChange = { sp = it }, label = { Text("Source port (80/53/443)") }, singleLine = true)
                    OutlinedTextField(value = dst, onValueChange = { dst = it }, label = { Text("URL or IP:port") }, singleLine = true)
                    Text("Note: HTTPS (443) shows a TLS cert warning unless the destination serves a trusted cert.", fontSize = 10.sp, color = Color(0xFFFCD34D))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val match = if (src.trim().equals("ALL", true)) "-i br-lan" else "-s ${src.replace(Regex("[^0-9.]"), "")}"
                    val raw = dst.trim()
                    Thread {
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
                                ip = Lamp.ssh(targetHost, "nslookup '$h' 2>/dev/null | grep -oE '([0-9]{1,3}\\.){3}[0-9]{1,3}' | tail -n 1").trim()
                            }
                            if (ip.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$"))) {
                                val res = Lamp.ssh(targetHost, "iptables -t nat -I PREROUTING 1 $match -p tcp --dport $sp -j DNAT --to-destination $ip:$p 2>&1; iptables -t nat -C POSTROUTING -d $ip -j MASQUERADE 2>/dev/null || iptables -t nat -A POSTROUTING -d $ip -j MASQUERADE 2>&1")
                                activity.runOnUiThread { netOut = res.ifEmpty { "Redirect -> $ip:$p" }; loadRedir() }
                            } else {
                                activity.runOnUiThread { netOut = "Could not resolve $h" }
                            }
                        } catch (e: Exception) {
                            activity.runOnUiThread { netOut = "[err] ${e.message}" }
                        }
                    }.start()
                    showRedirDialog = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showRedirDialog = false }) { Text("Cancel") } }
        )
    }

    editingFile?.let { (path, initial) ->
        var text by remember(path) { mutableStateOf(initial) }
        AlertDialog(
            onDismissRequest = { editingFile = null },
            title = { Text(path, fontSize = 13.sp, fontFamily = FontFamily.Monospace) },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().height(260.dp)) },
            confirmButton = {
                TextButton(onClick = {
                    val b64 = Base64.encodeToString(text.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                    val safe = path.replace("'", "'\\''")
                    Thread { try { Lamp.ssh(targetHost, "echo '$b64' | base64 -d > '$safe' 2>&1") } catch (_: Exception) {} }.start()
                    editingFile = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingFile = null }) { Text("Close") } }
        )
    }

    if (showRootPwDialog) {
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRootPwDialog = false },
            title = { Text("Set root password") },
            text = { OutlinedTextField(value = pw, onValueChange = { pw = it }, visualTransformation = PasswordVisualTransformation(), singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val safe = pw.replace("'", "'\\''")
                    Thread { try { val r = Lamp.ssh(targetHost, "printf '%s\\n%s\\n' '$safe' '$safe' | passwd root 2>&1"); activity.runOnUiThread { svcOut = r.ifEmpty { "Password updated" } } } catch (_: Exception) {} }.start()
                    showRootPwDialog = false
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { showRootPwDialog = false }) { Text("Cancel") } }
        )
    }

    updateApk?.let { apk ->
        AlertDialog(
            onDismissRequest = { updateApk = null },
            title = { Text("Install update") },
            text = { Text("A new version of airfiber jbr3ak is ready to install.") },
            confirmButton = {
                TextButton(onClick = {
                    val uri: Uri = FileProvider.getUriForFile(activity, "com.mineogo.jidutool.fileprovider", apk)
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    activity.startActivity(intent)
                    updateApk = null
                }) { Text("Install") }
            },
            dismissButton = { TextButton(onClick = { updateApk = null }) { Text("Later") } }
        )
    }
}
