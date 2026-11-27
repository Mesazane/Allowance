package com.allowance.budget.ui

import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.allowance.budget.AppVM
import com.allowance.budget.MoneyInput
import com.allowance.budget.R
import com.allowance.budget.Sheet
import com.allowance.budget.dailyAt
import com.allowance.budget.dayOf
import com.allowance.budget.monthlyOf
import com.allowance.budget.nextYm
import com.allowance.budget.rp
import com.allowance.budget.settingsFor
import com.allowance.budget.summary
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

val EVERY_PRESETS = listOf(1, 3, 6, 12)

@Composable
fun SetupScreen(vm: AppVM) {
    val t = LocalTxt.current
    val td = vm.today
    val ym = td.take(7)
    val next = nextYm(ym)
    val s = summary(vm.state, ym, 1)
    val cfg = settingsFor(vm.state, ym)
    val firstMonthNow = vm.state.start.take(7) == ym
    // Form state, reset whenever the saved data changes.
    val key = vm.state
    val amt = remember(key) { MoneyInput(cfg.amount ?: monthlyOf(cfg)) }
    var every by remember(key) { mutableIntStateOf(cfg.every) }
    var everyText by remember(key) { mutableStateOf(cfg.every.toString()) }
    val daily = remember(key) { MoneyInput(dailyAt(vm.state, td)) }
    val dailyNext = remember(key) { MoneyInput(dailyAt(vm.state, "$next-01")) }
    var start by remember(key) { mutableStateOf(vm.state.start) }
    val left = remember(key) { MoneyInput(vm.state.startLeft) }
    var pickStart by remember { mutableStateOf(false) }

    // Recommended daily budget for a full month, from what's typed right now.
    val target = if (s.midStart) next else ym
    val tmp = vm.state.copy(
        months = mapOf(target to com.allowance.budget.MonthCfg(amt.value ?: 0, every, 0)),
        start = if (s.midStart) vm.state.start else "$ym-01", startLeft = if (s.midStart) vm.state.startLeft else null,
    )
    val r = summary(tmp, target, 1)

    Screen {
        AppCard {
            CardTitle(t.s(R.string.set_budget))
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                MoneyField(t.s(R.string.set_howMuch), amt)
                EveryPicker(t, every, everyText, { every = it; everyText = it.toString() }) { txt -> everyText = txt; txt.toIntOrNull()?.let { every = it.coerceIn(1, 60) } }
                if ((amt.value ?: 0) > 0) Text(t.perMonthText(amt.value ?: 0, every), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                if (s.midStart) {
                    MoneyField(t.s(R.string.set_dailyRest, "m" to t.month(ym)), daily, t.s(R.string.set_recHintMid, "rec" to rp(s.recommended), "left" to rp(s.baseFinal), "n" to s.trackDays))
                    MoneyField(t.s(R.string.set_dailyFrom, "date" to t.firstOf(next)), dailyNext)
                } else {
                    MoneyField(t.s(R.string.set_daily), daily, t.s(R.string.set_dailyHint))
                }
                Muted(t.s(R.string.set_recCalc, "rec" to rp(r.recommended), "m" to rp(r.monthly), "r" to rp(r.recTotal), "d" to r.days))
                GhostButton(t.s(R.string.set_use, "x" to rp(r.recommended)), small = true) {
                    (if (s.midStart) dailyNext else daily).value = r.recommended
                }
            }
        }
        if (firstMonthNow) {
            AppCard {
                CardTitle(t.s(R.string.set_first))
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    PickField(t.s(R.string.set_startedOn), start) { pickStart = true }
                    if (dayOf(start) > 1) {
                        MoneyField(t.s(R.string.set_leftThen), left, t.s(R.string.set_leftHint))
                    }
                }
            }
        }
        PrimaryButton(t.s(R.string.save), Modifier.fillMaxWidth()) {
            vm.saveBudget(amt.value ?: 0, every, daily.value ?: 0, if (s.midStart) dailyNext.value ?: 0 else null, start, left.value, firstMonthNow)
        }
        GhostButton(t.s(R.string.set_redo), Modifier.fillMaxWidth()) { vm.openOnboard() }
        AppCard {
            CardTitle(t.s(R.string.ap_title))
            Appearance(vm)
        }
        DataCard(vm)
        RecentChanges(vm)
    }
    if (pickStart) DatePick(start, null, { pickStart = false }) { start = it; pickStart = false }
}

