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
fun MetronomeIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.Timer, color, modifier)

@Composable
fun SpeakerIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.Volume2, color, modifier)

@Composable
fun SceneIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.Clapperboard, color, modifier)

@Composable
fun ListEditIcon(color: Color, modifier: Modifier) = LineIcon(Lucide.PenLine, color, modifier)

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

@Composable
fun NavIcon(kind: Int, color: Color, modifier: Modifier) {
    when (kind) {
        0 -> SphereIcon(color, modifier)
        1 -> LineIcon(Lucide.CloudDownload, color, modifier)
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

/** Stomp footswitch seen from the side: cap, stem, nut plate and base. */
@Composable
fun FootswitchIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    fun r(x0: Float, y0: Float, x1: Float, y1: Float, rad: Float) = drawRoundRect(color, Offset(x0 * u, y0 * u),
        androidx.compose.ui.geometry.Size((x1 - x0) * u, (y1 - y0) * u), androidx.compose.ui.geometry.CornerRadius(rad * u), style = st)
    r(7.5f, 2.5f, 16.5f, 8f, 1.4f)                       // cap
    drawLine(color, Offset(9.5f * u, 5.25f * u), Offset(14.5f * u, 5.25f * u), st.width, StrokeCap.Round) // cap ring
    r(10.5f, 8f, 13.5f, 12.5f, 0.4f)                     // stem
    r(5f, 12.5f, 19f, 15f, 1.25f)                        // nut
    r(3f, 16.5f, 21f, 21.5f, 1.4f)                       // base
}

/** Knob seen from above with its pointer at the top. */
@Composable
fun KnobIcon(color: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val u = size.minDimension / 24f
    drawCircle(color, 9.5f * u, Offset(12f * u, 12f * u), style = st)
    drawPath(Path().apply { moveTo(12f * u, 5.5f * u); lineTo(10.2f * u, 8.8f * u); lineTo(13.8f * u, 8.8f * u); close() }, color)
}

/** Expression pedal from the side (heel pivot, raised toe) with its number at the toe. */
@Composable
fun ExpPedalIcon(n: Int, color: Color, modifier: Modifier) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val side = minOf(maxWidth, maxHeight)
        Glyph(androidx.compose.ui.Modifier.matchParentSize()) { st ->
            val u = size.minDimension / 24f
            drawRoundRect(color, Offset(2.5f * u, 15.5f * u), androidx.compose.ui.geometry.Size(19f * u, 4.5f * u),
                androidx.compose.ui.geometry.CornerRadius(1.2f * u), style = st)
            // pedal plate: heel at the left, toe raised to the right
            val plate = Path().apply {
                moveTo(4f * u, 13.6f * u); lineTo(16.5f * u, 6.2f * u)
                quadraticBezierTo(17.8f * u, 5.6f * u, 18.2f * u, 6.9f * u); lineTo(18.4f * u, 7.6f * u)
                quadraticBezierTo(18.6f * u, 8.6f * u, 17.6f * u, 9.1f * u); lineTo(7f * u, 15.2f * u)
            }
            drawPath(plate, color, style = st)
            drawCircle(color, 2f * u, Offset(5.2f * u, 13.4f * u), style = st)
        }
        // the number sits under the raised toe, like the Stage icon
        androidx.compose.material3.Text(n.toString(), color = color, fontFamily = AppFont,
            fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { (side * 0.38f).toSp() },
            lineHeight = with(androidx.compose.ui.platform.LocalDensity.current) { (side * 0.38f).toSp() },
            modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.TopStart)
                .offset(x = side * (19.5f / 24f), y = side * (8.6f / 24f)))
    }
}
