package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurCircular
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Details
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Exposure
import androidx.compose.material.icons.rounded.FilterBAndW
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.HdrStrong
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tonality
import androidx.compose.material.icons.rounded.Vignette
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.data.editor.ActionTool
import com.example.data.editor.AdjustTool
import com.example.data.editor.AspectRatioPreset
import com.example.data.editor.AutoEnhanceMode
import com.example.data.editor.CropRectF
import com.example.data.editor.ExternalEditorApp
import com.example.data.editor.FilterPreset
import com.example.data.editor.FilterSubTab
import com.example.data.editor.MarkupColorOptions
import com.example.data.editor.MarkupStroke
import com.example.data.editor.MarkupTextItem
import com.example.data.editor.MarkupTool
import com.example.data.editor.PhotoEditProcessor
import com.example.data.editor.PhotoEditState
import com.example.data.editor.PhotoEditorTab
import com.example.data.editor.SkyPreset
import com.example.data.editor.computeStraightenZoomScale
import com.example.data.model.FileEntry
import com.example.data.repository.MediaAndArchiveEngine
import com.example.ui.components.AspectRatioDropdownPill
import com.example.ui.components.EditorBottomTabBar
import com.example.ui.components.EditorColorPaletteRow
import com.example.ui.components.EditorConfirmFooter
import com.example.ui.components.EditorQuickCircleIcon
import com.example.ui.components.EditorRulerSlider
import com.example.ui.components.EditorToolTile
import com.example.ui.components.PhotoEditorPalette
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private sealed interface ActiveSliderSubMode {
    data object Straighten : ActiveSliderSubMode
    data class Perspective(val isVertical: Boolean) : ActiveSliderSubMode
    data class Adjust(val tool: AdjustTool) : ActiveSliderSubMode
    data class Action(val tool: ActionTool) : ActiveSliderSubMode
}

private enum class CropHandle {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
}

