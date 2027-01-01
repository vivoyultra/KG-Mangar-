package com.example.ui.components

import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.example.R
import com.example.data.model.AppMotionLevel
import com.example.data.model.AppThemeMode
import com.example.data.model.NavTab
import com.example.ui.theme.KgMotion
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.LocalMotionLevel
import com.example.ui.theme.gsapPressScale
import com.example.ui.theme.gsapReveal
import com.example.ui.theme.gsapTextReveal

/**
 * GSAP-inspired GPU-only entrance animation (Power4 / Expo Out stagger).
 * Respects LocalMotionLevel automatically.
 */
@Composable
fun Modifier.softEntrance(index: Int = 0): Modifier = this.gsapReveal(
    index = index,
    slideYDp = 18.dp,
    startScale = 0.972f,
    durationMs = KgMotion.REVEAL_MS,
    staggerMs = KgMotion.STAGGER_MS
)

@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalGlassTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val baseBrush = Brush.verticalGradient(
                    colors = listOf(tokens.orbTop, tokens.orbMid, tokens.orbMid, tokens.orbBottom)
                )
                val topOrbCenter = Offset(x = size.width * 0.14f, y = size.height * 0.08f)
                val topOrbRadius = size.maxDimension * 0.42f
                val topOrbBrush = Brush.radialGradient(
                    colorStops = if (tokens.isDark) {
                        arrayOf(
                            0.0f to Color(0x526E4AFF),
                            0.35f to Color(0x2E6E4AFF),
                            0.70f to Color(0x106E4AFF),
                            1.0f to Color.Transparent
                        )
                    } else {
                        arrayOf(
                            0.0f to Color(0x7A9E86FF),
                            0.35f to Color(0x469E86FF),
                            0.70f to Color(0x169E86FF),
                            1.0f to Color.Transparent
                        )
                    },
                    center = topOrbCenter,
                    radius = topOrbRadius
                )
                val bottomOrbCenter = Offset(x = size.width * 0.88f, y = size.height * 0.90f)
                val bottomOrbRadius = size.maxDimension * 0.46f
                val bottomOrbBrush = Brush.radialGradient(
                    colorStops = if (tokens.isDark) {
                        arrayOf(
                            0.0f to Color(0x522D6BFF),
                            0.35f to Color(0x2E2D6BFF),
                            0.70f to Color(0x102D6BFF),
                            1.0f to Color.Transparent
                        )
                    } else {
                        arrayOf(
                            0.0f to Color(0x7A8BC0FF),
                            0.35f to Color(0x468BC0FF),
                            0.70f to Color(0x168BC0FF),
                            1.0f to Color.Transparent
                        )
                    },
                    center = bottomOrbCenter,
                    radius = bottomOrbRadius
                )
                onDrawBehind {
                    drawRect(brush = baseBrush)
                    drawCircle(brush = topOrbBrush, radius = topOrbRadius, center = topOrbCenter)
                    drawCircle(brush = bottomOrbBrush, radius = bottomOrbRadius, center = bottomOrbCenter)
                }
            }
    ) {
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalGlassTokens.current
    val borderStroke = remember(tokens.cardBorderBrush) {
        BorderStroke(1.dp, tokens.cardBorderBrush)
    }
    val shadowColor = if (tokens.isDark) Color(0x2E000000) else Color(0x163B5199)
    val interactionSource = remember { MutableInteractionSource() }
    val pressMod = if (onClick != null) Modifier.gsapPressScale(interactionSource, pressedScale = 0.972f) else Modifier
    val clickableMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = tokens.accent.copy(alpha = 0.25f)),
            onClick = onClick
        )
    } else Modifier

    Box(
        modifier = modifier
            .then(pressMod)
            .shadow(
                elevation = if (tokens.enableBlur) 3.dp else 1.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(shape)
            .background(tokens.cardSurface)
            .border(borderStroke, shape)
            .then(clickableMod)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassCircleButton(
    onClick: () -> Unit,
    contentDescription: String,
    testTag: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val shape = CircleShape
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .shadow(
                elevation = 3.dp,
                shape = shape,
                ambientColor = Color(0x182D4680),
                spotColor = Color(0x182D4680)
            )
            .size(44.dp)
            .clip(shape)
            .background(tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.16f else 0.85f))
            .border(1.dp, tokens.cardBorderBrush, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = tokens.accent.copy(alpha = 0.25f)),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

fun focusedGlassSurfaceColor(isDark: Boolean): Color {
    return if (isDark) Color(0xF21E2A47) else Color(0xF6FFFFFF)
}

fun focusedGlassBorderBrush(isDark: Boolean): Brush {
    return if (isDark) {
        Brush.verticalGradient(
            listOf(Color(0xE0FFFFFF), Color(0x45FFFFFF), Color(0x99FFFFFF))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color(0xFFFFFFFF), Color(0x70FFFFFF), Color(0xC8FFFFFF))
        )
    }
}

fun focusedGlassShadowColor(isDark: Boolean): Color {
    return if (isDark) Color(0x66000000) else Color(0x33243B6B)
}

/**
 * Non-dimmed Focused Liquid Glass modal dialog.
 * Removes the OS dim scrim so the background stays crisp and bright while the glass card pops in focus.
 */
@Composable
fun FocusedGlassDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: (@Composable () -> Unit)? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null,
    confirmButton: (@Composable () -> Unit)? = null
) {
    val tokens = LocalGlassTokens.current
    val shape = RoundedCornerShape(28.dp)

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window
            window?.setDimAmount(0f)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }

        val motionLevel = LocalMotionLevel.current
        val density = LocalDensity.current
        val slidePx = remember(density, motionLevel) {
            with(density) { (18.dp * KgMotion.slideScaleFor(motionLevel)).toPx() }
        }
        val entrance = remember { Animatable(if (motionLevel == AppMotionLevel.OFF) 1f else 0f) }
        LaunchedEffect(motionLevel) {
            if (motionLevel == AppMotionLevel.OFF) {
                entrance.snapTo(1f)
            } else {
                entrance.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = KgMotion.durationFor(motionLevel, KgMotion.POPUP_MS),
                        easing = KgMotion.CascadeOut
                    )
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val v = entrance.value
                        alpha = v
                        val s = if (motionLevel == AppMotionLevel.OFF) 1f else 0.92f + 0.08f * v
                        scaleX = s
                        scaleY = s
                        translationY = (1f - v) * slidePx
                    }
                    .shadow(
                        elevation = 24.dp,
                        shape = shape,
                        ambientColor = focusedGlassShadowColor(tokens.isDark),
                        spotColor = focusedGlassShadowColor(tokens.isDark)
                    )
                    .clip(shape)
                    .background(focusedGlassSurfaceColor(tokens.isDark))
                    .border(1.2.dp, focusedGlassBorderBrush(tokens.isDark), shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(22.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (title != null) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            androidx.compose.material3.ProvideTextStyle(
                                value = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.textPrimary
                                )
                            ) {
                                title()
                            }
                        }
                    }
                    if (content != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            androidx.compose.material3.ProvideTextStyle(
                                value = MaterialTheme.typography.bodyMedium.copy(
                                    color = tokens.textPrimary
                                )
                            ) {
                                content()
                            }
                        }
                    }
                    if (dismissButton != null || confirmButton != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            dismissButton?.invoke()
                            confirmButton?.invoke()
                        }
                    }
                }
            }
        }
    }
}

