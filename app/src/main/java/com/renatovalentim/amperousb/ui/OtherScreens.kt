package com.renatovalentim.amperousb.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.renatovalentim.amperousb.data.Alg

// ------------------------------------------------------------------------- Module / FX select

private val MODULES: List<String> = listOf("DYN", "FREQ", "WAH", "DRV", "AMP", "PRE AMP", "CAB", "IR", "EQ", "MOD", "DLY", "RVB", "VOL", "FX LOOP", "CLONE", "NAM")

@Composable
fun FxSelectScreen(slot: Int, s: UiState, vm: AmperoViewModel, onClose: () -> Unit) {
    val currentCode = s.preset?.slotCode(slot) ?: -1
    val all: List<Alg> = remember { vm.catalog.all() }
    var module by rememberSaveable { mutableStateOf(vm.catalog.moduleOf(currentCode).takeIf { currentCode != -1 } ?: "DYN") }
    var picked by rememberSaveable { mutableStateOf(currentCode) }
    var classify by rememberSaveable { mutableStateOf("All") }
    var banner by rememberSaveable { mutableStateOf(true) }
    var detail by remember { mutableStateOf<Alg?>(null) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clickable(onClick = onClose).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("✕", color = TextMain, fontSize = 22.sp); Spacer(Modifier.width(10.dp)); Text("Cancel", color = TextMain, fontSize = 17.sp)
            }
            Text("Module / FX Select", color = TextMain, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Row(
                Modifier.clickable(enabled = s.connected && picked != -1 && picked != currentCode) { vm.changeAlg(slot, picked); onClose() }.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("✓", color = TextMain, fontSize = 22.sp); Spacer(Modifier.width(8.dp)); Text("OK", color = TextMain, fontSize = 17.sp)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        if (banner) Row(Modifier.fillMaxWidth().background(Color(0xFF8C7448)).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Segure um efeito da lista para ver os detalhes", color = TextMain, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text("✕", color = Color(0xFFD8D0C0), fontSize = 18.sp, modifier = Modifier.clickable { banner = false })
        }
        Row(Modifier.fillMaxSize()) {
            // categories
            LazyColumn(Modifier.width(118.dp).fillMaxHeight(), contentPadding = PaddingValues(vertical = 8.dp)) {
                items(MODULES) { m ->
                    val sel = m == module
                    Row(
                        Modifier.fillMaxWidth().clickable { module = m; classify = "All" }.padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                            ModuleIcon(m, moduleColor(m), Modifier.size(30.dp))
                            if (sel) GoldBrackets(Modifier.fillMaxSize())
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(m, color = if (sel) Gold else TextMain, fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Line))
            // effects of the category
            val inModule = all.filter { it.module == module }
            val classes = listOf("All") + inModule.map { it.classify }.filter { it.isNotBlank() }.distinct()
            val list = inModule.filter { classify == "All" || it.classify == classify }
            Column(Modifier.weight(1f)) {
                var open by remember { mutableStateOf(false) }
                Box(Modifier.padding(12.dp)) {
                    Row(
                        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(6.dp)).background(Panel).clickable { open = true }.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(classify, color = TextMain, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text("▾", color = Dim, fontSize = 16.sp)
                    }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        classes.forEach { c -> DropdownMenuItem(text = { Text(c) }, onClick = { classify = c; open = false }) }
                    }
                }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(list, key = { it.code }) { a ->
                        val sel = a.code == picked
                        Row(
                            Modifier.fillMaxWidth().pointerInput(a.code) {
                                detectTapGestures(onTap = { picked = a.code }, onLongPress = { detail = a })
                            }.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                                PedalTile(a, Modifier.size(64.dp))
                                if (sel) GoldBrackets(Modifier.fillMaxSize())
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(a.name, color = if (sel) Gold else TextMain, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(a.classify.ifBlank { a.module } + " · ${a.widgets.size} parâmetros", color = Dim, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
    detail?.let { a ->
        AlertDialog(
            onDismissRequest = { detail = null },
            confirmButton = { TextButton(onClick = { detail = null }) { Text("OK") } },
            title = { Text(a.name) },
            text = { Text("${a.module}${a.classify.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""}\n\nParâmetros: " + a.widgets.joinToString { it.name }) },
        )
    }
}

/** Generic pedal tile drawn in the category colour (no third-party artwork). */
@Composable
fun PedalTile(a: Alg, modifier: Modifier) {
    val c = moduleColor(a.module)
    Box(modifier.clip(RoundedCornerShape(6.dp)).background(Brush.verticalGradient(listOf(c.copy(alpha = 0.95f), c.copy(alpha = 0.55f)))),
        contentAlignment = Alignment.TopCenter) {
        Text(
            a.name.split(' ').take(2).joinToString("\n"), color = Color(0xFF111111), fontSize = 9.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, lineHeight = 10.sp, maxLines = 2, modifier = Modifier.padding(top = 6.dp, start = 3.dp, end = 3.dp),
        )
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 7.dp).size(20.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFFF2F2F2), Color(0xFF8A8A8A)))),
        )
    }
}

@Composable
fun GoldBrackets(modifier: Modifier) {
    Canvas(modifier) {
        val g = size.minDimension * 0.18f
        val e = size.width; val h = size.height
        val st = Stroke(2.dp.toPx())
        listOf(
            listOf(Offset(0f, g), Offset(0f, 0f), Offset(g, 0f)),
            listOf(Offset(e - g, 0f), Offset(e, 0f), Offset(e, g)),
            listOf(Offset(0f, h - g), Offset(0f, h), Offset(g, h)),
            listOf(Offset(e - g, h), Offset(e, h), Offset(e, h - g)),
        ).forEach { p -> drawPath(Path().apply { moveTo(p[0].x, p[0].y); lineTo(p[1].x, p[1].y); lineTo(p[2].x, p[2].y) }, Gold, style = st) }
    }
}

// ----------------------------------------------------------------------------------- patches

@Composable
fun PatchesScreen(s: UiState, vm: AmperoViewModel, onPicked: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var onlyUsed by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Text("Patch", color = TextMain, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp).width(48.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Gold))
        Row(
            Modifier.padding(16.dp).fillMaxWidth().height(50.dp).border(1.dp, Color(0xFF34343A), RoundedCornerShape(6.dp)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("⌕", color = TextMain, fontSize = 24.sp)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Search", color = Dim, fontSize = 17.sp)
                BasicTextField(query, { query = it }, singleLine = true, textStyle = TextStyle(color = TextMain, fontSize = 17.sp),
                    cursorBrush = SolidColor(Gold), modifier = Modifier.fillMaxWidth())
            }
        }
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.weight(1f).height(48.dp).border(1.dp, Color(0xFF34343A), RoundedCornerShape(6.dp))
                    .clickable { onlyUsed = !onlyUsed }.padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) { Text(if (onlyUsed) "somente ocupados" else "todos os patches", color = TextMain, fontSize = 16.sp) }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.height(48.dp).clip(RoundedCornerShape(6.dp)).background(Panel).clickable(enabled = s.connected, onClick = vm::loadNames).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Atualizar", color = TextMain, fontSize = 16.sp) }
        }
        if (s.names.isEmpty()) {
            Text(if (s.connected) "Carregando lista…" else "Conecte a Ampero para carregar os patches.", color = Dim, modifier = Modifier.padding(20.dp))
            return
        }
        val list = s.names.withIndex().filter { (i, n) ->
            (!onlyUsed || (n != "Empty" && n.isNotBlank())) &&
                (query.isBlank() || n.contains(query, true) || patchLabel(i, s.perBank).contains(query, true))
        }
        val state = rememberLazyListState()
        LaunchedEffect(s.currentIndex, query, onlyUsed) {
            if (query.isBlank()) s.currentIndex?.let { cur -> list.indexOfFirst { it.index == cur }.takeIf { it >= 0 }?.let { state.scrollToItem(maxOf(0, it - 3)) } }
        }
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            itemsIndexed(list, key = { _, it -> it.index }) { _, (i, name) ->
                val sel = i == s.currentIndex
                val empty = name == "Empty" || name.isBlank()
                Column(Modifier.fillMaxWidth().clickable(enabled = s.connected) { vm.selectPatch(i); onPicked() }) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).clip(CircleShape).background(if (sel) Gold else Color(0xFF3B3326)), contentAlignment = Alignment.Center) {
                            Text("%02d".format(i / s.perBank + 1), color = if (sel) Color(0xFF1A1407) else Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        Spacer(Modifier.width(18.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name.ifBlank { "—" }, color = if (empty) Dim else TextMain, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(patchLabel(i, s.perBank), color = Dim, fontSize = 14.sp)
                        }
                        if (sel) Text("●", color = Gold, fontSize = 14.sp)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1E1E22)))
                }
            }
        }
    }
}

