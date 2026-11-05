package com.renatovalentim.amperousb.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.LibraryBig
import com.composables.icons.lucide.Speaker
import org.junit.Test
import java.io.File

/**
 * Locks the visual rules agreed against the Stage app. A failure here means a look-and-feel value moved:
 * if it was on purpose, update UiSpec and this test together.
 */
class UiRulesTest {
    @Test fun specValuesAreTheAgreedOnes() {
        assertEquals(0.92f, UiSpec.FONT_SCALE, 0f)
        assertEquals(1.1f, UiSpec.ICON_STROKE, 0f)
        assertEquals(19.sp, UiSpec.SCREEN_TITLE_SIZE)
        assertEquals(FontWeight.SemiBold, UiSpec.SCREEN_TITLE_WEIGHT)
        assertEquals(17.sp, UiSpec.MENU_TEXT_SIZE)
        assertEquals(28.dp, UiSpec.NAV_ICON)
        assertEquals(13.sp, UiSpec.NAV_LABEL_SIZE)
        assertEquals(24.dp, UiSpec.ROW_ICON)
        assertEquals(46.dp, UiSpec.MENU_ROW_HEIGHT)
        assertEquals(18.dp, UiSpec.MENU_ROW_CUT)
        assertEquals(Color(0xFF3A3A40), UiSpec.CELL_BORDER)
        assertEquals(5, UiSpec.FUNCTION_COLUMNS)
        // the app really uses them
        assertEquals(UiSpec.FONT_SCALE, APP_FONT_SCALE, 0f)
        assertEquals(UiSpec.ICON_STROKE, ICON_STROKE, 0f)
    }

    @Test fun modelPictureFollowsTheSelectedBlock() {
        // regression: selecting another block kept the previous block's picture (produceState kept its value)
        val src = sources.first { it.name == "ModelThumbs.kt" }.readText().substringAfter("fun ModelThumb(")
        assertTrue("picture state must be keyed by the model code", "remember(code)" in src && "LaunchedEffect(code)" in src)
        assertTrue("no produceState: it keeps the old value when the key changes", "produceState" !in src)
    }

    @Test fun expNumberStaysSmall() {
        // regression: the 1/2/3 was too big and ran over the pedal's base
        assertTrue(EXP_NUMBER_SIZE <= 10.5f)
        // the same number laid out bigger (phone font size at 130%) ends up the same size
        val atDefault = 37.2f * expNumberScale(24f, 37.2f)
        val atLarge = 48.4f * expNumberScale(24f, 48.4f)
        assertEquals(atDefault, atLarge, 0.001f)
    }

    @Test fun moduleIconsFollowThePedalScreen() {
        // hand-drawn look agreed with Renato; IR is a speaker cabinet like on the pedal
        assertEquals(setOf("WAH", "DRV", "AMP", "VOL", "DLY", "RVB", "FREQ", "PRE AMP", "CAB", "IR", "MOD", "FX SND", "FX RTN", "FX LOOP", "CLONE", "NAM"),
            HAND_DRAWN_MODULES)
        assertEquals(Lucide.Speaker, moduleVector("IR"))
    }

    @Test fun presetsTabIsALibraryNotACloud() {
        assertEquals(Lucide.LibraryBig, NAV_PRESETS_ICON)
        val icons = sources.first { it.name == "Icons.kt" }.readText()
        assertTrue("no cloud on the bottom bar", "Lucide.CloudDownload" !in icons.substringAfter("fun NavIcon").substringBefore("\n}\n"))
    }

    @Test fun emptyChainSlotsStayVisible() {
        // regression: empty slots once became invisible and the chain was hard to read
        assertEquals(24f, UiSpec.EMPTY_SLOT_SIZE.value)
        val editor = sources.first { it.name == "EditorScreen.kt" }.readText()
        val body = editor.substringAfter("private fun EmptyBlock").substringBefore("\n}\n")
        assertTrue("EmptyBlock must always draw its outlined square", "EMPTY_SLOT_BORDER" in body && "EMPTY_SLOT_FILL" in body)
    }

    @Test fun nav_icons_are_bigger_than_in_screen_icons() {
        assertTrue(UiSpec.NAV_ICON > UiSpec.ROW_ICON)
    }

    @Test fun typographyHasNoExtraLetterSpacingAndUsesRoboto() {
        val t = AppTypography
        listOf(t.displayLarge, t.displayMedium, t.displaySmall, t.headlineLarge, t.headlineMedium, t.headlineSmall,
            t.titleLarge, t.titleMedium, t.titleSmall, t.bodyLarge, t.bodyMedium, t.bodySmall,
            t.labelLarge, t.labelMedium, t.labelSmall).forEachIndexed { i, s ->
            assertEquals("style $i letter spacing", TextUnit.Unspecified, s.letterSpacing)
            assertEquals("style $i font", AppFont, s.fontFamily)
        }
    }

    private val sources: List<File> by lazy {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        root.walkTopDown().filter { it.extension == "kt" && it.path.contains("/ui/") }.toList()
    }

    /** Lines that break a rule, as "File.kt:line: code". */
    private fun offenders(rule: Regex, allowIn: Set<String> = emptySet()): List<String> = sources.filter { it.name !in allowIn }.flatMap { f ->
        f.readLines().mapIndexedNotNull { i, l -> if (rule.containsMatchIn(l) && !l.trim().startsWith("//")) "${f.name}:${i + 1}: ${l.trim()}" else null }
    }

    @Test fun noBoldAnywhere() {
        val bad = offenders(Regex("""FontWeight\.(Bold|ExtraBold|Black|W700|W800|W900)"""), allowIn = setOf("Theme.kt"))
        assertTrue("Bold is not used in the Stage look:\n" + bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun noHandSetLetterSpacing() {
        val bad = offenders(Regex("""letterSpacing\s*="""), allowIn = setOf("Theme.kt"))
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun iconsDrawWithTheSharedStroke() {
        // every hand-drawn icon goes through Glyph (ICON_STROKE); no icon may define its own stroke ratio
        val bad = offenders(Regex("""size\.minDimension\s*\*\s*0\.\d+f\s*\)""" + "|" + """Stroke\(width = size\.minDimension"""), allowIn = setOf())
            .filterNot { it.contains("ICON_STROKE") }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun menuRowsUseTheSharedShape() {
        val bad = offenders(Regex("""CutCornerShape\(bottomEnd = \d+\.dp\)"""))
        assertTrue("menu rows must use UiSpec.MENU_ROW_CUT:\n" + bad.joinToString("\n"), bad.isEmpty())
    }
}
