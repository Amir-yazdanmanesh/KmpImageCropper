package io.github.amirmohammad.imagecropper

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.amirmohammad.imagecropper.internal.DecodedImage
import io.github.amirmohammad.imagecropper.internal.computeDefaultCropRect
import io.github.amirmohammad.imagecropper.internal.computeDisplayedImageRect
import io.github.amirmohammad.imagecropper.internal.mapCropRectToSourcePixels
import io.github.amirmohammad.imagecropper.internal.remapCropRect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Renders the active request from [state] as a full-screen crop dialog.
 * Nothing is emitted while [state] is idle.
 */
@Composable
public fun ImageCropperDialog(
    state: ImageCropperState,
    modifier: Modifier = Modifier,
    style: ImageCropperStyle = ImageCropperStyle(),
    strings: ImageCropperStrings = ImageCropperStrings(),
    properties: DialogProperties = DialogProperties(
        usePlatformDefaultWidth = false,
        dismissOnClickOutside = false,
    ),
) {
    val session = state.activeSession ?: return
    Dialog(onDismissRequest = state::cancel, properties = properties) {
        CropperContent(
            session = session,
            state = state,
            modifier = modifier,
            style = style,
            strings = strings,
        )
    }
}

@Composable
private fun CropperContent(
    session: CropSession,
    state: ImageCropperState,
    modifier: Modifier,
    style: ImageCropperStyle,
    strings: ImageCropperStrings,
) {
    val density = LocalDensity.current
    val minimumCropSize = with(density) { style.minimumCropSize.toPx() }
    val handleRadius = with(density) { style.handleRadius.toPx() }
    val handleTouchRadius = with(density) { style.handleTouchRadius.toPx() }
    val strokeWidth = with(density) { style.strokeWidth.toPx() }
    val accessibilityStep = with(density) { ACCESSIBILITY_STEP.toPx() }

    var decodedImage by remember(session.id) {
        mutableStateOf<DecodedImage?>(null)
    }
    var cropRect by remember(session.id) { mutableStateOf<Rect?>(null) }
    var previewMaxDimension by remember(session.id) { mutableStateOf(0) }
    var displayedImageRect by remember(session.id) { mutableStateOf(Rect.Zero) }
    var activeHandle by remember(session.id) { mutableStateOf(CropHandle.NONE) }

    LaunchedEffect(session.id, previewMaxDimension) {
        if (previewMaxDimension <= 0) return@LaunchedEffect
        decodePreviewWithOwnership(
            decode = { state.decode(session, previewMaxDimension) },
            adopt = { decoded ->
                if (decoded == null) {
                    state.failDecoding(session)
                } else {
                    decodedImage = decoded
                }
            },
            release = DecodedImage::release,
        )
    }

    DisposableEffect(decodedImage) {
        val image = decodedImage
        onDispose { image?.release() }
    }

    DisposableEffect(session) {
        onDispose { state.cancel(session) }
    }

    fun updateCrop(handle: CropHandle, delta: Offset): Boolean {
        val current = cropRect ?: return false
        val bounds = displayedImageRect
        if (bounds == Rect.Zero || session.isProcessing) return false
        cropRect = resizeCropRect(
            crop = current,
            handle = handle,
            delta = delta,
            bounds = bounds,
            minimumSize = minimumCropSize,
            aspectRatio = session.options.aspectRatio,
        )
        return true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(style.backgroundColor)
            .onSizeChanged { size ->
                if (previewMaxDimension == 0 && size != IntSize.Zero) {
                    previewMaxDimension = max(size.width, size.height)
                        .coerceAtMost(MAX_PREVIEW_DIMENSION)
                        .coerceAtLeast(1)
                }
            },
    ) {
        val decoded = decodedImage
        if (decoded != null) {
            val bitmap = decoded.bitmap
            val imageSize = IntSize(bitmap.width, bitmap.height)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        val newBounds = computeDisplayedImageRect(size, imageSize)
                        if (newBounds != Rect.Zero) {
                            cropRect = when {
                                cropRect == null -> computeDefaultCropRect(
                                    newBounds,
                                    session.options.aspectRatio,
                                )

                                displayedImageRect != Rect.Zero -> remapCropRect(
                                    cropRect = requireNotNull(cropRect),
                                    oldBounds = displayedImageRect,
                                    newBounds = newBounds,
                                ) ?: cropRect

                                else -> cropRect
                            }
                            displayedImageRect = newBounds
                        }
                    }
                    .semantics {
                        contentDescription = strings.cropArea
                        customActions = listOf(
                            CustomAccessibilityAction(strings.moveLeft) {
                                updateCrop(CropHandle.MOVE, Offset(-accessibilityStep, 0f))
                            },
                            CustomAccessibilityAction(strings.moveRight) {
                                updateCrop(CropHandle.MOVE, Offset(accessibilityStep, 0f))
                            },
                            CustomAccessibilityAction(strings.moveUp) {
                                updateCrop(CropHandle.MOVE, Offset(0f, -accessibilityStep))
                            },
                            CustomAccessibilityAction(strings.moveDown) {
                                updateCrop(CropHandle.MOVE, Offset(0f, accessibilityStep))
                            },
                            CustomAccessibilityAction(strings.enlarge) {
                                updateCrop(
                                    CropHandle.BOTTOM_RIGHT,
                                    Offset(accessibilityStep, accessibilityStep),
                                )
                            },
                            CustomAccessibilityAction(strings.shrink) {
                                updateCrop(
                                    CropHandle.BOTTOM_RIGHT,
                                    Offset(-accessibilityStep, -accessibilityStep),
                                )
                            },
                        )
                    }
                    .pointerInput(
                        session.id,
                        session.isProcessing,
                        minimumCropSize,
                        handleTouchRadius,
                        displayedImageRect,
                    ) {
                        if (session.isProcessing) return@pointerInput
                        detectDragGestures(
                            onDragStart = { start ->
                                cropRect?.let { crop ->
                                    activeHandle = hitTestHandle(start, crop, handleTouchRadius)
                                }
                            },
                            onDragEnd = { activeHandle = CropHandle.NONE },
                            onDragCancel = { activeHandle = CropHandle.NONE },
                            onDrag = { change, dragAmount ->
                                val current = cropRect ?: return@detectDragGestures
                                if (activeHandle == CropHandle.NONE) return@detectDragGestures
                                change.consume()
                                cropRect = resizeCropRect(
                                    crop = current,
                                    handle = activeHandle,
                                    delta = dragAmount,
                                    bounds = displayedImageRect,
                                    minimumSize = minimumCropSize,
                                    aspectRatio = session.options.aspectRatio,
                                )
                            },
                        )
                    },
            ) {
                val displayedImage = computeDisplayedImageRect(
                    IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    imageSize,
                )
                drawImage(
                    image = bitmap,
                    srcOffset = IntOffset.Zero,
                    srcSize = imageSize,
                    dstOffset = IntOffset(
                        displayedImage.left.roundToInt(),
                        displayedImage.top.roundToInt(),
                    ),
                    dstSize = IntSize(
                        displayedImage.width.roundToInt(),
                        displayedImage.height.roundToInt(),
                    ),
                )
                cropRect?.let { crop ->
                    drawCropOverlay(
                        crop = crop,
                        style = style,
                        handleRadius = handleRadius,
                        strokeWidth = strokeWidth,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = style.actionBottomPadding),
                horizontalArrangement = Arrangement.spacedBy(style.actionButtonGap),
            ) {
                CropActionButton(
                    isConfirm = false,
                    enabled = !session.isProcessing,
                    style = style,
                    contentDescription = strings.cancel,
                    onClick = state::cancel,
                )
                CropActionButton(
                    isConfirm = true,
                    enabled = cropRect != null && !session.isProcessing,
                    style = style,
                    contentDescription = strings.confirm,
                    onClick = {
                        val crop = cropRect ?: return@CropActionButton
                        val region = mapCropRectToSourcePixels(
                            cropRect = crop,
                            displayedImageRect = displayedImageRect,
                            sourceSize = decoded.sourceSize,
                        )
                            ?: return@CropActionButton
                        state.confirm(session, region)
                    },
                )
            }
        }

        if (decoded == null || session.isProcessing) {
            LoadingIndicator(
                color = style.loadingColor,
                contentDescription = strings.processing,
                indicatorSize = style.actionButtonSize,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

internal suspend fun <T : Any> decodePreviewWithOwnership(
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    decode: suspend () -> T?,
    adopt: (T?) -> Unit,
    release: (T) -> Unit,
) {
    var decoded: T? = null
    var adopted = false
    try {
        withContext(dispatcher) {
            decoded = decode()
        }
        adopt(decoded)
        adopted = true
    } finally {
        if (!adopted) decoded?.let(release)
    }
}

private const val MAX_PREVIEW_DIMENSION = 2048
private val ACCESSIBILITY_STEP = 16.dp

@Composable
private fun CropActionButton(
    isConfirm: Boolean,
    enabled: Boolean,
    style: ImageCropperStyle,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val background = if (isConfirm) style.confirmButtonColor else style.cancelButtonColor
    val glyph = if (isConfirm) style.confirmGlyphColor else style.cancelGlyphColor
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(style.actionButtonSize)
            .clip(CircleShape)
            .background(background)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawActionGlyph(glyph, isConfirm)
        }
    }
}

@Composable
private fun LoadingIndicator(
    color: Color,
    contentDescription: String,
    indicatorSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .size(indicatorSize)
            .semantics { this.contentDescription = contentDescription },
    ) {
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 270f,
            useCenter = false,
            style = Stroke(width = size.minDimension * 0.1f, cap = StrokeCap.Round),
        )
    }
}

