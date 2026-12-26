package com.mineogo.jidutool

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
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
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkPing
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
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

private val BgCarbon = Color(0xFF08090B)
private val CardSurface = Color(0xBF141519)
private val CardHairline = Color(0x18FFFFFF)
private val SubRowFill = Color(0x12FFFFFF)
private val InputFill = Color(0x14FFFFFF)
private val InputBorder = Color(0x20FFFFFF)
private val RimTop = Color(0x3DFFFFFF)
private val RimBottom = Color(0x12FFFFFF)
private val FiberBlue = Color(0xFF0A84FF)
private val SignalCyan = Color(0xFF38BDF8)
private val RootGreen = Color(0xFF30D158)
private val WarmAmber = Color(0xFFFF9F0A)
private val SystemRed = Color(0xFFFF453A)
private val InkPrimary = Color(0xFFF5F6FA)
private val InkMuted = Color(0xFFA0A4B3)
private val InkDim = Color(0xFF6B7082)
private val ConsoleBg = Color(0xEB050608)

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
                    primary = FiberBlue,
                    secondary = SignalCyan,
                    tertiary = RootGreen,
                    background = BgCarbon,
                    surface = Color(0xFF141519),
                    surfaceVariant = Color(0xFF1C1E24),
                    onBackground = InkPrimary,
                    onSurface = InkPrimary,
                    onPrimary = InkPrimary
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
private fun StudioSection(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CardSurface)
            .border(0.8.dp, CardHairline, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.15).sp,
                color = InkPrimary
            )
            if (trailing != null) trailing()
        }
        content()
    }
}

@Composable
private fun StudioField(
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
        targetValue = if (focused) FiberBlue else InputBorder,
        animationSpec = tween(160),
        label = "fBorder"
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label.isNotEmpty()) {
            Text(text = label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = InkMuted)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(InputFill)
                .border(0.9.dp, borderColor, RoundedCornerShape(11.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                visualTransformation = if (isPassword && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
                textStyle = TextStyle(
                    color = InkPrimary,
                    fontSize = 14.sp,
                    fontFamily = fontFamily ?: FontFamily.Default
                ),
                cursorBrush = SolidColor(FiberBlue),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { focused = it.isFocused },
                decorationBox = { inner ->
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, color = InkDim, fontSize = 14.sp)
                    }
                    inner()
                }
            )
            if (isPassword) {
                Icon(
                    imageVector = if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = null,
                    tint = InkMuted,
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
private fun TactileSolidButton(
    label: String,
    icon: ImageVector,
    color: Color = FiberBlue,
    busy: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !busy) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "tSolid"
    )
    val topCol = color.copy(alpha = if (enabled) 1f else 0.4f)
    val botCol = Color(
        red = (color.red * 0.78f).coerceIn(0f, 1f),
        green = (color.green * 0.78f).coerceIn(0f, 1f),
        blue = (color.blue * 0.78f).coerceIn(0f, 1f),
        alpha = if (enabled) 1f else 0.4f
    )
    Box(
        modifier = modifier
            .scale(scale)
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(topCol, botCol)))
            .border(0.8.dp, Brush.verticalGradient(listOf(Color(0x52FFFFFF), Color(0x14000000))), RoundedCornerShape(12.dp))
            .clickable(enabled = enabled && !busy, interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (busy) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            } else {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BeveledPillButton(
    label: String,
    icon: ImageVector? = null,
    tint: Color = InkPrimary,
    accentFill: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "bPill"
    )
    val bg = if (accentFill) tint.copy(alpha = 0.18f) else Color(0x18FFFFFF)
    val rim = if (accentFill) tint.copy(alpha = 0.45f) else Color(0x28FFFFFF)
    Row(
        modifier = modifier
            .scale(scale)
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(0.8.dp, Brush.verticalGradient(listOf(rim, Color(0x10FFFFFF))), RoundedCornerShape(10.dp))
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = tint, maxLines = 1)
    }
}

