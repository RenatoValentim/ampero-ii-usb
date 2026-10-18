package com.renatovalentim.amperousb.ui

import android.os.Bundle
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    private val vm: AmperoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Gold, background = Bg, surface = Panel)) {
                AppScreen(vm)
            }
        }
    }
}

private val TABS = listOf("Edit Patch", "Patches", "Drum", "Global", "My")

@Composable
fun AppScreen(vm: AmperoViewModel) {
    val s by vm.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var fxSlot by rememberSaveable { mutableStateOf<Int?>(null) }
    Box(Modifier.fillMaxSize().background(Bg)) {
        DottedBackground()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val slot = fxSlot
                if (slot != null) {
                    BackHandler { fxSlot = null }
                    FxSelectScreen(slot, s, vm) { fxSlot = null }
                } else when (tab) {
                    0 -> EditorScreen(s, vm, openPatches = { tab = 1 }, openFxSelect = { fxSlot = it })
                    1 -> PatchesScreen(s, vm, onPicked = { tab = 0 })
                    2 -> DrumScreen(s, vm)
                    3 -> GlobalScreen(s, vm)
                    else -> MyScreen(s, vm)
                }
            }
            if (fxSlot == null) BottomBar(tab) { tab = it }
        }
    }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Bg).padding(top = 8.dp, bottom = 6.dp)) {
        TABS.forEachIndexed { i, label ->
            val c = if (i == selected) Gold else Color(0xFFB8B8BE)
            Column(
                Modifier.weight(1f).clickable { onSelect(i) }.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                NavIcon(i, c, Modifier.size(30.dp))
                Spacer(Modifier.height(4.dp))
                Text(label, color = c, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}
