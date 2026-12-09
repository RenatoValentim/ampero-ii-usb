package com.renatovalentim.amperousb.ui

import com.renatovalentim.amperousb.domain.*
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Largest file we read into memory when importing (a 24-bit mono IR of 2048 samples needs far less than this). */
internal const val MAX_IMPORT_BYTES = 64L * 1024 * 1024

/** Reads a picked document without ever holding more than [MAX_IMPORT_BYTES]; null when too big or unreadable. */
internal fun readLimited(context: Context, uri: Uri): ByteArray? = try {
    context.contentResolver.openInputStream(uri)?.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > MAX_IMPORT_BYTES) return@use null
            out.write(buf, 0, n)
        }
        out.toByteArray()
    }
} catch (e: java.io.IOException) { null } catch (e: SecurityException) { null }

internal fun displayName(context: Context, uri: Uri): String = try {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    } ?: uri.lastPathSegment ?: "IR"
} catch (e: SecurityException) { uri.lastPathSegment ?: "IR" }

/** Manage what is stored on the pedal: user IRs (import / rename / delete) and Sound Clone / NAM slots. */
@Composable
/** [section]: one of [ModelSection]; each kind of user model has its own tab. */
fun ModelsScreen(s: UiState, vm: AmperoViewModel, section: ModelSection) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(s.connected) { if (s.connected) vm.refreshModelNames() } // only stale lists (each screen asked for all three)
    var pickSlot by remember { mutableStateOf(-1) }
    var pickKind by remember { mutableStateOf(0) } // 0 = IR, 1 = Sound Clone, 2 = NAM
    // kind: 0 = user IR, 1 = Sound Clone, 2 = NAM
    var rename by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var confirmDelete by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var editKey by remember { mutableStateOf(false) }

    // several WAVs to try (phone storage, Google Drive and any other provider appear in this picker)
    val irPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.irAuditionFiles(uris)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val slot = pickSlot
        val kindNow = pickKind
        pickSlot = -1
        if (uri == null || slot < 0) return@rememberLauncherForActivityResult
        scope.launch {
            val (bytes, name) = withContext(Dispatchers.IO) { readLimited(context, uri) to displayName(context, uri) }
            if (bytes == null) { vm.toast(tr("Não foi possível ler o arquivo (ou é grande demais)")); return@launch }
            val err = when (kindNow) { 1 -> vm.importTone(slot, name, bytes); 2 -> vm.importNam(slot, name, bytes); else -> vm.importIr(slot, name, bytes) }
            vm.toast(err ?: when (kindNow) { 1 -> trf("Clone enviado para o slot %d", slot + 1); 2 -> trf("NAM enviado para o slot %d", slot + 1); else -> trf("IR enviado para o slot %d", slot + 1) })
        }
    }

    // Saving what the pedal sent back for an export request.
    var saving by remember { mutableStateOf<com.renatovalentim.amperousb.protocol.ModelExport?>(null) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val e = saving
        saving = null
        vm.clearExport()
        if (uri == null || e == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try { context.contentResolver.openOutputStream(uri)?.use { it.write(e.file) } != null } catch (x: java.io.IOException) { false }
            }
            vm.toast(if (ok) trf("Arquivo salvo (%s)", e.fileName) else tr("Não foi possível salvar o arquivo"))
        }
    }
    LaunchedEffect(s.export) {
        val e = s.export
        if (e != null && saving == null) { saving = e; saver.launch(e.fileName) }
    }

    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        if (section == ModelSection.CLONE) {
        item {
            Text(tr("Importe arquivos de Sound Clone (.clo / .tone) exportados pelo editor."),
                color = Dim, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
        }
        if (s.toneNames.isEmpty()) item { Text(if (s.connected) tr("Carregando…") else tr("Conecte a Ampero."), color = Dim) }
        itemsIndexed(s.toneNames) { i, n -> ModelRow(i, n, s.connected, importLabel = tr("Importar Sound Clone"),
            onImport = { pickSlot = i; pickKind = 1; picker.launch(arrayOf("*/*")) }, onExport = { vm.exportTone(i) },
            onRename = { rename = 1 to i }, onDelete = { confirmDelete = 1 to i }) }
        }

        if (section == ModelSection.NAM) {
        item {
            Text(tr("Toque num slot para buscar um tom no TONE3000 ou importar um .nam (A2) do celular; o app converte para o modelo leve que a Ampero roda. Também aceita .bman exportado daqui."), color = Dim, fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp))
        }
        item {
            val key = vm.tone3000ClientId
            Row(Modifier.fillMaxWidth().clickable { editKey = true }.padding(vertical = 8.dp)) {
                Text(tr("Chave pública do TONE3000"), color = TextMain, modifier = Modifier.weight(1f))
                Text(if (key.isBlank()) tr("definir") else "…" + key.takeLast(6), color = Gold)
            }
        }
        if (s.namNames.isEmpty()) item { Text(if (s.connected) tr("Carregando…") else tr("Conecte a Ampero."), color = Dim) }
        itemsIndexed(s.namNames) { i, n -> ModelRow(i, n, s.connected, importLabel = tr("Importar NAM (.nam leve)"),
            onImport = { pickSlot = i; pickKind = 2; picker.launch(arrayOf("*/*")) }, onExport = { vm.exportNam(i) },
            onCloud = {
                val url = vm.tone3000Start(i)
                if (url == null) editKey = true
                else openTone3000(context, url) { vm.toast(tr("Nenhum navegador instalado")) }
            },
            onRename = { rename = 2 to i }, onDelete = { confirmDelete = 2 to i }) }
        }

        if (section == ModelSection.IR) {
        item {
            Text(tr("Teste IRs antes de salvar, do celular, do Google Drive ou do TONE3000. Ou toque num slot para importar um WAV direto."), color = Dim, fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp))
        }
        item {
            Row(Modifier.fillMaxWidth().clickable(enabled = s.connected) { irPicker.launch(IR_MIME) }.padding(vertical = 10.dp)) {
                Text(tr("Testar IRs do celular / Drive"), color = if (s.connected) Gold else Dim)
            }
        }
        item {
            Row(Modifier.fillMaxWidth().clickable(enabled = s.connected) {
                val url = vm.tone3000StartIr()
                if (url == null) editKey = true
                else openTone3000(context, url) { vm.toast(tr("Nenhum navegador instalado")) }
            }.padding(vertical = 10.dp)) {
                Text(tr("Testar IRs do TONE3000"), color = if (s.connected) Gold else Dim)
            }
        }
        if (s.irNames.isEmpty()) item { Text(if (s.connected) tr("Carregando…") else tr("Conecte a Ampero."), color = Dim) }
        itemsIndexed(s.irNames) { i, n ->
            ModelRow(i, n, s.connected, importLabel = tr("Importar WAV"),
                onImport = { pickSlot = i; pickKind = 0; picker.launch(IR_MIME) },
                onRename = { rename = 0 to i }, onDelete = { confirmDelete = 0 to i })
        }
        }
    }

    if (editKey) {
        TextInputDialog(tr("Chave pública do TONE3000 (tone3000.com/settings)"), vm.tone3000ClientId, 200, onDismiss = { editKey = false }) { k ->
            editKey = false
            vm.tone3000ClientId = k
        }
    }
    rename?.let { (kind, i) ->
        val current = when (kind) { 0 -> s.irNames; 1 -> s.toneNames; else -> s.namNames }.getOrNull(i).orEmpty()
        val label = when (kind) { 0 -> "IR"; 1 -> "clone"; else -> "NAM" }
        TextInputDialog(trf("Renomear %s %d", label, i + 1), current, 16, onDismiss = { rename = null }) { name ->
            rename = null
            if (name.isNotBlank()) when (kind) {
                0 -> vm.renameUserIr(i, name.trim())
                1 -> vm.renameTone(i, name.trim())
                else -> vm.renameNam(i, name.trim())
            }
        }
    }
    confirmDelete?.let { (kind, i) ->
        val what = when (kind) { 0 -> "IR"; 1 -> "clone"; else -> "NAM" }
        ConfirmDialog(tr("Apagar"), trf("Apagar %s %d da pedaleira? Blocos que o usam ficarão mudos.", what, i + 1), tr("Apagar"),
            { confirmDelete = null }) {
            confirmDelete = null
            when (kind) { 0 -> vm.deleteUserIr(i); 1 -> vm.deleteTone(i); else -> vm.deleteNam(i) }
        }
    }
}