internal enum class CropHandle {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    MOVE,
    NONE,
}

private fun hitTestHandle(position: Offset, crop: Rect, touchRadius: Float): CropHandle {
    fun near(corner: Offset): Boolean = (position - corner).getDistance() <= touchRadius
    return when {
        near(crop.topLeft) -> CropHandle.TOP_LEFT
        near(crop.topRight) -> CropHandle.TOP_RIGHT
        near(crop.bottomLeft) -> CropHandle.BOTTOM_LEFT
        near(crop.bottomRight) -> CropHandle.BOTTOM_RIGHT
        crop.contains(position) -> CropHandle.MOVE
        else -> CropHandle.NONE
    }
}

internal fun resizeCropRect(
    crop: Rect,
    handle: CropHandle,
    delta: Offset,
    bounds: Rect,
    minimumSize: Float,
    aspectRatio: Float?,
): Rect {
    if (bounds.width < minimumSize || bounds.height < minimumSize) return crop

    if (handle == CropHandle.MOVE) {
        val left = (crop.left + delta.x).coerceIn(bounds.left, bounds.right - crop.width)
        val top = (crop.top + delta.y).coerceIn(bounds.top, bounds.bottom - crop.height)
        return Rect(left, top, left + crop.width, top + crop.height)
    }

    if (aspectRatio != null) {
        return resizeWithAspectRatio(
            crop = crop,
            handle = handle,
            delta = delta,
            bounds = bounds,
            minimumSize = minimumSize,
            aspectRatio = aspectRatio,
        )
    }

    return when (handle) {
        CropHandle.TOP_LEFT -> Rect(
            left = (crop.left + delta.x).coerceIn(bounds.left, crop.right - minimumSize),
            top = (crop.top + delta.y).coerceIn(bounds.top, crop.bottom - minimumSize),
            right = crop.right,
            bottom = crop.bottom,
        )

        CropHandle.TOP_RIGHT -> Rect(
            left = crop.left,
            top = (crop.top + delta.y).coerceIn(bounds.top, crop.bottom - minimumSize),
            right = (crop.right + delta.x).coerceIn(crop.left + minimumSize, bounds.right),
            bottom = crop.bottom,
        )

        CropHandle.BOTTOM_LEFT -> Rect(
            left = (crop.left + delta.x).coerceIn(bounds.left, crop.right - minimumSize),
            top = crop.top,
            right = crop.right,
            bottom = (crop.bottom + delta.y).coerceIn(crop.top + minimumSize, bounds.bottom),
        )

        CropHandle.BOTTOM_RIGHT -> Rect(
            left = crop.left,
            top = crop.top,
            right = (crop.right + delta.x).coerceIn(crop.left + minimumSize, bounds.right),
            bottom = (crop.bottom + delta.y).coerceIn(crop.top + minimumSize, bounds.bottom),
        )

        else -> crop
    }
}

