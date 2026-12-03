package com.renatovalentim.amperousb.ui

import com.renatovalentim.amperousb.domain.*
import androidx.compose.foundation.layout.offset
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
fun PatchSettingsTab(s: UiState, vm: AmperoViewModel, openPage: (Int) -> Unit) = PatchSettingsMenu(openPage)

/** The list of settings pages (no state needed: easy to snapshot). */
@Composable
fun PatchSettingsMenu(openPage: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        SETTINGS_PAGES.forEachIndexed { i, title ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp).height(UiSpec.MENU_ROW_HEIGHT)
                    .clip(CutCornerShape(bottomEnd = UiSpec.MENU_ROW_CUT)).border(1.dp, UiSpec.MENU_ROW_BORDER, CutCornerShape(bottomEnd = UiSpec.MENU_ROW_CUT))
                    .clickable { openPage(i) }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (i) {
                    0 -> FootswitchIcon(TextMain, Modifier.size(UiSpec.ROW_ICON))
                    1 -> KnobIcon(TextMain, Modifier.size(UiSpec.ROW_ICON))
                    5 -> MidiInIcon(TextMain, Modifier.size(UiSpec.ROW_ICON))
                    else -> ExpPedalIcon(i - 1, TextMain, Modifier.size(UiSpec.ROW_ICON))
                }
                Spacer(Modifier.width(16.dp))
                Text(title, color = TextMain, fontSize = UiSpec.MENU_TEXT_SIZE, modifier = Modifier.weight(1f))
                ChevronIcon(false, TextMain, Modifier.size(UiSpec.CHEVRON))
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
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            when (page) {
                0 -> FootswitchTab(s, p, vm)
                1 -> QuickAccessTab(s, p, vm)
                5 -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { PatchMidiTab(p, vm, true) }
                else -> ExpTab(page - 2, s, p, vm)
            }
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

/**
 * Equal-width tabs with a gold underline that slides with the pager ([position] = fractional page),
 * like the Stage app. [indicator] null = full tab width.
 */
@Composable
internal fun UnderlineTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, position: () -> Float = { selected.toFloat() },
                           indicator: androidx.compose.ui.unit.Dp? = null, textSize: androidx.compose.ui.unit.TextUnit = 18.sp,
                           selectedWeight: FontWeight = FontWeight.Normal) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        val tabW = maxWidth / labels.size
        val pos = position()
        val near = kotlin.math.round(pos).toInt()
        Column {
            Row(Modifier.fillMaxWidth()) {
                labels.forEachIndexed { i, l ->
                    Box(Modifier.weight(1f).clickable { onSelect(i) }, contentAlignment = Alignment.Center) {
                        Text(l, color = if (i == near) TextMain else Dim, fontSize = textSize, maxLines = 1,
                            fontWeight = if (i == near) selectedWeight else FontWeight.Normal, modifier = Modifier.padding(vertical = 10.dp))
                    }
                }
            }
            // the underline stretches while it travels and is back to its size on the next tab
            val w = (indicator ?: tabW) * stretchFactor(pos, if (indicator == null) 0.35f else 0.9f)
            Box(Modifier.offset(x = tabW * pos + (tabW - w) / 2).width(w).height(2.dp).background(Gold))
        }
    }
}

/** Effect-slot cell: square on the left, a large curve at the bottom right (as on the Stage app). */
private val SlotCellShape = RoundedCornerShape(topStart = 4.dp, topEnd = 10.dp, bottomEnd = 18.dp, bottomStart = 4.dp)

@Composable
private fun FootswitchTab(s: UiState, p: PresetDump, vm: AmperoViewModel) {
    var fs by rememberSaveable { mutableIntStateOf(0) }
    FootswitchContent(p, fs, onFs = { fs = it }, slotName = { slotName(s, p, vm, it) },
        onToggleSlot = { f, pos -> vm.toggleCtrlSlot(f, pos) }, onFunction = { f, code -> vm.setFootswitch(f, code) },
        onMidi = { f, m, msg -> vm.setFsMidi(f, m, msg) })
}

/** FS Settings body as the Stage app draws it; only data and callbacks (easy to snapshot). */
@Composable
fun FootswitchContent(p: PresetDump, selected: Int, onFs: (Int) -> Unit, slotName: (Int) -> String?, onToggleSlot: (Int, Int) -> Unit,
                      onFunction: (Int, Int) -> Unit, onMidi: (Int, Int, MidiMsg) -> Unit = { _, _, _ -> }) = Column(Modifier.fillMaxSize()) {
    val pager = rememberTabPager(PresetDump.FOOTSWITCHES, selected, onFs)
    // the pedal with the footswitch being edited lit; tapping a footswitch on it selects that one
    DevicePicture(Modifier.padding(vertical = 10.dp), selectedFs = selected, onFs = onFs)
    UnderlineTabs((0 until PresetDump.FOOTSWITCHES).map { "FS ${it + 1}" }, selected, onFs, position = { pager.position() })
    TabPages(pager, Modifier.weight(1f)) { fs ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 18.dp, bottom = 24.dp)) {
            FootswitchPage(p, fs, slotName, onToggleSlot, onFunction, onMidi)
        }
    }
}

