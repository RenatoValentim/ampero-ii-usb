package com.renatovalentim.amperousb.ui

import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
            ScreenTitle(PAGES[page], onBack = { page = -1 })
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                if (!s.connected) Text(tr("Conecte a Ampero para ler e alterar as configurações."), color = Dim, modifier = Modifier.padding(vertical = 16.dp))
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
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Global Settings")
        Spacer(Modifier.height(16.dp))
        PAGES.forEachIndexed { i, title ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 7.dp).height(52.dp)
                    .clip(CutCornerShape(bottomEnd = 14.dp)).border(1.dp, Color(0xFF2A2A2F), CutCornerShape(bottomEnd = 14.dp))
                    .clickable { page = i }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlobalIcon(i, TextMain, Modifier.size(26.dp))
                Spacer(Modifier.width(14.dp))
                Text(title, color = TextMain, fontSize = 17.sp, modifier = Modifier.weight(1f))
                ChevronIcon(false, TextMain, Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun GlobalIcon(i: Int, c: Color, modifier: Modifier) = Glyph(modifier) { st ->
    val w = size.width; val h = size.height
    when (i) {
        0 -> { drawCircle(c, 0.22f * w, Offset(0.6f * w, 0.5f * h), style = st); drawLine(c, Offset(0.08f * w, 0.5f * h), Offset(0.38f * w, 0.5f * h), st.width)
            drawLine(c, Offset(0.82f * w, 0.5f * h), Offset(0.95f * w, 0.5f * h), st.width) }
        1 -> { drawLine(c, Offset(0.1f * w, 0.7f * h), Offset(0.9f * w, 0.7f * h), st.width)
            for (k in 0..3) drawLine(c, Offset((0.2f + k * 0.2f) * w, 0.7f * h), Offset((0.2f + k * 0.2f) * w, (0.3f + (k % 2) * 0.15f) * h), st.width) }
        2 -> { drawRect(c, Offset(0.1f * w, 0.3f * h), androidx.compose.ui.geometry.Size(0.8f * w, 0.4f * h), style = st)
            drawCircle(c, 0.08f * w, Offset(0.32f * w, 0.5f * h), style = st); drawCircle(c, 0.08f * w, Offset(0.62f * w, 0.5f * h), style = st) }
        3 -> { drawCircle(c, 0.4f * w, Offset(0.5f * w, 0.5f * h), style = st)
            for (k in 0..4) { val a = PI * (0.85 + k * 0.33); drawCircle(c, 0.04f * w, Offset((0.5f + 0.24f * cos(a).toFloat()) * w, (0.5f + 0.24f * sin(a).toFloat()) * h)) } }
        4 -> { for (k in 0..3) { val x = (0.2f + k * 0.2f) * w; drawLine(c, Offset(x, 0.12f * h), Offset(x, 0.88f * h), st.width)
            drawCircle(c, 0.06f * w, Offset(x, listOf(0.35f, 0.65f, 0.45f, 0.6f)[k] * h), style = st) } }
        5 -> { drawRect(c, Offset(0.1f * w, 0.22f * h), androidx.compose.ui.geometry.Size(0.8f * w, 0.56f * h), style = st)
            drawLine(c, Offset(0.2f * w, 0.5f * h), Offset(0.38f * w, 0.32f * h), st.width) }
        else -> { drawCircle(c, 0.32f * w, Offset(0.5f * w, 0.5f * h), style = st)
            drawArc(c, 200f, 260f, false, Offset(0.36f * w, 0.36f * h), androidx.compose.ui.geometry.Size(0.28f * w, 0.28f * h), style = st) }
    }
}

private fun GlobalState.ioV(f: Int) = io.getOrElse(f - 1) { 0 }
private fun GlobalState.usbV(f: Int) = usb.getOrElse(f - 1) { 0 }
private fun GlobalState.midiV(f: Int) = midi.getOrElse(f - 1) { 0 }
private fun GlobalState.dispV(f: Int) = display.getOrElse(f - 1) { 0 }

@Composable
private fun IoPage(s: UiState, vm: AmperoViewModel) {
    LaunchedEffect(s.connected) { if (s.connected) vm.requestGlobal(Commands.G_IO) }
    val g = s.global
    val on = s.connected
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
    val on = s.connected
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
    val on = s.connected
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
    val on = s.connected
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

private val EQ_BANDS = listOf("Low Cut", "Low Shelf", "Band 1", "Band 2", "Band 3", "Band 4", "High Shelf", "High Cut")
private val EQ_COLORS = listOf(0xFFE5484D, 0xFFE07A3A, 0xFFA6D93B, 0xFF3FD07A, 0xFF35D0C8, 0xFF4064E8, 0xFF9B4DE8, 0xFFE040C0).map { Color(it) }

/** Index of switch/freq/q/gain of band b in the EQ parameter table (gain -1 for the cuts). */
private fun eqIdx(b: Int): IntArray = when (b) {
    0 -> intArrayOf(0, 1, 2, -1)
    7 -> intArrayOf(27, 28, 29, -1)
    else -> { val base = 3 + (b - 1) * 4; intArrayOf(base, base + 1, base + 2, base + 3) }
}

@Composable
private fun EqPage(s: UiState, vm: AmperoViewModel) {
    LaunchedEffect(s.connected) { if (s.connected) vm.requestGlobal(Commands.G_EQ) }
    val g = s.global
    val on = s.connected
    var band by rememberSaveable { mutableIntStateOf(2) }
    var reset by remember { mutableStateOf(false) }
    PickerRow("FOR", F.EQ_OUTPUTS, g.eqOutput.coerceIn(0, 2), on) { vm.eqOutput(it) }
    Divider()
    ToggleRow("Global EQ", null, g.eqOn, on) { vm.eqSwitch(it) }
    val vol = g.eq[30]
    LabeledBar("Volume", vol.roundToInt().toString(), vol, 0f, 100f, on) { vm.eqValue(30, it.roundToInt().toFloat()) }
    Spacer(Modifier.height(14.dp))
    EqGraph(g.eq, band, Modifier.fillMaxWidth().height(170.dp))
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth()) {
        EQ_BANDS.forEachIndexed { b, n ->
            val enabled = g.eq[eqIdx(b)[0]] == 1f
            Box(Modifier.weight(1f).height(38.dp).clickable { band = b }, contentAlignment = Alignment.Center) {
                Text(n.replace(" ", "\n"), color = if (enabled) EQ_COLORS[b] else Dim, fontSize = 10.sp, lineHeight = 11.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                if (b == band) GoldBrackets(Modifier.matchParentSize(), len = 5f)
            }
        }
    }
    val ix = eqIdx(band)
    ToggleRow(EQ_BANDS[band], null, g.eq[ix[0]] == 1f, on) { vm.eqValue(ix[0], if (it) 1f else 0f) }
    val f = g.eq[ix[1]].coerceIn(20f, 20000f)
    val fx = (log10(f) - log10(20f)) / (log10(20000f) - log10(20f))
    LabeledBar("Freq", if (f >= 1000) "%.1fkHz".format(f / 1000) else "${f.roundToInt()}Hz", fx, 0f, 1f, on, typed = false) {
        vm.eqValue(ix[1], (20.0 * 1000.0.pow(it.toDouble())).roundToInt().toFloat())
    }
    Spacer(Modifier.height(16.dp))
    val q = g.eq[ix[2]]
    LabeledBar("Q", "%.2f".format(q), q, 0.1f, 10f, on, step = 0.01f) { vm.eqValue(ix[2], (it * 100).roundToInt() / 100f) }
    if (ix[3] >= 0) {
        Spacer(Modifier.height(16.dp))
        val gn = g.eq[ix[3]]
        LabeledBar("Gain", "${gn.roundToInt()}dB", gn, -20f, 20f, on) { vm.eqValue(ix[3], it.roundToInt().toFloat()) }
    }
    Spacer(Modifier.height(20.dp))
    Text(tr("Restaurar EQ padrão"), color = Gold, modifier = Modifier.clickable(enabled = on) { reset = true }.padding(vertical = 8.dp))
    if (reset) ConfirmDialog("Global EQ", tr("Voltar o EQ global para o padrão?"), tr("Restaurar"), { reset = false }) { reset = false; vm.eqReset() }
}

/** Approximate response of the 8 bands (RBJ biquads), drawn on a log axis. */
@Composable
private fun EqGraph(eq: FloatArray, sel: Int, modifier: Modifier) {
    Canvas(modifier.clip(RoundedCornerShape(4.dp)).background(Color(0xFF0E0E10))) {
        val w = size.width; val h = size.height
        fun xOf(f: Double) = ((log10(f) - log10(20.0)) / 3.0 * w).toFloat()
        fun yOf(db: Double) = (h / 2 - db / 25.0 * (h / 2)).toFloat()
        listOf(50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0, 5000.0, 10000.0).forEach {
            drawLine(Color(0xFF242428), Offset(xOf(it), 0f), Offset(xOf(it), h), 1f)
        }
        listOf(-20.0, -10.0, 0.0, 10.0, 20.0).forEach { drawLine(Color(0xFF242428), Offset(0f, yOf(it)), Offset(w, yOf(it)), 1f) }
        val fs = 48000.0
        fun bandDb(b: Int, f: Double): Double {
            val ix = eqIdx(b)
            if (eq[ix[0]] != 1f) return 0.0
            val f0 = eq[ix[1]].toDouble().coerceIn(20.0, 20000.0); val q = eq[ix[2]].toDouble().coerceAtLeast(0.1)
            val gain = if (ix[3] >= 0) eq[ix[3]].toDouble() else 0.0
            val a = 10.0.pow(gain / 40); val w0 = 2 * PI * f0 / fs; val alpha = sin(w0) / (2 * q); val cw = cos(w0)
            val (b0, b1, b2, a0, a1, a2) = when (b) {
                0 -> listOf((1 + cw) / 2, -(1 + cw), (1 + cw) / 2, 1 + alpha, -2 * cw, 1 - alpha)
                7 -> listOf((1 - cw) / 2, 1 - cw, (1 - cw) / 2, 1 + alpha, -2 * cw, 1 - alpha)
                1 -> { val sa = 2 * sqrt(a) * alpha
                    listOf(a * ((a + 1) - (a - 1) * cw + sa), 2 * a * ((a - 1) - (a + 1) * cw), a * ((a + 1) - (a - 1) * cw - sa),
                        (a + 1) + (a - 1) * cw + sa, -2 * ((a - 1) + (a + 1) * cw), (a + 1) + (a - 1) * cw - sa) }
                6 -> { val sa = 2 * sqrt(a) * alpha
                    listOf(a * ((a + 1) + (a - 1) * cw + sa), -2 * a * ((a - 1) + (a + 1) * cw), a * ((a + 1) + (a - 1) * cw - sa),
                        (a + 1) - (a - 1) * cw + sa, 2 * ((a - 1) - (a + 1) * cw), (a + 1) - (a - 1) * cw - sa) }
                else -> listOf(1 + alpha * a, -2 * cw, 1 - alpha * a, 1 + alpha / a, -2 * cw, 1 - alpha / a)
            }
            val ww = 2 * PI * f / fs
            val nr = b0 + b1 * cos(ww) + b2 * cos(2 * ww); val ni = -(b1 * sin(ww) + b2 * sin(2 * ww))
            val dr = a0 + a1 * cos(ww) + a2 * cos(2 * ww); val di = -(a1 * sin(ww) + a2 * sin(2 * ww))
            return 10 * log10((nr * nr + ni * ni) / (dr * dr + di * di))
        }
        val path = Path()
        for (i in 0..200) {
            val f = 20.0 * 1000.0.pow(i / 200.0)
            val db = (0 until 8).sumOf { bandDb(it, f) }.coerceIn(-25.0, 25.0)
            if (i == 0) path.moveTo(xOf(f), yOf(db)) else path.lineTo(xOf(f), yOf(db))
        }
        drawPath(path, Gold, style = Stroke(2.dp.toPx()))
        for (b in 0 until 8) {
            val ix = eqIdx(b)
            val f0 = eq[ix[1]].toDouble().coerceIn(20.0, 20000.0)
            val gain = if (ix[3] >= 0) eq[ix[3]].toDouble() else 0.0
            val c = if (eq[ix[0]] == 1f) EQ_COLORS[b] else Dim
            drawCircle(c, if (b == sel) 7.dp.toPx() else 5.dp.toPx(), Offset(xOf(f0), yOf(gain)), style = Stroke(2.dp.toPx()))
        }
    }
}

private operator fun <T> List<T>.component6(): T = this[5]

@Composable
private fun DisplayPage(s: UiState, vm: AmperoViewModel) {
    LaunchedEffect(s.connected) { if (s.connected) vm.requestGlobal(Commands.G_DISPLAY) }
    val g = s.global
    val on = s.connected
    fun set(f: Int, v: Int) = vm.setGlobal(Commands.G_DISPLAY, f, v)
    SectionLabel("PATCH MODE")
    Row(Modifier.fillMaxWidth()) {
        listOf("Mode 1" to "A01-1", "Mode 2" to tr("Nome")).forEachIndexed { i, (n, big) ->
            DisplayChoice(n, big, g.dispV(F.PATCH_MODE) == i, on, Modifier.weight(1f)) { set(F.PATCH_MODE, i) }
            if (i == 0) Spacer(Modifier.width(12.dp))
        }
    }
    SectionLabel("STOMP MODE")
    Row(Modifier.fillMaxWidth()) {
        listOf("Footswitch" to "FS", "FX Chain" to "FX").forEachIndexed { i, (n, big) ->
            DisplayChoice(n, big, g.dispV(F.STOMP_MODE) == i, on, Modifier.weight(1f)) { set(F.STOMP_MODE, i) }
            if (i == 0) Spacer(Modifier.width(12.dp))
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp)) {
        Text("DEVICE THEME", color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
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
private fun DisplayChoice(name: String, preview: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable(enabled = enabled, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF111114))
            .border(1.5.dp, if (selected) Gold else Color(0xFF3A3A40), RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
            Text(preview, color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.Bold)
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

