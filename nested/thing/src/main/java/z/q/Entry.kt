package com.mineogo.jidutool

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AColor
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import android.content.SharedPreferences
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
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

private val BgObsidian = Color(0xFF060711)
private val GlassCard = Color(0x0DFFFFFF)
private val GlassCardBorder = Color(0x1EFFFFFF)
private val GlassInputFill = Color(0x12FFFFFF)
private val GlassInputBorder = Color(0x24FFFFFF)
private val GlassBarFill = Color(0xB30B0D1D)
private val GlassBarBorderTop = Color(0x42FFFFFF)
private val GlassBarBorderBottom = Color(0x14FFFFFF)
private val RedAccent = Color(0xFFF43F5E)
private val BlueAccent = Color(0xFF60A5FA)
private val PurpleAccent = Color(0xFFA855F7)
private val TextPrimary = Color(0xFFF4F6FF)
private val TextMuted = Color(0xFFA3ACD0)
private val TextDim = Color(0xFF6E779E)
private val TermSurface = Color(0xD905060E)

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
                    primary = BlueAccent,
                    secondary = PurpleAccent,
                    tertiary = RedAccent,
                    background = BgObsidian,
                    surface = Color(0xFF0D1022),
                    surfaceVariant = Color(0xFF151933),
                    onBackground = TextPrimary,
                    onSurface = TextPrimary,
                    onPrimary = TextPrimary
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
                JiduApp(this, prefs, sfFont)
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

@Composable
private fun DashSection(
    title: String,
    accent: Color = BlueAccent,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GlassCard)
            .border(1.dp, GlassCardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title.uppercase(Locale.ROOT),
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = accent
            )
            if (trailing != null) trailing()
        }
        content()
    }
}

@Composable
private fun DashField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    isPassword: Boolean = false,
    fontFamily: FontFamily? = null,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (focused) PurpleAccent else GlassInputBorder,
        animationSpec = tween(180),
        label = "fieldBorder"
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFD9E0FA)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(GlassInputFill)
                .border(1.dp, borderColor, RoundedCornerShape(11.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                visualTransformation = if (isPassword && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
                textStyle = TextStyle(
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontFamily = fontFamily ?: FontFamily.Default
                ),
                cursorBrush = SolidColor(BlueAccent),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { focused = it.isFocused },
                decorationBox = { inner ->
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, color = TextDim, fontSize = 14.sp)
                    }
                    inner()
                }
            )
            if (isPassword) {
                Icon(
                    imageVector = if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable { revealed = !revealed }
                )
            }
        }
    }
}

@Composable
private fun GhostChip(
    label: String,
    icon: ImageVector? = null,
    tint: Color = TextPrimary,
    active: Boolean = false,
    fillTint: Color = tint,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "chipScale"
    )
    Row(
        modifier = modifier
            .scale(scale)
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(if (active) fillTint.copy(alpha = 0.22f) else Color(0x12FFFFFF))
            .border(
                1.dp,
                if (active) fillTint.copy(alpha = 0.52f) else Color(0x22FFFFFF),
                RoundedCornerShape(17.dp)
            )
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = tint, maxLines = 1)
    }
}