/** One footswitch: Effect Slot box, function grid and MIDI. */
@Composable
private fun FootswitchPage(p: PresetDump, fs: Int, slotName: (Int) -> String?, onToggleSlot: (Int, Int) -> Unit,
                           onFunction: (Int, Int) -> Unit, onMidi: (Int, Int, MidiMsg) -> Unit) {
    val f = p.footswitch(fs)
    val slotMode = FsFunctions.ctrlIndex(f) == fs
    // "Effect Slot n": the footswitch turns the chosen blocks on/off; selected when the box is gold
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).border(1.dp, if (slotMode) Gold else UiSpec.CELL_BORDER, RoundedCornerShape(6.dp))
        .clickable { if (!slotMode) onFunction(fs, FsFunctions.ctrl(fs)) }.padding(10.dp)) {
        Text("Effect Slot ${fs + 1}", color = if (slotMode) Gold else Dim, fontSize = 18.sp, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
        for (row in 0 until 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0 until 6) {
                    val pos = row * 6 + col
                    val name = slotName(pos)
                    val on = slotMode && p.ctrlSlots(fs)[pos]
                    Box(Modifier.weight(1f).height(UiSpec.SLOT_CELL_HEIGHT).clip(SlotCellShape).border(1.dp, if (on) Gold else UiSpec.CELL_BORDER, SlotCellShape)
                        .background(if (on) Color(0x22D9A85B) else Color.Transparent)
                        .clickable(enabled = name != null) { onToggleSlot(fs, pos) }, contentAlignment = Alignment.Center) {
                        if (name == null) PlusIcon(TextMain, Modifier.size(16.dp))
                        else Text(short(name), color = if (on) Gold else TextMain, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
            if (row == 0) Spacer(Modifier.height(8.dp))
        }
    }
    Spacer(Modifier.height(24.dp))
    FsFunctions.PATCH_OPTIONS.chunked(UiSpec.FUNCTION_COLUMNS).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { code ->
                val sel = f == code
                Box(Modifier.weight(1f).height(UiSpec.FUNCTION_CELL_HEIGHT).clip(RoundedCornerShape(4.dp))
                    .border(1.5.dp, if (sel) Gold else UiSpec.CELL_BORDER, RoundedCornerShape(4.dp))
                    .clickable { onFunction(fs, code) }, contentAlignment = Alignment.Center) {
                    Text(if (code == FsFunctions.OFF) "Off" else FsFunctions.name(code), color = if (sel) Gold else Dim, fontSize = 13.sp,
                        maxLines = 1, softWrap = false, overflow = TextOverflow.Visible, textAlign = TextAlign.Center)
                }
            }
            repeat(UiSpec.FUNCTION_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
        }
        Spacer(Modifier.height(10.dp))
    }
    if (FsFunctions.hasMidi(f)) {
        SectionLabel("MIDI")
        for (m in 0 until 3) MidiRow(m + 1, p.midi(fs, m), true) { onMidi(fs, m, it) }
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
    // Stage-style list in an outlined box: icon + name, selected one gold with corner brackets
    Column(Modifier.fillMaxWidth().padding(top = 16.dp).border(1.dp, Color(0xFF3A3A40), RoundedCornerShape(4.dp)).padding(vertical = 10.dp, horizontal = 12.dp)) {
        opts.forEach { (code, name) ->
            val sel = code == target
            Box(Modifier.fillMaxWidth().height(60.dp).clickable { onTarget(code) }, contentAlignment = Alignment.CenterStart) {
                Row(Modifier.padding(start = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                    val c = if (sel) Gold else TextMain
                    when {
                        code < 0 -> CloseIcon(Dim, Modifier.size(UiSpec.ROW_ICON))
                        code == 12 -> SpeakerIcon(c, Modifier.size(UiSpec.ROW_ICON))
                        code == 13 -> MetronomeIcon(c, Modifier.size(UiSpec.ROW_ICON))
                        code >= 14 -> KnobIcon(c, Modifier.size(UiSpec.ROW_ICON))
                        else -> ModuleIcon(com.renatovalentim.amperousb.protocol.Modules.name(p.module(p.slotAt(code))), c, Modifier.size(UiSpec.ROW_ICON))
                    }
                    Spacer(Modifier.width(16.dp))
                    Text(if (code < 0) "Off" else name, color = c, fontSize = 18.sp)
                }
                if (sel) GoldBrackets(Modifier.matchParentSize(), len = 8f)
            }
        }
    }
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
    val pager = rememberTabPager(3, knob) { knob = it }
    Column(Modifier.fillMaxSize()) {
        UnderlineTabs((0 until 3).map { "Para ${it + 1}" }, knob, { knob = it }, position = { pager.position() })
        TabPages(pager, Modifier.weight(1f)) { k ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                TargetAndParam(s, p, vm, p.quickTarget(k), p.quickParam(k), extras,
                    onTarget = { vm.setQuickTarget(k, it) }, onParam = { vm.setQuickParam(k, it) })
            }
        }
    }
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
    val pager = rememberTabPager(4, target) { target = it }
    Column(Modifier.fillMaxSize()) {
        DevicePicture(Modifier.padding(vertical = 10.dp), selectedExp = exp) // EXP 1/2 = built-in pedal, EXP 3 = EXP/CTRL jack
        UnderlineTabs((0 until 4).map { "Target${it + 1}" }, target, { target = it }, position = { pager.position() })
        TabPages(pager, Modifier.weight(1f)) { t ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) { ExpTargetPage(exp, t, s, p, vm, extras) }
        }
    }
}

@Composable
private fun ExpTargetPage(exp: Int, target: Int, s: UiState, p: PresetDump, vm: AmperoViewModel, extras: List<Pair<Int, String>>) {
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
