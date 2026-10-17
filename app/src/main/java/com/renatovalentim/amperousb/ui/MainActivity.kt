package com.renatovalentim.amperousb.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    private val vm: AmperoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFFFB74D), secondary = Color(0xFF80CBC4))) {
                AmperoScreen(vm)
            }
        }
    }
}

@Composable
fun AmperoScreen(vm: AmperoViewModel) {
    val s by vm.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
            StatusBar(s, onReconnect = vm::reconnect)
            Spacer(Modifier.height(12.dp))
            CurrentPatch(s, vm)
            Spacer(Modifier.height(12.dp))
            TabRow(selectedTabIndex = tab) {
                listOf("Patches", "Controles", "Log").forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> PatchList(s, vm)
                    1 -> Controls(s, vm)
                    else -> LogView(s, vm)
                }
            }
        }
    }
}

@Composable
private fun StatusBar(s: UiState, onReconnect: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(if (s.connected) Color(0xFF66BB6A) else Color(0xFFEF5350)))
        Spacer(Modifier.width(8.dp))
        Text(
            if (s.connected) (s.deviceName ?: "Ampero") else "Ampero desconectada — ligue o cabo USB-C",
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
        )
        if (!s.connected) TextButton(onClick = onReconnect) { Text("Procurar") }
    }
}

@Composable
private fun CurrentPatch(s: UiState, vm: AmperoViewModel) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            val idx = s.currentIndex
            Text(
                if (idx != null) "Patch %03d".format(idx + 1) + if (s.edited) "  • editado" else "" else "Patch —",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
            )
            Text(
                idx?.let { s.names.getOrNull(it) } ?: "—",
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(onClick = vm::previous, enabled = s.connected, modifier = Modifier.weight(1f).height(56.dp)) {
                    Text("◀  Anterior", fontSize = 18.sp)
                }
                Button(onClick = vm::next, enabled = s.connected, modifier = Modifier.weight(1f).height(56.dp)) {
                    Text("Próximo  ▶", fontSize = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun PatchList(s: UiState, vm: AmperoViewModel) {
    if (s.names.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Lista de patches ainda não carregada.")
            Spacer(Modifier.height(12.dp))
            Button(onClick = vm::loadNames, enabled = s.connected) { Text("Carregar da Ampero") }
        }
        return
    }
    val listState = rememberLazyListState()
    LaunchedEffect(s.currentIndex) { s.currentIndex?.let { listState.animateScrollToItem(maxOf(0, it - 3)) } }
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        item {
            TextButton(onClick = vm::loadNames, enabled = s.connected) { Text("Atualizar lista") }
        }
        itemsIndexed(s.names) { i, name ->
            val selected = i == s.currentIndex
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable(enabled = s.connected) { vm.selectPatch(i) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("%03d".format(i + 1), fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(name.ifEmpty { "—" }, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (name == "Empty") Color.Gray else Color.Unspecified)
            }
        }
    }
}

@Composable
private fun Controls(s: UiState, vm: AmperoViewModel) {
    var showAdd by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
        item {
            Text(
                "Gire um knob na Ampero e ele aparece aqui. Os blocos são contados como na tela (bloco 1 = primeiro).",
                style = MaterialTheme.typography.bodySmall, color = Color.Gray,
            )
            TextButton(onClick = { showAdd = true }) { Text("+ Adicionar controle manual") }
        }
        items(s.params, key = { "${it.slot}:${it.param}" }) { p -> ParamSlider(p, s.connected, vm) }
    }
    if (showAdd) AddParamDialog(onDismiss = { showAdd = false }) { slot, param, min, max ->
        vm.addParam(slot, param, min, max); showAdd = false
    }
}

@Composable
private fun ParamSlider(p: ParamControl, enabled: Boolean, vm: AmperoViewModel) {
    var local by remember(p.slot, p.param) { mutableFloatStateOf(p.value) }
    var dragging by remember { mutableStateOf(false) }
    if (!dragging) local = p.value
    val isSwitch = p.min == 0f && p.max == 1f
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Bloco ${p.slot + 1} · parâmetro ${p.param}", modifier = Modifier.weight(1f))
                Text("%.1f".format(local), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                TextButton(onClick = { vm.removeParam(p.slot, p.param) }) { Text("✕") }
            }
            if (isSwitch) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { vm.setParam(p.slot, p.param, 0f) }, enabled = enabled) { Text("Desligar (0)") }
                    Button(onClick = { vm.setParam(p.slot, p.param, 1f) }, enabled = enabled) { Text("Ligar (1)") }
                }
            } else {
                Slider(
                    value = local.coerceIn(p.min, p.max), valueRange = p.min..p.max, enabled = enabled,
                    onValueChange = {
                        dragging = true
                        val step = if (p.max - p.min > 10f) 1f else 0.1f
                        val v = Math.round(it / step) * step
                        if (v != local) {
                            local = v; vm.setParam(p.slot, p.param, v)
                        }
                    },
                    onValueChangeFinished = { dragging = false },
                )
            }
        }
    }
}

@Composable
private fun AddParamDialog(onDismiss: () -> Unit, onAdd: (Int, Int, Float, Float) -> Unit) {
    var block by remember { mutableStateOf("2") }
    var param by remember { mutableStateOf("0") }
    var min by remember { mutableStateOf("0") }
    var max by remember { mutableStateOf("100") }
    val num = KeyboardOptions(keyboardType = KeyboardType.Number)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo controle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(block, { block = it }, label = { Text("Bloco (como na tela)") }, keyboardOptions = num)
                OutlinedTextField(param, { param = it }, label = { Text("Parâmetro (0 = primeiro)") }, keyboardOptions = num)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(min, { min = it }, label = { Text("Mín") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(max, { max = it }, label = { Text("Máx") }, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val b = block.toIntOrNull(); val p = param.toIntOrNull()
                val mn = min.replace(',', '.').toFloatOrNull(); val mx = max.replace(',', '.').toFloatOrNull()
                if (b != null && b >= 1 && p != null && mn != null && mx != null && mx > mn) onAdd(b - 1, p, mn, mx)
            }) { Text("Adicionar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun LogView(s: UiState, vm: AmperoViewModel) {
    Column(Modifier.fillMaxSize()) {
        TextButton(onClick = vm::clearLog) { Text("Limpar log") }
        LazyColumn(Modifier.fillMaxSize()) {
            items(s.log) { line ->
                Text(line, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}