private fun resizeWithAspectRatio(
    crop: Rect,
    handle: CropHandle,
    delta: Offset,
    bounds: Rect,
    minimumSize: Float,
    aspectRatio: Float,
): Rect {
    val anchor = when (handle) {
        CropHandle.TOP_LEFT -> crop.bottomRight
        CropHandle.TOP_RIGHT -> crop.bottomLeft
        CropHandle.BOTTOM_LEFT -> crop.topRight
        CropHandle.BOTTOM_RIGHT -> crop.topLeft
        else -> return crop
    }
    val moving = when (handle) {
        CropHandle.TOP_LEFT -> crop.topLeft + delta
        CropHandle.TOP_RIGHT -> crop.topRight + delta
        CropHandle.BOTTOM_LEFT -> crop.bottomLeft + delta
        CropHandle.BOTTOM_RIGHT -> crop.bottomRight + delta
    }

    val availableWidth = when (handle) {
        CropHandle.TOP_LEFT, CropHandle.BOTTOM_LEFT -> anchor.x - bounds.left
        else -> bounds.right - anchor.x
    }
    val availableHeight = when (handle) {
        CropHandle.TOP_LEFT, CropHandle.TOP_RIGHT -> anchor.y - bounds.top
        else -> bounds.bottom - anchor.y
    }
    val minimumWidth = max(minimumSize, minimumSize * aspectRatio)
    val minimumHeight = minimumWidth / aspectRatio
    if (availableWidth < minimumWidth || availableHeight < minimumHeight) return crop

    val rawWidth = abs(moving.x - anchor.x).coerceAtMost(availableWidth)
    val rawHeight = abs(moving.y - anchor.y).coerceAtMost(availableHeight)
    var width: Float
    var height: Float
    if (rawHeight == 0f || rawWidth / rawHeight > aspectRatio) {
        width = rawWidth
        height = width / aspectRatio
    } else {
        height = rawHeight
        width = height * aspectRatio
    }

    val fitScale = min(1f, min(availableWidth / max(width, 1f), availableHeight / max(height, 1f)))
    width *= fitScale
    height *= fitScale
    if (width < minimumWidth || height < minimumHeight) {
        width = minimumWidth
        height = minimumHeight
    }

    return when (handle) {
        CropHandle.TOP_LEFT -> Rect(anchor.x - width, anchor.y - height, anchor.x, anchor.y)
        CropHandle.TOP_RIGHT -> Rect(anchor.x, anchor.y - height, anchor.x + width, anchor.y)
        CropHandle.BOTTOM_LEFT -> Rect(anchor.x - width, anchor.y, anchor.x, anchor.y + height)
        CropHandle.BOTTOM_RIGHT -> Rect(anchor.x, anchor.y, anchor.x + width, anchor.y + height)
    }
}

