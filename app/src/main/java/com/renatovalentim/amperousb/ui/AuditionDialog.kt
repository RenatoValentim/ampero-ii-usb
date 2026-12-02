package com.renatovalentim.amperousb.ui

import com.renatovalentim.amperousb.domain.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf

/**
 * Captures of a TONE3000 tone, tried on the pedal one at a time. A tap loads the capture into the test slot
 * and the current patch plays it; "Salvar em…" copies it to any NAM slot (several per round) and "Concluir"
 * ends the round. Nothing outside the buttons closes the list, so a stray touch while playing loses nothing.
 */
@Composable
fun AuditionDialog(
    ui: T3kAuditionUi, namNames: List<String>,
    onTry: (Int) -> Unit, onSave: (slot: Int, name: String) -> Unit, onFinish: () -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Int?>(null) }
    var naming by remember { mutableStateOf<Int?>(null) } // slot chosen, asking the name
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        containerColor = Panel,
        title = { Text(trf("Ouvir capturas · slot NAM %d", ui.slot + 1), color = TextMain, fontSize = 18.sp) },
        text = {
            Column {
                Text(tr("Toque numa captura para carregar e tocar com ela. Gostou? Salve em qualquer slot e continue testando."),
                    color = Dim, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(2.dp)) { if (ui.busy || ui.readingSlot) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Gold, trackColor = Panel) }
                if (ui.readingSlot) Text(tr("Lendo o NAM que já está no slot…"), color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(4.dp))
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    itemsIndexed(ui.names) { i, name ->
                        val on = i == ui.current
                        val savedIn = ui.saved.filterValues { it == i }.keys.sorted()
                        Row(Modifier.fillMaxWidth().clickable(enabled = !ui.busy) { onTry(i) }.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(18.dp)) { if (on) SpeakerIcon(Gold, Modifier.size(18.dp)) }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(name, color = if (on) Gold else TextMain, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (savedIn.isNotEmpty()) Text(savedIn.joinToString { trf("salva no slot %d", it + 1) }, color = Dim, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val can = ui.current != null && !ui.busy && !ui.readingSlot
            TextButton(onClick = { picking = true }, enabled = can) { Text(tr("Salvar em…"), color = if (can) Gold else Dim) }
        },
        dismissButton = { TextButton(onClick = onFinish, enabled = !ui.busy) { Text(tr("Concluir"), color = if (ui.busy) Dim else TextMain) } },
    )
    if (picking) {
        val labels = (0 until namNames.size.coerceAtLeast(30)).map { i -> NamAuditionText.slotLabel(i, namNames, ui) }
        ChoiceDialog(tr("Salvar captura no slot"), labels, ui.slot, onDismiss = { picking = false }) { i ->
            picking = false
            if (NamAudition.needsConfirm(namNames, i, ui.saved, ui.slot, ui.originalName)) confirm = i else naming = i
        }
    }
    confirm?.let { i ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = Panel,
            text = { Text(trf("Substituir \"%s\" no slot %d?", NamAudition.replacedName(namNames, i, ui.slot, ui.originalName), i + 1), color = TextMain, fontSize = 15.sp) },
            confirmButton = { TextButton(onClick = { confirm = null; naming = i }) { Text(tr("Substituir"), color = Gold) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(tr("Cancelar"), color = TextMain) } },
        )
    }
    naming?.let { i ->
        // the TONE3000 name comes filled in: OK keeps it, or type another one
        val suggested = NamAudition.cleanName(ui.current?.let { ui.names.getOrNull(it) } ?: "")
        TextInputDialog(trf("Nome no slot %d", i + 1), suggested, NamAudition.NAME_MAX, onDismiss = { naming = null }) { typed ->
            naming = null
            onSave(i, typed.trim().ifBlank { suggested })
        }
    }
}

/** Labels of the slot picker. */
object NamAuditionText {
    fun slotLabel(i: Int, namNames: List<String>, ui: T3kAuditionUi): String {
        val n = i + 1
        val savedName = ui.savedNames[i] ?: ui.saved[i]?.let { ui.names.getOrNull(it) }
        val shown = when {
            savedName != null -> savedName
            i == ui.slot -> tr("em teste")
            NamAudition.slotIsEmpty(namNames, i) -> tr("vazio")
            else -> namNames[i]
        }
        return "$n · $shown"
    }
}
