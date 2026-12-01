package com.renatovalentim.amperousb.ui

import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Copy
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.renatovalentim.amperousb.data.Alg
import com.renatovalentim.amperousb.protocol.Modules
import com.renatovalentim.amperousb.protocol.PATCH_STYLES

// ------------------------------------------------------------------------- Module / FX select

/**
 * Like the official screen: choosing an effect applies it right away (so you can hear it);
 * Cancel puts back what the block had when the screen was opened, OK keeps the new one.
 */
@Composable
fun FxSelectScreen(pos: Int, s: UiState, vm: AmperoViewModel, onClose: () -> Unit) {
    val p = s.preset
    val slot = p?.slotAt(pos) ?: pos
    val original = remember(pos) {
        if (p == null || p.isEmpty(slot)) null
        else SlotClip(p.module(slot), p.slotCode(slot), p.isOn(s.scene, slot), FloatArray(25) { p.param(s.scene, slot, it) }, "")
    }
    val currentCode = if (p == null || p.isEmpty(slot)) -1 else p.slotCode(slot)
    val all: List<Alg> = remember { vm.catalog.all() }
    var module by rememberSaveable { mutableStateOf(if (currentCode != -1) vm.catalog.moduleOf(currentCode).ifEmpty { Modules.name(p!!.module(slot)) } else "DYN") }
    var classify by rememberSaveable { mutableStateOf("All") }
    var banner by rememberSaveable { mutableStateOf(true) }
    var detail by remember { mutableStateOf<Alg?>(null) }
    var changed by remember { mutableStateOf(false) }

    LaunchedEffect(s.connected) { if (s.connected) vm.requestModelNames() }
    fun cancel() {
        if (changed) {
            if (original == null) vm.clearPos(pos)
            else vm.restoreBlock(pos, original)
        }
        onClose()
    }
    androidx.activity.compose.BackHandler { cancel() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clickable { cancel() }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                CloseIcon(TextMain, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Cancel", color = TextMain, fontSize = 16.sp)
            }
            Text("Module / FX Select", color = TextMain, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Row(Modifier.clickable(onClick = onClose).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                CheckIcon(TextMain, Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)); Text("OK", color = TextMain, fontSize = 16.sp)
            }
        }
        Divider()
        if (banner) Row(Modifier.fillMaxWidth().background(Color(0xFF8C7448)).padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Segure um efeito da lista para ver os detalhes"), color = TextMain, fontSize = 14.sp, modifier = Modifier.weight(1f))
            CloseIcon(Color(0xFFD8D0C0), Modifier.size(16.dp).clickable { banner = false })
        }
        Row(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.width(112.dp).fillMaxHeight(), contentPadding = PaddingValues(vertical = 6.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().clickable(enabled = currentCode != -1 || changed) {
                        vm.clearPos(pos); changed = true
                    }.padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        PlusIcon(Dim, Modifier.size(20.dp)); Spacer(Modifier.width(12.dp)); Text("None", color = TextMain, fontSize = 14.sp)
                    }
                }
                items(Modules.NAMES) { m ->
                    val sel = m == module
                    Row(
                        Modifier.fillMaxWidth().clickable { module = m; classify = "All" }.padding(horizontal = 8.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                            ModuleIcon(m, moduleColor(m), Modifier.size(26.dp))
                            if (sel) GoldBrackets(Modifier.matchParentSize(), len = 7f)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(m, color = if (sel) Gold else TextMain, fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(Line))
            val inModule = all.filter { it.module == module }
            val classes = listOf("All") + inModule.map { it.classify }.filter { it.isNotBlank() }.distinct()
            val nowCode = s.preset?.let { pp -> pp.slotAt(pos).let { if (pp.isEmpty(it)) -1 else pp.slotCode(it) } } ?: -1
            var query by rememberSaveable { mutableStateOf("") }
            var byName by remember { mutableStateOf(vm.fxListView) }
            val list = com.renatovalentim.amperousb.data.FxSearch.results(all, module, classify, query, byName) { vm.nameOf(s, it.code) }
            val searching = query.isNotBlank()
            Column(Modifier.weight(1f)) {
                // search (name, real gear in the description, type) + grid/list switch
                Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).height(44.dp).border(1.dp, Color(0xFF34343A), RoundedCornerShape(4.dp)).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        SearchIcon(Dim, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) Text(tr("Buscar (ex.: Shiva, TS9)"), color = Dim, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            BasicTextField(query, { query = it }, singleLine = true, textStyle = TextStyle(color = TextMain, fontSize = 15.sp),
                                cursorBrush = SolidColor(Gold), modifier = Modifier.fillMaxWidth())
                        }
                        if (query.isNotEmpty()) CloseIcon(Dim, Modifier.size(16.dp).clickable { query = "" })
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(4.dp)).background(Panel).clickable { byName = !byName; vm.fxListView = byName },
                        contentAlignment = Alignment.Center) {
                        if (byName) GridViewIcon(TextMain, Modifier.size(20.dp)) else ListViewIcon(TextMain, Modifier.size(20.dp))
                    }
                }
                run {
                    var open by remember { mutableStateOf(false) }
                    Box(Modifier.padding(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(4.dp)).background(Panel).clickable { open = true }.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(classify, color = TextMain, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            ChevronIcon(false, Dim, Modifier.size(12.dp))
                        }
                        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.background(Panel)) {
                            classes.forEach { c -> MenuItem(c) { classify = c; open = false } }
                        }
                    }
                }
                if (searching && list.isEmpty()) Text(tr("Nada encontrado neste módulo"), color = Dim, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                // decode what is listed up front so scrolling never shows blanks
                val appCtx = androidx.compose.ui.platform.LocalContext.current.applicationContext
                LaunchedEffect(module, query) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ModelThumbs.preload(appCtx, list.map { it.code }) }
                }
                fun tap(a: Alg, allowed: Boolean, sel: Boolean) {
                    if (allowed && !sel) { vm.placeAlg(pos, a); changed = true }
                    else if (!allowed) vm.toast(tr("Máximo de 2 blocos IR/Clone por patch"))
                }
                if (byName) {
                    // names in full, A-Z, with the gear each one is based on
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                        items(list, key = { "${it.module}:${it.code}" }) { a ->
                            val sel = a.code == nowCode
                            val allowed = vm.canPlace(pos, Modules.byteFor(a.module, a.code)) || sel
                            Row(Modifier.fillMaxWidth().pointerInput(a.code, allowed) {
                                detectTapGestures(onTap = { tap(a, allowed, sel) }, onLongPress = { detail = a })
                            }.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                                    PedalTile(a, Modifier.size(46.dp), dim = !allowed)
                                    if (sel) GoldBrackets(Modifier.matchParentSize(), len = 7f)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(vm.nameOf(s, a.code), color = if (sel) Gold else if (allowed) TextMain else Dim, fontSize = 16.sp)
                                    val sub = a.reference.ifBlank { a.classify }
                                    if (sub.isNotEmpty()) Text(sub, color = Color(0xFFBDBDC2), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
                                }
                            }
                        }
                    }
                } else {
                // grid of pictures like the pedal's own editor: tap places, long press shows the sheet
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3), modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 6.dp, end = 6.dp, bottom = 16.dp),
                ) {
                    items(list.size, key = { "${list[it].module}:${list[it].code}" }) { i ->
                        val a = list[i]
                        val sel = a.code == nowCode
                        val allowed = vm.canPlace(pos, Modules.byteFor(a.module, a.code)) || sel
                        Column(
                            Modifier.fillMaxWidth().pointerInput(a.code, allowed) {
                                detectTapGestures(onTap = { tap(a, allowed, sel) }, onLongPress = { detail = a })
                            }.padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.size(UiSpec.THUMB_TILE), contentAlignment = Alignment.Center) {
                                PedalTile(a, Modifier.size(UiSpec.THUMB_SIZE), dim = !allowed)
                                if (sel) GoldBrackets(Modifier.matchParentSize(), len = 9f)
                            }
                            Text(vm.nameOf(s, a.code), color = if (sel) Gold else if (allowed) TextMain else Dim, fontSize = 13.sp, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 2.dp))
                        }
                    }
                }
                }
            }
        }
    }
    detail?.let { a -> EffectInfoDialog(a) { detail = null } }
}

