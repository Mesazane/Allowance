package com.allowance.budget.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.allowance.budget.AppVM
import com.allowance.budget.Ob
import com.allowance.budget.R
import com.allowance.budget.REC_PRESETS
import com.allowance.budget.Sheet
import com.allowance.budget.dayOf
import com.allowance.budget.idxYm
import com.allowance.budget.isSpread
import com.allowance.budget.nextYm
import com.allowance.budget.perMonth
import com.allowance.budget.presetName
import com.allowance.budget.rp
import com.allowance.budget.summary
import com.allowance.budget.ymIdx

@Composable
fun Onboarding(vm: AppVM, o: Ob) {
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    val steps = vm.obSteps()
    val i = o.i.coerceAtMost(steps.size - 1)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            if (i > 0) Text(
                t.s(R.string.ob_back), color = LocalAccentInk.current, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(CircleShape).clickable { vm.obBack() }.padding(vertical = 8.dp, horizontal = 4.dp),
            )
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                steps.indices.forEach { j ->
                    val w by animateDpAsState(if (j == i) 22.dp else 8.dp, label = "dot")
                    Box(Modifier.size(w, 8.dp).clip(CircleShape).background(if (j == i) cs.primary else dividerLine()))
                }
            }
        }
        AnimatedContent(
            targetState = i, modifier = Modifier.weight(1f),
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (fadeIn(tween(300)) + slideInHorizontally(tween(400)) { it / 12 * dir }) togetherWith fadeOut(tween(120))
            },
            label = "ob",
        ) { step ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) { ObStep(vm, o, steps[step]) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (steps[i]) {
                "welcome" -> {
                    PrimaryButton(t.s(R.string.ob_start), Modifier.fillMaxWidth()) { vm.obNext() }
                    GhostButton(t.s(R.string.ob_backup), Modifier.fillMaxWidth()) { vm.sheet = Sheet.Import }
                }
                "recurring" -> PrimaryButton(if (vm.state.recurring.isEmpty()) t.s(R.string.ob_skip) else t.s(R.string.next), Modifier.fillMaxWidth()) { vm.obNext() }
                "daily" -> PrimaryButton(t.s(R.string.ob_finish), Modifier.fillMaxWidth()) { vm.obFinish() }
                else -> PrimaryButton(t.s(R.string.next), Modifier.fillMaxWidth()) { vm.obNext() }
            }
        }
    }
}

@Composable
private fun Title(text: String) = Text(text, fontSize = 30.sp, lineHeight = 33.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)

