package com.allowance.budget.ui

import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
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
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label(t.s(R.string.ap_colors))
            val opts = buildList {
                if (Build.VERSION.SDK_INT >= 31) add("dynamic" to Triple(t.s(R.string.ap_dynamic), null, t.s(R.string.ap_dynamicS)))
                add("latte" to Triple(t.s(R.string.col_latte), null, t.s(R.string.ap_latteS)))
            }
            OptionList(opts.map { it.second }, opts.indexOfFirst { it.first == vm.colors }.coerceAtLeast(0)) { vm.changeColors(opts[it].first) }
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