@Composable
fun PhotoEditorScreen(
    entry: FileEntry,
    primaryStorageRoot: File,
    onBack: () -> Unit,
    onSavedFile: (File) -> Unit,
    onOpenExternalEditor: (FileEntry) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var editState by remember { mutableStateOf(PhotoEditState()) }
    var undoStack by remember { mutableStateOf<List<PhotoEditState>>(emptyList()) }

    var activeTab by remember { mutableStateOf(PhotoEditorTab.AUTO) }
    var filterSubTab by remember { mutableStateOf(FilterSubTab.FILTERS) }
    var activeSliderMode by remember { mutableStateOf<ActiveSliderSubMode?>(null) }
    var snapshotBeforeSlider by remember { mutableStateOf<PhotoEditState?>(null) }

    var activeMarkupTool by remember { mutableStateOf<MarkupTool?>(null) }
    var selectedMarkupColor by remember { mutableIntStateOf(MarkupColorOptions[2]) } // Merah default
    var activeStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var nextMarkupId by remember { mutableLongStateOf(1L) }
    var showAddTextDialog by remember { mutableStateOf(false) }
    var pendingTextInput by remember { mutableStateOf("") }

    var externalEditors by remember { mutableStateOf<List<ExternalEditorApp>>(emptyList()) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isDraggingCrop by remember { mutableStateOf(false) }

    var previewBoxW by remember { mutableFloatStateOf(1f) }
    var previewBoxH by remember { mutableFloatStateOf(1f) }

    fun pushUndo(previous: PhotoEditState) {
        undoStack = (undoStack + previous).takeLast(15)
    }

    fun updateState(recordUndo: Boolean = true, transform: (PhotoEditState) -> PhotoEditState) {
        val current = editState
        val next = transform(current)
        if (next != current) {
            if (recordUndo) pushUndo(current)
            editState = next
        }
    }

    fun openSliderMode(mode: ActiveSliderSubMode) {
        snapshotBeforeSlider = editState
        activeSliderMode = mode
    }

    fun confirmSliderMode() {
        val prev = snapshotBeforeSlider
        if (prev != null && prev != editState) {
            pushUndo(prev)
        }
        snapshotBeforeSlider = null
        activeSliderMode = null
    }

    fun cancelSliderMode() {
        snapshotBeforeSlider?.let { editState = it }
        snapshotBeforeSlider = null
        activeSliderMode = null
    }

    fun handleBackPress() {
        when {
            activeSliderMode != null -> cancelSliderMode()
            activeMarkupTool != null && activeTab == PhotoEditorTab.MARKUP -> activeMarkupTool = null
            editState.isModified -> showDiscardDialog = true
            else -> onBack()
        }
    }

    BackHandler(onBack = ::handleBackPress)

    LaunchedEffect(entry.id) {
        PhotoEditProcessor.loadPreviewBitmap(context, entry)
            .onSuccess { sourceBitmap = it }
            .onFailure { onMessage(it.localizedMessage ?: "Gagal membuka foto") }
        externalEditors = PhotoEditProcessor.queryExternalImageEditors(context)
    }

    DisposableEffect(Unit) {
        onDispose {
            sourceBitmap?.recycle()
            sourceBitmap = null
        }
    }

    // Smooth 3D flip & monotonic 90-degree rotation animations (zero stiff snapping)
    val flipAnimY = remember { Animatable(0f) }
    val flipAnimX = remember { Animatable(0f) }
    val rotateTurnsAnim = remember { Animatable(0f) }
    var lastFlipH by remember { mutableStateOf(false) }
    var lastFlipV by remember { mutableStateOf(false) }
    var lastQuarterTurns by remember { mutableIntStateOf(0) }
    var continuousQuarterTurns by remember { mutableIntStateOf(0) }

    LaunchedEffect(editState.flipHorizontal) {
        if (editState.flipHorizontal != lastFlipH) {
            lastFlipH = editState.flipHorizontal
            val targetDeg = if (editState.flipHorizontal) 180f else 0f
            flipAnimY.animateTo(
                targetValue = targetDeg,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 200f),
                initialVelocity = flipAnimY.velocity
            )
        }
    }

    LaunchedEffect(editState.flipVertical) {
        if (editState.flipVertical != lastFlipV) {
            lastFlipV = editState.flipVertical
            val targetDeg = if (editState.flipVertical) 180f else 0f
            flipAnimX.animateTo(
                targetValue = targetDeg,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 200f),
                initialVelocity = flipAnimX.velocity
            )
        }
    }

    LaunchedEffect(editState.quarterTurns) {
        val current = ((editState.quarterTurns % 4) + 4) % 4
        if (current != lastQuarterTurns) {
            var delta = current - lastQuarterTurns
            if (delta < -2) delta += 4
            if (delta > 2) delta -= 4
            lastQuarterTurns = current
            continuousQuarterTurns += delta
            rotateTurnsAnim.animateTo(
                targetValue = continuousQuarterTurns * 90f,
                animationSpec = spring(dampingRatio = 0.80f, stiffness = 210f),
                initialVelocity = rotateTurnsAnim.velocity
            )
        }
    }

    // GPU ColorFilter for locked 60fps preview while dragging sliders
    val previewColorFilter = remember(
        editState.autoMode,
        editState.adjustments,
        editState.actions,
        editState.filter,
        editState.filterStrength
    ) {
        ColorFilter.colorMatrix(ColorMatrix(editState.buildColorMatrix().array))
    }

    // Apply aspect ratio preset cleanly to cropRect
    fun applyAspectRatio(preset: AspectRatioPreset) {
        val bmp = sourceBitmap ?: run {
            updateState { it.copy(aspectRatio = preset) }
            return
        }
        val rotated = editState.quarterTurns % 2 != 0
        val imgW = if (rotated) bmp.height.toFloat() else bmp.width.toFloat()
        val imgH = if (rotated) bmp.width.toFloat() else bmp.height.toFloat()
        val imgRatio = (imgW / imgH.coerceAtLeast(1f))
        val targetRatio = when (preset.ratio) {
            null -> null
            -1f -> imgRatio
            else -> preset.ratio
        }
        if (targetRatio == null) {
            updateState { it.copy(aspectRatio = preset) }
            return
        }
        val newRect = if (targetRatio > imgRatio) {
            val hFrac = (imgRatio / targetRatio).coerceIn(0.1f, 1f)
            val top = (1f - hFrac) / 2f
            CropRectF(left = 0f, top = top, right = 1f, bottom = top + hFrac)
        } else {
            val wFrac = (targetRatio / imgRatio).coerceIn(0.1f, 1f)
            val left = (1f - wFrac) / 2f
            CropRectF(left = left, top = 0f, right = left + wFrac, bottom = 1f)
        }
        updateState { it.copy(aspectRatio = preset, cropRect = newRect) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PhotoEditorPalette.CanvasBackdropBrush)
            .drawBehind {
                // Soft ambient midnight-indigo & cyan studio glows (subtle so photo colors stay true)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x285F7CFF), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.08f),
                        radius = size.maxDimension * 0.45f
                    ),
                    radius = size.maxDimension * 0.45f,
                    center = Offset(size.width * 0.12f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x2047C5FF), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.62f),
                        radius = size.maxDimension * 0.40f
                    ),
                    radius = size.maxDimension * 0.40f,
                    center = Offset(size.width * 0.88f, size.height * 0.62f)
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // TOP FLOATING LIQUID GLASS CAPSULE (hidden during slider confirmation mode)
        if (activeSliderMode == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xA6141F3A))
                    .border(1.dp, PhotoEditorPalette.GlassRimBrush, RoundedCornerShape(26.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = ::handleBackPress,
                        modifier = Modifier.testTag("photo_editor_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup editor",
                            tint = PhotoEditorPalette.TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "KG Studio",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp
                        ),
                        color = PhotoEditorPalette.TextPrimary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (undoStack.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                val prev = undoStack.last()
                                undoStack = undoStack.dropLast(1)
                                editState = prev
                            },
                            modifier = Modifier.testTag("photo_editor_undo_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Urungkan",
                                tint = PhotoEditorPalette.AccentCyan,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (!isSaving && sourceBitmap != null) {
                                    PhotoEditorPalette.AccentGradient
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(PhotoEditorPalette.SurfaceDark, PhotoEditorPalette.SurfaceDark)
                                    )
                                }
                            )
                            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(50))
                            .clickable(enabled = !isSaving && sourceBitmap != null) {
                                if (!isSaving && sourceBitmap != null) {
                                    isSaving = true
                                    scope.launch {
                                        val outDir = MediaAndArchiveEngine.defaultOutputDirFor(entry, primaryStorageRoot)
                                        PhotoEditProcessor.saveEditedImage(
                                            context = context,
                                            entry = entry,
                                            state = editState,
                                            outputDir = outDir
                                        ).onSuccess { saved ->
                                            isSaving = false
                                            onSavedFile(saved)
                                        }.onFailure { err ->
                                            isSaving = false
                                            onMessage(err.localizedMessage ?: "Gagal menyimpan hasil edit")
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 18.dp)
                            .testTag("photo_editor_save_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text(
                                text = "Simpan",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("photo_editor_more_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Menu lainnya",
                                tint = PhotoEditorPalette.TextPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            modifier = Modifier
                                .background(PhotoEditorPalette.SurfaceElevated)
                                .border(1.dp, PhotoEditorPalette.BorderGlass, RoundedCornerShape(12.dp))
                        ) {
                            DropdownMenuItem(
                                text = { Text("Reset semua perubahan", color = PhotoEditorPalette.TextPrimary) },
                                enabled = editState.isModified,
                                onClick = {
                                    showOverflowMenu = false
                                    pushUndo(editState)
                                    editState = PhotoEditState()
                                    activeMarkupTool = null
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Buka di aplikasi lain", color = PhotoEditorPalette.TextPrimary) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenExternalEditor(entry)
                                }
                            )
                        }
                    }
                }
            }
        } else {
            Spacer(Modifier.height(10.dp))
        }

        // UNIFIED CENTERED FLOATING GLASS QUICK-ACTION DOCK above the photo
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x99131D38))
                    .border(1.dp, PhotoEditorPalette.BorderGlass, RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (activeSliderMode == null) {
                    EditorQuickCircleIcon(
                        icon = Icons.Rounded.Straighten,
                        contentDescription = "Luruskan foto",
                        active = editState.straightenDegrees != 0f,
                        onClick = { openSliderMode(ActiveSliderSubMode.Straighten) }
                    )
                }
                AspectRatioDropdownPill(
                    selected = editState.aspectRatio,
                    onSelect = ::applyAspectRatio
                )
                EditorQuickCircleIcon(
                    icon = Icons.Rounded.Flip,
                    contentDescription = "Cerminkan horizontal",
                    active = editState.flipHorizontal,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        updateState { it.copy(flipHorizontal = !it.flipHorizontal) }
                    }
                )
                EditorQuickCircleIcon(
                    icon = Icons.Rounded.RotateRight,
                    contentDescription = "Putar 90 derajat",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        updateState { it.copy(quarterTurns = (it.quarterTurns + 1) % 4) }
                    }
                )
                if (activeSliderMode == ActiveSliderSubMode.Straighten) {
                    EditorQuickCircleIcon(
                        icon = Icons.Rounded.CropFree,
                        contentDescription = "Perspektif",
                        active = editState.perspectiveX != 0f || editState.perspectiveY != 0f,
                        onClick = { openSliderMode(ActiveSliderSubMode.Perspective(isVertical = true)) }
                    )
                }
            }
        }

        // CENTRAL PHOTO PREVIEW CANVAS with white corner crop handles + live effects + markup
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 12.dp)
                .onSizeChanged {
                    previewBoxW = it.width.toFloat().coerceAtLeast(1f)
                    previewBoxH = it.height.toFloat().coerceAtLeast(1f)
                },
            contentAlignment = Alignment.Center
        ) {
            val bmp = sourceBitmap
            if (bmp == null) {
                CircularProgressIndicator(color = PhotoEditorPalette.ConfirmBlue)
            } else {
                val rotated = editState.quarterTurns % 2 != 0
                val imgW = if (rotated) bmp.height.toFloat() else bmp.width.toFloat()
                val imgH = if (rotated) bmp.width.toFloat() else bmp.height.toFloat()
                val imgRatio = imgW / imgH.coerceAtLeast(1f)
                val boxRatio = previewBoxW / previewBoxH.coerceAtLeast(1f)

                val displayW = if (imgRatio > boxRatio) previewBoxW else previewBoxH * imgRatio
                val displayH = if (imgRatio > boxRatio) previewBoxW / imgRatio else previewBoxH
                val displayWDp by animateDpAsState(
                    targetValue = with(density) { displayW.toDp() },
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 240f),
                    label = "editor_display_w"
                )
                val displayHDp by animateDpAsState(
                    targetValue = with(density) { displayH.toDp() },
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 240f),
                    label = "editor_display_h"
                )
                val latestDisplayW by rememberUpdatedState(displayW)
                val latestDisplayH by rememberUpdatedState(displayH)

                val straightenZoom = computeStraightenZoomScale(editState.straightenDegrees, displayW, displayH)
                val showGrid = isDraggingCrop ||
                    activeSliderMode is ActiveSliderSubMode.Straighten ||
                    activeSliderMode is ActiveSliderSubMode.Perspective

                Box(
                    modifier = Modifier
                        .size(displayWDp, displayHDp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0A0F1F))
                        .border(1.dp, Color(0x28CBE2FF), RoundedCornerShape(14.dp))
                ) {
                    // Main photo layer with silky 3D flip, smooth rotation & instant GPU ColorMatrix
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Pratinjau edit foto",
                        contentScale = ContentScale.Fit,
                        colorFilter = previewColorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val yDeg = flipAnimY.value
                                val xDeg = flipAnimX.value
                                val flipYRad = yDeg * (PI.toFloat() / 180f)
                                val flipXRad = xDeg * (PI.toFloat() / 180f)
                                val midFlip = max(abs(sin(flipYRad)), abs(sin(flipXRad)))
                                val depthZoom = 1f - 0.12f * midFlip
                                val perspZoomX = 1f + abs(editState.perspectiveX) * 0.004f
                                val perspZoomY = 1f + abs(editState.perspectiveY) * 0.004f
                                val baseRotDelta = rotateTurnsAnim.value - (editState.quarterTurns * 90f)
                                val spinMid = abs(sin((baseRotDelta * PI.toFloat()) / 180f))
                                val spinCushion = 1f - 0.08f * spinMid
                                scaleX = straightenZoom * perspZoomX * spinCushion * depthZoom
                                scaleY = straightenZoom * perspZoomY * spinCushion * depthZoom
                                rotationZ = rotateTurnsAnim.value + editState.straightenDegrees
                                rotationY = yDeg - editState.perspectiveX * 0.55f
                                rotationX = xDeg + editState.perspectiveY * 0.55f
                                cameraDistance = 16f * density.density
                            }
                    )

                    // Live spatial overlays (portrait light, sky style tint, vignette, portrait blur hint)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val portraitLight = editState.getAdjust(AdjustTool.PORTRAIT_LIGHT) / 100f
                        if (portraitLight > 0.01f) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFFF8EC).copy(alpha = (portraitLight * 0.34f).coerceIn(0f, 0.38f)),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width / 2f, size.height * 0.42f),
                                    radius = max(size.width, size.height) * 0.52f
                                )
                            )
                        }

                        val skyColor = editState.skyPreset.topColor
                        if (skyColor != null && editState.skyPreset.intensity > 0f) {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        skyColor.copy(alpha = editState.skyPreset.intensity),
                                        Color.Transparent
                                    ),
                                    startY = 0f,
                                    endY = size.height * 0.65f
                                ),
                                size = Size(size.width, size.height * 0.65f)
                            )
                        }

                        val vignette = editState.getAdjust(AdjustTool.VIGNETTE) / 100f
                        if (vignette > 0.01f) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = (vignette * 0.78f).coerceIn(0f, 0.85f))
                                    ),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = max(size.width, size.height) * 0.68f
                                )
                            )
                        }

                        val portraitBlur = editState.getAction(ActionTool.PORTRAIT_BLUR) / 100f
                        if (portraitBlur > 0.02f) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = portraitBlur * 0.22f)
                                    ),
                                    center = Offset(size.width / 2f, size.height * 0.48f),
                                    radius = min(size.width, size.height) * 0.52f
                                )
                            )
                        }

                        // Saved Markup strokes preview
                        editState.strokes.forEach { stroke ->
                            if (stroke.points.isEmpty()) return@forEach
                            val path = Path().apply {
                                val p0 = stroke.points.first()
                                moveTo(p0.x * size.width, p0.y * size.height)
                                for (i in 1 until stroke.points.size) {
                                    val pt = stroke.points[i]
                                    lineTo(pt.x * size.width, pt.y * size.height)
                                }
                            }
                            val strokeW = (stroke.widthFraction * min(size.width, size.height)).coerceAtLeast(3f)
                            val strokeColor = when (stroke.tool) {
                                MarkupTool.HIGHLIGHTER -> Color(stroke.colorArgb).copy(alpha = 0.45f)
                                MarkupTool.BLUR_MOSAIC -> Color(0xCC9CA3AF)
                                else -> Color(stroke.colorArgb)
                            }
                            drawPath(
                                path = path,
                                color = strokeColor,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        // Active stroke currently being drawn
                        if (activeStrokePoints.isNotEmpty() && activeMarkupTool != null) {
                            val path = Path().apply {
                                moveTo(activeStrokePoints.first().x * size.width, activeStrokePoints.first().y * size.height)
                                for (i in 1 until activeStrokePoints.size) {
                                    lineTo(activeStrokePoints[i].x * size.width, activeStrokePoints[i].y * size.height)
                                }
                            }
                            val wFrac = when (activeMarkupTool) {
                                MarkupTool.HIGHLIGHTER -> 0.042f
                                MarkupTool.BLUR_MOSAIC -> 0.068f
                                else -> 0.012f
                            }
                            val color = when (activeMarkupTool) {
                                MarkupTool.HIGHLIGHTER -> Color(selectedMarkupColor).copy(alpha = 0.45f)
                                MarkupTool.BLUR_MOSAIC -> Color(0xCC9CA3AF)
                                else -> Color(selectedMarkupColor)
                            }
                            drawPath(
                                path = path,
                                color = color,
                                style = Stroke(
                                    width = (wFrac * min(size.width, size.height)).coerceAtLeast(4f),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }

                    // Draggable Markup Text items
                    editState.textItems.forEach { item ->
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (item.xFraction * displayW - 90f).roundToInt(),
                                        (item.yFraction * displayH - 28f).roundToInt()
                                    )
                                }
                                .pointerInput(item.id) {
                                    detectDragGestures(
                                        onDragStart = { pushUndo(editState) },
                                        onDrag = { change, drag ->
                                            change.consume()
                                            val w = latestDisplayW.coerceAtLeast(1f)
                                            val h = latestDisplayH.coerceAtLeast(1f)
                                            val dx = drag.x / w
                                            val dy = drag.y / h
                                            updateState(recordUndo = false) { st ->
                                                st.copy(
                                                    textItems = st.textItems.map { ti ->
                                                        if (ti.id == item.id) {
                                                            ti.copy(
                                                                xFraction = (ti.xFraction + dx).coerceIn(0.08f, 0.92f),
                                                                yFraction = (ti.yFraction + dy).coerceIn(0.08f, 0.92f)
                                                            )
                                                        } else ti
                                                    }
                                                )
                                            }
                                        }
                                    )
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = item.text,
                                color = Color(item.colorArgb),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Interactive Markup drawing surface
                    val currentMarkupTool = activeMarkupTool
                    val latestMarkupTool by rememberUpdatedState(currentMarkupTool)
                    val latestMarkupColor by rememberUpdatedState(selectedMarkupColor)
                    if (activeTab == PhotoEditorTab.MARKUP && currentMarkupTool != null && currentMarkupTool != MarkupTool.TEXT) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val w = latestDisplayW.coerceAtLeast(1f)
                                            val h = latestDisplayH.coerceAtLeast(1f)
                                            val nx = (start.x / w).coerceIn(0f, 1f)
                                            val ny = (start.y / h).coerceIn(0f, 1f)
                                            activeStrokePoints = listOf(Offset(nx, ny))
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val w = latestDisplayW.coerceAtLeast(1f)
                                            val h = latestDisplayH.coerceAtLeast(1f)
                                            val nx = (change.position.x / w).coerceIn(0f, 1f)
                                            val ny = (change.position.y / h).coerceIn(0f, 1f)
                                            activeStrokePoints = activeStrokePoints + Offset(nx, ny)
                                        },
                                        onDragEnd = {
                                            val tool = latestMarkupTool
                                            if (tool != null && activeStrokePoints.isNotEmpty()) {
                                                val wFrac = when (tool) {
                                                    MarkupTool.HIGHLIGHTER -> 0.042f
                                                    MarkupTool.BLUR_MOSAIC -> 0.068f
                                                    else -> 0.012f
                                                }
                                                val newStroke = MarkupStroke(
                                                    id = nextMarkupId++,
                                                    tool = tool,
                                                    points = activeStrokePoints,
                                                    colorArgb = latestMarkupColor,
                                                    widthFraction = wFrac
                                                )
                                                updateState { it.copy(strokes = it.strokes + newStroke) }
                                            }
                                            activeStrokePoints = emptyList()
                                        },
                                        onDragCancel = { activeStrokePoints = emptyList() }
                                    )
                                }
                        )
                    }

                    // White L-shaped Crop Corner Frame & drag handles (Screenshots 2-11)
                    if (activeTab != PhotoEditorTab.MARKUP || activeMarkupTool == null) {
                        val cr = editState.cropRect
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val l = cr.left * size.width
                            val t = cr.top * size.height
                            val r = cr.right * size.width
                            val b = cr.bottom * size.height

                            // Subtle mask outside crop box
                            val dim = Color(0x99000000)
                            if (t > 0f) drawRect(dim, Offset.Zero, Size(size.width, t))
                            if (b < size.height) drawRect(dim, Offset(0f, b), Size(size.width, size.height - b))
                            if (l > 0f) drawRect(dim, Offset(0f, t), Size(l, b - t))
                            if (r < size.width) drawRect(dim, Offset(r, t), Size(size.width - r, b - t))

                            // Rule-of-thirds grid while dragging/straightening
                            if (showGrid) {
                                val gridColor = Color(0x70FFFFFF)
                                val gw = (r - l) / 3f
                                val gh = (b - t) / 3f
                                drawLine(gridColor, Offset(l + gw, t), Offset(l + gw, b), 1.dp.toPx())
                                drawLine(gridColor, Offset(l + gw * 2f, t), Offset(l + gw * 2f, b), 1.dp.toPx())
                                drawLine(gridColor, Offset(l, t + gh), Offset(r, t + gh), 1.dp.toPx())
                                drawLine(gridColor, Offset(l, t + gh * 2f), Offset(r, t + gh * 2f), 1.dp.toPx())
                            }

                            // Luminous KG Studio L-shaped corner handles
                            val arm = 22.dp.toPx().coerceAtMost(min(r - l, b - t) * 0.35f)
                            val strokeW = 3.2.dp.toPx()
                            val c = if (isDraggingCrop) PhotoEditorPalette.AccentCyan else Color(0xF0EAF4FF)
                            // Top-Left
                            drawLine(c, Offset(l, t), Offset(l + arm, t), strokeW, StrokeCap.Round)
                            drawLine(c, Offset(l, t), Offset(l, t + arm), strokeW, StrokeCap.Round)
                            // Top-Right
                            drawLine(c, Offset(r, t), Offset(r - arm, t), strokeW, StrokeCap.Round)
                            drawLine(c, Offset(r, t), Offset(r, t + arm), strokeW, StrokeCap.Round)
                            // Bottom-Left
                            drawLine(c, Offset(l, b), Offset(l + arm, b), strokeW, StrokeCap.Round)
                            drawLine(c, Offset(l, b), Offset(l, b - arm), strokeW, StrokeCap.Round)
                            // Bottom-Right
                            drawLine(c, Offset(r, b), Offset(r - arm, b), strokeW, StrokeCap.Round)
                            drawLine(c, Offset(r, b), Offset(r, b - arm), strokeW, StrokeCap.Round)
                        }

                        // Invisible touch targets for dragging the 4 crop corners
                        if (activeTab == PhotoEditorTab.CROP || activeSliderMode == null) {
                            val handleSize = 48.dp
                            val halfPx = with(density) { (handleSize / 2).toPx() }
                            listOf(
                                CropHandle.TOP_LEFT to Offset(cr.left * displayW, cr.top * displayH),
                                CropHandle.TOP_RIGHT to Offset(cr.right * displayW, cr.top * displayH),
                                CropHandle.BOTTOM_LEFT to Offset(cr.left * displayW, cr.bottom * displayH),
                                CropHandle.BOTTOM_RIGHT to Offset(cr.right * displayW, cr.bottom * displayH)
                            ).forEach { (handle, pos) ->
                                Box(
                                    modifier = Modifier
                                        .offset { IntOffset((pos.x - halfPx).roundToInt(), (pos.y - halfPx).roundToInt()) }
                                        .size(handleSize)
                                        .pointerInput(handle) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    pushUndo(editState)
                                                    isDraggingCrop = true
                                                },
                                                onDragEnd = { isDraggingCrop = false },
                                                onDragCancel = { isDraggingCrop = false },
                                                onDrag = { change, drag ->
                                                    change.consume()
                                                    val w = latestDisplayW.coerceAtLeast(1f)
                                                    val h = latestDisplayH.coerceAtLeast(1f)
                                                    val dx = drag.x / w
                                                    val dy = drag.y / h
                                                    val cur = editState.cropRect
                                                    val minGap = 0.16f
                                                    val updated = when (handle) {
                                                        CropHandle.TOP_LEFT -> cur.copy(
                                                            left = (cur.left + dx).coerceIn(0f, cur.right - minGap),
                                                            top = (cur.top + dy).coerceIn(0f, cur.bottom - minGap)
                                                        )
                                                        CropHandle.TOP_RIGHT -> cur.copy(
                                                            right = (cur.right + dx).coerceIn(cur.left + minGap, 1f),
                                                            top = (cur.top + dy).coerceIn(0f, cur.bottom - minGap)
                                                        )
                                                        CropHandle.BOTTOM_LEFT -> cur.copy(
                                                            left = (cur.left + dx).coerceIn(0f, cur.right - minGap),
                                                            bottom = (cur.bottom + dy).coerceIn(cur.top + minGap, 1f)
                                                        )
                                                        CropHandle.BOTTOM_RIGHT -> cur.copy(
                                                            right = (cur.right + dx).coerceIn(cur.left + minGap, 1f),
                                                            bottom = (cur.bottom + dy).coerceIn(cur.top + minGap, 1f)
                                                        )
                                                    }
                                                    editState = editState.copy(
                                                        cropRect = updated,
                                                        aspectRatio = AspectRatioPreset.FREE
                                                    )
                                                }
                                            )
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }

        // BOTTOM CONTROLS DECK inside rounded Liquid Glass Studio sheet
        val subMode = activeSliderMode
        val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        if (subMode != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(sheetShape)
                    .background(PhotoEditorPalette.GlassSheet)
                    .border(1.dp, PhotoEditorPalette.GlassRimBrush, sheetShape)
                    .padding(top = 14.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (subMode) {
                    ActiveSliderSubMode.Straighten -> {
                        EditorRulerSlider(
                            value = editState.straightenDegrees,
                            minValue = -45f,
                            maxValue = 45f,
                            onValueChange = { deg -> editState = editState.copy(straightenDegrees = deg) },
                            formatValue = { "${it.roundToInt()}°" }
                        )
                        EditorConfirmFooter(
                            title = "Pembingkaian",
                            onCancel = ::cancelSliderMode,
                            onConfirm = ::confirmSliderMode
                        )
                    }
                    is ActiveSliderSubMode.Perspective -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(true to "Vertikal", false to "Horizontal").forEach { (isVert, label) ->
                                val active = subMode.isVertical == isVert
                                Text(
                                    text = label,
                                    color = if (active) PhotoEditorPalette.ConfirmBlue else PhotoEditorPalette.TextMuted,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (active) PhotoEditorPalette.ConfirmBlue.copy(alpha = 0.16f) else Color.Transparent)
                                        .clickable { activeSliderMode = ActiveSliderSubMode.Perspective(isVert) }
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                        val currentVal = if (subMode.isVertical) editState.perspectiveY else editState.perspectiveX
                        EditorRulerSlider(
                            value = currentVal,
                            minValue = -30f,
                            maxValue = 30f,
                            onValueChange = { v ->
                                editState = if (subMode.isVertical) {
                                    editState.copy(perspectiveY = v)
                                } else {
                                    editState.copy(perspectiveX = v)
                                }
                            },
                            formatValue = { it.roundToInt().toString() }
                        )
                        EditorConfirmFooter(
                            title = "Perspektif",
                            onCancel = ::cancelSliderMode,
                            onConfirm = ::confirmSliderMode
                        )
                    }
                    is ActiveSliderSubMode.Adjust -> {
                        val tool = subMode.tool
                        EditorRulerSlider(
                            value = editState.getAdjust(tool).toFloat(),
                            minValue = tool.minValue.toFloat(),
                            maxValue = tool.maxValue.toFloat(),
                            onValueChange = { v ->
                                editState = editState.copy(
                                    adjustments = editState.adjustments + (tool to v.roundToInt())
                                )
                            }
                        )
                        EditorConfirmFooter(
                            title = tool.label,
                            onCancel = ::cancelSliderMode,
                            onConfirm = ::confirmSliderMode
                        )
                    }
                    is ActiveSliderSubMode.Action -> {
                        val tool = subMode.tool
                        EditorRulerSlider(
                            value = editState.getAction(tool).toFloat(),
                            minValue = tool.minValue.toFloat(),
                            maxValue = tool.maxValue.toFloat(),
                            onValueChange = { v ->
                                editState = editState.copy(
                                    actions = editState.actions + (tool to v.roundToInt())
                                )
                            }
                        )
                        EditorConfirmFooter(
                            title = tool.label,
                            onCancel = ::cancelSliderMode,
                            onConfirm = ::confirmSliderMode
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(sheetShape)
                    .background(PhotoEditorPalette.GlassSheet)
                    .border(1.dp, PhotoEditorPalette.GlassRimBrush, sheetShape)
                    .padding(top = 12.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        (fadeIn(tween(220)) +
                            slideInVertically(tween(240)) { it / 6 } +
                            scaleIn(tween(220), initialScale = 0.96f)) togetherWith
                            (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.98f))
                    },
                    label = "editor_tab_tools"
                ) { tab ->
                    when (tab) {
                        PhotoEditorTab.AUTO -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AutoEnhanceMode.entries.forEach { mode ->
                                    val selected = editState.autoMode == mode
                                    val thumbFilter = remember(mode) {
                                        ColorFilter.colorMatrix(
                                            ColorMatrix(PhotoEditState(autoMode = mode).buildColorMatrix().array)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(width = 112.dp, height = 66.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(PhotoEditorPalette.SurfaceDark)
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) PhotoEditorPalette.ConfirmBlue else PhotoEditorPalette.BorderSubtle,
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .clickable { updateState { it.copy(autoMode = mode) } }
                                            .testTag("editor_auto_${mode.name.lowercase()}"),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        sourceBitmap?.let { bmp ->
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = mode.label,
                                                contentScale = ContentScale.Crop,
                                                colorFilter = thumbFilter,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color.Transparent, Color(0xCC000000))
                                                    )
                                                )
                                                .padding(vertical = 5.dp, horizontal = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = mode.label,
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        PhotoEditorTab.CROP -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                EditorToolTile(
                                    label = "Pangkas",
                                    icon = Icons.Rounded.Crop,
                                    isActive = !editState.cropRect.isFull,
                                    onClick = { updateState { it.copy(cropRect = CropRectF(), aspectRatio = AspectRatioPreset.FREE) } }
                                )
                                EditorToolTile(
                                    label = "Luruskan",
                                    icon = Icons.Rounded.Straighten,
                                    hasValue = editState.straightenDegrees != 0f,
                                    onClick = { openSliderMode(ActiveSliderSubMode.Straighten) }
                                )
                                EditorToolTile(
                                    label = "Putar",
                                    icon = Icons.Rounded.RotateRight,
                                    hasValue = editState.quarterTurns % 4 != 0,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        updateState { it.copy(quarterTurns = (it.quarterTurns + 1) % 4) }
                                    }
                                )
                                EditorToolTile(
                                    label = "Perspektif",
                                    icon = Icons.Rounded.CropFree,
                                    hasValue = editState.perspectiveX != 0f || editState.perspectiveY != 0f,
                                    onClick = { openSliderMode(ActiveSliderSubMode.Perspective(isVertical = true)) }
                                )
                                EditorToolTile(
                                    label = "Cerminkan",
                                    icon = Icons.Rounded.Flip,
                                    hasValue = editState.flipHorizontal,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        updateState { it.copy(flipHorizontal = !it.flipHorizontal) }
                                    }
                                )
                            }
                        }

                        PhotoEditorTab.ADJUST -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                AdjustTool.entries.forEach { tool ->
                                    val icon = when (tool) {
                                        AdjustTool.PORTRAIT_LIGHT -> Icons.Rounded.Portrait
                                        AdjustTool.BRIGHTNESS -> Icons.Rounded.Brightness6
                                        AdjustTool.CONTRAST -> Icons.Rounded.Contrast
                                        AdjustTool.HDR -> Icons.Rounded.HdrStrong
                                        AdjustTool.WHITE_POINT -> Icons.Rounded.BrightnessMedium
                                        AdjustTool.HIGHLIGHTS -> Icons.Rounded.WbSunny
                                        AdjustTool.SHADOWS -> Icons.Rounded.Tonality
                                        AdjustTool.BLACK_POINT -> Icons.Rounded.BrightnessLow
                                        AdjustTool.SATURATION -> Icons.Rounded.WaterDrop
                                        AdjustTool.WARMTH -> Icons.Rounded.Thermostat
                                        AdjustTool.TINT -> Icons.Rounded.Colorize
                                        AdjustTool.SKIN_TONE -> Icons.Rounded.Exposure
                                        AdjustTool.BLUE_TONE -> Icons.Rounded.WbCloudy
                                        AdjustTool.VIGNETTE -> Icons.Rounded.Vignette
                                    }
                                    EditorToolTile(
                                        label = tool.label,
                                        icon = icon,
                                        hasValue = editState.getAdjust(tool) != 0,
                                        onClick = { openSliderMode(ActiveSliderSubMode.Adjust(tool)) }
                                    )
                                }
                            }
                        }

                        PhotoEditorTab.TOOLS -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                ActionTool.entries.forEach { tool ->
                                    val icon = when (tool) {
                                        ActionTool.PORTRAIT_BLUR -> Icons.Rounded.BlurCircular
                                        ActionTool.POP -> Icons.Rounded.AutoFixHigh
                                        ActionTool.SHARPEN -> Icons.Rounded.Details
                                        ActionTool.DENOISE -> Icons.Rounded.Grain
                                    }
                                    EditorToolTile(
                                        label = tool.label,
                                        icon = icon,
                                        hasValue = editState.getAction(tool) != 0,
                                        onClick = { openSliderMode(ActiveSliderSubMode.Action(tool)) }
                                    )
                                }
                            }
                        }

                        PhotoEditorTab.MARKUP -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (activeMarkupTool == MarkupTool.PEN || activeMarkupTool == MarkupTool.HIGHLIGHTER) {
                                    EditorColorPaletteRow(
                                        selectedColorArgb = selectedMarkupColor,
                                        onSelectColor = { selectedMarkupColor = it }
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    EditorToolTile(
                                        label = "Pena",
                                        icon = Icons.Rounded.Edit,
                                        isActive = activeMarkupTool == MarkupTool.PEN,
                                        onClick = {
                                            activeMarkupTool = if (activeMarkupTool == MarkupTool.PEN) null else MarkupTool.PEN
                                        }
                                    )
                                    EditorToolTile(
                                        label = "Penyorot",
                                        icon = Icons.Rounded.Draw,
                                        isActive = activeMarkupTool == MarkupTool.HIGHLIGHTER,
                                        onClick = {
                                            activeMarkupTool = if (activeMarkupTool == MarkupTool.HIGHLIGHTER) null else MarkupTool.HIGHLIGHTER
                                        }
                                    )
                                    EditorToolTile(
                                        label = "Samar",
                                        icon = Icons.Rounded.BlurOn,
                                        isActive = activeMarkupTool == MarkupTool.BLUR_MOSAIC,
                                        onClick = {
                                            activeMarkupTool = if (activeMarkupTool == MarkupTool.BLUR_MOSAIC) null else MarkupTool.BLUR_MOSAIC
                                        }
                                    )
                                    EditorToolTile(
                                        label = "Teks",
                                        icon = Icons.Rounded.TextFields,
                                        isActive = showAddTextDialog,
                                        onClick = {
                                            pendingTextInput = ""
                                            showAddTextDialog = true
                                        }
                                    )
                                    if (editState.strokes.isNotEmpty() || editState.textItems.isNotEmpty()) {
                                        EditorToolTile(
                                            label = "Hapus",
                                            icon = Icons.Rounded.DeleteOutline,
                                            onClick = {
                                                updateState { it.copy(strokes = emptyList(), textItems = emptyList()) }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        PhotoEditorTab.FILTER -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                // Sub-selector: Filter vs Gaya langit (Screenshot 11)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    EditorToolTile(
                                        label = "Filter",
                                        icon = Icons.Rounded.FilterBAndW,
                                        isActive = filterSubTab == FilterSubTab.FILTERS,
                                        hasValue = editState.filter != FilterPreset.ORIGINAL,
                                        onClick = { filterSubTab = FilterSubTab.FILTERS }
                                    )
                                    EditorToolTile(
                                        label = "Gaya langit",
                                        icon = Icons.Rounded.WbSunny,
                                        isActive = filterSubTab == FilterSubTab.SKY,
                                        hasValue = editState.skyPreset != SkyPreset.ORIGINAL,
                                        onClick = { filterSubTab = FilterSubTab.SKY }
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (filterSubTab == FilterSubTab.FILTERS) {
                                        FilterPreset.entries.forEach { preset ->
                                            val active = editState.filter == preset
                                            val f = remember(preset) {
                                                preset.matrixValues?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
                                            }
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .width(64.dp)
                                                    .clickable { updateState { it.copy(filter = preset) } }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(56.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(PhotoEditorPalette.SurfaceDark)
                                                        .border(
                                                            width = if (active) 2.dp else 1.dp,
                                                            color = if (active) PhotoEditorPalette.ConfirmBlue else PhotoEditorPalette.BorderSubtle,
                                                            shape = RoundedCornerShape(12.dp)
                                                        )
                                                ) {
                                                    sourceBitmap?.let { bmp ->
                                                        Image(
                                                            bitmap = bmp.asImageBitmap(),
                                                            contentDescription = preset.label,
                                                            contentScale = ContentScale.Crop,
                                                            colorFilter = f,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = preset.label,
                                                    color = if (active) PhotoEditorPalette.TextPrimary else PhotoEditorPalette.TextMuted,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    } else {
                                        SkyPreset.entries.forEach { preset ->
                                            val active = editState.skyPreset == preset
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .width(64.dp)
                                                    .clickable { updateState { it.copy(skyPreset = preset) } }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(56.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(
                                                            preset.topColor?.let {
                                                                Brush.verticalGradient(listOf(it, PhotoEditorPalette.SurfaceDark))
                                                            } ?: Brush.verticalGradient(
                                                                listOf(PhotoEditorPalette.SurfaceElevated, PhotoEditorPalette.SurfaceDark)
                                                            )
                                                        )
                                                        .border(
                                                            width = if (active) 2.dp else 1.dp,
                                                            color = if (active) PhotoEditorPalette.ConfirmBlue else PhotoEditorPalette.BorderSubtle,
                                                            shape = RoundedCornerShape(12.dp)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.WbCloudy,
                                                        contentDescription = preset.label,
                                                        tint = Color.White.copy(alpha = 0.9f),
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = preset.label,
                                                    color = if (active) PhotoEditorPalette.TextPrimary else PhotoEditorPalette.TextMuted,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        PhotoEditorTab.MORE -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                EditorToolTile(
                                    label = "Editor Lain",
                                    icon = Icons.Rounded.OpenInNew,
                                    onClick = { onOpenExternalEditor(entry) }
                                )
                                externalEditors.forEach { app ->
                                    Column(
                                        modifier = Modifier
                                            .widthIn(min = 66.dp, max = 80.dp)
                                            .clickable {
                                                if (!PhotoEditProcessor.launchExternalEditorApp(context, entry, app)) {
                                                    onOpenExternalEditor(entry)
                                                }
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            color = PhotoEditorPalette.TextMuted,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(width = 64.dp, height = 48.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(PhotoEditorPalette.SurfaceDark),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (app.icon != null) {
                                                Image(
                                                    painter = rememberAsyncImagePainter(model = app.icon),
                                                    contentDescription = app.label,
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(RoundedCornerShape(7.dp))
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoAwesome,
                                                    contentDescription = app.label,
                                                    tint = PhotoEditorPalette.TextPrimary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                EditorBottomTabBar(
                    activeTab = activeTab,
                    onSelectTab = { newTab ->
                        activeTab = newTab
                        if (newTab != PhotoEditorTab.MARKUP) {
                            activeMarkupTool = null
                        }
                    }
                )
            }
        }
    }

    if (showAddTextDialog) {
        AlertDialog(
            onDismissRequest = { showAddTextDialog = false },
            containerColor = PhotoEditorPalette.SurfaceElevated,
            titleContentColor = PhotoEditorPalette.TextPrimary,
            title = { Text("Tambah Teks") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = pendingTextInput,
                        onValueChange = { pendingTextInput = it.take(48) },
                        placeholder = { Text("Ketik teks…", color = PhotoEditorPalette.TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = PhotoEditorPalette.TextPrimary,
                            unfocusedTextColor = PhotoEditorPalette.TextPrimary,
                            focusedBorderColor = PhotoEditorPalette.ConfirmBlue,
                            unfocusedBorderColor = PhotoEditorPalette.BorderSubtle
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    EditorColorPaletteRow(
                        selectedColorArgb = selectedMarkupColor,
                        onSelectColor = { selectedMarkupColor = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = pendingTextInput.trim()
                        if (cleaned.isNotEmpty()) {
                            updateState {
                                it.copy(
                                    textItems = it.textItems + MarkupTextItem(
                                        id = nextMarkupId++,
                                        text = cleaned,
                                        xFraction = 0.5f,
                                        yFraction = 0.5f,
                                        colorArgb = selectedMarkupColor
                                    )
                                )
                            }
                        }
                        showAddTextDialog = false
                    }
                ) {
                    Text("Tambah", color = PhotoEditorPalette.ConfirmBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddTextDialog = false }) {
                    Text("Batal", color = PhotoEditorPalette.TextMuted)
                }
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = PhotoEditorPalette.SurfaceElevated,
            titleContentColor = PhotoEditorPalette.TextPrimary,
            textContentColor = PhotoEditorPalette.TextMuted,
            title = { Text("Buang perubahan?") },
            text = { Text("Perubahan foto yang belum disimpan akan hilang.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onBack()
                    }
                ) {
                    Text("Buang", color = Color(0xFFEF4444))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Lanjut Edit", color = PhotoEditorPalette.ConfirmBlue)
                }
            }
        )
    }
}
