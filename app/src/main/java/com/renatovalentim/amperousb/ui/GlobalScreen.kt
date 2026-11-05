package com.renatovalentim.amperousb.ui

import com.composables.icons.lucide.*
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.text.drawText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.renatovalentim.amperousb.protocol.Commands
import com.renatovalentim.amperousb.protocol.FsFunctions
import com.renatovalentim.amperousb.protocol.GlobalFields as F
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val PAGES = listOf("Input/Output", "USB Audio", "Controls", "MIDI Settings", "Global EQ", "Display", "Factory Reset")

@Composable
fun GlobalScreen(s: UiState, vm: AmperoViewModel) {
    var page by rememberSaveable { mutableIntStateOf(-1) }
    if (page >= 0) {
        BackHandler { page = -1 }
        Column(Modifier.fillMaxSize()) {
            ScreenTitle(PAGES[page], onBack = { page = -1 }) {
                if (page == 4) Box(Modifier.size(40.dp).clickable { vm.eqSwitch(!s.global.eqOn) }, contentAlignment = Alignment.Center) {
                    PowerIcon(if (s.global.eqOn) Gold else Dim, Modifier.size(28.dp))
                }
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                if (!s.connected) Text(tr("Sem pedaleira: as mudanças ficam só no app."), color = Dim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
                when (page) {
                    0 -> IoPage(s, vm)
                    1 -> UsbPage(s, vm)
                    2 -> ControlsPage(s, vm)
                    3 -> MidiPage(s, vm)
                    4 -> EqPage(s, vm)
                    5 -> DisplayPage(s, vm)
                    else -> ResetPage(s, vm)
                }
                Spacer(Modifier.height(30.dp))
            }
        }
        return
    }
    GlobalMenu { page = it }
}

@Composable
internal fun GlobalIcon(i: Int, c: Color, modifier: Modifier) = LineIcon(
    when (i) {
        0 -> Lucide.Cable
        1 -> Lucide.Usb
        2 -> Lucide.SlidersHorizontal
        3 -> Lucide.KeyboardMusic
        4 -> Lucide.SlidersVertical
        5 -> Lucide.Monitor
        else -> Lucide.RotateCcw
    }, c, modifier)

private fun GlobalState.ioV(f: Int) = io.getOrElse(f - 1) { 0 }
private fun GlobalState.usbV(f: Int) = usb.getOrElse(f - 1) { 0 }
private fun GlobalState.midiV(f: Int) = midi.getOrElse(f - 1) { 0 }
private fun GlobalState.dispV(f: Int) = display.getOrElse(f - 1) { 0 }

@Composable
private fun IoPage(s: UiState, vm: AmperoViewModel) {
    LaunchedEffect(s.connected) { if (s.connected) vm.requestGlobal(Commands.G_IO) }
    val g = s.global
    val on = true
    fun set(f: Int, v: Int) = vm.setGlobal(Commands.G_IO, f, v)
    PickerRow("Input Mode (L)", F.INPUT_MODES, g.ioV(F.INPUT_L), on) { set(F.INPUT_L, it) }
    Divider()
    val trs = g.ioV(F.COMBO_TRS) == 1
    if (trs) PickerRow("Input Mode (R)", F.INPUT_MODES, g.ioV(F.INPUT_R).coerceAtMost(2), on) { set(F.INPUT_R, it) }
    else PickerRow("Input Mode (R)", F.INPUT_R_XLR, if (g.ioV(F.INPUT_R) == 3) 1 else 0, on) { set(F.INPUT_R, if (it == 0) 0 else 3) }
    Divider()
    ToggleRow("48V(R)", tr("Phantom power para a entrada combo (microfone)"), g.ioV(F.V48) == 1, on) { set(F.V48, if (it) 1 else 0) }
    Divider()
    PickerRow("Unbalanced Output", F.OUTPUT_MODES, g.ioV(F.UNBAL_OUT), on) { set(F.UNBAL_OUT, it) }
    Divider()
    PickerRow("Balanced Output", F.OUTPUT_MODES, g.ioV(F.BAL_OUT), on) { set(F.BAL_OUT, it) }
    Divider()
    PickerRow("Ground Lift", F.ON_OFF, g.ioV(F.GND_LIFT), on) { set(F.GND_LIFT, it) }
    Divider()
    PickerRow("Bypass Mode", F.BYPASS_MODES, g.ioV(F.BYPASS), on) { set(F.BYPASS, it) }
    Divider()
    PickerRow("Unbalanced Source", F.SOURCES, g.ioV(F.UNBAL_SOURCE), on) { set(F.UNBAL_SOURCE, it) }
    Divider()
    PickerRow("Balanced Source", F.SOURCES, g.ioV(F.BAL_SOURCE), on) { set(F.BAL_SOURCE, it) }
    Divider()
    PickerRow("FX Send Source", F.SOURCES, g.ioV(F.FXSEND_SOURCE), on) { set(F.FXSEND_SOURCE, it) }
    Divider()
    PickerRow("Power-On Mode", F.POWER_ON_MODES, g.ioV(F.POWER_ON), on) { set(F.POWER_ON, it) }
    Divider()
    PickerRow("No Cab Mode (L)", F.NOCAB_MODES, g.ioV(F.NOCAB_L), on) { set(F.NOCAB_L, it) }
    Divider()
    PickerRow("No Cab Mode (R)", F.NOCAB_MODES, g.ioV(F.NOCAB_R), on) { set(F.NOCAB_R, it) }
}

@Composable
private fun UsbPage(s: UiState, vm: AmperoViewModel) {
    LaunchedEffect(s.connected) { if (s.connected) vm.requestGlobal(Commands.G_USB) }
    val g = s.global
    val on = true
    fun set(f: Int, v: Int) = vm.setGlobal(Commands.G_USB, f, v)
    Spacer(Modifier.height(12.dp))
    listOf(F.REC12 to "Rec Level (1/2)", F.REC34 to "Rec Level (3/4)", F.REC56 to "Rec Level (5/6)", F.REC78 to "Rec Level (7/8)").forEach { (f, n) ->
        val v = g.usbV(f).toFloat()
        LabeledBar(n, dbText(v), v, -61f, 20f, on) { set(f, it.roundToInt()) }
        Spacer(Modifier.height(20.dp))
    }
    val m = g.usbV(F.MONITOR).toFloat()
    LabeledBar("Monitor Level", dbText(m), m, -61f, 6f, on) { set(F.MONITOR, it.roundToInt()) }
    Spacer(Modifier.height(8.dp))
    PickerRow("Unbalanced Source", F.USB_SOURCES, g.usbV(F.USB_UNBAL), on) { set(F.USB_UNBAL, it) }
    Divider()
    PickerRow("Balanced Source", F.USB_SOURCES, g.usbV(F.USB_BAL), on) { set(F.USB_BAL, it) }
    Divider()
    PickerRow("FX Send Source", F.USB_SOURCES, g.usbV(F.USB_FXSEND), on) { set(F.USB_FXSEND, it) }
}

@Composable
private fun ControlsPage(s: UiState, vm: AmperoViewModel) {
    LaunchedEffect(s.connected) { if (s.connected) { vm.requestGlobal(Commands.G_CONTROL); vm.requestGlobal(Commands.G_DISPLAY) } }
    val g = s.global
    val on = true
    val pf = FsFunctions.PATCH_FS_OPTIONS
    PickerRow("PATCH FS FUNC", pf.map { FsFunctions.name(it) }, pf.indexOf(g.patchFsFunc).coerceAtLeast(0), on) { vm.setPatchFsFunc(pf[it]) }
    Divider()
    PickerRow("Bank Select Mode", F.BANK_MODES, g.dispV(F.BANK_SELECT), on) { vm.setGlobal(Commands.G_DISPLAY, F.BANK_SELECT, it) }
    Divider()
    ToggleRow("Auto Cab Match", tr("Escolhe a caixa automaticamente ao trocar de amplificador"), g.dispV(F.CAB_FOLLOW) == 1, on) {
        vm.setGlobal(Commands.G_DISPLAY, F.CAB_FOLLOW, if (it) 1 else 0)
    }
    Divider()
    PickerRow("EXP/CTRL Function", F.JACK_TYPES, g.jackType, on) { vm.setJackType(it) }
    val opts = FsFunctions.JACK_OPTIONS
    val names = opts.map { FsFunctions.name(it) }
    if (g.jackType == 1) PickerRow("FS 1", names, opts.indexOf(g.jackSingle).coerceAtLeast(0), on) { vm.setJackSingle(opts[it]) }
    if (g.jackType == 2) {
        PickerRow("FS 1", names, opts.indexOf(g.jackDual[0]).coerceAtLeast(0), on) { vm.setJackDual(0, opts[it]) }
        PickerRow("FS 2", names, opts.indexOf(g.jackDual[1]).coerceAtLeast(0), on) { vm.setJackDual(1, opts[it]) }
    }
    Divider()
    ToggleRow("Global Tempo", tr("Usa o mesmo BPM em todos os patches"), g.globalTempo, on) { vm.setGlobalTempo(it) }
}

@Composable
private fun MidiPage(s: UiState, vm: AmperoViewModel) {
    LaunchedEffect(s.connected) { if (s.connected) vm.requestGlobal(Commands.G_MIDI) }
    val g = s.global
    val on = true
    fun set(f: Int, v: Int) = vm.setGlobal(Commands.G_MIDI, f, v)
    val src = F.MIDI_IN_SOURCES
    PickerRow("MIDI In Source", src.map { it.second }, src.indexOfFirst { it.first == g.midiV(F.MIDI_IN_SOURCE) }.coerceAtLeast(0), on) {
        set(F.MIDI_IN_SOURCE, src[it].first)
    }
    Divider()
    PickerRow("Input Channel (DIN)", F.MIDI_CHANNELS, g.midiV(F.MIDI_IN_DIN).coerceIn(0, 16), on) { set(F.MIDI_IN_DIN, it) }
    Divider()
    PickerRow("Input Channel (USB)", F.MIDI_CHANNELS, g.midiV(F.MIDI_IN_USB).coerceIn(0, 16), on) { set(F.MIDI_IN_USB, it) }
    Divider()
    PickerRow("Clock Source", F.CLOCK_SOURCES, g.midiV(F.CLOCK_SOURCE).coerceIn(0, 4), on) { set(F.CLOCK_SOURCE, it) }
    Divider()
    ToggleRow("Clock Out (DIN)", null, g.midiV(F.CLOCK_OUT_DIN) == 1, on) { set(F.CLOCK_OUT_DIN, if (it) 1 else 0) }
    Divider()
    ToggleRow("Clock Out (USB)", null, g.midiV(F.CLOCK_OUT_USB) == 1, on) { set(F.CLOCK_OUT_USB, if (it) 1 else 0) }
}

internal val EQ_BANDS = listOf("Low Cut", "Low Shelf", "Band 1", "Band 2", "Band 3", "Band 4", "High Shelf", "High Cut")
internal val EQ_COLORS = listOf(0xFFE5484D, 0xFFE07A3A, 0xFFA6D93B, 0xFF3FD07A, 0xFF35D0C8, 0xFF4064E8, 0xFF9B4DE8, 0xFFE040C0).map { Color(it) }

/** Index of switch/freq/q/gain of band b in the EQ parameter table (gain -1 for the cuts). */
internal fun eqIdx(b: Int): IntArray = com.renatovalentim.amperousb.data.EqMath.bandIndex(b)
/** Output the global EQ acts on, with the Stage app's short names. */
internal val EQ_ACTION_ON: List<String> = listOf("Unbal.Output", "Bal.Output", "All Outputs")

/** Hz shown on the FREQ knob. */
internal fun eqFreqText(f: Float): String = if (f >= 1000f) "%.1fkHz".format(java.util.Locale.ROOT, f / 1000f) else "${f.roundToInt()}Hz"

/** Global EQ in the Stage app's layout: Action On + Reset, graph, band list with On/Off and knobs, volume. */
@Composable
private fun EqPage(s: UiState, vm: AmperoViewModel) {
    LaunchedEffect(s.connected) { if (s.connected) vm.requestGlobal(Commands.G_EQ) }
    val g = s.global
    var band by rememberSaveable { mutableIntStateOf(0) }
    var reset by remember { mutableStateOf(false) }
    var actionMenu by remember { mutableStateOf(false) }
    var typing by remember { mutableStateOf<Int?>(null) } // 1 freq, 2 q, 3 gain
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Action On", color = TextMain, fontSize = 16.sp)
        Spacer(Modifier.width(12.dp))
        Box {
            Row(Modifier.clip(RoundedCornerShape(4.dp)).background(PanelHi).clickable { actionMenu = true }.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(EQ_ACTION_ON.getOrElse(g.eqOutput) { EQ_ACTION_ON[0] }, color = TextMain, fontSize = 16.sp)
                Spacer(Modifier.width(10.dp))
                LineIcon(com.composables.icons.lucide.Lucide.ChevronDown, TextMain, Modifier.size(18.dp))
            }
            DropdownMenu(expanded = actionMenu, onDismissRequest = { actionMenu = false }, modifier = Modifier.background(PanelHi)) {
                EQ_ACTION_ON.forEachIndexed { i, n ->
                    androidx.compose.material3.DropdownMenuItem(text = { Text(n, color = if (i == g.eqOutput) Gold else TextMain, fontSize = 16.sp) },
                        onClick = { actionMenu = false; vm.eqOutput(i) })
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Reset", color = TextMain, fontSize = 16.sp)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(40.dp).border(1.dp, Color(0xFF55555C), RoundedCornerShape(4.dp)).clickable { reset = true }, contentAlignment = Alignment.Center) {
            LineIcon(com.composables.icons.lucide.Lucide.RefreshCw, TextMain, Modifier.size(22.dp))
        }
    }
    EqGraph(g.eq, band, Modifier.fillMaxWidth().height(280.dp))
    Spacer(Modifier.height(12.dp))
    val ix = eqIdx(band)
    Row(Modifier.fillMaxWidth().height(330.dp)) {
        Column(Modifier.width(112.dp).fillMaxHeight().verticalScroll(rememberScrollState())) {
            EQ_BANDS.forEachIndexed { b, n ->
                Box(Modifier.fillMaxWidth().height(46.dp).clickable { band = b }, contentAlignment = Alignment.Center) {
                    Text(n.replace("Band ", "Band"), color = if (g.eq.getOrElse(eqIdx(b)[0]) { 0f } == 1f) TextMain else Dim, fontSize = 15.sp,
                        fontWeight = if (b == band) FontWeight.Medium else FontWeight.Normal)
                    if (b == band) GoldBrackets(Modifier.matchParentSize().padding(horizontal = 6.dp, vertical = 2.dp), len = 6f)
                }
            }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(Line))
        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(10.dp))
            val on = g.eq[ix[0]] == 1f
            Box(Modifier.width(62.dp).height(34.dp).clip(RoundedCornerShape(17.dp)).background(if (on) Gold else Color(0xFF2E2E33))
                .clickable { vm.eqValue(ix[0], if (on) 0f else 1f) },
                contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
                Box(Modifier.padding(3.dp).size(28.dp).clip(CircleShape).background(Color.White))
            }
            Spacer(Modifier.height(6.dp))
            Text("On/Off", color = TextMain, fontSize = 15.sp)
            Spacer(Modifier.height(18.dp))
            val knob = Color(0xFFE5484D)
            val f = g.eq[ix[1]].let { if (it.isFinite()) it.coerceIn(20f, 20000f) else 1000f }
            val fx = com.renatovalentim.amperousb.data.EqMath.posOf(f.toDouble()).toFloat()
            val q = g.eq[ix[2]].let { if (it.isFinite()) it.coerceIn(0.1f, 10f) else 0.71f }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                RangeKnob("FREQ", fx, 0f, 1f, 0f, { eqFreqText(com.renatovalentim.amperousb.data.EqMath.freqAt(it.toDouble()).toFloat()) },
                    knob, true, "eqf$band", nameColor = TextMain, onTap = { typing = 1 }) {
                    vm.eqValue(ix[1], com.renatovalentim.amperousb.data.EqMath.freqAt(it.toDouble()).roundToInt().toFloat())
                }
                RangeKnob("Q", q, 0.1f, 10f, 0.01f, { "%.2f".format(java.util.Locale.ROOT, it) }, knob, true, "eqq$band",
                    nameColor = TextMain, onTap = { typing = 2 }) { vm.eqValue(ix[2], (it * 100).roundToInt() / 100f) }
            }
            if (ix[3] >= 0) {
                Spacer(Modifier.height(12.dp))
                val gn = g.eq[ix[3]].let { if (it.isFinite()) it.coerceIn(-20f, 20f) else 0f }
                RangeKnob("GAIN", gn, -20f, 20f, 1f, { "${it.roundToInt()}dB" }, knob, true, "eqg$band", nameColor = TextMain,
                    onTap = { typing = 3 }) { vm.eqValue(ix[3], it.roundToInt().toFloat()) }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        SpeakerIcon(TextMain, Modifier.size(30.dp))
        Spacer(Modifier.width(12.dp))
        val vol = g.eq[30].let { if (it.isFinite()) it else 0f }
        Box(Modifier.weight(1f)) { GoldBar(vol, 0f, 100f, true) { vm.eqValue(30, it.roundToInt().toFloat()) } }
        Spacer(Modifier.width(16.dp))
        Text(vol.roundToInt().toString(), color = TextMain, fontSize = 16.sp, modifier = Modifier.width(36.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
    when (typing) {
        1 -> NumberInputDialog("FREQ (Hz)", g.eq[ix[1]].let { if (it.isFinite()) it else 1000f }, 20f, 20000f, 1f, { typing = null }) { typing = null; vm.eqValue(ix[1], it) }
        2 -> NumberInputDialog("Q", g.eq[ix[2]].let { if (it.isFinite()) it else 0.71f }, 0.1f, 10f, 0.01f, { typing = null }) { typing = null; vm.eqValue(ix[2], it) }
        3 -> NumberInputDialog("GAIN (dB)", g.eq[ix[3]].let { if (it.isFinite()) it else 0f }, -20f, 20f, 1f, { typing = null }) { typing = null; vm.eqValue(ix[3], it) }
    }
    if (reset) ConfirmDialog("Global EQ", tr("Voltar o EQ global para o padrão?"), tr("Restaurar"), { reset = false }) { reset = false; vm.eqReset() }
}

/**
 * Response of the 8 bands on a log axis, styled like the Stage app: dB scale -25..25 every 5 dB, log grid
 * (dashed minor lines) from 20 Hz to 20 kHz with labels, the summed curve and a handle per band.
 * The curve is computed by [EqMath] (RBJ biquads) at a few hundred points, then drawn as one path.
 */
@Composable
internal fun EqGraph(eq: FloatArray, sel: Int, modifier: Modifier) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val label = androidx.compose.ui.text.TextStyle(color = Color(0xFFB8B8BE), fontSize = 10.sp, fontFamily = AppFont)
    Canvas(modifier) {
        val left = 26.dp.toPx(); val bottom = 18.dp.toPx(); val top = 6.dp.toPx(); val right = 8.dp.toPx()
        val w = size.width - left - right; val h = size.height - top - bottom
        fun xOf(f: Double) = left + (com.renatovalentim.amperousb.data.EqMath.posOf(f) * w).toFloat()
        fun yOf(db: Double) = top + (h / 2 - db / 25.0 * (h / 2)).toFloat()
        val grid = Color(0xFF34343A)
        val minor = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
        // horizontal dB lines + labels
        for (db in -25..25 step 5) {
            val y = yOf(db.toDouble())
            drawLine(if (db == 0) Color(0xFF55555C) else grid, Offset(left, y), Offset(left + w, y), 1f)
            val t = measurer.measure(db.toString(), label)
            drawText(t, topLeft = Offset(left - t.size.width - 4.dp.toPx(), y - t.size.height / 2))
        }
        // vertical log grid: dashed minor lines, solid at the labelled ones
        val labelled = com.renatovalentim.amperousb.data.EqMath.LABELS.map { it.first }.toSet()
        com.renatovalentim.amperousb.data.EqMath.gridFreqs().forEach { f ->
            val x = xOf(f)
            if (f in labelled) drawLine(grid, Offset(x, top), Offset(x, top + h), 1f)
            else drawLine(Color(0xFF2A2A30), Offset(x, top), Offset(x, top + h), 1f, pathEffect = minor)
        }
        com.renatovalentim.amperousb.data.EqMath.LABELS.forEach { (f, txt) ->
            val t = measurer.measure(txt, label)
            val x = (xOf(f) - t.size.width / 2).coerceIn(0f, size.width - t.size.width)
            drawText(t, topLeft = Offset(x, top + h + 4.dp.toPx()))
        }
        drawRect(grid, Offset(left, top), androidx.compose.ui.geometry.Size(w, h), style = Stroke(1f))
        // summed response
        val n = 300
        val path = Path(); val fill = Path()
        for (i in 0..n) {
            val f = com.renatovalentim.amperousb.data.EqMath.freqAt(i / n.toDouble())
            val y = yOf(com.renatovalentim.amperousb.data.EqMath.totalDb(eq, f).coerceIn(-25.0, 25.0))
            val x = xOf(f)
            if (i == 0) { path.moveTo(x, y); fill.moveTo(x, yOf(0.0)); fill.lineTo(x, y) } else { path.lineTo(x, y); fill.lineTo(x, y) }
        }
        fill.lineTo(left + w, yOf(0.0)); fill.close()
        drawPath(fill, Gold.copy(alpha = 0.12f))
        drawPath(path, Gold, style = Stroke(1.6.dp.toPx()))
        // one handle per band (selected one bigger)
        for (b in 0 until com.renatovalentim.amperousb.data.EqMath.BANDS) {
            val ix = com.renatovalentim.amperousb.data.EqMath.bandIndex(b)
            val f0 = eq[ix[1]].toDouble().let { if (it.isFinite()) it.coerceIn(20.0, 20000.0) else 1000.0 }
            val gain = if (ix[3] >= 0) eq[ix[3]].toDouble().let { if (it.isFinite()) it.coerceIn(-25.0, 25.0) else 0.0 } else 0.0
            val c = if (eq[ix[0]] == 1f) EQ_COLORS[b] else Dim
            drawCircle(c, if (b == sel) 6.dp.toPx() else 4.dp.toPx(), Offset(xOf(f0), yOf(gain)), style = Stroke(1.5.dp.toPx()))
        }
    }
}


@Composable
private fun DisplayPage(s: UiState, vm: AmperoViewModel) {
    LaunchedEffect(s.connected) { if (s.connected) vm.requestGlobal(Commands.G_DISPLAY) }
    val g = s.global
    val on = true
    fun set(f: Int, v: Int) = vm.setGlobal(Commands.G_DISPLAY, f, v)
    SectionLabel("PATCH MODE")
    Row(Modifier.fillMaxWidth()) {
        val accent = Color(F.THEME_COLORS.getOrElse(g.dispV(F.COLOR)) { F.THEME_COLORS[0] })
        listOf("Mode 1", "Mode 2").forEachIndexed { i, n ->
            DisplayChoice(n, i, accent, g.dispV(F.PATCH_MODE) == i, on, Modifier.weight(1f)) { set(F.PATCH_MODE, i) }
            if (i == 0) Spacer(Modifier.width(12.dp))
        }
    }
    SectionLabel("STOMP MODE")
    Row(Modifier.fillMaxWidth()) {
        val accent = Color(F.THEME_COLORS.getOrElse(g.dispV(F.COLOR)) { F.THEME_COLORS[0] })
        listOf("Footswitch", "FX Chain").forEachIndexed { i, n ->
            DisplayChoice(n, 2 + i, accent, g.dispV(F.STOMP_MODE) == i, on, Modifier.weight(1f)) { set(F.STOMP_MODE, i) }
            if (i == 0) Spacer(Modifier.width(12.dp))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp)) {
        Text("DEVICE THEME", color = TextMain, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(F.THEME_NAMES.getOrElse(g.dispV(F.COLOR)) { "" }, color = Dim)
    }
    Row(Modifier.fillMaxWidth()) {
        F.THEME_COLORS.forEachIndexed { i, c ->
            Box(Modifier.weight(1f).padding(3.dp).height(40.dp).clip(RoundedCornerShape(4.dp)).background(Color(c))
                .clickable(enabled = on) { set(F.COLOR, i) }, contentAlignment = Alignment.Center) {
                if (g.dispV(F.COLOR) == i) CheckIcon(Color(0xFF222222), Modifier.size(22.dp))
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    PickerRow("DISPLAY TIME", F.DISPLAY_TIMES, g.dispV(F.DISPLAY_TIME).coerceIn(0, 8), on) { set(F.DISPLAY_TIME, it) }
    Divider()
    PickerRow("LED STRIP", F.LED_STRIP_MODES, g.dispV(F.LED_STRIP).coerceIn(0, 2), on) { set(F.LED_STRIP, it) }
    Divider()
    Spacer(Modifier.height(12.dp))
    val b = g.dispV(F.BRIGHTNESS).toFloat()
    LabeledBar("DEVICE BRIGHTNESS", b.roundToInt().toString(), b, 0f, 100f, on) { set(F.BRIGHTNESS, it.roundToInt()) }
}

@Composable
private fun DisplayChoice(name: String, preview: Int, accent: Color, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable(enabled = enabled, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF111114))
            .border(1.5.dp, if (selected) Gold else Color(0xFF3A3A40), RoundedCornerShape(4.dp))) {
            DisplayPreview(preview, accent, Modifier.matchParentSize())
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(20.dp).clip(RoundedCornerShape(10.dp)).border(2.dp, if (selected) Gold else TextMain, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center) { if (selected) Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(Gold)) }
            Spacer(Modifier.width(8.dp))
            Text(name, color = TextMain, fontSize = 16.sp)
        }
    }
}

@Composable
private fun ResetPage(s: UiState, vm: AmperoViewModel) {
    var confirm by remember { mutableStateOf<Int?>(null) }
    var second by remember { mutableStateOf<Int?>(null) }
    val items = listOf(
        "Reset Global" to tr("Volta as configurações globais ao padrão de fábrica."),
        "Reset Patches" to tr("Substitui TODOS os patches pelos de fábrica. Os seus patches serão perdidos."),
        "Reset All Data" to tr("Apaga tudo (globais, patches, IRs, clones) e volta ao estado de fábrica."),
    )
    items.forEachIndexed { i, (t, d) ->
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Text(d, color = Dim, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.height(42.dp).clip(RoundedCornerShape(4.dp)).border(1.dp, Color(0xFFB04040), RoundedCornerShape(4.dp))
                .clickable(enabled = s.connected) { confirm = i }.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                Text(t, color = Color(0xFFFF8A80), fontSize = 15.sp)
            }
        }
        Divider()
    }
    confirm?.let { i ->
        ConfirmDialog(items[i].first, items[i].second + "\n\n" + tr("Deseja continuar?"), tr("Continuar"), { confirm = null }) { confirm = null; second = i }
    }
    second?.let { i ->
        ConfirmDialog(tr("Tem certeza?"), tr("Esta ação não pode ser desfeita."), items[i].first, { second = null }) { second = null; vm.factoryReset(i) }
    }
}

/** Global Settings home: title and one outlined row per page (no state: easy to snapshot). */
@Composable
fun GlobalMenu(onPage: (Int) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Global Settings")
        // scrollable even when it fits: pulling down gives the stretch overscroll of the Stage app
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 12.dp)) {
        PAGES.forEachIndexed { i, title ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).height(UiSpec.MENU_ROW_HEIGHT)
                    .clip(CutCornerShape(bottomEnd = UiSpec.MENU_ROW_CUT)).border(1.dp, UiSpec.MENU_ROW_BORDER, CutCornerShape(bottomEnd = UiSpec.MENU_ROW_CUT))
                    .clickable { onPage(i) }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlobalIcon(i, TextMain, Modifier.size(UiSpec.ROW_ICON))
                Spacer(Modifier.width(14.dp))
                Text(title, color = TextMain, fontSize = UiSpec.MENU_TEXT_SIZE, modifier = Modifier.weight(1f))
                ChevronIcon(false, TextMain, Modifier.size(UiSpec.CHEVRON))
            }
        }
    }
        }
}


