package com.renatovalentim.amperousb.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Visual rules agreed with Renato against the Stage app screenshots. Screens read these values instead
 * of repeating numbers, and UiSpecTest locks them: changing the look on purpose means changing a value
 * here AND its test, so an accidental change fails the build instead of reaching the phone.
 */
object UiSpec {
    /** All text 8% smaller than its sp value (on top of the phone's font size). */
    const val FONT_SCALE: Float = 0.92f
    /** Line width of every icon, in the 24-unit icon grid (the Stage app's thin line). */
    const val ICON_STROKE: Float = 1.1f

    // typography
    val SCREEN_TITLE_SIZE = 19.sp
    val SCREEN_TITLE_WEIGHT = FontWeight.SemiBold
    val TAB_SELECTED_WEIGHT = FontWeight.SemiBold
    val MENU_TEXT_SIZE = 17.sp
    val BODY_SIZE = 16.sp
    /** Heaviest weight allowed anywhere (no Bold: the Stage app never uses it). */
    val MAX_WEIGHT = FontWeight.SemiBold

    // icons
    val NAV_ICON = 28.dp
    val NAV_LABEL_SIZE = 13.sp
    val ROW_ICON = 24.dp
    val CHEVRON = 16.dp

    // menu rows (Settings list, Global list): outlined, cut corner bottom-right
    val MENU_ROW_HEIGHT = 46.dp
    val MENU_ROW_CUT = 18.dp
    val MENU_ROW_BORDER = Color(0xFF2A2A2F)
    /** Small cut corner of the tool buttons (scene, BPM/volume box, routing). */
    val SMALL_CUT = 8.dp

    // FS Settings
    val CELL_BORDER = Color(0xFF3A3A40)
    val SLOT_CELL_HEIGHT = 38.dp

    // model pictures: FX Select grid tile and the picture beside the selected block's name
    val THUMB_SIZE = 64.dp
    val THUMB_TILE = 72.dp
    val THUMB_IN_BLOCK = 34.dp

    // free positions in the chain stay visible (Renato's choice over the Stage's invisible ones)
    val EMPTY_SLOT_SIZE = 24.dp
    const val EMPTY_SLOT_FILL = 0xFF111113
    const val EMPTY_SLOT_BORDER = 0xFF2E2E33
    val FUNCTION_CELL_HEIGHT = 50.dp
    const val FUNCTION_COLUMNS: Int = 5
}