@Composable
private fun ObStep(vm: AppVM, o: Ob, key: String) {
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    val ym = vm.today.take(7)
    val next = nextYm(ym)
    val curM = t.month(ym)
    val day = dayOf(vm.today)
    val nextM = t.month(next)
    when (key) {
        "lang" -> {
            Title(t.s(R.string.ob_langT))
            Muted(t.s(R.string.ob_langL), size = 15)
            OptionList(
                LANG_OPTIONS.map { Triple(if (it == null) t.s(R.string.ap_system) else langName(it), null, if (it == null) langName(phoneLang()) else null) },
                LANG_OPTIONS.indexOfFirst { sameLang(it, currentLang()) }.coerceAtLeast(0),
            ) { changeLang(LANG_OPTIONS[it]) }
        }
        "welcome" -> {
            Mark()
            Title("Allowance.")
            Muted(t.s(R.string.ob_welcomeLead), size = 15)
            listOf(R.string.ob_p1, R.string.ob_p2, R.string.ob_p3).forEach {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(LocalStateColors.current.safe.fill))
                    Spacer(Modifier.width(10.dp))
                    Text(t.s(it), fontSize = 15.sp)
                }
            }
        }
        "look" -> {
            Title(t.s(R.string.ob_lookT))
            Muted(t.s(R.string.ob_lookLApp), size = 15)
            Appearance(vm, language = false)
        }
        "budget" -> {
            Title(t.s(R.string.ob_budgetT))
            Muted(t.s(R.string.ob_budgetL), size = 15)
            MoneyField(t.s(R.string.amount), o.amount)
            EveryPicker(t, o.every, o.every.toString(), { o.every = it }) { txt -> txt.toIntOrNull()?.let { o.every = it.coerceIn(1, 60) } }
            val a = o.amount.value ?: 0
            if (a > 0) Text(t.perMonthText(a, o.every), color = LocalAccentInk.current, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        "recurring" -> {
            Title(t.s(R.string.ob_recT))
            Muted(t.s(R.string.ob_recL), size = 15)
            AppCard(padding = 14.dp) {
                if (vm.state.recurring.isEmpty()) Muted(t.s(R.string.ob_none), Modifier.padding(vertical = 8.dp), size = 14)
                vm.state.recurring.forEachIndexed { idx, r ->
                    if (idx > 0) HorizontalDivider(color = dividerLine())
                    Row(Modifier.fillMaxWidth().clickable { vm.sheet = Sheet.Rec(r.id, null) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, fontWeight = FontWeight.SemiBold)
                            Muted(t.everyLabel(r.every) + if (isSpread(r)) " · " + rp(perMonth(r)) + "/" + t.s(R.string.freq_1).lowercase(t.locale) else "", size = 12)
                        }
                        Text(rp(r.amount), fontWeight = FontWeight.Bold)
                        IconButton(onClick = { vm.sheet = Sheet.Rec(r.id, null) }) { Icon(AppIcons.Edit, null, Modifier.size(18.dp), tint = cs.onSurfaceVariant) }
                    }
                }
            }
            GhostButton(t.s(R.string.ob_addPay), Modifier.fillMaxWidth()) { vm.sheet = Sheet.Rec(null, null) }
            val unused = REC_PRESETS.withIndex().filter { (_, p) -> vm.state.recurring.none { it.name.trim().equals(t.presetName(p), ignoreCase = true) } }
            if (unused.isNotEmpty()) {
                Muted(t.s(R.string.ob_common))
                Chips { unused.forEach { (idx, p) -> Chip("+ " + t.presetName(p)) { vm.sheet = Sheet.Rec(null, idx) } } }
            }
        }
        "start" -> {
            Title(t.s(R.string.ob_whenT))
            if (day > 1) Muted(t.s(R.string.ob_startL, "d" to t.ord(day), "m" to curM), size = 15)
            if (day > 1) OptionCard(t.s(R.string.ob_fromToday), t.s(R.string.ob_fromTodayS, "m" to curM), o.mode == "today") { o.mode = "today" }
            OptionCard(t.s(R.string.ob_fromFirst, "date" to t.firstOf(ym)), t.s(if (day > 1) R.string.ob_fromFirstS else R.string.ob_fromFirstNow), o.mode == "first") { o.mode = "first" }
            OptionCard(t.s(R.string.ob_later), t.s(R.string.ob_laterS), o.mode == "later") { o.mode = "later" }
            if (o.mode == "later") {
                Text(t.s(R.string.ob_laterQ), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                val picked = vm.obYm(o)
                Chips { (1..12).map { idxYm(ymIdx(ym) + it) }.forEach { m -> Chip(t.shortMonth(m), m == picked) { o.startYm = m } } }
                Muted(t.s(R.string.ob_laterHint, "date" to t.fullDate("$picked-01")))
            }
            if (vm.obMidd(o)) {
                MoneyField(t.s(R.string.ob_leftQ, "m" to curM), o.left, t.s(R.string.ob_leftHint, "n" to nextM, "date" to t.firstOf(next)))
            }
        }
        "daily" -> {
            Title(t.s(R.string.ob_dailyT))
            Muted(t.s(R.string.ob_dailyL), size = 15)
            val tmp = vm.obTemp(o)
            val sNow = summary(tmp, vm.obYm(o), day)
            val sNext = summary(tmp, next, 1)
            val err = LocalStateColors.current.debt.ink
            if (vm.obMidd(o)) {
                MoneyField(t.s(R.string.ob_restOf, "m" to curM), o.dailyNow, t.s(R.string.ob_calcLeft, "x" to rp(sNow.finalBudget), "n" to sNow.trackDays))
                MoneyField(t.s(R.string.ob_from, "date" to t.firstOf(next)), o.dailyNext, t.s(R.string.ob_calc, "m" to rp(sNext.monthly), "r" to rp(sNext.recTotal), "d" to sNext.days))
                if (sNext.finalBudget <= 0) Muted(t.s(R.string.ob_tooMuch), color = err)
            } else {
                if (o.mode == "later" && vm.obFirstMonth()) Muted(t.s(R.string.ob_laterHint, "date" to t.fullDate(tmp.start)), size = 14)
                MoneyField(t.s(R.string.ob_perDay), o.dailyNow, t.s(R.string.ob_calc, "m" to rp(sNow.monthly), "r" to rp(sNow.recTotal), "d" to sNow.days))
                if (sNow.finalBudget <= 0) Muted(t.s(R.string.ob_tooMuch), color = err)
            }
        }
    }
}

/** The app mark: a ring that sweeps in, an "A" and a green dot. */
@Composable
private fun Mark() {
    val cs = MaterialTheme.colorScheme
    val dot = LocalStateColors.current.safe.fill
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(Unit) { sweep.animateTo(0.75f, tween(1200, 150)) }
    Canvas(Modifier.size(104.dp)) {
        val s = size.minDimension / 120f
        val r = 46f * s
        val sw = 14f * s
        val tl = Offset(center.x - r, center.y - r)
        drawCircle(cs.primaryContainer, r, style = Stroke(sw))
        drawArc(cs.primary, -90f, 360f * sweep.value, false, tl, Size(2 * r, 2 * r), style = Stroke(sw, cap = StrokeCap.Round))
        val a = Path().apply { moveTo(44f * s, 80f * s); lineTo(57f * s, 40f * s); lineTo(70f * s, 80f * s); moveTo(49f * s, 66f * s); lineTo(65f * s, 66f * s) }
        drawPath(a, cs.onSurface, style = Stroke(8f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(dot, 6f * s, Offset(81f * s, 76f * s))
    }
}
