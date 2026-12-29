package com.example.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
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
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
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
    slideYDp = 12.dp,
    startScale = 0.976f,
    durationMs = KgMotion.REVEAL_MS,
    staggerMs = 18L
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
                        durationMillis = KgMotion.durationFor(motionLevel, KgMotion.POPUP_MS),
                        easing = KgMotion.ExpoOut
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
            with(density) { (10.dp * KgMotion.slideScaleFor(motionLevel)).toPx() }
        }
        val entrance = remember { Animatable(if (motionLevel == AppMotionLevel.OFF) 1f else 0f) }
        LaunchedEffect(motionLevel) {
            if (motionLevel == AppMotionLevel.OFF) {
                entrance.snapTo(1f)
            } else {
                entrance.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = KgMotion.durationFor(motionLevel, 200),
                        easing = KgMotion.ExpoOut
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
    modifier: Modifier = Modifier
) {
    val tokens = LocalGlassTokens.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val tabs = NavTab.entries
    val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)

    // Gesture state for Liquid Glass elastic press-and-scrub capsule
    // Separate quick taps (smooth glide) from hold/drag (symmetrical floating lens swell)
    var isFloating by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var hoveredIndex by remember { mutableIntStateOf(selectedIndex) }
    val capsuleOffsetAnim = remember { Animatable(0f) }
    var didInitOffset by remember { mutableStateOf(false) }

    if (!isFloating && hoveredIndex != selectedIndex) {
        hoveredIndex = selectedIndex
    }

    // Read animated values STRICTLY inside graphicsLayer { } lambdas so the bar NEVER recomposes per frame!
    val barScaleState = animateFloatAsState(
        targetValue = if (isFloating && enableSlidingCapsule) 1.02f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        label = "pill_bar_scale"
    )
    val capsuleScaleXState = animateFloatAsState(
        targetValue = if (isFloating && enableSlidingCapsule) 1.15f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "capsule_scale_x"
    )
    val capsuleScaleYState = animateFloatAsState(
        targetValue = if (isFloating && enableSlidingCapsule) 1.32f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "capsule_scale_y"
    )
    val lensAlphaState = animateFloatAsState(
        targetValue = if (isFloating && enableSlidingCapsule) 1f else 0f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "capsule_lens_alpha"
    )

    // Pre-cached shapes & brushes (0 allocations during slide/drag frames!)
    val trackShape = remember { RoundedCornerShape(34.dp) }
    val capsuleShape = remember { RoundedCornerShape(30.dp) }
    val innerRimShape = remember { RoundedCornerShape(28.5.dp) }
    val trackBorder = remember(tokens.pillBarBorder) { BorderStroke(1.dp, tokens.pillBarBorder) }
    val lensFillBrush = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0x12FFFFFF), Color.Transparent, Color(0x0EFFFFFF))
        )
    }
    val lensBorderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0xFAFFFFFF), Color(0x4DFFFFFF), Color(0xE0FFFFFF))
        )
    }
    val innerRimBrush = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0x8CFFFFFF), Color.Transparent, Color(0x47FFFFFF))
        )
    }
    val swellOffsetPx = remember(density) { with(density) { (-1.5).dp.toPx() } }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .height(66.dp)
                .graphicsLayer {
                    val s = barScaleState.value
                    scaleX = s
                    scaleY = s
                }
        ) {
            val innerPaddingPx = remember(density) { with(density) { 5.dp.toPx() } }
            val trackWidthPx = with(density) { maxWidth.toPx() } - innerPaddingPx * 2f
            val tabWidthDp = (maxWidth - 10.dp) / tabs.size
            val tabWidthPx = (trackWidthPx / tabs.size).coerceAtLeast(1f)
            val maxOffsetPx = (trackWidthPx - tabWidthPx).coerceAtLeast(0f)

            // Resting glass track background (separate sibling so floating capsule can pop past BOTH edges)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(
                        elevation = 8.dp,
                        shape = trackShape,
                        ambientColor = Color(0x280E1B3A),
                        spotColor = Color(0x280E1B3A)
                    )
                    .clip(trackShape)
                    .background(tokens.pillBarBackground)
                    .border(trackBorder, trackShape)
            )

            val motionLevel = LocalMotionLevel.current
            val restOffsetPx = selectedIndex * tabWidthPx
            LaunchedEffect(restOffsetPx, enableSlidingCapsule, isFloating, tabWidthPx, motionLevel) {
                if (!didInitOffset || !enableSlidingCapsule || motionLevel == AppMotionLevel.OFF) {
                    capsuleOffsetAnim.snapTo(restOffsetPx)
                    didInitOffset = true
                } else if (!isFloating) {
                    // Single source of truth for silky GSAP Expo/Power tap-only capsule glide
                    capsuleOffsetAnim.animateTo(
                        targetValue = restOffsetPx,
                        animationSpec = if (motionLevel == AppMotionLevel.SMOOTH) {
                            tween(durationMillis = 220, easing = KgMotion.Power3Out)
                        } else {
                            spring(dampingRatio = 0.78f, stiffness = 340f)
                        }
                    )
                }
            }

            // Interactive layer (no clipping so inflated symmetrical Liquid Glass lens floats freely)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp)
                    .pointerInput(enableSlidingCapsule, tabs.size, tabWidthPx, maxOffsetPx) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downX = down.position.x.coerceIn(0f, trackWidthPx)
                            val downIndex = (downX / tabWidthPx).toInt().coerceIn(0, tabs.lastIndex)
                            var movedBeyondSlop = false
                            var activeHover = downIndex
                            var activatedFloat = false

                            // Delay float inflation (~175ms) so normal quick taps never trigger jittery hold swell
                            val holdJob = if (enableSlidingCapsule) {
                                scope.launch {
                                    delay(175L)
                                    if (!activatedFloat) {
                                        activatedFloat = true
                                        isFloating = true
                                        hoveredIndex = downIndex
                                        capsuleOffsetAnim.animateTo(
                                            targetValue = (downIndex * tabWidthPx).coerceIn(0f, maxOffsetPx),
                                            animationSpec = spring(dampingRatio = 0.84f, stiffness = 620f)
                                        )
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            } else null

                            try {
                                var pointerUp = false
                                while (!pointerUp) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (change == null || !change.pressed) {
                                        pointerUp = true
                                        break
                                    }
                                    val moveX = change.position.x.coerceIn(0f, trackWidthPx)
                                    if (!movedBeyondSlop && abs(change.position.x - down.position.x) > touchSlop) {
                                        movedBeyondSlop = true
                                        holdJob?.cancel()
                                        if (enableSlidingCapsule) {
                                            activatedFloat = true
                                            isFloating = true
                                            isDragging = true
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                    if (enableSlidingCapsule && (activatedFloat || movedBeyondSlop)) {
                                        val nextOffset = (moveX - tabWidthPx / 2f).coerceIn(0f, maxOffsetPx)
                                        scope.launch { capsuleOffsetAnim.snapTo(nextOffset) }
                                        val nextHover = (moveX / tabWidthPx).toInt().coerceIn(0, tabs.lastIndex)
                                        if (nextHover != activeHover) {
                                            activeHover = nextHover
                                            hoveredIndex = nextHover
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        if (movedBeyondSlop) {
                                            change.consume()
                                        }
                                    }
                                }
                                holdJob?.cancel()
                                val targetIndex = if (enableSlidingCapsule && movedBeyondSlop) activeHover else downIndex
                                onSelectTab(tabs[targetIndex])
                                // Only animate settle directly when releasing from drag/hold on the SAME tab
                                if (enableSlidingCapsule && activatedFloat && targetIndex == selectedIndex) {
                                    scope.launch {
                                        capsuleOffsetAnim.animateTo(
                                            targetValue = (targetIndex * tabWidthPx).coerceIn(0f, maxOffsetPx),
                                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f)
                                        )
                                    }
                                }
                            } finally {
                                holdJob?.cancel()
                                isFloating = false
                                isDragging = false
                            }
                        }
                    }
            ) {
                // Active / Floating Crystal-Clear Transparent Lens Capsule (100% GPU-only movement & fluid stretch!)
                val isLensActive = isFloating && enableSlidingCapsule
                Box(
                    modifier = Modifier
                        .width(tabWidthDp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val currentX = if (enableSlidingCapsule) capsuleOffsetAnim.value else restOffsetPx
                            val travelFrac = if (enableSlidingCapsule && !isFloating && tabWidthPx > 0f) {
                                (abs(restOffsetPx - currentX) / tabWidthPx).coerceIn(0f, 1f)
                            } else 0f
                            val glideStretchX = 1f + travelFrac * 0.08f
                            val glideCompressY = 1f - travelFrac * 0.03f
                            translationX = currentX
                            scaleX = capsuleScaleXState.value * glideStretchX
                            scaleY = capsuleScaleYState.value * glideCompressY
                            translationY = 0f
                            shadowElevation = 0f
                            shape = capsuleShape
                            clip = true
                        }
                        .background(if (isLensActive) lensFillBrush else tokens.capsuleRestFillBrush)
                        .border(
                            width = if (isLensActive) 1.5.dp else 1.1.dp,
                            brush = if (isLensActive) lensBorderBrush else tokens.capsuleRestBorderBrush,
                            shape = capsuleShape
                        )
                ) {
                    // Thin razor-sharp inner optical edge line (alpha driven purely in GPU layer!)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(1.5.dp)
                            .graphicsLayer {
                                alpha = lensAlphaState.value
                            }
                            .border(
                                width = 0.6.dp,
                                brush = innerRimBrush,
                                shape = innerRimShape
                            )
                    )
                }

                // Tab icons & labels row
                Row(modifier = Modifier.fillMaxSize()) {
                    tabs.forEachIndexed { index, tab ->
                        val visualActiveIndex = if (isFloating && enableSlidingCapsule) hoveredIndex else selectedIndex
                        val isHighlighted = index == visualActiveIndex
                        val contentColor by animateColorAsState(
                            targetValue = if (isHighlighted) Color.White else tokens.pillInactiveContent,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "tab_content_color"
                        )
                        val shouldSwell = isHighlighted && isFloating && !isDragging && enableSlidingCapsule
                        val itemScaleState = animateFloatAsState(
                            targetValue = if (shouldSwell) 1.12f else 1f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                            label = "tab_item_scale"
                        )

                        val icon = when (tab) {
                            NavTab.HOME -> Icons.Rounded.Home
                            NavTab.FILES -> Icons.Rounded.Folder
                            NavTab.SETTINGS -> Icons.Rounded.Settings
                            NavTab.ABOUT -> Icons.Rounded.Info
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("nav_tab_${tab.name.lowercase()}")
                                .semantics {
                                    role = Role.Tab
                                    selected = index == selectedIndex
                                    onClick(label = tab.label) {
                                        onSelectTab(tab)
                                        true
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.graphicsLayer {
                                    val s = itemScaleState.value
                                    scaleX = s
                                    scaleY = s
                                    translationY = if (shouldSwell) swellOffsetPx else 0f
                                }
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = tab.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
