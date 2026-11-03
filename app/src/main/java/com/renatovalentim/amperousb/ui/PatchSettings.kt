package com.renatovalentim.amperousb.ui

import com.composables.icons.lucide.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CutCornerShape
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.renatovalentim.amperousb.protocol.ExpRange
import com.renatovalentim.amperousb.protocol.FsFunctions
import com.renatovalentim.amperousb.protocol.MidiMsg
import com.renatovalentim.amperousb.protocol.PresetDump
import kotlin.math.roundToInt

/** Pages of the patch "Settings" tab, in the Stage app's order (Patch MIDI is an extra of this app). */
internal val SETTINGS_PAGES: List<String> = listOf("FS Settings", "Quick Access Para", "EXP 1", "EXP 2", "EXP 3", "Patch MIDI")
private val SETTINGS_TITLES: List<String> = listOf("FS Settings", "Quick Access Para", "EXP1 Settings", "EXP2 Settings", "EXP3 Settings", "Patch MIDI")

/** "Settings" tab: one row per page, like the Stage app; each row opens its page full screen. */
@Composable
fun PatchSettingsTab(s: UiState, vm: AmperoViewModel, openPage: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        SETTINGS_PAGES.forEachIndexed { i, title ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp).height(56.dp)
                    .clip(CutCornerShape(bottomEnd = 18.dp)).border(1.dp, Color(0xFF2A2A2F), CutCornerShape(bottomEnd = 18.dp))
                    .clickable { openPage(i) }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LineIcon(when (i) {
                    0 -> com.composables.icons.lucide.Lucide.Stamp
                    1 -> com.composables.icons.lucide.Lucide.CircleGauge
                    5 -> com.composables.icons.lucide.Lucide.KeyboardMusic
                    else -> com.composables.icons.lucide.Lucide.Footprints
                }, TextMain, Modifier.size(24.dp))
                Spacer(Modifier.width(16.dp))
                Text(title, color = TextMain, fontSize = 17.sp, modifier = Modifier.weight(1f))
                ChevronIcon(false, TextMain, Modifier.size(16.dp))
            }
        }
    }
}

/** One settings page, full screen with a back arrow (the bottom bar is hidden, as in the Stage app). */
@Composable
fun PatchSettingsPage(page: Int, s: UiState, vm: AmperoViewModel, onBack: () -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        ScreenTitle(SETTINGS_TITLES.getOrElse(page) { "" }, onBack = onBack)
        Divider()
        val p = s.preset
        if (p == null) { Text(tr("Carregando patch…"), color = Dim, modifier = Modifier.padding(24.dp)); return }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            when (page) {
                0 -> FootswitchTab(s, p, vm)
                1 -> QuickAccessTab(s, p, vm)
                5 -> PatchMidiTab(p, vm, true)
                else -> ExpTab(page - 2, s, p, vm)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Chips to choose one of n items (FS 1-4, Para 1-3, Target 1-4). */
@Composable
private fun IndexChips(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, l ->
            Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(3.dp)).background(Panel)
                .clickable { onSelect(i) }.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                Text(l, color = if (i == selected) Gold else TextMain, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                    overflow = TextOverflow.Ellipsis)
                if (i == selected) GoldBrackets(Modifier.matchParentSize(), len = 7f)
            }
        }
    }
}

private fun slotName(s: UiState, p: PresetDump, vm: AmperoViewModel, pos: Int): String? {
    val slot = p.slotAt(pos)
    if (p.isEmpty(slot)) return null
    return com.renatovalentim.amperousb.protocol.Modules.name(p.module(slot))
}

private fun fsLabel(s: UiState, p: PresetDump, vm: AmperoViewModel, fs: Int): String {
    val f = p.footswitch(fs)
    val ctrl = FsFunctions.ctrlIndex(f)
    if (ctrl >= 0) {
        val on = p.ctrlSlots(ctrl).withIndex().filter { it.value }.map { (pos, _) ->
            "${positionLabel(pos)} ${slotName(s, p, vm, pos) ?: ""}".trim()
        }
        // one line like the official app: the first effect and how many more it controls
        return if (on.isEmpty()) "Ctrl" else on.first() + if (on.size > 1) " +${on.size - 1}" else ""

    }
    return if (f == FsFunctions.OFF) "OFF" else FsFunctions.name(f)
}

