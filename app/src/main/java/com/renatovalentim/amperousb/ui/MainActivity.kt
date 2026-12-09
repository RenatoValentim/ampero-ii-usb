package com.renatovalentim.amperousb.ui

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    private val vm: AmperoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        vm.refreshLang() // the phone language may have changed since the ViewModel was created
        if (savedInstanceState == null) handleLink(intent)
        setContent {
            MaterialTheme(typography = AppTypography, colorScheme = darkColorScheme(
                primary = Gold, background = Bg, surface = Panel,
                // no gold tint on dialogs and menus: they use the same panel colour as the rest of the app
                surfaceTint = androidx.compose.ui.graphics.Color.Transparent,
                surfaceContainer = Panel, surfaceContainerHigh = Panel, surfaceContainerHighest = PanelHi,
                surfaceContainerLow = Panel, surfaceContainerLowest = Bg, surfaceVariant = PanelHi,
            )) {
                // texts are read when composed: a language change rebuilds the screens
                val lang = vm.state.collectAsState().value.lang
                val d = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, d.fontScale * APP_FONT_SCALE),
                ) { androidx.compose.runtime.key(lang) { AppScreen(vm) } }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    /** amperousb://tone3000?… coming back from the browser; consumed once. */
    private fun handleLink(intent: android.content.Intent?) {
        val uri = intent?.data?.toString() ?: return
        intent.data = null
        vm.tone3000Callback(uri)
    }
}

private val TABS = listOf("Edit Patch", "Presets", "Drum", "Global", "My")

@Composable
fun AppScreen(vm: AmperoViewModel) {
    val s by vm.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var fxPos by rememberSaveable { mutableStateOf<Int?>(null) }
    var patches by rememberSaveable { mutableStateOf(false) }
    var settingsPage by rememberSaveable { mutableStateOf<Int?>(null) }
    // Edit/Settings tab lives here: the editor leaves composition while a settings page is open, and
    // coming back must land on Settings again (regression: it went back to Edit)
    var editorTab by rememberSaveable { mutableIntStateOf(EditorNav.EDIT) }
    val ctx = LocalContext.current
    LaunchedEffect(s.toast) {
        s.toast?.let { Toast.makeText(ctx.applicationContext, it, Toast.LENGTH_SHORT).show(); vm.toast(null) }
    }
    // a TONE3000 tone with several captures: the site's Select always hands back the whole tone, so the choice is made here
    s.t3k?.let { AuditionDialog(it, s.namNames, onTry = vm::auditionTry, onSave = { slot, name -> vm.auditionSaveTo(slot, name) }, onFinish = vm::auditionFinish) }
    s.irAudition?.let { IrAuditionDialog(it, s.irNames, onTry = vm::irAuditionTry, onSave = { slot, name -> vm.irAuditionSaveTo(slot, name) }, onFinish = vm::irAuditionFinish) }
    Box(Modifier.fillMaxSize().background(Bg)) {
        DottedBackground()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val pos = fxPos
                when {
                    pos != null -> FxSelectScreen(pos, s, vm) { fxPos = null }
                    settingsPage != null -> PatchSettingsPage(settingsPage!!, s, vm) { settingsPage = null }
                    patches -> {
                        BackHandler { patches = false }
                        PatchesScreen(s, vm, onPicked = { patches = false })
                    }
                    else -> when (tab) {
                        0 -> EditorScreen(s, vm, openPatches = { patches = true }, openFxSelect = { fxPos = it }, openSettings = { settingsPage = it; editorTab = EditorNav.afterOpeningSettings() },
                            tab = editorTab, onTab = { editorTab = it })
                        1 -> CloudScreen(s, vm, onPicked = { tab = 0 })
                        2 -> DrumScreen(s, vm)
                        3 -> GlobalScreen(s, vm)
                        else -> MyScreen(s, vm)
                    }
                }
            }
            if (fxPos == null && !patches && settingsPage == null) BottomBar(tab) { tab = it }
        }
    }
}

@Composable
internal fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Bg).padding(top = 6.dp, bottom = 4.dp)) {
        TABS.forEachIndexed { i, label ->
            val c = if (i == selected) Gold else Color(0xFFB8B8BE)
            Column(
                Modifier.weight(1f).clickable { onSelect(i) }.padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                NavIcon(i, c, Modifier.size(UiSpec.NAV_ICON))
                Spacer(Modifier.height(3.dp))
                Text(label, color = c, fontSize = UiSpec.NAV_LABEL_SIZE, maxLines = 1)
            }
        }
    }
}

/** Editor top tabs; opening a settings page always returns to the Settings tab. */
object EditorNav {
    const val EDIT: Int = 0
    const val SETTINGS: Int = 1
    fun afterOpeningSettings(): Int = SETTINGS
}

