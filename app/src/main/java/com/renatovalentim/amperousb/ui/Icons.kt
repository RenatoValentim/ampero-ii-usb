package com.renatovalentim.amperousb.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.drawText
import com.composables.icons.lucide.*
import kotlin.math.cos
import kotlin.math.sin

/*
 * Interface icons come from Lucide (ISC licence), drawn with a thinner stroke to match the Stage app's
 * line weight. Only the chain I/O hexagon and the "Edit Patch" sphere (also the app icon) are drawn here.
 */

/** Stroke width (in the 24-unit icon grid) used for every Lucide icon. */
val ICON_STROKE: Float get() = UiSpec.ICON_STROKE

@Composable
fun Glyph(modifier: Modifier, draw: DrawScope.(Stroke) -> Unit) {
    Canvas(modifier) {
        val st = Stroke(width = size.minDimension * ICON_STROKE / 24f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        draw(st)
    }
}

/** Same icon with every stroke set to [width]. */
fun ImageVector.withStroke(width: Float): ImageVector {
    val b = ImageVector.Builder(name, defaultWidth, defaultHeight, viewportWidth, viewportHeight, tintColor, tintBlendMode, autoMirror)
    fun copy(g: VectorGroup) {
        g.forEach { n ->
            when (n) {
                is VectorPath -> b.addPath(n.pathData, n.pathFillType, n.name, n.fill, n.fillAlpha, n.stroke, n.strokeAlpha,
                    if (n.stroke != null) width else n.strokeLineWidth, n.strokeLineCap, n.strokeLineJoin, n.strokeLineMiter,
                    n.trimPathStart, n.trimPathEnd, n.trimPathOffset)
                is VectorGroup -> {
                    b.addGroup(n.name, n.rotation, n.pivotX, n.pivotY, n.scaleX, n.scaleY, n.translationX, n.translationY, n.clipPathData)
                    copy(n); b.clearGroup()
                }
            }
        }
    }
    copy(root)
    return b.build()
}

@Composable
fun LineIcon(icon: ImageVector, color: Color, modifier: Modifier) {
    val thin = remember(icon) { icon.withStroke(ICON_STROKE) }
    Icon(thin, contentDescription = null, modifier = modifier, tint = color)
}

/** Icon of an effect category (DYN, AMP, …). */
fun moduleVector(module: String): ImageVector = when (module.uppercase()) {
    "DYN" -> Lucide.Waves
    "FREQ" -> Lucide.AudioWaveform
    "WAH" -> Lucide.GlassWater
    "DRV" -> Lucide.Zap
    "AMP" -> Lucide.Radio
    "PRE AMP" -> Lucide.Gauge
    "CAB" -> Lucide.Speaker
    "IR" -> Lucide.Speaker
    "EQ" -> Lucide.SlidersVertical
    "MOD" -> Lucide.Infinity
    "DLY" -> Lucide.Repeat
    "RVB" -> Lucide.Sparkles
    "VOL" -> Lucide.Volume2
    "FX LOOP", "FX SND", "FX RTN" -> Lucide.RefreshCw
    "CLONE" -> Lucide.Copy
    "NAM" -> Lucide.Brain
    else -> Lucide.Circle
}

@Composable
fun ModuleIcon(module: String, color: Color, modifier: Modifier) {
    // pedal-screen look: wah bucket, clipped wave, amp head, volume pedal, echoes, room; the rest from Lucide
    when (module.uppercase()) {
        "WAH" -> WahGlyph(color, modifier)
        "DRV" -> DriveGlyph(color, modifier)
        "AMP" -> AmpGlyph(color, modifier)
        "VOL" -> VolumeGlyph(color, modifier)
        "DLY" -> DelayGlyph(color, modifier)
        "RVB" -> ReverbGlyph(color, modifier)
        "FREQ" -> FreqGlyph(color, modifier)
        "PRE AMP" -> PreAmpGlyph(color, modifier)
        "CAB" -> CabGlyph(color, modifier)
        "IR" -> IrGlyph(color, modifier)
        "MOD" -> ModGlyph(color, modifier)
        "FX SND" -> FxLoopGlyph(color, modifier, upDashed = false, downDashed = true)
        "FX RTN" -> FxLoopGlyph(color, modifier, upDashed = true, downDashed = false)
        "FX LOOP" -> FxLoopGlyph(color, modifier, upDashed = false, downDashed = false)
        "CLONE" -> CloneGlyph(color, modifier)
        "NAM" -> NamGlyph(color, modifier)
        else -> LineIcon(moduleVector(module), color, modifier)
    }
}

/** Modules drawn by hand (generic objects); the others come from Lucide. */
val HAND_DRAWN_MODULES: Set<String> = setOf("WAH", "DRV", "AMP", "VOL", "DLY", "RVB", "FREQ", "PRE AMP", "CAB", "IR", "MOD", "FX SND", "FX RTN", "FX LOOP", "CLONE", "NAM")

/** Three overlapping zigzags: frequency-based effects (filters, pitch). */
@Composable
private fun FreqGlyph(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    // three parallel zigzags, well apart (regression: the lower two overlapped)
    for (y in listOf(8f, 13f, 18f)) {
        drawPath(Path().apply {
            var x = 2.5f
            moveTo(x * u, y * u)
            var up = true
            while (x < 21f) { x = minOf(x + 3.2f, 21.5f); lineTo(x * u, (if (up) y - 2.6f else y) * u); up = !up }
        }, color, style = st)
    }
}

/** Amp head with three valves standing on top. */
@Composable
private fun PreAmpGlyph(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    drawRoundRect(color, p(2.5f, 11f), Size(19f * u, 9.5f * u), CornerRadius(1.8f * u), style = st)
    drawLine(color, p(5f, 13.6f), p(19f, 13.6f), st.width, StrokeCap.Round)
    for (x in listOf(6.8f, 10.3f, 13.7f, 17.2f)) drawCircle(color, 0.8f * u, p(x, 17f), style = st)
    for (x in listOf(7.5f, 12f, 16.5f)) drawRoundRect(color, p(x - 1.4f, 4f), Size(2.8f * u, 7f * u), CornerRadius(1.4f * u), style = st)
}

/** Speaker cabinet from the front: square box, cone and dust cap. */
@Composable
private fun CabGlyph(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    drawRoundRect(color, Offset(3f * u, 3f * u), Size(18f * u, 18f * u), CornerRadius(2.5f * u), style = st)
    drawCircle(color, 6.2f * u, Offset(12f * u, 12f * u), style = st)
    drawCircle(color, 2.6f * u, Offset(12f * u, 12f * u), style = st)
}

/** Impulse response: axes and a spike that rings down. */
@Composable
private fun IrGlyph(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    drawPath(Path().apply { moveTo(3f * u, 3f * u); lineTo(3f * u, 20f * u); lineTo(21.5f * u, 20f * u) }, color, style = st)
    drawPath(Path().apply {
        moveTo(3f * u, 19f * u); lineTo(4.4f * u, 19f * u); lineTo(5f * u, 5f * u); lineTo(5.8f * u, 16.5f * u)
        val amps = listOf(13f, 17.5f, 14.5f, 18f, 16f, 18.6f, 17.2f, 18.8f, 18.2f, 19f)
        amps.forEachIndexed { i, a -> lineTo((6.6f + i * 1.45f) * u, a * u) }
        lineTo(21.5f * u, 19f * u)
    }, color, style = st)
}

/** Square wave: modulation. */
@Composable
private fun ModGlyph(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    drawPath(Path().apply {
        moveTo(2.5f * u, 16f * u)
        var x = 2.5f
        repeat(3) { lineTo(x * u, 8f * u); lineTo((x + 3.2f) * u, 8f * u); lineTo((x + 3.2f) * u, 16f * u); lineTo((x + 6.4f) * u, 16f * u); x += 6.4f }
    }, color, style = st)
}

/** Send goes up, return comes down; the side not used by the block is dashed. */
@Composable
private fun FxLoopGlyph(color: Color, modifier: Modifier, upDashed: Boolean, downDashed: Boolean) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    val dash = Stroke(st.width, cap = StrokeCap.Butt, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2f * u, 1.6f * u)))
    drawPath(Path().apply { moveTo(9f * u, 21f * u); lineTo(9f * u, 4f * u) }, color, style = if (upDashed) dash else st)
    drawPath(Path().apply { moveTo(5.5f * u, 7.5f * u); lineTo(9f * u, 3.5f * u); lineTo(12.5f * u, 7.5f * u) }, color, style = st)
    drawPath(Path().apply { moveTo(15f * u, 3f * u); lineTo(15f * u, 20f * u) }, color, style = if (downDashed) dash else st)
    drawPath(Path().apply { moveTo(11.5f * u, 16.5f * u); lineTo(15f * u, 20.5f * u); lineTo(18.5f * u, 16.5f * u) }, color, style = st)
}