/**
 * Non-dimmed Focused Liquid Glass dropdown menu anchored inside a parent Box.
 */
@Composable
fun FocusedGlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offsetY: Dp = 50.dp,
    minWidth: Dp = 172.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!expanded) return
    val tokens = LocalGlassTokens.current
    val density = LocalDensity.current
    val shape = RoundedCornerShape(22.dp)
    val offsetYPx = with(density) { offsetY.roundToPx() }

    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, offsetYPx),
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true)
    ) {
        val motionLevel = LocalMotionLevel.current
        val liftPx = remember(density, motionLevel) {
            with(density) { (12.dp * KgMotion.slideScaleFor(motionLevel)).toPx() }
        }
        val entrance = remember { Animatable(if (motionLevel == AppMotionLevel.OFF) 1f else 0f) }
        LaunchedEffect(motionLevel) {
            if (motionLevel == AppMotionLevel.OFF) {
                entrance.snapTo(1f)
            } else {
                entrance.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = KgMotion.durationFor(motionLevel, 350),
                        easing = KgMotion.CascadeOut
                    )
                )
            }
        }
        Column(
            modifier = modifier
                .widthIn(min = minWidth, max = 264.dp)
                .graphicsLayer {
                    val v = entrance.value
                    alpha = v
                    val s = if (motionLevel == AppMotionLevel.OFF) 1f else 0.90f + 0.10f * v
                    scaleX = s
                    scaleY = s
                    translationY = -(1f - v) * liftPx
                    transformOrigin = TransformOrigin(1f, 0f)
                }
                .shadow(
                    elevation = 20.dp,
                    shape = shape,
                    ambientColor = focusedGlassShadowColor(tokens.isDark),
                    spotColor = focusedGlassShadowColor(tokens.isDark)
                )
                .clip(shape)
                .background(focusedGlassSurfaceColor(tokens.isDark))
                .border(1.2.dp, focusedGlassBorderBrush(tokens.isDark), shape)
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content
        )
    }
}

