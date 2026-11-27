package com.allowance.budget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.allowance.budget.AppVM
import com.allowance.budget.MoneyInput
import com.allowance.budget.R
import com.allowance.budget.REC_PRESETS
import com.allowance.budget.Recurring
import com.allowance.budget.Sheet
import com.allowance.budget.dayOf
import com.allowance.budget.daysIn
import com.allowance.budget.idxYm
import com.allowance.budget.presetName
import com.allowance.budget.rp
import com.allowance.budget.summary
import com.allowance.budget.uid
import com.allowance.budget.ymIdx

@Composable
fun SheetContent(vm: AppVM, s: Sheet) {
    when (s) {
        is Sheet.Add -> AddSheet(vm, s)
        is Sheet.Rec -> RecSheet(vm, s)
        Sheet.Import -> ImportSheet(vm)
        Sheet.Erase -> EraseSheet(vm)
        is Sheet.Undo -> UndoSheet(vm, s.i)
    }
}

@Composable
private fun SheetTitle(text: String) = Text(text, fontSize = 21.sp, fontWeight = FontWeight.Bold)

private fun close(vm: AppVM) { vm.sheet = null; vm.keypad = null }

/** Spending / Money in, as a two-way segmented switch. */
@Composable
private fun KindSwitch(kind: String, onPick: (String) -> Unit) {
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (glass) cs.surface.copy(alpha = 0.35f) else cs.surfaceContainerHighest.copy(alpha = 0.7f)).padding(4.dp),
    ) {
        listOf("spend" to R.string.add_spending, "in" to R.string.add_moneyIn).forEach { (k, label) ->
            val on = kind == k
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                    .background(if (on) (if (glass) cs.surface.copy(alpha = 0.8f) else cs.surfaceContainerLowest) else Color.Transparent)
                    .then(if (on && glass) Modifier.border(1.dp, Color.White.copy(alpha = if (LocalDark.current) 0.15f else 0.7f), RoundedCornerShape(11.dp)) else Modifier)
                    .clickable { onPick(k) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text(t.s(label), fontWeight = FontWeight.Bold, color = if (on) cs.onSurface else cs.onSurfaceVariant) }
        }
    }
}

@Composable
private fun AddSheet(vm: AppVM, s: Sheet.Add) {
    val t = LocalTxt.current
    var kind by remember(s) { mutableStateOf(s.kind) }
    var date by remember(s) { mutableStateOf(s.date ?: vm.today) }
    val amount = remember(s) { MoneyInput(null) }
    var note by remember(s) { mutableStateOf("") }
    var mode by remember(s) { mutableStateOf("spread") }
    var pick by remember { mutableStateOf(false) }

    KindSwitch(kind) { kind = it }
    MoneyField(t.s(R.string.amount), amount)
    if (kind == "spend") {
        Chips {
            listOf(2000L, 5000L, 10000L, 15000L, 20000L, 50000L).forEach { v ->
                Chip("+${v / 1000}k") { amount.value = (amount.value ?: 0) + v; amount.error = null }
            }
        }
        TextInput(t.s(R.string.add_what), note, { note = it.take(60) }, t.s(R.string.add_whatPh))
        PickField(t.s(R.string.date), date) { pick = true }
        TwoButtons(t.s(R.string.cancel), t.s(R.string.add), { close(vm) }) {
            val a = amount.value ?: 0
            if (a <= 0) amount.error = t.s(R.string.err_amount)
            else { vm.keypad = null; vm.addSpend(date, a, note.trim()) }
        }
    } else {
        TextInput(t.s(R.string.in_from), note, { note = it.take(60) }, t.s(R.string.in_fromPh))
        PickField(t.s(R.string.date), date) { pick = true }
        // Show what each choice means in rupiah before saving.
        val amt = amount.value ?: 0
        val ym = date.take(7)
        val dn = dayOf(date)
        val days = daysIn(ym)
        val n = days - dn + 1
        val isToday = date == vm.today
        Text(t.s(R.string.in_what), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OptionCard(
                t.s(R.string.in_spreadT, "m" to t.month(ym)),
                if (amt > 0) t.n(R.string.in_spreadS_one, R.string.in_spreadS_other, n, "per" to rp(amt / n), "last" to t.ord(days))
                else t.n(R.string.in_spreadE_one, R.string.in_spreadE_other, n),
                mode == "spread",
            ) { mode = "spread" }
            val todaySub = if (isToday) {
                val av = summary(vm.state, ym, dn).available
                when {
                    amt <= 0 -> t.s(R.string.in_todayE)
                    av < 0 -> t.s(R.string.in_todayDebt, "debt" to rp(-av), "left" to rp(av + amt))
                    else -> t.s(R.string.in_todayHave, "x" to rp(av + amt))
                }
            } else t.s(R.string.in_otherDay)
            OptionCard(if (isToday) t.s(R.string.in_todayT) else t.s(R.string.in_dayT, "d" to t.ord(dn)), todaySub, mode == "today") { mode = "today" }
        }
        TwoButtons(t.s(R.string.cancel), t.s(R.string.in_addBtn), { close(vm) }) {
            if (amt <= 0) amount.error = t.s(R.string.err_amount)
            else { vm.keypad = null; vm.addExtra(date, amt, note.trim(), mode) }
        }
    }
    if (pick) DatePick(date, vm.today, { pick = false }) { date = it; pick = false }
}

