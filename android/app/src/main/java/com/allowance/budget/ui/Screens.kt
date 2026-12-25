package com.allowance.budget.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.allowance.budget.AppVM
import com.allowance.budget.Extra
import com.allowance.budget.Money
import com.allowance.budget.R
import com.allowance.budget.Sheet
import com.allowance.budget.Spend
import com.allowance.budget.dayOf
import com.allowance.budget.daysIn
import com.allowance.budget.dueIn
import com.allowance.budget.idxYm
import com.allowance.budget.isSpread
import com.allowance.budget.moneyState
import com.allowance.budget.nextDueAfter
import com.allowance.budget.nextYm
import com.allowance.budget.pad
import com.allowance.budget.perMonth
import com.allowance.budget.rp
import com.allowance.budget.summary
import com.allowance.budget.ymIdx
import java.time.LocalDate
import kotlin.math.min
import kotlin.math.roundToLong

private val EaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

// ---------- Today ----------

@Composable
fun TodayScreen(vm: AppVM) {
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    val sc = LocalStateColors.current
    val td = vm.today
    val ym = td.take(7)
    val s = summary(vm.state, ym, dayOf(td))
    val todays = vm.state.spend.filter { it.date == td }
    val todaysIn = vm.state.extra.filter { it.date == td }
    val spentToday = todays.sumOf { it.amount }
    val notStarted = s.accDays == 0
    // Set up to start in a later month: the month card shows that first month, and there's nothing to spend from yet.
    val startYm = vm.state.start.take(7)
    val waiting = startYm > ym
    val m = if (waiting) summary(vm.state, startYm, 0) else s
    val daily = if (notStarted) 0 else s.daily
    val pot = s.available + spentToday
    val st = if (notStarted) Money.Safe else moneyState(s.available, s.daily, pot)
    val todayLeft = daily + s.todayExtra - spentToday
    // Outer ring: share of today's money still left (full each morning). In debt: how much of tomorrow is used.
    val ring = if (st == Money.Debt) (if (s.daily > 0) min(1f, -s.available.toFloat() / s.daily) else 1f) else if (pot > 0) s.available.toFloat() / pot else 0f
    // Inner ring: share of the month's budget still left.
    val monthRing = if (waiting) 0f else if (s.leftInMonth < 0) 1f else if (s.finalBudget > 0) s.leftInMonth.toFloat() / s.finalBudget else 0f
    val colors = sc.of(st)
    val sub = when {
        notStarted -> t.s(R.string.today_notStarted, "date" to t.fullDate(vm.state.start))
        st == Money.Debt -> t.s(R.string.today_subDebt, "over" to rp(-s.available), "daily" to rp(s.daily), "left" to rp(s.available + s.daily))
        st == Money.Danger -> t.s(R.string.today_subDanger, "pot" to rp(pot), "daily" to rp(s.daily))
        else -> t.s(R.string.today_subSafe, "avail" to rp(s.available), "pot" to rp(pot), "daily" to rp(s.daily))
    }
    Screen {
        AppCard(padding = 18.dp) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Gauge(vm, ring, monthRing, s.leftInMonth < 0, st, s.available)
                if (!waiting) Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(colors.fill, t.s(R.string.legend_today))
                    LegendDot(
                        if (s.leftInMonth < 0) sc.debt.fill else cs.primary,
                        if (s.leftInMonth < 0) t.s(R.string.legend_monthOver, "x" to rp(-s.leftInMonth))
                        else t.s(R.string.legend_monthLeft, "x" to rp(s.leftInMonth), "y" to rp(s.finalBudget)),
                    )
                }
                Muted(sub, Modifier.widthIn(max = 300.dp), size = 14, align = TextAlign.Center)
            }
        }
        AppCard {
            CardTitle(t.s(R.string.today_title))
            KV(t.s(R.string.today_budget), rp(daily))
            if (s.todayExtra > 0) KV(t.s(R.string.today_extra), "+" + rp(s.todayExtra), sc.safe.ink)
            KV(t.s(R.string.today_spent), rp(spentToday), divider = false)
            KV(t.s(R.string.today_own), rp(todayLeft), if (todayLeft < 0) sc.debt.ink else sc.safe.ink, total = true)
            Gap(4.dp)
            if (todays.isEmpty() && todaysIn.isEmpty()) Muted(t.s(R.string.today_empty), size = 14)
            todays.forEach { SpendItem(vm, it) }
            todaysIn.forEach { ExtraItem(vm, it) }
        }
        AppCard {
            CardTitle(t.monthName(m.ym))
            if (m.midStart) {
                KV(t.s(R.string.m_leftWhenStarted, "d" to t.ord(m.firstDay ?: 1)), rp(m.monthly))
                KV(t.s(R.string.m_recurring), t.s(R.string.m_from, "m" to t.month(nextYm(m.ym))), cs.onSurfaceVariant)
            } else {
                KV(t.s(R.string.m_budget), rp(m.monthly), sub = if (m.every > 1) t.s(R.string.m_split, "a" to rp(m.amount ?: 0), "n" to m.every) else null)
                KV(t.s(R.string.m_recurring), if (m.recTotal > 0) "−" + rp(m.recTotal) else rp(0))
            }
            if (m.extraTotal > 0) KV(t.s(R.string.m_extra), "+" + rp(m.extraTotal), sc.safe.ink, divider = false)
            KV(t.s(R.string.m_final), rp(m.finalBudget), if (m.finalBudget < 0) sc.debt.ink else Color.Unspecified, total = true)
            KV(t.s(R.string.m_spent), rp(m.spentMonth))
            KV(t.s(R.string.m_left), rp(m.leftInMonth), if (m.leftInMonth < 0) sc.debt.ink else sc.safe.ink)
            KV(t.s(R.string.m_daily), rp(m.daily))
            KV(t.s(R.string.m_recommended), rp(m.recommended), divider = false)
        }
    }
}