@Composable
private fun ModelRow(
    index: Int, name: String, enabled: Boolean, importLabel: String? = null,
    onImport: (() -> Unit)? = null, onExport: (() -> Unit)? = null, onCloud: (() -> Unit)? = null, onRename: () -> Unit, onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val placeholder = name.startsWith("User IR") || name.startsWith("Sound Clone") || (name.startsWith("NAM ") && name.drop(4).all { it.isDigit() })
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled) { menu = true }.padding(vertical = 10.dp)) {
        Text("${index + 1}", color = Dim, modifier = Modifier.width(36.dp))
        Text(name, color = if (placeholder) Dim else TextMain, modifier = Modifier.weight(1f))
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (importLabel != null && onImport != null) MenuItem(importLabel) { menu = false; onImport() }
            if (onCloud != null) MenuItem(tr("Buscar no TONE3000")) { menu = false; onCloud() }
            if (onExport != null && !placeholder) MenuItem(tr("Exportar")) { menu = false; onExport() }
            MenuItem(tr("Renomear")) { menu = false; onRename() }
            MenuItem(tr("Apagar")) { menu = false; onDelete() }
        }
    }
}

/**
 * Opens the TONE3000 page as a Custom Tab inside the app's own task, so there is only ever one page:
 * when tone3000.com redirects back, MainActivity (singleTask) comes to the front and the tab above it is
 * closed. A plain ACTION_VIEW would leave a new browser tab behind on every search.
 */
internal fun openTone3000(context: Context, url: String, onNoBrowser: () -> Unit) {
    val uri = Uri.parse(url)
    try {
        val tab = androidx.browser.customtabs.CustomTabsIntent.Builder().setShowTitle(true).setUrlBarHidingEnabled(true).build()
        tab.intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NO_HISTORY)
        tab.launchUrl(context, uri)
    } catch (e: android.content.ActivityNotFoundException) {
        try {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri).addFlags(android.content.Intent.FLAG_ACTIVITY_NO_HISTORY))
        } catch (e2: android.content.ActivityNotFoundException) { onNoBrowser() }
    }
}

/** Kinds of user models on the pedal, each shown in its own tab. */
enum class ModelSection(val title: String) { CLONE("Clone"), NAM("NAM"), IR("IR") }


/** WAV types offered by the pickers (some providers, Drive included, report WAVs as octet-stream). */
private val IR_MIME: Array<String> = arrayOf("audio/wav", "audio/x-wav", "audio/wave", "audio/vnd.wave", "application/octet-stream")
