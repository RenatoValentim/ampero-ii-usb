package com.renatovalentim.amperousb.ui

import com.renatovalentim.amperousb.i18n.tr
import com.renatovalentim.amperousb.i18n.trf
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Gold corner brackets around the selected item (drawn over the content). */
@Composable
fun GoldBrackets(modifier: Modifier, color: Color = Gold, len: Float = 9f) {
    Canvas(modifier) {
        val g = len.dp.toPx(); val st = Stroke(2.dp.toPx()); val w = size.width; val h = size.height
        listOf(
            listOf(Offset(0f, g), Offset(0f, 0f), Offset(g, 0f)),
            listOf(Offset(w - g, 0f), Offset(w, 0f), Offset(w, g)),
            listOf(Offset(0f, h - g), Offset(0f, h), Offset(g, h)),
            listOf(Offset(w - g, h), Offset(w, h), Offset(w, h - g)),
        ).forEach { p -> drawPath(Path().apply { moveTo(p[0].x, p[0].y); lineTo(p[1].x, p[1].y); lineTo(p[2].x, p[2].y) }, color, style = st) }
    }
}

@Composable
fun ScreenTitle(title: String, onBack: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Box(Modifier.fillMaxWidth().height(56.dp)) {
        if (onBack != null) Box(Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(40.dp).clickable(onClick = onBack),
            contentAlignment = Alignment.Center) { DoubleChevronIcon(Gold, Modifier.size(22.dp), left = true) }
        Text(title, color = TextMain, fontSize = UiSpec.SCREEN_TITLE_SIZE, fontWeight = UiSpec.SCREEN_TITLE_WEIGHT, modifier = Modifier.align(Alignment.Center))
        Box(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp)) { trailing() }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
}

/** Rounded bar slider in the official style (gold fill inside an outlined capsule). */
@Composable
fun GoldBar(value: Float, min: Float, max: Float, enabled: Boolean = true, color: Color = Gold, onChange: (Float) -> Unit) {
    var w by remember { mutableFloatStateOf(1f) }
    val frac = ((value - min) / (max - min)).coerceIn(0f, 1f)
    fun at(x: Float) = (min + (x / w).coerceIn(0f, 1f) * (max - min))
    Box(
        Modifier.fillMaxWidth().height(18.dp)
            .pointerInput(enabled, min, max) {
                if (!enabled) return@pointerInput
                detectTapGestures { onChange(at(it.x)) }
            }
            .pointerInput(enabled, min, max) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures { change, _ -> onChange(at(change.position.x)) }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            w = size.width
            val r = size.height / 2
            drawRoundRect(color.copy(alpha = if (enabled) 0.9f else 0.4f), cornerRadius = CornerRadius(r), style = Stroke(1.2.dp.toPx()))
            val inset = 3.dp.toPx()
            val fillW = (size.width - 2 * inset) * frac
            if (fillW > 0f) drawRoundRect(color.copy(alpha = if (enabled) 1f else 0.4f), Offset(inset, inset),
                Size(maxOf(fillW, size.height - 2 * inset), size.height - 2 * inset), CornerRadius(r - inset))
        }
    }
}

@Composable
fun LabeledBar(label: String, valueText: String, value: Float, min: Float, max: Float, enabled: Boolean = true,
               step: Float = 1f, typed: Boolean = true, onChange: (Float) -> Unit) {
    var typing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = TextMain, fontSize = 16.sp, modifier = Modifier.weight(1f))
            // tap on the value to type it right there (like the Stage app); Done or leaving the field commits
            if (typing) InlineNumberField(value, min, max, step, onDone = { v -> typing = false; if (v != null) onChange(v) })
            else Text(valueText, color = TextMain, fontSize = 16.sp,
                modifier = Modifier.clickable(enabled = enabled && typed) { typing = true }.padding(start = 12.dp, top = 4.dp, bottom = 4.dp))
        }
        Spacer(Modifier.height(6.dp))
        GoldBar(value, min, max, enabled, onChange = onChange)
    }
}

