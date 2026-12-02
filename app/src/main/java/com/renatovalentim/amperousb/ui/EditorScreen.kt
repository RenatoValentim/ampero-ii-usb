package com.renatovalentim.amperousb.ui

import com.renatovalentim.amperousb.domain.*
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Lucide
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.renatovalentim.amperousb.data.Widget
import com.renatovalentim.amperousb.protocol.PATCH_STYLES
import com.renatovalentim.amperousb.protocol.PresetDump
import com.renatovalentim.amperousb.protocol.Routing
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun EditorScreen(s: UiState, vm: EditorHost, openPatches: () -> Unit, openFxSelect: (Int) -> Unit, openSettings: (Int) -> Unit = {},
                 tab: Int = 0, onTab: (Int) -> Unit = {}) {
    var showSave by remember { mutableStateOf(false) }
    val pager = rememberTabPager(2, tab, onTab)
    Column(Modifier.fillMaxSize()) {
        if (!s.connected) NotConnectedBanner(vm)
        PatchBox(s, vm, openPatches) { showSave = true }
        Divider()
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            EditorTabs(listOf("Edit", "Settings"), { pager.position() }, onTab)
            Spacer(Modifier.weight(1f))
            Row(Modifier.clickable(enabled = s.preset != null) { showSave = true }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                SaveIcon(TextMain, Modifier.size(22.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save", color = TextMain, fontSize = 16.sp)
            }
        }
        TabPages(pager, Modifier.weight(1f)) { page ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
                if (page == 0) EditTab(s, vm, openFxSelect) else PatchSettingsMenu(openSettings)
            }
        }
    }
    if (showSave && s.preset != null) SaveDialog(s, vm) { showSave = false }
}

@Composable
fun NotConnectedBanner(vm: EditorHost) {
    Row(
        Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF3A1E1E))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(tr("Ampero não conectada — ligue o cabo OTG"), color = Color(0xFFFFB4AB), fontSize = 13.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = vm::reconnect) { Text(tr("Procurar"), color = Gold) }
    }
}

// ----------------------------------------------------------------------------------- patch box

@Composable
private fun PatchBox(s: UiState, vm: EditorHost, openPatches: () -> Unit, onSaveAs: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val idx = s.currentIndex
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).height(40.dp).border(1.dp, Color(0xFF34343A), RoundedCornerShape(4.dp))
                .clickable(onClick = openPatches).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(idx?.let { patchLabel(it, s.perBank) } ?: "---", color = TextMain, fontWeight = FontWeight.Medium, fontSize = 16.sp)
            Box(Modifier.padding(horizontal = 7.dp).width(1.dp).height(20.dp).background(Color(0xFF4A4A50)))
            Text(s.currentName ?: "—", color = TextMain, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (s.edited) Text("*", color = Gold, fontSize = 18.sp)
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(38.dp).clickable(enabled = s.connected, onClick = vm::previous), contentAlignment = Alignment.Center) {
            ChevronIcon(true, Gold, Modifier.size(20.dp))
        }
        Box(Modifier.width(1.dp).height(20.dp).background(Color(0xFF4A4A50)))
        Box(Modifier.size(38.dp).clickable(enabled = s.connected, onClick = vm::next), contentAlignment = Alignment.Center) {
            ChevronIcon(false, Gold, Modifier.size(20.dp))
        }
        Box {
            Box(Modifier.size(38.dp).clickable { menu = true }, contentAlignment = Alignment.Center) {
                Text("•••", color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.background(Panel)) {
                val enabled = idx != null && s.connected
                MenuItem(tr("Renomear"), enabled) { menu = false; dialog = "rename" }
                MenuItem(tr("Salvar como…"), enabled) { menu = false; onSaveAs() }
                MenuItem(tr("Copiar para…"), enabled) { menu = false; dialog = "copy" }
                MenuItem(tr("Estilo"), enabled) { menu = false; dialog = "style" }
                MenuItem(tr("Apagar patch"), enabled) { menu = false; dialog = "delete" }
                MenuItem(tr("Recarregar"), enabled) { menu = false; idx?.let(vm::selectPatch) }
            }
        }
    }
    if (idx != null) when (dialog) {
        "rename" -> TextInputDialog(trf("Renomear %s", patchLabel(idx, s.perBank)), s.currentName ?: "", 16, onDismiss = { dialog = null }) {
            dialog = null; vm.renamePatch(idx, it)
        }
        "copy" -> PatchPickerDialog(tr("Copiar para"), s, idx, onDismiss = { dialog = null }) { dst ->
            dialog = null; vm.copyPatch(dst, idx)
        }
        "style" -> ChoiceDialog(tr("Estilo"), PATCH_STYLES, PATCH_STYLES.indexOf(s.styles.getOrNull(idx)), onDismiss = { dialog = null }) {
            dialog = null; vm.setStyle(idx, PATCH_STYLES[it])
        }
        "delete" -> ConfirmDialog(tr("Apagar patch"), trf("Apagar %s \"%s\"? Ele ficará vazio (Empty).", patchLabel(idx, s.perBank), s.currentName),
            tr("Apagar"), onDismiss = { dialog = null }) { dialog = null; vm.deletePatch(idx) }
    }
}

@Composable
fun MenuItem(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text, color = if (enabled) TextMain else Dim) }, enabled = enabled, onClick = onClick)
}

/** Chooses a patch number (shows label and name). */
@Composable
fun PatchPickerDialog(title: String, s: UiState, initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val labels = (0 until 300).map { "${patchLabel(it, s.perBank)}   ${s.names.getOrElse(it) { "" }}" }
    ChoiceDialog(title, labels, initial, onDismiss, onPick)
}

