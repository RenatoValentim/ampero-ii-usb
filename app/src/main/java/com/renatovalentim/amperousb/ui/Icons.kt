package com.renatovalentim.amperousb.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/* All icons are drawn here with simple vector primitives (original artwork for this app). */

@Composable
fun Glyph(modifier: Modifier, draw: DrawScope.(Stroke) -> Unit) {
    Canvas(modifier) {
        val st = Stroke(width = size.minDimension * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        draw(st)
    }
}

@Composable
fun ModuleIcon(module: String, color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width
    val h = size.height
    fun p(x: Float, y: Float) = Offset(x * w, y * h)
    fun poly(vararg pts: Pair<Float, Float>) {
        val path = Path()
        pts.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(x * w, y * h) else path.lineTo(x * w, y * h) }
        drawPath(path, color, style = st)
    }
    fun wave(y: Float, amp: Float, cycles: Float, x0: Float = 0.12f, x1: Float = 0.88f) {
        val path = Path()
        val n = 40
        for (i in 0..n) {
            val t = i / n.toFloat()
            val x = (x0 + (x1 - x0) * t) * w
            val yy = (y + amp * sin(t * cycles * 2 * PI).toFloat()) * h
            if (i == 0) path.moveTo(x, yy) else path.lineTo(x, yy)
        }
        drawPath(path, color, style = st)
    }
    when (module.uppercase()) {
        "DYN" -> { wave(0.32f, 0.06f, 1.2f); wave(0.5f, 0.06f, 1.2f); wave(0.68f, 0.06f, 1.2f) }
        "FREQ" -> { poly(0.1f to 0.4f, 0.25f to 0.25f, 0.4f to 0.4f, 0.55f to 0.25f, 0.7f to 0.4f, 0.9f to 0.25f)
            poly(0.1f to 0.72f, 0.25f to 0.57f, 0.4f to 0.72f, 0.55f to 0.57f, 0.7f to 0.72f, 0.9f to 0.57f) }
        "WAH" -> { poly(0.25f to 0.2f, 0.75f to 0.2f, 0.68f to 0.85f, 0.32f to 0.85f, 0.25f to 0.2f)
            poly(0.42f to 0.32f, 0.44f to 0.75f); poly(0.58f to 0.32f, 0.56f to 0.75f) }
        "DRV" -> poly(0.1f to 0.7f, 0.22f to 0.3f, 0.34f to 0.7f, 0.46f to 0.3f, 0.58f to 0.7f, 0.7f to 0.3f, 0.82f to 0.7f, 0.9f to 0.45f)
        "AMP" -> { drawRoundRect(color, p(0.1f, 0.28f), Size(0.8f * w, 0.46f * h), CornerRadius(0.08f * w), style = st)
            for (i in 0..3) drawCircle(color, 0.045f * w, p(0.26f + i * 0.16f, 0.55f), style = st)
            poly(0.2f to 0.4f, 0.8f to 0.4f) }
        "PRE AMP" -> { drawRoundRect(color, p(0.1f, 0.45f), Size(0.8f * w, 0.33f * h), CornerRadius(0.08f * w), style = st)
            for (i in 0..2) drawRoundRect(color, p(0.24f + i * 0.2f, 0.18f), Size(0.13f * w, 0.25f * h), CornerRadius(0.06f * w), style = st)
            for (i in 0..3) drawCircle(color, 0.035f * w, p(0.26f + i * 0.16f, 0.62f), style = st) }
        "CAB" -> { drawRoundRect(color, p(0.14f, 0.14f), Size(0.72f * w, 0.72f * h), CornerRadius(0.1f * w), style = st)
            drawCircle(color, 0.25f * w, p(0.5f, 0.5f), style = st); drawCircle(color, 0.1f * w, p(0.5f, 0.5f), style = st) }
        "IR" -> { poly(0.12f to 0.15f, 0.12f to 0.82f, 0.9f to 0.82f)
            poly(0.2f to 0.7f, 0.24f to 0.25f, 0.28f to 0.7f, 0.33f to 0.55f, 0.38f to 0.7f, 0.45f to 0.64f, 0.55f to 0.7f, 0.85f to 0.7f) }
        "EQ" -> for (i in 0..3) {
            val x = 0.2f + i * 0.2f
            poly(x to 0.15f, x to 0.85f)
            drawCircle(color, 0.06f * w, p(x, listOf(0.35f, 0.6f, 0.45f, 0.7f)[i]), style = st)
        }
        "MOD" -> poly(0.08f to 0.7f, 0.08f to 0.3f, 0.3f to 0.3f, 0.3f to 0.7f, 0.5f to 0.7f, 0.5f to 0.3f, 0.7f to 0.3f, 0.7f to 0.7f, 0.92f to 0.7f, 0.92f to 0.3f)
        "DLY" -> { drawCircle(color, 0.28f * w, p(0.4f, 0.5f), style = st); drawCircle(color, 0.22f * w, p(0.52f, 0.5f), style = st)
            drawCircle(color, 0.16f * w, p(0.62f, 0.5f), style = st) }
        "RVB" -> { drawRect(color, p(0.18f, 0.3f), Size(0.48f * w, 0.48f * h), style = st)
            poly(0.18f to 0.3f, 0.34f to 0.18f, 0.82f to 0.18f, 0.82f to 0.66f, 0.66f to 0.78f)
            poly(0.66f to 0.3f, 0.82f to 0.18f); poly(0.42f to 0.3f, 0.42f to 0.78f) }
        "VOL" -> { poly(0.12f to 0.75f, 0.88f to 0.75f, 0.88f to 0.6f, 0.2f to 0.35f, 0.12f to 0.75f)
            for (i in 0..3) poly((0.42f + i * 0.1f) to (0.5f + i * 0.03f), (0.42f + i * 0.1f) to 0.66f) }
        "FX LOOP", "FX SND", "FX RTN" -> { drawArc(color, 30f, 300f, false, p(0.2f, 0.2f), Size(0.6f * w, 0.6f * h), style = st)
            poly(0.68f to 0.18f, 0.78f to 0.36f, 0.6f to 0.42f) }
        "CLONE", "NAM" -> { drawCircle(color, 0.34f * w, p(0.5f, 0.5f), style = st); wave(0.5f, 0.12f, 1.5f, 0.24f, 0.76f) }
        else -> drawCircle(color, 0.3f * w, p(0.5f, 0.5f), style = st)
    }
}

