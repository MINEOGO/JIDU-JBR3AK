package com.mineogo.jidutool

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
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
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

object ThemeTokens {
    val BgRoot = Color(0xFF08090C)
    val Surface1 = Color(0xFF101218)
    val Surface2 = Color(0xFF161922)
    val Surface3 = Color(0xFF1E222E)
    val SurfaceElevated = Color(0xD8141720)
    val ConsoleSurface = Color(0xFF090B10)
    val BorderHair = Color(0x18FFFFFF)
    val BorderStrong = Color(0x2EFFFFFF)
    val RimTop = Color(0x32FFFFFF)
    val RimBottom = Color(0x0EFFFFFF)
    val FiberBlue = Color(0xFF2F81F7)
    val SignalCyan = Color(0xFF38BDF8)
    val RootGreen = Color(0xFF22C55E)
    val WarmAmber = Color(0xFFF59E0B)
    val SystemRed = Color(0xFFEF4444)
    val InkPrimary = Color(0xFFF4F6FB)
    val InkMuted = Color(0xFF9EA6BA)
    val InkDim = Color(0xFF646C82)
    val RadiusSm = 10.dp
    val RadiusMd = 14.dp
    val RadiusLg = 18.dp
    val RadiusPill = 26.dp
    val HeightField = 44.dp
    val HeightButton = 44.dp
}

object MotionSystem {
    var reducedMotion: Boolean = false
    var motionBlurEnabled: Boolean = Build.VERSION.SDK_INT >= 31
    var backdropBlurEnabled: Boolean = Build.VERSION.SDK_INT >= 31
    var maxBlurDp: Float = 7f
    var deviceBlurScale: Float = 1f
    private var slowFrameStreak: Int = 0
    private var fastFrameStreak: Int = 0

    const val FastMs = 150
    const val MediumMs = 240

    fun syncPreferences(ctx: Context) {
        val scale = try {
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        } catch (_: Exception) {
            1f
        }
        reducedMotion = scale <= 0f
        motionBlurEnabled = Build.VERSION.SDK_INT >= 31 && !reducedMotion
        backdropBlurEnabled = Build.VERSION.SDK_INT >= 31 && !reducedMotion
    }

    fun recordFrameDurationMs(dtMs: Float) {
        if (dtMs > 28f) {
            slowFrameStreak += 1
            fastFrameStreak = 0
            if (slowFrameStreak >= 8) {
                deviceBlurScale = (deviceBlurScale - 0.25f).coerceAtLeast(0f)
                if (deviceBlurScale == 0f) motionBlurEnabled = false
                slowFrameStreak = 0
            }
        } else if (dtMs in 2f..18f) {
            fastFrameStreak += 1
            slowFrameStreak = 0
            if (fastFrameStreak >= 45 && deviceBlurScale < 1f && Build.VERSION.SDK_INT >= 31 && !reducedMotion) {
                deviceBlurScale = (deviceBlurScale + 0.25f).coerceAtMost(1f)
                motionBlurEnabled = true
                fastFrameStreak = 0
            }
        }
    }

    fun <T> snappySpring(): FiniteAnimationSpec<T> = if (reducedMotion) {
        tween(1)
    } else {
        spring(dampingRatio = 0.78f, stiffness = 520f)
    }

    fun <T> spatialSpring(): FiniteAnimationSpec<T> = if (reducedMotion) {
        tween(1)
    } else {
        spring(dampingRatio = 0.85f, stiffness = 440f)
    }

    fun <T> bouncySpring(): FiniteAnimationSpec<T> = if (reducedMotion) {
        tween(1)
    } else {
        spring(dampingRatio = 0.68f, stiffness = 460f)
    }
}

fun Modifier.directionalMotionBlur(
    velocityXProvider: () -> Float = { 0f },
    velocityYProvider: () -> Float = { 0f },
    maxDp: Float = MotionSystem.maxBlurDp
): Modifier = graphicsLayer {
    if (!MotionSystem.motionBlurEnabled || MotionSystem.reducedMotion || MotionSystem.deviceBlurScale <= 0.05f) {
        renderEffect = null
        return@graphicsLayer
    }
    val effMax = maxDp * MotionSystem.deviceBlurScale
    val rx = (abs(velocityXProvider()) * effMax).coerceIn(0f, effMax).dp.toPx()
    val ry = (abs(velocityYProvider()) * effMax).coerceIn(0f, effMax).dp.toPx()
    renderEffect = if (Build.VERSION.SDK_INT >= 31 && (rx > 0.8f || ry > 0.8f)) {
        BlurEffect(
            radiusX = rx.coerceAtLeast(0.01f),
            radiusY = ry.coerceAtLeast(0.01f),
            edgeTreatment = TileMode.Decal
        )
    } else {
        null
    }
}