@Composable
private fun LegendDot(c: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(6.dp))
        Muted(text, size = 12)
    }
}

/** The two rings: today's money outside, the month inside, with the amount and state in the middle. */
@Composable
private fun Gauge(vm: AppVM, ring: Float, month: Float, monthOver: Boolean, st: Money, available: Long) {
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    val c = LocalStateColors.current.of(st)
    val outer = remember { Animatable(0f) }
    val inner = remember { Animatable(0f) }
    val spin = remember(vm.spinKey) { Animatable(-360f) }
    LaunchedEffect(ring) { outer.animateTo(ring.coerceIn(0f, 1f), tween(1000, easing = EaseOut)) }
    LaunchedEffect(month) { inner.animateTo(month.coerceIn(0f, 1f), tween(1000, easing = EaseOut)) }
    LaunchedEffect(vm.spinKey) { spin.animateTo(0f, tween(1100, easing = EaseOut)) }
    // Count up from what's shown to the new amount.
    var from by remember { mutableLongStateOf(0L) }
    var target by remember { mutableLongStateOf(0L) }
    val progress = remember { Animatable(1f) }
    fun current(): Long = if (progress.value >= 1f) target else ((from + (target - from) * progress.value) / 100.0).roundToLong() * 100
    LaunchedEffect(available) {
        from = current()
        target = available
        progress.snapTo(0f)
        progress.animateTo(1f, tween(900, easing = EaseOut))
    }
    val shown = current()
    val debtFill = LocalStateColors.current.debt.fill
    val line = dividerLine()
    val track by animateColorAsState(c.soft, tween(400), label = "track")
    val fill by animateColorAsState(c.fill, tween(400), label = "fill")
    val text = rp(shown)
    val big = when (rp(available).length) { in 0..8 -> 34; 9 -> 31; 10 -> 28; 11 -> 25; else -> 22 }
    val pulse = rememberInfiniteTransition(label = "pulse")
    val dot by pulse.animateFloat(1f, if (st == Money.Safe) 1f else 1.5f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "dot")
    Box(Modifier.fillMaxWidth(0.74f).widthIn(max = 280.dp).aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = spin.value }) {
            val w = size.minDimension
            val sw1 = w * 16f / 220f
            val sw2 = w * 7f / 220f
            val r1 = w * 96f / 220f
            val r2 = w * 76f / 220f
            fun arc(r: Float, sw: Float, color: Color, sweep: Float) {
                drawArc(color, -90f, sweep, false, Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = Stroke(sw, cap = StrokeCap.Round))
            }
            drawCircle(track, r1, style = Stroke(sw1))
            if (outer.value > 0.001f) arc(r1, sw1, fill, 360f * outer.value)
            drawCircle(line, r2, style = Stroke(sw2))
            if (inner.value > 0.001f) arc(r2, sw2, if (monthOver) debtFill else cs.primary, 360f * inner.value)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 28.dp)) {
            Label(t.s(R.string.today_available))
            Text(text, fontSize = big.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp, color = if (st == Money.Safe) cs.onSurface else c.ink, maxLines = 1, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            Row(
                Modifier.clip(RoundedCornerShape(99.dp)).background(c.soft).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).scale(dot).clip(CircleShape).background(c.fill))
                Spacer(Modifier.width(6.dp))
                Text(
                    t.s(when (st) { Money.Safe -> R.string.st_safe; Money.Danger -> R.string.st_danger; Money.Debt -> R.string.st_debt }),
                    fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = c.ink,
                )
            }
        }
    }
}