// -------------------------------------------------------------------------------------- drum

private val DRUM_STYLES = listOf("Metro 1/4", "Metro 2/4", "Metro 3/4", "Metro 4/4", "Metro 5/4", "Metro 6/4", "Metro 7/4", "Metro 6/8")

@Composable
fun DrumScreen(s: UiState, vm: AmperoViewModel) {
    val d = s.drum
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Drum")
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(140.dp).clip(CircleShape).border(3.dp, Gold, CircleShape).clickable(enabled = s.connected) { vm.drumPlay(!d.playing) },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(52.dp)) {
                    val st = Stroke(4.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round)
                    if (d.playing) {
                        drawRoundRect(Gold, Offset(size.width * 0.12f, size.height * 0.12f), androidx.compose.ui.geometry.Size(size.width * 0.76f, size.height * 0.76f),
                            androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()), style = st)
                    } else {
                        drawPath(Path().apply { moveTo(size.width * 0.25f, size.height * 0.12f); lineTo(size.width * 0.88f, size.height * 0.5f); lineTo(size.width * 0.25f, size.height * 0.88f); close() }, Gold, style = st)
                    }
                }
            }
            Spacer(Modifier.width(24.dp))
            Column(Modifier.weight(1f)) {
                GoldSlider("BPM", d.bpm, 40, 250, s.connected) { vm.drumBpm(it) }
                Spacer(Modifier.height(10.dp))
                GoldSlider("Volume", d.volume, 0, 100, s.connected) { vm.drumVolume(it) }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Drum Sync", color = TextMain, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Box(Modifier.size(42.dp).clickable(enabled = s.connected) { vm.drumSync(!d.sync) }, contentAlignment = Alignment.Center) {
                        PowerIcon(if (d.sync) Gold else Dim, Modifier.size(36.dp))
                    }
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp)) {
            itemsIndexed(DRUM_STYLES) { i, name ->
                val sel = i == d.style
                Box(Modifier.fillMaxWidth().clickable(enabled = s.connected) { vm.drumStyle(i) }.padding(vertical = 4.dp)) {
                    Text("${i + 1}.  $name", color = if (sel) Gold else TextMain, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
                    if (sel) GoldBrackets(Modifier.matchParentSize())
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1E1E22)))
            }
            item {
                Text("Bateria em modo experimental: os comandos vêm do app oficial e ainda não foram confirmados na sua Ampero.",
                    color = Dim, fontSize = 12.sp, modifier = Modifier.padding(vertical = 14.dp))
            }
        }
    }
}