@Composable
private fun FootswitchTab(s: UiState, p: PresetDump, vm: AmperoViewModel) {
    var fs by rememberSaveable { mutableIntStateOf(0) }
    val enabled = true
    IndexChips((0 until 4).map { "${it + 1}  ${fsLabel(s, p, vm, it)}" }, fs) { fs = it }
    val f = p.footswitch(fs)
    val ctrl = FsFunctions.ctrlIndex(f)
    SectionLabel("Effect Slot ${fs + 1}")
    for (row in 0 until 2) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (col in 0 until 6) {
                val pos = row * 6 + col
                val name = slotName(s, p, vm, pos)
                val on = ctrl == fs && p.ctrlSlots(fs)[pos]
                Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(3.dp)).background(if (on) Color(0xFF3A2F1A) else Panel)
                    .border(1.dp, if (on) Gold else Color.Transparent, RoundedCornerShape(3.dp))
                    .clickable(enabled = enabled && name != null) { vm.toggleCtrlSlot(fs, pos) }, contentAlignment = Alignment.Center) {
                    if (name == null) PlusIcon(Dim, Modifier.size(14.dp))
                    else Text(short(name), color = if (on) Gold else TextMain, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
    SectionLabel(tr("Função"))
    FsFunctions.PATCH_OPTIONS.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { code ->
                val sel = f == code
                Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(3.dp)).background(Panel)
                    .clickable(enabled = enabled) { vm.setFootswitch(fs, code) }, contentAlignment = Alignment.Center) {
                    Text(if (code == FsFunctions.OFF) "OFF" else FsFunctions.name(code), color = if (sel) Gold else TextMain, fontSize = 13.sp)
                    if (sel) GoldBrackets(Modifier.matchParentSize(), len = 6f)
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
        Spacer(Modifier.height(6.dp))
    }
    if (FsFunctions.hasMidi(f)) {
        SectionLabel("MIDI")
        for (m in 0 until 3) MidiRow(m + 1, p.midi(fs, m), enabled) { vm.setFsMidi(fs, m, it) }
    }
}

@Composable
private fun MidiRow(n: Int, m: MidiMsg, enabled: Boolean, onChange: (MidiMsg) -> Unit) {
    var dialog by remember { mutableStateOf<String?>(null) }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(3.dp)).background(Panel).padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(22.dp).border(1.dp, Gold, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
            Text("$n", color = Gold, fontSize = 11.sp)
        }
        Spacer(Modifier.width(10.dp))
        MidiField("CH", if (m.off) "OFF" else "${m.channel + 1}", Modifier.weight(1f), enabled) { dialog = "ch" }
        MidiField("CC", if (m.off) "-" else "${m.cc}", Modifier.weight(1f), enabled && !m.off) { dialog = "cc" }
        MidiField("Data", if (m.off) "-" else "${m.value}", Modifier.weight(1f), enabled && !m.off) { dialog = "val" }
    }
    when (dialog) {
        "ch" -> ChoiceDialog("Channel", listOf("OFF") + (1..16).map { "$it" }, if (m.off) 0 else m.channel + 1, { dialog = null }) {
            dialog = null; onChange(if (it == 0) m.copy(channel = -1) else m.copy(channel = it - 1))
        }
        "cc" -> NumberInputDialog("CC", m.cc.toFloat(), 0f, 127f, 1f, { dialog = null }) { dialog = null; onChange(m.copy(cc = it.roundToInt())) }
        "val" -> NumberInputDialog("Data", m.value.toFloat(), 0f, 127f, 1f, { dialog = null }) { dialog = null; onChange(m.copy(value = it.roundToInt())) }
    }
}

@Composable
private fun MidiField(label: String, value: String, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    Row(modifier.clickable(enabled = enabled, onClick = onClick).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Dim, fontSize = 12.sp)
        Spacer(Modifier.width(6.dp))
        Text(value, color = if (enabled) TextMain else Dim, fontSize = 15.sp)
    }
}

/** Target list: OFF, used chain positions, then the extra targets. */
private fun targetOptions(p: PresetDump, extras: List<Pair<Int, String>>): List<Pair<Int, String>> {
    val list = mutableListOf(-1 to "OFF")
    for (pos in 0 until PresetDump.SLOTS) {
        val slot = p.slotAt(pos)
        if (!p.isEmpty(slot)) list += pos to "${positionLabel(pos)}-${com.renatovalentim.amperousb.protocol.Modules.name(p.module(slot))}"
    }
    return list + extras
}

