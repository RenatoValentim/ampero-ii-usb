package com.renatovalentim.amperousb.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.renatovalentim.amperousb.data.Widget
import com.renatovalentim.amperousb.protocol.PresetDump
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun EditorScreen(s: UiState, vm: AmperoViewModel, openPatches: () -> Unit, openFxSelect: (Int) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showSave by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (!s.connected) NotConnectedBanner(vm)
        PatchBox(s, vm)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        // Edit | Settings ........ Save
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            TopTab("Edit", tab == 0) { tab = 0 }
            Spacer(Modifier.width(28.dp))
            TopTab("Settings", tab == 1) { tab = 1 }
            Spacer(Modifier.weight(1f))
            Row(Modifier.clickable { showSave = true }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                SaveIcon(TextMain, Modifier.size(24.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save", color = TextMain, fontSize = 16.sp)
            }
        }
        if (tab == 0) EditTab(s, vm, openPatches, openFxSelect) else PatchSettingsTab(s)
        Spacer(Modifier.height(20.dp))
    }
    if (showSave) AlertDialog(
        onDismissRequest = { showSave = false },
        confirmButton = { TextButton(onClick = { showSave = false }) { Text("OK") } },
        title = { Text("Salvar patch") },
        text = {
            Text("Salvar pelo app ainda não foi validado com a sua Ampero, então está desligado para não arriscar seus presets. " +
                "Por enquanto, salve pelo botão SAVE da pedaleira; as edições feitas aqui já estão nela.")
        },
    )
}

@Composable
fun NotConnectedBanner(vm: AmperoViewModel) {
    Row(
        Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF3A1E1E))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Ampero não conectada — ligue o cabo OTG", color = Color(0xFFFFB4AB), fontSize = 13.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = vm::reconnect) { Text("Procurar", color = Gold) }
    }
}

@Composable
private fun PatchBox(s: UiState, vm: AmperoViewModel) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).height(48.dp).border(1.dp, Color(0xFF3A3A40), RoundedCornerShape(6.dp)).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(s.currentIndex?.let { patchLabel(it, s.perBank) } ?: "---", color = TextMain, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Box(Modifier.padding(horizontal = 8.dp).width(1.dp).height(22.dp).background(Color(0xFF4A4A50)))
            Text(s.currentName ?: "—", color = TextMain, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (s.edited) Box(Modifier.size(7.dp).clip(RoundedCornerShape(4.dp)).background(Gold))
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(40.dp).clickable(enabled = s.connected, onClick = vm::previous), contentAlignment = Alignment.Center) {
            ChevronIcon(true, Gold, Modifier.size(28.dp))
        }
        Box(Modifier.width(1.dp).height(22.dp).background(Color(0xFF4A4A50)))
        Box(Modifier.size(40.dp).clickable(enabled = s.connected, onClick = vm::next), contentAlignment = Alignment.Center) {
            ChevronIcon(false, Gold, Modifier.size(28.dp))
        }
        Box {
            Box(Modifier.size(40.dp).clickable { menu = true }, contentAlignment = Alignment.Center) {
                Text("•••", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Recarregar patch") }, onClick = { menu = false; s.currentIndex?.let(vm::selectPatch) })
                DropdownMenuItem(text = { Text("Recarregar lista de patches") }, onClick = { menu = false; vm.loadNames() })
            }
        }
    }
}

@Composable
private fun TopTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = if (selected) TextMain else Dim, fontSize = 19.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        Spacer(Modifier.height(5.dp))
        Box(Modifier.width(36.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (selected) Gold else Color.Transparent))
    }
}

