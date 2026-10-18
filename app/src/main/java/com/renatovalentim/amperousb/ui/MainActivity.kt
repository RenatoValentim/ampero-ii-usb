package com.renatovalentim.amperousb.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.renatovalentim.amperousb.data.Widget
import com.renatovalentim.amperousb.protocol.PresetDump
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ------------------------------------------------------------------------------------ theme

private val Bg = Color(0xFF0E0E10)
private val Panel = Color(0xFF1B1B1F)
private val PanelHi = Color(0xFF26262B)
private val Gold = Color(0xFFDDA75E)
private val Dim = Color(0xFF8A8A90)

/** Category colours (one per module type). */
fun moduleColor(module: String): Color = when (module.uppercase()) {
    "AMP" -> Color(0xFF5590F2)
    "PRE AMP" -> Color(0xFFA9E33A)
    "CAB" -> Color(0xFFF0B052)
    "IR" -> Color(0xFFD9D9D9)
    "DRV" -> Color(0xFFF15454)
    "DYN" -> Color(0xFF19B2F0)
    "EQ" -> Color(0xFF52D1CF)
    "FREQ" -> Color(0xFF5562F2)
    "MOD" -> Color(0xFF45DD58)
    "DLY" -> Color(0xFFE2478F)
    "RVB" -> Color(0xFFE3CF45)
    "WAH" -> Color(0xFF9257E0)
    "VOL" -> Color(0xFFC646DF)
    "FX LOOP", "FX SND", "FX RTN" -> Color(0xFFE47A2A)
    "CLONE" -> Color(0xFFF1DFC0)
    "NAM" -> Color(0xFFCFCFCF)
    else -> Color(0xFFB0B0B0)
}

class MainActivity : ComponentActivity() {
    private val vm: AmperoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Gold, background = Bg, surface = Bg)) {
                AppScreen(vm)
            }
        }
    }
}

@Composable
fun AppScreen(vm: AmperoViewModel) {
    val s by vm.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF151518)) {
                val colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Gold, selectedTextColor = Gold, indicatorColor = Color(0xFF2A2620),
                    unselectedIconColor = Dim, unselectedTextColor = Dim,
                )
                NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Filled.Edit, null) }, label = { Text("Editor") }, colors = colors)
                NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Filled.List, null) }, label = { Text("Patches") }, colors = colors)
                NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Filled.Settings, null) }, label = { Text("Ajustes") }, colors = colors)
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize().background(Bg)) {
            when (tab) {
                0 -> EditorScreen(s, vm, openPatches = { tab = 1 })
                1 -> PatchesScreen(s, vm, onPicked = { tab = 0 })
                else -> SettingsScreen(s, vm)
            }
        }
    }
}

// ----------------------------------------------------------------------------------- editor

@Composable
private fun EditorScreen(s: UiState, vm: AmperoViewModel, openPatches: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        if (!s.connected) NotConnected(vm)
        PatchHeader(s, vm, openPatches)
        Spacer(Modifier.height(12.dp))
        SceneBar(s, vm)
        Spacer(Modifier.height(16.dp))
        val slots = s.slots(vm.catalog)
        if (slots.isEmpty()) {
            Text(if (s.connected) "Carregando preset…" else "", color = Dim, modifier = Modifier.padding(16.dp))
        } else {
            Chain(slots, s.selectedSlot, onSelect = vm::selectSlot, onToggle = vm::toggleSlot)
            Spacer(Modifier.height(16.dp))
            val sel = s.selectedSlot?.let { i -> slots.getOrNull(i) }
            if (sel != null && !sel.empty) BlockPanel(s, sel, vm)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun NotConnected(vm: AmperoViewModel) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF3A1E1E))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Ampero desconectada — ligue o cabo USB/OTG", color = Color(0xFFFFB4AB), fontSize = 13.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = vm::reconnect) { Text("Procurar") }
    }
}

@Composable
private fun PatchHeader(s: UiState, vm: AmperoViewModel, openPatches: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = vm::previous, enabled = s.connected) { Icon(Icons.Filled.KeyboardArrowLeft, "Anterior", Modifier.size(36.dp)) }
        Column(Modifier.weight(1f).clickable(onClick = openPatches), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.currentIndex?.let { "%03d".format(it + 1) } ?: "---", color = Gold, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
                if (s.edited) {
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Gold))
                    Text(" editado", color = Gold, fontSize = 11.sp)
                }
            }
            Text(
                s.currentName ?: "—", fontSize = 24.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White,
            )
        }
        IconButton(onClick = vm::next, enabled = s.connected) { Icon(Icons.Filled.KeyboardArrowRight, "Próximo", Modifier.size(36.dp)) }
    }
}

@Composable
private fun SceneBar(s: UiState, vm: AmperoViewModel) {
    val names = s.preset?.sceneNames() ?: List(PresetDump.SCENES) { "Scene ${it + 1}" }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { i, n ->
            val sel = i == s.scene
            val shape = CutCornerShape(bottomEnd = 10.dp)
            Box(
                Modifier.weight(1f).height(44.dp).clip(shape).background(if (sel) Color(0xFF2A2621) else Color(0xFF060607))
                    .border(1.5.dp, if (sel) Gold else Color(0xFF2C2C30), shape)
                    .clickable(enabled = s.connected) { vm.selectScene(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(n, fontSize = 12.sp, color = if (sel) Gold else Dim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp))
            }
        }
    }
}