@Composable
private fun TargetAndParam(
    s: UiState, p: PresetDump, vm: AmperoViewModel, target: Int, param: Int, extras: List<Pair<Int, String>>,
    onTarget: (Int) -> Unit, onParam: (Int) -> Unit,
) {
    val opts = targetOptions(p, extras)
    val sel = opts.indexOfFirst { it.first == target }.coerceAtLeast(0)
    PickerRow("Slot/Func", opts.map { it.second }, sel, true) { onTarget(opts[it].first) }
    Divider()
    if (target in 0 until PresetDump.SLOTS) {
        val slot = p.slotAt(target)
        val alg = vm.catalog[p.slotCode(slot)]
        val widgets = alg?.widgets.orEmpty()
        val wi = widgets.indexOfFirst { it.id == param }.coerceAtLeast(0)
        if (alg != null) Text(vm.nameOf(s, p.slotCode(slot)), color = Dim, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        PickerRow(tr("Para"), widgets.map { it.name }, wi, widgets.isNotEmpty()) { onParam(widgets[it].id) }
        Divider()
    }
}

@Composable
private fun QuickAccessTab(s: UiState, p: PresetDump, vm: AmperoViewModel) {
    var knob by rememberSaveable { mutableIntStateOf(0) }
    val extras = buildList {
        add(12 to "Patch Volume"); add(13 to "Patch Tempo"); add(14 to "Input Level A")
        val r = p.routing
        if (r.input(1) != 5 && r.input(1) != 6) add(15 to "Input Level B")
    }
    val label = { i: Int -> targetOptions(p, extras).firstOrNull { it.first == p.quickTarget(i) }?.second ?: "OFF" }
    IndexChips((0 until 3).map { trf("Para %d", it + 1) + "\n" + label(it) }, knob) { knob = it }
    TargetAndParam(s, p, vm, p.quickTarget(knob), p.quickParam(knob), extras,
        onTarget = { vm.setQuickTarget(knob, it) }, onParam = { vm.setQuickParam(knob, it) })
}

@Composable
private fun PatchMidiTab(p: PresetDump, vm: AmperoViewModel, enabled: Boolean) {
    Text(tr("Mensagens enviadas ao carregar este patch"), color = Dim, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
    for (m in 0 until 6) MidiRow(m + 1, p.midi(-1, m), enabled) { vm.setPatchMidi(m, it) }
}

@Composable
private fun ExpTab(exp: Int, s: UiState, p: PresetDump, vm: AmperoViewModel) {
    var target by rememberSaveable(exp) { mutableIntStateOf(0) }
    val extras = listOf(12 to "Patch Volume", 13 to "Patch Tempo")
    val label = { i: Int -> targetOptions(p, extras).firstOrNull { it.first == p.expTarget(exp, i) }?.second ?: "OFF" }
    IndexChips((0 until 4).map { "Target ${it + 1}\n${label(it)}" }, target) { target = it }
    val obj = p.expTarget(exp, target)
    TargetAndParam(s, p, vm, obj, p.expParam(exp, target), extras,
        onTarget = { vm.setExpTarget(exp, target, it) }, onParam = { vm.setExpParam(exp, target, it) })
    if (obj < 0) return
    val r = p.expRange(exp, target)
    var lo = 0f; var hi = 100f
    if (obj == 13) { lo = 40f; hi = 300f }
    if (obj in 0 until PresetDump.SLOTS) vm.catalog[p.slotCode(p.slotAt(obj))]?.widgets?.firstOrNull { it.id == p.expParam(exp, target) }
        ?.let { lo = it.min; hi = it.max }
    SectionLabel("Range")
    LabeledBar("Min", fmtNum(r.min, if (hi - lo <= 10f) 1 else 0), r.min, lo, hi, true, step = if (hi - lo <= 10f) 0.1f else 1f) {
        vm.setExpRange(exp, target, r.copy(min = it))
    }
    Spacer(Modifier.height(16.dp))
    LabeledBar("Max", fmtNum(r.max, if (hi - lo <= 10f) 1 else 0), r.max, lo, hi, true, step = if (hi - lo <= 10f) 0.1f else 1f) {
        vm.setExpRange(exp, target, r.copy(max = it))
    }
    PickerRow("Curve", listOf("Line", "Exp", "Log"), r.curve, true) { vm.setExpRange(exp, target, r.copy(curve = it)) }
    ToggleRow("Auto-OFF", tr("Desliga o efeito com o pedal parado no início"), r.autoOff, true) {
        vm.setExpRange(exp, target, r.copy(autoOff = it))
    }
    if (r.autoOff) LabeledBar("OFF Time", "${r.offTimeMs.roundToInt()}ms", r.offTimeMs, 20f, 2000f, true) {
        vm.setExpRange(exp, target, r.copy(offTimeMs = it.roundToInt().toFloat()))
    }
}

@Suppress("unused")
private fun keepRange(r: ExpRange) = r