@Composable
fun FocusedGlassMenuItem(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false,
    testTag: String? = null
) {
    val tokens = LocalGlassTokens.current
    val bgColor = if (selected) {
        tokens.accent.copy(alpha = if (tokens.isDark) 0.24f else 0.14f)
    } else Color.Transparent
    val fgColor = if (selected) tokens.accent else tokens.textPrimary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(bgColor)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = tokens.accent.copy(alpha = 0.25f)),
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(19.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (selected) {
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Aktif",
                tint = tokens.accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun KgTopBar(
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    modifier: Modifier = Modifier,
    showSearchButton: Boolean = false,
    onSearchClick: (() -> Unit)? = null
) {
    val tokens = LocalGlassTokens.current
    var showThemeMenu by remember { mutableStateOf(false) }
    val arrowRotationState = animateFloatAsState(
        targetValue = if (showThemeMenu) 180f else 0f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "theme_dropdown_arrow"
    )
    val pillShape = remember { RoundedCornerShape(22.dp) }
    val themeCd = stringResource(R.string.cd_toggle_theme)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = tokens.textPrimary, fontWeight = FontWeight.ExtraBold)) {
                    append(stringResource(R.string.brand_kg))
                    append(" ")
                }
                withStyle(SpanStyle(color = tokens.accent, fontWeight = FontWeight.ExtraBold)) {
                    append(stringResource(R.string.brand_manager))
                }
            },
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showSearchButton && onSearchClick != null) {
                GlassCircleButton(
                    onClick = onSearchClick,
                    contentDescription = stringResource(R.string.cd_search),
                    testTag = "home_search_button"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = tokens.textPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Box {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("theme_dropdown_button")
                        .semantics {
                            role = Role.DropdownList
                            contentDescription = "$themeCd: ${themeMode.label}"
                        }
                        .shadow(
                            elevation = 3.dp,
                            shape = pillShape,
                            ambientColor = Color(0x182D4680),
                            spotColor = Color(0x182D4680)
                        )
                        .height(42.dp)
                        .clip(pillShape)
                        .background(tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.18f else 0.88f))
                        .border(1.dp, tokens.cardBorderBrush, pillShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true, color = tokens.accent.copy(alpha = 0.25f)),
                            onClick = { showThemeMenu = !showThemeMenu }
                        )
                        .padding(start = 14.dp, end = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = themeMode.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.textPrimary,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = tokens.textPrimary,
                        modifier = Modifier
                            .size(19.dp)
                            .graphicsLayer { rotationZ = arrowRotationState.value }
                    )
                }

                FocusedGlassDropdownMenu(
                    expanded = showThemeMenu,
                    onDismissRequest = { showThemeMenu = false },
                    offsetY = 50.dp,
                    minWidth = 160.dp,
                    modifier = Modifier.testTag("theme_dropdown_menu")
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val icon = when (mode) {
                            AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                            AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                            AppThemeMode.DARK -> Icons.Rounded.DarkMode
                        }
                        FocusedGlassMenuItem(
                            label = mode.label,
                            icon = icon,
                            selected = mode == themeMode,
                            testTag = "theme_option_${mode.key}",
                            onClick = {
                                showThemeMenu = false
                                onSelectThemeMode(mode)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GlassBackHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassCircleButton(
            onClick = onBack,
            contentDescription = stringResource(R.string.cd_back),
            testTag = "header_back_button"
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = tokens.textPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = tokens.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).gsapTextReveal(index = 0)
        )
        trailing?.invoke()
    }
}

