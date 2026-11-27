package com.allowance.budget

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.max
import kotlin.math.min

// The budget rules, ported line for line from the web version (www/index.html, the /*LOGIC*/ block).
// Keep both in step: the same data must give the same numbers in both apps.

fun pad(n: Int) = n.toString().padStart(2, '0')
fun ymIdx(ym: String): Int = ym.substring(0, 4).toInt() * 12 + (ym.substring(5, 7).toInt() - 1)
fun idxYm(i: Int): String = "${Math.floorDiv(i, 12)}-${pad(Math.floorMod(i, 12) + 1)}"
fun daysIn(ym: String): Int = YearMonth.of(ym.substring(0, 4).toInt(), ym.substring(5, 7).toInt()).lengthOfMonth()
fun dayOf(date: String) = date.substring(8, 10).toInt()
fun todayStr(): String = LocalDate.now().toString()
fun nextYm(ym: String) = idxYm(ymIdx(ym) + 1)

fun settingsFor(st: AppState, ym: String): MonthCfg {
    st.months[ym]?.let { return it }
    val keys = st.months.keys.sorted()
    var best: String? = null
    for (k in keys) if (k <= ym) best = k
    if (best == null) best = keys.firstOrNull()
    return best?.let { st.months[it] } ?: MonthCfg(0, 1, 0)
}

// Budget can arrive every 1-60 months (monthly, per semester, per year...). It's split evenly into months.
fun monthlyOf(s: MonthCfg): Long = if (s.amount != null) Math.floorDiv(s.amount, s.every.coerceAtLeast(1).toLong()) else (s.monthly ?: 0)

fun dueIn(r: Recurring, ym: String): Boolean {
    if (!r.active) return false
    val d = ymIdx(ym) - ymIdx(r.start)
    return d >= 0 && d % r.every == 0
}

fun nextDueAfter(r: Recurring, ym: String): String {
    val s = ymIdx(r.start)
    val from = ymIdx(ym) + 1
    if (from <= s) return r.start
    val k = ((from - s) + r.every - 1) / r.every * r.every
    return idxYm(s + k)
}

fun isSpread(r: Recurring) = r.every > 1 && r.spread
fun perMonth(r: Recurring): Long = (r.amount + r.every - 1) / r.every

// What a recurring payment takes out of month `ym`: the full amount in each month it's due, or, spread out,
// amount ÷ every in each month from (start − every + 1) on, so the money is set aside before the bill arrives.
fun recChargeIn(r: Recurring, ym: String): Long {
    if (!r.active) return 0
    if (isSpread(r)) return if (ymIdx(ym) >= ymIdx(r.start) - r.every + 1) perMonth(r) else 0
    return if (dueIn(r, ym)) r.amount else 0
}

fun recommendedDaily(finalBudget: Long, days: Int): Long =
    if (finalBudget > 0 && days > 0) finalBudget / days / 1000 * 1000 else 0

// Daily budget as a timeline: each change applies from its date onward, so past days never change.
fun dailyAt(st: AppState, date: String): Long {
    var v: Long? = null
    for (e in st.dailyLog) { if (e.from <= date) v = e.daily else break }
    return v ?: settingsFor(st, date.take(7)).daily
}

fun setDailyFrom(st: AppState, from: String, daily: Long): AppState {
    if (st.dailyLog.isNotEmpty() && dailyAt(st, from) == daily && st.dailyLog.all { it.from <= from }) return st
    val log = (st.dailyLog.filter { it.from < from } + DailyEntry(from, daily)).sortedBy { it.from }
    return st.copy(dailyLog = log)
}

// Extra money: 'today' lands on its date; 'spread' is shared over the rest of that month,
// with any rupiah left over from dividing added to the first day.
fun extraOnDay(e: Extra, ym: String, d: Int): Long {
    if (e.date.take(7) != ym) return 0
    val ed = dayOf(e.date)
    if (e.mode != "spread") return if (d == ed) e.amount else 0
    if (d < ed) return 0
    val n = daysIn(ym) - ed + 1
    val per = Math.floorDiv(e.amount, n.toLong())
    return per + if (d == ed) e.amount - per * n else 0
}

data class RecCharge(val r: Recurring, val charge: Long)