/** Effect sheet written for this app: type, reference gear and what each control does. */
@Composable
fun EffectInfoDialog(a: Alg, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK", color = Gold) } },
        title = { Text(a.name, color = TextMain) },
        text = {
            Column {
                Text("${a.module}${a.classify.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""}", color = moduleColor(a.module), fontSize = 14.sp)
                if (a.reference.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(tr("Baseado em"), color = Dim, fontSize = 12.sp)
                    Text(a.reference, color = TextMain, fontSize = 15.sp)
                }
                if (a.widgets.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(tr("Controles"), color = Dim, fontSize = 12.sp)
                    a.widgets.forEach { w ->
                        Text("• ${w.name}: " + when {
                            w.isSwitch -> tr("liga/desliga")
                            w.options.isNotEmpty() -> w.options.joinToString(" / ")
                            else -> trf("%s a %s (padrão %s)", fmtValue(w, w.min), fmtValue(w, w.max), fmtValue(w, w.default))
                        }, color = TextMain, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(tr("Nomes de fabricantes e produtos são marcas de seus respectivos donos e servem só para identificar o timbre de referência."),
                    color = Dim, fontSize = 11.sp)
            }
        },
    )
}

/** Picture of the model (pedal, amp, cabinet, FX loop…); Clone and NAM show their module icon. */
@Composable
fun PedalTile(a: Alg, modifier: Modifier, dim: Boolean = false) = ModelPicture(a.code, a.module, modifier, if (dim) 0.35f else 1f)

// ----------------------------------------------------------------------------------- patches

/** Patch list of the pedal: tap loads, ••• opens the patch actions. */
@Composable
fun PatchesScreen(s: UiState, vm: AmperoViewModel, onPicked: () -> Unit, showTitle: Boolean = true) {
    var query by rememberSaveable { mutableStateOf("") }
    var style by rememberSaveable { mutableStateOf("All") }
    var styleMenu by remember { mutableStateOf(false) }
    var action by remember { mutableStateOf<Pair<String, Int>?>(null) }
    LaunchedEffect(s.connected) { if (s.connected && s.names.isEmpty()) vm.loadNames() }
    Column(Modifier.fillMaxSize()) {
        if (showTitle) ScreenTitle("Patches", trailing = {
            Text(tr("Atualizar"), color = Gold, fontSize = 14.sp, modifier = Modifier.clickable(enabled = s.connected) { vm.loadNames() }.padding(6.dp))
        })
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(46.dp).border(1.dp, Color(0xFF34343A), RoundedCornerShape(4.dp)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                SearchIcon(Dim, Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Search", color = Dim, fontSize = 16.sp)
                    BasicTextField(query, { query = it }, singleLine = true, textStyle = TextStyle(color = TextMain, fontSize = 16.sp),
                        cursorBrush = SolidColor(Gold), modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.width(10.dp))
            Box {
                Row(Modifier.height(46.dp).clip(RoundedCornerShape(4.dp)).background(Panel).clickable { styleMenu = true }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(style, color = TextMain, fontSize = 15.sp); Spacer(Modifier.width(6.dp)); ChevronIcon(false, Dim, Modifier.size(12.dp))
                }
                DropdownMenu(expanded = styleMenu, onDismissRequest = { styleMenu = false }, modifier = Modifier.background(Panel)) {
                    (listOf("All") + PATCH_STYLES).forEach { st -> MenuItem(st) { style = st; styleMenu = false } }
                }
            }
        }
        if (s.names.isEmpty()) {
            Text(if (s.connected) tr("Carregando lista…") else tr("Conecte a Ampero para ver os patches."), color = Dim, modifier = Modifier.padding(24.dp))
            return@Column
        }
        val rows = s.names.withIndex().filter { (i, n) ->
            (query.isBlank() || n.contains(query, true) || patchLabel(i, s.perBank).contains(query, true)) &&
                (style == "All" || s.styles.getOrNull(i) == style)
        }
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = rows.indexOfFirst { it.index == s.currentIndex }.coerceAtLeast(0))
        LazyColumn(Modifier.fillMaxSize(), state = listState) {
            itemsIndexed(rows, key = { _, r -> r.index }) { _, (i, n) ->
                val cur = i == s.currentIndex
                var menu by remember { mutableStateOf(false) }
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = s.connected) { vm.selectPatch(i); onPicked() }
                        .padding(start = 20.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(patchLabel(i, s.perBank), color = if (cur) Gold else Dim, fontSize = 15.sp, modifier = Modifier.width(72.dp))
                    Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                        Text(n, color = if (cur) Gold else if (n == "Empty") Dim else TextMain, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        s.styles.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { Text(it, color = Dim, fontSize = 12.sp) }
                    }
                    Box {
                        Box(Modifier.size(44.dp).clickable(enabled = s.connected) { menu = true }, contentAlignment = Alignment.Center) {
                            Text("•••", color = Dim, fontSize = 14.sp)
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.background(Panel)) {
                            MenuItem(tr("Renomear")) { menu = false; action = "rename" to i }
                            MenuItem(tr("Copiar para…")) { menu = false; action = "copy" to i }
                            MenuItem(tr("Mover para…")) { menu = false; action = "move" to i }
                            MenuItem(tr("Estilo")) { menu = false; action = "style" to i }
                            MenuItem(tr("Apagar")) { menu = false; action = "delete" to i }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(Color(0xFF1C1C20)))
            }
        }
    }
    action?.let { (kind, i) ->
        val name = s.names.getOrElse(i) { "" }
        when (kind) {
            "rename" -> TextInputDialog(trf("Renomear %s", patchLabel(i, s.perBank)), name, 16, onDismiss = { action = null }) { action = null; vm.renamePatch(i, it) }
            "copy" -> PatchPickerDialog(trf("Copiar \"%s\" para", name), s, i, { action = null }) { action = null; vm.copyPatch(it, i) }
            "move" -> PatchPickerDialog(trf("Mover \"%s\" para", name), s, i, { action = null }) { action = null; vm.movePatch(it, i) }
            "style" -> ChoiceDialog(tr("Estilo"), PATCH_STYLES, PATCH_STYLES.indexOf(s.styles.getOrNull(i)), { action = null }) {
                action = null; vm.setStyle(i, PATCH_STYLES[it])
            }
            "delete" -> ConfirmDialog(tr("Apagar patch"), trf("Apagar %s \"%s\"?", patchLabel(i, s.perBank), name), tr("Apagar"), { action = null }) {
                action = null; vm.deletePatch(i)
            }
        }
    }
}

// ------------------------------------------------------------------------------------- cloud

@Composable
fun CloudScreen(s: UiState, vm: AmperoViewModel, onPicked: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        val pager = rememberTabPager(CLOUD_TABS.size, tab) { tab = it }
        UnderlineTabs(CLOUD_TABS, tab, { tab = it }, position = { pager.position() }, indicator = 48.dp, textSize = 16.sp,
            selectedWeight = FontWeight.SemiBold)
        TabPages(pager, Modifier.fillMaxSize()) { page -> Box(Modifier.fillMaxSize()) { when (page) {
            0 -> PatchesScreen(s, vm, onPicked, showTitle = false)
            1 -> ModelsScreen(s, vm, ModelSection.CLONE)
            2 -> ModelsScreen(s, vm, ModelSection.NAM)
            3 -> ModelsScreen(s, vm, ModelSection.IR)
            else -> Column(Modifier.padding(24.dp)) {
                Text(tr("Conta Hotone"), color = TextMain, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(tr("O acervo online da Hotone (download de patches da comunidade) usa a conta e os servidores deles e não está disponível neste app. Aqui você gerencia tudo o que já está na sua Ampero."), color = Dim, fontSize = 14.sp)
            }
        } } }
    }
}

// --------------------------------------------------------------------------------------- drum

@Composable
fun DrumScreen(s: UiState, vm: AmperoViewModel) {
    LaunchedEffect(s.connected) { if (s.connected) vm.drumRefresh() }
    val d = s.drum
    var typing by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Drum")
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(132.dp).clip(CircleShape).border(3.dp, Gold, CircleShape).clickable { vm.drumPlay(!d.playing) },
                contentAlignment = Alignment.Center) { PlayIcon(d.playing, Gold, Modifier.size(64.dp)) }
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Row(Modifier.clickable { typing = "bpm" }) { Text("BPM", color = TextMain, modifier = Modifier.weight(1f)); Text("${d.bpm}", color = TextMain) }
                Spacer(Modifier.height(8.dp))
                GoldBar(d.bpm.toFloat(), 40f, 300f, true) { vm.drumBpm(it.toInt()) }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.clickable { typing = "vol" }) { Text("Volume", color = TextMain, modifier = Modifier.weight(1f)); Text("${d.volume}", color = TextMain) }
                Spacer(Modifier.height(8.dp))
                GoldBar(d.volume.toFloat(), 0f, 100f, true) { vm.drumVolume(it.toInt()) }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Drum Sync", color = TextMain, modifier = Modifier.weight(1f))
                    Box(Modifier.size(40.dp).clickable { vm.drumSync(!d.sync) }, contentAlignment = Alignment.Center) {
                        PowerIcon(if (d.sync) Gold else Dim, Modifier.size(32.dp))
                    }
                }
            }
        }
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = (d.style - 2).coerceAtLeast(0))
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), state = listState) {
            itemsIndexed(com.renatovalentim.amperousb.protocol.DRUM_STYLES) { i, name ->
                val sel = i == d.style
                Box(Modifier.fillMaxWidth().clickable { vm.drumStyle(i) }) {
                    Text("${i + 1}.  $name", color = if (sel) Gold else TextMain, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp))
                    if (sel) GoldBrackets(Modifier.matchParentSize(), len = 9f)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1C1C20)))
            }
        }
    }
    when (typing) {
        "bpm" -> NumberInputDialog("BPM", d.bpm.toFloat(), 40f, 300f, 1f, { typing = null }) { typing = null; vm.drumBpm(it.toInt()) }
        "vol" -> NumberInputDialog("Volume", d.volume.toFloat(), 0f, 100f, 1f, { typing = null }) { typing = null; vm.drumVolume(it.toInt()) }
    }
}