/** A cube: a captured (cloned) piece of gear. */
@Composable
private fun CloneGlyph(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    drawPath(Path().apply { moveTo(12f * u, 2.5f * u); lineTo(20.5f * u, 7.2f * u); lineTo(20.5f * u, 16.8f * u); lineTo(12f * u, 21.5f * u)
        lineTo(3.5f * u, 16.8f * u); lineTo(3.5f * u, 7.2f * u); close() }, color, style = st)
    drawPath(Path().apply { moveTo(3.5f * u, 7.2f * u); lineTo(12f * u, 11.9f * u); lineTo(20.5f * u, 7.2f * u); moveTo(12f * u, 11.9f * u); lineTo(12f * u, 21.5f * u) }, color, style = st)
    for (k in 1..2) { val t = k / 3f; drawLine(color, p(3.5f, 7.2f + 9.6f * t), p(12f, 11.9f + 9.6f * t), st.width * 0.8f, StrokeCap.Round) }
}

/** A box with the letters NAM. */
@Composable
private fun NamGlyph(color: Color, modifier: Modifier) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val st = Stroke(width = size.minDimension * ICON_STROKE / 24f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(color, Offset(2.5f * u, 2.5f * u), Size(19f * u, 19f * u), CornerRadius(4f * u), style = st)
        val t = measurer.measure("NAM", androidx.compose.ui.text.TextStyle(color = color, fontFamily = AppFont, fontSize = 40.sp))
        val f = expNumberScale(7.2f * u, t.firstBaseline)
        translate(12f * u - t.size.width * f / 2f, 15.2f * u - t.firstBaseline * f) { scale(f, pivot = Offset.Zero) { drawText(t) } }
    }
}