@Composable
fun EveryPicker(t: com.allowance.budget.Txt, every: Int, text: String, onPreset: (Int) -> Unit, onText: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(t.s(R.string.set_howOften), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Chips { EVERY_PRESETS.forEach { n -> Chip(t.everyLabel(n), every == n) { onPreset(n) } } }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Muted(t.s(R.string.set_orN), Modifier.weight(1f))
            TextInput("", text, { v -> onText(v.filter { it.isDigit() }.take(2)) }, modifier = Modifier.weight(1f), number = true)
        }
    }
}

/** App style, colours and language. Used in Setup and in the first-time setup. */
@Composable
fun Appearance(vm: AppVM) {
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label(t.s(R.string.ap_style))
            OptionList(
                listOf(Triple(t.s(R.string.ap_material), null, null), Triple(t.s(R.string.ap_glass), t.s(R.string.ap_beta), null)),
                if (vm.style == "glass") 1 else 0,
            ) { vm.changeStyle(if (it == 1) "glass" else "material") }
            if (vm.style == "glass" && Build.VERSION.SDK_INT < 33) Muted(t.s(R.string.ap_glassOld), size = 12)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label(t.s(R.string.ap_theme))
            val themes = listOf("system", "light", "dark")
            OptionList(
                listOf(
                    Triple(t.s(R.string.ap_auto), null, t.s(R.string.ap_autoS)),
                    Triple(t.s(R.string.ap_light), null, null),
                    Triple(t.s(R.string.ap_dark), null, null),
                ),
                themes.indexOf(vm.theme).coerceAtLeast(0),
            ) { vm.changeTheme(themes[it]) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Label(t.s(R.string.ap_colors))
            ColorPicker(vm)
        }
        val tag = AppCompatDelegate.getApplicationLocales().toLanguageTags().split(",").firstOrNull()?.takeIf { it.isNotBlank() }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(if (LocalGlass.current) cs.surface.copy(alpha = 0.35f) else cs.surfaceContainerHigh)
                .clickable { vm.langPicker = true }.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(t.s(R.string.ap_lang), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Muted(if (tag == null) t.s(R.string.ap_system) + " · " + langName(Locale.getDefault().toLanguageTag()) else langName(tag))
            }
            Icon(AppIcons.Right, null, Modifier.size(20.dp), tint = cs.onSurfaceVariant)
        }
    }
}

private val COLOR_NAMES = mapOf(
    "latte" to R.string.col_latte, "sage" to R.string.col_sage, "ocean" to R.string.col_ocean,
    "lavender" to R.string.col_lavender, "rose" to R.string.col_rose, "matcha" to R.string.col_matcha,
)

