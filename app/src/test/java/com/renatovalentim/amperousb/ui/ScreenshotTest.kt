package com.renatovalentim.amperousb.ui

import com.renatovalentim.amperousb.domain.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.renatovalentim.amperousb.protocol.FsFunctions
import com.renatovalentim.amperousb.protocol.PresetDump
import org.junit.Rule
import org.junit.Test
import java.io.File

/**
 * Screenshot regression tests: each screen is rendered on the JVM (no phone) and compared with the
 * approved image in src/test/snapshots. Any change in font, weight, icon line, size or spacing fails the
 * build and the CI publishes the diff. Approving a change on purpose = commit with "[record]" in the message.
 */
class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5, theme = "android:Theme.Material.NoActionBar", maxPercentDifference = 0.1)

    /** Same theme, font and text scale the app uses (MainActivity). */
    @Composable
    private fun App(content: @Composable () -> Unit) {
        MaterialTheme(typography = AppTypography, colorScheme = darkColorScheme(primary = Gold, background = Bg, surface = Panel)) {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * APP_FONT_SCALE)) {
                Box(Modifier.fillMaxSize().background(Bg)) { content() }
            }
        }
    }

    private fun emptyPatch(): PresetDump {
        val f = listOf(File("src/main/assets/empty_patch.bin"), File("app/src/main/assets/empty_patch.bin")).first { it.isFile }
        return PresetDump.parseOrNull(f.readBytes())!!
    }

    @Test fun settingsMenu() = paparazzi.snapshot {
        App { Column { TopTabsRow(); PatchSettingsMenu {} } }
    }

    @Composable
    private fun TopTabsRow() = Row(Modifier.fillMaxWidth().padding(start = 20.dp, top = 12.dp, bottom = 6.dp)) {
        TopTab("Edit", false) {}
        Spacer(Modifier.width(30.dp))
        TopTab("Settings", true) {}
    }

    @Test fun fsSettingsOff() = paparazzi.snapshot {
        App { Column { ScreenTitle("FS Settings", onBack = {}); Column(Modifier.padding(horizontal = 16.dp)) {
            FootswitchContent(emptyPatch(), 0, onFs = {}, slotName = { null }, onToggleSlot = { _, _ -> }, onFunction = { _, _ -> })
        } } }
    }

    @Test fun fsSettingsEffectSlotWithBlocks() = paparazzi.snapshot {
        val p = emptyPatch()
        App { Column { ScreenTitle("FS Settings", onBack = {}); Column(Modifier.padding(horizontal = 16.dp)) {
            FootswitchContent(p, 1, onFs = {}, slotName = { if (it in listOf(0, 2, 4, 7)) listOf("DRV", "AMP", "DLY", "RVB")[listOf(0, 2, 4, 7).indexOf(it)] else null },
                onToggleSlot = { _, _ -> }, onFunction = { _, _ -> })
        } } }
    }

    @Test fun fsSettingsTapTempoSelected() = paparazzi.snapshot {
        val p = emptyPatch().also { it.setFootswitch(2, FsFunctions.TAP) }
        App { Column(Modifier.padding(horizontal = 16.dp)) {
            FootswitchContent(p, 2, onFs = {}, slotName = { null }, onToggleSlot = { _, _ -> }, onFunction = { _, _ -> })
        } }
    }

    @Test fun globalMenu() = paparazzi.snapshot { App { GlobalMenu {} } }

    @Test fun bottomBar() = paparazzi.snapshot {
        App { Column(Modifier.fillMaxSize()) { Spacer(Modifier.weight(1f)); BottomBar(0) {} } }
    }

    @Test fun deviceAndDisplayPreviews() = paparazzi.snapshot {
        App { Column(Modifier.padding(16.dp)) {
            DevicePicture(selectedFs = 1); Spacer(Modifier.height(12.dp))
            DevicePicture(selectedExp = 0); Spacer(Modifier.height(12.dp))
            DevicePicture(selectedExp = 2); Spacer(Modifier.height(16.dp))
            Row { (0..3).forEach { k -> Box(Modifier.padding(end = 6.dp).size(88.dp, 60.dp)) { DisplayPreview(k, Color(0xFF4FD3FF), Modifier.matchParentSize()) } } }
        } }
    }

    @Test fun iconSheet() = paparazzi.snapshot {
        App {
            Column(Modifier.padding(16.dp)) {
                @Composable fun row(content: @Composable () -> Unit) { Row(Modifier.padding(vertical = 8.dp)) { content() } }
                val m = Modifier.padding(end = 14.dp).size(UiSpec.ROW_ICON)
                row { FootswitchIcon(TextMain, m); KnobIcon(TextMain, m); MidiInIcon(TextMain, m); ExpPedalIcon(1, TextMain, m); ExpPedalIcon(2, TextMain, m); ExpPedalIcon(3, TextMain, m) }
                row { SaveIcon(TextMain, m); PowerIcon(TextMain, m); SceneIcon(TextMain, m); ListEditIcon(TextMain, m); RoutingIcon(TextMain, m); MetronomeIcon(TextMain, m); SpeakerIcon(TextMain, m) }
                row { PlusIcon(TextMain, m); CloseIcon(TextMain, m); CheckIcon(TextMain, m); SearchIcon(TextMain, m); PlayIcon(false, TextMain, m); PlayIcon(true, TextMain, m); ChevronIcon(false, TextMain, m); DoubleChevronIcon(Gold, m, left = true) }
                row { listOf("DYN", "FREQ", "WAH", "DRV", "AMP", "PRE AMP", "CAB", "IR").forEach { ModuleIcon(it, moduleColor(it), m) } }
                row { listOf("EQ", "MOD", "DLY", "RVB", "VOL", "FX LOOP", "CLONE", "NAM").forEach { ModuleIcon(it, moduleColor(it), m) } }
                row { HexArrowIcon(TextMain, m) }
                row { val big = Modifier.padding(end = 10.dp).size(72.dp); FootswitchIcon(TextMain, big); KnobIcon(TextMain, big); MidiInIcon(TextMain, big); ExpPedalIcon(2, TextMain, big) }
                row { (0..4).forEach { NavIcon(it, if (it == 0) Gold else TextMain, Modifier.padding(end = 14.dp).size(UiSpec.NAV_ICON)) } }
                row { (0..6).forEach { GlobalIcon(it, TextMain, m) } }
            }
        }
    }

    @Test fun typography() = paparazzi.snapshot {
        App {
            Column(Modifier.padding(16.dp)) {
                ScreenTitle("Global Settings")
                Text("Menu row 17sp — Quick Access Para", color = TextMain, fontSize = UiSpec.MENU_TEXT_SIZE)
                Text("Body 16sp — Input Mode (L)  E.GT", color = TextMain, fontSize = UiSpec.BODY_SIZE)
                Text("Value 15sp — True Bypass", color = Dim, fontSize = 15.sp)
                Text("Small 13sp — Hold on an effect", color = Dim, fontSize = 13.sp)
                Text("Medium weight", color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text("SemiBold weight", color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                UnderlineTabs(listOf("Target1", "Target2", "Target3", "Target4"), 0, {})
            }
        }
    }

    @Test fun barsAndRows() = paparazzi.snapshot {
        App {
            Column(Modifier.padding(horizontal = 20.dp)) {
                LabeledBar("Rec Level (1/2)", "0dB", -10f, -60f, 12f) {}
                Spacer(Modifier.height(16.dp))
                LabeledBar("DEVICE BRIGHTNESS", "50", 50f, 0f, 100f) {}
                PickerRow("Input Mode (L)", listOf("E.GT", "A.GT", "Line"), 0) {}
                Divider()
                ToggleRow("Global Tempo", null, false) {}
            }
        }
    }

    @Test fun eqGraph() = paparazzi.snapshot {
        val eq = FloatArray(35).also {
            for (b in 0 until 8) { val ix = eqIdx(b); it[ix[1]] = 1000f; it[ix[2]] = 0.71f }
            eqIdx(0).let { ix -> it[ix[0]] = 1f; it[ix[1]] = 80f }
            eqIdx(3).let { ix -> it[ix[0]] = 1f; it[ix[1]] = 800f; it[ix[2]] = 1.2f; it[ix[3]] = 6f }
            eqIdx(6).let { ix -> it[ix[0]] = 1f; it[ix[1]] = 6000f; it[ix[3]] = -4f }
        }
        App { Column(Modifier.padding(16.dp)) { EqGraph(eq, 3, Modifier.fillMaxWidth().height(280.dp)) } }
    }
}

/** The patch editor drawn with a fake host (no USB), in the states we tune most. */
class EditorScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5, theme = "android:Theme.Material.NoActionBar", maxPercentDifference = 0.1)

    private val catalog: com.renatovalentim.amperousb.data.AlgCatalog by lazy {
        val f = listOf(File("src/main/assets/alg.json"), File("app/src/main/assets/alg.json")).first { it.isFile }
        com.renatovalentim.amperousb.data.AlgCatalog.parse(f.readText())
    }

    private inner class FakeHost : EditorHost {
        override val catalog get() = this@EditorScreenshotTest.catalog
        override fun nameOf(s: UiState, code: Int): String = catalog[code]?.name ?: "?"
        override fun shownBpm(s: UiState): Int? = s.preset?.bpm(s.scene)
        override fun toast(msg: String?) {}
        override fun reconnect() {}
        override fun next() {}
        override fun previous() {}
        override fun selectPatch(index: Int) {}
        override fun savePatch(index: Int, name: String) {}
        override fun renamePatch(index: Int, name: String) {}
        override fun setStyle(index: Int, style: String) {}
        override fun copyPatch(dst: Int, src: Int) {}
        override fun deletePatch(index: Int) {}
        override fun selectScene(scene: Int) {}
        override fun renameScene(scene: Int, name: String) {}
        override fun setPatchVolume(v: Int) {}
        override fun setPatchBpm(v: Int) {}
        override fun selectPos(pos: Int?) {}
        override fun toggleSlot(slot: Int) {}
        override fun setParam(slot: Int, id: Int, value: Float) {}
        override fun clearPos(pos: Int) {}
        override fun moveBlock(from: Int, to: Int) {}
        override fun copyBlock(pos: Int) {}
        override fun pasteBlock(pos: Int) {}
        override fun applyTemplate(id: Int) {}
        override fun requestTemplates(): Boolean = true
        override fun saveUserTemplate(slot: Int, name: String) {}
        override fun setRouteInput(chain: Int, source: Int) {}
        override fun setRouteOutput(chain: Int, dest: Int) {}
        override fun setRouteInputParam(chain: Int, param: Int, value: Float) {}
        override fun setRouteOutputParam(chain: Int, param: Int, value: Float) {}
        override fun setSplitNode(addr: Int) {}
        override fun setMixNode(addr: Int) {}
        override fun setSplitMode(mode: Int) {}
        override fun setSplitParam(i: Int, v: Float) {}
        override fun setMixParam(i: Int, v: Float) {}
    }

    private fun emptyPatch(): PresetDump {
        val f = listOf(File("src/main/assets/empty_patch.bin"), File("app/src/main/assets/empty_patch.bin")).first { it.isFile }
        return PresetDump.parseOrNull(f.readBytes())!!
    }

    /** Puts the first effect of [module] at chain position [pos]. */
    private fun PresetDump.place(pos: Int, module: String): PresetDump {
        val alg = catalog.all().first { it.module == module }
        setSlot(slotAt(pos), com.renatovalentim.amperousb.protocol.Modules.NAMES.indexOf(module), alg.code)
        for (w in alg.widgets) setParamAllScenes(slotAt(pos), w.id, w.default)
        return this
    }

    private fun shot(s: UiState, connected: Boolean = false) = paparazzi.snapshot {
        MaterialTheme(typography = AppTypography, colorScheme = darkColorScheme(primary = Gold, background = Bg, surface = Panel)) {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * APP_FONT_SCALE)) {
                Box(Modifier.fillMaxSize().background(Bg)) {
                    DottedBackground()
                    EditorScreen(s.copy(connected = connected), FakeHost(), openPatches = {}, openFxSelect = {})
                }
            }
        }
    }

    @Test fun offlineEmptyPatch() = shot(UiState(preset = emptyPatch()))

    @Test fun chainWithBlocksAndSelectedAmp() {
        val p = emptyPatch().place(0, "DRV").place(1, "AMP").place(2, "CAB").place(3, "DLY").place(4, "RVB")
        shot(UiState(preset = p, currentIndex = 0, names = List(300) { if (it == 0) "Crunch" else "Empty" }, selectedPos = 1), connected = true)
    }

    @Test fun splitAndMixRouting() {
        val p = emptyPatch().place(0, "DRV").place(1, "AMP").place(6, "MOD").place(7, "DLY")
        p.routing.setSplit(2); p.routing.setMix(5); p.routing.setInput(1, 5)
        shot(UiState(preset = p, currentIndex = 0, names = List(300) { "Split test" }, selectedPos = 7), connected = true)
    }
}
