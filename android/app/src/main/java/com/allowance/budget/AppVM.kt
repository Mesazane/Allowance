package com.allowance.budget

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.allowance.budget.widget.BudgetWidget
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** A money field's value. */
class MoneyInput(initial: Long?) {
    var value by mutableStateOf(initial)
    var error by mutableStateOf<String?>(null)
}

sealed interface Sheet {
    data class Add(val date: String?, val kind: String, val amount: Long? = null, val note: String = "") : Sheet
    data class Rec(val id: String?, val preset: Int?) : Sheet
    data object Import : Sheet
    data object Erase : Sheet
    data class Undo(val i: Int) : Sheet
}

class ToastMsg(val id: Long, val text: String, val actionLabel: String? = null, val action: (() -> Unit)? = null)

data class NoteAction(val label: String, val act: String)
data class Note(val id: String, val kind: String, val title: String, val body: String, val action: NoteAction? = null)

class Preset(val nameRes: Int?, val name: String?, val every: Int)
val REC_PRESETS = listOf(
    Preset(R.string.pre_kos, null, 1), Preset(R.string.pre_phone, null, 1), Preset(R.string.pre_internet, null, 1),
    Preset(null, "Spotify", 1), Preset(null, "Netflix", 1), Preset(null, "YouTube Premium", 1),
    Preset(R.string.pre_cloud, null, 1), Preset(R.string.pre_gym, null, 1), Preset(R.string.pre_ukt, null, 6),
)
fun Txt.presetName(p: Preset) = p.nameRes?.let { s(it) } ?: p.name!!

/** First-time setup, step by step. */
class Ob(i: Int, amount: Long?, every: Int, mode: String, left: Long?, startYm: String) {
    var i by mutableIntStateOf(i)
    var dir by mutableIntStateOf(1)
    val amount = MoneyInput(amount)
    var every by mutableIntStateOf(every)
    /** When to start: "today", "first" (the 1st of this month) or "later" (the 1st of [startYm]). */
    var mode by mutableStateOf(mode)
    var startYm by mutableStateOf(startYm)
    val left = MoneyInput(left)
    val dailyNow = MoneyInput(null)
    val dailyNext = MoneyInput(null)
    var recBasis: String? = null
}

