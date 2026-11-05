package com.renatovalentim.amperousb.ui

import androidx.compose.ui.geometry.Offset
import com.renatovalentim.amperousb.data.AlgCatalog
import com.renatovalentim.amperousb.data.UserModels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every effect model has its picture; the device outline maps taps to footswitches. */
class ModelThumbsTest {
    private fun dir(name: String) = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name")).first { it.exists() }
    private val files: Set<String> by lazy { dir("thumbs").list()!!.toSet() }
    private val catalog: AlgCatalog by lazy { AlgCatalog.parse(dir("alg.json").readText()) }
    private val withPictures = setOf("DYN", "FREQ", "WAH", "DRV", "AMP", "PRE AMP", "CAB", "IR", "EQ", "MOD", "DLY", "RVB", "VOL", "FX SND", "FX RTN", "FX LOOP")

    @Test fun everyModelHasAPicture() {
        // regression guard: a model added to alg.json must get its picture (run tools/thumbs)
        val missing = catalog.all().filter { it.module in withPictures && ModelThumbs.path(it.code, files) == null }.map { it.name }
        assertTrue("no picture: $missing", missing.isEmpty())
    }

    @Test fun everyBlockModuleShowsAPicture() {
        // regression: Clone, NAM and FX loop blocks fell back to an old coloured tile (flashing) or showed nothing
        val blockModules = catalog.all().map { it.module }.toSet() - setOf("Split Mixer", "Global EQ")
        val uncovered = blockModules - withPictures - ICON_TILE_MODULES
        assertTrue("no picture or icon tile for $uncovered", uncovered.isEmpty())
        val src = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }.walk().filter { it.extension == "kt" }.joinToString("") { it.readText() }
        assertTrue("the old coloured tile must not come back", "PlainTile" !in src)
    }

    @Test fun userIrsShareOnePictureAndOthersHaveNone() {
        assertEquals("thumbs/user_ir.webp", ModelThumbs.path(UserModels.IR_USER_BASE + 7, files))
        assertNull(ModelThumbs.path(UserModels.NAM_BASE + 1, files))
        assertNull(ModelThumbs.path(UserModels.CLONE_BASE, files))
    }

    @Test fun picturesAreSmallEnough() {
        val total = dir("thumbs").listFiles()!!.sumOf { it.length() }
        assertTrue("pictures take ${total / 1024} KB", total < 4L * 1024 * 1024)
    }

    @Test fun connectorsMatchThePedal() {
        // regression: two side/top EXP jacks were drawn; the MP-350 has 7 connectors, all on the top edge,
        // the EXP/CTRL jack is the first from the right and the built-in pedal is EXP 1 and EXP 2
        assertEquals(7, DeviceGeometry.JACKS.size)
        assertEquals(DeviceGeometry.JACKS.size - 1, DeviceGeometry.EXP_CTRL_JACK)
        assertTrue(DeviceGeometry.expIsPedal(0) && DeviceGeometry.expIsPedal(1) && !DeviceGeometry.expIsPedal(2))
        assertEquals(DeviceGeometry.JACKS.sorted(), DeviceGeometry.JACKS)
    }

    @Test fun expPedalBottomIsAsWideAsItsTop() {
        // regression: the pedal narrowed towards the bottom; in Renato's outline both ends line up
        assertEquals(DeviceGeometry.PEDAL_TOP_X, DeviceGeometry.PEDAL_BOTTOM_X, 0f)
        assertTrue(DeviceGeometry.PEDAL_BEVEL_X < DeviceGeometry.PEDAL_TOP_X)
    }

    @Test fun chainBlocksAreEvenlySpread() {
        // regression: blocks were squeezed left with a wide empty space on the right
        val w = 392f
        val plain = ChainLayout.of(w, endColumn = false)
        val firstGap = plain.blockCentre(0) - 20f
        val lastGap = (w - 20f) - plain.blockCentre(5)
        assertEquals(firstGap, lastGap, 0.01f)
        assertEquals(firstGap, plain.step, 0.01f)
        val mixed = ChainLayout.of(w, endColumn = true)
        assertTrue(mixed.right > mixed.blockCentre(5) && mixed.right < w - 20f)
        assertTrue(mixed.step - 28f > 12f) // wider gaps between 28 dp blocks than before (8 equal columns)
    }

    @Test fun lowerWireStopsAtTheMix() {
        assertEquals(300f, lowerRowEnd(hasMix = true, mixColumnX = 300f, outBX = 340f), 0f)
        assertEquals(340f, lowerRowEnd(hasMix = false, mixColumnX = 300f, outBX = 340f), 0f)
    }

    @Test fun tappingTheOutlineSelectsTheFootswitch() {
        DeviceGeometry.FS.forEachIndexed { i, c -> assertEquals(i, DeviceGeometry.fsAt(c)) }
        assertEquals(2, DeviceGeometry.fsAt(Offset(116f, 92f)))
        assertNull(DeviceGeometry.fsAt(Offset(90f, 40f))) // the screen is not a footswitch
    }
}