@Composable
fun PowerIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val r = size.minDimension * 0.36f
    // hexagon-ish ring with opening at the top
    val path = Path()
    val c = center
    val start = -60.0
    for (i in 0..5) {
        val a = Math.toRadians(start + i * 60.0 + 30.0)
        val pt = Offset(c.x + (r * cos(a)).toFloat(), c.y + (r * sin(a)).toFloat())
        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
    }
    drawPath(path, color, style = st)
    drawLine(color, Offset(c.x, c.y - r * 1.05f), Offset(c.x, c.y - r * 0.15f), st.width, StrokeCap.Round)
}

@Composable
fun ChevronIcon(left: Boolean, color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    val path = Path()
    if (left) { path.moveTo(0.62f * w, 0.18f * h); path.lineTo(0.32f * w, 0.5f * h); path.lineTo(0.62f * w, 0.82f * h) }
    else { path.moveTo(0.38f * w, 0.18f * h); path.lineTo(0.68f * w, 0.5f * h); path.lineTo(0.38f * w, 0.82f * h) }
    drawPath(path, color, style = st)
}

@Composable
fun DoubleChevronIcon(color: Color, modifier: Modifier, left: Boolean = false) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    for (dx in listOf(0f, 0.22f)) {
        val path = Path()
        if (left) { path.moveTo((0.72f - dx) * w, 0.2f * h); path.lineTo((0.52f - dx) * w, 0.5f * h); path.lineTo((0.72f - dx) * w, 0.8f * h) }
        else { path.moveTo((0.28f + dx) * w, 0.2f * h); path.lineTo((0.48f + dx) * w, 0.5f * h); path.lineTo((0.28f + dx) * w, 0.8f * h) }
        drawPath(path, color, style = st)
    }
}

@Composable
fun PlusIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    drawLine(color, Offset(0.5f * w, 0.2f * h), Offset(0.5f * w, 0.8f * h), st.width, StrokeCap.Round)
    drawLine(color, Offset(0.2f * w, 0.5f * h), Offset(0.8f * w, 0.5f * h), st.width, StrokeCap.Round)
}

@Composable
fun CloseIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    drawLine(color, Offset(0.22f * w, 0.22f * h), Offset(0.78f * w, 0.78f * h), st.width, StrokeCap.Round)
    drawLine(color, Offset(0.78f * w, 0.22f * h), Offset(0.22f * w, 0.78f * h), st.width, StrokeCap.Round)
}