data class BannerState(val text: String, val color: Color, val isSuccess: Boolean = true)

@Composable
fun JiduSectionCard(
    index: Int = 0,
    title: String,
    subtitle: String? = null,
    collapsible: Boolean = false,
    initiallyExpanded: Boolean = true,
    compact: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by remember(title) { mutableStateOf(initiallyExpanded) }
    val enter = remember { Animatable(if (MotionSystem.reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!MotionSystem.reducedMotion) {
            delay((index.coerceAtMost(4) * 32L))
            enter.animateTo(1f, MotionSystem.spatialSpring())
        }
    }
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MotionSystem.snappySpring(),
        label = "secChev"
    )
    val pad = if (compact) 11.dp else 14.dp
    val gap = if (compact) 8.dp else 12.dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = enter.value
                translationY = (1f - enter.value) * 14.dp.toPx()
                val sc = 0.988f + enter.value * 0.012f
                scaleX = sc
                scaleY = sc
            }
            .clip(RoundedCornerShape(ThemeTokens.RadiusLg))
            .background(ThemeTokens.Surface1)
            .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(ThemeTokens.RadiusLg))
            .padding(pad),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (collapsible) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { expanded = !expanded }
                    } else Modifier
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.15).sp,
                    color = ThemeTokens.InkPrimary
                )
                if (!subtitle.isNullOrEmpty()) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = ThemeTokens.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (trailing != null) trailing()
                if (collapsible) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = ThemeTokens.InkMuted,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = chevronRot }
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(MotionSystem.spatialSpring()) + fadeIn(tween(160)),
            exit = shrinkVertically(MotionSystem.spatialSpring()) + fadeOut(tween(120))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InteractiveRowCard(
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false,
    accentBorder: Color = ThemeTokens.FiberBlue,
    backgroundColor: Color = ThemeTokens.Surface2,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = MotionSystem.snappySpring(),
        label = "rowScale"
    )
    val borderCol by animateColorAsState(
        targetValue = if (selected) accentBorder.copy(alpha = 0.7f) else ThemeTokens.BorderHair,
        animationSpec = tween(MotionSystem.FastMs),
        label = "rowRim"
    )
    val bgCol by animateColorAsState(
        targetValue = if (selected) accentBorder.copy(alpha = 0.14f) else backgroundColor,
        animationSpec = tween(MotionSystem.FastMs),
        label = "rowBg"
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(ThemeTokens.RadiusMd))
            .background(bgCol)
            .border(if (selected) 1.1.dp else 0.8.dp, borderCol, RoundedCornerShape(ThemeTokens.RadiusMd))
            .then(
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = src,
                        indication = ripple(bounded = true, color = Color(0x28FFFFFF)),
                        onClick = { onClick?.invoke() },
                        onLongClick = {
                            if (onLongClick != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongClick()
                            }
                        }
                    )
                } else Modifier
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
fun JiduPrimaryButton(
    label: String,
    icon: ImageVector,
    color: Color = ThemeTokens.FiberBlue,
    busy: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !busy) 0.96f else 1f,
        animationSpec = MotionSystem.bouncySpring(),
        label = "pBtnS"
    )
    val bgTop by animateColorAsState(
        targetValue = color.copy(alpha = if (enabled) 1f else 0.35f),
        animationSpec = tween(MotionSystem.FastMs),
        label = "pBtnC"
    )
    val bgBot = Color(
        red = (bgTop.red * 0.78f).coerceIn(0f, 1f),
        green = (bgTop.green * 0.78f).coerceIn(0f, 1f),
        blue = (bgTop.blue * 0.78f).coerceIn(0f, 1f),
        alpha = bgTop.alpha
    )
    val gradBrush = remember(bgTop, bgBot) { Brush.verticalGradient(listOf(bgTop, bgBot)) }
    val rimBrush = remember { Brush.verticalGradient(listOf(Color(0x45FFFFFF), Color(0x14000000))) }
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .fillMaxWidth()
            .height(ThemeTokens.HeightButton)
            .clip(RoundedCornerShape(12.dp))
            .background(gradBrush)
            .border(0.8.dp, rimBrush, RoundedCornerShape(12.dp))
            .clickable(
                enabled = enabled && !busy,
                interactionSource = src,
                indication = ripple(bounded = true, color = Color(0x38FFFFFF)),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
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
fun JiduPillButton(
    label: String,
    icon: ImageVector? = null,
    tint: Color = ThemeTokens.InkPrimary,
    accentFill: Boolean = false,
    busy: Boolean = false,
    verified: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = MotionSystem.bouncySpring(),
        label = "pillS"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            !enabled -> ThemeTokens.Surface2.copy(alpha = 0.5f)
            verified -> ThemeTokens.RootGreen.copy(alpha = 0.2f)
            accentFill -> tint.copy(alpha = 0.16f)
            else -> ThemeTokens.Surface3
        },
        animationSpec = tween(MotionSystem.FastMs),
        label = "pillBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            verified -> ThemeTokens.RootGreen.copy(alpha = 0.5f)
            accentFill -> tint.copy(alpha = 0.45f)
            else -> ThemeTokens.BorderHair
        },
        animationSpec = tween(MotionSystem.FastMs),
        label = "pillRim"
    )
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .height(36.dp)
            .clip(RoundedCornerShape(ThemeTokens.RadiusSm))
            .background(bgColor)
            .border(0.8.dp, borderColor, RoundedCornerShape(ThemeTokens.RadiusSm))
            .clickable(
                enabled = enabled && !busy,
                interactionSource = src,
                indication = ripple(bounded = true, color = Color(0x28FFFFFF)),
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
                SuccessCheckStroke(color = ThemeTokens.RootGreen, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
            }
            icon != null -> {
                Icon(icon, contentDescription = null, tint = if (enabled) tint else ThemeTokens.InkDim, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
            }
        }
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = when {
                !enabled -> ThemeTokens.InkDim
                verified -> ThemeTokens.RootGreen
                else -> tint
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun JiduActionTile(
    label: String,
    icon: ImageVector,
    badgeColor: Color,
    danger: Boolean = false,
    busy: Boolean = false,
    statusLabel: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !busy) 0.96f else 1f,
        animationSpec = MotionSystem.bouncySpring(),
        label = "tileS"
    )
    val bg = if (danger) ThemeTokens.SystemRed.copy(alpha = 0.13f) else ThemeTokens.Surface2
    val rim = if (danger) ThemeTokens.SystemRed.copy(alpha = 0.36f) else ThemeTokens.BorderHair
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(0.8.dp, rim, RoundedCornerShape(12.dp))
            .clickable(
                enabled = enabled && !busy,
                interactionSource = src,
                indication = ripple(bounded = true, color = Color(0x28FFFFFF)),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(badgeColor.copy(alpha = if (enabled) 1f else 0.4f)),
            contentAlignment = Alignment.Center
        ) {
            if (busy) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 1.8.dp, modifier = Modifier.size(14.dp))
            } else {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (!enabled) ThemeTokens.InkDim else if (danger) Color(0xFFFCA5A5) else ThemeTokens.InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!statusLabel.isNullOrEmpty()) {
                Text(statusLabel, fontSize = 10.sp, color = ThemeTokens.InkMuted, maxLines = 1)
            }
        }
    }
}