@Composable
private fun SaveDialog(s: UiState, vm: EditorHost, onDismiss: () -> Unit) {
    var target by remember { mutableIntStateOf(s.currentIndex ?: 0) }
    var name by remember { mutableStateOf(s.currentName ?: "") }
    var pick by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text("Save As", color = TextMain) },
        text = {
            Column {
                Row(Modifier.fillMaxWidth().clickable { pick = true }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Patch Num", color = Dim, modifier = Modifier.width(96.dp))
                    Text("${patchLabel(target, s.perBank)}  ${s.names.getOrElse(target) { "" }}", color = TextMain, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    ChevronIcon(false, Dim, Modifier.size(14.dp))
                }
                Divider()
                Row(Modifier.fillMaxWidth().clickable { editName = true }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Patch Name", color = Dim, modifier = Modifier.width(96.dp))
                    Text(name, color = TextMain, modifier = Modifier.weight(1f))
                }
                if (target != s.currentIndex && s.names.getOrNull(target)?.let { it != "Empty" } == true)
                    Text(tr("Isto substitui o patch que está nesse número."), color = Color(0xFFE0A050), fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = { onDismiss(); vm.savePatch(target, name) }) { Text("OK", color = Gold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Dim) } },
    )
    if (pick) PatchPickerDialog("Patch Num", s, target, onDismiss = { pick = false }) { target = it; pick = false }
    if (editName) TextInputDialog("Patch Name", name, 16, onDismiss = { editName = false }) { name = it; editName = false }
}

/**
 * "Edit / Settings": the short gold underline slides from one label to the other with the swipe. Labels and
 * underline are placed in one layout pass, so the underline is right from the first frame.
 */
@Composable
internal fun EditorTabs(labels: List<String>, position: () -> Float, onSelect: (Int) -> Unit) {
    val near = kotlin.math.round(position()).toInt()
    androidx.compose.ui.layout.Layout(content = {
        labels.forEachIndexed { i, l ->
            Text(l, color = if (i == near) TextMain else Dim, fontSize = 17.sp, fontWeight = if (i == near) UiSpec.TAB_SELECTED_WEIGHT else FontWeight.Normal,
                modifier = Modifier.clickable { onSelect(i) }.padding(bottom = 8.dp))
        }
        Box(Modifier.clip(RoundedCornerShape(2.dp)).background(Gold))
    }) { measurables, constraints ->
        val gap = 30.dp.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val texts = measurables.dropLast(1).map { it.measure(loose) }
        val stretch = stretchFactor(position(), 1.2f)
        val lineW = (34.dp.toPx() * stretch).roundToInt()
        val line = measurables.last().measure(androidx.compose.ui.unit.Constraints.fixed(lineW, 3.dp.roundToPx()))
        val xs = texts.runningFold(0) { x, p -> x + p.width + gap }.dropLast(1)
        val w = (xs.lastOrNull() ?: 0) + (texts.lastOrNull()?.width ?: 0)
        val h = (texts.maxOfOrNull { it.height } ?: 0) + line.height
        layout(w, h) {
            texts.forEachIndexed { i, p -> p.placeRelative(xs[i], 0) }
            val centers = texts.mapIndexed { i, p -> xs[i] + p.width / 2f }
            line.placeRelative((lerpTab(centers, position()) - line.width / 2f).roundToInt(), h - line.height)
        }
    }
}

@Composable
internal fun TopTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = if (selected) TextMain else Dim, fontSize = 17.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        Spacer(Modifier.height(5.dp))
        Box(Modifier.width(34.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (selected) Gold else Color.Transparent))
    }
}

// ------------------------------------------------------------------------------------ edit tab

@Composable
internal fun EditTab(s: UiState, vm: EditorHost, openFxSelect: (Int) -> Unit) {
    var nodeSel by remember { mutableStateOf<String?>(null) }
    ToolRow(s, vm)
    Spacer(Modifier.height(14.dp))
    val slots = s.slots(vm.catalog)
    val p = s.preset
    if (slots.isEmpty() || p == null) {
        Text(if (s.connected) tr("Carregando patch…") else tr("Conecte a Ampero para ver a cadeia de efeitos."), color = Dim,
            modifier = Modifier.padding(24.dp))
        return
    }
    ChainPanel(s, slots, p.routing, vm, selectedPos = if (nodeSel == null) s.selectedPos else null, selectedNode = nodeSel,
        onSelect = { nodeSel = null; vm.selectPos(it) }, onNode = { nodeSel = it; vm.selectPos(null) })
    Spacer(Modifier.height(20.dp))
    val node = nodeSel
    if (node != null) {
        RoutingNodePanel(node, s, vm)
        return
    }
    val sel = s.selectedPos?.let { slots.getOrNull(it) } ?: return
    if (!sel.empty) BlockControls(s, sel, vm, openFxSelect)
    else EmptySlotBar(sel.pos, s.scene == 0, openFxSelect)
}

@Composable
private fun ToolRow(s: UiState, vm: EditorHost) {
    var sceneMenu by remember { mutableStateOf(false) }
    var renameScene by remember { mutableStateOf(false) }
    var tempoDialog by remember { mutableStateOf(false) }
    var routing by remember { mutableStateOf(false) }
    val p = s.preset
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Row(
                Modifier.height(40.dp).cutPanel().clickable { sceneMenu = true }.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    SceneIcon(TextMain, Modifier.size(26.dp))
                    // the clapper body spans 40%..88% of the icon height, so its centre sits 14% below the icon centre
                    Text("S${s.scene + 1}", color = TextMain, fontSize = 9.sp, fontWeight = FontWeight.Medium, modifier = Modifier.offset(y = 3.6.dp))
                }
                Spacer(Modifier.width(8.dp))
                LineIcon(com.composables.icons.lucide.Lucide.ChevronDown, TextMain, Modifier.size(16.dp).offset(y = 1.dp))
            }
            DropdownMenu(expanded = sceneMenu, onDismissRequest = { sceneMenu = false }, modifier = Modifier.background(Panel)) {
                (p?.sceneNames() ?: List(PresetDump.SCENES) { "Scene ${it + 1}" }).forEachIndexed { i, n ->
                    DropdownMenuItem(text = { Text("S${i + 1}   $n", color = if (i == s.scene) Gold else TextMain) },
                        onClick = { sceneMenu = false; vm.selectScene(i) })
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(40.dp).clickable(enabled = p != null) { renameScene = true }, contentAlignment = Alignment.Center) {
            ListEditIcon(TextMain, Modifier.size(24.dp))
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.height(40.dp).cutPanel().clickable(enabled = p != null) { tempoDialog = true }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MetronomeIcon(TextMain, Modifier.size(22.dp))
            Spacer(Modifier.width(6.dp))
            Text(vm.shownBpm(s)?.toString() ?: "--", color = if (s.global.globalTempo) Gold else TextMain, fontSize = 16.sp)
            Box(Modifier.padding(horizontal = 9.dp).width(1.dp).height(18.dp).background(Color(0xFF4A4A50)))
            SpeakerIcon(TextMain, Modifier.size(22.dp))
            Spacer(Modifier.width(6.dp))
            Text(p?.volume(s.scene)?.toString() ?: "--", color = TextMain, fontSize = 16.sp)
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF232327)).clickable(enabled = p != null) {
            routing = true; vm.requestTemplates()
        }, contentAlignment = Alignment.Center) {
            RoutingIcon(TextMain, Modifier.size(26.dp))
        }
    }
    if (renameScene && p != null) TextInputDialog(trf("Scene %d — nome", s.scene + 1), p.sceneName(s.scene), 7,
        onDismiss = { renameScene = false }) { renameScene = false; vm.renameScene(s.scene, it) }
    if (tempoDialog && p != null) TempoVolumeDialog(s, vm) { tempoDialog = false }
    if (routing) TemplateDialog(s, vm) { routing = false }
}