@Composable
fun CheckIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    drawPath(Path().apply { moveTo(0.18f * w, 0.52f * h); lineTo(0.42f * w, 0.75f * h); lineTo(0.84f * w, 0.28f * h) }, color, style = st)
}

@Composable
fun SearchIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    drawCircle(color, 0.28f * w, Offset(0.42f * w, 0.42f * h), style = st)
    drawLine(color, Offset(0.63f * w, 0.63f * h), Offset(0.86f * w, 0.86f * h), st.width, StrokeCap.Round)
}

@Composable
fun PlayIcon(playing: Boolean, color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    if (playing) {
        drawLine(color, Offset(0.38f * w, 0.3f * h), Offset(0.38f * w, 0.7f * h), st.width * 1.4f, StrokeCap.Round)
        drawLine(color, Offset(0.62f * w, 0.3f * h), Offset(0.62f * w, 0.7f * h), st.width * 1.4f, StrokeCap.Round)
    } else {
        drawPath(Path().apply { moveTo(0.38f * w, 0.28f * h); lineTo(0.72f * w, 0.5f * h); lineTo(0.38f * w, 0.72f * h); close() }, color, style = st)
    }
}

@Composable
fun SaveIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    val path = Path().apply {
        moveTo(0.15f * w, 0.15f * h); lineTo(0.7f * w, 0.15f * h); lineTo(0.85f * w, 0.3f * h)
        lineTo(0.85f * w, 0.85f * h); lineTo(0.15f * w, 0.85f * h); close()
    }
    drawPath(path, color, style = st)
    drawRect(color, Offset(0.32f * w, 0.15f * h), Size(0.32f * w, 0.2f * h), style = st)
    drawRoundRect(color, Offset(0.28f * w, 0.55f * h), Size(0.44f * w, 0.3f * h), CornerRadius(0.04f * w), style = st)
}

@Composable
fun MetronomeIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    val path = Path().apply { moveTo(0.38f * w, 0.12f * h); lineTo(0.62f * w, 0.12f * h); lineTo(0.8f * w, 0.88f * h); lineTo(0.2f * w, 0.88f * h); close() }
    drawPath(path, color, style = st)
    drawLine(color, Offset(0.48f * w, 0.7f * h), Offset(0.8f * w, 0.22f * h), st.width, StrokeCap.Round)
}

@Composable
fun SpeakerIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    val path = Path().apply {
        moveTo(0.1f * w, 0.38f * h); lineTo(0.28f * w, 0.38f * h); lineTo(0.5f * w, 0.18f * h)
        lineTo(0.5f * w, 0.82f * h); lineTo(0.28f * w, 0.62f * h); lineTo(0.1f * w, 0.62f * h); close()
    }
    drawPath(path, color, style = st)
    drawArc(color, -45f, 90f, false, Offset(0.42f * w, 0.32f * h), Size(0.3f * w, 0.36f * h), style = st)
    drawArc(color, -50f, 100f, false, Offset(0.42f * w, 0.18f * h), Size(0.48f * w, 0.64f * h), style = st)
}

@Composable
fun SceneIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    drawRoundRect(color, Offset(0.1f * w, 0.4f * h), Size(0.8f * w, 0.48f * h), CornerRadius(0.06f * w), style = st)
    val path = Path().apply { moveTo(0.1f * w, 0.36f * h); lineTo(0.84f * w, 0.14f * h) }
    drawPath(path, color, style = st)
}

@Composable
fun ListEditIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    listOf(0.28f to 0.7f, 0.5f to 0.55f, 0.72f to 0.4f).forEach { (y, len) ->
        drawLine(color, Offset(0.1f * w, y * h), Offset(len * w, y * h), st.width, StrokeCap.Round)
    }
    drawLine(color, Offset(0.62f * w, 0.85f * h), Offset(0.9f * w, 0.18f * h), st.width, StrokeCap.Round)
}

@Composable
fun RoutingIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    drawCircle(color, 0.09f * w, Offset(0.16f * w, 0.3f * h), style = st)
    drawRoundRect(color, Offset(0.62f * w, 0.18f * h), Size(0.26f * w, 0.2f * h), CornerRadius(0.05f * w), style = st)
    drawRoundRect(color, Offset(0.62f * w, 0.62f * h), Size(0.26f * w, 0.2f * h), CornerRadius(0.05f * w), style = st)
    val path = Path().apply { moveTo(0.25f * w, 0.3f * h); lineTo(0.62f * w, 0.3f * h); moveTo(0.42f * w, 0.3f * h); lineTo(0.42f * w, 0.72f * h); lineTo(0.62f * w, 0.72f * h) }
    drawPath(path, color, style = st)
}

