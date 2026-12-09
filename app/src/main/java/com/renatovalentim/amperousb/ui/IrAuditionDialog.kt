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
import com.renatovalentim.amperousb.data.UserModels
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import com.renatovalentim.amperousb.protocol.IrImport

/**
 * IRs (phone, Drive or TONE3000) tried on the pedal one at a time through a free test slot. Same shape as the
 * NAM round: tap to play, "Salvar em…" keeps the one playing in any IR slot, "Concluir" frees the test slot.
 * Nothing outside the buttons closes it.
 */
@Composable
fun IrAuditionDialog(
    ui: IrAuditionUi, irNames: List<String>,
    onTry: (Int) -> Unit, onSave: (slot: Int, name: String) -> Unit, onFinish: () -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Int?>(null) }
    var naming by remember { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        containerColor = Panel,
        title = { Text(trf("Testar IRs · slot IR %d", ui.slot + 1), color = TextMain, fontSize = 18.sp) },
        text = {
            Column {
                Text(tr("Toque num IR para carregar e tocar com ele. Gostou? Salve em qualquer slot e continue testando."),
                    color = Dim, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(2.dp)) { if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Gold, trackColor = Panel) }
                Spacer(Modifier.height(4.dp))
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    itemsIndexed(ui.names) { i, name ->
                        val on = i == ui.current
                        val bad = i in ui.failed
                        val savedIn = ui.saved.filterValues { it == i }.keys.sorted()
                        Row(Modifier.fillMaxWidth().clickable(enabled = !ui.busy) { onTry(i) }.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(18.dp)) { if (on) SpeakerIcon(Gold, Modifier.size(18.dp)) }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(name, color = if (on) Gold else if (bad) Dim else TextMain, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (bad) Text(tr("não foi possível usar este arquivo"), color = Dim, fontSize = 12.sp)
                                if (savedIn.isNotEmpty()) Text(savedIn.joinToString { trf("salvo no slot %d", it + 1) }, color = Dim, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val can = ui.current != null && !ui.busy
            TextButton(onClick = { picking = true }, enabled = can) { Text(tr("Salvar em…"), color = if (can) Gold else Dim) }
        },
        dismissButton = { TextButton(onClick = onFinish, enabled = !ui.busy) { Text(tr("Concluir"), color = if (ui.busy) Dim else TextMain) } },
    )
    if (picking) {
        val labels = (0 until UserModels.IR_USER_COUNT).map { i -> IrAuditionText.slotLabel(i, irNames, ui) }
        ChoiceDialog(tr("Salvar IR no slot"), labels, ui.slot, onDismiss = { picking = false }) { i ->
            picking = false
            if (IrAuditionText.needsConfirm(irNames, i, ui)) confirm = i else naming = i
        }
    }
    confirm?.let { i ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = Panel,
            text = { Text(trf("Substituir \"%s\" no slot %d?", irNames.getOrNull(i).orEmpty(), i + 1), color = TextMain, fontSize = 15.sp) },
            confirmButton = { TextButton(onClick = { confirm = null; naming = i }) { Text(tr("Substituir"), color = Gold) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(tr("Cancelar"), color = TextMain) } },
        )
    }
    naming?.let { i ->
        val suggested = IrImport.cleanName(ui.current?.let { ui.names.getOrNull(it) } ?: "")
        TextInputDialog(trf("Nome no slot %d", i + 1), suggested, IrImport.MAX_NAME, onDismiss = { naming = null }) { typed ->
            naming = null
            onSave(i, typed.trim().ifBlank { suggested })
        }
    }
}

/** Labels and rules of the IR slot picker. */
object IrAuditionText {
    fun slotLabel(i: Int, irNames: List<String>, ui: IrAuditionUi): String {
        val savedName = ui.savedNames[i]
        val shown = when {
            savedName != null -> savedName
            i == ui.slot -> tr("em teste")
            irSlotIsEmpty(irNames, i) -> tr("vazio")
            else -> irNames[i]
        }
        return "${i + 1} · $shown"
    }

    /** Asks before writing over an IR the user already had (not the test slot, not one saved in this round). */
    fun needsConfirm(irNames: List<String>, i: Int, ui: IrAuditionUi): Boolean =
        i != ui.slot && i !in ui.saved && !irSlotIsEmpty(irNames, i)
}