@Composable
private fun TempoVolumeDialog(s: UiState, vm: EditorHost, onDismiss: () -> Unit) {
    val p = s.preset ?: return
    var typing by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text("Patch — Scene ${s.scene + 1}", color = TextMain) },
        text = {
            Column {
                val bpm = vm.shownBpm(s) ?: 120
                Row(Modifier.fillMaxWidth().clickable { typing = "bpm" }) {
                    Text(if (s.global.globalTempo) "BPM (global)" else "BPM", color = TextMain, modifier = Modifier.weight(1f))
                    Text("$bpm", color = Gold)
                }
                Spacer(Modifier.height(8.dp))
                GoldBar(bpm.toFloat(), 40f, 300f) { vm.setPatchBpm(it.roundToInt()) }
                Spacer(Modifier.height(22.dp))
                val vol = p.volume(s.scene)
                Row(Modifier.fillMaxWidth().clickable { typing = "vol" }) {
                    Text("Volume", color = TextMain, modifier = Modifier.weight(1f))
                    Text("$vol", color = Gold)
                }
                Spacer(Modifier.height(8.dp))
                GoldBar(vol.toFloat(), 0f, 100f) { vm.setPatchVolume(it.roundToInt()) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK", color = Gold) } },
    )
    when (typing) {
        "bpm" -> NumberInputDialog("BPM", (vm.shownBpm(s) ?: 120).toFloat(), 40f, 300f, 1f, { typing = null }) {
            typing = null; vm.setPatchBpm(it.roundToInt())
        }
        "vol" -> NumberInputDialog("Volume", p.volume(s.scene).toFloat(), 0f, 100f, 1f, { typing = null }) {
            typing = null; vm.setPatchVolume(it.roundToInt())
        }
    }
}

@Composable
private fun TemplateDialog(s: UiState, vm: EditorHost, onDismiss: () -> Unit) {
    var saveSlot by remember { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text("Routing", color = TextMain) },
        text = {
            Column {
                Text("Factory Template", color = Dim, fontSize = 13.sp)
                Routing.TEMPLATES.forEachIndexed { i, n ->
                    Row(Modifier.fillMaxWidth().clickable { onDismiss(); vm.applyTemplate(i) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        TemplateGlyph(i, Modifier.size(width = 34.dp, height = 18.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(n, color = TextMain, fontSize = 16.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("User Template", color = Dim, fontSize = 13.sp)
                (0 until 5).forEach { i ->
                    val n = s.userTemplates.getOrNull(i) ?: "Empty"
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}. $n", color = if (n == "Empty") Dim else TextMain, fontSize = 15.sp,
                            modifier = Modifier.weight(1f).clickable(enabled = n != "Empty") { onDismiss(); vm.applyTemplate(5 + i) }.padding(vertical = 6.dp))
                        Text(tr("Salvar aqui"), color = Gold, fontSize = 13.sp, modifier = Modifier.clickable { saveSlot = i }.padding(6.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Fechar"), color = Gold) } },
    )
    saveSlot?.let { slot ->
        TextInputDialog(trf("Salvar routing atual como modelo %d", slot + 1), s.userTemplates.getOrNull(slot)?.takeIf { it != "Empty" } ?: "", 11,
            onDismiss = { saveSlot = null }) { saveSlot = null; vm.saveUserTemplate(slot, it) }
    }
}

/** Small drawing of each routing template. */
@Composable
private fun TemplateGlyph(kind: Int, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height; val st = 1.6.dp.toPx(); val c = Gold
        val t = h * 0.2f; val b = h * 0.8f; val m = h / 2
        when (kind) {
            0 -> { drawLine(c, Offset(0f, t), Offset(w, t), st); drawLine(c, Offset(0f, b), Offset(w, b), st) }
            1 -> { drawLine(c, Offset(0f, m), Offset(w * 0.2f, m), st); drawLine(c, Offset(w * 0.2f, t), Offset(w * 0.8f, t), st)
                drawLine(c, Offset(w * 0.2f, b), Offset(w * 0.8f, b), st); drawLine(c, Offset(w * 0.2f, t), Offset(w * 0.2f, b), st)
                drawLine(c, Offset(w * 0.8f, t), Offset(w * 0.8f, b), st); drawLine(c, Offset(w * 0.8f, m), Offset(w, m), st) }
            2 -> { drawLine(c, Offset(0f, t), Offset(w * 0.6f, t), st); drawLine(c, Offset(0f, b), Offset(w * 0.6f, b), st)
                drawLine(c, Offset(w * 0.6f, t), Offset(w * 0.6f, b), st); drawLine(c, Offset(w * 0.6f, m), Offset(w, m), st) }
            3 -> { drawLine(c, Offset(0f, m), Offset(w * 0.4f, m), st); drawLine(c, Offset(w * 0.4f, t), Offset(w * 0.4f, b), st)
                drawLine(c, Offset(w * 0.4f, t), Offset(w, t), st); drawLine(c, Offset(w * 0.4f, b), Offset(w, b), st) }
            else -> { drawLine(c, Offset(0f, t), Offset(w * 0.9f, t), st); drawLine(c, Offset(w * 0.9f, t), Offset(w * 0.9f, m), st)
                drawLine(c, Offset(w * 0.1f, m), Offset(w * 0.9f, m), st); drawLine(c, Offset(w * 0.1f, m), Offset(w * 0.1f, b), st)
                drawLine(c, Offset(w * 0.1f, b), Offset(w, b), st) }
        }
    }
}

// ------------------------------------------------------------------------------------- chain

private val BLOCK_W: Dp = 28.dp // taller than wide, compact like the official app
private val BLOCK_H: Dp = 32.dp
private val ROW1: Dp = 42.dp
private val ROW2: Dp = 103.dp
private val NODE: Dp = 24.dp

@Composable
private fun ChainPanel(
    s: UiState, slots: List<SlotView>, r: Routing, vm: EditorHost,
    selectedPos: Int?, selectedNode: String?, onSelect: (Int) -> Unit, onNode: (String) -> Unit,
) {
    val canEdit = s.scene == 0
    var dragFrom by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var menuPos by remember { mutableStateOf<Int?>(null) }
    var nodeKind by remember { mutableStateOf<String?>(null) }
    var nodePx by remember { mutableStateOf(0f) }
    BoxWithConstraints(Modifier.fillMaxWidth().height(144.dp)) {
        val density = LocalDensity.current
        val w = maxWidth
        // input, six blocks and output evenly spread; the Split/Mix end column (when the route has one) takes
        // a narrower slot before the output (regression: blocks were squeezed to the left with a gap on the right)
        val endColumn = r.hasMix || (r.serial && !r.hasSplit) || (r.hasSplit && r.split >= 6)
        val cl = ChainLayout.of(w.value, endColumn)
        val step = cl.step.dp
        val left = cl.left.dp                // left edge of the first block cell
        val right = cl.right.dp              // centre of the Split/Mix end column
        val loopX = 28.dp                    // x of the wire that returns to the lower row
        fun xOf(col: Int): Dp = left + step * col + (step - BLOCK_W) / 2
        fun center(pos: Int): Offset = with(density) {
            Offset((xOf(pos % 6) + BLOCK_W / 2).toPx(), (if (pos < 6) ROW1 else ROW2).toPx())
        }
        fun posAt(o: Offset): Int = with(density) {
            val row = if (o.y < ((ROW1 + ROW2) / 2).toPx()) 0 else 1
            val col = ((o.x - left.toPx()) / step.toPx()).toInt().coerceIn(0, 5)
            row * 6 + col
        }
        fun nodeX(addr: Int): Dp = if (addr >= 6) right else left + step * addr // boundary before column `addr`; the last one has its own column
        fun snap(px: Float): Int = with(density) { Routing.snapBoundary(px, left.toPx(), step.toPx()) }
        // Split/Mix nodes follow the finger while dragged and snap to the nearest boundary; the pedal is updated on release.
        val splitAddr = if (nodeKind == "split") snap(nodePx) else r.split
        val mixAddr = if (nodeKind == "mix") snap(nodePx) else r.mix
        val splitNow by rememberUpdatedState(splitAddr)
        val mixNow by rememberUpdatedState(mixAddr)
        // A serial route (A -> B) with a Split is the same wire drawn twice: only draw the Split curve.
        val serialPath = r.serial && !r.hasSplit
        fun Modifier.nodeDrag(kind: String): Modifier = pointerInput(kind, canEdit) {
            if (!canEdit) return@pointerInput
            detectDragGestures(
                onDragStart = { nodeKind = kind; nodePx = nodeX(if (kind == "split") splitNow else mixNow).toPx() },
                onDragEnd = {
                    val a = snap(nodePx); val was = if (kind == "split") r.split else r.mix
                    nodeKind = null
                    if (a != was) { if (kind == "split") vm.setSplitNode(a) else vm.setMixNode(a) }
                },
                onDragCancel = { nodeKind = null },
            ) { change, d -> change.consume(); nodePx += d.x }
        }

        Canvas(Modifier.fillMaxSize()) {
            val px = { d: Dp -> with(density) { d.toPx() } }
            val frame = Path().apply {
                val t = px(4.dp); val b = size.height - px(4.dp); val cut = px(20.dp)
                moveTo(0f, t + cut); lineTo(cut, t); lineTo(size.width - cut, t); lineTo(size.width, t + cut)
                moveTo(0f, b - cut); lineTo(cut, b); lineTo(size.width - cut, b); lineTo(size.width, b - cut)
            }
            drawPath(frame, Color(0xFF2A2A2E), style = Stroke(px(1.dp)))
            val lw = px(1.2.dp)
            val y1 = px(ROW1); val y2 = px(ROW2)
            val bColor = if (r.bInactive) Color(0xFF3A372F) else ChainLine
            val endA = px(right) - px(6.dp)
            val aEnd = if (r.serial && r.hasSplit) px(nodeX(splitAddr)) else if (serialPath) endA else size.width - px(NODE) - px(8.dp)
            drawLine(ChainLine, Offset(px(NODE) + px(8.dp), y1), Offset(aEnd, y1), lw)
            if (serialPath) {
                val rr = px(12.dp); val mid = (y1 + y2) / 2; val x0 = px(loopX)
                drawCircle(ChainLine, px(6.dp), Offset(endA + px(6.dp), y1), style = Stroke(lw))
                drawPath(Path().apply {
                    moveTo(endA + px(6.dp), y1 + px(6.dp)); lineTo(endA + px(6.dp), mid - rr)
                    quadraticBezierTo(endA + px(6.dp), mid, endA + px(6.dp) - rr, mid); lineTo(x0 + rr, mid)
                    quadraticBezierTo(x0, mid, x0, mid + rr); lineTo(x0, y2 - rr); quadraticBezierTo(x0, y2, x0 + rr, y2)
                }, ChainLine, style = Stroke(lw, cap = StrokeCap.Round))
                drawLine(ChainLine, Offset(x0 + rr, y2), Offset(size.width - px(NODE) - px(8.dp), y2), lw)
            } else {
                val b0 = if (r.hasSplit) {
                    val sx0 = px(nodeX(splitAddr)); val x00 = px(loopX)
                    x00 + minOf(px(14.dp), (sx0 - x00) / 2, (y2 - y1) / 4).coerceAtLeast(1f)
                } else px(NODE) + px(8.dp)
                drawLine(bColor, Offset(b0, y2), Offset(lowerRowEnd(r.hasMix, px(right), size.width - px(NODE) - px(8.dp)), y2), lw,
                    pathEffect = if (r.bInactive) PathEffect.dashPathEffect(floatArrayOf(px(4.dp), px(4.dp))) else null)
            }
            val mid = (y1 + y2) / 2
            if (r.hasSplit) {
                // down from the split circle, a rounded turn, a horizontal run, another rounded turn and into the lower row
                val sx = px(nodeX(splitAddr)); val x0 = px(loopX)
                val rr = minOf(px(14.dp), (sx - x0) / 2, (y2 - y1) / 4).coerceAtLeast(1f)
                drawPath(Path().apply {
                    moveTo(sx, y1 + px(9.dp)); lineTo(sx, mid - rr); quadraticBezierTo(sx, mid, sx - rr, mid)
                    lineTo(x0 + rr, mid); quadraticBezierTo(x0, mid, x0, mid + rr); lineTo(x0, y2 - rr); quadraticBezierTo(x0, y2, x0 + rr, y2)
                }, ChainLine, style = Stroke(lw, cap = StrokeCap.Round))
            }
            if (r.hasMix) {
                val mx = px(nodeX(mixAddr)); val xr = px(right)
                val rr = minOf(px(14.dp), (xr - mx) / 2, (y2 - y1) / 4).coerceAtLeast(1f)
                drawPath(Path().apply {
                    moveTo(xr - rr, y2); quadraticBezierTo(xr, y2, xr, y2 - rr); lineTo(xr, mid + rr); quadraticBezierTo(xr, mid, xr - rr, mid)
                    lineTo(mx + rr, mid); quadraticBezierTo(mx, mid, mx, mid - rr); lineTo(mx, y1 + px(9.dp))
                }, ChainLine, style = Stroke(lw, cap = StrokeCap.Round))
            }
        }
        IoNode("inA", selectedNode, onNode, Modifier.offset(x = 8.dp, y = ROW1 - NODE / 2))
        if (!serialPath && !r.hasSplit) IoNode("inB", selectedNode, onNode, Modifier.offset(x = 8.dp, y = ROW2 - NODE / 2), dim = r.bInactive)
        if (!serialPath && !(r.serial && r.hasSplit)) IoNode("outA", selectedNode, onNode, Modifier.offset(x = w - NODE - 8.dp, y = ROW1 - NODE / 2))
        else if (serialPath) Box(Modifier.offset(x = right - 12.dp, y = ROW1 - 12.dp).size(24.dp).clickable { onNode("outA") }) {
            if (selectedNode == "outA") GoldBrackets(Modifier.matchParentSize(), len = 6f)
        }
        if (!r.hasMix) IoNode("outB", selectedNode, onNode, Modifier.offset(x = w - NODE - 8.dp, y = ROW2 - NODE / 2), dim = r.bInactive)
        if (r.hasSplit) SplitMixNode("split", "S", selectedNode, onNode, Modifier.offset(x = nodeX(splitAddr) - 12.dp, y = ROW1 - 12.dp).nodeDrag("split"))
        if (r.hasMix) SplitMixNode("mix", "M", selectedNode, onNode, Modifier.offset(x = nodeX(mixAddr) - 12.dp, y = ROW1 - 12.dp).nodeDrag("mix"))

        // The spot a block is lifted from keeps showing an empty slot while the block follows the finger.
        chainPlaceholder(dragFrom, slots.firstOrNull { it.pos == dragFrom }?.empty ?: true)?.let { p ->
            Box(Modifier.offset(x = xOf(p % 6), y = (if (p < 6) ROW1 else ROW2) - BLOCK_H / 2)) { EmptyBlock(selected = false) }
        }
        slots.forEach { slot ->
            val pos = slot.pos
            val dragging = dragFrom == pos
            Box(
                Modifier.offset {
                    val base = IntOffset(xOf(pos % 6).roundToPx(), ((if (pos < 6) ROW1 else ROW2) - BLOCK_H / 2).roundToPx())
                    if (dragging) IntOffset(base.x + dragOffset.x.roundToInt(), base.y + dragOffset.y.roundToInt()) else base
                }.zIndex(if (dragging) 2f else 0f)
                    .pointerInput(pos, canEdit, slot.empty) {
                        detectTapGestures(onTap = { onSelect(pos) }, onDoubleTap = { if (!slot.empty) vm.toggleSlot(slot.slot) })
                    }
                    .pointerInput(pos, canEdit, slot.empty) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragFrom = pos; dragOffset = Offset.Zero; onSelect(pos) },
                            onDragEnd = {
                                val moved = abs(dragOffset.x) + abs(dragOffset.y)
                                if (moved < 24.dp.toPx()) menuPos = pos
                                else if (canEdit && !slot.empty) vm.moveBlock(pos, posAt(center(pos) + dragOffset))
                                dragFrom = null; dragOffset = Offset.Zero
                            },
                            onDragCancel = { dragFrom = null; dragOffset = Offset.Zero },
                        ) { change, delta -> change.consume(); dragOffset += delta }
                    },
            ) {
                ChainBlock(slot, selected = pos == selectedPos)
                DropdownMenu(expanded = menuPos == pos, onDismissRequest = { menuPos = null }, modifier = Modifier.background(Panel)) {
                    if (!slot.empty) {
                        MenuItem(if (slot.on) tr("Desligar") else tr("Ligar"), true) { menuPos = null; vm.toggleSlot(slot.slot) }
                        MenuItem(tr("Copiar")) { menuPos = null; vm.copyBlock(pos) }
                    }
                    MenuItem(tr("Colar") + (s.clipboard?.let { " (${it.name})" } ?: ""), canEdit && s.clipboard != null) { menuPos = null; vm.pasteBlock(pos) }
                    if (!slot.empty) MenuItem(tr("Excluir"), canEdit) { menuPos = null; vm.clearPos(pos) }
                    if (!slot.empty) MenuItem(tr("Segure e arraste para mover"), false) {}
                }
            }
        }
    }
}

@Composable
private fun IoNode(kind: String, selected: String?, onNode: (String) -> Unit, modifier: Modifier, dim: Boolean = false) {
    Box(modifier.size(NODE).clickable { onNode(kind) }, contentAlignment = Alignment.Center) {
        HexArrowIcon(if (dim) Dim.copy(alpha = 0.5f) else TextMain, Modifier.size(NODE))
        if (selected == kind) GoldBrackets(Modifier.matchParentSize(), len = 6f)
    }
}

@Composable
private fun SplitMixNode(kind: String, letter: String, selected: String?, onNode: (String) -> Unit, modifier: Modifier) {
    // Empty ring like the official app; the touch area is larger than the drawing.
    Box(modifier.size(24.dp).clickable { onNode(kind) }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(Bg).border(1.5.dp, ChainLine, CircleShape))
        if (selected == kind) GoldBrackets(Modifier.matchParentSize(), len = 5f)
    }
}

@Composable
private fun ChainBlock(slot: SlotView, selected: Boolean) {
    if (slot.empty) { EmptyBlock(selected); return }
    val color = if (slot.on) moduleColor(slot.module) else Color(0xFF5E5E64)
    Box(Modifier.size(BLOCK_W, BLOCK_H)) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 1.2.dp.toPx()
            val insetX = 2.5.dp.toPx(); val inset = 4.dp.toPx()
            val r = 3.dp.toPx()
            val l = insetX; val t = inset; val rr = size.width - insetX; val b = size.height - inset
            val gap = size.width * 0.62f
            val path = Path().apply {
                moveTo(l + gap * 0.4f, t); lineTo(l + r, t); quadraticBezierTo(l, t, l, t + r)
                lineTo(l, b - r); quadraticBezierTo(l, b, l + r, b); lineTo(rr - r, b); quadraticBezierTo(rr, b, rr, b - r)
                lineTo(rr, t + r); quadraticBezierTo(rr, t, rr - r, t); lineTo(rr - gap * 0.4f, t)
            }
            drawRect(Color(0xFF0B0B0D), Offset(insetX, inset), Size(size.width - 2 * insetX, size.height - 2 * inset))
            drawPath(path, color, style = Stroke(sw, cap = StrokeCap.Round))
        }
        ModuleIcon(slot.module, color, Modifier.size(16.dp).align(Alignment.Center).offset(y = 1.dp))
        Text(short(slot.module), color = if (slot.on) TextMain else Dim, fontSize = 7.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.TopCenter).offset(y = (-6).dp), maxLines = 1)
        if (selected) GoldBrackets(Modifier.matchParentSize(), len = 7f)
    }
}

fun short(module: String): String = when (module.uppercase()) {
    "PRE AMP" -> "PRE"
    "FX LOOP" -> "LOOP"
    "FX SND" -> "SND"
    "FX RTN" -> "RTN"
    else -> module.uppercase()
}

// ------------------------------------------------------------------------------- block edit

@Composable
private fun BlockControls(s: UiState, slot: SlotView, vm: EditorHost, openFxSelect: (Int) -> Unit) {
    val color = moduleColor(slot.module)
    val p = s.preset ?: return
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(4.dp)).background(if (slot.on) Color(0xFF16323F) else PanelHi)
                .clickable { vm.toggleSlot(slot.slot) },
            contentAlignment = Alignment.Center,
        ) { PowerIcon(if (slot.on) Color(0xFF1FA8E0) else Dim, Modifier.size(26.dp)) }
        Spacer(Modifier.width(8.dp))
        Row(
            Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(4.dp)).background(Panel)
                .clickable { if (s.scene == 0) openFxSelect(slot.pos) else vm.toast(tr("Troque de efeito na Cena 1")) }
                .padding(start = 6.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModelPicture(slot.code, slot.module, Modifier.padding(end = 10.dp).size(UiSpec.THUMB_IN_BLOCK))
            Text(vm.nameOf(s, slot.code), color = TextMain, fontSize = 17.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            DoubleChevronIcon(Gold, Modifier.size(22.dp))
        }
    }
    Spacer(Modifier.height(20.dp))
    val widgets = slot.alg?.widgets.orEmpty()
    if (widgets.isEmpty()) Text(tr("Sem parâmetros conhecidos para este efeito."), color = Dim, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
    widgets.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp)) {
            row.forEach { w ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                    val v = p.param(s.scene, slot.slot, w.id)
                    val key = "${s.currentIndex}:${slot.slot}:${slot.code}:${w.id}"
                    when {
                        w.isSwitch -> ToggleControl(w, v, color, true) { vm.setParam(slot.slot, w.id, it) }
                        w.isSelector -> SelectorControl(w, v, color, true) { vm.setParam(slot.slot, w.id, it) }
                        else -> Knob(w, v, color, true, key) { vm.setParam(slot.slot, w.id, it) }
                    }
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun EmptySlotBar(pos: Int, canEdit: Boolean, openFxSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(42.dp).clip(RoundedCornerShape(4.dp)).background(Panel)
            .clickable(enabled = canEdit) { openFxSelect(pos) }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlusIcon(Dim, Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(if (canEdit) trf("%s vazio — escolher efeito", positionLabel(pos)) else tr("Adicione efeitos na Cena 1"), color = Dim, fontSize = 16.sp,
            modifier = Modifier.weight(1f))
        DoubleChevronIcon(Gold, Modifier.size(22.dp))
    }
}

fun fmtValue(w: Widget, v: Float): String = w.text(v)

/** Rotary knob: drag up/down to turn, tap to type a value. */
@Composable
fun Knob(w: Widget, value: Float, color: Color, enabled: Boolean, key: String, onChange: (Float) -> Unit) {
    var typing by remember { mutableStateOf(false) }
    RangeKnob(w.name, value, w.min, w.max, w.step, { fmtValue(w, it) }, color, enabled, key, onTap = { typing = true }, onChange = onChange)
    if (typing) NumberInputDialog(w.name, value, w.min, w.max, w.step, { typing = false }) { typing = false; onChange(it) }
}

/** Rotary knob on any range: drag up/down to turn; tapping the knob or its value calls [onTap]. */
@Composable
fun RangeKnob(name: String, value: Float, min: Float, max: Float, step: Float, text: (Float) -> String, color: Color, enabled: Boolean,
              key: String, nameColor: Color = color, onTap: () -> Unit, onChange: (Float) -> Unit) {
    var dragging by remember(key) { mutableStateOf(false) }
    var local by remember(key) { mutableFloatStateOf(value) }
    if (!dragging) local = value
    val range = (max - min).takeIf { it > 0f } ?: 1f
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(name, color = nameColor, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier.size(68.dp)
                .pointerInput(key, enabled) { if (enabled) detectTapGestures(onTap = { onTap() }) }
                .pointerInput(key, enabled) {
                    if (!enabled) return@pointerInput
                    var acc = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dragging = true; acc = local },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { _, dy ->
                        acc = (acc - dy * range / (220.dp.toPx())).coerceIn(min, max)
                        val snapped = if (step > 0f) (Math.round((acc - min) / step) * step + min).coerceIn(min, max) else acc
                        if (snapped != local) { local = snapped; onChange(snapped) }
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val ring = 5.dp.toPx()
                val r = size.minDimension / 2 - ring / 2
                val tl = Offset(center.x - r, center.y - r)
                val sz = Size(2 * r, 2 * r)
                val frac = ((local - min) / range).coerceIn(0f, 1f)
                drawCircle(Color(0xFF17171A), r + ring / 2)
                drawArc(color, 125f, 290f * frac, false, tl, sz, style = Stroke(ring, cap = StrokeCap.Round))
                val inner = r - ring
                drawCircle(Brush.radialGradient(listOf(Color(0xFF45454C), Color(0xFF222226)), center = Offset(center.x - inner * 0.3f, center.y - inner * 0.35f), radius = inner * 1.3f), inner)
                val ang = Math.toRadians(125.0 + 290.0 * frac)
                val a = inner * 0.25f; val b = inner * 0.62f
                drawLine(color, Offset(center.x + (a * cos(ang)).toFloat(), center.y + (a * sin(ang)).toFloat()),
                    Offset(center.x + (b * cos(ang)).toFloat(), center.y + (b * sin(ang)).toFloat()), 2.5.dp.toPx(), StrokeCap.Round)
                if (frac == 0f) {
                    val d = Math.toRadians(125.0)
                    drawCircle(color, 2.5.dp.toPx(), Offset(center.x + (r * cos(d)).toFloat(), center.y + (r * sin(d)).toFloat()))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(text(local), color = nameColor, fontSize = 15.sp, modifier = Modifier.clickable(enabled = enabled) { onTap() })
    }
}

@Composable
private fun ToggleControl(w: Widget, value: Float, color: Color, enabled: Boolean, onChange: (Float) -> Unit) {
    val on = value > (w.min + w.max) / 2
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(w.name, color = color, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.width(58.dp).height(30.dp).clip(RoundedCornerShape(15.dp)).background(if (on) color else Color(0xFF48484E))
                .clickable(enabled = enabled) { onChange(if (on) w.min else w.max) },
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
        ) { Box(Modifier.padding(3.dp).size(24.dp).clip(CircleShape).background(Color.White)) }
        Spacer(Modifier.height(24.dp))
        Text(if (on) "On" else "Off", color = color, fontSize = 15.sp)
    }
}

@Composable
private fun SelectorControl(w: Widget, value: Float, color: Color, enabled: Boolean, onChange: (Float) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val options = w.options
    val idx = ((value - w.min) / w.step).roundToInt()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(w.name, color = color, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(24.dp))
        Row(
            Modifier.height(32.dp).clip(RoundedCornerShape(4.dp)).background(Panel).clickable(enabled = enabled) { open = true }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(options.getOrElse(idx) { fmtValue(w, value) }, color = TextMain, fontSize = 14.sp, maxLines = 1)
            Spacer(Modifier.width(6.dp))
            ChevronIcon(false, Dim, Modifier.size(10.dp))
        }
        Spacer(Modifier.height(22.dp))
    }
    if (open) ChoiceDialog(w.name, options.ifEmpty { (0..((w.max - w.min) / w.step).roundToInt()).map { fmtValue(w, w.min + it * w.step) } },
        idx, onDismiss = { open = false }) { open = false; onChange(w.min + it * w.step) }
}

// ----------------------------------------------------------------------------- routing nodes

@Composable
private fun RoutingNodePanel(kind: String, s: UiState, vm: EditorHost) {
    val p = s.preset ?: return
    val r = p.routing
    val edit = s.scene == 0
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        when (kind) {
            "inA", "inB" -> {
                val chain = if (kind == "inA") 0 else 1
                SectionLabel(if (chain == 0) "Input A" else "Input B")
                val list = if (chain == 0) Routing.INPUT_A else Routing.INPUT_B
                PickerRow("Source", list, r.input(chain), edit) { vm.setRouteInput(chain, it) }
                if (r.input(chain) < 5) {
                    PickerRow("Input Channel", Routing.INPUT_CHANNEL, r.inputParam(chain, 0).roundToInt(), edit) {
                        vm.setRouteInputParam(chain, 0, it.toFloat())
                    }
                    val lv = r.inputParam(chain, 1)
                    LabeledBar("Level", dbText(lv), lv, -61f, 20f, edit) { vm.setRouteInputParam(chain, 1, it.roundToInt().toFloat()) }
                }
                if (chain == 1 && !r.hasSplit && edit) TextButton(onClick = { vm.setSplitNode(3) }) { Text(tr("Adicionar Split (A → B)"), color = Gold) }
            }
            "outA", "outB" -> {
                val chain = if (kind == "outA") 0 else 1
                SectionLabel(if (chain == 0) "Output A" else "Output B")
                val list = if (chain == 0) Routing.OUTPUT_A else Routing.OUTPUT_B
                val cur = list.indexOfFirst { it.first == r.output(chain) }
                PickerRow("Output To", list.map { it.second }, cur, edit) { vm.setRouteOutput(chain, list[it].first) }
                if (!(chain == 0 && r.serial) && r.output(chain) != 3) {
                    val lv = r.outputParam(chain, 0)
                    LabeledBar("Output Level", dbText(lv), lv, -61f, 20f, edit) { vm.setRouteOutputParam(chain, 0, it.roundToInt().toFloat()) }
                    Spacer(Modifier.height(18.dp))
                    val pan = r.outputParam(chain, 1)
                    LabeledBar("Pan", panText(pan), pan, -50f, 50f, edit) { vm.setRouteOutputParam(chain, 1, it.roundToInt().toFloat()) }
                }
                if (chain == 1 && !r.hasMix && edit) TextButton(onClick = { vm.setMixNode(5) }) { Text(tr("Adicionar Mix (B → A)"), color = Gold) }
            }
            "split" -> {
                SectionLabel("Split")
                PickerRow("Mode", listOf("I", "II"), r.splitMode, edit) { vm.setSplitMode(it) }
                val labels = if (r.splitMode == 0) listOf("Level to A" to (0f to 100f), "Level to B" to (0f to 100f))
                else listOf("Level to A" to (0f to 100f), "Balance A" to (-50f to 50f), "Level to B" to (0f to 100f), "Balance B" to (-50f to 50f))
                labels.forEachIndexed { i, (n, rng) ->
                    val v = r.splitParam(i)
                    LabeledBar(n, if (rng.first < 0) panText(v) else v.roundToInt().toString(), v, rng.first, rng.second, edit) {
                        vm.setSplitParam(i, it.roundToInt().toFloat())
                    }
                    Spacer(Modifier.height(16.dp))
                }
                NodeMoveRow(tr("Posição do Split"), r.split, edit) { vm.setSplitNode(it) }
                TextButton(enabled = edit, onClick = { vm.setSplitNode(-1) }) { Text(tr("Remover Split"), color = Gold) }
            }
            "mix" -> {
                SectionLabel("Mix")
                listOf("A Level" to (0f to 100f), "A Pan" to (-50f to 50f), "B Level" to (0f to 100f), "B Pan" to (-50f to 50f))
                    .forEachIndexed { i, (n, rng) ->
                        val v = r.mixParam(i)
                        LabeledBar(n, if (rng.first < 0) panText(v) else v.roundToInt().toString(), v, rng.first, rng.second, edit) {
                            vm.setMixParam(i, it.roundToInt().toFloat())
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                ToggleRow("B Polarity", tr("Inverte a fase da cadeia B"), r.mixParam(4) == 1f, edit) { vm.setMixParam(4, if (it) 1f else 0f) }
                val m = r.mixParam(5)
                LabeledBar("Master", m.roundToInt().toString(), m, 0f, 100f, edit) { vm.setMixParam(5, it.roundToInt().toFloat()) }
                ToggleRow("Master Sum", null, r.mixParam(6) == 1f, edit) { vm.setMixParam(6, if (it) 1f else 0f) }
                NodeMoveRow(tr("Posição do Mix"), r.mix, edit) { vm.setMixNode(it) }
                TextButton(enabled = edit, onClick = { vm.setMixNode(-1) }) { Text(tr("Remover Mix"), color = Gold) }
            }
        }
        if (!edit) Text(tr("Routing só pode ser editado na Cena 1."), color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun NodeMoveRow(label: String, addr: Int, enabled: Boolean, onMove: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TextMain, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Box(Modifier.size(36.dp).clickable(enabled = enabled && addr > 0) { onMove(addr - 1) }, contentAlignment = Alignment.Center) {
            ChevronIcon(true, if (addr > 0) Gold else Dim, Modifier.size(18.dp))
        }
        Text(if (addr == 0) tr("antes de A1") else trf("após A%d", addr), color = Gold, fontSize = 15.sp)
        Box(Modifier.size(36.dp).clickable(enabled = enabled && addr < 6) { onMove(addr + 1) }, contentAlignment = Alignment.Center) {
            ChevronIcon(false, if (addr < 6) Gold else Dim, Modifier.size(18.dp))
        }
    }
}

fun dbText(v: Float): String = if (v <= -61f) "Mute" else "${v.roundToInt()}dB"
fun panText(v: Float): String = when { v < 0 -> "L${(-v).roundToInt()}"; v > 0 -> "R${v.roundToInt()}"; else -> "Center" }

@Composable
private fun EmptyBlock(selected: Boolean) {
    // Renato prefers seeing every free position: a dark square with a thin outline; selected adds brackets and a "+"
    Box(Modifier.size(BLOCK_W, BLOCK_H), contentAlignment = Alignment.Center) {
        Box(Modifier.size(UiSpec.EMPTY_SLOT_SIZE).clip(RoundedCornerShape(4.dp)).background(Color(UiSpec.EMPTY_SLOT_FILL))
            .border(1.dp, Color(UiSpec.EMPTY_SLOT_BORDER), RoundedCornerShape(4.dp)))
        if (selected) { GoldBrackets(Modifier.matchParentSize(), len = 6f); PlusIcon(Gold, Modifier.size(12.dp)) }
    }
}

/**
 * Horizontal layout of the chain (in dp): input node centre at 20, output node centre at width - 20, the six
 * block centres evenly between them; with an end column (Split/Mix/serial turn) it sits between the last block
 * and the output on a 0.7-step slot.
 */
internal data class ChainLayout(val step: Float, val left: Float, val right: Float) {
    fun blockCentre(col: Int): Float = left + step * col + step / 2
    companion object {
        const val END_SLOT: Float = 0.7f
        fun of(width: Float, endColumn: Boolean): ChainLayout {
            val span = width - 40f
            val step = if (endColumn) span / (6f + 2f * END_SLOT) else span / 7f
            val left = 20f + step / 2f
            val right = 20f + step * 6f + (if (endColumn) step * END_SLOT else step / 2f)
            return ChainLayout(step, left, right)
        }
    }
}

/**
 * Where the lower row's wire ends: at the Mix column when B is mixed back into A (regression: it ran on to
 * the old Out B spot, leaving a loose piece of line after the Mix), otherwise at Out B.
 */
internal fun lowerRowEnd(hasMix: Boolean, mixColumnX: Float, outBX: Float): Float = if (hasMix) mixColumnX else outBX

/** Position that must show an empty slot under a block being dragged; null when nothing (or an empty slot) is lifted. */
internal fun chainPlaceholder(dragFrom: Int?, liftedIsEmpty: Boolean): Int? = dragFrom?.takeIf { !liftedIsEmpty }