@Composable
fun JiduIconButton(
    icon: ImageVector,
    tint: Color = ThemeTokens.InkPrimary,
    spinning: Boolean = false,
    showCheck: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.91f else 1f,
        animationSpec = MotionSystem.bouncySpring(),
        label = "ibS"
    )
    val spinDeg = if (spinning && !MotionSystem.reducedMotion) {
        val inf = rememberInfiniteTransition(label = "ibInf")
        val deg by inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
            label = "ibDeg"
        )
        deg
    } else 0f
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (showCheck) ThemeTokens.RootGreen.copy(alpha = 0.2f) else ThemeTokens.Surface3)
            .border(0.8.dp, if (showCheck) ThemeTokens.RootGreen.copy(alpha = 0.5f) else ThemeTokens.BorderHair, RoundedCornerShape(10.dp))
            .clickable(
                enabled = enabled,
                interactionSource = src,
                indication = ripple(bounded = true, color = Color(0x28FFFFFF)),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (showCheck) {
            SuccessCheckStroke(color = ThemeTokens.RootGreen, modifier = Modifier.size(16.dp))
        } else {
            Icon(
                icon,
                contentDescription = null,
                tint = if (enabled) tint else ThemeTokens.InkDim,
                modifier = Modifier
                    .size(17.dp)
                    .graphicsLayer { rotationZ = spinDeg }
            )
        }
    }
}

