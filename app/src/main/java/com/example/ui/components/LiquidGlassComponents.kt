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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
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
import com.example.data.model.AppThemeMode
import com.example.data.model.NavTab
import com.example.ui.theme.LocalGlassTokens

/**
 * Lightweight, GPU-friendly staggered entrance animation (alpha + gentle vertical slide)
 * designed to stay butter-smooth even on low-end phones.
 */
@Composable
fun Modifier.softEntrance(index: Int = 0): Modifier {
    val progress = remember { Animatable(0f) }
    val density = LocalDensity.current
    val slidePx = with(density) { 12.dp.toPx() }
    LaunchedEffect(Unit) {
        val delayMs = (index.coerceIn(0, 6) * 38L)
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
        )
    }
    return this.graphicsLayer {
        val v = progress.value
        alpha = v
        translationY = (1f - v) * slidePx
    }
}

@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalGlassTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(tokens.orbTop, tokens.orbMid, tokens.orbMid, tokens.orbBottom)
                )
            )
    ) {
        // Lightweight cached radial orbs beneath frosted cards (avoids heavy continuous blur on low-end GPUs)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (tokens.enableBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.graphicsLayer().blur(44.dp)
                    } else Modifier
                )
        ) {
            Box(
                modifier = Modifier
                    .size(280.dp)
                    .offset(x = (-40).dp, y = (-30).dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = if (tokens.isDark) {
                                listOf(Color(0x666E4AFF), Color.Transparent)
                            } else {
                                listOf(Color(0xAA9E86FF), Color.Transparent)
                            }
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(300.dp)
                    .offset(x = 50.dp, y = 40.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = if (tokens.isDark) {
                                listOf(Color(0x662D6BFF), Color.Transparent)
                            } else {
                                listOf(Color(0xAA8BC0FF), Color.Transparent)
                            }
                        )
                    )
            )
        }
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
    val borderBrush = Brush.linearGradient(
        colors = listOf(tokens.cardBorderTop, tokens.cardBorderBottom)
    )
    val shadowColor = if (tokens.isDark) Color(0x44000000) else Color(0x1C3B5199)
    val clickableMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(color = tokens.accent.copy(alpha = 0.25f)),
            onClick = onClick
        )
    } else Modifier

    Box(
        modifier = modifier
            .shadow(
                elevation = if (tokens.enableBlur) 10.dp else 4.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(shape)
            .background(tokens.cardSurface)
            .border(BorderStroke(1.dp, borderBrush), shape)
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
                elevation = 8.dp,
                shape = shape,
                ambientColor = Color(0x1A2D4680),
                spotColor = Color(0x1A2D4680)
            )
            .size(44.dp)
            .clip(shape)
            .background(tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.16f else 0.85f))
            .border(
                1.dp,
                Brush.linearGradient(listOf(tokens.cardBorderTop, tokens.cardBorderBottom)),
                shape
            )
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

        val entrance = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            entrance.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
            )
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
                        scaleX = 0.94f + 0.06f * v
                        scaleY = 0.94f + 0.06f * v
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
        val entrance = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            entrance.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
            )
        }
        Column(
            modifier = modifier
                .widthIn(min = minWidth, max = 264.dp)
                .graphicsLayer {
                    val v = entrance.value
                    alpha = v
                    scaleX = 0.92f + 0.08f * v
                    scaleY = 0.92f + 0.08f * v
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
    val arrowRotation by animateFloatAsState(
        targetValue = if (showThemeMenu) 180f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "theme_dropdown_arrow"
    )
    val pillShape = RoundedCornerShape(22.dp)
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
                            elevation = 8.dp,
                            shape = pillShape,
                            ambientColor = Color(0x1A2D4680),
                            spotColor = Color(0x1A2D4680)
                        )
                        .height(42.dp)
                        .clip(pillShape)
                        .background(tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.18f else 0.88f))
                        .border(
                            1.dp,
                            Brush.linearGradient(listOf(tokens.cardBorderTop, tokens.cardBorderBottom)),
                            pillShape
                        )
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
                            .graphicsLayer { rotationZ = arrowRotation }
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
            modifier = Modifier.weight(1f)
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
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }

    if (!isFloating && hoveredIndex != selectedIndex) {
        hoveredIndex = selectedIndex
    }

    // Whole bar gently lifts slightly while holding the glass capsule
    val barScale by animateFloatAsState(
        targetValue = if (isFloating && enableSlidingCapsule) 1.02f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        label = "pill_bar_scale"
    )

    // Capsule lens expands SYMMETRICALLY past BOTH top and bottom pill track edges (translationY = 0f)
    val capsuleScaleX by animateFloatAsState(
        targetValue = if (isFloating && enableSlidingCapsule) 1.15f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "capsule_scale_x"
    )
    val capsuleScaleY by animateFloatAsState(
        targetValue = if (isFloating && enableSlidingCapsule) 1.32f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "capsule_scale_y"
    )
    val lensAlpha by animateFloatAsState(
        targetValue = if (isFloating && enableSlidingCapsule) 1f else 0f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "capsule_lens_alpha"
    )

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
                    scaleX = barScale
                    scaleY = barScale
                }
        ) {
            val innerPaddingPx = with(density) { 5.dp.toPx() }
            val trackWidthPx = with(density) { maxWidth.toPx() } - innerPaddingPx * 2f
            val tabWidthDp = (maxWidth - 10.dp) / tabs.size
            val tabWidthPx = (trackWidthPx / tabs.size).coerceAtLeast(1f)
            val maxOffsetPx = (trackWidthPx - tabWidthPx).coerceAtLeast(0f)

            // Resting glass track background (separate sibling so floating capsule can pop past BOTH top & bottom edges!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(34.dp),
                        ambientColor = Color(0x300E1B3A),
                        spotColor = Color(0x300E1B3A)
                    )
                    .clip(RoundedCornerShape(34.dp))
                    .background(tokens.pillBarBackground)
                    .border(BorderStroke(1.dp, tokens.pillBarBorder), RoundedCornerShape(34.dp))
            )

            val restOffsetPx = selectedIndex * tabWidthPx
            val targetOffsetPx = when {
                !enableSlidingCapsule -> restOffsetPx
                isFloating -> dragOffsetPx
                else -> restOffsetPx
            }
            val animatedOffsetPx by animateFloatAsState(
                targetValue = targetOffsetPx,
                animationSpec = if (isDragging) {
                    spring(dampingRatio = 0.92f, stiffness = 1200f)
                } else {
                    // Single continuous butter-smooth spring glide on regular taps (no switching stutter!)
                    spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                },
                label = "capsule_offset"
            )
            val currentOffsetPx = if (enableSlidingCapsule) animatedOffsetPx else restOffsetPx

            // Interactive layer (no clipping so inflated symmetrical Liquid Glass lens floats freely past top & bottom!)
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

                            // Delay float inflation briefly (~115ms) so normal quick taps glide smoothly without stutter
                            val holdJob = if (enableSlidingCapsule) {
                                scope.launch {
                                    delay(115L)
                                    if (!activatedFloat) {
                                        activatedFloat = true
                                        isFloating = true
                                        hoveredIndex = downIndex
                                        dragOffsetPx = (downIndex * tabWidthPx).coerceIn(0f, maxOffsetPx)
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
                                        dragOffsetPx = (moveX - tabWidthPx / 2f).coerceIn(0f, maxOffsetPx)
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
                            } finally {
                                holdJob?.cancel()
                                isFloating = false
                                isDragging = false
                            }
                        }
                    }
            ) {
                // Active / Floating Crystal-Clear Transparent Lens Capsule (zero blue, zero fog, zero blur, symmetrical!)
                val capsuleShape = RoundedCornerShape(30.dp)
                val isLensActive = isFloating && enableSlidingCapsule
                Box(
                    modifier = Modifier
                        .offset { IntOffset(currentOffsetPx.roundToInt(), 0) }
                        .width(tabWidthDp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = capsuleScaleX
                            scaleY = capsuleScaleY
                            translationY = 0f
                            // Keep shadowElevation 0f so transparent lens interior stays 100% clear
                            shadowElevation = 0f
                            shape = capsuleShape
                            clip = false
                        }
                        .clip(capsuleShape)
                        .background(
                            if (isLensActive) {
                                // Ultra-clear pure neutral lens interior — crystal sharp with no fog or tint
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x12FFFFFF),
                                        Color.Transparent,
                                        Color(0x0EFFFFFF)
                                    )
                                )
                            } else {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        tokens.pillCapsuleFill,
                                        Color.Transparent,
                                        tokens.pillCapsuleFill
                                    )
                                )
                            }
                        )
                        .border(
                            width = if (isLensActive) 1.5.dp else 1.1.dp,
                            brush = Brush.verticalGradient(
                                colors = if (isLensActive) {
                                    // Sharp optical crystal rim highlight
                                    listOf(
                                        Color(0xFAFFFFFF),
                                        Color(0x4DFFFFFF),
                                        Color(0xE0FFFFFF)
                                    )
                                } else {
                                    listOf(
                                        tokens.pillCapsuleBorder,
                                        Color(0x38FFFFFF),
                                        tokens.pillCapsuleBorder.copy(alpha = 0.78f)
                                    )
                                }
                            ),
                            shape = capsuleShape
                        )
                ) {
                    // Thin razor-sharp inner optical edge line (no foggy haze)
                    if (lensAlpha > 0.02f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(1.5.dp)
                                .border(
                                    width = 0.6.dp,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.55f * lensAlpha),
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.28f * lensAlpha)
                                        )
                                    ),
                                    shape = RoundedCornerShape(28.5.dp)
                                )
                        )
                    }
                }

                // Tab icons & labels row
                Row(modifier = Modifier.fillMaxSize()) {
                    tabs.forEachIndexed { index, tab ->
                        val visualActiveIndex = if (isFloating && enableSlidingCapsule) hoveredIndex else selectedIndex
                        val isHighlighted = index == visualActiveIndex
                        // Bright pure white for active/hovered tab in ALL modes (resting, tap-slide, drag, and float)
                        val contentColor by animateColorAsState(
                            targetValue = if (isHighlighted) Color.White else tokens.pillInactiveContent,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "tab_content_color"
                        )
                        // Slightly enlarge text & icon ONLY while in floating expanded mode ("saat dalam mode mengembang"),
                        // NOT on regular tap/slide ("saat di geser atau di ketuk biasa teksnya sama terang tapi tidak mengembang")!
                        val shouldSwell = isHighlighted && isFloating && !isDragging && enableSlidingCapsule
                        val itemScale by animateFloatAsState(
                            targetValue = if (shouldSwell) 1.12f else 1f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                            label = "tab_item_scale"
                        )
                        val labelShadow = if (isHighlighted && isFloating && enableSlidingCapsule) {
                            Shadow(
                                color = Color.White.copy(alpha = 0.55f),
                                offset = Offset.Zero,
                                blurRadius = 10f
                            )
                        } else null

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
                                    scaleX = itemScale
                                    scaleY = itemScale
                                    translationY = if (shouldSwell) with(density) { (-1.5).dp.toPx() } else 0f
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
                                        fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                                        shadow = labelShadow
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
