package com.renatovalentim.amperousb.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

/**
 * The Ampero II Stage (MP-350) seen from above, from Renato's outline: 7 connectors on the top edge only
 * (1 on the left, 4 in the middle, 2 on the right), screen, two knobs, the small knob, the footswitch strip
 * and the built-in expression pedal. The part being edited lights up in gold.
 */
object DeviceGeometry {
    const val W: Float = 245f
    const val H: Float = 114f
    const val TOP: Float = 8f
    /** Footswitch centres (FS1..FS4) in outline units. */
    val FS: List<Offset> = listOf(Offset(23f, 97f), Offset(68f, 97f), Offset(113f, 97f), Offset(158f, 97f))
    const val FS_R: Float = 7.5f
    /** Connector centres on the top edge, left to right; the last one is the EXP/CTRL jack (EXP 3). */
    val JACKS: List<Float> = listOf(30f, 97f, 110f, 123f, 136f, 170f, 183f)
    const val EXP_CTRL_JACK: Int = 6
    /** Built-in pedal's left edge: top and bottom line up, the bevel point sits further left. */
    const val PEDAL_TOP_X: Float = 198f
    const val PEDAL_BOTTOM_X: Float = 198f
    const val PEDAL_BEVEL_X: Float = 190f
    /** The built-in pedal works as EXP 1 and EXP 2; EXP 3 is the EXP/CTRL jack. */
    fun expIsPedal(exp: Int): Boolean = exp == 0 || exp == 1

    /** Footswitch under a tap at [p] (outline units), or null. Generous radius for fingers. */
    fun fsAt(p: Offset): Int? = FS.indexOfFirst { hypot(it.x - p.x, it.y - p.y) <= FS_R * 2.2f }.takeIf { it >= 0 }
}

/** Where the pedal's left edge crosses the footswitch strip line (y = 80). */
private const val PEDAL_X_AT_80: Float = 190f + 8f * (80f - 27f) / 83f

@Composable
fun DevicePicture(modifier: Modifier = Modifier, selectedFs: Int? = null, selectedExp: Int? = null, onFs: ((Int) -> Unit)? = null) {
    val g = DeviceGeometry
    val base = Modifier.fillMaxWidth().widthIn(max = 360.dp).aspectRatio(g.W / g.H).then(modifier)
    val tap = if (onFs != null) Modifier.pointerInput(Unit) {
        detectTapGestures { pt -> val k = size.width / g.W; g.fsAt(Offset(pt.x / k, pt.y / k))?.let(onFs) }
    } else Modifier
    Canvas(base.then(tap)) {
        val k = size.width / g.W
        fun o(x: Float, y: Float) = Offset(x * k, y * k)
        val line = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thin = Stroke(width = 0.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val c = Color(0xFF9A9AA0)
        val gold = Gold
        val glow = Gold.copy(alpha = 0.18f)
        val pedalOn = selectedExp != null && g.expIsPedal(selectedExp)
        // connectors: seen from above only the part sticking out of the top edge shows (open at the bottom)
        g.JACKS.forEachIndexed { i, x ->
            val on = selectedExp == 2 && i == g.EXP_CTRL_JACK
            val bump = Path().apply {
                moveTo((x - 4.5f) * k, g.TOP * k); lineTo((x - 4.5f) * k, (g.TOP - 2f) * k)
                quadraticBezierTo((x - 4.5f) * k, (g.TOP - 4f) * k, (x - 2.5f) * k, (g.TOP - 4f) * k)
                lineTo((x + 2.5f) * k, (g.TOP - 4f) * k); quadraticBezierTo((x + 4.5f) * k, (g.TOP - 4f) * k, (x + 4.5f) * k, (g.TOP - 2f) * k)
                lineTo((x + 4.5f) * k, g.TOP * k)
            }
            if (on) drawCircle(glow, 7f * k, o(x, g.TOP - 2f))
            drawPath(bump, if (on) gold else c, style = if (on) line else thin)
        }
        // pedal area: everything right of its left edge, sharing the body's own top, right and bottom edges
        // its left edge (Renato's outline): bevelled in at the top, then back out so the bottom is as wide as the top
        val pedal = Path().apply { moveTo(198f * k, g.TOP * k); lineTo(235f * k, g.TOP * k); quadraticBezierTo(240f * k, g.TOP * k, 240f * k, (g.TOP + 5f) * k)
            lineTo(240f * k, 105f * k); quadraticBezierTo(240f * k, 110f * k, 235f * k, 110f * k); lineTo(198f * k, 110f * k); lineTo(190f * k, 27f * k); close() }
        if (pedalOn) drawPath(pedal, glow)
        // body
        drawRoundRect(c, o(3f, g.TOP), Size(237f * k, 102f * k), CornerRadius(5f * k), style = line)
        // footswitch strip
        drawLine(c, o(3f, 80f), o(PEDAL_X_AT_80, 80f), thin.width)
        drawRoundRect(c, o(177f, 28f), Size(6f * k, 16f * k), CornerRadius(2f * k), style = thin) // small button beside the pedal
        // screen and knobs
        drawRoundRect(c, o(50f, 14f), Size(83f * k, 50f * k), CornerRadius(3f * k), style = line)
        drawCircle(c, 9f * k, o(26f, 36f), style = line)
        drawCircle(c, 9f * k, o(155f, 36f), style = line)
        drawCircle(c, 4.5f * k, o(155f, 68f), style = line)
        // footswitches
        g.FS.forEachIndexed { i, p ->
            val on = selectedFs == i
            if (on) drawCircle(glow, g.FS_R * 1.9f * k, o(p.x, p.y), style = Fill)
            drawCircle(if (on) gold else c, g.FS_R * k, o(p.x, p.y), style = line)
            drawCircle(if (on) gold else c, g.FS_R * 0.55f * k, o(p.x, p.y), style = thin)
        }
        // built-in expression pedal: its left edge and the faceted treadle (from the outline)
        val pc = if (pedalOn) gold else c
        drawLine(pc, o(198f, g.TOP), o(190f, 27f), line.width, StrokeCap.Round)
        drawLine(pc, o(190f, 27f), o(198f, 110f), line.width, StrokeCap.Round)
        val pts = mapOf('A' to (198f to 8f), 'B' to (207f to 33f), 'C' to (240f to 20f), 'D' to (219f to 45f), 'E' to (203f to 58f), 'F' to (240f to 52f),
            'G' to (210f to 82f), 'H' to (229f to 72f), 'I' to (240f to 98f), 'J' to (199f to 110f))
        for (e in listOf("AB", "BC", "BD", "BE", "DE", "EF", "EG", "GF", "GH", "HI", "GI", "GJ")) {
            val (x1, y1) = pts.getValue(e[0]); val (x2, y2) = pts.getValue(e[1])
            drawLine(pc, o(x1, y1), o(x2, y2), thin.width, StrokeCap.Round)
        }
        if (pedalOn) drawPath(pedal, gold, style = line)
    }
}