/** Number typed in place: shows the plain number, keyboard opens at once, null when left empty or invalid. */
@Composable
fun InlineNumberField(value: Float, min: Float, max: Float, step: Float, onDone: (Float?) -> Unit) {
    val decimals = decimalsFor(step)
    var text by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(fmtNum(value, decimals),
        selection = androidx.compose.ui.text.TextRange(0, fmtNum(value, decimals).length))) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    fun finish() { if (!finished) { finished = true; onDone(parseTyped(text.text, min, max, step)) } }
    BasicTextField(
        value = text, onValueChange = { text = it.copy(text = it.text.take(9)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { finish() }),
        textStyle = TextStyle(color = TextMain, fontSize = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.End),
        cursorBrush = SolidColor(Gold),
        modifier = Modifier.width(72.dp).padding(start = 12.dp, top = 4.dp, bottom = 4.dp).focusRequester(focus)
            .onFocusChanged { if (it.isFocused) focused = true else if (focused) finish() },
    )
    androidx.compose.runtime.LaunchedEffect(Unit) { focus.requestFocus() }
}

fun decimalsFor(step: Float): Int = if (step >= 1f) 0 else if (step >= 0.1f) 1 else 2

/** Typed text to a value inside the range on the step grid; null when it is not a number. Accepts "," as decimal mark. */
fun parseTyped(text: String, min: Float, max: Float, step: Float): Float? =
    text.trim().replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() }?.let { snapToStep(it, min, max, step) }

/** Row with a label and a value that opens a picker. */
@Composable
fun PickerRow(label: String, options: List<String>, selected: Int, enabled: Boolean = true, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { open = true }.padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = if (enabled) TextMain else Dim, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(options.getOrNull(selected) ?: "—", color = Dim, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp))
        Spacer(Modifier.width(8.dp))
        ChevronIcon(false, Dim, Modifier.size(14.dp))
    }
    if (open) ChoiceDialog(label, options, selected, onDismiss = { open = false }) { open = false; onPick(it) }
}

@Composable
fun ToggleRow(label: String, hint: String?, on: Boolean, enabled: Boolean = true, onToggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = TextMain, fontSize = 16.sp)
            if (hint != null) Text(hint, color = Dim, fontSize = 12.sp)
        }
        Box(Modifier.size(44.dp).clickable(enabled = enabled) { onToggle(!on) }, contentAlignment = Alignment.Center) {
            PowerIcon(if (on) Gold else Dim, Modifier.size(28.dp))
        }
    }
}

@Composable
fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Line))