data class Summary(
    val ym: String, val days: Int, val monthly: Long, val amount: Long?, val every: Int, val midStart: Boolean,
    val recs: List<RecCharge>, val recTotal: Long, val daily: Long, val todayExtra: Long,
    val dayDaily: LongArray, val dayExtra: LongArray, val extras: List<Extra>, val extraTotal: Long, val extraTo: Long,
    val baseFinal: Long, val finalBudget: Long, val recommended: Long, val firstDay: Int?, val accDays: Int,
    val trackDays: Int, val accrued: Long, val spentTo: Long, val spentMonth: Long, val available: Long,
    val leftInMonth: Long, val plannedTotal: Long, val overPlan: Boolean,
)

// Summary of month `ym` counted through day `upto` (inclusive).
fun summary(st: AppState, ym: String, upto: Int): Summary {
    val s = settingsFor(st, ym)
    val days = daysIn(ym)
    val startYm = st.start.take(7)
    val startDay = dayOf(st.start)
    val firstDay: Int? = if (ym < startYm) null else if (ym == startYm) startDay else 1
    val last = min(max(upto, 0), days)
    val accDays = if (firstDay == null) 0 else max(0, last - firstDay + 1)
    val trackDays = if (firstDay == null) 0 else days - firstDay + 1
    // Joined mid-month and said how much was left: that amount is the whole budget for the rest of the month,
    // and recurring payments start next month.
    val midStart = ym == startYm && startDay > 1 && st.startLeft != null
    val recs = if (midStart) emptyList() else st.recurring.map { RecCharge(it, recChargeIn(it, ym)) }.filter { it.charge > 0 }
    val recTotal = recs.sumOf { it.charge }
    val monthly = if (midStart) st.startLeft!! else monthlyOf(s)
    val baseFinal = monthly - recTotal
    val extras = st.extra.filter { it.date.take(7) == ym }
    val extraTotal = extras.sumOf { it.amount }
    val finalBudget = baseFinal + extraTotal
    val dayDaily = LongArray(days + 1)
    val dayExtra = LongArray(days + 1)
    var plannedTotal = 0L
    for (d in 1..days) {
        val dd = if (firstDay != null && d >= firstDay) dailyAt(st, "$ym-${pad(d)}") else 0
        dayDaily[d] = dd; plannedTotal += dd
        dayExtra[d] = extras.sumOf { extraOnDay(it, ym, d) }
    }
    var accrued = 0L
    var extraTo = 0L
    for (d in 1..last) { accrued += dayDaily[d] + dayExtra[d]; extraTo += dayExtra[d] }
    val entries = st.spend.filter { it.date.take(7) == ym }
    val spentTo = entries.filter { dayOf(it.date) <= upto }.sumOf { it.amount }
    val spentMonth = entries.sumOf { it.amount }
    val ref = min(max(last, firstDay ?: 1), days)
    return Summary(
        ym = ym, days = days, monthly = monthly, amount = s.amount, every = s.every, midStart = midStart,
        recs = recs, recTotal = recTotal, daily = dailyAt(st, "$ym-${pad(ref)}"), todayExtra = dayExtra[ref],
        dayDaily = dayDaily, dayExtra = dayExtra, extras = extras, extraTotal = extraTotal, extraTo = extraTo,
        baseFinal = baseFinal, finalBudget = finalBudget,
        recommended = recommendedDaily(baseFinal, if (midStart) trackDays else days),
        firstDay = firstDay, accDays = accDays, trackDays = trackDays, accrued = accrued, spentTo = spentTo,
        spentMonth = spentMonth, available = accrued - spentTo, leftInMonth = finalBudget - spentMonth,
        plannedTotal = plannedTotal, overPlan = plannedTotal > baseFinal,
    )
}

enum class Money { Safe, Danger, Debt }

// Today's money ("pot") = what was left at the start of the day: carried over + today's allowance.
// Debt: below zero. Danger: less than a third of today's money left, or less than a third of a day's budget.
fun moneyState(available: Long, daily: Long, pot: Long? = null): Money {
    if (available < 0) return Money.Debt
    val base = max(daily, pot ?: daily)
    if (available * 3 < base) return Money.Danger
    return Money.Safe
}