@Composable
fun SpendItem(vm: AppVM, e: Spend) {
    val t = LocalTxt.current
    val name = e.note.ifBlank { t.s(R.string.item_spending) }
    ItemRow(name, null, rp(e.amount), null, isNew = vm.newId == e.id) { vm.deleteSpend(e.id) }
}

@Composable
fun ExtraItem(vm: AppVM, e: Extra) {
    val t = LocalTxt.current
    val name = e.note.ifBlank { t.s(R.string.item_moneyIn) }
    val how = if (e.mode == "spread") t.s(R.string.extra_spread, "m" to t.month(e.date.take(7)))
    else if (e.date == vm.today) t.s(R.string.extra_addedToday) else t.s(R.string.extra_addedOn, "d" to t.ord(dayOf(e.date)))
    ItemRow(name, how, "+" + rp(e.amount), LocalStateColors.current.safe.ink, isNew = vm.newId == e.id) { vm.deleteExtra(e.id) }
}

@Composable
private fun ItemRow(title: String, sub: String?, amount: String, amountColor: Color?, isNew: Boolean, onDelete: () -> Unit) {
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    val enter = remember { Animatable(if (isNew) 0f else 1f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(450, easing = EaseOut)) }
    Column(Modifier.graphicsLayer { alpha = enter.value; translationX = (1f - enter.value) * -36f }) {
        HorizontalDivider(color = dividerLine())
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                if (sub != null) Muted(sub, size = 12)
            }
            Text(amount, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = amountColor ?: cs.onSurface)
            IconButton(onClick = onDelete) { Icon(AppIcons.Close, t.s(R.string.item_delete, "x" to title), Modifier.size(18.dp), tint = cs.onSurfaceVariant) }
        }
    }
}

// ---------- Recurring ----------

@Composable
fun RecurringScreen(vm: AppVM) {
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    val sc = LocalStateColors.current
    val ym = maxOf(vm.today.take(7), vm.state.start.take(7)) // starting in a later month: show that one
    val s = summary(vm.state, ym, 1)
    val items = vm.state.recurring.sortedBy { it.name.lowercase() }
    val avg = vm.state.recurring.filter { it.active }.sumOf { it.amount.toDouble() / it.every }.roundToLong()
    Screen {
        AppCard {
            CardTitle(t.s(R.string.rec_title))
            Muted(t.s(R.string.rec_intro))
            Gap(6.dp)
            KV(t.s(R.string.rec_takenIn, "m" to t.monthName(ym)), if (s.midStart) t.s(R.string.rec_startsIn, "m" to t.month(nextYm(ym))) else rp(s.recTotal))
            KV(t.s(R.string.rec_avg), rp(avg), divider = false)
        }
        AppCard {
            if (items.isEmpty()) Muted(t.s(R.string.rec_empty), size = 14)
            items.forEachIndexed { i, r ->
                if (i > 0) HorizontalDivider(color = dividerLine())
                val due = dueIn(r, ym) && !s.midStart
                val whenYm = t.shortMonth(if (due) ym else nextDueAfter(r, ym))
                val detail = if (isSpread(r)) t.s(R.string.rec_detailSpread, "every" to t.everyLabel(r.every), "per" to rp(perMonth(r)), "when" to whenYm)
                else t.s(R.string.rec_detail, "every" to t.everyLabel(r.every), "day" to if (r.day > 0) t.s(R.string.rec_onDay, "d" to t.ord(r.day)) else "", "when" to whenYm)
                Row(Modifier.fillMaxWidth().clickable { vm.sheet = Sheet.Rec(r.id, null) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(r.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Spacer(Modifier.width(8.dp))
                            if (!r.active) Pill(t.s(R.string.rec_paused), sc.danger.soft, sc.danger.ink)
                            else if (due) Pill(t.s(R.string.rec_dueNow), cs.primaryContainer, cs.onPrimaryContainer)
                        }
                        Muted(detail, size = 12)
                    }
                    Text(rp(r.amount), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.width(8.dp))
                    Icon(AppIcons.Edit, t.s(R.string.rec_edit, "x" to r.name), Modifier.size(18.dp), tint = cs.onSurfaceVariant)
                }
            }
            Gap(12.dp)
            PrimaryButton(t.s(R.string.rec_add), Modifier.fillMaxWidth()) { vm.sheet = Sheet.Rec(null, null) }
        }
    }
}

// ---------- History ----------