private fun DrawScope.drawCropOverlay(
    crop: Rect,
    style: ImageCropperStyle,
    handleRadius: Float,
    strokeWidth: Float,
) {
    drawRect(style.scrimColor, topLeft = Offset.Zero, size = Size(size.width, crop.top))
    drawRect(
        style.scrimColor,
        topLeft = Offset(0f, crop.bottom),
        size = Size(size.width, size.height - crop.bottom),
    )
    drawRect(
        style.scrimColor,
        topLeft = Offset(0f, crop.top),
        size = Size(crop.left, crop.height),
    )
    drawRect(
        style.scrimColor,
        topLeft = Offset(crop.right, crop.top),
        size = Size(size.width - crop.right, crop.height),
    )
    drawRect(
        color = style.cropBorderColor,
        topLeft = crop.topLeft,
        size = crop.size,
        style = Stroke(width = strokeWidth),
    )

    val thirdWidth = crop.width / 3f
    val thirdHeight = crop.height / 3f
    for (index in 1..2) {
        val x = crop.left + thirdWidth * index
        val y = crop.top + thirdHeight * index
        drawLine(
            style.gridColor,
            Offset(x, crop.top),
            Offset(x, crop.bottom),
            strokeWidth / 2f,
        )
        drawLine(
            style.gridColor,
            Offset(crop.left, y),
            Offset(crop.right, y),
            strokeWidth / 2f,
        )
    }

    listOf(crop.topLeft, crop.topRight, crop.bottomLeft, crop.bottomRight).forEach { corner ->
        drawCircle(style.handleColor, radius = handleRadius, center = corner)
    }
}

private fun DrawScope.drawActionGlyph(color: Color, isConfirm: Boolean) {
    val center = this.center
    val radius = size.minDimension / 2f
    val stroke = radius * 0.12f
    if (isConfirm) {
        drawLine(
            color,
            center + Offset(-radius * 0.4f, radius * 0.05f),
            center + Offset(-radius * 0.1f, radius * 0.35f),
            stroke,
            StrokeCap.Round,
        )
        drawLine(
            color,
            center + Offset(-radius * 0.1f, radius * 0.35f),
            center + Offset(radius * 0.45f, -radius * 0.32f),
            stroke,
            StrokeCap.Round,
        )
    } else {
        drawLine(
            color,
            center + Offset(-radius * 0.32f, -radius * 0.32f),
            center + Offset(radius * 0.32f, radius * 0.32f),
            stroke,
            StrokeCap.Round,
        )
        drawLine(
            color,
            center + Offset(radius * 0.32f, -radius * 0.32f),
            center + Offset(-radius * 0.32f, radius * 0.32f),
            stroke,
            StrokeCap.Round,
        )
    }
}