@Composable
private fun EditTab(s: UiState, vm: AmperoViewModel, openPatches: () -> Unit, openFxSelect: (Int) -> Unit) {
    ToolRow(s, vm, openPatches)
    Spacer(Modifier.height(10.dp))
    val slots = s.slots(vm.catalog)
    if (slots.isEmpty()) {
        Text(if (s.connected) "Carregando preset…" else "Conecte a Ampero para ver a cadeia de efeitos.", color = Dim,
            modifier = Modifier.padding(24.dp))
        return
    }
    ChainPanel(slots, s.selectedSlot, onSelect = vm::selectSlot, onToggle = vm::toggleSlot)
    Spacer(Modifier.height(18.dp))
    val sel = s.selectedSlot?.let { slots.getOrNull(it) }
    if (sel != null && !sel.empty) {
        BlockControls(s, sel, vm, openFxSelect)
    } else if (sel != null) {
        EmptySlotBar(sel.slot, openFxSelect)
    }
}

@Composable
private fun ToolRow(s: UiState, vm: AmperoViewModel, openPatches: () -> Unit) {
    var sceneMenu by remember { mutableStateOf(false) }
    val p = s.preset
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Row(
                Modifier.height(48.dp).clip(CutCornerShape(bottomEnd = 8.dp)).background(Color(0xFF141417))
                    .border(1.dp, Color(0xFF26262B), CutCornerShape(bottomEnd = 8.dp))
                    .clickable { sceneMenu = true }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(contentAlignment = Alignment.BottomCenter) {
                    SceneIcon(TextMain, Modifier.size(30.dp))
                    Text("S${s.scene + 1}", color = TextMain, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.offset(y = (-4).dp))
                }
                Spacer(Modifier.width(8.dp))
                ChevronIcon(false, TextMain, Modifier.size(14.dp).offset(y = 2.dp))
            }
            DropdownMenu(expanded = sceneMenu, onDismissRequest = { sceneMenu = false }) {
                (p?.sceneNames() ?: List(PresetDump.SCENES) { "Scene ${it + 1}" }).forEachIndexed { i, n ->
                    DropdownMenuItem(text = { Text("S${i + 1}  $n", color = if (i == s.scene) Gold else TextMain) },
                        onClick = { sceneMenu = false; vm.selectScene(i) })
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Box(Modifier.size(44.dp).clickable(onClick = openPatches), contentAlignment = Alignment.Center) {
            ListEditIcon(TextMain, Modifier.size(28.dp))
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.height(48.dp).clip(CutCornerShape(bottomEnd = 8.dp)).background(Color(0xFF141417))
                .border(1.dp, Color(0xFF26262B), CutCornerShape(bottomEnd = 8.dp)).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MetronomeIcon(TextMain, Modifier.size(24.dp))
            Spacer(Modifier.width(6.dp))
            Text(p?.bpm(s.scene)?.toString() ?: "--", color = TextMain, fontSize = 17.sp)
            Box(Modifier.padding(horizontal = 10.dp).width(1.dp).height(20.dp).background(Color(0xFF4A4A50)))
            SpeakerIcon(TextMain, Modifier.size(24.dp))
            Spacer(Modifier.width(6.dp))
            Text(p?.volume(s.scene)?.toString() ?: "--", color = TextMain, fontSize = 17.sp)
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF232327)), contentAlignment = Alignment.Center) {
            RoutingIcon(TextMain, Modifier.size(30.dp))
        }
    }
}

// ------------------------------------------------------------------------------------- chain

private val BLOCK: Dp = 44.dp