@Composable
private fun RecSheet(vm: AppVM, s: Sheet.Rec) {
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    val r = s.id?.let { id -> vm.state.recurring.find { it.id == id } }
    val preset = s.preset?.let { REC_PRESETS.getOrNull(it) }
    val ym = vm.today.take(7)
    var name by remember(s) { mutableStateOf(r?.name ?: preset?.let { t.presetName(it) } ?: "") }
    val amount = remember(s) { MoneyInput(r?.amount) }
    var every by remember(s) { mutableIntStateOf(r?.every ?: preset?.every ?: 1) }
    var everyText by remember(s) { mutableStateOf(every.toString()) }
    var spread by remember(s) { mutableStateOf(r?.spread ?: true) }
    var start by remember(s) { mutableStateOf(r?.start ?: ym) }
    var dayText by remember(s) { mutableStateOf((r?.day?.takeIf { it > 0 } ?: 1).toString()) }
    var active by remember(s) { mutableStateOf(r?.active ?: true) }

    SheetTitle(if (r != null) t.s(R.string.recs_edit) else t.s(R.string.recs_add))
    val unused = REC_PRESETS.withIndex().filter { (_, p) -> vm.state.recurring.none { it.name.trim().equals(t.presetName(p), ignoreCase = true) } }
    if (r == null && preset == null && unused.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t.s(R.string.recs_quick), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Chips {
                unused.forEach { (_, p) ->
                    val pn = t.presetName(p)
                    Chip("+ $pn", name == pn) { name = pn; every = p.every; everyText = p.every.toString(); vm.keypad = com.allowance.budget.KeypadTarget(amount, t.s(R.string.recs_each)) }
                }
            }
        }
    }
    TextInput(t.s(R.string.recs_name), name, { name = it.take(40) }, t.s(R.string.recs_namePh))
    MoneyField(t.s(R.string.recs_each), amount)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(t.s(R.string.set_howOften), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Chips {
            listOf(1 to t.s(R.string.freq_1), 2 to t.s(R.string.freq_n, "n" to 2), 3 to t.s(R.string.freq_n, "n" to 3), 6 to t.s(R.string.freq_n, "n" to 6), 12 to t.s(R.string.freq_12))
                .forEach { (n, l) -> Chip(l, every == n) { every = n; everyText = n.toString() } }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Muted(t.s(R.string.set_orN), Modifier.weight(1f))
            TextInput("", everyText, { v -> everyText = v.filter { it.isDigit() }.take(2); everyText.toIntOrNull()?.let { every = it.coerceIn(1, 60) } }, modifier = Modifier.weight(1f), number = true)
        }
    }
    val amt = amount.value ?: 0
    if (every > 1) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(if (LocalGlass.current) cs.surface.copy(alpha = 0.35f) else cs.surfaceContainerHighest.copy(alpha = 0.6f))
                .clickable { spread = !spread }.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(t.s(R.string.recs_spread), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Muted(if (amt > 0) t.s(R.string.recs_spreadHint, "per" to rp((amt + every - 1) / every), "amt" to rp(amt)) else t.s(R.string.recs_spreadHintE))
            }
            Spacer(Modifier.width(10.dp))
            Switch(checked = spread, onCheckedChange = { spread = it })
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t.s(R.string.recs_first), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(
                Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (LocalGlass.current) cs.surface.copy(alpha = 0.4f) else cs.surfaceContainerHighest.copy(alpha = 0.6f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(40.dp, 56.dp).clickable { start = idxYm(ymIdx(start) - 1) }, contentAlignment = Alignment.Center) { Icon(AppIcons.Left, null, Modifier.size(18.dp)) }
                Text(t.shortMonth(start), Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                Box(Modifier.size(40.dp, 56.dp).clickable { start = idxYm(ymIdx(start) + 1) }, contentAlignment = Alignment.Center) { Icon(AppIcons.Right, null, Modifier.size(18.dp)) }
            }
        }
        TextInput(t.s(R.string.recs_day), dayText, { v -> dayText = v.filter { it.isDigit() }.take(2) }, modifier = Modifier.weight(1f), number = true)
    }
    Muted(if (every > 1 && spread) t.s(R.string.recs_whenSpread) else t.s(R.string.recs_whenAll))
    if (r != null) {
        Row(Modifier.clickable { active = !active }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(active, { active = it })
            Text(t.s(R.string.recs_active))
        }
    }
    TwoButtons(t.s(R.string.cancel), t.s(R.string.save), { close(vm) }) {
        when {
            name.isBlank() -> {}
            amt <= 0 -> amount.error = t.s(R.string.err_amount)
            else -> {
                vm.keypad = null
                vm.saveRec(r, Recurring(
                    id = r?.id ?: uid(), name = name.trim(), amount = amt, every = every.coerceIn(1, 60), start = start,
                    day = (dayText.toIntOrNull() ?: 1).coerceIn(1, 31), active = active, spread = spread,
                ))
            }
        }
    }
    if (r != null) GhostButton(t.s(R.string.recs_delete), Modifier.fillMaxWidth(), color = LocalStateColors.current.debt.ink) { vm.deleteRec(r.id) }
}