@Composable
private fun WahGlyph(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    // wah seen from the front: tapered body with a rounded bottom, a rim band at the top and two ribs
    val u = size.minDimension / 24f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    drawPath(Path().apply {
        moveTo(6f * u, 3.5f * u); lineTo(18f * u, 3.5f * u); lineTo(16.4f * u, 19.4f * u); quadraticBezierTo(16.2f * u, 21f * u, 14.6f * u, 21f * u)
        lineTo(9.4f * u, 21f * u); quadraticBezierTo(7.8f * u, 21f * u, 7.6f * u, 19.4f * u); close()
    }, color, style = st)
    drawLine(color, p(6.4f, 6.5f), p(17.6f, 6.5f), st.width, StrokeCap.Round)
    drawLine(color, p(10.4f, 9.5f), p(10.6f, 17.8f), st.width, StrokeCap.Round)
    drawLine(color, p(13.6f, 9.5f), p(13.4f, 17.8f), st.width, StrokeCap.Round)
}

/** Clipped (soft square) wave: two flat-topped pulses. */
@Composable
private fun DriveGlyph(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    drawPath(Path().apply {
        moveTo(2.5f * u, 16.5f * u)
        var x = 2.5f
        repeat(2) {
            lineTo((x + 1.6f) * u, 16.5f * u)
            cubicTo((x + 2.4f) * u, 16.5f * u, (x + 2.8f) * u, 16.1f * u, (x + 3f) * u, 15.3f * u)
            lineTo((x + 4.2f) * u, 8.7f * u)
            cubicTo((x + 4.4f) * u, 7.9f * u, (x + 4.8f) * u, 7.5f * u, (x + 5.6f) * u, 7.5f * u)
            lineTo((x + 7f) * u, 7.5f * u)
            cubicTo((x + 7.8f) * u, 7.5f * u, (x + 8.2f) * u, 7.9f * u, (x + 8.4f) * u, 8.7f * u)
            lineTo((x + 9.6f) * u, 15.3f * u)
            cubicTo((x + 9.8f) * u, 16.1f * u, (x + 10.2f) * u, 16.5f * u, (x + 11f) * u, 16.5f * u)
            x += 9.5f
        }
    }, color, style = st)
}