@Composable
private fun ChainPanel(slots: List<SlotView>, selected: Int?, onSelect: (Int) -> Unit, onToggle: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(170.dp)) {
        val density = LocalDensity.current
        val w = maxWidth
        val hex = 30.dp
        val left = hex + 8.dp
        val right = w - hex - 8.dp
        val gap = (right - left - BLOCK * 6) / 6
        val row1 = 58.dp
        val row2 = 128.dp
        fun xOf(i: Int): Dp = left + gap / 2 + (BLOCK + gap) * i

        // frame + connecting line
        Canvas(Modifier.fillMaxSize()) {
            val px = { d: Dp -> with(density) { d.toPx() } }
            val frame = Path().apply {
                val t = px(10.dp); val b = size.height - px(6.dp); val cut = px(24.dp)
                moveTo(0f, t + cut); lineTo(cut, t); lineTo(size.width - cut, t); lineTo(size.width, t + cut)
                moveTo(0f, b - cut); lineTo(cut, b); lineTo(size.width - cut, b); lineTo(size.width, b - cut)
            }
            drawPath(frame, Color(0xFF2A2A2E), style = Stroke(px(1.5.dp)))
            val lw = px(2.5.dp)
            val y1 = px(row1); val y2 = px(row2)
            val endX = px(xOf(5) + BLOCK + gap / 2)
            // row 1
            drawLine(ChainLine, Offset(px(hex), y1), Offset(endX, y1), lw)
            drawCircle(ChainLine, px(8.dp), Offset(endX + px(8.dp), y1), style = Stroke(lw))
            // U-turn to row 2
            val r = px(14.dp)
            val midY = (y1 + y2) / 2
            val loop = Path().apply {
                moveTo(endX + px(8.dp), y1 + px(8.dp))
                lineTo(endX + px(8.dp), midY - r)
                quadraticBezierTo(endX + px(8.dp), midY, endX + px(8.dp) - r, midY)
                lineTo(px(left) + r, midY)
                quadraticBezierTo(px(left), midY, px(left), midY + r)
                lineTo(px(left), y2 - r)
                quadraticBezierTo(px(left), y2, px(left) + r, y2)
                lineTo(size.width - px(hex), y2)
            }
            drawPath(loop, ChainLine, style = Stroke(lw, cap = StrokeCap.Round))
        }
        HexArrowIcon(TextMain, Modifier.size(hex).offset(x = 2.dp, y = row1 - hex / 2))
        HexArrowIcon(TextMain, Modifier.size(hex).offset(x = w - hex - 2.dp, y = row2 - hex / 2))

        slots.forEach { slot ->
            val row = slot.slot / 6
            val col = slot.slot % 6
            val y = if (row == 0) row1 else row2
            Box(Modifier.offset(x = xOf(col), y = y - BLOCK / 2)) {
                ChainBlock(slot, slot.slot == selected, onSelect, onToggle)
            }
        }
    }
}

@Composable
private fun ChainBlock(slot: SlotView, selected: Boolean, onSelect: (Int) -> Unit, onToggle: (Int) -> Unit) {
    val color = if (slot.on) moduleColor(slot.module) else Color(0xFF6A6A70)
    val gestures = Modifier.pointerInput(slot.slot, slot.empty) {
        detectTapGestures(onTap = { onSelect(slot.slot) }, onLongPress = { if (!slot.empty) onToggle(slot.slot) })
    }
    if (slot.empty) {
        Box(Modifier.size(BLOCK).then(gestures), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF111113))
                    .border(1.5.dp, if (selected) Gold else Color(0xFF2E2E33), RoundedCornerShape(6.dp)),
            )
        }
        return
    }
    Box(Modifier.size(BLOCK).then(gestures)) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 2.dp.toPx()
            val inset = 4.dp.toPx()
            val r = 5.dp.toPx()
            // border with a gap at the top for the label
            val path = Path().apply {
                val l = inset; val t = inset; val rr = size.width - inset; val b = size.height - inset
                moveTo(l + size.width * 0.12f, t); lineTo(l + r, t); quadraticBezierTo(l, t, l, t + r)
                lineTo(l, b - r); quadraticBezierTo(l, b, l + r, b); lineTo(rr - r, b); quadraticBezierTo(rr, b, rr, b - r)
                lineTo(rr, t + r); quadraticBezierTo(rr, t, rr - r, t); lineTo(rr - size.width * 0.12f, t)
            }
            drawRect(Color(0xFF0B0B0D), Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset))
            drawPath(path, color, style = Stroke(sw, cap = StrokeCap.Round))
            if (selected) { // gold corner brackets
                val g = 7.dp.toPx(); val o = 0f; val e = size.width
                val st = Stroke(2.5.dp.toPx())
                listOf(
                    listOf(Offset(o, g), Offset(o, o), Offset(g, o)),
                    listOf(Offset(e - g, o), Offset(e, o), Offset(e, g)),
                    listOf(Offset(o, e - g), Offset(o, e), Offset(g, e)),
                    listOf(Offset(e - g, e), Offset(e, e), Offset(e, e - g)),
                ).forEach { pts -> drawPath(Path().apply { moveTo(pts[0].x, pts[0].y); lineTo(pts[1].x, pts[1].y); lineTo(pts[2].x, pts[2].y) }, Gold, style = st) }
            }
        }
        ModuleIcon(slot.module, color, Modifier.size(24.dp).align(Alignment.Center).offset(y = 2.dp))
        Text(
            short(slot.module), color = TextMain.copy(alpha = if (slot.on) 1f else 0.5f), fontSize = 9.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopCenter).offset(y = (-2).dp).background(Bg).padding(horizontal = 1.dp),
            maxLines = 1,
        )
    }
}