class AppVM(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    var state by mutableStateOf(store.load()); private set
    var history by mutableStateOf(store.history()); private set
    var tab by mutableStateOf(state.tab.takeIf { it in listOf("today", "recurring", "history", "setup") } ?: "today")
    var today by mutableStateOf(todayStr()); private set
    var histYm by mutableStateOf(today.take(7))
    var openDay by mutableStateOf<String?>(null)
    var sheet by mutableStateOf<Sheet?>(null)
    var langPicker by mutableStateOf(false)
    var panelOpen by mutableStateOf(false)
    var toast by mutableStateOf<ToastMsg?>(null)
    var ob by mutableStateOf<Ob?>(null)
    var style by mutableStateOf(store.style); private set
    var colors by mutableStateOf(store.colors); private set
    var theme by mutableStateOf(store.theme); private set
    /** Bumped to replay the ring's entrance (new tab, restored data...). */
    var spinKey by mutableIntStateOf(0)
    var newId by mutableStateOf<String?>(null)
    lateinit var txt: Txt

    init { if (!state.setupDone) openOnboard() }

    /** Called when the app comes back to the front, so a new day starts on its own. */
    fun refreshDay() {
        val t = todayStr()
        if (t != today) { today = t; histYm = t.take(7) }
    }

    // ---- changing data ----
    private fun commit(label: String, f: (AppState) -> AppState) {
        store.checkpoint(label, state)
        state = f(state)
        store.save(state)
        history = store.history()
        BudgetWidget.updateAll(getApplication())
    }
    private fun quiet(f: (AppState) -> AppState) { state = f(state); store.save(state); BudgetWidget.updateAll(getApplication()) }

    fun showToast(text: String, label: String? = null, action: (() -> Unit)? = null) {
        toast = ToastMsg(System.nanoTime(), text, label, action)
    }

    fun go(t: String) {
        if (t != tab) spinKey++
        tab = t; openDay = null
        quiet { it.copy(tab = t) }
    }

    fun changeStyle(v: String) { style = v; store.style = v }
    fun changeColors(v: String) { if (v == colors) return; colors = v; store.colors = v; BudgetWidget.updateAll(getApplication()) }

    /** Light, dark, full black or follow the phone. Android redraws the screen in the new mode (the data stays put). */
    fun changeTheme(v: String) {
        theme = v; store.theme = v
        BudgetWidget.updateAll(getApplication())
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(nightMode(v))
    }

    fun addSpend(date: String, amount: Long, note: String) {
        val id = uid()
        commit(txt.s(R.string.cp_addedSpend, "x" to rp(amount)) + noteSuffix(note)) { it.copy(spend = it.spend + Spend(id, date, amount, note)) }
        newId = id
        sheet = null
        showToast(txt.s(R.string.toast_added, "x" to rp(amount)))
    }

    fun addExtra(date: String, amount: Long, note: String, mode: String) {
        val id = uid()
        commit(txt.s(R.string.cp_addedIn, "x" to rp(amount)) + noteSuffix(note)) { it.copy(extra = it.extra + Extra(id, date, amount, note, mode)) }
        newId = id
        sheet = null
        showToast(
            if (mode == "spread") txt.s(R.string.toast_spread, "x" to rp(amount))
            else if (date == today) txt.s(R.string.toast_addedToday, "x" to rp(amount))
            else txt.s(R.string.toast_added, "x" to rp(amount)),
        )
    }

    /**
     * From a shortcut, an assistant or a routine (see MainActivity): opens the add sheet filled in with
     * whatever came along, for you to check and save. [text] is a sentence like "25 ribu makan siang".
     */
    fun openAdd(kind: String?, amount: Long?, note: String?, text: String?, date: String?) {
        if (ob != null || !state.setupDone) return
        val h = text?.takeIf { it.isNotBlank() }?.let { Phrase.parse(it) }
        val day = date?.takeIf { runCatching { LocalDate.parse(it) }.isSuccess && it <= today }
            ?: h?.daysAgo?.takeIf { it > 0 }?.let { LocalDate.parse(today).minusDays(it.toLong()).toString() }
        sheet = Sheet.Add(
            date = day, kind = kind?.takeIf { it == "spend" || it == "in" } ?: h?.kind ?: "spend",
            amount = amount?.takeIf { it > 0 } ?: h?.amount, note = (note ?: h?.note ?: "").take(60),
        )
        panelOpen = false; langPicker = false; openDay = null
    }

    fun deleteSpend(id: String) {
        val e = state.spend.find { it.id == id } ?: return
        commit(txt.s(R.string.cp_deletedSpend, "x" to rp(e.amount)) + noteSuffix(e.note)) { s -> s.copy(spend = s.spend.filter { it.id != id }) }
        showToast(txt.s(R.string.toast_deleted, "x" to rp(e.amount)), txt.s(R.string.undo)) { quiet { it.copy(spend = it.spend + e) } }
    }

    fun deleteExtra(id: String) {
        val e = state.extra.find { it.id == id } ?: return
        commit(txt.s(R.string.cp_deletedIn, "x" to rp(e.amount)) + noteSuffix(e.note)) { s -> s.copy(extra = s.extra.filter { it.id != id }) }
        showToast(txt.s(R.string.toast_deleted, "x" to rp(e.amount)), txt.s(R.string.undo)) { quiet { it.copy(extra = it.extra + e) } }
    }

    fun saveRec(existing: Recurring?, r: Recurring) {
        commit(if (existing != null) txt.s(R.string.cp_edited, "x" to r.name) else txt.s(R.string.cp_added, "x" to r.name)) { s ->
            s.copy(recurring = if (existing != null) s.recurring.map { if (it.id == existing.id) r.copy(id = existing.id) else it } else s.recurring + r)
        }
        sheet = null
    }

    fun deleteRec(id: String) {
        val r = state.recurring.find { it.id == id } ?: return
        commit(txt.s(R.string.cp_deleted, "x" to r.name)) { s -> s.copy(recurring = s.recurring.filter { it.id != id }) }
        sheet = null
        showToast(txt.s(R.string.toast_deleted, "x" to r.name), txt.s(R.string.undo)) { quiet { it.copy(recurring = it.recurring + r) } }
    }

    /** Setup screen "Save". */
    fun saveBudget(amount: Long, every: Int, daily: Long, dailyNext: Long?, start: String?, startLeft: Long?, firstMonthEdited: Boolean) {
        val ym = maxOf(today.take(7), state.start.take(7)) // the first month, when that's still ahead
        val next = nextYm(ym)
        val wasMid = summary(state, ym, 1).midStart
        commit(txt.s(R.string.cp_budget)) { s0 ->
            val months = s0.months.filterKeys { it <= ym }.toMutableMap()
            months[ym] = MonthCfg(amount, every, daily)
            if (wasMid && dailyNext != null) months[next] = MonthCfg(amount, every, dailyNext)
            // A new daily budget counts from today; days that already happened keep theirs.
            var s = setDailyFrom(s0.copy(months = months), today, daily)
            if (wasMid && dailyNext != null) s = setDailyFrom(s, "$next-01", dailyNext)
            if (firstMonthEdited && start != null) s = s.copy(start = start, startLeft = if (dayOf(start) > 1) startLeft else null)
            s
        }
        showToast(txt.s(R.string.toast_saved))
    }

    fun restore(json: String): Boolean {
        val o = runCatching { AppState.fromJson(JSONObject(json.trim())) }.getOrNull() ?: return false
        commit(txt.s(R.string.cp_restored)) { o.copy(setupDone = true) }
        sheet = null; ob = null; tab = "today"; spinKey++
        showToast(txt.s(R.string.toast_restored))
        return true
    }

    fun eraseAll() {
        commit(txt.s(R.string.cp_erased)) { AppState.seed(today) }
        sheet = null; tab = "today"
        openOnboard()
    }

    fun backupText(): String = state.toJson().toString()
    fun markBackedUp() { quiet { it.copy(lastBackup = today) } }

    fun undoTo(i: Int) {
        val c = history.getOrNull(i) ?: return
        val data = runCatching { AppState.fromJson(JSONObject(c.data)) }.getOrNull() ?: return
        commit(txt.s(R.string.cp_undid, "x" to c.label)) { cur -> data.copy(tab = cur.tab, seen = cur.seen) }
        sheet = null; spinKey++
        showToast(txt.s(R.string.toast_back, "x" to c.label))
    }

    // ---- notifications (the bell) ----
    fun notes(): List<Note> {
        val t = txt
        val ym = today.take(7)
        val next = nextYm(ym)
        val s = summary(state, ym, dayOf(today))
        val spentToday = state.spend.filter { it.date == today }.sumOf { it.amount }
        val pot = s.available + spentToday
        val st = if (s.accDays > 0) moneyState(s.available, s.daily, pot) else Money.Safe
        val out = mutableListOf<Note>()
        when (st) {
            Money.Debt -> out += Note("debt-$today", "debt", t.s(R.string.n_debtT, "x" to rp(-s.available)), t.s(R.string.n_debtB, "d" to rp(s.daily), "l" to rp(s.available + s.daily)))
            Money.Danger -> out += Note("low-$today", "danger", t.s(R.string.n_lowT), t.s(R.string.n_lowB, "a" to rp(s.available), "p" to rp(pot)))
            Money.Safe -> {}
        }
        if (s.overPlan && s.daily > 0) out += Note(
            "plan-$ym-${s.daily}-${s.finalBudget}", "danger", t.s(R.string.n_planT),
            t.s(R.string.n_planB, "d" to rp(s.daily), "t" to rp(s.plannedTotal), "o" to rp(s.plannedTotal - s.finalBudget), "r" to rp(s.recommended)),
            NoteAction(t.s(R.string.n_change), "go-setup"),
        )
        val waiting = state.start.take(7) > ym // starts in a later month: nothing is taken out yet
        if (!waiting && !s.midStart && s.recs.isNotEmpty()) {
            val parts = s.recs.joinToString(", ") { it.r.name + " " + rp(it.charge) + if (isSpread(it.r)) t.s(R.string.n_setAside) else "" }
            out += Note("month-$ym-${s.recTotal}", "info", t.s(R.string.n_monthT, "x" to rp(s.recTotal), "m" to t.month(ym)), t.s(R.string.n_monthB, "list" to parts))
        }
        for (r in state.recurring) {
            if (waiting || !r.active || r.every == 1) continue
            if (dueIn(r, ym)) out += Note(
                "due-${r.id}-$ym", "info", t.s(R.string.n_dueT, "x" to r.name),
                if (isSpread(r)) t.s(R.string.n_dueSpread, "a" to rp(r.amount), "billed" to if (r.day > 1) t.s(R.string.n_billedOn, "d" to t.ord(r.day)) else "", "p" to rp(perMonth(r)))
                else t.s(R.string.n_dueAll, "a" to rp(r.amount), "bills" to if (r.day > 1) t.s(R.string.n_billsOn, "d" to t.ord(r.day)) else ""),
            )
            else if (dueIn(r, next)) out += Note(
                "soon-${r.id}-$next", "info", t.s(R.string.n_soonT, "x" to r.name),
                t.s(R.string.n_soonB, "a" to rp(r.amount), "m" to t.month(next), "rest" to if (isSpread(r)) t.s(R.string.n_soonSpread) else t.s(R.string.n_soonAll, "m" to t.month(next))),
            )
        }
        // Backup reminder every two weeks once there's something worth keeping.
        val dayNo = LocalDate.parse(today).toEpochDay()
        val lastNo = state.lastBackup?.let { runCatching { LocalDate.parse(it).toEpochDay() }.getOrNull() }
        if (state.spend.size >= 5 && (lastNo == null || dayNo - lastNo >= 14)) out += Note(
            "backup-${dayNo / 14}", "info", t.s(R.string.n_backupT),
            if (lastNo == null) t.s(R.string.n_backupNever) else t.s(R.string.n_backupAgo, "n" to dayNo - lastNo),
            NoteAction(t.s(R.string.data_copy), "copy-backup"),
        )
        return out
    }

    fun unseenCount(): Int { val seen = state.seen.toSet(); return notes().count { it.id !in seen } }

    fun openPanel() {
        toast = null
        panelOpen = true
        // Opening the panel counts as reading them. Keep the list from growing forever.
        val ids = notes().map { it.id }
        quiet { it.copy(seen = (it.seen.filter { id -> id in ids } + ids).distinct()) }
    }

    // ---- first-time setup ----
    fun openOnboard() {
        val ym = today.take(7)
        val day = dayOf(today)
        val cfg = settingsFor(state, ym)
        val again = state.setupDone
        ob = Ob(
            i = if (again) obSteps().indexOf("budget") else 0,
            amount = if (again) (cfg.amount ?: monthlyOf(cfg)) else null,
            every = cfg.every,
            mode = if (again && state.start.take(7) > ym) "later" else if (day > 1 && (!again || state.startLeft != null)) "today" else "first",
            left = state.startLeft,
            startYm = maxOf(state.start.take(7), nextYm(ym)),
        )
        panelOpen = false
    }

    fun obFirstMonth() = !state.setupDone || state.start.take(7) >= today.take(7)
    fun obMidd(o: Ob) = obFirstMonth() && dayOf(today) > 1 && o.mode == "today"
    /** The month the new budget starts in: this one, or the later one picked. */
    fun obYm(o: Ob): String = today.take(7).let { if (obFirstMonth() && o.mode == "later") maxOf(o.startYm, nextYm(it)) else it }
    fun obSteps(): List<String> = listOfNotNull("lang", "welcome", "look", "budget", "recurring", "start".takeIf { obFirstMonth() }, "daily")

    fun obTemp(o: Ob): AppState {
        val ym = obYm(o)
        val midd = obMidd(o)
        return state.copy(
            start = if (midd) today else if (obFirstMonth()) "$ym-01" else state.start,
            startLeft = if (midd) (o.left.value ?: 0) else null,
            months = mapOf(ym to MonthCfg(o.amount.value ?: 0, o.every, 0)),
        )
    }

    fun obNext(): Boolean {
        val o = ob ?: return false
        val steps = obSteps()
        when (steps[o.i]) {
            "budget" -> if ((o.amount.value ?: 0) <= 0) { o.amount.error = txt.s(R.string.ob_errAmt); return false }
            "start" -> if (obMidd(o) && o.left.value == null) { o.left.error = txt.s(R.string.ob_errLeft); return false }
        }
        o.i = (o.i + 1).coerceAtMost(steps.size - 1); o.dir = 1
        if (steps[o.i] == "daily") {
            // Fill in what fits the budget, unless nothing changed since we last did.
            val basis = listOf(o.amount.value, o.every, o.mode, obYm(o), o.left.value, state.recurring.hashCode()).joinToString("|")
            if (basis != o.recBasis || o.dailyNow.value == null) {
                val tmp = obTemp(o)
                o.dailyNow.value = summary(tmp, obYm(o), dayOf(today)).recommended
                o.dailyNext.value = summary(tmp, nextYm(obYm(o)), 1).recommended
                o.recBasis = basis
            }
        }
        return true
    }

    fun obBack() { val o = ob ?: return; o.i = (o.i - 1).coerceAtLeast(0); o.dir = -1 }

    fun obFinish() {
        val o = ob ?: return
        val ym = obYm(o)
        val next = nextYm(ym)
        val midd = obMidd(o)
        val first = obFirstMonth()
        val again = state.setupDone
        commit(if (again) txt.s(R.string.cp_again) else txt.s(R.string.cp_finished)) { s0 ->
            var s = s0
            if (first) s = s.copy(start = if (midd) today else "$ym-01", startLeft = if (midd) (o.left.value ?: 0) else null)
            val months = s.months.filterKeys { it < today.take(7) }.toMutableMap()
            months[ym] = MonthCfg(o.amount.value ?: 0, o.every, o.dailyNow.value ?: 0)
            if (midd) months[next] = MonthCfg(o.amount.value ?: 0, o.every, o.dailyNext.value ?: 0)
            s = setDailyFrom(s.copy(months = months), if (first) s.start else today, o.dailyNow.value ?: 0)
            if (midd) s = setDailyFrom(s, "$next-01", o.dailyNext.value ?: 0)
            s.copy(setupDone = true)
        }
        ob = null
        tab = "today"; spinKey++
        quiet { it.copy(tab = "today") }
        showToast(if (again) txt.s(R.string.toast_updated) else txt.s(R.string.toast_allSet))
    }

    /** Text for "3 days ago" style times in Recent changes. */
    fun whenText(ms: Long): String {
        val dt = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault())
        val hm = pad(dt.hour) + ":" + pad(dt.minute)
        val diff = ChronoUnit.DAYS.between(dt.toLocalDate(), LocalDate.now())
        return when (diff) {
            0L -> txt.s(R.string.rc_today, "t" to hm)
            1L -> txt.s(R.string.rc_yest, "t" to hm)
            else -> "${dt.dayOfMonth} ${txt.month(dt.monthValue).take(3)}, $hm"
        }
    }
}
