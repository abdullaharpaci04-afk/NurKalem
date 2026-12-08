package com.example.features.handwriting

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow

/**
 * Huawei MatePad 12X & 3rd Gen M-Pencil compatible handwriting canvas.
 *
 * Features:
 * - Native Android Stylus pressure sensitivity & hardware Eraser tool detection
 * - Palm Rejection mode (prioritizes Stylus pointer type and filters accidental palm contact)
 * - Smooth quadratic Bézier interpolation + pressure-modulated nib width
 * - Multiple paper templates (Blank, Ruled, Dotted, Grid, Risale Margin)
 */
@Composable
fun StylusHandwritingCanvas(
    strokes: List<HandwritingStroke>,
    activeNib: PenNibType,
    activeColorArgb: Long,
    strokeWidth: Float,
    pressureSensitivity: Float,
    palmRejection: Boolean,
    smoothing: Float,
    paperTemplate: PaperTemplate,
    paperBackgroundColor: Color,
    guideLineColor: Color,
    onStrokesChanged: (List<HandwritingStroke>) -> Unit,
    modifier: Modifier = Modifier
) {
    var activePoints by remember { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var activeStrokeNib by remember { mutableStateOf(activeNib) }
    var stylusSeenInSession by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(paperBackgroundColor)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .testTag("handwriting_canvas")
            .pointerInput(
                strokes,
                activeNib,
                activeColorArgb,
                strokeWidth,
                pressureSensitivity,
                palmRejection,
                smoothing
            ) {
                awaitPointerEventScope {
                    while (true) {
                        val downEvent = awaitPointerEvent()
                        val downChange = downEvent.changes.firstOrNull { it.pressed } ?: continue
                        val isStylus = downChange.type == PointerType.Stylus
                        val isHardwareEraser = downChange.type == PointerType.Eraser
                        if (isStylus || isHardwareEraser) {
                            stylusSeenInSession = true
                        }
                        // Palm Rejection: if a stylus has been detected and palm rejection is enabled,
                        // ignore non-stylus (finger/palm) touches while drawing.
                        if (palmRejection && stylusSeenInSession && !isStylus && !isHardwareEraser) {
                            continue
                        }

                        val effectiveNib = if (isHardwareEraser) PenNibType.ERASER else activeNib
                        activeStrokeNib = effectiveNib

                        val startPoint = StrokePoint(
                            x = downChange.position.x,
                            y = downChange.position.y,
                            pressure = (downChange.pressure.takeIf { it > 0f } ?: 0.55f)
                        )
                        val currentPoints = mutableListOf(startPoint)
                        activePoints = currentPoints.toList()
                        downChange.consume()

                        var pointerId = downChange.id
                        var erasingMode = effectiveNib == PenNibType.ERASER
                        var workingStrokes = strokes.toMutableList()

                        if (erasingMode) {
                            workingStrokes = eraseNearPoint(workingStrokes, startPoint, strokeWidth * 2.5f)
                            onStrokesChanged(workingStrokes.toList())
                        }

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            val rawX = change.position.x
                            val rawY = change.position.y
                            val rawPressure = change.pressure.takeIf { it > 0f } ?: 0.55f

                            val last = currentPoints.last()
                            val dist = hypot(rawX - last.x, rawY - last.y)
                            if (dist >= 1.5f) {
                                val alpha = (1f - smoothing * 0.55f).coerceIn(0.35f, 1f)
                                val smoothX = last.x + (rawX - last.x) * alpha
                                val smoothY = last.y + (rawY - last.y) * alpha
                                val smoothPressure = last.pressure + (rawPressure - last.pressure) * 0.5f
                                val pt = StrokePoint(smoothX, smoothY, smoothPressure)
                                if (erasingMode) {
                                    workingStrokes = eraseNearPoint(workingStrokes, pt, strokeWidth * 2.5f)
                                    onStrokesChanged(workingStrokes.toList())
                                } else {
                                    currentPoints.add(pt)
                                    activePoints = currentPoints.toList()
                                }
                            }
                            change.consume()
                        }

                        if (!erasingMode && currentPoints.isNotEmpty()) {
                            val finished = HandwritingStroke(
                                nib = effectiveNib,
                                colorArgb = activeColorArgb,
                                baseWidth = strokeWidth,
                                points = currentPoints.toList()
                            )
                            onStrokesChanged(workingStrokes + finished)
                        }
                        activePoints = emptyList()
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawPaperTemplate(paperTemplate, guideLineColor)
            for (stroke in strokes) {
                drawHandwritingStroke(stroke, pressureSensitivity)
            }
            if (activePoints.isNotEmpty() && activeStrokeNib != PenNibType.ERASER) {
                drawHandwritingStroke(
                    HandwritingStroke(activeStrokeNib, activeColorArgb, strokeWidth, activePoints),
                    pressureSensitivity
                )
            }
        }
    }
}

private fun eraseNearPoint(
    strokes: MutableList<HandwritingStroke>,
    point: StrokePoint,
    radius: Float
): MutableList<HandwritingStroke> {
    return strokes.filterNot { stroke ->
        stroke.points.any { p -> hypot(p.x - point.x, p.y - point.y) <= radius }
    }.toMutableList()
}

private fun DrawScope.drawPaperTemplate(template: PaperTemplate, lineColor: Color) {
    val spacing = 36.dp.toPx()
    when (template) {
        PaperTemplate.BLANK -> Unit
        PaperTemplate.RULED -> {
            var y = spacing * 1.5f
            while (y < size.height) {
                drawLine(lineColor, Offset(20f, y), Offset(size.width - 20f, y), strokeWidth = 1.2f)
                y += spacing
            }
        }
        PaperTemplate.DOTTED -> {
            var y = spacing
            while (y < size.height) {
                var x = spacing
                while (x < size.width) {
                    drawCircle(lineColor, radius = 2.2f, center = Offset(x, y))
                    x += spacing
                }
                y += spacing
            }
        }
        PaperTemplate.GRID -> {
            var y = spacing
            while (y < size.height) {
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += spacing
            }
            var x = spacing
            while (x < size.width) {
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += spacing
            }
        }
        PaperTemplate.RISALE_MARGIN -> {
            val marginX = size.width * 0.14f
            drawLine(
                color = Color(0x558F2D3A),
                start = Offset(marginX, 0f),
                end = Offset(marginX, size.height),
                strokeWidth = 2.5f
            )
            var y = spacing * 1.4f
            while (y < size.height) {
                drawLine(lineColor, Offset(16f, y), Offset(size.width - 16f, y), strokeWidth = 1.1f)
                y += spacing
            }
        }
    }
}

private fun DrawScope.drawHandwritingStroke(
    stroke: HandwritingStroke,
    pressureSensitivity: Float
) {
    val pts = stroke.points
    if (pts.isEmpty()) return

    val color = stroke.composeColor().copy(alpha = stroke.nib.alpha)
    val cap = if (stroke.nib == PenNibType.HIGHLIGHTER || stroke.nib == PenNibType.CALLIGRAPHY) {
        StrokeCap.Square
    } else {
        StrokeCap.Round
    }

    if (pts.size == 1) {
        val radius = (stroke.baseWidth * (0.6f + pts[0].pressure * pressureSensitivity) * 0.5f)
            .coerceIn(1.5f, 44f)
        drawCircle(color = color, radius = radius, center = Offset(pts[0].x, pts[0].y))
        return
    }

    // For Fountain & Calligraphy nibs, modulate segment width dynamically by stylus pressure & angle
    if (stroke.nib == PenNibType.FOUNTAIN || stroke.nib == PenNibType.CALLIGRAPHY) {
        for (i in 1 until pts.size) {
            val prev = pts[i - 1]
            val curr = pts[i]
            val avgPressure = ((prev.pressure + curr.pressure) / 2f).coerceIn(0.15f, 1.5f)
            val pressureFactor = avgPressure.pow(1f / pressureSensitivity.coerceIn(0.5f, 2f))
            val calligraphyMod = if (stroke.nib == PenNibType.CALLIGRAPHY) {
                val dx = abs(curr.x - prev.x)
                val dy = abs(curr.y - prev.y)
                if (dy > dx) 1.35f else 0.7f
            } else {
                1f
            }
            val width = (stroke.baseWidth * (0.45f + pressureFactor * 1.15f) * calligraphyMod)
                .coerceIn(1.5f, 48f)
            drawLine(
                color = color,
                start = Offset(prev.x, prev.y),
                end = Offset(curr.x, curr.y),
                strokeWidth = width,
                cap = cap
            )
        }
    } else {
        val path = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val curr = pts[i]
                val midX = (prev.x + curr.x) / 2f
                val midY = (prev.y + curr.y) / 2f
                quadraticTo(prev.x, prev.y, midX, midY)
            }
            lineTo(pts.last().x, pts.last().y)
        }
        val avgPressure = pts.map { it.pressure }.average().toFloat().coerceIn(0.25f, 1.2f)
        val effectiveWidth = if (stroke.nib == PenNibType.HIGHLIGHTER) {
            stroke.baseWidth * 2.2f
        } else {
            stroke.baseWidth * (0.7f + avgPressure * 0.5f * pressureSensitivity)
        }.coerceIn(1.5f, 54f)

        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = effectiveWidth,
                cap = cap,
                join = StrokeJoin.Round
            )
        )
    }
}