/** Simple list chooser with the gold bracket on the selected entry. */
@Composable
fun ChoiceDialog(title: String, options: List<String>, selected: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text(title, color = TextMain) },
        text = {
            val st = rememberLazyListState(initialFirstVisibleItemIndex = (selected - 2).coerceAtLeast(0))
            LazyColumn(Modifier.heightIn(max = 420.dp), state = st) {
                itemsIndexed(options) { i, o ->
                    Box(Modifier.fillMaxWidth().clickable { onPick(i) }) {
                        Text(o, color = if (i == selected) Gold else TextMain, fontSize = 16.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp))
                        if (i == selected) GoldBrackets(Modifier.matchParentSize(), len = 7f)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar"), color = Gold) } },
    )
}

/** Text input dialog (patch / scene names). */
@Composable
fun TextInputDialog(title: String, initial: String, maxLen: Int, hint: String? = null, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var text by remember { mutableStateOf(initial.take(maxLen)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text(title, color = TextMain) },
        text = {
            Column {
                BasicTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it.code in 32..126 }.take(maxLen) },
                    singleLine = true,
                    textStyle = TextStyle(color = TextMain, fontSize = 18.sp),
                    cursorBrush = SolidColor(Gold),
                    modifier = Modifier.fillMaxWidth().border(1.dp, GoldDim, RoundedCornerShape(6.dp)).padding(12.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(hint ?: trf("Até %d caracteres", maxLen), color = Dim, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = { if (text.isNotBlank()) onOk(text.trim()) }) { Text("OK", color = Gold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar"), color = Dim) } },
    )
}

/** Numeric entry for a parameter (tap on a knob value). */
@Composable
fun NumberInputDialog(title: String, value: Float, min: Float, max: Float, step: Float, onDismiss: () -> Unit, onOk: (Float) -> Unit) {
    val decimals = decimalsFor(step)
    var text by remember { mutableStateOf(if (decimals == 0) value.roundToInt().toString() else "%.${decimals}f".format(value)) }
    val parsed = text.replace(',', '.').toFloatOrNull()
    val ok = parsed != null && parsed in min..max
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text(title, color = TextMain) },
        text = {
            Column {
                BasicTextField(
                    value = text, onValueChange = { text = it.take(9) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(color = TextMain, fontSize = 22.sp),
                    cursorBrush = SolidColor(Gold),
                    modifier = Modifier.fillMaxWidth().border(1.dp, if (ok) GoldDim else Color(0xFFB04040), RoundedCornerShape(6.dp)).padding(12.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(trf("De %s a %s", fmtNum(min, decimals), fmtNum(max, decimals)), color = Dim, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = ok, onClick = {
                onOk(snapToStep(parsed!!, min, max, step))
            }) { Text("OK", color = if (ok) Gold else Dim) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar"), color = Dim) } },
    )
}

/** A typed value, clamped to the range and rounded to the nearest step. */
fun snapToStep(v: Float, min: Float, max: Float, step: Float): Float {
    if (v.isNaN()) return min
    val c = v.coerceIn(min, max)
    if (step <= 0f) return c
    return (Math.round((c - min) / step) * step + min).coerceIn(min, max)
}

fun fmtNum(v: Float, decimals: Int): String = if (decimals == 0) v.roundToInt().toString() else "%.${decimals}f".format(v)

@Composable
fun ConfirmDialog(title: String, text: String, ok: String = "OK", onDismiss: () -> Unit, onOk: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text(title, color = TextMain) },
        text = { Text(text, color = TextMain) },
        confirmButton = { TextButton(onClick = onOk) { Text(ok, color = Gold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar"), color = Dim) } },
    )
}

/** Panel with the cut corner used across the official app. */
fun Modifier.cutPanel(bg: Color = Color(0xFF141417), border: Color = Color(0xFF26262B)): Modifier =
    this.clip(CutCornerShape(bottomEnd = UiSpec.SMALL_CUT)).background(bg).border(1.dp, border, CutCornerShape(bottomEnd = UiSpec.SMALL_CUT))

@Composable
fun SectionLabel(text: String) {
    Text(text, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
}

@Composable
fun MeasureWidth(content: @Composable (Float) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) { content(constraints.maxWidth.toFloat()) }
}

/**
 * Pager state kept in sync with a saved tab index: swiping drags the next page in and settles on it (like
 * the Stage app), tapping a tab animates to it. Sliders, knobs and dragged blocks consume their own drags.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@androidx.compose.runtime.Composable
fun rememberTabPager(count: Int, index: Int, onIndex: (Int) -> Unit): androidx.compose.foundation.pager.PagerState {
    val state = androidx.compose.foundation.pager.rememberPagerState(initialPage = index.coerceIn(0, count - 1)) { count }
    val currentIndex by androidx.compose.runtime.rememberUpdatedState(index)
    val currentOnIndex by androidx.compose.runtime.rememberUpdatedState(onIndex)
    androidx.compose.runtime.LaunchedEffect(index) {
        if (state.currentPage != index && !state.isScrollInProgress) state.animateScrollToPage(index)
    }
    androidx.compose.runtime.LaunchedEffect(state) {
        androidx.compose.runtime.snapshotFlow { state.settledPage }.collect { if (it != currentIndex) currentOnIndex(it) }
    }
    return state
}

/** Fractional page under the finger (0.0 .. count-1), used to slide the tab indicator along with the swipe. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun androidx.compose.foundation.pager.PagerState.position(): Float = (currentPage + currentPageOffsetFraction).coerceIn(0f, (pageCount - 1).toFloat())

/** The pages: each fills the given height and handles its own vertical scroll (no height jump on settle). */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@androidx.compose.runtime.Composable
fun TabPages(state: androidx.compose.foundation.pager.PagerState, modifier: Modifier = Modifier,
             content: @androidx.compose.runtime.Composable (page: Int) -> Unit) {
    androidx.compose.foundation.pager.HorizontalPager(state, modifier, verticalAlignment = Alignment.Top, beyondBoundsPageCount = 1) { page -> content(page) }
}

/** Where an indicator sits for a fractional page: linear between the two neighbouring tabs. */
fun lerpTab(starts: List<Float>, position: Float): Float {
    if (starts.isEmpty()) return 0f
    val i = position.toInt().coerceIn(0, starts.size - 1)
    val j = (i + 1).coerceAtMost(starts.size - 1)
    val f = (position - i).coerceIn(0f, 1f)
    return starts[i] + (starts[j] - starts[i]) * f
}

/**
 * How much the tab underline stretches during a swipe, like the Stage app: normal size on a tab, longest
 * half way between two tabs. 1.0 at rest, up to 1 + [amount] in the middle.
 */
fun stretchFactor(position: Float, amount: Float): Float {
    val f = position - kotlin.math.floor(position)
    return 1f + amount * kotlin.math.sin(Math.PI * f).toFloat()
}