@Composable
fun HistoryScreen(vm: AppVM) {
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    val sc = LocalStateColors.current
    val curYm = vm.today.take(7)
    val today = dayOf(vm.today)
    val ym = vm.histYm
    val isCur = ym == curYm
    val days = daysIn(ym)
    val upto = if (isCur) today else if (ym > curYm) 0 else days
    val s = summary(vm.state, ym, upto)
    val minYm = (listOf(vm.state.start.take(7)) + vm.state.spend.map { it.date.take(7) }).min()
    fun stColor(m: Money) = when (m) { Money.Debt -> sc.debt.ink; Money.Danger -> sc.danger.ink; Money.Safe -> Color.Unspecified }
    Screen {
        AppCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MonthButton(AppIcons.Left, t.s(R.string.hist_prev), ym > minYm) { vm.histYm = idxYm(ymIdx(ym) - 1); vm.openDay = null }
                Text(t.monthName(ym), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                MonthButton(AppIcons.Right, t.s(R.string.hist_next), ym < curYm) { vm.histYm = idxYm(ymIdx(ym) + 1); vm.openDay = null }
            }
            Gap(10.dp)
            KV(t.s(R.string.hist_final), rp(if (s.firstDay == null) s.extraTotal else s.finalBudget))
            KV(t.s(R.string.hist_spentM), rp(s.spentMonth))
            if (s.extraTotal > 0) KV(t.s(R.string.m_extra), "+" + rp(s.extraTotal), sc.safe.ink)
            KV(if (isCur) t.s(R.string.hist_givenSoFar) else t.s(R.string.hist_givenTotal), rp(s.accrued), divider = false)
            val endColor = stColor(moneyState(s.available, s.daily)).takeIf { it != Color.Unspecified } ?: sc.safe.ink
            KV(if (isCur) t.s(R.string.hist_availToday) else t.s(R.string.hist_ended), rp(s.available), endColor, total = true)
        }
        AppCard {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                Label(t.s(R.string.hist_day), Modifier.weight(1f)); Label(t.s(R.string.hist_bal))
            }
            data class DayRow(val d: Int, val ds: String, val tracked: Boolean, val spent: Long, val give: Long, val bal: Long)
            val rows = mutableListOf<DayRow>()
            val first = s.firstDay
            if (first != null && upto >= 1) {
                var acc = 0L
                var spent = 0L
                for (d in 1..upto) {
                    val ds = "$ym-${pad(d)}"
                    val tracked = d >= first
                    val dsp = vm.state.spend.filter { it.date == ds }.sumOf { it.amount }
                    val give = s.dayDaily[d] + s.dayExtra[d]
                    acc += give; spent += dsp
                    if (!tracked && dsp == 0L && s.dayExtra[d] == 0L) continue
                    rows += DayRow(d, ds, tracked, dsp, give, acc - spent)
                }
            }
            if (rows.isEmpty()) Muted(t.s(R.string.hist_nothing), size = 14)
            rows.asReversed().forEachIndexed { i, r ->
                if (i > 0) HorizontalDivider(color = dividerLine())
                val open = vm.openDay == r.ds
                Row(Modifier.fillMaxWidth().clickable { vm.openDay = if (open) null else r.ds }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(52.dp)) {
                        Text("${r.d}", fontWeight = FontWeight.Bold, color = if (isCur && r.d == today) LocalAccentInk.current else cs.onSurface)
                        Muted(t.weekday(LocalDate.parse(r.ds)), size = 11)
                    }
                    Column(Modifier.weight(1f)) {
                        Muted((if (r.spent > 0) t.s(R.string.hist_spent, "x" to rp(r.spent)) else t.s(R.string.hist_none)) + if (r.tracked) "" else t.s(R.string.hist_before))
                        val w = if (r.give > 0) min(1f, r.spent.toFloat() / r.give) else if (r.spent > 0) 1f else 0f
                        Box(Modifier.padding(top = 5.dp).widthIn(max = 180.dp).fillMaxWidth().height(4.dp).clip(CircleShape).background(dividerLine())) {
                            Box(Modifier.fillMaxWidth(w).height(4.dp).background(if (r.spent > r.give) sc.debt.fill else sc.safe.fill))
                        }
                    }
                    Text(rp(r.bal), fontWeight = FontWeight.Bold, color = stColor(moneyState(r.bal, s.dayDaily[r.d], r.bal + r.spent)))
                }
                AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically()) {
                    Column(Modifier.padding(start = 62.dp, bottom = 10.dp)) {
                        val es = vm.state.spend.filter { it.date == r.ds }
                        val ins = vm.state.extra.filter { it.date == r.ds }
                        if (es.isEmpty() && ins.isEmpty()) Muted(t.s(R.string.hist_empty), size = 14)
                        es.forEach { SpendItem(vm, it) }
                        ins.forEach { ExtraItem(vm, it) }
                        Gap(6.dp)
                        GhostButton(t.s(R.string.hist_addOn), small = true) { vm.sheet = Sheet.Add(r.ds, "spend") }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthButton(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, enabled: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(controlFill()).border(1.dp, controlLine(), RoundedCornerShape(12.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, Modifier.size(20.dp), tint = cs.onSurface.copy(alpha = if (enabled) 1f else 0.3f)) }
}