@Composable
private fun HardwareTileButton(
    label: String,
    icon: ImageVector,
    badgeColor: Color,
    danger: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "hTile"
    )
    Row(
        modifier = modifier
            .scale(scale)
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (danger) SystemRed.copy(alpha = 0.14f) else SubRowFill)
            .border(
                0.8.dp,
                Brush.verticalGradient(
                    listOf(
                        if (danger) SystemRed.copy(alpha = 0.42f) else Color(0x26FFFFFF),
                        Color(0x0CFFFFFF)
                    )
                ),
                RoundedCornerShape(12.dp)
            )
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(badgeColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (danger) Color(0xFFFF8A80) else InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RecessedSquareIcon(
    icon: ImageVector,
    tint: Color = InkPrimary,
    onClick: () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "rSq"
    )
    Box(
        modifier = Modifier
            .scale(scale)
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0x18FFFFFF))
            .border(0.8.dp, Brush.verticalGradient(listOf(Color(0x30FFFFFF), Color(0x10FFFFFF))), RoundedCornerShape(9.dp))
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun SegmentedBar(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(Color(0x16FFFFFF))
            .border(0.8.dp, CardHairline, RoundedCornerShape(11.dp))
            .padding(3.dp)
    ) {
        val segW = maxWidth / options.size
        val pillX by animateDpAsState(
            targetValue = segW * selected,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
            label = "segPill"
        )
        Box(
            modifier = Modifier
                .offset(x = pillX)
                .width(segW)
                .fillMaxHeight()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x28FFFFFF))
                .border(0.8.dp, Brush.verticalGradient(listOf(RimTop, RimBottom)), RoundedCornerShape(8.dp))
        )
        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            options.forEachIndexed { idx, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(idx) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (selected == idx) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected == idx) InkPrimary else InkMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) RootGreen else Color(0x28FFFFFF),
        animationSpec = tween(220),
        label = "swTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "swThumb"
    )
    Box(
        modifier = Modifier
            .width(46.dp)
            .height(27.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(trackColor)
            .border(0.8.dp, Color(0x33FFFFFF), RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(21.dp)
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
            val clamped = raw.coerceIn(0.08f, 1f)
            val bh = if (i >= startIdx) size.height * clamped else size.height * 0.1f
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
    accent: Color = FiberBlue,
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
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xF5121318))
                .border(0.8.dp, Brush.verticalGradient(listOf(RimTop, RimBottom)), RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
            content()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BeveledPillButton(label = dismissLabel, tint = InkMuted, onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                BeveledPillButton(label = confirmLabel, tint = accent, accentFill = true, onClick = onConfirm)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JiduApp(activity: ComponentActivity, prefs: SharedPreferences, sfFont: FontFamily) {
    var tab by remember { mutableIntStateOf(0) }
    var netSection by remember { mutableIntStateOf(0) }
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

    val barBlurStyle = HazeMaterials.thin(containerColor = Color(0xFF101216)).then {
        blurRadius(22.dp)
        backgroundColor(Color(0xFF0A0B0E))
    }
    val edgeBlurStyle = remember {
        HazeBlurStyle {
            blurRadius(10.dp)
            backgroundColor(BgCarbon)
            progressive(
                HazeProgressive.verticalGradient(
                    startIntensity = 1f,
                    endIntensity = 0f
                )
            )
            mask(
                Brush.verticalGradient(
                    0f to Color.Black,
                    0.48f to Color.Black,
                    1f to Color.Transparent
                )
            )
        }
    }

    var cpuText by remember { mutableStateOf("—") }
    var cpuVal by remember { mutableFloatStateOf(0f) }
    var ramText by remember { mutableStateOf("—") }
    var ramPct by remember { mutableIntStateOf(0) }
    var dlText by remember { mutableStateOf("—") }
    var ulText by remember { mutableStateOf("—") }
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
                                        dlText = fmtBytes((rxSpeed * 1024f).toLong()) + "/s"
                                        ulText = fmtBytes((txSpeed * 1024f).toLong()) + "/s"
                                        pushSample(dlHist, (rxSpeed / 2048f).coerceIn(0.08f, 1f))
                                        pushSample(ulHist, (txSpeed / 1024f).coerceIn(0.08f, 1f))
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
    val contentTop = topInset + 72.dp
    val contentBottom = botInset + 88.dp

    val sectionNames = listOf("Overview", "Terminal", "Network", "Files", "Controls")
    val dockIcons = listOf(
        Icons.Rounded.Bolt,
        Icons.Rounded.Terminal,
        Icons.Rounded.Wifi,
        Icons.Rounded.Folder,
        Icons.Rounded.Tune
    )

    Box(modifier = Modifier.fillMaxSize().background(BgCarbon)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BgCarbon)
                .hazeSource(hazeState)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x3D13284A), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.04f),
                        radius = size.width * 1.05f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x1E0A84FF), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.85f),
                        radius = size.width * 0.9f
                    )
                )
            }

            when (tab) {
                0 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = contentTop, bottom = contentBottom),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        StudioSection(
                            title = "Router & Root SSH",
                            trailing = {
                                BeveledPillButton(
                                    label = "Verify",
                                    icon = Icons.Rounded.Security,
                                    tint = FiberBlue,
                                    accentFill = true,
                                    onClick = { verify() }
                                )
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0x18FFFFFF))
                                            .border(0.8.dp, CardHairline, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Router,
                                            contentDescription = null,
                                            tint = if (isVerified) RootGreen else if (isJailbroken) WarmAmber else InkMuted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isVerified) RootGreen else if (isJailbroken) WarmAmber else SystemRed)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = statusText,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = InkPrimary
                                            )
                                        }
                                        Text(
                                            text = "$modelText • $targetHost",
                                            fontSize = 12.sp,
                                            color = InkMuted
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SubRowFill)
                                    .border(0.8.dp, CardHairline, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(if (bootSsh) RootGreen else Color(0xFF2C2F3A)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.PowerSettingsNew,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("SSH on Boot", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
                                        Text("Auto-start dropbear at startup", fontSize = 11.sp, color = InkMuted)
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
                        StudioSection(
                            title = "Live Telemetry",
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (isVerified) RootGreen else InkDim)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (isVerified) "2.5s" else "Idle",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isVerified) InkMuted else InkDim
                                    )
                                }
                            }
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(SubRowFill)
                                        .border(0.8.dp, CardHairline, RoundedCornerShape(13.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Memory, null, tint = SignalCyan, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("CPU", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = InkMuted)
                                    }
                                    Text(cpuText, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
                                    SparkBars(cpuHist, SignalCyan, Modifier.fillMaxWidth().height(26.dp))
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(SubRowFill)
                                        .border(0.8.dp, CardHairline, RoundedCornerShape(13.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Speed, null, tint = FiberBlue, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Memory", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = InkMuted)
                                    }
                                    Text(ramText, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = InkPrimary, maxLines = 1)
                                    SparkBars(ramHist, FiberBlue, Modifier.fillMaxWidth().height(26.dp))
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(SubRowFill)
                                        .border(0.8.dp, CardHairline, RoundedCornerShape(13.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Download", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = RootGreen)
                                    Text(dlText, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
                                    SparkBars(dlHist, RootGreen, Modifier.fillMaxWidth().height(22.dp))
                                    Text("Up: $uptimeText", fontSize = 11.sp, color = InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(SubRowFill)
                                        .border(0.8.dp, CardHairline, RoundedCornerShape(13.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("Upload", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = WarmAmber)
                                    Text(ulText, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
                                    SparkBars(ulHist, WarmAmber, Modifier.fillMaxWidth().height(22.dp))
                                    Text("Load: $loadText", fontSize = 11.sp, color = InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SubRowFill)
                                    .border(0.8.dp, CardHairline, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Storage, null, tint = InkMuted, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Flash Storage", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = InkMuted)
                                    }
                                    Text(diskText, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = InkPrimary)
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
                                            .background(if (diskPct > 85) SystemRed else FiberBlue)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        StudioSection(title = "Jailbreak Unlock") {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StudioField(
                                    label = "Router URL",
                                    value = urlInput,
                                    onValueChange = { urlInput = it },
                                    placeholder = "https://192.168.31.1",
                                    modifier = Modifier.weight(1.15f)
                                )
                                StudioField(
                                    label = "Admin Pass",
                                    value = passInput,
                                    onValueChange = { passInput = it },
                                    isPassword = true,
                                    modifier = Modifier.weight(0.85f)
                                )
                            }
                            TactileSolidButton(
                                label = if (busy) "Running Exploit…" else "Start Jailbreak",
                                icon = Icons.Rounded.Bolt,
                                color = SystemRed,
                                busy = busy,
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
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ConsoleBg)
                                    .border(0.8.dp, CardHairline, RoundedCornerShape(12.dp))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0x0CFFFFFF))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Exploit Console", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = InkMuted)
                                    Text("${logs.size} lines", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = InkDim)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .padding(10.dp)
                                        .verticalScroll(logScrollState)
                                ) {
                                    Text(
                                        text = logs.joinToString("\n"),
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFF93E5B0),
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                            if (isJailbroken || isVerified) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SubRowFill)
                                        .border(0.8.dp, CardHairline, RoundedCornerShape(12.dp))
                                        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "ssh root@$targetHost",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = SignalCyan,
                                        modifier = Modifier.weight(1f)
                                    )
                                    RecessedSquareIcon(
                                        icon = Icons.Rounded.ContentCopy,
                                        tint = InkPrimary,
                                        onClick = {
                                            val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("ssh", "ssh root@$targetHost"))
                                            log("[ui] copied")
                                        }
                                    )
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
                            BeveledPillButton(
                                label = c,
                                tint = SignalCyan,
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
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(ConsoleBg)
                            .border(0.8.dp, CardHairline, RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0x0DFFFFFF))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(if (isVerified) RootGreen else WarmAmber))
                                Spacer(Modifier.width(7.dp))
                                Text("root@$targetHost", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = InkMuted)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                RecessedSquareIcon(
                                    icon = Icons.Rounded.ContentCopy,
                                    tint = InkMuted,
                                    onClick = {
                                        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("term", termOut))
                                    }
                                )
                                RecessedSquareIcon(
                                    icon = Icons.Rounded.ClearAll,
                                    tint = InkMuted,
                                    onClick = { termOut = "SSH session ready.\n" }
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(12.dp)
                                .verticalScroll(termScrollState)
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = termOut,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = Color(0xFFA7F3D0),
                                lineHeight = 17.sp
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioField(
                            label = "",
                            value = termCmd,
                            onValueChange = { termCmd = it },
                            placeholder = "Enter SSH command…",
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.weight(1f)
                        )
                        TactileSolidButton(
                            label = "Run",
                            icon = Icons.Rounded.PlayArrow,
                            color = FiberBlue,
                            onClick = {
                                val c = termCmd.trim()
                                if (c.isEmpty()) return@TactileSolidButton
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
                            },
                            modifier = Modifier.width(102.dp)
                        )
                    }
                }

                2 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = contentTop, bottom = contentBottom),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SegmentedBar(
                            options = listOf("Devices (${devices.size})", "Firewall", "Diagnostics"),
                            selected = netSection,
                            onSelect = { netSection = it }
                        )
                    }
                    if (netSection == 0) {
                        item {
                            StudioSection(
                                title = "Connected Devices",
                                trailing = {
                                    RecessedSquareIcon(icon = Icons.Rounded.Refresh, tint = FiberBlue, onClick = { loadDevices() })
                                }
                            ) {
                                if (devices.isEmpty()) {
                                    Text("Tap refresh to scan active DHCP clients.", fontSize = 12.sp, color = InkMuted)
                                } else {
                                    devices.forEach { d ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(13.dp))
                                                .background(SubRowFill)
                                                .border(0.8.dp, CardHairline, RoundedCornerShape(13.dp))
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                                Column {
                                                    Text(d.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = InkPrimary)
                                                    Text("${d.ip} • ${d.mac}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = InkMuted)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background((if (d.blocked) SystemRed else RootGreen).copy(alpha = 0.16f))
                                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = if (d.blocked) "BLOCKED" else "ONLINE",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (d.blocked) SystemRed else RootGreen
                                                    )
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                                BeveledPillButton(
                                                    label = if (d.blocked) "Unblock" else "Block",
                                                    icon = Icons.Rounded.Block,
                                                    tint = if (d.blocked) FiberBlue else SystemRed,
                                                    accentFill = true,
                                                    onClick = {
                                                        val mac = d.mac.replace(Regex("[^0-9a-fA-F:]"), "")
                                                        val cmd = if (d.blocked) "iptables -D FORWARD -m mac --mac-source $mac -j DROP 2>&1 || true" else "iptables -I FORWARD 1 -m mac --mac-source $mac -j DROP 2>&1"
                                                        Thread { try { Lamp.ssh(targetHost, cmd); loadDevices() } catch (e: Exception) { handleSshError(e) } }.start()
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                BeveledPillButton(
                                                    label = "Limit",
                                                    icon = Icons.Rounded.Speed,
                                                    tint = WarmAmber,
                                                    onClick = { speedTarget = d },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                BeveledPillButton(
                                                    label = "Ping",
                                                    icon = Icons.Rounded.NetworkPing,
                                                    tint = SignalCyan,
                                                    onClick = {
                                                        netHost = d.ip
                                                        netSection = 2
                                                        Thread {
                                                            try {
                                                                val res = Lamp.ssh(targetHost, "ping -c 4 '${d.ip}'")
                                                                activity.runOnUiThread { netOut = res }
                                                            } catch (e: Exception) { handleSshError(e) }
                                                        }.start()
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (netSection == 1) {
                        item {
                            StudioSection(
                                title = "Firewall & Traffic Redirect",
                                trailing = {
                                    RecessedSquareIcon(icon = Icons.Rounded.Refresh, tint = FiberBlue, onClick = { loadFw(); loadRedir() })
                                }
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    HardwareTileButton(
                                        label = "Block IP",
                                        icon = Icons.Rounded.Block,
                                        badgeColor = SystemRed,
                                        danger = true,
                                        onClick = { showBlockDialog = true },
                                        modifier = Modifier.weight(1f)
                                    )
                                    HardwareTileButton(
                                        label = "Forward",
                                        icon = Icons.Rounded.Route,
                                        badgeColor = FiberBlue,
                                        onClick = { showFwdDialog = true },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                HardwareTileButton(
                                    label = "Add HTTP / HTTPS Traffic Redirect",
                                    icon = Icons.Rounded.Add,
                                    badgeColor = WarmAmber,
                                    onClick = { showRedirDialog = true },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "HTTPS (443) redirects trigger a browser TLS warning unless the destination serves a trusted certificate.",
                                    fontSize = 11.sp,
                                    color = WarmAmber
                                )
                                fwRules.forEach { r ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(SubRowFill)
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(r, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFFFFA8A1), modifier = Modifier.weight(1f))
                                        if (r.startsWith("-A ")) {
                                            RecessedSquareIcon(
                                                icon = Icons.Rounded.DeleteOutline,
                                                tint = SystemRed,
                                                onClick = { Thread { try { Lamp.ssh(targetHost, "iptables -D ${r.substring(3)}"); loadFw() } catch (e: Exception) { handleSshError(e) } }.start() }
                                            )
                                        }
                                    }
                                }
                                redirRules.forEach { r ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(SubRowFill)
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(r, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = SignalCyan, modifier = Modifier.weight(1f))
                                        if (r.startsWith("-A ")) {
                                            RecessedSquareIcon(
                                                icon = Icons.Rounded.DeleteOutline,
                                                tint = WarmAmber,
                                                onClick = { Thread { try { Lamp.ssh(targetHost, "iptables -t nat -D ${r.substring(3)}"); loadRedir() } catch (e: Exception) { handleSshError(e) } }.start() }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            StudioSection(title = "Network Diagnostics") {
                                StudioField(label = "Host or IP", value = netHost, onValueChange = { netHost = it }, placeholder = "1.1.1.1")
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        Triple("Ping", "ping -c 4", Icons.Rounded.NetworkPing),
                                        Triple("Trace", "traceroute -m 12", Icons.Rounded.Route),
                                        Triple("DNS", "nslookup", Icons.Rounded.Dns)
                                    ).forEach { (lbl, base, ico) ->
                                        BeveledPillButton(
                                            label = lbl,
                                            icon = ico,
                                            tint = FiberBlue,
                                            accentFill = true,
                                            onClick = {
                                                val h = netHost.replace(Regex("[^a-zA-Z0-9.:_-]"), "").ifEmpty { "1.1.1.1" }
                                                Thread {
                                                    try {
                                                        val res = Lamp.ssh(targetHost, "$base '$h' 2>&1")
                                                        activity.runOnUiThread { netOut = res }
                                                    } catch (e: Exception) { handleSshError(e) }
                                                }.start()
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ConsoleBg)
                                        .border(0.8.dp, CardHairline, RoundedCornerShape(12.dp))
                                        .padding(11.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(netOut, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color(0xFFBAE6FD))
                                }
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
                            .clip(RoundedCornerShape(15.dp))
                            .background(CardSurface)
                            .border(0.8.dp, CardHairline, RoundedCornerShape(15.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BeveledPillButton(label = "/", tint = FiberBlue, accentFill = fmPath == "/", onClick = { loadDir("/") })
                            val segs = fmPath.removePrefix("/").split("/").filter { it.isNotEmpty() }
                            var acc = ""
                            segs.forEach { s ->
                                acc += "/$s"
                                val tgt = acc
                                BeveledPillButton(label = s, tint = InkPrimary, accentFill = tgt == fmPath, onClick = { loadDir(tgt) })
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        RecessedSquareIcon(icon = Icons.Rounded.Refresh, tint = FiberBlue, onClick = { loadDir(fmPath) })
                    }
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(fmDirs.size) { i ->
                            val name = fmDirs[i]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(CardSurface)
                                    .border(0.8.dp, CardHairline, RoundedCornerShape(13.dp))
                                    .clickable { loadDir(if (fmPath == "/") "/$name" else "$fmPath/$name") }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Folder, null, tint = WarmAmber, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(name, fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = InkPrimary, modifier = Modifier.weight(1f))
                                Icon(Icons.Rounded.ChevronRight, null, tint = InkDim, modifier = Modifier.size(18.dp))
                            }
                        }
                        items(fmFiles.size) { i ->
                            val name = fmFiles[i]
                            val full = if (fmPath == "/") "/$name" else "$fmPath/$name"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(CardSurface)
                                    .border(0.8.dp, CardHairline, RoundedCornerShape(13.dp))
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
                                Icon(Icons.Rounded.InsertDriveFile, null, tint = SignalCyan, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(name, fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = InkPrimary)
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
                        StudioSection(
                            title = "RGB LED Controller",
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
                                HardwareTileButton(
                                    label = "Turn Off LED",
                                    icon = Icons.Rounded.Lightbulb,
                                    badgeColor = SystemRed,
                                    danger = true,
                                    onClick = { ledColor = AColor.BLACK; Thread { Lamp.apply(targetHost, AColor.BLACK) { log(it) } }.start() },
                                    modifier = Modifier.width(170.dp)
                                )
                            }
                        }
                    }

                    item {
                        StudioSection(title = "Services & Security") {
                            val items = listOf(
                                Triple("Restart SSH", Icons.Rounded.RestartAlt, Pair(FiberBlue, "/etc/init.d/idu-ssh restart 2>&1 || /etc/init.d/dropbear restart 2>&1")),
                                Triple("Restart DNS", Icons.Rounded.Dns, Pair(SignalCyan, "/etc/init.d/dnsmasq restart 2>&1 && echo ok")),
                                Triple("Backup /etc", Icons.Rounded.Archive, Pair(WarmAmber, "tar -czf /tmp/etc-config-backup.tar.gz /etc/config 2>&1 && ls -lh /tmp/etc-config-backup.tar.gz")),
                                Triple("System Log", Icons.Rounded.Terminal, Pair(RootGreen, "logread 2>/dev/null | tail -n 60")),
                                Triple("Kernel Log", Icons.Rounded.Memory, Pair(Color(0xFF6366F1), "dmesg | tail -n 50")),
                                Triple("Reboot Router", Icons.Rounded.PowerSettingsNew, Pair(SystemRed, "reboot"))
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items.chunked(2).forEach { pair ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        pair.forEach { (lbl, ico, spec) ->
                                            HardwareTileButton(
                                                label = lbl,
                                                icon = ico,
                                                badgeColor = spec.first,
                                                danger = spec.first == SystemRed,
                                                onClick = {
                                                    Thread {
                                                        try {
                                                            val res = Lamp.ssh(targetHost, spec.second)
                                                            activity.runOnUiThread { svcOut = res.ifEmpty { "(done)" } }
                                                        } catch (e: Exception) {
                                                            activity.runOnUiThread { svcOut = "[err] ${e.message}" }
                                                            handleSshError(e)
                                                        }
                                                    }.start()
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                HardwareTileButton(
                                    label = "Root Password",
                                    icon = Icons.Rounded.Lock,
                                    badgeColor = FiberBlue,
                                    onClick = { showRootPwDialog = true },
                                    modifier = Modifier.weight(1f)
                                )
                                HardwareTileButton(
                                    label = "Clear Saved Pass",
                                    icon = Icons.Rounded.Key,
                                    badgeColor = Color(0xFF4B5563),
                                    onClick = {
                                        Lamp.sshPassword = ""
                                        prefs.edit().remove("ssh_password").apply()
                                        svcOut = "Saved SSH password cleared."
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(135.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ConsoleBg)
                                    .border(0.8.dp, CardHairline, RoundedCornerShape(12.dp))
                                    .padding(10.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(svcOut, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = InkMuted)
                            }
                        }
                    }

                    item {
                        StudioSection(title = "Application") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("airfiber jbr3ak", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
                                    Text("v${installedVer(activity)} • JIDU 6j01 / 6j11", fontSize = 12.sp, color = InkMuted)
                                }
                                BeveledPillButton(
                                    label = "Check Updates",
                                    icon = Icons.Rounded.Download,
                                    tint = FiberBlue,
                                    accentFill = true,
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
                .height(topInset + 72.dp)
                .align(Alignment.TopCenter)
                .hazeBlur(input = HazeInput.Sources(hazeState), style = edgeBlurStyle)
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xD608090B),
                        0.45f to Color(0x8808090B),
                        1f to Color.Transparent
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
            Box(modifier = Modifier.weight(1f)) {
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
                        color = InkPrimary,
                        fontFamily = sfFont
                    )
                }
            }
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .hazeBlur(input = HazeInput.Sources(hazeState), style = barBlurStyle)
                    .border(0.8.dp, Brush.verticalGradient(listOf(RimTop, RimBottom)), RoundedCornerShape(18.dp))
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 34.dp, height = 30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .clickable { verify() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (isVerified) RootGreen else if (isJailbroken) WarmAmber else SystemRed)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(width = 34.dp, height = 30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .clickable { checkUpdates() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Updates",
                        tint = InkPrimary,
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
                    .border(0.8.dp, Brush.verticalGradient(listOf(RimTop, RimBottom)), RoundedCornerShape(28.dp))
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
                        .background(Color(0x28FFFFFF))
                        .border(0.8.dp, Brush.verticalGradient(listOf(RimTop, RimBottom)), RoundedCornerShape(24.dp))
                )
                Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    dockIcons.forEachIndexed { idx, ico ->
                        val selected = tab == idx
                        val icoScale by animateFloatAsState(
                            targetValue = if (selected) 1.12f else 0.96f,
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
                                tint = if (selected) FiberBlue else InkMuted,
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
            accent = FiberBlue,
            onDismiss = { sshPassPrompt = false },
            confirmLabel = "Connect",
            onConfirm = {
                Lamp.sshPassword = sshPassDraft
                prefs.edit().putString("ssh_password", sshPassDraft).apply()
                sshPassPrompt = false
                verify()
            }
        ) {
            StudioField(label = "Root password", value = sshPassDraft, onValueChange = { sshPassDraft = it }, isPassword = true)
        }
    }

    speedTarget?.let { dev ->
        val rates = listOf("Unlimited" to "0", "1 Mbps" to "125kb/s", "5 Mbps" to "625kb/s", "10 Mbps" to "1250kb/s", "25 Mbps" to "3125kb/s")
        Dialog(onDismissRequest = { speedTarget = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xF5121318))
                    .border(0.8.dp, Brush.verticalGradient(listOf(RimTop, RimBottom)), RoundedCornerShape(20.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Limit Speed • ${dev.name}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
                rates.forEach { (lbl, rate) ->
                    BeveledPillButton(
                        label = lbl,
                        tint = if (rate == "0") RootGreen else WarmAmber,
                        accentFill = true,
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
                    BeveledPillButton(label = "Close", tint = InkMuted, onClick = { speedTarget = null })
                }
            }
        }
    }

    if (showBlockDialog) {
        var ip by remember { mutableStateOf("") }
        var port by remember { mutableStateOf("") }
        GlassModal(
            title = "Block IP / Port",
            accent = SystemRed,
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
            StudioField(label = "IP Address", value = ip, onValueChange = { ip = it }, placeholder = "192.168.31.50")
            StudioField(label = "Port (optional)", value = port, onValueChange = { port = it }, placeholder = "443")
        }
    }

    if (showFwdDialog) {
        var ep by remember { mutableStateOf("") }
        var ii by remember { mutableStateOf("") }
        var ip by remember { mutableStateOf("") }
        GlassModal(
            title = "Add Port Forward (TCP)",
            accent = FiberBlue,
            onDismiss = { showFwdDialog = false },
            confirmLabel = "Add",
            onConfirm = {
                val cmd = "uci add firewall redirect >/dev/null && uci set firewall.@redirect[-1].src='wan' && uci set firewall.@redirect[-1].proto='tcp' && uci set firewall.@redirect[-1].src_dport='$ep' && uci set firewall.@redirect[-1].dest='lan' && uci set firewall.@redirect[-1].dest_ip='$ii' && uci set firewall.@redirect[-1].dest_port='$ip' && uci set firewall.@redirect[-1].target='DNAT' && uci commit firewall && /etc/init.d/firewall reload 2>&1"
                Thread { try { val r = Lamp.ssh(targetHost, cmd); activity.runOnUiThread { netOut = r.ifEmpty { "Added" } } } catch (_: Exception) {} }.start()
                showFwdDialog = false
            }
        ) {
            StudioField(label = "External port", value = ep, onValueChange = { ep = it }, placeholder = "8080")
            StudioField(label = "Internal IP", value = ii, onValueChange = { ii = it }, placeholder = "192.168.31.100")
            StudioField(label = "Internal port", value = ip, onValueChange = { ip = it }, placeholder = "80")
        }
    }

    if (showRedirDialog) {
        var src by remember { mutableStateOf("ALL") }
        var sp by remember { mutableStateOf("80") }
        var dst by remember { mutableStateOf("") }
        GlassModal(
            title = "Add Traffic Redirect",
            accent = WarmAmber,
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
            StudioField(label = "ALL or device IP", value = src, onValueChange = { src = it }, placeholder = "ALL")
            StudioField(label = "Source port (80/53/443)", value = sp, onValueChange = { sp = it }, placeholder = "80")
            StudioField(label = "URL or IP:port", value = dst, onValueChange = { dst = it }, placeholder = "https://example.com")
            Text("HTTPS (443) redirects show a TLS warning unless the destination serves a trusted cert.", fontSize = 11.sp, color = WarmAmber)
        }
    }

    editingFile?.let { (path, initial) ->
        var text by remember(path) { mutableStateOf(initial) }
        GlassModal(
            title = path,
            accent = FiberBlue,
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
                    .background(ConsoleBg)
                    .border(0.8.dp, InputBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    textStyle = TextStyle(color = InkPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(FiberBlue),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (showRootPwDialog) {
        var pw by remember { mutableStateOf("") }
        GlassModal(
            title = "Set Root Password",
            accent = FiberBlue,
            onDismiss = { showRootPwDialog = false },
            confirmLabel = "Set",
            onConfirm = {
                val safe = pw.replace("'", "'\\''")
                Thread { try { val r = Lamp.ssh(targetHost, "printf '%s\\n%s\\n' '$safe' '$safe' | passwd root 2>&1"); activity.runOnUiThread { svcOut = r.ifEmpty { "Password updated" } } } catch (_: Exception) {} }.start()
                showRootPwDialog = false
            }
        ) {
            StudioField(label = "New password", value = pw, onValueChange = { pw = it }, isPassword = true)
        }
    }

    updateApk?.let { apk ->
        GlassModal(
            title = "Install Update",
            accent = FiberBlue,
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
            Text("A new version of airfiber jbr3ak is ready to install.", fontSize = 13.sp, color = InkMuted)
        }
    }
}