/** Wallpaper colours (Android 12+), the six colour themes, and a custom colour picked on a hue bar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPicker(vm: AppVM) {
    val t = LocalTxt.current
    val ctx = LocalContext.current
    val dark = LocalDark.current
    val dynamicOk = Build.VERSION.SDK_INT >= 31
    // "dynamic" on a phone without wallpaper colours shows as Latte, which is what it gets.
    val current = if (vm.colors == "dynamic" && !dynamicOk) "latte" else vm.colors
    val custom = current.startsWith("h:")
    val hue = colorHue(current) ?: 200f
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (dynamicOk) {
            val wall = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
            // "A" for adaptive: these colours come from the phone, not from the app.
            Swatch(SolidColor(wall.primary), current == "dynamic", t.s(R.string.ap_dynamic), mark = "A", markColor = wall.onPrimary) { vm.changeColors("dynamic") }
        }
        COLOR_PRESETS.forEach { (k, h) ->
            val c = if (k == "latte") Color(0xFFB08968) else Color.hsl(h, 0.31f, 0.55f)
            Swatch(SolidColor(c), current == k, t.s(COLOR_NAMES[k]!!)) { vm.changeColors(k) }
        }
        Swatch(
            if (custom) SolidColor(Color.hsl(hue, 0.31f, 0.55f)) else Brush.sweepGradient((0..6).map { Color.hsl((it * 60f) % 360f, 0.6f, 0.65f) }),
            custom, t.s(R.string.ap_custom),
        ) { if (!custom) vm.changeColors("h:200") }
    }
    Muted(
        when {
            current == "dynamic" -> t.s(R.string.ap_dynamic) + " - " + t.s(R.string.ap_dynamicS)
            current == "latte" -> t.s(R.string.col_latte) + " · " + t.s(R.string.ap_latteS)
            custom -> t.s(R.string.ap_custom)
            else -> COLOR_NAMES[current]?.let { t.s(it) } ?: ""
        },
    )
    if (custom) HueBar(hue) { vm.changeColors("h:" + it.roundToInt()) }
}

@Composable
private fun Swatch(fill: Brush, selected: Boolean, desc: String, mark: String? = null, markColor: Color = Color.White, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(40.dp).clip(CircleShape)
            .then(if (selected) Modifier.border(2.dp, cs.onSurface, CircleShape).padding(4.dp) else Modifier)
            .clickable(onClickLabel = desc, onClick = onClick)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
            if (mark != null) Text(mark, color = markColor, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            else if (selected) Icon(AppIcons.Check, null, Modifier.size(16.dp), tint = Color.White)
        }
    }
}

/** A rainbow bar: tap or slide along it to pick the hue of a custom colour. */
@Composable
private fun HueBar(hue: Float, onChange: (Float) -> Unit) {
    val rainbow = (0..6).map { Color.hsl((it * 60f) % 360f, 0.6f, 0.62f) }
    BoxWithConstraints(Modifier.fillMaxWidth().height(32.dp)) {
        val w = constraints.maxWidth.toFloat()
        fun set(x: Float) = onChange((x / w).coerceIn(0f, 1f) * 359f)
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(99.dp)).background(Brush.horizontalGradient(rainbow))
                .pointerInput(w) { detectTapGestures { set(it.x) } }
                .pointerInput(w) { detectHorizontalDragGestures { change, _ -> change.consume(); set(change.position.x) } },
        )
        val thumb = 28.dp
        Box(
            Modifier
                .offset {
                    val t = thumb.roundToPx()
                    IntOffset((hue / 359f * w - t / 2f).roundToInt().coerceIn(0, (w - t).roundToInt().coerceAtLeast(0)), 2.dp.roundToPx())
                }
                .size(thumb).clip(CircleShape).background(Color.hsl(hue, 0.6f, 0.62f)).border(3.dp, Color.White, CircleShape),
        )
    }
}

@Composable
private fun DataCard(vm: AppVM) {
    val t = LocalTxt.current
    val clipboard = LocalClipboardManager.current
    AppCard {
        CardTitle(t.s(R.string.data_title))
        Muted(t.s(R.string.data_introApp))
        Gap(12.dp)
        Chips {
            GhostButton(t.s(R.string.data_copy), small = true) {
                clipboard.setText(AnnotatedString(vm.backupText()))
                vm.markBackedUp()
                vm.showToast(t.s(R.string.toast_copied))
            }
            GhostButton(t.s(R.string.data_restore), small = true) { vm.sheet = Sheet.Import }
            GhostButton(t.s(R.string.data_erase), small = true, color = LocalStateColors.current.debt.ink) { vm.sheet = Sheet.Erase }
        }
    }
}

@Composable
private fun RecentChanges(vm: AppVM) {
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    AppCard {
        CardTitle(t.s(R.string.rc_title))
        Muted(t.s(R.string.rc_intro))
        Gap(4.dp)
        if (vm.history.isEmpty()) Muted(t.s(R.string.rc_empty), Modifier.padding(top = 6.dp), size = 14)
        vm.history.forEachIndexed { i, h ->
            if (i > 0) HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(h.label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Muted(vm.whenText(h.t), size = 12)
                }
                GhostButton(t.s(R.string.undo), small = true) { vm.sheet = Sheet.Undo(i) }
            }
        }
    }
}

/** Material date picker. [max] limits it to days up to then (no future spending). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePick(value: String, max: String?, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val t = LocalTxt.current
    val maxMs = max?.let { LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = maxMs == null || utcTimeMillis <= maxMs
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L)).toString()) } ?: onDismiss()
            }) { Text(t.s(R.string.done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t.s(R.string.cancel)) } },
    ) { DatePicker(state) }
}
