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
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkPing
import androidx.compose.material.icons.rounded.OpenInFull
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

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

private data class ToastMsg(val text: String, val color: Color, val isSuccess: Boolean = true)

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
private fun StaggeredSection(
    index: Int,
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 45L)
        enter.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 360f))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = enter.value
                translationY = (1f - enter.value) * 20.dp.toPx()
                scaleX = 0.98f + enter.value * 0.02f
                scaleY = 0.98f + enter.value * 0.02f
            }
            .clip(RoundedCornerShape(18.dp))
            .background(CardSurface)
            .border(0.8.dp, CardHairline, RoundedCornerShape(18.dp))
            .animateContentSize(spring(dampingRatio = 0.82f, stiffness = 420f))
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
private fun AnimatedCheckStroke(
    color: Color = RootGreen,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val full = Path().apply {
            moveTo(w * 0.18f, h * 0.54f)
            lineTo(w * 0.42f, h * 0.78f)
            lineTo(w * 0.84f, h * 0.24f)
        }
        val pm = PathMeasure()
        pm.setPath(full, false)
        val seg = Path()
        pm.getSegment(0f, pm.length * progress.value, seg, true)
        drawPath(
            path = seg,
            color = color,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun ShimmerBar(height: Int = 14, widthFraction: Float = 1f) {
    val inf = rememberInfiniteTransition(label = "shimmer")
    val shift by inf.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing)),
        label = "shimmerX"
    )
    Canvas(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(height.dp)
            .clip(RoundedCornerShape(8.dp))
    ) {
        val sx = size.width * shift
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0x14FFFFFF), Color(0x32FFFFFF), Color(0x14FFFFFF)),
                start = Offset(sx - size.width * 0.4f, 0f),
                end = Offset(sx + size.width * 0.4f, size.height)
            )
        )
    }
}

@Composable
private fun StudioField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    isPassword: Boolean = false,
    shakeTrigger: Int = 0,
    fontFamily: FontFamily? = null,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            shake.snapTo(0f)
            shake.animateTo(1f, tween(340, easing = LinearEasing))
            shake.snapTo(0f)
        }
    }
    val borderColor by animateColorAsState(
        targetValue = if (shake.value > 0f) SystemRed else if (focused) FiberBlue else InputBorder,
        animationSpec = tween(160),
        label = "fBorder"
    )
    Column(
        modifier = modifier.graphicsLayer {
            val t = shake.value
            if (t > 0f) {
                translationX = sin(t * 6f * PI.toFloat()) * (1f - t) * 7.dp.toPx()
            }
        },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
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
        targetValue = if (pressed && enabled && !busy) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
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
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(topCol, botCol)))
            .border(0.8.dp, Brush.verticalGradient(listOf(Color(0x52FFFFFF), Color(0x14000000))), RoundedCornerShape(12.dp))
            .clickable(
                enabled = enabled && !busy,
                interactionSource = src,
                indication = ripple(bounded = true, color = Color(0x38FFFFFF)),
                onClick = onClick
            ),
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
    busy: Boolean = false,
    verified: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "bPill"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            verified -> RootGreen.copy(alpha = 0.22f)
            accentFill -> tint.copy(alpha = 0.18f)
            else -> Color(0x18FFFFFF)
        },
        animationSpec = tween(220),
        label = "bBg"
    )
    val rim = if (verified) RootGreen.copy(alpha = 0.52f) else if (accentFill) tint.copy(alpha = 0.45f) else Color(0x28FFFFFF)
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(0.8.dp, Brush.verticalGradient(listOf(rim, Color(0x10FFFFFF))), RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = src,
                indication = ripple(bounded = true, color = Color(0x30FFFFFF)),
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        when {
            busy -> {
                CircularProgressIndicator(color = tint, strokeWidth = 1.8.dp, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
            }
            verified -> {
                AnimatedCheckStroke(color = RootGreen, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
            }
            icon != null -> {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
            }
        }
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (verified) RootGreen else tint, maxLines = 1)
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
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "hTile"
    )
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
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
            .clickable(
                interactionSource = src,
                indication = ripple(bounded = true, color = Color(0x30FFFFFF)),
                onClick = onClick
            )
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
    spinning: Boolean = false,
    showCheck: Boolean = false,
    onClick: () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "rSq"
    )
    val inf = rememberInfiniteTransition(label = "spinT")
    val spinAngle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "spinA"
    )
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (showCheck) RootGreen.copy(alpha = 0.22f) else Color(0x18FFFFFF))
            .border(0.8.dp, Brush.verticalGradient(listOf(Color(0x30FFFFFF), Color(0x10FFFFFF))), RoundedCornerShape(9.dp))
            .clickable(
                interactionSource = src,
                indication = ripple(bounded = true, color = Color(0x30FFFFFF)),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (showCheck) {
            AnimatedCheckStroke(color = RootGreen, modifier = Modifier.size(16.dp))
        } else {
            Icon(
                icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { rotationZ = if (spinning) spinAngle else 0f }
            )
        }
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
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f),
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
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "swThumb"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (checked) 1.05f else 0.96f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 480f),
        label = "swScale"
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
                .graphicsLayer { scaleX = thumbScale; scaleY = thumbScale }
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
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        reveal.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
    }
    val animValues = List(16) { idx ->
        val startIdx = (16 - values.size).coerceAtLeast(0)
        val raw = if (idx >= startIdx && (idx - startIdx) < values.size) values[idx - startIdx].coerceIn(0.08f, 1f) else 0.1f
        val animated by animateFloatAsState(
            targetValue = raw,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
            label = "b$idx"
        )
        animated to (idx >= startIdx)
    }
    Canvas(modifier = modifier) {
        val count = 16
        val gap = 3.dp.toPx()
        val bw = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
        val visibleLimit = (reveal.value * count).coerceIn(0f, count.toFloat())
        for (i in 0 until count) {
            if (i > visibleLimit) continue
            val (hNorm, active) = animValues[i]
            val bh = size.height * hNorm
            val x = i * (bw + gap)
            val y = size.height - bh
            drawRoundRect(
                color = if (active) barColor.copy(alpha = 0.35f + hNorm * 0.65f) else Color(0x16FFFFFF),
                topLeft = Offset(x, y),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(bw / 2f, bw / 2f)
            )
        }
    }
}