/** Amp head: cabinet with a top panel line and four knobs. */
@Composable
private fun AmpGlyph(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    drawRoundRect(color, p(2.5f, 7f), Size(19f * u, 11f * u), CornerRadius(2f * u), style = st)
    drawLine(color, p(5f, 9.8f), p(19f, 9.8f), st.width, StrokeCap.Round)
    for (x in listOf(6.8f, 10.3f, 13.7f, 17.2f)) drawCircle(color, 0.9f * u, p(x, 14.2f), style = st)
}

/** Volume pedal: short tilted plate on a pivot, base, rising level bars. */
@Composable
private fun VolumeGlyph(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    // volume pedal from the side: a long treadle hinged at the heel over the base, level bars under the toe
    val u = size.minDimension / 24f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    drawPath(Path().apply { // base
        moveTo(2.5f * u, 20.5f * u); lineTo(2.5f * u, 17f * u); quadraticBezierTo(2.5f * u, 15.5f * u, 4f * u, 15.5f * u)
        lineTo(21.5f * u, 15.5f * u); lineTo(21.5f * u, 20.5f * u); close()
    }, color, style = st)
    drawPath(Path().apply { // treadle: wedge from the heel up to the toe
        moveTo(3f * u, 14.6f * u); lineTo(20.5f * u, 6.5f * u); quadraticBezierTo(21.6f * u, 6.2f * u, 21.4f * u, 7.4f * u)
        lineTo(21f * u, 8.6f * u); lineTo(4.6f * u, 15.5f * u)
    }, color, style = st)
    for ((i, h) in listOf(1.2f, 2.2f, 3.2f).withIndex()) drawLine(color, p(13.5f + i * 2.4f, 19f), p(13.5f + i * 2.4f, 19f - h), st.width, StrokeCap.Round)
}

/** Echoes: three overlapping circles getting smaller. */
@Composable
private fun DelayGlyph(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    drawCircle(color, 6.3f * u, Offset(9f * u, 12f * u), style = st)
    drawCircle(color, 4.4f * u, Offset(13.6f * u, 12f * u), style = st)
    drawCircle(color, 2.9f * u, Offset(17f * u, 12f * u), style = st)
}

/** Room: wireframe cube in perspective. */
@Composable
private fun ReverbGlyph(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    drawRect(color, p(3.5f, 7.5f), Size(11f * u, 11f * u), style = st)
    drawPath(Path().apply { moveTo(8.5f * u, 15.5f * u); lineTo(8.5f * u, 4.5f * u); lineTo(19.5f * u, 4.5f * u); lineTo(19.5f * u, 15.5f * u); close() }, color, style = st)
    for ((a, b) in listOf(p(3.5f, 7.5f) to p(8.5f, 4.5f), p(14.5f, 7.5f) to p(19.5f, 4.5f), p(14.5f, 18.5f) to p(19.5f, 15.5f), p(3.5f, 18.5f) to p(8.5f, 15.5f)))
        drawLine(color, a, b, st.width, StrokeCap.Round)
}

@Composable
fun PowerIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.Power, color, modifier)

@Composable
fun ChevronIcon(left: Boolean, color: Color, modifier: Modifier) = LineIcon(if (left) Lucide.ChevronLeft else Lucide.ChevronRight, color, modifier)

@Composable
fun DoubleChevronIcon(color: Color, modifier: Modifier, left: Boolean = false) =
    LineIcon(if (left) Lucide.ChevronsLeft else Lucide.ChevronsRight, color, modifier)

@Composable
fun PlusIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.Plus, color, modifier)

@Composable
fun CloseIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.X, color, modifier)

@Composable
fun CheckIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.Check, color, modifier)

@Composable
fun SearchIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.Search, color, modifier)