@Composable
fun JiduField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    isPassword: Boolean = false,
    shakeTrigger: Int = 0,
    fontFamily: FontFamily? = null,
    leadingIcon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0 && !MotionSystem.reducedMotion) {
            shake.snapTo(0f)
            shake.animateTo(1f, tween(340, easing = LinearEasing))
            shake.snapTo(0f)
        }
    }
    val borderColor by animateColorAsState(
        targetValue = if (shake.value > 0f) ThemeTokens.SystemRed else if (focused) ThemeTokens.FiberBlue else ThemeTokens.BorderHair,
        animationSpec = tween(MotionSystem.FastMs),
        label = "fldB"
    )
    Column(
        modifier = modifier.graphicsLayer {
            val t = shake.value
            if (t > 0f) translationX = sin(t * 6f * PI.toFloat()) * (1f - t) * 7.dp.toPx()
        },
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (label.isNotEmpty()) {
            Text(text = label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = ThemeTokens.InkMuted)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ThemeTokens.HeightField)
                .clip(RoundedCornerShape(11.dp))
                .background(ThemeTokens.Surface2)
                .border(1.dp, borderColor, RoundedCornerShape(11.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, null, tint = ThemeTokens.InkDim, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                visualTransformation = if (isPassword && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
                textStyle = TextStyle(color = ThemeTokens.InkPrimary, fontSize = 14.sp, fontFamily = fontFamily ?: FontFamily.Default),
                cursorBrush = SolidColor(ThemeTokens.FiberBlue),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { focused = it.isFocused },
                decorationBox = { inner ->
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(placeholder, color = ThemeTokens.InkDim, fontSize = 14.sp)
                    }
                    inner()
                }
            )
            if (value.isNotEmpty() && !isPassword && leadingIcon != null) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = ThemeTokens.InkMuted,
                    modifier = Modifier
                        .size(17.dp)
                        .clip(CircleShape)
                        .clickable { onValueChange("") }
                )
            } else if (isPassword) {
                Icon(
                    imageVector = if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = null,
                    tint = ThemeTokens.InkMuted,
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
fun JiduSwitch(
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) ThemeTokens.RootGreen else ThemeTokens.Surface3,
        animationSpec = tween(220),
        label = "swT"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 21.dp else 2.dp,
        animationSpec = MotionSystem.bouncySpring(),
        label = "swX"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (checked) 1.04f else 0.94f,
        animationSpec = MotionSystem.bouncySpring(),
        label = "swS"
    )
    Box(
        modifier = Modifier
            .width(46.dp)
            .height(27.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(trackColor.copy(alpha = if (enabled) 1f else 0.45f))
            .border(0.8.dp, ThemeTokens.BorderStrong, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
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
fun JiduSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    accent: Color = ThemeTokens.FiberBlue,
    modifier: Modifier = Modifier
) {
    val v = value.coerceIn(0f, 1f)
    val animV by animateFloatAsState(v, tween(70), label = "slV")
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val trackW = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val dragState = rememberDraggableState { delta ->
            onValueChange((v + delta / trackW).coerceIn(0.05f, 1f))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ThemeTokens.Surface3)
                .draggable(state = dragState, orientation = Orientation.Horizontal)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animV)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(accent)
            )
        }
        Box(
            modifier = Modifier
                .offset(x = ((maxWidth - 20.dp) * animV))
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(2.dp, accent, CircleShape)
                .draggable(state = dragState, orientation = Orientation.Horizontal)
        )
    }
}