/**
 * What the pedal's screen looks like in each display mode, drawn for this app (theme colour as accent):
 * 0 Patch Mode 1 (big number), 1 Patch Mode 2 (big name), 2 Stomp Footswitch (4 boxes), 3 Stomp Effect Chain.
 */
@Composable
fun DisplayPreview(kind: Int, accent: Color, modifier: Modifier) {
    val dim = Color(0xFF6E6E74)
    Box(modifier.background(Color(0xFF060607)).padding(6.dp)) {
        when (kind) {
            0, 1 -> {
                Row(Modifier.fillMaxWidth().align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                    Text("<", color = accent, fontSize = 14.sp)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (kind == 0) {
                            Text("A01-1", color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
                            Text("Ampero II", color = dim, fontSize = 8.sp, lineHeight = 9.sp)
                        } else {
                            Text("Ampero II", color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 14.sp)
                            Text("A01-1", color = dim, fontSize = 8.sp, lineHeight = 9.sp)
                        }
                    }
                    Text(">", color = accent, fontSize = 14.sp)
                }
                // level strip along the bottom
                Row(Modifier.fillMaxWidth().align(Alignment.BottomCenter), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(18) { i -> Box(Modifier.weight(1f).height(2.dp).background(if (i < 7) accent.copy(alpha = 0.7f) else Color(0xFF2A2A2E))) }
                }
            }
            2 -> Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text("A01-1", color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Box(Modifier.size(12.dp, 7.dp).background(accent))
                }
                Row(Modifier.fillMaxWidth().height(26.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    listOf("Scene 1", "Scene 2", "Scene 3", "DRV").forEachIndexed { i, t ->
                        Box(Modifier.weight(1f).fillMaxHeight().border(0.8.dp, if (i == 0) accent else Color(0xFF3A3A40)), contentAlignment = Alignment.Center) {
                            Text(t, color = if (i == 0) accent else dim, fontSize = 6.sp, maxLines = 1)
                        }
                    }
                }
            }
            else -> androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                val wire = Color(0xFF7A6640)
                val y1 = h * 0.33f; val y2 = h * 0.72f
                drawLine(wire, Offset(w * 0.04f, y1), Offset(w * 0.96f, y1), 1.dp.toPx())
                drawLine(wire, Offset(w * 0.96f, y1), Offset(w * 0.96f, (y1 + y2) / 2), 1.dp.toPx())
                drawLine(wire, Offset(w * 0.04f, (y1 + y2) / 2), Offset(w * 0.96f, (y1 + y2) / 2), 1.dp.toPx())
                drawLine(wire, Offset(w * 0.04f, (y1 + y2) / 2), Offset(w * 0.04f, y2), 1.dp.toPx())
                drawLine(wire, Offset(w * 0.04f, y2), Offset(w * 0.96f, y2), 1.dp.toPx())
                val cols = listOf(0xFF35B6F0, 0xFF9A9AA0, 0xFFE5484D, 0xFF4F8CF0, 0xFFF0F0F0, 0xFF4FD6D6, 0xFFC35AD6, 0xFFE8507A, 0xFFE8D24F)
                val bw = w / 9.5f
                for (i in 0 until 6) {
                    val c = if (i < cols.size) Color(cols[i]) else dim
                    drawRect(Color(0xFF060607), Offset(w * 0.1f + i * bw * 1.3f, y1 - bw * 0.5f), Size(bw, bw))
                    drawRect(c, Offset(w * 0.1f + i * bw * 1.3f, y1 - bw * 0.5f), Size(bw, bw), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                }
                for (i in 0 until 6) {
                    val c = if (i < 3) Color(cols[6 + i]) else Color(0xFF3A3A40)
                    drawRect(Color(0xFF060607), Offset(w * 0.1f + i * bw * 1.3f, y2 - bw * 0.5f), Size(bw, bw))
                    drawRect(c, Offset(w * 0.1f + i * bw * 1.3f, y2 - bw * 0.5f), Size(bw, bw), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                }
                drawRect(accent, Offset(w * 0.1f + 3 * bw * 1.3f - 2f, y1 - bw * 0.5f - 2f), Size(bw + 4f, bw + 4f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
        }
    }
}