@Composable
private fun GradientActionButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean = true,
    brush: Brush = Brush.horizontalGradient(listOf(RedAccent, PurpleAccent, BlueAccent)),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 460f),
        label = "btnScale"
    )
    Box(
        modifier = modifier
            .scale(scale)
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (enabled) brush else Brush.horizontalGradient(listOf(Color(0x33FFFFFF), Color(0x22FFFFFF))))
            .border(1.dp, Color(0x38FFFFFF), RoundedCornerShape(13.dp))
            .clickable(enabled = enabled, interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
            Text(label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LiquidSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) PurpleAccent.copy(alpha = 0.85f) else Color(0x24FFFFFF),
        animationSpec = tween(220),
        label = "swTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "swThumb"
    )
    Box(
        modifier = Modifier
            .width(44.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(trackColor)
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(13.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
private fun SparkBars(
    values: List<Float>,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = 16
        val gap = 3.dp.toPx()
        val bw = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
        val startIdx = (count - values.size).coerceAtLeast(0)
        for (i in 0 until count) {
            val raw = if (i >= startIdx && (i - startIdx) < values.size) values[i - startIdx] else 0f
            val clamped = raw.coerceIn(0.06f, 1f)
            val bh = if (i >= startIdx) size.height * clamped else size.height * 0.08f
            val x = i * (bw + gap)
            val y = size.height - bh
            drawRoundRect(
                color = if (i >= startIdx) barColor.copy(alpha = 0.35f + clamped * 0.65f) else Color(0x16FFFFFF),
                topLeft = Offset(x, y),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(bw / 2f, bw / 2f)
            )
        }
    }
}

@Composable
private fun GlassModal(
    title: String,
    accent: Color = BlueAccent,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    dismissLabel: String = "Cancel",
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xF20B0D1C))
                .border(1.dp, Brush.verticalGradient(listOf(GlassBarBorderTop, GlassBarBorderBottom)), RoundedCornerShape(22.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            content()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GhostChip(label = dismissLabel, tint = TextMuted, onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                GhostChip(label = confirmLabel, tint = TextPrimary, active = true, fillTint = accent, onClick = onConfirm)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JiduApp(activity: ComponentActivity, prefs: SharedPreferences, sfFont: FontFamily) {
    var tab by remember { mutableIntStateOf(0) }
    var targetHost by remember { mutableStateOf(prefs.getString("jailbroken_host", "192.168.31.1") ?: "192.168.31.1") }
    var urlInput by remember { mutableStateOf(prefs.getString("last_url", "https://192.168.31.1") ?: "https://192.168.31.1") }
    var passInput by remember { mutableStateOf("Jiocentrum") }
    var isJailbroken by remember { mutableStateOf(prefs.getBoolean("is_jailbroken", false)) }
    var isVerified by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf(if (isJailbroken) "Verifying SSH…" else "Ready") }
    var modelText by remember { mutableStateOf("JIDU 6j01 / 6j11") }
    var bootSsh by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val logs = remember { mutableStateListOf("[boot] ready") }
    val logScrollState = rememberScrollState()
    val termScrollState = rememberScrollState()
    val hazeState = rememberHazeState()
    val barBlurStyle = remember { HazeBlurStyle { blurRadius(10.dp) } }
    val edgeBlurStyle = remember { HazeBlurStyle { blurRadius(9.dp) } }

    var cpuText by remember { mutableStateOf("—") }
    var cpuVal by remember { mutableFloatStateOf(0f) }
    var ramText by remember { mutableStateOf("—") }
    var ramPct by remember { mutableIntStateOf(0) }
    var dlText by remember { mutableStateOf("—") }
    var dlKb by remember { mutableFloatStateOf(0f) }
    var ulText by remember { mutableStateOf("—") }
    var ulKb by remember { mutableFloatStateOf(0f) }
    var uptimeText by remember { mutableStateOf("—") }
    var loadText by remember { mutableStateOf("—") }
    var diskText by remember { mutableStateOf("—") }
    var diskPct by remember { mutableIntStateOf(0) }

    val cpuHist = remember { mutableStateListOf<Float>() }
    val ramHist = remember { mutableStateListOf<Float>() }
    val dlHist = remember { mutableStateListOf<Float>() }
    val ulHist = remember { mutableStateListOf<Float>() }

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

    fun pushSample(list: MutableList<Float>, v: Float) {
        list.add(v)
        if (list.size > 16) list.removeAt(0)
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
                                            val pct = (((tot - prevCpuTotal) - (idle - prevCpuIdle)) * 100f / (tot - prevCpuTotal)).coerceIn(0f, 100f)
                                            cpuVal = pct / 100f
                                            cpuText = String.format(Locale.ROOT, "%.1f%%", pct)
                                            pushSample(cpuHist, cpuVal)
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
                                        val pct = (usedB * 100L / (total * 1024L)).toInt().coerceIn(0, 100)
                                        ramPct = pct
                                        ramText = "${fmtBytes(usedB)} ($pct%)"
                                        pushSample(ramHist, pct / 100f)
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
                                        val rxSpeed = ((rx - prevRx).coerceAtLeast(0L) / 1024f / dt)
                                        val txSpeed = ((tx - prevTx).coerceAtLeast(0L) / 1024f / dt)
                                        dlKb = rxSpeed
                                        ulKb = txSpeed
                                        dlText = fmtBytes((rxSpeed * 1024f).toLong()) + "/s"
                                        ulText = fmtBytes((txSpeed * 1024f).toLong()) + "/s"
                                        pushSample(dlHist, (rxSpeed / 2048f).coerceIn(0.06f, 1f))
                                        pushSample(ulHist, (txSpeed / 1024f).coerceIn(0.06f, 1f))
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

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val botInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val contentTop = topInset + 64.dp
    val contentBottom = botInset + 86.dp

    val sectionNames = listOf("Overview", "Terminal", "Network", "Files", "Controls")
    val dockIcons = listOf(
        Icons.Rounded.Bolt,
        Icons.Rounded.Terminal,
        Icons.Rounded.Wifi,
        Icons.Rounded.Folder,
        Icons.Rounded.Tune
    )

    Box(modifier = Modifier.fillMaxSize().background(BgObsidian)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x52E11D48), Color.Transparent),
                    center = Offset(size.width * 0.14f, size.height * 0.08f),
                    radius = size.width * 0.95f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x4D9333EA), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.22f),
                    radius = size.width * 0.92f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x403B82F6), Color.Transparent),
                    center = Offset(size.width * 0.45f, size.height * 0.90f),
                    radius = size.width * 1.05f
                )
            )
        }

        Box(modifier = Modifier.fillMaxSize().hazeSource(hazeState)) {
            when (tab) {
                0 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = contentTop, bottom = contentBottom),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        DashSection(
                            title = "Router & Root SSH",
                            accent = BlueAccent,
                            trailing = {
                                GhostChip(
                                    label = "Verify",
                                    icon = Icons.Rounded.Security,
                                    tint = BlueAccent,
                                    active = true,
                                    fillTint = BlueAccent,
                                    onClick = { verify() }
                                )
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (isVerified) BlueAccent else if (isJailbroken) PurpleAccent else RedAccent)
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = statusText,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isVerified) TextPrimary else Color(0xFFFDA4AF)
                                        )
                                    }
                                    Text(
                                        text = "$modelText • $targetHost",
                                        fontSize = 12.sp,
                                        color = TextMuted
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x0BFFFFFF))
                                    .border(1.dp, Color(0x16FFFFFF), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.PowerSettingsNew,
                                        contentDescription = null,
                                        tint = if (bootSsh) PurpleAccent else TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("SSH on Boot", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                        Text("Auto-start dropbear at startup", fontSize = 11.sp, color = TextMuted)
                                    }
                                }
                                LiquidSwitch(
                                    checked = bootSsh,
                                    onCheckedChange = { enable ->
                                        val cmd = if (enable) {
                                            "if [ ! -x /etc/init.d/idu-ssh ]; then cat > /etc/init.d/idu-ssh <<'INIT'\n#!/bin/sh /etc/rc.common\nSTART=99\nSTOP=01\nstart() { passwd -d root >/dev/null 2>&1; (dropbear -B -R -p 0.0.0.0:22 || dropbear -R -p 0.0.0.0:22) >/dev/null 2>&1; return 0; }\nstop() { killall dropbear >/dev/null 2>&1; return 0; }\nreload() { start; }\nINIT\nchmod +x /etc/init.d/idu-ssh; fi; ln -sf ../init.d/idu-ssh /etc/rc.d/S99idu-ssh; ln -sf ../init.d/idu-ssh /etc/rc.d/K01idu-ssh; echo ON"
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

                    item {
                        DashSection(
                            title = "Live System Telemetry",
                            accent = PurpleAccent,
                            trailing = {
                                Text(
                                    text = if (isVerified) "2.5s live" else "Offline",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isVerified) BlueAccent else TextDim
                                )
                            }
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0x0DFFFFFF))
                                        .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Memory, null, tint = BlueAccent, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("CPU", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextMuted)
                                    }
                                    Text(cpuText, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                    SparkBars(cpuHist, BlueAccent, Modifier.fillMaxWidth().height(26.dp))
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0x0DFFFFFF))
                                        .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Speed, null, tint = PurpleAccent, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("RAM", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextMuted)
                                    }
                                    Text(ramText, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary, maxLines = 1)
                                    SparkBars(ramHist, PurpleAccent, Modifier.fillMaxWidth().height(26.dp))
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0x0DFFFFFF))
                                        .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("DOWNLOAD", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BlueAccent)
                                    Text(dlText, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                    SparkBars(dlHist, BlueAccent, Modifier.fillMaxWidth().height(22.dp))
                                    Text("Up: $uptimeText", fontSize = 10.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0x0DFFFFFF))
                                        .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("UPLOAD", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = RedAccent)
                                    Text(ulText, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                    SparkBars(ulHist, RedAccent, Modifier.fillMaxWidth().height(22.dp))
                                    Text("Load: $loadText", fontSize = 10.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(Color(0x0CFFFFFF))
                                    .border(1.dp, Color(0x16FFFFFF), RoundedCornerShape(13.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Storage, null, tint = PurpleAccent, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("ROOTFS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextMuted)
                                    }
                                    Text(diskText, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = TextPrimary)
                                }
                                val barFrac by animateFloatAsState(
                                    targetValue = (diskPct / 100f).coerceIn(0f, 1f),
                                    animationSpec = tween(350),
                                    label = "diskBar"
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(0x1EFFFFFF))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(barFrac)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(Brush.horizontalGradient(listOf(BlueAccent, PurpleAccent, RedAccent)))
                                    )
                                }
                            }
                        }
                    }

                    item {
                        DashSection(title = "Jailbreak Exploit", accent = RedAccent) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DashField(
                                    label = "Router URL",
                                    value = urlInput,
                                    onValueChange = { urlInput = it },
                                    placeholder = "https://192.168.31.1",
                                    modifier = Modifier.weight(1.15f)
                                )
                                DashField(
                                    label = "Admin Pass",
                                    value = passInput,
                                    onValueChange = { passInput = it },
                                    isPassword = true,
                                    modifier = Modifier.weight(0.85f)
                                )
                            }
                            GradientActionButton(
                                label = if (busy) "Running Exploit…" else "Start Jailbreak",
                                icon = Icons.Rounded.Bolt,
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
                                }
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(152.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(TermSurface)
                                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(13.dp))
                                    .padding(11.dp)
                                    .verticalScroll(logScrollState)
                            ) {
                                Text(
                                    text = logs.joinToString("\n"),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFFC4B5FD),
                                    lineHeight = 15.sp
                                )
                            }
                            if (isJailbroken || isVerified) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0x10FFFFFF))
                                        .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "ssh root@$targetHost",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = BlueAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x18FFFFFF))
                                            .border(1.dp, Color(0x28FFFFFF), CircleShape)
                                            .clickable {
                                                val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("ssh", "ssh root@$targetHost"))
                                                log("[ui] copied")
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, null, tint = TextPrimary, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 14.dp, end = 14.dp, top = contentTop, bottom = contentBottom),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("uname -a", "uptime", "free -m", "df -h", "ps", "ls /etc", "logread | tail -n 30").forEach { c ->
                            GhostChip(
                                label = c,
                                tint = BlueAccent,
                                onClick = {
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
                                }
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(TermSurface)
                            .border(1.dp, GlassCardBorder, RoundedCornerShape(18.dp))
                            .padding(14.dp)
                            .verticalScroll(termScrollState)
                            .horizontalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = termOut,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = Color(0xFFD8D6FF),
                            lineHeight = 17.sp
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashField(
                            label = "",
                            value = termCmd,
                            onValueChange = { termCmd = it },
                            placeholder = "Enter SSH command…",
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(Brush.horizontalGradient(listOf(BlueAccent, PurpleAccent)))
                                .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(11.dp))
                                .clickable {
                                    val c = termCmd.trim()
                                    if (c.isEmpty()) return@clickable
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
                                }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = TextPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                2 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = contentTop, bottom = contentBottom),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        DashSection(
                            title = "Connected Devices (${devices.size})",
                            accent = BlueAccent,
                            trailing = {
                                GhostChip(label = "Scan", icon = Icons.Rounded.Refresh, tint = BlueAccent, onClick = { loadDevices() })
                            }
                        ) {
                            if (devices.isEmpty()) {
                                Text("Tap Scan to inspect active DHCP clients.", fontSize = 12.sp, color = TextMuted)
                            } else {
                                devices.forEach { d ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0x0DFFFFFF))
                                            .border(1.dp, Color(0x1CFFFFFF), RoundedCornerShape(14.dp))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                            Column {
                                                Text(d.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = TextPrimary)
                                                Text("${d.ip} • ${d.mac}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = TextMuted)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background((if (d.blocked) RedAccent else BlueAccent).copy(alpha = 0.18f))
                                                    .border(1.dp, (if (d.blocked) RedAccent else BlueAccent).copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = if (d.blocked) "BLOCKED" else "ONLINE",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (d.blocked) RedAccent else BlueAccent
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            GhostChip(
                                                label = if (d.blocked) "Unblock" else "Block",
                                                tint = if (d.blocked) BlueAccent else RedAccent,
                                                active = d.blocked,
                                                fillTint = RedAccent,
                                                onClick = {
                                                    val mac = d.mac.replace(Regex("[^0-9a-fA-F:]"), "")
                                                    val cmd = if (d.blocked) "iptables -D FORWARD -m mac --mac-source $mac -j DROP 2>&1 || true" else "iptables -I FORWARD 1 -m mac --mac-source $mac -j DROP 2>&1"
                                                    Thread { try { Lamp.ssh(targetHost, cmd); loadDevices() } catch (e: Exception) { handleSshError(e) } }.start()
                                                }
                                            )
                                            GhostChip(label = "Limit", tint = PurpleAccent, onClick = { speedTarget = d })
                                            GhostChip(
                                                label = "Ping",
                                                tint = TextPrimary,
                                                onClick = {
                                                    netHost = d.ip
                                                    Thread {
                                                        try {
                                                            val res = Lamp.ssh(targetHost, "ping -c 4 '${d.ip}'")
                                                            activity.runOnUiThread { netOut = res }
                                                        } catch (e: Exception) { handleSshError(e) }
                                                    }.start()
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        DashSection(
                            title = "Firewall & Traffic Redirect",
                            accent = RedAccent,
                            trailing = {
                                GhostChip(label = "Reload", icon = Icons.Rounded.Refresh, tint = TextMuted, onClick = { loadFw(); loadRedir() })
                            }
                        ) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                GhostChip(label = "Block IP", icon = Icons.Rounded.Add, tint = RedAccent, onClick = { showBlockDialog = true })
                                GhostChip(label = "Port Forward", icon = Icons.Rounded.Add, tint = BlueAccent, onClick = { showFwdDialog = true })
                                GhostChip(label = "Redirect", icon = Icons.Rounded.Add, tint = PurpleAccent, onClick = { showRedirDialog = true })
                            }
                            Text(
                                text = "HTTPS (443) redirects trigger a browser TLS warning unless the destination serves a trusted certificate.",
                                fontSize = 11.sp,
                                color = Color(0xFFFCA5A5)
                            )
                            fwRules.forEach { r ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x0DFFFFFF))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(r, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFFFDA4AF), modifier = Modifier.weight(1f))
                                    if (r.startsWith("-A ")) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = RedAccent,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { Thread { try { Lamp.ssh(targetHost, "iptables -D ${r.substring(3)}"); loadFw() } catch (e: Exception) { handleSshError(e) } }.start() }
                                        )
                                    }
                                }
                            }
                            redirRules.forEach { r ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0x0DFFFFFF))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(r, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFFD8B4FE), modifier = Modifier.weight(1f))
                                    if (r.startsWith("-A ")) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = PurpleAccent,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { Thread { try { Lamp.ssh(targetHost, "iptables -t nat -D ${r.substring(3)}"); loadRedir() } catch (e: Exception) { handleSshError(e) } }.start() }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        DashSection(title = "Network Diagnostics", accent = PurpleAccent) {
                            DashField(label = "Host or IP", value = netHost, onValueChange = { netHost = it }, placeholder = "1.1.1.1")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Ping" to "ping -c 4", "Traceroute" to "traceroute -m 12", "DNS" to "nslookup").forEach { (lbl, base) ->
                                    GhostChip(
                                        label = lbl,
                                        tint = BlueAccent,
                                        onClick = {
                                            val h = netHost.replace(Regex("[^a-zA-Z0-9.:_-]"), "").ifEmpty { "1.1.1.1" }
                                            Thread {
                                                try {
                                                    val res = Lamp.ssh(targetHost, "$base '$h' 2>&1")
                                                    activity.runOnUiThread { netOut = res }
                                                } catch (e: Exception) { handleSshError(e) }
                                            }.start()
                                        }
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(TermSurface)
                                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(13.dp))
                                    .padding(11.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(netOut, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color(0xFFBFDBFE))
                            }
                        }
                    }
                }

                3 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 14.dp, end = 14.dp, top = contentTop, bottom = contentBottom),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(GlassCard)
                            .border(1.dp, GlassCardBorder, RoundedCornerShape(16.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GhostChip(label = "/", tint = PurpleAccent, active = fmPath == "/", onClick = { loadDir("/") })
                        val segs = fmPath.removePrefix("/").split("/").filter { it.isNotEmpty() }
                        var acc = ""
                        segs.forEach { s ->
                            acc += "/$s"
                            val tgt = acc
                            GhostChip(label = s, tint = BlueAccent, active = tgt == fmPath, onClick = { loadDir(tgt) })
                        }
                        GhostChip(label = "Refresh", icon = Icons.Rounded.Refresh, tint = TextMuted, onClick = { loadDir(fmPath) })
                    }
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(fmDirs.size) { i ->
                            val name = fmDirs[i]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(GlassCard)
                                    .border(1.dp, GlassCardBorder, RoundedCornerShape(14.dp))
                                    .clickable { loadDir(if (fmPath == "/") "/$name" else "$fmPath/$name") }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Folder, null, tint = PurpleAccent, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(name, fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = TextPrimary)
                            }
                        }
                        items(fmFiles.size) { i ->
                            val name = fmFiles[i]
                            val full = if (fmPath == "/") "/$name" else "$fmPath/$name"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(GlassCard)
                                    .border(1.dp, GlassCardBorder, RoundedCornerShape(14.dp))
                                    .clickable {
                                        Thread {
                                            try {
                                                val c = Lamp.ssh(targetHost, "head -c 32768 '${full.replace("'", "'\\''")}' 2>&1")
                                                activity.runOnUiThread { editingFile = full to c }
                                            } catch (e: Exception) { handleSshError(e) }
                                        }.start()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.InsertDriveFile, null, tint = BlueAccent, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(name, fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = TextPrimary)
                            }
                        }
                    }
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = contentTop, bottom = contentBottom),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        DashSection(
                            title = "RGB LED Controller",
                            accent = PurpleAccent,
                            trailing = {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(ledColor))
                                        .border(1.dp, Color(0x45FFFFFF), CircleShape)
                                )
                            }
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AndroidView(
                                    factory = { ctx -> Lamp.Wheel(ctx).apply { setPick { c -> ledColor = c; Thread { Lamp.apply(targetHost, c) { log(it) } }.start() } } },
                                    modifier = Modifier.size(220.dp)
                                )
                                GhostChip(
                                    label = "LED Off",
                                    icon = Icons.Rounded.PowerSettingsNew,
                                    tint = RedAccent,
                                    active = true,
                                    fillTint = RedAccent,
                                    onClick = { ledColor = AColor.BLACK; Thread { Lamp.apply(targetHost, AColor.BLACK) { log(it) } }.start() }
                                )
                            }
                        }
                    }

                    item {
                        DashSection(title = "System Services & Security", accent = BlueAccent) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "Restart SSH" to Pair("/etc/init.d/idu-ssh restart 2>&1 || /etc/init.d/dropbear restart 2>&1", BlueAccent),
                                    "Restart DNS" to Pair("/etc/init.d/dnsmasq restart 2>&1 && echo ok", BlueAccent),
                                    "Backup /etc" to Pair("tar -czf /tmp/etc-config-backup.tar.gz /etc/config 2>&1 && ls -lh /tmp/etc-config-backup.tar.gz", PurpleAccent),
                                    "logread" to Pair("logread 2>/dev/null | tail -n 60", TextPrimary),
                                    "dmesg" to Pair("dmesg | tail -n 50", TextPrimary),
                                    "Reboot" to Pair("reboot", RedAccent)
                                ).forEach { (lbl, spec) ->
                                    GhostChip(
                                        label = lbl,
                                        tint = spec.second,
                                        active = spec.second == RedAccent,
                                        fillTint = spec.second,
                                        onClick = {
                                            Thread {
                                                try {
                                                    val res = Lamp.ssh(targetHost, spec.first)
                                                    activity.runOnUiThread { svcOut = res.ifEmpty { "(done)" } }
                                                } catch (e: Exception) {
                                                    activity.runOnUiThread { svcOut = "[err] ${e.message}" }
                                                    handleSshError(e)
                                                }
                                            }.start()
                                        }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GhostChip(label = "Root Password", icon = Icons.Rounded.Lock, tint = PurpleAccent, onClick = { showRootPwDialog = true })
                                GhostChip(
                                    label = "Clear Saved Pass",
                                    tint = TextMuted,
                                    onClick = {
                                        Lamp.sshPassword = ""
                                        prefs.edit().remove("ssh_password").apply()
                                        svcOut = "Saved SSH password cleared."
                                    }
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(TermSurface)
                                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(13.dp))
                                    .padding(11.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(svcOut, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color(0xFFD8D6FF))
                            }
                        }
                    }

                    item {
                        DashSection(title = "About", accent = RedAccent) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("airfiber jbr3ak", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                    Text("v${installedVer(activity)} • JIDU 6j01 / 6j11", fontSize = 12.sp, color = TextMuted)
                                }
                                GhostChip(
                                    label = "Check Updates",
                                    icon = Icons.Rounded.Download,
                                    tint = BlueAccent,
                                    active = true,
                                    fillTint = BlueAccent,
                                    onClick = { checkUpdates() }
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(topInset + 64.dp)
                .align(Alignment.TopCenter)
                .hazeBlur(input = HazeInput.Sources(hazeState), style = edgeBlurStyle)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xCC060711), Color(0x66060711), Color.Transparent)
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .height(54.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = sectionNames[tab],
                    transitionSpec = {
                        (slideInVertically(
                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                        ) { it / 2 } + fadeIn(tween(180)) + scaleIn(initialScale = 0.94f)) togetherWith
                            (slideOutVertically(tween(140)) { -it / 2 } + fadeOut(tween(140)) + scaleOut(targetScale = 0.96f))
                    },
                    label = "topTitle"
                ) { label ->
                    Text(
                        text = label,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp,
                        color = TextPrimary,
                        fontFamily = sfFont
                    )
                }
            }
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .hazeBlur(input = HazeInput.Sources(hazeState), style = barBlurStyle)
                    .background(GlassBarFill)
                    .border(
                        1.dp,
                        Brush.verticalGradient(listOf(GlassBarBorderTop, GlassBarBorderBottom)),
                        RoundedCornerShape(18.dp)
                    )
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 32.dp, height = 30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .clickable { verify() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (isVerified) BlueAccent else if (isJailbroken) PurpleAccent else RedAccent)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(width = 32.dp, height = 30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .clickable { checkUpdates() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Updates",
                        tint = BlueAccent,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .widthIn(max = 390.dp)
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .hazeBlur(input = HazeInput.Sources(hazeState), style = barBlurStyle)
                    .background(GlassBarFill)
                    .border(
                        1.dp,
                        Brush.verticalGradient(listOf(GlassBarBorderTop, GlassBarBorderBottom)),
                        RoundedCornerShape(28.dp)
                    )
                    .padding(4.dp)
            ) {
                val slotWidth = maxWidth / dockIcons.size
                val lensX by animateDpAsState(
                    targetValue = slotWidth * tab,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                    label = "dockLens"
                )
                Box(
                    modifier = Modifier
                        .offset(x = lensX)
                        .width(slotWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(RedAccent.copy(alpha = 0.24f), PurpleAccent.copy(alpha = 0.28f), BlueAccent.copy(alpha = 0.24f))
                            )
                        )
                        .border(
                            1.dp,
                            Brush.verticalGradient(listOf(Color(0x4DFFFFFF), Color(0x18FFFFFF))),
                            RoundedCornerShape(24.dp)
                        )
                )
                Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    dockIcons.forEachIndexed { idx, ico ->
                        val selected = tab == idx
                        val icoScale by animateFloatAsState(
                            targetValue = if (selected) 1.1f else 0.96f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 440f),
                            label = "dockIco"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(24.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    tab = idx
                                    if (idx == 2) {
                                        if (devices.isEmpty()) loadDevices()
                                        if (fwRules.isEmpty()) loadFw()
                                        if (redirRules.isEmpty()) loadRedir()
                                    }
                                    if (idx == 3 && fmDirs.isEmpty() && fmFiles.isEmpty()) loadDir(fmPath)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = ico,
                                contentDescription = null,
                                tint = if (selected) TextPrimary else TextDim,
                                modifier = Modifier
                                    .size(23.dp)
                                    .scale(icoScale)
                            )
                        }
                    }
                }
            }
        }
    }

    if (sshPassPrompt) {
        GlassModal(
            title = "SSH Password Required",
            accent = PurpleAccent,
            onDismiss = { sshPassPrompt = false },
            confirmLabel = "Connect",
            onConfirm = {
                Lamp.sshPassword = sshPassDraft
                prefs.edit().putString("ssh_password", sshPassDraft).apply()
                sshPassPrompt = false
                verify()
            }
        ) {
            DashField(label = "Root password", value = sshPassDraft, onValueChange = { sshPassDraft = it }, isPassword = true)
        }
    }

    speedTarget?.let { dev ->
        val rates = listOf("Unlimited" to "0", "1 Mbps" to "125kb/s", "5 Mbps" to "625kb/s", "10 Mbps" to "1250kb/s", "25 Mbps" to "3125kb/s")
        Dialog(onDismissRequest = { speedTarget = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xF20B0D1C))
                    .border(1.dp, GlassBarBorderTop, RoundedCornerShape(22.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Limit Speed • ${dev.name}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                rates.forEach { (lbl, rate) ->
                    GhostChip(
                        label = lbl,
                        tint = PurpleAccent,
                        onClick = {
                            val ip = dev.ip.replace(Regex("[^0-9.]"), "")
                            val clean = "iptables -D FORWARD -d $ip -m hashlimit --hashlimit-name jidu_${ip.replace(".", "_")} --hashlimit-above 1kb/s --hashlimit-mode dstip -j ACCEPT 2>/dev/null || true; iptables -D FORWARD -d $ip -j DROP 2>/dev/null || true; "
                            val apply = if (rate == "0") "echo cleared" else "iptables -I FORWARD 1 -d $ip -j DROP && iptables -I FORWARD 1 -d $ip -m hashlimit --hashlimit-name jidu_${ip.replace(".", "_")} --hashlimit-above $rate --hashlimit-mode dstip -j ACCEPT 2>&1"
                            Thread { try { val res = Lamp.ssh(targetHost, clean + apply); activity.runOnUiThread { netOut = res.ifEmpty { "Applied $lbl" } } } catch (_: Exception) {} }.start()
                            speedTarget = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    GhostChip(label = "Close", tint = TextMuted, onClick = { speedTarget = null })
                }
            }
        }
    }

    if (showBlockDialog) {
        var ip by remember { mutableStateOf("") }
        var port by remember { mutableStateOf("") }
        GlassModal(
            title = "Block IP / Port",
            accent = RedAccent,
            onDismiss = { showBlockDialog = false },
            confirmLabel = "Block",
            onConfirm = {
                val sIp = ip.replace(Regex("[^0-9./]"), "")
                val sPt = port.replace(Regex("[^0-9]"), "")
                if (sIp.isNotEmpty()) {
                    val cmd = if (sPt.isEmpty()) "iptables -I FORWARD 1 -d $sIp -j DROP 2>&1" else "iptables -I FORWARD 1 -d $sIp -p tcp --dport $sPt -j DROP 2>&1"
                    Thread { try { Lamp.ssh(targetHost, cmd); loadFw() } catch (_: Exception) {} }.start()
                }
                showBlockDialog = false
            }
        ) {
            DashField(label = "IP Address", value = ip, onValueChange = { ip = it }, placeholder = "192.168.31.50")
            DashField(label = "Port (optional)", value = port, onValueChange = { port = it }, placeholder = "443")
        }
    }

    if (showFwdDialog) {
        var ep by remember { mutableStateOf("") }
        var ii by remember { mutableStateOf("") }
        var ip by remember { mutableStateOf("") }
        GlassModal(
            title = "Add Port Forward (TCP)",
            accent = BlueAccent,
            onDismiss = { showFwdDialog = false },
            confirmLabel = "Add",
            onConfirm = {
                val cmd = "uci add firewall redirect >/dev/null && uci set firewall.@redirect[-1].src='wan' && uci set firewall.@redirect[-1].proto='tcp' && uci set firewall.@redirect[-1].src_dport='$ep' && uci set firewall.@redirect[-1].dest='lan' && uci set firewall.@redirect[-1].dest_ip='$ii' && uci set firewall.@redirect[-1].dest_port='$ip' && uci set firewall.@redirect[-1].target='DNAT' && uci commit firewall && /etc/init.d/firewall reload 2>&1"
                Thread { try { val r = Lamp.ssh(targetHost, cmd); activity.runOnUiThread { netOut = r.ifEmpty { "Added" } } } catch (_: Exception) {} }.start()
                showFwdDialog = false
            }
        ) {
            DashField(label = "External port", value = ep, onValueChange = { ep = it }, placeholder = "8080")
            DashField(label = "Internal IP", value = ii, onValueChange = { ii = it }, placeholder = "192.168.31.100")
            DashField(label = "Internal port", value = ip, onValueChange = { ip = it }, placeholder = "80")
        }
    }

    if (showRedirDialog) {
        var src by remember { mutableStateOf("ALL") }
        var sp by remember { mutableStateOf("80") }
        var dst by remember { mutableStateOf("") }
        GlassModal(
            title = "Add Traffic Redirect",
            accent = PurpleAccent,
            onDismiss = { showRedirDialog = false },
            confirmLabel = "Apply",
            onConfirm = {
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
            }
        ) {
            DashField(label = "ALL or device IP", value = src, onValueChange = { src = it }, placeholder = "ALL")
            DashField(label = "Source port (80/53/443)", value = sp, onValueChange = { sp = it }, placeholder = "80")
            DashField(label = "URL or IP:port", value = dst, onValueChange = { dst = it }, placeholder = "https://example.com")
            Text("HTTPS (443) redirects show a TLS warning unless the destination serves a trusted cert.", fontSize = 11.sp, color = Color(0xFFFCA5A5))
        }
    }

    editingFile?.let { (path, initial) ->
        var text by remember(path) { mutableStateOf(initial) }
        GlassModal(
            title = path,
            accent = BlueAccent,
            onDismiss = { editingFile = null },
            confirmLabel = "Save",
            dismissLabel = "Close",
            onConfirm = {
                val b64 = Base64.encodeToString(text.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                val safe = path.replace("'", "'\\''")
                Thread { try { Lamp.ssh(targetHost, "echo '$b64' | base64 -d > '$safe' 2>&1") } catch (_: Exception) {} }.start()
                editingFile = null
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(TermSurface)
                    .border(1.dp, GlassInputBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    textStyle = TextStyle(color = TextPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(BlueAccent),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showRootPwDialog) {
        var pw by remember { mutableStateOf("") }
        GlassModal(
            title = "Set Root Password",
            accent = PurpleAccent,
            onDismiss = { showRootPwDialog = false },
            confirmLabel = "Set",
            onConfirm = {
                val safe = pw.replace("'", "'\\''")
                Thread { try { val r = Lamp.ssh(targetHost, "printf '%s\\n%s\\n' '$safe' '$safe' | passwd root 2>&1"); activity.runOnUiThread { svcOut = r.ifEmpty { "Password updated" } } } catch (_: Exception) {} }.start()
                showRootPwDialog = false
            }
        ) {
            DashField(label = "New password", value = pw, onValueChange = { pw = it }, isPassword = true)
        }
    }

    updateApk?.let { apk ->
        GlassModal(
            title = "Install Update",
            accent = BlueAccent,
            onDismiss = { updateApk = null },
            confirmLabel = "Install",
            dismissLabel = "Later",
            onConfirm = {
                val uri: Uri = FileProvider.getUriForFile(activity, "com.mineogo.jidutool.fileprovider", apk)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                activity.startActivity(intent)
                updateApk = null
            }
        ) {
            Text("A new version of airfiber jbr3ak is ready to install.", fontSize = 13.sp, color = TextMuted)
        }
    }
}