@Composable
fun SegmentedBar(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ThemeTokens.Surface1)
            .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(12.dp))
            .padding(3.dp)
    ) {
        val density = LocalDensity.current
        val segPx = with(density) { (maxWidth / options.size).toPx() }
        val segW = maxWidth / options.size
        val pillX by animateFloatAsState(
            targetValue = segPx * selected,
            animationSpec = MotionSystem.snappySpring(),
            label = "segPx"
        )
        Box(
            modifier = Modifier
                .graphicsLayer { translationX = pillX }
                .width(segW)
                .fillMaxHeight()
                .clip(RoundedCornerShape(9.dp))
                .background(ThemeTokens.Surface3)
                .border(0.8.dp, ThemeTokens.BorderStrong, RoundedCornerShape(9.dp))
        )
        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            options.forEachIndexed { idx, label ->
                val isSel = selected == idx
                val textCol by animateColorAsState(
                    targetValue = if (isSel) ThemeTokens.InkPrimary else ThemeTokens.InkMuted,
                    animationSpec = tween(MotionSystem.FastMs),
                    label = "segT$idx"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(idx)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                        color = textCol,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun JiduStatusBadge(
    label: String,
    color: Color,
    breathing: Boolean = false
) {
    AnimatedContent(
        targetState = label to color,
        transitionSpec = {
            (scaleIn(initialScale = 0.88f) + fadeIn(tween(160))) togetherWith (scaleOut(targetScale = 0.88f) + fadeOut(tween(120)))
        },
        label = "badge"
    ) { (txt, col) ->
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(col.copy(alpha = 0.16f))
                .border(0.7.dp, col.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (breathing) {
                PulseStatusDot(col, active = true)
            }
            Text(
                text = txt,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = col,
                maxLines = 1
            )
        }
    }
}

@Composable
fun PulseStatusDot(color: Color, active: Boolean) {
    Box(modifier = Modifier.size(13.dp), contentAlignment = Alignment.Center) {
        if (active && !MotionSystem.reducedMotion) {
            val inf = rememberInfiniteTransition(label = "pDot")
            val ring by inf.animateFloat(
                initialValue = 1f,
                targetValue = 2.3f,
                animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing)),
                label = "pR"
            )
            val ringAlpha by inf.animateFloat(
                initialValue = 0.55f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing)),
                label = "pA"
            )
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
fun SuccessCheckStroke(color: Color = ThemeTokens.RootGreen, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(if (MotionSystem.reducedMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!MotionSystem.reducedMotion) {
            progress.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
        }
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
fun ShimmerPlaceholder(height: Dp = 16.dp, widthFraction: Float = 1f) {
    val shift = if (MotionSystem.reducedMotion) 0f else {
        val inf = rememberInfiniteTransition(label = "shim")
        val s by inf.animateFloat(
            initialValue = -0.5f,
            targetValue = 1.5f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
            label = "shimX"
        )
        s
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .clip(RoundedCornerShape(8.dp))
    ) {
        if (MotionSystem.reducedMotion) {
            drawRect(Color(0x16FFFFFF))
        } else {
            val sx = size.width * shift
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x12FFFFFF), Color(0x28FFFFFF), Color(0x12FFFFFF)),
                    start = Offset(sx - size.width * 0.4f, 0f),
                    end = Offset(sx + size.width * 0.4f, size.height)
                )
            )
        }
    }
}

@Composable
fun JiduLinearProgress(progress: Float, accent: Color = ThemeTokens.FiberBlue, height: Dp = 6.dp) {
    val animFrac by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = MotionSystem.spatialSpring(),
        label = "progBar"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(ThemeTokens.Surface3)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animFrac)
                .fillMaxHeight()
                .clip(RoundedCornerShape(height / 2))
                .background(accent)
        )
    }
}

@Composable
fun JiduEmptyState(
    icon: ImageVector = Icons.Rounded.Inbox,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val bobY = if (MotionSystem.reducedMotion) 0f else {
        val bobInf = rememberInfiniteTransition(label = "emptyBob")
        val y by bobInf.animateFloat(
            initialValue = -2f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "emptyY"
        )
        y
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 22.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .graphicsLayer { translationY = bobY.dp.toPx() }
                .clip(RoundedCornerShape(14.dp))
                .background(ThemeTokens.Surface2)
                .border(0.8.dp, ThemeTokens.BorderHair, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = ThemeTokens.InkMuted, modifier = Modifier.size(22.dp))
        }
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ThemeTokens.InkPrimary)
        Text(subtitle, fontSize = 12.sp, color = ThemeTokens.InkMuted)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(2.dp))
            JiduPillButton(label = actionLabel, tint = ThemeTokens.FiberBlue, accentFill = true, onClick = onAction)
        }
    }
}