@Composable
private fun Chain(slots: List<SlotView>, selected: Int?, onSelect: (Int) -> Unit, onToggle: (Int) -> Unit) {
    Column {
        Text("CADEIA DE SINAL  ·  toque para editar, segure para ligar/desligar", color = Dim, fontSize = 10.sp)
        Spacer(Modifier.height(8.dp))
        LazyRow(contentPadding = PaddingValues(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            itemsIndexed(slots) { i, slot ->
                if (i > 0) Box(Modifier.width(10.dp).height(2.dp).background(Color(0xFF3A3A40)))
                ChainBlock(slot, slot.slot == selected, onSelect, onToggle)
            }
        }
    }
}

@Composable
private fun ChainBlock(slot: SlotView, selected: Boolean, onSelect: (Int) -> Unit, onToggle: (Int) -> Unit) {
    val color = moduleColor(slot.module)
    val shape = RoundedCornerShape(12.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(62.dp)) {
        Box(
            Modifier.size(56.dp).clip(shape)
                .background(if (slot.empty) Color(0xFF141416) else color.copy(alpha = if (slot.on) 0.16f else 0.06f).compositeOverDark())
                .border(if (selected) 2.dp else 1.dp, if (selected) color else Color(0xFF2A2A2E), shape)
                .pointerInput(slot.slot, slot.empty) {
                    detectTapGestures(
                        onTap = { if (!slot.empty) onSelect(slot.slot) },
                        onLongPress = { if (!slot.empty) onToggle(slot.slot) },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (slot.empty) Text("+", color = Color(0xFF3C3C42), fontSize = 20.sp)
            else PowerGlyph(if (slot.on) color else Color(0xFF55555B), Modifier.size(26.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            if (slot.empty) "" else slot.module, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
            color = if (slot.on) color else Dim, maxLines = 1, textAlign = TextAlign.Center,
        )
    }
}

private fun Color.compositeOverDark(): Color {
    val a = alpha
    return Color(red * a + 0.08f * (1 - a), green * a + 0.08f * (1 - a), blue * a + 0.09f * (1 - a), 1f)
}

/** Power symbol drawn with Canvas (own artwork). */
@Composable
private fun PowerGlyph(color: Color, modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val stroke = size.minDimension * 0.12f
        val r = size.minDimension / 2 - stroke
        drawArc(color, startAngle = -55f, sweepAngle = 290f, useCenter = false,
            topLeft = Offset(center.x - r, center.y - r), size = Size(2 * r, 2 * r),
            style = Stroke(stroke, cap = StrokeCap.Round))
        drawLine(color, Offset(center.x, center.y - r - stroke * 0.3f), Offset(center.x, center.y - stroke * 0.2f), stroke, StrokeCap.Round)
    }
}

@Composable
private fun BlockPanel(s: UiState, slot: SlotView, vm: AmperoViewModel) {
    val color = moduleColor(slot.module)
    val p = s.preset ?: return
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Text(slot.module, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(slot.alg?.name ?: "Efeito 0x%08X".format(slot.code), fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Bloco ${slot.slot + 1}" + (slot.alg?.classify?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                    color = Dim, fontSize = 11.sp)
            }
            Switch(
                checked = slot.on, onCheckedChange = { vm.toggleSlot(slot.slot) }, enabled = s.connected,
                colors = SwitchDefaults.colors(checkedTrackColor = color, checkedThumbColor = Color.White, uncheckedTrackColor = PanelHi),
            )
        }
        Spacer(Modifier.height(14.dp))
        val widgets = slot.alg?.widgets.orEmpty()
        if (widgets.isEmpty()) Text("Sem parâmetros conhecidos para este efeito.", color = Dim, fontSize = 12.sp)
        widgets.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { w ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                        val v = p.param(s.scene, slot.slot, w.id)
                        when {
                            w.isSwitch -> SwitchControl(w, v, color, s.connected) { vm.setParam(slot.slot, w.id, it) }
                            w.isSelector -> SelectorControl(w, v, color, s.connected) { vm.setParam(slot.slot, w.id, it) }
                            else -> Knob(w, v, color, s.connected, key = "${s.currentIndex}:${slot.slot}:${w.id}") { vm.setParam(slot.slot, w.id, it) }
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private fun fmt(w: Widget, v: Float): String = if (w.step >= 1f) v.roundToInt().toString() else "%.1f".format(v)

/** Rotary knob drawn with Canvas; drag up/down to change. */
@Composable
private fun Knob(w: Widget, value: Float, color: Color, enabled: Boolean, key: String, onChange: (Float) -> Unit) {
    var dragging by remember(key) { mutableStateOf(false) }
    var local by remember(key) { mutableFloatStateOf(value) }
    if (!dragging) local = value
    val range = (w.max - w.min).takeIf { it > 0f } ?: 1f
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(78.dp).pointerInput(key, enabled) {
                if (!enabled) return@pointerInput
                var acc = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragging = true; acc = local },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { _, dy ->
                    acc = (acc - dy * range / (220.dp.toPx())).coerceIn(w.min, w.max)
                    val snapped = (Math.round((acc - w.min) / w.step) * w.step + w.min).coerceIn(w.min, w.max)
                    if (snapped != local) {
                        local = snapped; onChange(snapped)
                    }
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val stroke = 5.dp.toPx()
                val r = size.minDimension / 2 - stroke
                val tl = Offset(center.x - r, center.y - r)
                val sz = Size(2 * r, 2 * r)
                val frac = ((local - w.min) / range).coerceIn(0f, 1f)
                drawArc(Color(0xFF2E2E34), 135f, 270f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(if (enabled) color else Dim, 135f, 270f * frac, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                drawCircle(Color(0xFF0B0B0D), r - stroke * 1.6f)
                drawCircle(Color(0xFF2A2A30), r - stroke * 1.6f, style = Stroke(1.dp.toPx()))
                val ang = Math.toRadians((135.0 + 270.0 * frac))
                val inner = r * 0.25f
                val outer = r - stroke * 2.4f
                drawLine(
                    color, Offset(center.x + (inner * cos(ang)).toFloat(), center.y + (inner * sin(ang)).toFloat()),
                    Offset(center.x + (outer * cos(ang)).toFloat(), center.y + (outer * sin(ang)).toFloat()),
                    3.dp.toPx(), StrokeCap.Round,
                )
            }
            Text(fmt(w, local), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomCenter))
        }
        Text(w.name, color = Dim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SwitchControl(w: Widget, value: Float, color: Color, enabled: Boolean, onChange: (Float) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 14.dp)) {
        Switch(
            checked = value >= 0.5f + w.min, enabled = enabled,
            onCheckedChange = { onChange(if (it) w.max else w.min) },
            colors = SwitchDefaults.colors(checkedTrackColor = color, checkedThumbColor = Color.White, uncheckedTrackColor = PanelHi),
        )
        Spacer(Modifier.height(10.dp))
        Text(w.name, color = Dim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SelectorControl(w: Widget, value: Float, color: Color, enabled: Boolean, onChange: (Float) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 14.dp)) {
        Row(
            Modifier.clip(RoundedCornerShape(10.dp)).background(PanelHi),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { onChange((value - w.step).coerceAtLeast(w.min)) }, enabled = enabled) { Text("‹", fontSize = 18.sp) }
            Text(fmt(w, value), color = color, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            TextButton(onClick = { onChange((value + w.step).coerceAtMost(w.max)) }, enabled = enabled) { Text("›", fontSize = 18.sp) }
        }
        Spacer(Modifier.height(6.dp))
        Text(w.name, color = Dim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------------------------------------------------------------------------- patches

@Composable
private fun PatchesScreen(s: UiState, vm: AmperoViewModel, onPicked: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(query, { query = it }, placeholder = { Text("Buscar patch") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (s.names.isEmpty()) {
            TextButton(onClick = vm::loadNames, enabled = s.connected) { Text("Carregar lista da Ampero") }
            return
        }
        val list = s.names.withIndex().filter { query.isBlank() || it.value.contains(query, ignoreCase = true) || "%03d".format(it.index + 1).contains(query) }
        val state = rememberLazyListState()
        LaunchedEffect(s.currentIndex, query) {
            if (query.isBlank()) s.currentIndex?.let { state.scrollToItem(maxOf(0, it - 4)) }
        }
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(list, key = { it.index }) { (i, name) ->
                val sel = i == s.currentIndex
                val empty = name == "Empty" || name.isBlank()
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (sel) Color(0xFF2A2621) else Panel)
                        .border(1.dp, if (sel) Gold else Color.Transparent, RoundedCornerShape(10.dp))
                        .clickable(enabled = s.connected) { vm.selectPatch(i); onPicked() }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("%03d".format(i + 1), color = Gold, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                    Spacer(Modifier.width(14.dp))
                    Text(name.ifBlank { "—" }, color = if (empty) Dim else Color.White, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

// --------------------------------------------------------------------------------- settings

@Composable
private fun SettingsScreen(s: UiState, vm: AmperoViewModel) {
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (s.connected) Color(0xFF66BB6A) else Color(0xFFEF5350)))
            Spacer(Modifier.width(8.dp))
            Text(if (s.connected) "Conectado: ${s.deviceName ?: "Ampero"}" else "Desconectado", color = Color.White)
        }
        Row {
            TextButton(onClick = vm::reconnect) { Text("Procurar") }
            TextButton(onClick = vm::refreshAll, enabled = s.connected) { Text("Atualizar") }
            TextButton(onClick = vm::loadNames, enabled = s.connected) { Text("Recarregar lista") }
            TextButton(onClick = vm::clearLog) { Text("Limpar log") }
        }
        Text("LOG", color = Dim, fontSize = 11.sp)
        LazyColumn(Modifier.fillMaxSize()) {
            items(s.log) { line ->
                Text(line, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFFBDBDC2), modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}