private fun short(module: String): String = when (module.uppercase()) {
    "PRE AMP" -> "PRE"
    "FX LOOP" -> "LOOP"
    "FX SND" -> "SND"
    "FX RTN" -> "RTN"
    else -> module.uppercase()
}

// ------------------------------------------------------------------------------- block edit

@Composable
private fun BlockControls(s: UiState, slot: SlotView, vm: AmperoViewModel, openFxSelect: (Int) -> Unit) {
    val color = moduleColor(slot.module)
    val p = s.preset ?: return
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(54.dp).clip(RoundedCornerShape(6.dp)).background(if (slot.on) color.copy(alpha = 0.18f) else PanelHi)
                .clickable(enabled = s.connected) { vm.toggleSlot(slot.slot) },
            contentAlignment = Alignment.Center,
        ) { PowerIcon(if (slot.on) color else Dim, Modifier.size(32.dp)) }
        Spacer(Modifier.width(10.dp))
        Row(
            Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(6.dp)).background(Panel)
                .clickable { openFxSelect(slot.slot) }.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(slot.alg?.name ?: "Efeito 0x%08X".format(slot.code), color = TextMain, fontSize = 18.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            DoubleChevronIcon(Gold, Modifier.size(26.dp))
        }
    }
    Spacer(Modifier.height(16.dp))
    val widgets = slot.alg?.widgets.orEmpty()
    if (widgets.isEmpty()) Text("Sem parâmetros conhecidos para este efeito.", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
    widgets.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
            row.forEach { w ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                    val v = p.param(s.scene, slot.slot, w.id)
                    if (w.type == 3) {
                        ToggleControl(w, v, color, s.connected) { vm.setParam(slot.slot, w.id, it) }
                    } else {
                        Knob(w, v, color, s.connected, key = "${s.currentIndex}:${slot.slot}:${slot.code}:${w.id}") { vm.setParam(slot.slot, w.id, it) }
                    }
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun EmptySlotBar(slot: Int, openFxSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(54.dp).clip(RoundedCornerShape(6.dp)).background(Panel)
            .clickable { openFxSelect(slot) }.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Bloco ${slot + 1} vazio — escolher efeito", color = Dim, fontSize = 16.sp, modifier = Modifier.weight(1f))
        DoubleChevronIcon(Gold, Modifier.size(26.dp))
    }
}

private fun fmt(w: Widget, v: Float): String = if (w.step >= 1f) v.roundToInt().toString() else "%.1f".format(v)

/** Rotary knob (drag up/down). Label on top, value below, in the block colour. */
@Composable
fun Knob(w: Widget, value: Float, color: Color, enabled: Boolean, key: String, onChange: (Float) -> Unit) {
    var dragging by remember(key) { mutableStateOf(false) }
    var local by remember(key) { mutableFloatStateOf(value) }
    if (!dragging) local = value
    val range = (w.max - w.min).takeIf { it > 0f } ?: 1f
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(w.name, color = color, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier.size(84.dp).pointerInput(key, enabled) {
                if (!enabled) return@pointerInput
                var acc = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragging = true; acc = local },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { _, dy ->
                    acc = (acc - dy * range / (200.dp.toPx())).coerceIn(w.min, w.max)
                    val snapped = (Math.round((acc - w.min) / w.step) * w.step + w.min).coerceIn(w.min, w.max)
                    if (snapped != local) { local = snapped; onChange(snapped) }
                }
            },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val ring = 6.dp.toPx()
                val r = size.minDimension / 2 - ring / 2
                val tl = Offset(center.x - r, center.y - r)
                val sz = Size(2 * r, 2 * r)
                val frac = ((local - w.min) / range).coerceIn(0f, 1f)
                drawCircle(Color(0xFF1A1A1E), r + ring / 2)
                drawArc(color, 125f, 290f * frac, false, tl, sz, style = Stroke(ring, cap = StrokeCap.Round))
                val inner = r - ring
                drawCircle(Brush.radialGradient(listOf(Color(0xFF45454C), Color(0xFF232327)), center = Offset(center.x - inner * 0.3f, center.y - inner * 0.35f), radius = inner * 1.3f), inner)
                val ang = Math.toRadians(125.0 + 290.0 * frac)
                val a = inner * 0.25f; val b = inner * 0.62f
                drawLine(color, Offset(center.x + (a * cos(ang)).toFloat(), center.y + (a * sin(ang)).toFloat()),
                    Offset(center.x + (b * cos(ang)).toFloat(), center.y + (b * sin(ang)).toFloat()), 3.dp.toPx(), StrokeCap.Round)
                if (frac == 0f) {
                    val d = Math.toRadians(125.0)
                    drawCircle(color, 3.dp.toPx(), Offset(center.x + (r * cos(d)).toFloat(), center.y + (r * sin(d)).toFloat()))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(fmt(w, local), color = color, fontSize = 15.sp)
    }
}

@Composable
private fun ToggleControl(w: Widget, value: Float, color: Color, enabled: Boolean, onChange: (Float) -> Unit) {
    val on = value > (w.min + w.max) / 2
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(w.name, color = color, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(26.dp))
        Box(
            Modifier.width(64.dp).height(34.dp).clip(RoundedCornerShape(17.dp)).background(if (on) color else Color(0xFF48484E))
                .clickable(enabled = enabled) { onChange(if (on) w.min else w.max) },
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
        ) { Box(Modifier.padding(3.dp).size(28.dp).clip(RoundedCornerShape(14.dp)).background(Color.White)) }
        Spacer(Modifier.height(24.dp))
        Text(if (on) "On" else "Off", color = color, fontSize = 15.sp)
    }
}

@Composable
private fun PatchSettingsTab(s: UiState) {
    val p = s.preset
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingRow("Cena atual", p?.sceneNames()?.getOrNull(s.scene) ?: "—")
        SettingRow("BPM", p?.bpm(s.scene)?.toString() ?: "—")
        SettingRow("Volume do patch", p?.volume(s.scene)?.toString() ?: "—")
        SettingRow("Blocos ocupados", p?.let { d -> (0 until PresetDump.SLOTS).count { !d.isEmpty(it) }.toString() } ?: "—")
        Text("Edição de BPM, volume e MIDI do patch chega depois de validar esses comandos com a pedaleira.", color = Dim, fontSize = 12.sp)
    }
}

@Composable
fun SettingRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Panel).padding(16.dp)) {
        Text(label, color = TextMain, modifier = Modifier.weight(1f))
        Text(value, color = Gold)
    }
}
