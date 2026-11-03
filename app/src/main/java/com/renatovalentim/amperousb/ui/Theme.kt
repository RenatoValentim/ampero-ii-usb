package com.renatovalentim.amperousb.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Bg = Color(0xFF050506)
val Panel = Color(0xFF1C1C20)
val PanelHi = Color(0xFF26262B)
val Line = Color(0xFF2E2E33)
val Gold = Color(0xFFD9A85B)
val GoldDim = Color(0xFF7D6A45)
val ChainLine = Color(0xFF5C5239)
val Dim = Color(0xFF8E8E94)
val TextMain = Color(0xFFF2F2F2)

/** Category colours (one per module type). */
fun moduleColor(module: String): Color = when (module.uppercase()) {
    "AMP" -> Color(0xFF4F8FF7)
    "PRE AMP" -> Color(0xFFA6E23A)
    "CAB" -> Color(0xFFF0AE4E)
    "IR" -> Color(0xFFE6E6E6)
    "DRV" -> Color(0xFFF24E4E)
    "DYN" -> Color(0xFF16B1F2)
    "EQ" -> Color(0xFF4DD3CF)
    "FREQ" -> Color(0xFF5560F5)
    "MOD" -> Color(0xFF43DF55)
    "DLY" -> Color(0xFFE5458F)
    "RVB" -> Color(0xFFE6D145)
    "WAH" -> Color(0xFF9156E2)
    "VOL" -> Color(0xFFC946E2)
    "FX LOOP", "FX SND", "FX RTN" -> Color(0xFFE67A28)
    "CLONE" -> Color(0xFFF1DFC0)
    "NAM" -> Color(0xFFD0D0D0)
    else -> Color(0xFFB0B0B0)
}

/** Black background with a faint dot grid. */
@Composable
fun DottedBackground(modifier: Modifier = Modifier.fillMaxSize()) {
    Canvas(modifier) {
        drawRect(Bg)
        val step = 14.dp.toPx()
        val r = 0.9.dp.toPx()
        val dot = Color(0xFF17171A)
        var y = step / 2
        while (y < size.height) {
            var x = step / 2
            while (x < size.width) {
                drawCircle(dot, r, Offset(x, y)); x += step
            }
            y += step
        }
    }
}

/** "A30-5" style label. */
fun patchLabel(index: Int, perBank: Int): String = "A%02d-%d".format(index / perBank + 1, index % perBank + 1)

/** Roboto bundled with the app (same face as the Stage app), so a phone-wide font change does not make it heavier. */
val AppFont: androidx.compose.ui.text.font.FontFamily = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(com.renatovalentim.amperousb.R.font.roboto_regular, androidx.compose.ui.text.font.FontWeight.Normal),
    androidx.compose.ui.text.font.Font(com.renatovalentim.amperousb.R.font.roboto_medium, androidx.compose.ui.text.font.FontWeight.Medium),
    androidx.compose.ui.text.font.Font(com.renatovalentim.amperousb.R.font.roboto_semibold, androidx.compose.ui.text.font.FontWeight.SemiBold),
    androidx.compose.ui.text.font.Font(com.renatovalentim.amperousb.R.font.roboto_bold, androidx.compose.ui.text.font.FontWeight.Bold),
)

/** Material typography with every style on [AppFont]. */
val AppTypography: androidx.compose.material3.Typography = androidx.compose.material3.Typography().let { t ->
    // no extra tracking: Material adds 0.15-0.5sp of letter spacing, the Stage app uses none
    fun androidx.compose.ui.text.TextStyle.f() = copy(fontFamily = AppFont, letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified)
    t.copy(
        displayLarge = t.displayLarge.f(), displayMedium = t.displayMedium.f(), displaySmall = t.displaySmall.f(),
        headlineLarge = t.headlineLarge.f(), headlineMedium = t.headlineMedium.f(), headlineSmall = t.headlineSmall.f(),
        titleLarge = t.titleLarge.f(), titleMedium = t.titleMedium.f(), titleSmall = t.titleSmall.f(),
        bodyLarge = t.bodyLarge.f(), bodyMedium = t.bodyMedium.f(), bodySmall = t.bodySmall.f(),
        labelLarge = t.labelLarge.f(), labelMedium = t.labelMedium.f(), labelSmall = t.labelSmall.f(),
    )
}

/** Text is set ~8% smaller than our sp values (on top of the phone's own font size), matching the Stage app. */
val APP_FONT_SCALE: Float get() = UiSpec.FONT_SCALE