/**
 * Renders handwriting strokes onto a crisp offscreen Bitmap for Gemini OCR and PDF export.
 */
fun renderHandwritingToBitmap(
    strokes: List<HandwritingStroke>,
    widthPx: Int = 1200,
    heightPx: Int = 900,
    backgroundColor: Color = Color(0xFFFFFDF8)
): Bitmap {
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(backgroundColor.toArgb())

    if (strokes.isEmpty()) return bitmap

    // Auto-fit strokes cleanly inside bitmap bounds
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = Float.MIN_VALUE
    var maxY = Float.MIN_VALUE
    for (stroke in strokes) {
        for (p in stroke.points) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
    }
    val spanX = (maxX - minX).coerceAtLeast(100f)
    val spanY = (maxY - minY).coerceAtLeast(100f)
    val padding = 64f
    val scale = minOf((widthPx - padding * 2) / spanX, (heightPx - padding * 2) / spanY).coerceAtMost(2.5f)
    val offsetX = padding - minX * scale
    val offsetY = padding - minY * scale

    val paint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }

    for (stroke in strokes) {
        if (stroke.points.isEmpty()) continue
        paint.color = stroke.composeColor().copy(alpha = stroke.nib.alpha).toArgb()
        paint.strokeCap = if (stroke.nib == PenNibType.HIGHLIGHTER) Paint.Cap.SQUARE else Paint.Cap.ROUND
        paint.strokeWidth = (stroke.baseWidth * scale * if (stroke.nib == PenNibType.HIGHLIGHTER) 2f else 1f)
            .coerceIn(2f, 48f)

        val path = AndroidPath()
        val first = stroke.points.first()
        path.moveTo(first.x * scale + offsetX, first.y * scale + offsetY)
        for (i in 1 until stroke.points.size) {
            val pt = stroke.points[i]
            path.lineTo(pt.x * scale + offsetX, pt.y * scale + offsetY)
        }
        canvas.drawPath(path, paint)
    }
    return bitmap
}
