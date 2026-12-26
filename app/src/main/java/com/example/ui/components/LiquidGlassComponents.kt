package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.R
import com.example.data.model.NavTab
import com.example.ui.theme.LocalGlassTokens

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
        // Atmospheric glowing liquid orbs beneath frosted cards
        val blurMod = if (tokens.enableBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.blur(56.dp)
        } else Modifier

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(blurMod)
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

@Composable
fun KgTopBar(
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit,
    modifier: Modifier = Modifier,
    showSearchButton: Boolean = false,
    onSearchClick: (() -> Unit)? = null
) {
    val tokens = LocalGlassTokens.current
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
            GlassCircleButton(
                onClick = onToggleDarkMode,
                contentDescription = stringResource(R.string.cd_toggle_theme),
                testTag = "toggle_theme_button"
            ) {
                Icon(
                    imageVector = if (isDarkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = stringResource(R.string.cd_toggle_theme),
                    tint = tokens.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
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
    val tabs = NavTab.entries
    val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)

    // Gesture state for Liquid Glass elastic press-and-scrub capsule
    var isFloating by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var hoveredIndex by remember { mutableIntStateOf(selectedIndex) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }

    // Keep hovered index synced when tab changes externally while not scrubbing
    if (!isFloating && hoveredIndex != selectedIndex) {
        hoveredIndex = selectedIndex
    }

    // Whole bar gently lifts/inflates slightly while holding the glass capsule
    val barScale by animateFloatAsState(
        targetValue = if (isFloating && enableSlidingCapsule) 1.025f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "pill_bar_scale"
    )

    // Capsule lens expands ("mengembang") and lifts while pressed/floating
    val capsuleScaleX by animateFloatAsState(
        targetValue = if (isFloating && enableSlidingCapsule) 1.16f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "capsule_scale_x"
    )
    val capsuleScaleY by animateFloatAsState(
        targetValue = if (isFloating && enableSlidingCapsule) 1.28f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "capsule_scale_y"
    )
    val capsuleLiftPx by animateFloatAsState(
        targetValue = if (isFloating && enableSlidingCapsule) with(density) { (-2.5).dp.toPx() } else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "capsule_lift"
    )
    val lensAlpha by animateFloatAsState(
        targetValue = if (isFloating && enableSlidingCapsule) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "capsule_lens_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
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

            // Resting glass track background (separate sibling so floating capsule can pop past bounds!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(
                        elevation = 18.dp,
                        shape = RoundedCornerShape(34.dp),
                        ambientColor = Color(0x380E1B3A),
                        spotColor = Color(0x380E1B3A)
                    )
                    .clip(RoundedCornerShape(34.dp))
                    .background(tokens.pillBarBackground)
                    .border(BorderStroke(1.dp, tokens.pillBarBorder), RoundedCornerShape(34.dp))
            )

            val restOffsetPx = selectedIndex * tabWidthPx
            val animatedRestOffsetPx by animateFloatAsState(
                targetValue = restOffsetPx,
                animationSpec = spring(
                    dampingRatio = 0.76f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "capsule_rest_offset"
            )
            val animatedDragOffsetPx by animateFloatAsState(
                targetValue = dragOffsetPx,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = 900f
                ),
                label = "capsule_drag_offset"
            )
            val currentOffsetPx = when {
                !enableSlidingCapsule -> restOffsetPx
                isFloating -> animatedDragOffsetPx
                else -> animatedRestOffsetPx
            }

            // Interactive layer (no clipping so inflated Liquid Glass lens floats freely above the pill bar!)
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

                            if (enableSlidingCapsule) {
                                isFloating = true
                                isDragging = false
                                hoveredIndex = downIndex
                                dragOffsetPx = (downX - tabWidthPx / 2f).coerceIn(0f, maxOffsetPx)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }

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
                                    if (abs(change.position.x - down.position.x) > touchSlop) {
                                        movedBeyondSlop = true
                                        if (enableSlidingCapsule) {
                                            isDragging = true
                                        }
                                    }
                                    if (enableSlidingCapsule) {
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
                                val targetIndex = if (enableSlidingCapsule && movedBeyondSlop) activeHover else downIndex
                                onSelectTab(tabs[targetIndex])
                            } finally {
                                isFloating = false
                                isDragging = false
                            }
                        }
                    }
            ) {
                // Active / Floating Crystal-Clear Transparent Lens Capsule (zero blue, zero fog, zero blur)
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
                            translationY = capsuleLiftPx
                            // Keep shadowElevation 0f so transparent lens interior has zero murky grey shadow wash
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
