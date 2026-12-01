package com.renatovalentim.amperousb.ui

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.renatovalentim.amperousb.audio.AudioDev
import com.renatovalentim.amperousb.audio.UsbAudioRules
import com.renatovalentim.amperousb.audio.UsbMonitor
import com.renatovalentim.amperousb.audio.UsbPair
import com.renatovalentim.amperousb.audio.audioDevices
import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf

/*
 * TEMPORARY screen (USB audio test): lists what the phone sees, and plays the Ampero's USB audio on the
 * phone's headphones / Bluetooth. Remove with audio/UsbAudio.kt, the button in MyScreen and RECORD_AUDIO.
 */
@Composable
fun UsbAudioTestDialog(onLog: (String) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val am = remember { ctx.getSystemService(AudioManager::class.java) }
    var devices by remember { mutableStateOf(audioDevices(am)) }
    DisposableEffect(am) {
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) { devices = audioDevices(am) }
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) { devices = audioDevices(am) }
        }
        am.registerAudioDeviceCallback(cb, null)
        onDispose { am.unregisterAudioDeviceCallback(cb) }
    }
    val (infos, devs) = devices
    val input: AudioDev? = UsbAudioRules.amperoInput(devs)
    val outs = UsbAudioRules.outputs(devs, input)
    val pairs = UsbAudioRules.pairs(input)
    var pair by remember { mutableStateOf(UsbPair.WET) }
    var outId by remember { mutableStateOf<Int?>(null) }
    val out = outs.firstOrNull { it.id == outId } ?: outs.firstOrNull()
    var monitor by remember { mutableStateOf<UsbMonitor?>(null) }
    var peak by remember { mutableStateOf(0f) }
    var delay by remember { mutableStateOf(Double.NaN) }
    var stats by remember { mutableStateOf<com.renatovalentim.amperousb.audio.MonitorStats?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var measuring by remember { mutableStateOf(false) }
    var total by remember { mutableStateOf<Triple<Double, Double, Int>?>(null) }
    var exactClock by remember { mutableStateOf(true) }
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val main = remember { android.os.Handler(android.os.Looper.getMainLooper()) }

    fun stop() { monitor?.stop(); monitor = null; peak = 0f }
    DisposableEffect(Unit) { onDispose { monitor?.stop(); main.removeCallbacksAndMessages(null) } } // never leave audio running
    // a device that went away (cable pulled, Bluetooth off) stops the pass-through
    LaunchedEffect(input?.id, out?.id) { if (monitor != null && (input == null || out == null)) stop() }

    fun start() {
        error = null
        val i = infos.firstOrNull { it.id == input?.id } ?: return
        val o = infos.firstOrNull { it.id == out?.id } ?: return
        val micDev = if (measuring) infos.firstOrNull { it.isSource && it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC } else null
        total = null
        val m = UsbMonitor(i, o, pair,
            onStats = { st -> main.post { peak = st.peak; stats = st; delay = st.inputMs + st.appQueueMs + (if (st.outputMs.isNaN()) 0.0 else st.outputMs) } },
            onError = { e -> main.post { error = e; onLog(trf("Áudio USB: erro — %s", e)); monitor = null } },
            mic = micDev,
            onMeasure = { last, med, n, exact -> main.post {
                total = Triple(last, med, n); exactClock = exact
                onLog(trf("Áudio USB: atraso total %d ms (mediana %d ms, %d medições)", last.toInt(), med.toInt(), n))
            } })
        monitor = m
        m.start()
        onLog(trf("Áudio USB: ouvindo %s em %s", pair.label, UsbAudioRules.describe(out!!)))
    }

    Dialog(onDismissRequest = { stop(); onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Bg)) {
            ScreenTitle(tr("Teste de áudio USB"), onBack = { stop(); onDismiss() })
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                Text(tr("Tela temporária: verifica se o celular recebe o som da Ampero pelo USB e toca no fone do celular."), color = Dim, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                Section(tr("Entrada da Ampero"))
                Text(input?.let { UsbAudioRules.describe(it) } ?: tr("O celular não mostra nenhuma entrada de áudio USB"),
                    color = if (input != null) TextMain else Gold, fontSize = 14.sp)
                if (input != null) {
                    Spacer(Modifier.height(14.dp))
                    Section(tr("Ouvir"))
                    Chips(pairs.map { it.label }, pairs.indexOf(pair)) { pair = pairs[it]; if (monitor != null) { stop(); start() } }
                    Spacer(Modifier.height(14.dp))
                    Section(tr("Saída no celular"))
                    if (outs.isEmpty()) Text(tr("Nenhuma saída disponível"), color = Gold, fontSize = 14.sp)
                    outs.forEach { d ->
                        val sel = d.id == out?.id
                        Box(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(4.dp)).background(if (sel) PanelHi else Panel)
                            .clickable { outId = d.id; if (monitor != null) { stop(); start() } }.padding(10.dp)) {
                            Text("${UsbAudioRules.typeName(d.type)} · ${d.name}", color = if (sel) Gold else TextMain, fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(if (measuring) PanelHi else Panel)
                        .clickable { measuring = !measuring; if (monitor != null) { stop(); start() } }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Medir atraso total (com o fone)"), color = if (measuring) Gold else TextMain, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(if (measuring) tr("ligado") else tr("desligado"), color = if (measuring) Gold else Dim, fontSize = 13.sp)
                    }
                    if (measuring) Text(tr("Use só um fone e encoste ele no microfone do celular (na parte de baixo). O app toca um clique a cada 1,5 s e mede quando ele chega ao microfone. Não toque a guitarra enquanto mede."),
                        color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            when {
                                monitor != null -> stop()
                                !granted -> ask.launch(Manifest.permission.RECORD_AUDIO)
                                else -> start()
                            }
                        }, enabled = out != null) {
                            Text(if (monitor != null) tr("Parar") else if (granted) tr("Ouvir pelo celular") else tr("Permitir áudio"), color = Gold, fontSize = 16.sp)
                        }
                    }
                    if (monitor != null) {
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Panel)) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(peak.coerceIn(0f, 1f)).background(if (peak > 0.95f) Color(0xFFE05A4A) else Gold))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(stats?.let { st -> trf("Atraso no celular ≈ %d ms: entrada %d · app %d · saída %d", delay.toInt(), st.inputMs.toInt(), st.appQueueMs.toInt(),
                            if (st.outputMs.isNaN()) -1 else st.outputMs.toInt()) } ?: tr("Atraso: medindo…"), color = TextMain, fontSize = 13.sp)
                    }
                    if (monitor != null && measuring) {
                        Spacer(Modifier.height(6.dp))
                        Text(total?.let { (last, med, n) -> trf("Atraso total: %d ms (mediana %d ms em %d cliques)", last.toInt(), med.toInt(), n) }
                            ?: tr("Atraso total: aguardando o clique…"), color = Gold, fontSize = 15.sp)
                        if (total != null && !exactClock) Text(tr("Aproximado: o celular não informa o horário exato da captura"), color = Dim, fontSize = 12.sp)
                    }
                    error?.let { Text(it, color = Color(0xFFE05A4A), fontSize = 13.sp) }
                }
                Spacer(Modifier.height(18.dp))
                Section(tr("Tudo que o celular vê"))
                devs.forEach { d -> Text((if (d.isSource) "↓ " else "↑ ") + UsbAudioRules.describe(d), color = Dim, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp)) }
                TextButton(onClick = {
                    onLog(tr("Áudio USB: dispositivos"))
                    devs.forEach { onLog((if (it.isSource) "  ↓ " else "  ↑ ") + UsbAudioRules.describe(it)) }
                    stats?.let { st -> onLog(trf("Áudio USB: no celular ≈ %d ms (entrada %d, app %d, saída %d)", delay.toInt(), st.inputMs.toInt(), st.appQueueMs.toInt(),
                        if (st.outputMs.isNaN()) -1 else st.outputMs.toInt())) }
                    total?.let { (_, med, n) -> onLog(trf("Áudio USB: atraso total mediana %d ms em %d cliques", med.toInt(), n)) }
                }) { Text(tr("Mandar para o log"), color = Gold) }
            }
        }
    }
}

@Composable
private fun Section(title: String) = Text(title, color = Dim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))

@Composable
private fun Chips(labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Row {
        labels.forEachIndexed { i, l ->
            Box(Modifier.padding(end = 6.dp).clip(RoundedCornerShape(4.dp)).background(if (i == selected) PanelHi else Panel)
                .clickable { onPick(i) }.padding(horizontal = 12.dp, vertical = 9.dp)) {
                Text(l, color = if (i == selected) Gold else TextMain, fontSize = 13.sp)
            }
        }
    }
}