// --------------------------------------------------------------------------------------- my

@Composable
fun MyScreen(s: UiState, vm: AmperoViewModel) {
    Column(Modifier.fillMaxSize()) {
        ScreenTitle("My")
        Column(Modifier.padding(16.dp)) {
            InfoLine(tr("Dispositivo"), s.deviceName ?: tr("não conectado"))
            InfoLine("Firmware", s.firmware ?: "—")
            InfoLine(tr("Conexão"), if (s.connected) "USB (OTG)" else "—")
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Patches por banco"), color = TextMain, modifier = Modifier.weight(1f))
                listOf(3, 4, 5).forEach { n ->
                    Box(Modifier.padding(start = 6.dp).size(40.dp).clip(RoundedCornerShape(4.dp)).background(if (s.perBank == n) PanelHi else Panel)
                        .clickable { vm.setPerBank(n) }, contentAlignment = Alignment.Center) {
                        Text("$n", color = if (s.perBank == n) Gold else TextMain)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Idioma"), color = TextMain, modifier = Modifier.weight(1f))
                com.renatovalentim.amperousb.i18n.LangChoice.values().forEach { c ->
                    val label = when (c) {
                        com.renatovalentim.amperousb.i18n.LangChoice.AUTO -> tr("Automático")
                        com.renatovalentim.amperousb.i18n.LangChoice.EN -> "English"
                        com.renatovalentim.amperousb.i18n.LangChoice.PT -> "Português"
                    }
                    Box(Modifier.padding(start = 6.dp).clip(RoundedCornerShape(4.dp)).background(if (s.langChoice == c) PanelHi else Panel)
                        .clickable { vm.setLangChoice(c) }.padding(horizontal = 10.dp, vertical = 9.dp), contentAlignment = Alignment.Center) {
                        Text(label, color = if (s.langChoice == c) Gold else TextMain, fontSize = 13.sp)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = vm::reconnect) { Text(tr("Procurar Ampero"), color = Gold) }
                TextButton(onClick = vm::clearLog) { Text(tr("Limpar log"), color = Dim) }
                // TEMPORARY: USB audio test (see UsbAudioTest.kt)
                var usbAudio by remember { mutableStateOf(false) }
                TextButton(onClick = { usbAudio = true }) { Text(tr("Áudio USB"), color = Dim) }
                if (usbAudio) UsbAudioTestDialog(onLog = vm::note, onDismiss = { usbAudio = false })
                Spacer(Modifier.weight(1f))
                val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                val ctx = androidx.compose.ui.platform.LocalContext.current
                androidx.compose.material3.IconButton(onClick = {
                    val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(vm.logText(version)))
                    vm.toast(tr("Log copiado"))
                }, enabled = s.log.isNotEmpty()) {
                    LineIcon(LOG_COPY_ICON, if (s.log.isNotEmpty()) Gold else Dim, Modifier.size(22.dp))
                }
            }
            Text(tr("Log de comunicação"), color = Dim, fontSize = 12.sp)
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            items(s.log) { line -> Text(line, color = Color(0xFFB8B8BE), fontSize = 11.sp, lineHeight = 13.sp, modifier = Modifier.padding(vertical = 2.dp)) }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(label, color = Dim, modifier = Modifier.width(140.dp))
        Text(value, color = TextMain)
    }
}

/** Top tabs of the Presets screen: patches, one tab per kind of user model, then the account. */
internal val CLOUD_TABS: List<String> = listOf("Patch") + ModelSection.values().map { it.title } + "My"


/** Copy button of the communication log: the ready-made Lucide copy glyph (two sheets). */
internal val LOG_COPY_ICON: androidx.compose.ui.graphics.vector.ImageVector get() = Lucide.Copy