@Composable
fun ListViewIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.List, color, modifier)

@Composable
fun GridViewIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.LayoutGrid, color, modifier)

@Composable
fun PlayIcon(playing: Boolean, color: Color, modifier: Modifier) = LineIcon(if (playing) Lucide.Square else Lucide.Play, color, modifier)

@Composable
fun SaveIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.Save, color, modifier)

@Composable
fun MetronomeIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    // body: narrow top, wide bottom (a real metronome), pendulum leaning out to the right
    drawPath(Path().apply {
        moveTo(14.6f * u, 9f * u); lineTo(13.4f * u, 3.6f * u); quadraticBezierTo(13.2f * u, 2.8f * u, 12.4f * u, 2.8f * u)
        lineTo(10.6f * u, 2.8f * u); quadraticBezierTo(9.8f * u, 2.8f * u, 9.6f * u, 3.6f * u)
        lineTo(6f * u, 19.8f * u); quadraticBezierTo(5.8f * u, 21f * u, 7f * u, 21f * u)
        lineTo(16.6f * u, 21f * u); quadraticBezierTo(17.8f * u, 21f * u, 17.6f * u, 19.8f * u); lineTo(16.6f * u, 15.6f * u)
    }, color, style = st)
    drawLine(color, Offset(11.6f * u, 17.4f * u), Offset(19.4f * u, 6.2f * u), st.width, StrokeCap.Round)
}

@Composable
fun SpeakerIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.Volume2, color, modifier)

@Composable
fun SceneIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.Clapperboard, color, modifier)

@Composable
fun ListEditIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    // three text lines getting shorter, and a pen across them (Stage "rename" icon shape)
    drawLine(color, Offset(2.5f * u, 6.5f * u), Offset(15f * u, 6.5f * u), st.width, StrokeCap.Round)
    drawLine(color, Offset(2.5f * u, 12f * u), Offset(12.5f * u, 12f * u), st.width, StrokeCap.Round)
    drawLine(color, Offset(2.5f * u, 17.5f * u), Offset(10f * u, 17.5f * u), st.width, StrokeCap.Round)
    drawPath(Path().apply {
        moveTo(20.2f * u, 3f * u); lineTo(21.8f * u, 3.8f * u); lineTo(15.6f * u, 18.6f * u); lineTo(14.4f * u, 20.6f * u)
        lineTo(14.2f * u, 18.2f * u); close()
    }, color, style = st)
}

@Composable
fun RoutingIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.Workflow, color, modifier)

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

/** Presets tab: a shelf of books (Renato's pick); it was a cloud while the tab was "Cloud". */
val NAV_PRESETS_ICON: ImageVector get() = Lucide.LibraryBig

@Composable
fun NavIcon(kind: Int, color: Color, modifier: Modifier) {
    when (kind) {
        0 -> SphereIcon(color, modifier)
        1 -> LineIcon(NAV_PRESETS_ICON, color, modifier) // presets live on the pedal now, not in a cloud
        2 -> LineIcon(Lucide.Drum, color, modifier)
        3 -> LineIcon(Lucide.Settings, color, modifier)
        else -> LineIcon(Lucide.User, color, modifier)
    }
}

/** "Edit Patch" striped sphere (same drawing as the launcher icon). */
@Composable
fun SphereIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    val c = center
    when (0) {
        0 -> { // edit patch: striped sphere
            drawCircle(color, 0.4f * w, c, style = st)
            for (k in -2..2) {
                val o = k * 0.13f * w
                drawLine(color, Offset(c.x - 0.26f * w + o, c.y + 0.3f * h), Offset(c.x + 0.26f * w + o, c.y - 0.3f * h), st.width * 0.7f, StrokeCap.Round)
            }
        }
        else -> {}
    }
}

// ---- patch settings icons (generic hardware: a stomp switch, a knob, an expression pedal)