@Composable
private fun ImportSheet(vm: AppVM) {
    val t = LocalTxt.current
    var text by remember { mutableStateOf("") }
    var err by remember { mutableStateOf(false) }
    SheetTitle(t.s(R.string.imp_title))
    TextInput(t.s(R.string.imp_paste), text, { text = it; err = false }, "{\"v\":1, ...}", singleLine = false, minLines = 5, mono = true)
    if (err) Muted(t.s(R.string.imp_err), color = LocalStateColors.current.debt.ink)
    Muted(t.s(R.string.imp_replaces))
    TwoButtons(t.s(R.string.cancel), t.s(R.string.imp_restore), { close(vm) }) { if (!vm.restore(text)) err = true }
}

@Composable
private fun EraseSheet(vm: AppVM) {
    val t = LocalTxt.current
    SheetTitle(t.s(R.string.er_title))
    Muted(t.s(R.string.er_body), size = 15)
    TwoButtons(t.s(R.string.er_keep), t.s(R.string.er_yes), { close(vm) }, rightColor = LocalStateColors.current.debt.ink) { vm.eraseAll() }
}

@Composable
private fun UndoSheet(vm: AppVM, i: Int) {
    val t = LocalTxt.current
    val h = vm.history.getOrNull(i) ?: return
    SheetTitle(t.s(R.string.un_title))
    Text(t.s(R.string.un_body, "x" to h.label, "w" to vm.whenText(h.t)).replace("<b>", "").replace("</b>", ""), fontSize = 15.sp)
    Muted((if (i > 0) t.n(R.string.un_newer_one, R.string.un_newer_other, i) else "") + t.s(R.string.un_again))
    TwoButtons(t.s(R.string.cancel), t.s(R.string.undo), { close(vm) }) { vm.undoTo(i) }
}