@Composable
private fun PulseStatusDot(color: Color, active: Boolean) {
    val inf = rememberInfiniteTransition(label = "pDot")
    val ring by inf.animateFloat(
        initialValue = 1f,
        targetValue = 2.4f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing)),
        label = "pRing"
    )
    val ringAlpha by inf.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing)),
        label = "pAlpha"
    )
    Box(modifier = Modifier.size(14.dp), contentAlignment = Alignment.Center) {
        if (active) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { scaleX = ring; scaleY = ring; alpha = ringAlpha }
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
private fun GlassOverlayHost(
    visible: Boolean,
    asBottomSheet: Boolean = false,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val scrimAlpha by animateFloatAsState(
        targetValue = if (visible) 0.65f else 0f,
        animationSpec = tween(220),
        label = "scrim"
    )
    var dragOffset by remember(visible) { mutableFloatStateOf(0f) }
    val snapDrag by animateFloatAsState(
        targetValue = dragOffset,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "sheetSnap"
    )
    val dragState = rememberDraggableState { delta ->
        val next = dragOffset + delta
        dragOffset = next.coerceAtLeast(0f)
    }
    if (visible || scrimAlpha > 0.01f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = if (asBottomSheet) {
                    slideInVertically(spring(dampingRatio = 0.76f, stiffness = 360f)) { it / 2 } + fadeIn(tween(180))
                } else {
                    scaleIn(spring(dampingRatio = 0.78f, stiffness = 420f), initialScale = 0.90f) + fadeIn(tween(180))
                },
                exit = if (asBottomSheet) {
                    slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(160))
                } else {
                    scaleOut(tween(160), targetScale = 0.90f) + fadeOut(tween(150))
                },
                modifier = Modifier
                    .align(if (asBottomSheet) Alignment.BottomCenter else Alignment.Center)
                    .padding(horizontal = if (asBottomSheet) 10.dp else 22.dp, vertical = if (asBottomSheet) 14.dp else 24.dp)
            ) {
                val corner by animateDpAsState(
                    targetValue = if (asBottomSheet && dragOffset > 12f) 28.dp else 22.dp,
                    animationSpec = tween(150),
                    label = "sheetCorner"
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (asBottomSheet) Modifier.navigationBarsPadding() else Modifier.widthIn(max = 420.dp))
                        .graphicsLayer {
                            if (asBottomSheet) translationY = snapDrag
                        }
                        .then(
                            if (asBottomSheet) {
                                Modifier.draggable(
                                    state = dragState,
                                    orientation = Orientation.Vertical,
                                    onDragStopped = { vel ->
                                        if (dragOffset > 180f || vel > 900f) onDismiss()
                                        else dragOffset = 0f
                                    }
                                )
                            } else Modifier
                        )
                        .clip(RoundedCornerShape(corner))
                        .background(Color(0xF6121318))
                        .border(0.8.dp, Brush.verticalGradient(listOf(RimTop, RimBottom)), RoundedCornerShape(corner))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (asBottomSheet) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color(0x45FFFFFF))
                        )
                    }
                    content()
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun JiduApp(activity: ComponentActivity, prefs: SharedPreferences, sfFont: FontFamily) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 5 })
    val tabHistory = remember { mutableStateListOf<Int>() }
    var lastRecordedTab by remember { mutableIntStateOf(0) }

    val homeScroll = rememberLazyListState()
    val netScroll = rememberLazyListState()
    val fmScroll = rememberLazyListState()
    val ctrlScroll = rememberLazyListState()

    var targetHost by remember { mutableStateOf(prefs.getString("jailbroken_host", "192.168.31.1") ?: "192.168.31.1") }
    var urlInput by remember { mutableStateOf(prefs.getString("last_url", "https://192.168.31.1") ?: "https://192.168.31.1") }
    var passInput by remember { mutableStateOf("Jiocentrum") }
    var isJailbroken by remember { mutableStateOf(prefs.getBoolean("is_jailbroken", false)) }
    var isVerified by remember { mutableStateOf(false) }
    var verifying by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf(if (isJailbroken) "Verifying SSH…" else "Ready") }
    var modelText by remember { mutableStateOf("JIDU 6j01 / 6j11") }
    var bootSsh by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var jailbreakShake by remember { mutableIntStateOf(0) }

    val logs = remember { mutableStateListOf("[boot] ready") }
    val logScrollState = rememberScrollState()
    var logExpanded by remember { mutableStateOf(false) }
    val termScrollState = rememberScrollState()
    val hazeState = rememberHazeState()

    val barBlurStyle = remember {
        HazeMaterials.thin(containerColor = Color(0xFF101216)).then {
            blurRadius(12.dp)
            backgroundColor(Color(0xFF0A0B0E))
        }
    }

    var cpuText by remember { mutableStateOf("—") }
    var cpuRaw by remember { mutableFloatStateOf(0f) }
    var ramText by remember { mutableStateOf("—") }
    var ramPct by remember { mutableIntStateOf(0) }
    var dlText by remember { mutableStateOf("—") }
    var dlRawKb by remember { mutableFloatStateOf(0f) }
    var ulText by remember { mutableStateOf("—") }
    var ulRawKb by remember { mutableFloatStateOf(0f) }
    var uptimeText by remember { mutableStateOf("—") }
    var loadText by remember { mutableStateOf("—") }
    var diskText by remember { mutableStateOf("—") }
    var diskPct by remember { mutableIntStateOf(0) }
    var telemetryPulse by remember { mutableIntStateOf(0) }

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
    var sshShake by remember { mutableIntStateOf(0) }

    var termOut by remember { mutableStateOf("SSH session ready.\n") }
    var termRevealedLen by remember { mutableIntStateOf(termOut.length) }
    var termCmd by remember { mutableStateOf("") }
    var termCmdRunning by remember { mutableStateOf(false) }
    var termExpanded by remember { mutableStateOf(false) }
    var termCmdShake by remember { mutableIntStateOf(0) }
    var copyAck by remember { mutableStateOf(false) }
    var termCopyAck by remember { mutableStateOf(false) }

    var netSection by remember { mutableIntStateOf(0) }
    val devices = remember { mutableStateListOf<DeviceInfo>() }
    var loadingDevices by remember { mutableStateOf(false) }
    var loadingFw by remember { mutableStateOf(false) }
    var loadingFiles by remember { mutableStateOf(false) }
    var netOut by remember { mutableStateOf("Diagnostic output appears here.") }
    var netHost by remember { mutableStateOf("1.1.1.1") }
    val fwRules = remember { mutableStateListOf<String>() }
    val redirRules = remember { mutableStateListOf<String>() }
    var showBlockDialog by remember { mutableStateOf(false) }
    var showFwdDialog by remember { mutableStateOf(false) }
    var showRedirDialog by remember { mutableStateOf(false) }
    var showHttpsTooltip by remember { mutableStateOf(false) }
    var speedTarget by remember { mutableStateOf<DeviceInfo?>(null) }

    var fmPath by remember { mutableStateOf("/") }
    val fmDirs = remember { mutableStateListOf<String>() }
    val fmFiles = remember { mutableStateListOf<String>() }
    var editingFile by remember { mutableStateOf<Pair<String, String>?>(null) }

    var svcOut by remember { mutableStateOf("Service output appears here.") }
    var ledColor by remember { mutableIntStateOf(AColor.BLACK) }
    var showRootPwDialog by remember { mutableStateOf(false) }
    var updateApk by remember { mutableStateOf<File?>(null) }

    var toastMsg by remember { mutableStateOf<ToastMsg?>(null) }
    var reselectBounceTab by remember { mutableIntStateOf(-1) }
    val reselectAnim = remember { Animatable(1f) }
    var backProgress by remember { mutableFloatStateOf(0f) }

    val dockOffset = remember { Animatable(90f) }
    LaunchedEffect(Unit) {
        dockOffset.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 360f))
    }

    LaunchedEffect(reselectBounceTab) {
        if (reselectBounceTab >= 0) {
            reselectAnim.snapTo(1f)
            reselectAnim.animateTo(1.24f, spring(dampingRatio = 0.55f, stiffness = 620f))
            reselectAnim.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 480f))
            reselectBounceTab = -1
        }
    }

    LaunchedEffect(termOut.length) {
        while (termRevealedLen < termOut.length) {
            val step = ((termOut.length - termRevealedLen) / 3).coerceIn(18, 120)
            termRevealedLen = (termRevealedLen + step).coerceAtMost(termOut.length)
            delay(16)
        }
        if (termRevealedLen > termOut.length) termRevealedLen = termOut.length
        termScrollState.animateScrollTo(termScrollState.maxValue)
    }

    LaunchedEffect(copyAck) {
        if (copyAck) {
            delay(1600)
            copyAck = false
        }
    }

    LaunchedEffect(termCopyAck) {
        if (termCopyAck) {
            delay(1600)
            termCopyAck = false
        }
    }

    LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            delay(2400)
            toastMsg = null
        }
    }

    fun showToast(text: String, color: Color = RootGreen, ok: Boolean = true) {
        activity.runOnUiThread {
            toastMsg = ToastMsg(text, color, ok)
        }
    }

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
        verifying = true
        statusText = "Verifying $h…"
        Thread {
            if (!Rig.portOpen(h, 22)) {
                activity.runOnUiThread {
                    verifying = false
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
                    verifying = false
                    if (uid == "0") {
                        isJailbroken = true
                        isVerified = true
                        modelText = mdl
                        statusText = "Verified • SSH Online"
                        prefs.edit().putBoolean("is_jailbroken", true).putString("jailbroken_host", h).apply()
                        log("[chk] verified uid=0 • $mdl")
                        showToast("SSH verified • $mdl", RootGreen)
                        checkBoot()
                    } else {
                        isVerified = false
                        statusText = "Unverified"
                    }
                }
            } catch (e: Exception) {
                activity.runOnUiThread {
                    verifying = false
                    statusText = "Auth Required"
                }
                log("[chk] ${e.message}")
                handleSshError(e)
            }
        }.start()
    }

    fun loadDevices() {
        loadingDevices = true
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
                    loadingDevices = false
                }
            } catch (e: Exception) {
                activity.runOnUiThread { loadingDevices = false }
                handleSshError(e)
            }
        }.start()
    }

    fun loadFw() {
        loadingFw = true
        Thread {
            try {
                val out = Lamp.ssh(targetHost, "iptables -S FORWARD 2>/dev/null | grep -E 'DROP|REJECT' || true")
                val list = out.lines().map { it.trim() }.filter { it.isNotEmpty() }
                activity.runOnUiThread { fwRules.clear(); fwRules.addAll(list); loadingFw = false }
            } catch (e: Exception) {
                activity.runOnUiThread { loadingFw = false }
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
        loadingFiles = true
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
                    loadingFiles = false
                }
            } catch (e: Exception) {
                activity.runOnUiThread { loadingFiles = false }
                handleSshError(e)
            }
        }.start()
    }

    fun checkUpdates() {
        log("[upd] checking…")
        showToast("Checking releases…", FiberBlue, ok = false)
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
                    showToast("Up to date ($tag)", RootGreen)
                    return@Thread
                }
                log("[upd] downloading $tag…")
                showToast("Downloading $tag…", FiberBlue, ok = false)
                val dl = URL(url).openConnection() as HttpURLConnection
                val apk = File(activity.cacheDir, "airfiber-jbr3ak-update.apk")
                dl.inputStream.use { input -> FileOutputStream(apk).use { output -> input.copyTo(output) } }
                dl.disconnect()
                prefs.edit().putString("last_release_tag", tag).apply()
                activity.runOnUiThread { updateApk = apk }
            } catch (e: Exception) {
                log("[upd] ${e.message}")
                showToast("Update check failed", SystemRed, ok = false)
            }
        }.start()
    }

    LaunchedEffect(pagerState.currentPage) {
        val cur = pagerState.currentPage
        if (cur != lastRecordedTab) {
            if (tabHistory.lastOrNull() != lastRecordedTab) tabHistory.add(lastRecordedTab)
            if (tabHistory.size > 12) tabHistory.removeAt(0)
            lastRecordedTab = cur
        }
        delay(140)
        if (cur == 2) {
            if (devices.isEmpty() && !loadingDevices) loadDevices()
            if (fwRules.isEmpty() && !loadingFw) loadFw()
            if (redirRules.isEmpty()) loadRedir()
        }
        if (cur == 3 && fmDirs.isEmpty() && fmFiles.isEmpty() && !loadingFiles) {
            loadDir(fmPath)
        }
    }

    PredictiveBackHandler(enabled = pagerState.currentPage != 0 || tabHistory.isNotEmpty()) { flow: Flow<BackEventCompat> ->
        try {
            flow.collect { ev -> backProgress = ev.progress }
            backProgress = 0f
            val prev = if (tabHistory.isNotEmpty()) tabHistory.removeAt(tabHistory.lastIndex) else 0
            lastRecordedTab = prev
            pagerState.animateScrollToPage(prev, animationSpec = spring(dampingRatio = 0.84f, stiffness = 460f))
        } catch (e: CancellationException) {
            backProgress = 0f
            throw e
        }
    }

    LaunchedEffect(Unit) {
        if (isJailbroken) verify()
    }
    LaunchedEffect(logs.size) {
        logScrollState.animateScrollTo(logScrollState.maxValue)
    }

    LaunchedEffect(pagerState.currentPage, isVerified) {
        while (pagerState.currentPage == 0 && isVerified) {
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
                                            cpuRaw = pct
                                            cpuText = String.format(Locale.ROOT, "%.1f%%", pct)
                                            pushSample(cpuHist, pct / 100f)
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
                                        dlRawKb = rxSpeed
                                        ulRawKb = txSpeed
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
                        telemetryPulse += 1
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

    val animCpu by animateFloatAsState(cpuRaw, tween(450), label = "nCpu")
    val animRamPct by animateFloatAsState(ramPct.toFloat(), tween(450), label = "nRam")
    val animDlKb by animateFloatAsState(dlRawKb, tween(450), label = "nDl")
    val animUlKb by animateFloatAsState(ulRawKb, tween(450), label = "nUl")

    val sectionNames = listOf("Overview", "Terminal", "Network", "Files", "Controls")
    val dockIcons = listOf(
        Icons.Rounded.Bolt,
        Icons.Rounded.Terminal,
        Icons.Rounded.Wifi,
        Icons.Rounded.Folder,
        Icons.Rounded.Tune
    )

    val parallaxY by remember {
        derivedStateOf {
            val activeState = when (pagerState.currentPage) {
                0 -> homeScroll
                2 -> netScroll
                3 -> fmScroll
                4 -> ctrlScroll
                else -> homeScroll
            }
            if (activeState.firstVisibleItemIndex == 0) {
                -(activeState.firstVisibleItemScrollOffset * 0.08f).coerceAtMost(18f)
            } else -18f
        }
    }

    val pagerFrac by remember {
        derivedStateOf {
            (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 4f)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(BgCarbon)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BgCarbon)
                .hazeSource(hazeState)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = -(pagerFrac - 2f) * 28.dp.toPx()
                        translationY = parallaxY
                    }
            ) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x3D13284A), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.05f),
                        radius = size.width * 1.1f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x1E0A84FF), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.86f),
                        radius = size.width * 0.95f
                    )
                )
            }

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 4,
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapAnimationSpec = spring(dampingRatio = 0.84f, stiffness = 460f)
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (backProgress > 0f) {
                            val s = 1f - backProgress * 0.07f
                            scaleX = s
                            scaleY = s
                            translationX = backProgress * 42.dp.toPx()
                        }
                    }
            ) { page ->
                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                val absOff = abs(pageOffset).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val s = 1f - absOff * 0.03f
                            scaleX = s
                            scaleY = s
                            alpha = 1f - absOff * 0.18f
                        }
                ) {
                    when (page) {
                        0 -> LazyColumn(
                            state = homeScroll,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = contentTop, bottom = contentBottom),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                StaggeredSection(
                                    index = 0,
                                    title = "Router & Root SSH",
                                    trailing = {
                                        BeveledPillButton(
                                            label = if (verifying) "Checking" else if (isVerified) "Verified" else "Verify",
                                            icon = Icons.Rounded.Security,
                                            tint = FiberBlue,
                                            accentFill = true,
                                            busy = verifying,
                                            verified = isVerified && !verifying,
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
                                                    PulseStatusDot(
                                                        color = if (isVerified) RootGreen else if (verifying || isJailbroken) WarmAmber else SystemRed,
                                                        active = isVerified || verifying
                                                    )
                                                    Spacer(Modifier.width(5.dp))
                                                    AnimatedContent(
                                                        targetState = statusText,
                                                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                                                        label = "statusAnim"
                                                    ) { st ->
                                                        Text(
                                                            text = st,
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = InkPrimary
                                                        )
                                                    }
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
                                                        activity.runOnUiThread {
                                                            bootSsh = res.endsWith("ON")
                                                            showToast(if (bootSsh) "Boot SSH enabled" else "Boot SSH disabled", FiberBlue)
                                                        }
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
                                StaggeredSection(
                                    index = 1,
                                    title = "Live Telemetry",
                                    trailing = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            PulseStatusDot(if (isVerified) RootGreen else InkDim, isVerified && telemetryPulse > 0)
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
                                    if (verifying && telemetryPulse == 0) {
                                        ShimmerBar(height = 18, widthFraction = 0.6f)
                                        ShimmerBar(height = 48, widthFraction = 1f)
                                    } else {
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
                                                Text(
                                                    text = if (telemetryPulse > 0) String.format(Locale.ROOT, "%.1f%%", animCpu) else cpuText,
                                                    fontSize = 19.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = InkPrimary
                                                )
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
                                                Text(
                                                    text = if (telemetryPulse > 0) "${ramText.substringBefore(" (")} (${animRamPct.roundToInt()}%)" else ramText,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = InkPrimary,
                                                    maxLines = 1
                                                )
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
                                                Text(
                                                    text = if (telemetryPulse > 0) fmtBytes((animDlKb * 1024f).toLong()) + "/s" else dlText,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = InkPrimary
                                                )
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
                                                Text(
                                                    text = if (telemetryPulse > 0) fmtBytes((animUlKb * 1024f).toLong()) + "/s" else ulText,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = InkPrimary
                                                )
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
                                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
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
                            }

                            item {
                                StaggeredSection(
                                    index = 2,
                                    title = "Jailbreak Unlock",
                                    trailing = {
                                        Icon(
                                            Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = InkMuted,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .graphicsLayer { rotationZ = if (logExpanded) 180f else 0f }
                                                .clickable { logExpanded = !logExpanded }
                                        )
                                    }
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        StudioField(
                                            label = "Router URL",
                                            value = urlInput,
                                            onValueChange = { urlInput = it },
                                            placeholder = "https://192.168.31.1",
                                            shakeTrigger = jailbreakShake,
                                            modifier = Modifier.weight(1.15f)
                                        )
                                        StudioField(
                                            label = "Admin Pass",
                                            value = passInput,
                                            onValueChange = { passInput = it },
                                            isPassword = true,
                                            shakeTrigger = jailbreakShake,
                                            modifier = Modifier.weight(0.85f)
                                        )
                                    }
                                    TactileSolidButton(
                                        label = if (busy) "Running Exploit…" else "Start Jailbreak",
                                        icon = Icons.Rounded.Bolt,
                                        color = SystemRed,
                                        busy = busy,
                                        onClick = {
                                            if (urlInput.isBlank() || passInput.isBlank()) {
                                                jailbreakShake += 1
                                                return@TactileSolidButton
                                            }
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
                                                    showToast("Exploit failed", SystemRed, ok = false)
                                                } finally {
                                                    activity.runOnUiThread { busy = false }
                                                }
                                            }.start()
                                        }
                                    )
                                    val consoleH by animateDpAsState(
                                        targetValue = if (logExpanded) 240.dp else 140.dp,
                                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 400f),
                                        label = "logH"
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
                                                .clickable { logExpanded = !logExpanded }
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
                                                .height(consoleH)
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
                                    AnimatedVisibility(
                                        visible = isJailbroken || isVerified,
                                        enter = expandVertically(spring(dampingRatio = 0.8f, stiffness = 420f)) + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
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
                                                showCheck = copyAck,
                                                onClick = {
                                                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("ssh", "ssh root@$targetHost"))
                                                    copyAck = true
                                                    showToast("SSH command copied", RootGreen)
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
                                .padding(
                                    start = if (termExpanded) 8.dp else 14.dp,
                                    end = if (termExpanded) 8.dp else 14.dp,
                                    top = contentTop,
                                    bottom = contentBottom
                                ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AnimatedVisibility(
                                visible = !termExpanded,
                                enter = expandVertically() + slideInHorizontally { -it / 6 } + fadeIn(),
                                exit = shrinkVertically() + slideOutHorizontally { -it / 6 } + fadeOut()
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
                                                termCmdRunning = true
                                                termOut += "\n$ $c\n"
                                                Thread {
                                                    try {
                                                        val res = Lamp.ssh(targetHost, c)
                                                        activity.runOnUiThread {
                                                            termCmdRunning = false
                                                            termOut += res.ifEmpty { "(ok)\n" }
                                                        }
                                                    } catch (e: Exception) {
                                                        activity.runOnUiThread {
                                                            termCmdRunning = false
                                                            termOut += "[err] ${e.message}\n"
                                                        }
                                                        handleSshError(e)
                                                    }
                                                }.start()
                                            }
                                        )
                                    }
                                }
                            }

                            val termCorner by animateDpAsState(
                                targetValue = if (termExpanded) 22.dp else 16.dp,
                                animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
                                label = "termC"
                            )
                            val showScrollBottom by remember {
                                derivedStateOf {
                                    termScrollState.maxValue > 40 && termScrollState.value < termScrollState.maxValue - 28
                                }
                            }
                            val cursorInf = rememberInfiniteTransition(label = "curInf")
                            val cursorAlpha by cursorInf.animateFloat(
                                initialValue = 1f,
                                targetValue = 0.1f,
                                animationSpec = infiniteRepeatable(tween(530), RepeatMode.Reverse),
                                label = "curA"
                            )

                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(termCorner))
                                        .background(ConsoleBg)
                                        .border(0.8.dp, CardHairline, RoundedCornerShape(termCorner))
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
                                            PulseStatusDot(
                                                color = if (termCmdRunning) FiberBlue else if (isVerified) RootGreen else WarmAmber,
                                                active = isVerified || termCmdRunning
                                            )
                                            Spacer(Modifier.width(7.dp))
                                            Text(
                                                text = if (termCmdRunning) "executing…" else "root@$targetHost",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp,
                                                color = InkMuted
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            RecessedSquareIcon(
                                                icon = if (termExpanded) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                                                tint = InkMuted,
                                                onClick = { termExpanded = !termExpanded }
                                            )
                                            RecessedSquareIcon(
                                                icon = Icons.Rounded.ContentCopy,
                                                tint = InkMuted,
                                                showCheck = termCopyAck,
                                                onClick = {
                                                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("term", termOut))
                                                    termCopyAck = true
                                                    showToast("Terminal buffer copied", RootGreen)
                                                }
                                            )
                                            RecessedSquareIcon(
                                                icon = Icons.Rounded.ClearAll,
                                                tint = InkMuted,
                                                onClick = {
                                                    termOut = "SSH session ready.\n"
                                                    termRevealedLen = termOut.length
                                                }
                                            )
                                        }
                                    }
                                    AnimatedVisibility(visible = termCmdRunning) {
                                        ShimmerBar(height = 2, widthFraction = 1f)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .padding(12.dp)
                                            .verticalScroll(termScrollState)
                                            .horizontalScroll(rememberScrollState())
                                    ) {
                                        Column {
                                            Text(
                                                text = termOut.substring(0, termRevealedLen.coerceAtMost(termOut.length)),
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 12.sp,
                                                color = Color(0xFFA7F3D0),
                                                lineHeight = 17.sp
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .size(width = 7.dp, height = 14.dp)
                                                    .graphicsLayer { alpha = cursorAlpha }
                                                    .background(RootGreen)
                                            )
                                        }
                                    }
                                }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showScrollBottom,
                                    enter = scaleIn(spring(dampingRatio = 0.72f, stiffness = 460f)) + fadeIn(),
                                    exit = scaleOut() + fadeOut(),
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                                ) {
                                    RecessedSquareIcon(
                                        icon = Icons.Rounded.KeyboardArrowDown,
                                        tint = FiberBlue,
                                        onClick = {
                                            scope.launch { termScrollState.animateScrollTo(termScrollState.maxValue) }
                                        }
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StudioField(
                                    label = "",
                                    value = termCmd,
                                    onValueChange = { termCmd = it },
                                    placeholder = "Enter SSH command…",
                                    shakeTrigger = termCmdShake,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.weight(1f)
                                )
                                TactileSolidButton(
                                    label = "Run",
                                    icon = Icons.Rounded.PlayArrow,
                                    color = FiberBlue,
                                    busy = termCmdRunning,
                                    onClick = {
                                        val c = termCmd.trim()
                                        if (c.isEmpty()) {
                                            termCmdShake += 1
                                            return@TactileSolidButton
                                        }
                                        termCmd = ""
                                        termCmdRunning = true
                                        termOut += "\n$ $c\n"
                                        Thread {
                                            try {
                                                val res = Lamp.ssh(targetHost, c)
                                                activity.runOnUiThread {
                                                    termCmdRunning = false
                                                    termOut += res.ifEmpty { "(ok)\n" }
                                                }
                                            } catch (e: Exception) {
                                                activity.runOnUiThread {
                                                    termCmdRunning = false
                                                    termOut += "[err] ${e.message}\n"
                                                }
                                                handleSshError(e)
                                            }
                                        }.start()
                                    },
                                    modifier = Modifier.width(102.dp)
                                )
                            }
                        }

                        2 -> LazyColumn(
                            state = netScroll,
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
                                    StaggeredSection(
                                        index = 0,
                                        title = "Connected Devices",
                                        trailing = {
                                            RecessedSquareIcon(
                                                icon = Icons.Rounded.Refresh,
                                                tint = FiberBlue,
                                                spinning = loadingDevices,
                                                onClick = { loadDevices() }
                                            )
                                        }
                                    ) {
                                        if (loadingDevices && devices.isEmpty()) {
                                            ShimmerBar(height = 54)
                                            ShimmerBar(height = 54)
                                        } else if (devices.isEmpty()) {
                                            Text("Tap refresh to scan active DHCP clients.", fontSize = 12.sp, color = InkMuted)
                                        } else {
                                            devices.forEach { d ->
                                                val devSrc = remember { MutableInteractionSource() }
                                                val devPressed by devSrc.collectIsPressedAsState()
                                                val devScale by animateFloatAsState(
                                                    targetValue = if (devPressed) 0.96f else 1f,
                                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                                                    label = "devScale"
                                                )
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .graphicsLayer { scaleX = devScale; scaleY = devScale }
                                                        .clip(RoundedCornerShape(13.dp))
                                                        .background(SubRowFill)
                                                        .border(0.8.dp, CardHairline, RoundedCornerShape(13.dp))
                                                        .combinedClickable(
                                                            interactionSource = devSrc,
                                                            indication = ripple(bounded = true, color = Color(0x28FFFFFF)),
                                                            onClick = {},
                                                            onLongClick = { speedTarget = d }
                                                        )
                                                        .padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                                        Column {
                                                            Text(d.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = InkPrimary)
                                                            Text("${d.ip} • ${d.mac}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = InkMuted)
                                                        }
                                                        AnimatedContent(
                                                            targetState = d.blocked,
                                                            transitionSpec = { scaleIn(initialScale = 0.85f) + fadeIn() togetherWith scaleOut(targetScale = 0.85f) + fadeOut() },
                                                            label = "badgeM"
                                                        ) { blocked ->
                                                            Box(
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .background((if (blocked) SystemRed else RootGreen).copy(alpha = 0.16f))
                                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                                            ) {
                                                                Text(
                                                                    text = if (blocked) "BLOCKED" else "ONLINE",
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = if (blocked) SystemRed else RootGreen
                                                                )
                                                            }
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
                                    StaggeredSection(
                                        index = 0,
                                        title = "Firewall & Traffic Redirect",
                                        trailing = {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                RecessedSquareIcon(
                                                    icon = Icons.Rounded.Info,
                                                    tint = WarmAmber,
                                                    onClick = { showHttpsTooltip = !showHttpsTooltip }
                                                )
                                                RecessedSquareIcon(
                                                    icon = Icons.Rounded.Refresh,
                                                    tint = FiberBlue,
                                                    spinning = loadingFw,
                                                    onClick = { loadFw(); loadRedir() }
                                                )
                                            }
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
                                        AnimatedVisibility(
                                            visible = showHttpsTooltip,
                                            enter = expandVertically() + fadeIn(tween(260, delayMillis = 80)),
                                            exit = shrinkVertically() + fadeOut()
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(WarmAmber.copy(alpha = 0.14f))
                                                    .border(0.8.dp, WarmAmber.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                                    .padding(10.dp)
                                            ) {
                                                Text(
                                                    text = "HTTPS (443) redirects trigger a browser TLS warning unless the destination serves a trusted certificate.",
                                                    fontSize = 11.sp,
                                                    color = WarmAmber
                                                )
                                            }
                                        }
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
                                    StaggeredSection(index = 0, title = "Network Diagnostics") {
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
                                                .animateContentSize()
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
                                RecessedSquareIcon(
                                    icon = Icons.Rounded.Refresh,
                                    tint = FiberBlue,
                                    spinning = loadingFiles,
                                    onClick = { loadDir(fmPath) }
                                )
                            }
                            if (loadingFiles && fmDirs.isEmpty() && fmFiles.isEmpty()) {
                                ShimmerBar(height = 42)
                                ShimmerBar(height = 42)
                                ShimmerBar(height = 42)
                            } else {
                                LazyColumn(state = fmScroll, modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(fmDirs.size) { i ->
                                        val name = fmDirs[i]
                                        val rowSrc = remember { MutableInteractionSource() }
                                        val rowPress by rowSrc.collectIsPressedAsState()
                                        val rowScale by animateFloatAsState(
                                            targetValue = if (rowPress) 0.96f else 1f,
                                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
                                            label = "dirS"
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer { scaleX = rowScale; scaleY = rowScale }
                                                .clip(RoundedCornerShape(13.dp))
                                                .background(CardSurface)
                                                .border(0.8.dp, CardHairline, RoundedCornerShape(13.dp))
                                                .clickable(
                                                    interactionSource = rowSrc,
                                                    indication = ripple(bounded = true, color = Color(0x28FFFFFF))
                                                ) { loadDir(if (fmPath == "/") "/$name" else "$fmPath/$name") }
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
                                        val rowSrc = remember { MutableInteractionSource() }
                                        val rowPress by rowSrc.collectIsPressedAsState()
                                        val rowScale by animateFloatAsState(
                                            targetValue = if (rowPress) 0.96f else 1f,
                                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
                                            label = "fileS"
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer { scaleX = rowScale; scaleY = rowScale }
                                                .clip(RoundedCornerShape(13.dp))
                                                .background(CardSurface)
                                                .border(0.8.dp, CardHairline, RoundedCornerShape(13.dp))
                                                .clickable(
                                                    interactionSource = rowSrc,
                                                    indication = ripple(bounded = true, color = Color(0x28FFFFFF))
                                                ) {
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
                        }

                        else -> LazyColumn(
                            state = ctrlScroll,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = contentTop, bottom = contentBottom),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                StaggeredSection(
                                    index = 0,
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
                                StaggeredSection(index = 1, title = "Services & Security") {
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
                                                                    activity.runOnUiThread {
                                                                        svcOut = res.ifEmpty { "(done)" }
                                                                        showToast("$lbl completed", RootGreen)
                                                                    }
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
                                                showToast("Saved password cleared", FiberBlue)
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
                                            .animateContentSize()
                                            .padding(10.dp)
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        Text(svcOut, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = InkMuted)
                                    }
                                }
                            }

                            item {
                                StaggeredSection(index = 2, title = "Application") {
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
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(topInset + 72.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xEC08090B),
                        0.55f to Color(0xA608090B),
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
                .padding(horizontal = 16.dp)
                .graphicsLayer { translationY = parallaxY * 0.25f },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = sectionNames[pagerState.currentPage],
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
                    PulseStatusDot(
                        color = if (isVerified) RootGreen else if (verifying || isJailbroken) WarmAmber else SystemRed,
                        active = isVerified || verifying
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

        AnimatedVisibility(
            visible = toastMsg != null,
            enter = slideInVertically(spring(dampingRatio = 0.72f, stiffness = 420f)) { -it } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(160)) { -it } + fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 10.dp)
        ) {
            toastMsg?.let { msg ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xF212141A))
                        .border(0.8.dp, Brush.verticalGradient(listOf(RimTop, RimBottom)), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (msg.isSuccess) {
                        AnimatedCheckStroke(color = msg.color, modifier = Modifier.size(15.dp))
                    } else {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(msg.color))
                    }
                    Text(msg.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 12.dp)
                .graphicsLayer { translationY = with(density) { dockOffset.value.dp.toPx() } },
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
                val slotPx = with(density) { slotWidth.toPx() }
                Box(
                    modifier = Modifier
                        .graphicsLayer { translationX = slotPx * pagerFrac }
                        .width(slotWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0x28FFFFFF))
                        .border(0.8.dp, Brush.verticalGradient(listOf(RimTop, RimBottom)), RoundedCornerShape(24.dp))
                )
                Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    dockIcons.forEachIndexed { idx, ico ->
                        val selected = pagerState.currentPage == idx
                        val icoScale by animateFloatAsState(
                            targetValue = if (selected) 1.12f else 0.94f,
                            animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f),
                            label = "dockIco"
                        )
                        val icoTint by animateColorAsState(
                            targetValue = if (selected) FiberBlue else InkMuted,
                            animationSpec = tween(180),
                            label = "dockTint"
                        )
                        val pulseFactor = if (reselectBounceTab == idx) reselectAnim.value else 1f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(24.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (pagerState.currentPage == idx) {
                                        reselectBounceTab = idx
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
                                            pagerState.animateScrollToPage(
                                                idx,
                                                animationSpec = spring(dampingRatio = 0.84f, stiffness = 460f)
                                            )
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = ico,
                                contentDescription = null,
                                tint = icoTint,
                                modifier = Modifier
                                    .size(23.dp)
                                    .graphicsLayer {
                                        val s = icoScale * pulseFactor
                                        scaleX = s
                                        scaleY = s
                                        translationY = if (selected) -1.dp.toPx() else 0f
                                    }
                            )
                        }
                    }
                }
            }
        }
    }

    GlassOverlayHost(
        visible = sshPassPrompt,
        asBottomSheet = false,
        onDismiss = { sshPassPrompt = false }
    ) {
        Text("SSH Password Required", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
        StudioField(label = "Root password", value = sshPassDraft, onValueChange = { sshPassDraft = it }, isPassword = true, shakeTrigger = sshShake)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            BeveledPillButton(label = "Cancel", tint = InkMuted, onClick = { sshPassPrompt = false })
            Spacer(Modifier.width(8.dp))
            BeveledPillButton(
                label = "Connect",
                tint = FiberBlue,
                accentFill = true,
                onClick = {
                    if (sshPassDraft.isEmpty()) { sshShake += 1; return@BeveledPillButton }
                    Lamp.sshPassword = sshPassDraft
                    prefs.edit().putString("ssh_password", sshPassDraft).apply()
                    sshPassPrompt = false
                    verify()
                }
            )
        }
    }

    GlassOverlayHost(
        visible = speedTarget != null,
        asBottomSheet = true,
        onDismiss = { speedTarget = null }
    ) {
        speedTarget?.let { dev ->
            val rates = listOf("Unlimited" to "0", "1 Mbps" to "125kb/s", "5 Mbps" to "625kb/s", "10 Mbps" to "1250kb/s", "25 Mbps" to "3125kb/s")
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
                        Thread {
                            try {
                                val res = Lamp.ssh(targetHost, clean + apply)
                                activity.runOnUiThread {
                                    netOut = res.ifEmpty { "Applied $lbl" }
                                    showToast("${dev.name} limit: $lbl", RootGreen)
                                }
                            } catch (_: Exception) {}
                        }.start()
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

    GlassOverlayHost(
        visible = showBlockDialog,
        asBottomSheet = true,
        onDismiss = { showBlockDialog = false }
    ) {
        var ip by remember { mutableStateOf("") }
        var port by remember { mutableStateOf("") }
        var blkShake by remember { mutableIntStateOf(0) }
        Text("Block IP / Port", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
        StudioField(label = "IP Address", value = ip, onValueChange = { ip = it }, placeholder = "192.168.31.50", shakeTrigger = blkShake)
        StudioField(label = "Port (optional)", value = port, onValueChange = { port = it }, placeholder = "443")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            BeveledPillButton(label = "Cancel", tint = InkMuted, onClick = { showBlockDialog = false })
            Spacer(Modifier.width(8.dp))
            BeveledPillButton(
                label = "Block",
                tint = SystemRed,
                accentFill = true,
                onClick = {
                    val sIp = ip.replace(Regex("[^0-9./]"), "")
                    val sPt = port.replace(Regex("[^0-9]"), "")
                    if (sIp.isEmpty()) { blkShake += 1; return@BeveledPillButton }
                    val cmd = if (sPt.isEmpty()) "iptables -I FORWARD 1 -d $sIp -j DROP 2>&1" else "iptables -I FORWARD 1 -d $sIp -p tcp --dport $sPt -j DROP 2>&1"
                    Thread {
                        try {
                            Lamp.ssh(targetHost, cmd)
                            loadFw()
                            showToast("Blocked $sIp", SystemRed)
                        } catch (_: Exception) {}
                    }.start()
                    showBlockDialog = false
                }
            )
        }
    }

    GlassOverlayHost(
        visible = showFwdDialog,
        asBottomSheet = true,
        onDismiss = { showFwdDialog = false }
    ) {
        var ep by remember { mutableStateOf("") }
        var ii by remember { mutableStateOf("") }
        var ip by remember { mutableStateOf("") }
        var fwdShake by remember { mutableIntStateOf(0) }
        Text("Add Port Forward (TCP)", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
        StudioField(label = "External port", value = ep, onValueChange = { ep = it }, placeholder = "8080", shakeTrigger = fwdShake)
        StudioField(label = "Internal IP", value = ii, onValueChange = { ii = it }, placeholder = "192.168.31.100", shakeTrigger = fwdShake)
        StudioField(label = "Internal port", value = ip, onValueChange = { ip = it }, placeholder = "80", shakeTrigger = fwdShake)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            BeveledPillButton(label = "Cancel", tint = InkMuted, onClick = { showFwdDialog = false })
            Spacer(Modifier.width(8.dp))
            BeveledPillButton(
                label = "Add",
                tint = FiberBlue,
                accentFill = true,
                onClick = {
                    if (ep.isBlank() || ii.isBlank() || ip.isBlank()) { fwdShake += 1; return@BeveledPillButton }
                    val cmd = "uci add firewall redirect >/dev/null && uci set firewall.@redirect[-1].src='wan' && uci set firewall.@redirect[-1].proto='tcp' && uci set firewall.@redirect[-1].src_dport='$ep' && uci set firewall.@redirect[-1].dest='lan' && uci set firewall.@redirect[-1].dest_ip='$ii' && uci set firewall.@redirect[-1].dest_port='$ip' && uci set firewall.@redirect[-1].target='DNAT' && uci commit firewall && /etc/init.d/firewall reload 2>&1"
                    Thread {
                        try {
                            val r = Lamp.ssh(targetHost, cmd)
                            activity.runOnUiThread { netOut = r.ifEmpty { "Added" } }
                            showToast("Forward $ep -> $ii:$ip added", RootGreen)
                        } catch (_: Exception) {}
                    }.start()
                    showFwdDialog = false
                }
            )
        }
    }

    GlassOverlayHost(
        visible = showRedirDialog,
        asBottomSheet = true,
        onDismiss = { showRedirDialog = false }
    ) {
        var src by remember { mutableStateOf("ALL") }
        var sp by remember { mutableStateOf("80") }
        var dst by remember { mutableStateOf("") }
        var redirShake by remember { mutableIntStateOf(0) }
        Text("Add Traffic Redirect", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
        StudioField(label = "ALL or device IP", value = src, onValueChange = { src = it }, placeholder = "ALL")
        StudioField(label = "Source port (80/53/443)", value = sp, onValueChange = { sp = it }, placeholder = "80")
        StudioField(label = "URL or IP:port", value = dst, onValueChange = { dst = it }, placeholder = "https://example.com", shakeTrigger = redirShake)
        Text("HTTPS (443) redirects show a TLS warning unless the destination serves a trusted cert.", fontSize = 11.sp, color = WarmAmber)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            BeveledPillButton(label = "Cancel", tint = InkMuted, onClick = { showRedirDialog = false })
            Spacer(Modifier.width(8.dp))
            BeveledPillButton(
                label = "Apply",
                tint = WarmAmber,
                accentFill = true,
                onClick = {
                    val raw = dst.trim()
                    if (raw.isEmpty()) { redirShake += 1; return@BeveledPillButton }
                    val match = if (src.trim().equals("ALL", true)) "-i br-lan" else "-s ${src.replace(Regex("[^0-9.]"), "")}"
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
                                activity.runOnUiThread {
                                    netOut = res.ifEmpty { "Redirect -> $ip:$p" }
                                    loadRedir()
                                    showToast("Redirect applied -> $ip:$p", RootGreen)
                                }
                            } else {
                                activity.runOnUiThread {
                                    netOut = "Could not resolve $h"
                                    showToast("Could not resolve $h", SystemRed, ok = false)
                                }
                            }
                        } catch (e: Exception) {
                            activity.runOnUiThread { netOut = "[err] ${e.message}" }
                        }
                    }.start()
                    showRedirDialog = false
                }
            )
        }
    }

    GlassOverlayHost(
        visible = editingFile != null,
        asBottomSheet = false,
        onDismiss = { editingFile = null }
    ) {
        editingFile?.let { (path, initial) ->
            var text by remember(path) { mutableStateOf(initial) }
            Text(path, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, color = InkPrimary)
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                BeveledPillButton(label = "Close", tint = InkMuted, onClick = { editingFile = null })
                Spacer(Modifier.width(8.dp))
                BeveledPillButton(
                    label = "Save",
                    tint = FiberBlue,
                    accentFill = true,
                    onClick = {
                        val b64 = Base64.encodeToString(text.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                        val safe = path.replace("'", "'\\''")
                        Thread {
                            try {
                                Lamp.ssh(targetHost, "echo '$b64' | base64 -d > '$safe' 2>&1")
                                showToast("Saved $path", RootGreen)
                            } catch (_: Exception) {}
                        }.start()
                        editingFile = null
                    }
                )
            }
        }
    }

    GlassOverlayHost(
        visible = showRootPwDialog,
        asBottomSheet = false,
        onDismiss = { showRootPwDialog = false }
    ) {
        var pw by remember { mutableStateOf("") }
        var pwShake by remember { mutableIntStateOf(0) }
        Text("Set Root Password", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
        StudioField(label = "New password", value = pw, onValueChange = { pw = it }, isPassword = true, shakeTrigger = pwShake)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            BeveledPillButton(label = "Cancel", tint = InkMuted, onClick = { showRootPwDialog = false })
            Spacer(Modifier.width(8.dp))
            BeveledPillButton(
                label = "Set",
                tint = FiberBlue,
                accentFill = true,
                onClick = {
                    if (pw.isEmpty()) { pwShake += 1; return@BeveledPillButton }
                    val safe = pw.replace("'", "'\\''")
                    Thread {
                        try {
                            val r = Lamp.ssh(targetHost, "printf '%s\\n%s\\n' '$safe' '$safe' | passwd root 2>&1")
                            activity.runOnUiThread {
                                svcOut = r.ifEmpty { "Password updated" }
                                showToast("Root password updated", RootGreen)
                            }
                        } catch (_: Exception) {}
                    }.start()
                    showRootPwDialog = false
                }
            )
        }
    }

    GlassOverlayHost(
        visible = updateApk != null,
        asBottomSheet = false,
        onDismiss = { updateApk = null }
    ) {
        updateApk?.let { apk ->
            Text("Install Update", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = InkPrimary)
            Text("A new version of airfiber jbr3ak is ready to install.", fontSize = 13.sp, color = InkMuted)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                BeveledPillButton(label = "Later", tint = InkMuted, onClick = { updateApk = null })
                Spacer(Modifier.width(8.dp))
                BeveledPillButton(
                    label = "Install",
                    tint = RootGreen,
                    accentFill = true,
                    onClick = {
                        val uri: Uri = FileProvider.getUriForFile(activity, "com.mineogo.jidutool.fileprovider", apk)
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                        activity.startActivity(intent)
                        updateApk = null
                    }
                )
            }
        }
    }
}