/** Stomp footswitch from the side: square cap, short stem, rounded nut, long flat base (patch settings icon). */
@Composable
fun FootswitchIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    drawRoundRect(color, p(7.5f, 2.5f), Size(9f * u, 6.5f * u), CornerRadius(1f * u), style = st)
    drawLine(color, p(10f, 9f), p(10f, 13f), st.width, StrokeCap.Round)
    drawLine(color, p(14f, 9f), p(14f, 13f), st.width, StrokeCap.Round)
    drawPath(Path().apply {
        moveTo(6.5f * u, 15.6f * u); cubicTo(6.5f * u, 14.2f * u, 7.5f * u, 13f * u, 8.9f * u, 13f * u)
        lineTo(15.1f * u, 13f * u); cubicTo(16.5f * u, 13f * u, 17.5f * u, 14.2f * u, 17.5f * u, 15.6f * u)
    }, color, style = st)
    drawRoundRect(color, p(2f, 15.6f), Size(20f * u, 3.9f * u), CornerRadius(1.7f * u), style = st)
}

/** Knob seen from above with its pointer at the top. */
@Composable
fun KnobIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    drawCircle(color, 9.6f * u, Offset(12f * u, 12f * u), style = st)
    drawPath(Path().apply { moveTo(12f * u, 5.6f * u); lineTo(10.4f * u, 8.4f * u); lineTo(13.6f * u, 8.4f * u); close() }, color)
}

/** MIDI DIN socket (pins in an arc) open at the bottom with an arrow going in: patch MIDI messages. */
@Composable
fun MidiInIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    val r = 9.3f * u
    drawArc(color, 114.1f, 311.8f, false, p(12f, 12.11f) - Offset(r, r), Size(2 * r, 2 * r), style = st)
    drawLine(color, p(12f, 15.5f), p(12f, 21.8f), st.width, StrokeCap.Round)
    drawPath(Path().apply { moveTo(9.6f * u, 19.5f * u); lineTo(12f * u, 21.9f * u); lineTo(14.4f * u, 19.5f * u) }, color, style = st)
    for ((x, y) in listOf(7.4f to 11.6f, 8.9f to 8.2f, 12f to 6.9f, 15.1f to 8.2f, 16.6f to 11.6f, 12f to 11.4f))
        drawCircle(color, 0.9f * u, p(x, y), style = st)
}

/** Font size of the EXP number in icon units (of 24), independent of the phone's font size setting. */
const val EXP_NUMBER_SIZE: Float = 10.5f

/** Scale that turns a number laid out with ascent [ascentPx] into a font of [fontPx] (Roboto ascent ≈ 0.93 em). */
fun expNumberScale(fontPx: Float, ascentPx: Float): Float = if (ascentPx <= 0f) 1f else fontPx * 0.93f / ascentPx

/** Expression pedal from the side: tilted plate over a heel pivot, a link to the number, flat base with a raised toe end. */
@Composable
fun ExpPedalIcon(n: Int, color: Color, modifier: Modifier) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val st = Stroke(width = size.minDimension * ICON_STROKE / 24f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        rotate(-21f, pivot = p(12f, 8f)) { drawRoundRect(color, p(3f, 6.6f), Size(19f * u, 3.6f * u), CornerRadius(1.8f * u), style = st) }
        drawCircle(color, 1.7f * u, p(5.4f, 13.4f), style = st)
        drawLine(color, p(7.1f, 13.4f), p(11.5f, 13.4f), st.width, StrokeCap.Round)
        drawPath(Path().apply {
            moveTo(3.4f * u, 14.9f * u); lineTo(3.4f * u, 19.6f * u); lineTo(19.6f * u, 19.6f * u)
            cubicTo(20.7f * u, 19.6f * u, 21.2f * u, 19f * u, 21f * u, 18f * u)
        }, color, style = st)
        // the number stands on the base, right of the link. It is scaled to a fixed size in icon units, so the
        // phone's font size setting cannot blow it up (regression: it ran over the base on the phone)
        val t = measurer.measure(n.toString(), androidx.compose.ui.text.TextStyle(color = color, fontFamily = AppFont, fontSize = 40.sp))
        val f = expNumberScale(EXP_NUMBER_SIZE * u, t.firstBaseline)
        val left = 15.8f * u - t.size.width * f / 2f
        val top = 18.4f * u - t.firstBaseline * f
        translate(left, top) { scale(f, pivot = Offset.Zero) { drawText(t) } }
    }
}