@Composable
fun JiduErrorBanner(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ThemeTokens.SystemRed.copy(alpha = 0.14f))
            .border(0.8.dp, ThemeTokens.SystemRed.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Rounded.ErrorOutline, null, tint = ThemeTokens.SystemRed, modifier = Modifier.size(18.dp))
        Text(message, fontSize = 12.sp, color = Color(0xFFFCA5A5), modifier = Modifier.weight(1f))
        if (actionLabel != null && onAction != null) {
            JiduPillButton(label = actionLabel, tint = ThemeTokens.SystemRed, accentFill = true, onClick = onAction)
        }
    }
}

@Composable
fun LiveAreaChart(
    points: List<Float>,
    accent: Color,
    isLive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val linePath = remember { Path() }
    val fillPath = remember { Path() }
    val strokeStyle = remember { Stroke(width = 0f, cap = StrokeCap.Round, join = StrokeJoin.Round) }
    val hasPoints = points.isNotEmpty()
    val lastVal = points.lastOrNull()?.coerceIn(0f, 1f) ?: 0f

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val topPad = 4.dp.toPx()
                    val usableH = (h - topPad * 2f).coerceAtLeast(4f)
                    val count = 18
                    val stepX = w / (count - 1).toFloat()
                    val startSlot = (count - points.size).coerceAtLeast(0)
                    val grad = Brush.verticalGradient(listOf(accent.copy(alpha = 0.26f), accent.copy(alpha = 0.01f)))
                    val stroke = Stroke(width = 2.dp.toPx(), cap = strokeStyle.cap, join = strokeStyle.join)

                    linePath.reset()
                    fillPath.reset()
                    var prevX = 0f
                    var prevY = topPad + usableH
                    for (i in 0 until count) {
                        val v = if (i >= startSlot && (i - startSlot) < points.size) points[i - startSlot].coerceIn(0f, 1f) else 0f
                        val x = i * stepX
                        val y = topPad + usableH * (1f - v)
                        if (i == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, h)
                            fillPath.lineTo(x, y)
                        } else {
                            val midX = (prevX + x) * 0.5f
                            linePath.cubicTo(midX, prevY, midX, y, x, y)
                            fillPath.cubicTo(midX, prevY, midX, y, x, y)
                        }
                        prevX = x
                        prevY = y
                    }
                    fillPath.lineTo(prevX, h)
                    fillPath.close()

                    val g1 = topPad + usableH * 0.33f
                    val g2 = topPad + usableH * 0.66f
                    val gridStroke = 0.8.dp.toPx()
                    val gridCol = Color(0x10FFFFFF)

                    onDrawBehind {
                        drawLine(gridCol, Offset(0f, g1), Offset(w, g1), gridStroke)
                        drawLine(gridCol, Offset(0f, g2), Offset(w, g2), gridStroke)
                        drawPath(fillPath, grad)
                        drawPath(linePath, accent, style = stroke)
                    }
                }
        )
        if (hasPoints) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val topPad = 4.dp
                val usableH = (maxHeight - topPad * 2).coerceAtLeast(4.dp)
                val endY = topPad + usableH * (1f - lastVal)
                if (isLive && !MotionSystem.reducedMotion) {
                    val pulseInf = rememberInfiniteTransition(label = "epInf")
                    val pulseR by pulseInf.animateFloat(
                        initialValue = 1f,
                        targetValue = 2.2f,
                        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing)),
                        label = "epR"
                    )
                    val pulseA by pulseInf.animateFloat(
                        initialValue = 0.55f,
                        targetValue = 0f,
                        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing)),
                        label = "epA"
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 3.dp, y = endY - 4.5.dp)
                            .size(9.dp)
                            .graphicsLayer { scaleX = pulseR; scaleY = pulseR; alpha = pulseA }
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = endY - 3.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(1.5.dp, accent, CircleShape)
                )
            }
        }
    }
}

