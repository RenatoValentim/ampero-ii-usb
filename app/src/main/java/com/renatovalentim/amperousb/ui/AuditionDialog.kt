package com.renatovalentim.amperousb.ui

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf

/**
 * Captures of a TONE3000 tone, tried on the pedal one at a time. A tap loads the capture into the NAM slot
 * and the current patch plays it; nothing outside the buttons closes the list, so a stray touch while
 * playing does not lose the audition.
 */
@Composable
fun AuditionDialog(ui: T3kAuditionUi, onTry: (Int) -> Unit, onKeep: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        containerColor = Panel,
        title = { Text(trf("Ouvir capturas · slot NAM %d", ui.slot + 1), color = TextMain, fontSize = 18.sp) },
        text = {
            Column {
                Text(tr("Toque numa captura para carregar e tocar com ela. O patch atual usa o slot sem ser salvo."),
                    color = Dim, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(2.dp)) { if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Gold, trackColor = Panel) }
                Spacer(Modifier.height(4.dp))
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    itemsIndexed(ui.names) { i, name ->
                        val on = i == ui.current
                        Row(Modifier.fillMaxWidth().clickable(enabled = !ui.busy) { onTry(i) }.padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(18.dp)) { if (on) SpeakerIcon(Gold, Modifier.size(18.dp)) }
                            Spacer(Modifier.width(10.dp))
                            Text(name, color = if (on) Gold else TextMain, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onKeep, enabled = ui.current != null && !ui.busy) {
                Text(tr("Usar esta"), color = if (ui.current != null && !ui.busy) Gold else Dim)
            }
        },
        dismissButton = { TextButton(onClick = onCancel, enabled = true) { Text(tr("Cancelar"), color = TextMain) } },
    )
}