@Composable
fun FloatingGlassNavBar(
    currentTab: NavTab,
    enableSlidingCapsule: Boolean,
    onSelectTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
    collapseProgress: () -> Float = { 0f },
    onSearchClick: (() -> Unit)? = null
) {
    val tokens = LocalGlassTokens.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val tabs = NavTab.entries
    val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)
    val motionLevel = LocalMotionLevel.current

    // Pure GPU-driven animation state (read ONLY inside graphicsLayer/draw lambdas => 0 recompositions/frame)
    val capsuleCenterAnim = remember { Animatable(0f) }
    val liftAnim = remember { Animatable(0f) }
    val edgePullAnim = remember { Animatable(0f) }
    val isScrubbingState = remember { mutableStateOf(false) }
    val dragCenterXState = remember { mutableFloatStateOf(0f) }
    val dragPullXState = remember { mutableFloatStateOf(0f) }
    var didInitCenter by remember { mutableStateOf(false) }
    var gestureToken by remember { mutableLongStateOf(0L) }
    var activeGestureJob by remember { mutableStateOf<Job?>(null) }

    val baseClipPath = remember { Path() }
    val activeClipPath = remember { Path() }
    val refractionEffect = rememberCapsuleRefractionEffect()

    val innerPaddingDp = 5.dp
    val innerPaddingPx = remember(density) { with(density) { innerPaddingDp.toPx() } }
    val restInsetPx = remember(density) { with(density) { 4.dp.toPx() } }
    val maxPullPx = remember(density) { with(density) { 2.dp.toPx() } }
    val iconRecenterYPx = remember(density) { with(density) { 8.dp.toPx() } }
    val borderStrokePx = remember(density) { with(density) { 1.dp.toPx() } }
    val restBorderPx = remember(density) { with(density) { 1.0.dp.toPx() } }
    val liftedBorderPx = remember(density) { with(density) { 1.4.dp.toPx() } }
    val innerRimPx = remember(density) { with(density) { 0.7.dp.toPx() } }
    val innerRimInsetPx = remember(density) { with(density) { 1.6.dp.toPx() } }
    val maxRefractionPx = remember(density) { with(density) { 3.2.dp.toPx() } }
    val trackShadowColor = remember(tokens.isDark) {
        if (tokens.isDark) Color(0x40000000) else Color(0x260E1B3A)
    }
    val outlinedIcons = remember {
        tabs.map { tab ->
            when (tab) {
                NavTab.HOME -> Icons.Outlined.Home
                NavTab.FILES -> Icons.Outlined.Folder
                NavTab.SETTINGS -> Icons.Outlined.Settings
                NavTab.ABOUT -> Icons.Outlined.Info
            }
        }
    }
    val filledIcons = remember {
        tabs.map { tab ->
            when (tab) {
                NavTab.HOME -> Icons.Rounded.Home
                NavTab.FILES -> Icons.Rounded.Folder
                NavTab.SETTINGS -> Icons.Rounded.Settings
                NavTab.ABOUT -> Icons.Rounded.Info
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = DockMetrics.HorizontalPadding)
            .padding(bottom = DockMetrics.NavBottomMargin),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = DockMetrics.MaxWidth)
                .fillMaxWidth()
                .height(DockMetrics.NavHeight)
        ) {
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val navHeightPx = with(density) { DockMetrics.NavHeight.toPx() }
            val trackHeightPx = (navHeightPx - innerPaddingPx * 2f).coerceAtLeast(1f)
            val searchSizePx = with(density) { DockMetrics.SearchButtonSize.toPx() }
            val searchGapPx = with(density) { DockMetrics.SearchButtonGap.toPx() }
            val hasSearch = onSearchClick != null
            val navFullWidthDp = if (hasSearch) {
                maxWidth - DockMetrics.SearchButtonSize - DockMetrics.SearchButtonGap
            } else {
                maxWidth
            }
            val navFullWidthPx = if (hasSearch) {
                (totalWidthPx - searchSizePx - searchGapPx).coerceAtLeast(navHeightPx)
            } else {
                totalWidthPx.coerceAtLeast(navHeightPx)
            }
            val collapsedWidthPx = navHeightPx.coerceAtMost(navFullWidthPx)
            val shrinkDeltaPx = (navFullWidthPx - collapsedWidthPx).coerceAtLeast(0f)

            val trackWidthPx = (navFullWidthPx - innerPaddingPx * 2f).coerceAtLeast(1f)
            val tabWidthPx = (trackWidthPx / tabs.size).coerceAtLeast(1f)
            val minCenterX = tabWidthPx / 2f
            val maxCenterX = (trackWidthPx - tabWidthPx / 2f).coerceAtLeast(minCenterX)

            // Home icon slides from its resting center to the center of the collapsed 1-button capsule
            val homeCenterStartPx = innerPaddingPx + tabWidthPx / 2f
            val homeCenterEndPx = collapsedWidthPx / 2f
            val homeShiftXPx = homeCenterEndPx - homeCenterStartPx

            val restCenterX = (selectedIndex * tabWidthPx + tabWidthPx / 2f).coerceIn(minCenterX, maxCenterX)
            LaunchedEffect(restCenterX, enableSlidingCapsule, tabWidthPx, motionLevel) {
                if (!didInitCenter || !enableSlidingCapsule || motionLevel == AppMotionLevel.OFF) {
                    capsuleCenterAnim.snapTo(restCenterX)
                    didInitCenter = true
                } else if (activeGestureJob?.isActive != true && abs(capsuleCenterAnim.value - restCenterX) > 1f) {
                    capsuleCenterAnim.animateTo(
                        targetValue = restCenterX,
                        animationSpec = tween(durationMillis = 180, easing = CapsuleEaseOut)
                    )
                }
            }

            // Shrinking Liquid Glass Navigation Capsule (unclipped so lifted capsule protrudes above & below)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(navFullWidthDp)
                    .height(DockMetrics.NavHeight)
                    .graphicsLayer {
                        val p = collapseProgress().coerceIn(0f, 1f)
                        val lift = if (enableSlidingCapsule && p <= 0.01f) liftAnim.value else 0f
                        val s = 1f + 0.04f * lift
                        scaleX = s
                        scaleY = s
                        translationX = if (p <= 0.01f) {
                            if (isScrubbingState.value) dragPullXState.floatValue else edgePullAnim.value
                        } else 0f
                        transformOrigin = if (p <= 0.01f) {
                            TransformOrigin(0.5f, 0.5f)
                        } else {
                            TransformOrigin(0f, 0.5f)
                        }
                        // Fade out behind the mini player at the very end so there is no double border
                        alpha = 1f - ((p - 0.88f) / 0.12f).coerceIn(0f, 1f)
                    }
                    .drawBehind {
                        val p = collapseProgress().coerceIn(0f, 1f)
                        val lift = if (enableSlidingCapsule && p <= 0.01f) liftAnim.value else 0f
                        val currentW = navFullWidthPx - shrinkDeltaPx * p
                        val corner = CornerRadius(size.height / 2f, size.height / 2f)
                        // Subtle shadow under the pill bar
                        drawRoundRect(
                            color = trackShadowColor.copy(alpha = trackShadowColor.alpha * (1f - p * 0.45f)),
                            topLeft = Offset(0f, with(density) { 3.dp.toPx() }),
                            size = Size(currentW, size.height),
                            cornerRadius = corner
                        )
                        drawRoundRect(
                            color = tokens.pillBarBackground,
                            topLeft = Offset.Zero,
                            size = Size(currentW, size.height),
                            cornerRadius = corner
                        )
                        // Brighten bar surface subtly while the capsule is lifted
                        if (lift > 0.01f) {
                            val brightenAlpha = (if (tokens.isDark) 0.09f else 0.14f) * lift
                            drawRoundRect(
                                color = Color.White.copy(alpha = brightenAlpha),
                                topLeft = Offset.Zero,
                                size = Size(currentW, size.height),
                                cornerRadius = corner
                            )
                        }
                        val halfStroke = borderStrokePx / 2f
                        drawRoundRect(
                            color = if (lift > 0.01f) {
                                tokens.pillBarBorder.copy(
                                    alpha = (tokens.pillBarBorder.alpha + 0.18f * lift).coerceAtMost(1f)
                                )
                            } else {
                                tokens.pillBarBorder
                            },
                            topLeft = Offset(halfStroke, halfStroke),
                            size = Size(
                                (currentW - borderStrokePx).coerceAtLeast(0f),
                                (size.height - borderStrokePx).coerceAtLeast(0f)
                            ),
                            cornerRadius = CornerRadius(
                                (size.height - borderStrokePx) / 2f,
                                (size.height - borderStrokePx) / 2f
                            ),
                            style = Stroke(width = borderStrokePx)
                        )
                    }
            ) {
                // Interactive track (gestures disabled when collapsed/collapsing due to scroll)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPaddingDp)
                        .pointerInput(enableSlidingCapsule, tabs.size, tabWidthPx, minCenterX, maxCenterX, maxPullPx, motionLevel) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                if (collapseProgress() > 0.01f) return@awaitEachGesture
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downX = down.position.x
                                val downTabIndex = ((downX - tabWidthPx / 2f) / tabWidthPx)
                                    .roundToInt()
                                    .coerceIn(0, tabs.lastIndex)

                                if (!enableSlidingCapsule || motionLevel == AppMotionLevel.OFF) {
                                    var cancelled = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                        if (change == null) {
                                            cancelled = true
                                            break
                                        }
                                        if (!change.pressed) break
                                        if (abs(change.position.x - downX) > touchSlop) cancelled = true
                                    }
                                    if (!cancelled && collapseProgress() <= 0.01f) {
                                        onSelectTab(tabs[downTabIndex])
                                    }
                                    return@awaitEachGesture
                                }

                                val myToken = ++gestureToken
                                activeGestureJob?.cancel()
                                val pressStartMs = SystemClock.uptimeMillis()
                                var isDragging = false
                                var lastHoverTab = downTabIndex
                                var abortedByCollapse = false
                                var pointerReleased = false

                                // 1. PRESS: Lift capsule immediately (160ms ease-out => 1.37x capsule, 1.04x bar)
                                activeGestureJob = scope.launch {
                                    liftAnim.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(durationMillis = 160, easing = CapsuleEaseOut)
                                    )
                                }
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (collapseProgress() > 0.01f) {
                                            abortedByCollapse = true
                                            break
                                        }
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                        if (change == null) break
                                        if (!change.pressed) {
                                            pointerReleased = true
                                            break
                                        }

                                        val pointerX = change.position.x
                                        if (!isDragging && abs(pointerX - downX) > touchSlop) {
                                            isDragging = true
                                        }

                                        if (isDragging) {
                                            // 2. DRAG: 1:1 with finger X, zero delay or smoothing (no coroutine dispatch)
                                            val clampedCenter = pointerX.coerceIn(minCenterX, maxCenterX)
                                            dragCenterXState.floatValue = clampedCenter
                                            isScrubbingState.value = true

                                            // Rubber-band edge pull (~2 dp max) when pulling past first/last tab center
                                            val overscroll = when {
                                                pointerX < minCenterX -> pointerX - minCenterX
                                                pointerX > maxCenterX -> pointerX - maxCenterX
                                                else -> 0f
                                            }
                                            val pullTarget = if (overscroll != 0f) {
                                                val sign = if (overscroll < 0f) -1f else 1f
                                                sign * maxPullPx * (1f - exp(-abs(overscroll) / (tabWidthPx * 0.55f)))
                                            } else {
                                                0f
                                            }
                                            dragPullXState.floatValue = pullTarget

                                            val hoverTab = ((clampedCenter - tabWidthPx / 2f) / tabWidthPx)
                                                .roundToInt()
                                                .coerceIn(0, tabs.lastIndex)
                                            if (hoverTab != lastHoverTab) {
                                                lastHoverTab = hoverTab
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            change.consume()
                                        }
                                    }
                                } finally {
                                    if (abortedByCollapse) {
                                        isScrubbingState.value = false
                                        dragPullXState.floatValue = 0f
                                        activeGestureJob?.cancel()
                                        activeGestureJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            liftAnim.snapTo(0f)
                                            edgePullAnim.snapTo(0f)
                                            capsuleCenterAnim.snapTo(restCenterX)
                                        }
                                    } else {
                                        val releaseCenterX = if (isDragging) {
                                            dragCenterXState.floatValue
                                        } else {
                                            capsuleCenterAnim.value
                                        }
                                        val releasePullX = if (isDragging) dragPullXState.floatValue else edgePullAnim.value
                                        val targetTabIndex = if (isDragging) {
                                            ((releaseCenterX - tabWidthPx / 2f) / tabWidthPx)
                                                .roundToInt()
                                                .coerceIn(0, tabs.lastIndex)
                                        } else {
                                            downTabIndex
                                        }
                                        val targetCenterX = (targetTabIndex * tabWidthPx + tabWidthPx / 2f)
                                            .coerceIn(minCenterX, maxCenterX)
                                        val elapsedMs = (SystemClock.uptimeMillis() - pressStartMs).coerceAtLeast(0L)

                                        activeGestureJob?.cancel()
                                        activeGestureJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                            try {
                                                if (isDragging) {
                                                    capsuleCenterAnim.snapTo(releaseCenterX)
                                                    edgePullAnim.snapTo(releasePullX)
                                                    isScrubbingState.value = false
                                                    // 3. RELEASE: glide to nearest tab + shrink in 150ms, no bounce
                                                    coroutineScope {
                                                        launch {
                                                            edgePullAnim.animateTo(
                                                                targetValue = 0f,
                                                                animationSpec = tween(150, easing = CapsuleEaseOut)
                                                            )
                                                        }
                                                        launch {
                                                            capsuleCenterAnim.animateTo(
                                                                targetValue = targetCenterX,
                                                                animationSpec = tween(150, easing = CapsuleEaseOut)
                                                            )
                                                        }
                                                        launch {
                                                            liftAnim.animateTo(
                                                                targetValue = 0f,
                                                                animationSpec = tween(150, easing = CapsuleEaseOut)
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    // 4. TAP: lift (~140ms total), glide (100ms), land (150ms) => ~390ms total
                                                    val remainingLiftMs = (140L - elapsedMs).toInt().coerceIn(0, 140)
                                                    if (remainingLiftMs > 0 || liftAnim.value < 0.99f) {
                                                        liftAnim.animateTo(
                                                            targetValue = 1f,
                                                            animationSpec = tween(
                                                                durationMillis = remainingLiftMs.coerceAtLeast(45),
                                                                easing = CapsuleEaseOut
                                                            )
                                                        )
                                                    }
                                                    if (abs(capsuleCenterAnim.value - targetCenterX) > 1f) {
                                                        capsuleCenterAnim.animateTo(
                                                            targetValue = targetCenterX,
                                                            animationSpec = tween(100, easing = CapsuleEaseOut)
                                                        )
                                                    }
                                                    edgePullAnim.snapTo(0f)
                                                    liftAnim.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = tween(150, easing = CapsuleEaseOut)
                                                    )
                                                }
                                            } finally {
                                                if (gestureToken == myToken) {
                                                    activeGestureJob = null
                                                }
                                            }
                                        }
                                        // Switch page immediately on tap/release (never during drag or cancellation)
                                        if (pointerReleased && gestureToken == myToken && collapseProgress() <= 0.01f) {
                                            onSelectTab(tabs[targetTabIndex])
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    // 1) Capsule body fill (sits behind active icons, fades out cleanly by p = 0.30)
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val p = collapseProgress().coerceIn(0f, 1f)
                                val capsuleAlpha = (1f - p / 0.30f).coerceIn(0f, 1f)
                                if (capsuleAlpha <= 0.005f) return@drawBehind
                                val lift = if (enableSlidingCapsule && p <= 0.01f) liftAnim.value else 0f
                                val cx = when {
                                    !enableSlidingCapsule -> restCenterX
                                    isScrubbingState.value -> dragCenterXState.floatValue
                                    else -> capsuleCenterAnim.value
                                }
                                val metrics = computeCapsuleMetrics(
                                    centerX = cx,
                                    trackHeightPx = size.height,
                                    tabWidthPx = tabWidthPx,
                                    restInsetPx = restInsetPx,
                                    lift = lift
                                )
                                drawLiquidGlassCapsuleFill(
                                    m = metrics,
                                    lift = lift,
                                    alpha = capsuleAlpha,
                                    tokens = tokens,
                                    shadowColor = trackShadowColor
                                )
                            }
                    )

                    // 2) BASE LAYER: Outlined icons + regular labels, clipped strictly OUTSIDE the capsule
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                val p = collapseProgress().coerceIn(0f, 1f)
                                if (p <= 0.01f) {
                                    val lift = if (enableSlidingCapsule) liftAnim.value else 0f
                                    val cx = when {
                                        !enableSlidingCapsule -> restCenterX
                                        isScrubbingState.value -> dragCenterXState.floatValue
                                        else -> capsuleCenterAnim.value
                                    }
                                    val metrics = computeCapsuleMetrics(
                                        centerX = cx,
                                        trackHeightPx = size.height,
                                        tabWidthPx = tabWidthPx,
                                        restInsetPx = restInsetPx,
                                        lift = lift
                                    )
                                    writeCapsulePath(baseClipPath, metrics)
                                    clipPath(path = baseClipPath, clipOp = ClipOp.Difference) {
                                        this@drawWithContent.drawContent()
                                    }
                                } else {
                                    this@drawWithContent.drawContent()
                                }
                            }
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("nav_tab_${tab.name.lowercase()}")
                                    .semantics {
                                        role = Role.Tab
                                        selected = index == selectedIndex
                                        onClick(label = tab.label) {
                                            if (collapseProgress() <= 0.01f) {
                                                onSelectTab(tab)
                                                true
                                            } else false
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = outlinedIcons[index],
                                        contentDescription = tab.label,
                                        tint = tokens.pillInactiveContent,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .graphicsLayer {
                                                val p = collapseProgress().coerceIn(0f, 1f)
                                                if (index == 0) {
                                                    translationX = homeShiftXPx * p
                                                    translationY = iconRecenterYPx * (p / 0.45f).coerceIn(0f, 1f)
                                                    alpha = 1f - ((p - 0.55f) / 0.25f).coerceIn(0f, 1f)
                                                } else {
                                                    alpha = (1f - p / 0.45f).coerceIn(0f, 1f)
                                                }
                                            }
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = tokens.pillInactiveContent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.graphicsLayer {
                                            val p = collapseProgress().coerceIn(0f, 1f)
                                            alpha = (1f - p / 0.30f).coerceIn(0f, 1f)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 3) ACTIVE LAYER: Filled icons + bold labels, clipped strictly INSIDE the capsule & scaled up to 1.2x
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .clearAndSetSemantics {}
                            .graphicsLayer {
                                val p = collapseProgress().coerceIn(0f, 1f)
                                alpha = if (p <= 0.01f) 1f else (1f - (p - 0.01f) / 0.24f).coerceIn(0f, 1f)
                                val lift = if (enableSlidingCapsule && p <= 0.01f) liftAnim.value else 0f
                                renderEffect = if (lift > 0.06f) {
                                    val cx = if (isScrubbingState.value) dragCenterXState.floatValue else capsuleCenterAnim.value
                                    val metrics = computeCapsuleMetrics(
                                        centerX = cx,
                                        trackHeightPx = trackHeightPx,
                                        tabWidthPx = tabWidthPx,
                                        restInsetPx = restInsetPx,
                                        lift = lift
                                    )
                                    refractionEffect.build(metrics, lift, maxRefractionPx)
                                } else {
                                    null
                                }
                            }
                            .drawWithContent {
                                val p = collapseProgress().coerceIn(0f, 1f)
                                if (p > 0.26f) return@drawWithContent
                                val lift = if (enableSlidingCapsule && p <= 0.01f) liftAnim.value else 0f
                                val cx = when {
                                    !enableSlidingCapsule -> restCenterX
                                    isScrubbingState.value -> dragCenterXState.floatValue
                                    else -> capsuleCenterAnim.value
                                }
                                val metrics = computeCapsuleMetrics(
                                    centerX = cx,
                                    trackHeightPx = size.height,
                                    tabWidthPx = tabWidthPx,
                                    restInsetPx = restInsetPx,
                                    lift = lift
                                )
                                writeCapsulePath(activeClipPath, metrics)
                                clipPath(path = activeClipPath, clipOp = ClipOp.Intersect) {
                                    val contentScale = 1f + 0.20f * lift
                                    scale(
                                        scaleX = contentScale,
                                        scaleY = contentScale,
                                        pivot = Offset(metrics.centerX, metrics.centerY)
                                    ) {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                            }
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = filledIcons[index],
                                        contentDescription = null,
                                        tint = tokens.pillActiveContent,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .graphicsLayer {
                                                val p = collapseProgress().coerceIn(0f, 1f)
                                                if (index == 0) {
                                                    translationX = homeShiftXPx * p
                                                    translationY = iconRecenterYPx * (p / 0.45f).coerceIn(0f, 1f)
                                                } else {
                                                    alpha = (1f - p / 0.45f).coerceIn(0f, 1f)
                                                }
                                            }
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = tokens.pillActiveContent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.graphicsLayer {
                                            val p = collapseProgress().coerceIn(0f, 1f)
                                            alpha = (1f - p / 0.30f).coerceIn(0f, 1f)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 4) Specular glass rim + Fresnel edge highlights rendered cleanly above active layer
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val p = collapseProgress().coerceIn(0f, 1f)
                                val capsuleAlpha = (1f - p / 0.30f).coerceIn(0f, 1f)
                                if (capsuleAlpha <= 0.005f) return@drawBehind
                                val lift = if (enableSlidingCapsule && p <= 0.01f) liftAnim.value else 0f
                                val cx = when {
                                    !enableSlidingCapsule -> restCenterX
                                    isScrubbingState.value -> dragCenterXState.floatValue
                                    else -> capsuleCenterAnim.value
                                }
                                val metrics = computeCapsuleMetrics(
                                    centerX = cx,
                                    trackHeightPx = size.height,
                                    tabWidthPx = tabWidthPx,
                                    restInsetPx = restInsetPx,
                                    lift = lift
                                )
                                drawLiquidGlassCapsuleRim(
                                    m = metrics,
                                    lift = lift,
                                    alpha = capsuleAlpha,
                                    tokens = tokens,
                                    restBorderPx = restBorderPx,
                                    liftedBorderPx = liftedBorderPx,
                                    innerRimPx = innerRimPx,
                                    innerRimInsetPx = innerRimInsetPx
                                )
                            }
                    )
                }
            }

            // Separate Circular Search Button anchored to the right edge of the shrinking nav capsule
            if (hasSearch) {
                val searchShape = remember { CircleShape }
                val searchInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(DockMetrics.SearchButtonSize)
                        .minimumInteractiveComponentSize()
                        .testTag("bottom_search_button")
                        .graphicsLayer {
                            val p = collapseProgress().coerceIn(0f, 1f)
                            val t = (p / 0.45f).coerceIn(0f, 1f)
                            translationX = -p * shrinkDeltaPx
                            val s = 1f - 0.25f * t // shrinks to 0.75
                            scaleX = s
                            scaleY = s
                            alpha = 1f - t // disappears at p = 0.45
                        }
                        .shadow(
                            elevation = 8.dp,
                            shape = searchShape,
                            ambientColor = trackShadowColor,
                            spotColor = trackShadowColor
                        )
                        .clip(searchShape)
                        .background(tokens.pillBarBackground)
                        .border(1.dp, tokens.pillBarBorder, searchShape)
                        .pointerInput(onSearchClick) {
                            awaitEachGesture {
                                if (collapseProgress() >= 0.45f) return@awaitEachGesture
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var cancelled = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (change == null) {
                                        cancelled = true
                                        break
                                    }
                                    if (!change.pressed) break
                                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                        cancelled = true
                                    }
                                }
                                if (!cancelled && collapseProgress() < 0.45f) {
                                    onSearchClick?.invoke()
                                }
                            }
                        }
                        .clickable(
                            interactionSource = searchInteraction,
                            indication = ripple(bounded = true, color = tokens.accent.copy(alpha = 0.25f)),
                            enabled = false,
                            onClick = {}
                        )
                        .semantics {
                            role = Role.Button
                            contentDescription = "Cari file"
                            onClick(label = "Cari file") {
                                if (collapseProgress() < 0.45f) {
                                    onSearchClick?.invoke()
                                    true
                                } else false
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = tokens.textPrimary,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }
    }
}