@Composable
fun TopAtmosphericEdge(
    topInset: Dp,
    contentLayer: GraphicsLayer,
    modifier: Modifier = Modifier
) {
    val edgeBlurLayer = rememberGraphicsLayer()
    val blurRadiusPx = with(LocalDensity.current) { (6.5f * MotionSystem.deviceBlurScale).dp.toPx() }
    val blurEffect = remember(blurRadiusPx) {
        if (Build.VERSION.SDK_INT >= 31 && blurRadiusPx > 0.5f) {
            BlurEffect(blurRadiusPx, blurRadiusPx, TileMode.Clamp)
        } else null
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(topInset + 64.dp)
            .clipToBounds()
    ) {
        if (MotionSystem.backdropBlurEnabled && blurEffect != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val maskBrush = Brush.verticalGradient(
                            0f to Color.Black,
                            0.38f to Color(0xCC000000),
                            0.74f to Color(0x45000000),
                            1f to Color.Transparent
                        )
                        onDrawWithContent {
                            if (size.width >= 1f && size.height >= 1f) {
                                edgeBlurLayer.renderEffect = blurEffect
                                edgeBlurLayer.record {
                                    drawLayer(contentLayer)
                                }
                                drawLayer(edgeBlurLayer)
                                drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
                            }
                        }
                    }
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val scrim = Brush.verticalGradient(
                        0f to ThemeTokens.BgRoot.copy(alpha = 0.92f),
                        0.45f to ThemeTokens.BgRoot.copy(alpha = 0.62f),
                        1f to Color.Transparent
                    )
                    onDrawBehind {
                        drawRect(scrim)
                    }
                }
        )
    }
}

@Composable
fun FloatingDockBar(
    icons: List<ImageVector>,
    currentPage: Int,
    pageFractionProvider: () -> Float,
    dragVelocityProvider: () -> Float,
    visible: Boolean,
    reselectTick: Pair<Int, Int>,
    contentLayer: GraphicsLayer,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val dockBlurLayer = rememberGraphicsLayer()
    val dockPos = remember { FloatArray(2) }
    val dockBlurPx = with(LocalDensity.current) { (9f * MotionSystem.deviceBlurScale).dp.toPx() }
    val dockBlurEffect = remember(dockBlurPx) {
        if (Build.VERSION.SDK_INT >= 31 && dockBlurPx > 0.5f) {
            BlurEffect(dockBlurPx, dockBlurPx, TileMode.Clamp)
        } else null
    }
    val dockY by animateFloatAsState(
        targetValue = if (visible) 0f else 110f,
        animationSpec = MotionSystem.spatialSpring(),
        label = "dockVis"
    )
    val dockAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(MotionSystem.FastMs),
        label = "dockA"
    )
    val pulseScale = remember { Animatable(1f) }
    LaunchedEffect(reselectTick) {
        if (reselectTick.first >= 0 && !MotionSystem.reducedMotion) {
            pulseScale.snapTo(1f)
            pulseScale.animateTo(1.22f, spring(dampingRatio = 0.55f, stiffness = 620f))
            pulseScale.animateTo(1f, MotionSystem.bouncySpring())
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, bottom = 12.dp)
            .graphicsLayer {
                translationY = dockY.dp.toPx()
                alpha = dockAlpha
            },
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 390.dp)
                .fillMaxWidth()
                .height(58.dp)
                .onGloballyPositioned { coords ->
                    val p = coords.positionInRoot()
                    dockPos[0] = p.x
                    dockPos[1] = p.y
                }
                .shadow(14.dp, RoundedCornerShape(ThemeTokens.RadiusPill), ambientColor = Color.Black, spotColor = Color.Black)
                .clip(RoundedCornerShape(ThemeTokens.RadiusPill))
                .drawWithContent {
                    if (MotionSystem.backdropBlurEnabled && dockBlurEffect != null && size.width >= 1f && size.height >= 1f) {
                        dockBlurLayer.renderEffect = dockBlurEffect
                        dockBlurLayer.record {
                            translate(-dockPos[0], -dockPos[1]) {
                                drawLayer(contentLayer)
                            }
                        }
                        drawLayer(dockBlurLayer)
                    }
                    drawRect(if (MotionSystem.backdropBlurEnabled) ThemeTokens.SurfaceElevated else Color(0xF0141720))
                    drawContent()
                }
                .border(0.9.dp, Brush.verticalGradient(listOf(ThemeTokens.RimTop, ThemeTokens.RimBottom)), RoundedCornerShape(ThemeTokens.RadiusPill))
                .padding(4.dp)
        ) {
            val density = LocalDensity.current
            val slotWidth = maxWidth / icons.size
            val slotPx = with(density) { slotWidth.toPx() }
            Box(
                modifier = Modifier
                    .graphicsLayer { translationX = slotPx * pageFractionProvider() }
                    .directionalMotionBlur(velocityXProvider = dragVelocityProvider, maxDp = 5f)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(22.dp))
                    .background(ThemeTokens.FiberBlue.copy(alpha = 0.18f))
                    .border(0.8.dp, ThemeTokens.FiberBlue.copy(alpha = 0.42f), RoundedCornerShape(22.dp))
            )
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                icons.forEachIndexed { idx, ico ->
                    val selected = currentPage == idx
                    val icoScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 0.94f,
                        animationSpec = MotionSystem.bouncySpring(),
                        label = "dScale$idx"
                    )
                    val icoTint by animateColorAsState(
                        targetValue = if (selected) ThemeTokens.FiberBlue else ThemeTokens.InkMuted,
                        animationSpec = tween(MotionSystem.FastMs),
                        label = "dTint$idx"
                    )
                    val bounce = if (reselectTick.first == idx) pulseScale.value else 1f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(idx)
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
                                    val s = icoScale * bounce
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