@Composable
fun HexArrowIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val c = center
    val r = size.minDimension * 0.45f
    val path = Path()
    for (i in 0..6) {
        val a = Math.toRadians(i * 60.0)
        val pt = Offset(c.x + (r * cos(a)).toFloat(), c.y + (r * sin(a)).toFloat())
        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
    }
    drawPath(path, color, style = st)
    drawLine(color, Offset(c.x - r * 0.45f, c.y), Offset(c.x + r * 0.45f, c.y), st.width, StrokeCap.Round)
    val head = Path().apply { moveTo(c.x + r * 0.15f, c.y - r * 0.3f); lineTo(c.x + r * 0.45f, c.y); lineTo(c.x + r * 0.15f, c.y + r * 0.3f) }
    drawPath(head, color, style = st)
}

// ---- bottom navigation icons

@Composable
fun NavIcon(kind: Int, color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    val c = center
    when (kind) {
        0 -> { // edit patch: striped sphere
            drawCircle(color, 0.4f * w, c, style = st)
            for (k in -2..2) {
                val o = k * 0.13f * w
                drawLine(color, Offset(c.x - 0.26f * w + o, c.y + 0.3f * h), Offset(c.x + 0.26f * w + o, c.y - 0.3f * h), st.width * 0.7f, StrokeCap.Round)
            }
        }
        1 -> { // cloud with down arrow
            val path = Path().apply {
                moveTo(0.26f * w, 0.72f * h)
                cubicTo(0.06f * w, 0.72f * h, 0.06f * w, 0.44f * h, 0.26f * w, 0.44f * h)
                cubicTo(0.28f * w, 0.18f * h, 0.66f * w, 0.14f * h, 0.7f * w, 0.4f * h)
                cubicTo(0.94f * w, 0.4f * h, 0.94f * w, 0.72f * h, 0.74f * w, 0.72f * h)
            }
            drawPath(path, color, style = st)
            drawLine(color, Offset(0.5f * w, 0.48f * h), Offset(0.5f * w, 0.86f * h), st.width, StrokeCap.Round)
            drawPath(Path().apply { moveTo(0.4f * w, 0.76f * h); lineTo(0.5f * w, 0.86f * h); lineTo(0.6f * w, 0.76f * h) }, color, style = st)
        }
        2 -> { // drum
            drawOval(color, Offset(0.16f * w, 0.32f * h), Size(0.68f * w, 0.2f * h), style = st)
            drawLine(color, Offset(0.16f * w, 0.42f * h), Offset(0.16f * w, 0.78f * h), st.width)
            drawLine(color, Offset(0.84f * w, 0.42f * h), Offset(0.84f * w, 0.78f * h), st.width)
            drawArc(color, 0f, 180f, false, Offset(0.16f * w, 0.68f * h), Size(0.68f * w, 0.2f * h), style = st)
            drawLine(color, Offset(0.3f * w, 0.1f * h), Offset(0.48f * w, 0.36f * h), st.width, StrokeCap.Round)
            drawLine(color, Offset(0.72f * w, 0.1f * h), Offset(0.55f * w, 0.36f * h), st.width, StrokeCap.Round)
        }
        3 -> { // global: gear
            val r1 = 0.3f * w; val r2 = 0.4f * w
            val path = Path()
            for (i in 0 until 16) {
                val a = Math.toRadians(i * 22.5)
                val r = if (i % 2 == 0) r2 else r1
                val pt = Offset(c.x + (r * cos(a)).toFloat(), c.y + (r * sin(a)).toFloat())
                if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            path.close()
            drawPath(path, color, style = st)
            drawCircle(color, 0.12f * w, c, style = st)
        }
        else -> { // my: person in rounded square
            drawRoundRect(color, Offset(0.12f * w, 0.12f * h), Size(0.76f * w, 0.76f * h), CornerRadius(0.18f * w), style = st)
            drawCircle(color, 0.12f * w, Offset(c.x, 0.4f * h), style = st)
            drawArc(color, 200f, 140f, false, Offset(0.26f * w, 0.58f * h), Size(0.48f * w, 0.36f * h), style = st)
        }
    }
}
