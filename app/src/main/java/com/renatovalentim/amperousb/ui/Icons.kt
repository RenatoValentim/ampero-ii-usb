package com.renatovalentim.amperousb.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Offset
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
    "IR" -> Lucide.Activity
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
fun ModuleIcon(module: String, color: Color, modifier: Modifier) = LineIcon(moduleVector(module), color, modifier)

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

/** Stomp footswitch from the side, as in Renato's sketch: wide cap, two-post stem, nut, flared base. */
@Composable
fun FootswitchIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    // cap: slightly rounded, wider than tall
    drawRoundRect(color, p(5.5f, 2.5f), androidx.compose.ui.geometry.Size(12.5f * u, 6.5f * u), androidx.compose.ui.geometry.CornerRadius(1f * u), style = st)
    // stem: two posts
    drawLine(color, p(9.5f, 9f), p(9.5f, 13.5f), st.width, StrokeCap.Round)
    drawLine(color, p(14f, 9f), p(14f, 13.5f), st.width, StrokeCap.Round)
    // nut: low rounded block on the base
    drawPath(Path().apply {
        moveTo(6.5f * u, 16f * u); lineTo(6.5f * u, 15f * u); quadraticBezierTo(6.5f * u, 13.5f * u, 8f * u, 13.5f * u)
        lineTo(16.5f * u, 13.5f * u); quadraticBezierTo(18f * u, 13.5f * u, 18.6f * u, 15f * u); lineTo(19f * u, 16f * u)
    }, color, style = st)
    // base: flat bottom, rounded left end, flared right end
    drawPath(Path().apply {
        moveTo(3.5f * u, 16f * u); lineTo(21f * u, 16f * u); lineTo(22.5f * u, 19.5f * u)
        lineTo(3.5f * u, 20f * u); quadraticBezierTo(2f * u, 20f * u, 2f * u, 18.5f * u); lineTo(2f * u, 17.5f * u)
        quadraticBezierTo(2f * u, 16f * u, 3.5f * u, 16f * u); close()
    }, color, style = st)
}

/** Knob seen from above with its pointer at the top. */
@Composable
fun KnobIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    drawCircle(color, 9.5f * u, Offset(12f * u, 12f * u), style = st)
    drawPath(Path().apply { moveTo(12f * u, 5.5f * u); lineTo(10.2f * u, 8.8f * u); lineTo(13.8f * u, 8.8f * u); close() }, color)
}

/** Expression pedal from the side, as in Renato's sketch: rounded base, long plate from the heel pivot to a hooked toe, number under the toe. */
@Composable
fun ExpPedalIcon(n: Int, color: Color, modifier: Modifier) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val side = minOf(maxWidth, maxHeight)
        Glyph(androidx.compose.ui.Modifier.matchParentSize()) { st ->
            val u = size.minDimension / 24f
            fun p(x: Float, y: Float) = Offset(x * u, y * u)
            // base: flat bottom, rounded top corners
            drawPath(Path().apply {
                moveTo(2.5f * u, 20.5f * u); lineTo(2.5f * u, 17.5f * u); quadraticBezierTo(2.5f * u, 15.5f * u, 4.5f * u, 15.5f * u)
                lineTo(19.5f * u, 15.5f * u); quadraticBezierTo(21.5f * u, 15.5f * u, 21.5f * u, 17.5f * u); lineTo(21.5f * u, 20.5f * u); close()
            }, color, style = st)
            // plate: long rounded bar rising to the right, the toe hooks down
            drawPath(Path().apply {
                moveTo(3.2f * u, 13.6f * u); quadraticBezierTo(2.6f * u, 11.8f * u, 4.2f * u, 11f * u)
                lineTo(17.8f * u, 4.2f * u); quadraticBezierTo(19.6f * u, 3.4f * u, 20.4f * u, 4.8f * u)
                lineTo(20.8f * u, 5.6f * u); quadraticBezierTo(21.2f * u, 6.6f * u, 20f * u, 7f * u)
                lineTo(19.2f * u, 7.4f * u)
            }, color, style = st)
            // heel pivot and the plate's underside
            drawCircle(color, 1.7f * u, p(4.6f, 13.8f), style = st)
            drawLine(color, p(6.6f, 13.2f), p(10.6f, 12.6f), st.width, StrokeCap.Round)
        }
        // the number sits under the toe, between the plate and the base
        androidx.compose.material3.Text(n.toString(), color = color, fontFamily = AppFont,
            fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { (side * 0.32f).toSp() },
            lineHeight = with(androidx.compose.ui.platform.LocalDensity.current) { (side * 0.32f).toSp() },
            modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.TopStart)
                .offset(x = side * (12f / 24f), y = side * (7.2f / 24f)))
    }
}