@Composable
fun JiduOverlayHost(
    visible: Boolean,
    asBottomSheet: Boolean = false,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val scrimAlpha by animateFloatAsState(
        targetValue = if (visible) 0.68f else 0f,
        animationSpec = tween(200),
        label = "ovScrim"
    )
    var dragOffset by remember(visible) { mutableFloatStateOf(0f) }
    val snapDrag by animateFloatAsState(
        targetValue = dragOffset,
        animationSpec = MotionSystem.spatialSpring(),
        label = "ovDrag"
    )
    val dragState = rememberDraggableState { delta ->
        dragOffset = (dragOffset + delta).coerceAtLeast(0f)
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
                    slideInVertically(MotionSystem.spatialSpring()) { it / 2 } + fadeIn(tween(170))
                } else {
                    scaleIn(MotionSystem.spatialSpring(), initialScale = 0.90f) + fadeIn(tween(170))
                },
                exit = if (asBottomSheet) {
                    slideOutVertically(tween(170)) { it / 2 } + fadeOut(tween(140))
                } else {
                    scaleOut(tween(150), targetScale = 0.90f) + fadeOut(tween(130))
                },
                modifier = Modifier
                    .align(if (asBottomSheet) Alignment.BottomCenter else Alignment.Center)
                    .padding(horizontal = if (asBottomSheet) 10.dp else 20.dp, vertical = if (asBottomSheet) 12.dp else 24.dp)
            ) {
                val corner by animateDpAsState(
                    targetValue = if (asBottomSheet && dragOffset > 12f) 28.dp else 20.dp,
                    animationSpec = tween(130),
                    label = "ovCor"
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (asBottomSheet) Modifier.navigationBarsPadding() else Modifier.widthIn(max = 440.dp))
                        .graphicsLayer {
                            if (asBottomSheet) translationY = snapDrag
                        }
                        .directionalMotionBlur(
                            velocityYProvider = { if (asBottomSheet && abs(dragOffset) > 4f) (dragOffset / 180f).coerceIn(0f, 1f) else 0f },
                            maxDp = 4f
                        )
                        .then(
                            if (asBottomSheet) {
                                Modifier.draggable(
                                    state = dragState,
                                    orientation = Orientation.Vertical,
                                    onDragStopped = { vel ->
                                        if (dragOffset > 170f || vel > 850f) onDismiss()
                                        else dragOffset = 0f
                                    }
                                )
                            } else Modifier
                        )
                        .shadow(18.dp, RoundedCornerShape(corner))
                        .clip(RoundedCornerShape(corner))
                        .background(ThemeTokens.Surface1)
                        .border(0.9.dp, Brush.verticalGradient(listOf(ThemeTokens.RimTop, ThemeTokens.RimBottom)), RoundedCornerShape(corner))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (asBottomSheet) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(38.dp)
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

@Composable
fun JiduDivider() {
    HorizontalDivider(thickness = 0.7.dp, color = ThemeTokens.BorderHair)
}