@Composable
private fun GoldSlider(label: String, value: Int, min: Int, max: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    var local by remember(value) { mutableStateOf(value.toFloat()) }
    Row { Text(label, color = TextMain, fontSize = 16.sp, modifier = Modifier.weight(1f)); Text(local.toInt().toString(), color = TextMain, fontSize = 16.sp) }
    Slider(
        value = local, onValueChange = { local = it }, onValueChangeFinished = { onChange(local.toInt()) },
        valueRange = min.toFloat()..max.toFloat(), enabled = enabled,
        colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold, inactiveTrackColor = Color(0xFF3B3326)),
    )
}

@Composable
fun ScreenTitle(title: String) {
    Text(title, color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp))
    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
}

// ------------------------------------------------------------------------------------ global

private val GLOBAL_ITEMS = listOf("Input/Output", "USB Audio", "Controls", "MIDI Settings", "Global EQ", "Display", "Factory Reset")

@Composable
fun GlobalScreen(s: UiState, vm: AmperoViewModel) {
    var info by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Global Settings")
        Spacer(Modifier.height(14.dp))
        GLOBAL_ITEMS.forEach { item ->
            val shape = CutCornerShape(bottomEnd = 18.dp)
            Row(
                Modifier.padding(horizontal = 18.dp, vertical = 5.dp).fillMaxWidth().height(58.dp).clip(shape)
                    .border(1.dp, Color(0xFF34343A), shape).clickable { info = item }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModuleIcon(
                    when (item) { "Global EQ" -> "EQ"; "Input/Output" -> "FX LOOP"; "USB Audio" -> "IR"; "Controls" -> "VOL"; "MIDI Settings" -> "DLY"; else -> "?" },
                    TextMain, Modifier.size(28.dp),
                )
                Spacer(Modifier.width(14.dp))
                Text(item, color = TextMain, fontSize = 17.sp, modifier = Modifier.weight(1f))
                ChevronIcon(false, TextMain, Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Patches por banco (numeração A01-1)", color = Dim, fontSize = 13.sp, modifier = Modifier.weight(1f))
            listOf(3, 4, 5).forEach { n ->
                Box(
                    Modifier.padding(start = 8.dp).clip(RoundedCornerShape(6.dp)).background(if (s.perBank == n) Gold else Panel)
                        .clickable { vm.setPerBank(n) }.padding(horizontal = 14.dp, vertical = 8.dp),
                ) { Text("$n", color = if (s.perBank == n) Color.Black else TextMain) }
            }
        }
    }
    info?.let {
        AlertDialog(
            onDismissRequest = { info = null },
            confirmButton = { TextButton(onClick = { info = null }) { Text("OK") } },
            title = { Text(it) },
            text = {
                Text(
                    if (it == "Factory Reset") "Desativado no app para não apagar seus presets por engano."
                    else "Essa tela chega numa próxima versão: os comandos já foram mapeados, falta validar o formato com a sua Ampero."
                )
            },
        )
    }
}

// ---------------------------------------------------------------------------------------- my

@Composable
fun MyScreen(s: UiState, vm: AmperoViewModel) {
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("My")
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (s.connected) Color(0xFF66BB6A) else Color(0xFFEF5350)))
                Spacer(Modifier.width(8.dp))
                Text(if (s.connected) "Conectado: ${s.deviceName ?: "Ampero"}" else "Desconectado", color = TextMain)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = vm::reconnect) { Text("Procurar", color = Gold) }
                TextButton(onClick = vm::refreshAll, enabled = s.connected) { Text("Atualizar", color = Gold) }
                TextButton(onClick = vm::clearLog) { Text("Limpar log", color = Gold) }
            }
            Text("LOG DE COMUNICAÇÃO", color = Dim, fontSize = 11.sp)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp)) {
            items(s.log) { line ->
                Text(line, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFFBDBDC2), modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}
