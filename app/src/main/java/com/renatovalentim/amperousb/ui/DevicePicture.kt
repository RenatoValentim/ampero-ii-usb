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
 * The Ampero II Stage (MP-350) seen from the front, from Renato's outline: screen, two knobs, the small
 * knob, four footswitches and the built-in expression pedal. The part being edited lights up in gold.
 */
object DeviceGeometry {
    const val W: Float = 245f
    const val H: Float = 114f
    /** Footswitch centres (FS1..FS4) in outline units. */
    val FS: List<Offset> = listOf(Offset(23f, 97f), Offset(68f, 97f), Offset(113f, 97f), Offset(158f, 97f))
    const val FS_R: Float = 7.5f
    /** EXP 2 / EXP 3 jacks on the top edge (EXP 1 is the built-in pedal). */
    val EXP_JACKS: List<Offset> = listOf(Offset(171f, 6f), Offset(184f, 6f))

    /** Footswitch under a tap at [p] (outline units), or null. Generous radius for fingers. */
    fun fsAt(p: Offset): Int? = FS.indexOfFirst { hypot(it.x - p.x, it.y - p.y) <= FS_R * 2.2f }.takeIf { it >= 0 }
}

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
        // top-edge jacks / buttons
        listOf(97f, 108f, 145f, 156f).forEach { x -> drawRoundRect(c, o(x - 4f, 4f), Size(8f * k, 5f * k), CornerRadius(1.5f * k), style = thin) }
        g.EXP_JACKS.forEachIndexed { i, p ->
            val on = selectedExp == i + 1
            if (on) drawCircle(glow, 5.5f * k, Offset(p.x * k, p.y * k))
            drawCircle(if (on) gold else c, 3f * k, Offset(p.x * k, p.y * k), style = if (on) line else thin)
        }
        // body
        drawRoundRect(c, o(3f, 8f), Size(237f * k, 102f * k), CornerRadius(5f * k), style = line)
        drawRoundRect(c, o(0.5f, 28f), Size(3f * k, 14f * k), CornerRadius(1f * k), style = thin) // side jack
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
        // built-in expression pedal (EXP 1): frame and the faceted treadle
        val on = selectedExp == 0
        val pedal = Path().apply { moveTo(190f * k, 10f * k); lineTo(238f * k, 10f * k); lineTo(238f * k, 108f * k); lineTo(194f * k, 108f * k); close() }
        if (on) drawPath(pedal, glow)
        drawPath(pedal, if (on) gold else c, style = line)
        val facets = listOf(190f to 10f, 206f to 34f, 238f to 22f, 206f to 34f, 200f to 62f, 238f to 58f, 200f to 62f, 210f to 88f, 238f to 96f, 210f to 88f, 194f to 108f,
            206f to 34f, 222f to 50f, 200f to 62f, 222f to 50f, 238f to 58f, 210f to 88f, 226f to 76f, 238f to 96f)
        val fp = Path().apply { facets.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * k, y * k) else lineTo(x * k, y * k) } }
        drawPath(fp, if (on) gold else c, style = thin)
    }
}
