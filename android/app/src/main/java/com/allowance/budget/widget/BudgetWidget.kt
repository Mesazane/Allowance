package com.allowance.budget.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import com.allowance.budget.MainActivity
import com.allowance.budget.Money
import com.allowance.budget.R
import com.allowance.budget.Store
import com.allowance.budget.Txt
import com.allowance.budget.dayOf
import com.allowance.budget.moneyState
import com.allowance.budget.rp
import com.allowance.budget.summary
import com.allowance.budget.todayStr
import com.allowance.budget.ui.appColorScheme
import com.allowance.budget.ui.stateColors
import java.util.Calendar
import kotlin.math.min

/**
 * Home screen widgets: today's ring (outside) and the month's ring (inside), worked out from the saved data
 * with the same rules as the Today screen. They redraw when the app saves, about every 30 minutes, and just
 * after midnight, so a new day's money shows without opening the app.
 */
abstract class BudgetWidget : AppWidgetProvider() {
    protected abstract val wide: Boolean

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        for (id in ids) mgr.updateAppWidget(id, build(ctx, wide))
        scheduleMidnight(ctx)
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        if (intent.action in listOf(ACTION_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_DATE_CHANGED)) {
            updateAll(ctx)
        }
    }

    companion object {
        private const val ACTION_TICK = "com.allowance.budget.WIDGET_TICK"

        /** Redraws every Allowance. widget on the home screen. */
        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val small = mgr.getAppWidgetIds(ComponentName(ctx, SmallWidget::class.java))
            val wide = mgr.getAppWidgetIds(ComponentName(ctx, WideWidget::class.java))
            if (small.isEmpty() && wide.isEmpty()) return
            for (id in small) mgr.updateAppWidget(id, build(ctx, false))
            for (id in wide) mgr.updateAppWidget(id, build(ctx, true))
            scheduleMidnight(ctx)
        }

        /** Wake up a minute after midnight to show the new day. */
        private fun scheduleMidnight(ctx: Context) {
            val am = ctx.getSystemService(AlarmManager::class.java) ?: return
            val i = Intent(ctx, SmallWidget::class.java).setAction(ACTION_TICK)
            val pi = PendingIntent.getBroadcast(ctx, 7, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val c = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 1); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            am.setAndAllowWhileIdle(AlarmManager.RTC, c.timeInMillis, pi)
        }

        /**
         * The widget's colours in one mode, from the same colour scheme as the app (Setup > Appearance > Colors):
         * Adaptive colors (Material You), a colour theme, or a custom colour.
         */
        private class Palette(val night: Boolean, scheme: ColorScheme, black: Boolean) {
            val bg = (if (black) scheme.surface else scheme.surfaceContainerLow).toArgb()
            val ink = scheme.onSurface.toArgb()
            val muted = scheme.onSurfaceVariant.toArgb()
            val line = scheme.surfaceVariant.toArgb()
            val accent = scheme.primary.toArgb()
            val onAccent = scheme.onPrimary.toArgb()
            val money = stateColors(night)

            /** Ring fill, ring background and text colour for a money state (none: before setup). */
            fun look(st: Money?): Look = if (st == null) Look(accent, line, muted)
            else money.of(st).let { Look(it.fill.toArgb(), it.soft.toArgb(), it.ink.toArgb()) }
        }

        private class Look(val fill: Int, val soft: Int, val ink: Int)

        private fun isNight(ctx: Context) =
            ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

        /** Sets a colour that follows light/dark: Android 12+ switches it by itself, older phones get the current one. */
        private fun color(ctx: Context, v: RemoteViews, id: Int, method: String, day: Int, night: Int) {
            if (Build.VERSION.SDK_INT >= 31) v.setColorInt(id, method, day, night)
            else v.setInt(id, method, if (isNight(ctx)) night else day)
        }

        /** The app's own language (Setup > Language), which a widget doesn't get by itself on Android 12 and older. */
        private fun inAppLanguage(ctx: Context): Context {
            val locales = AppCompatDelegate.getApplicationLocales()
            if (locales.isEmpty || Build.VERSION.SDK_INT >= 33) return ctx
            val conf = Configuration(ctx.resources.configuration)
            conf.setLocales(android.os.LocaleList.forLanguageTags(locales.toLanguageTags()))
            return ctx.createConfigurationContext(conf)
        }

        private fun build(appCtx: Context, wide: Boolean): RemoteViews {
            val ctx = inAppLanguage(appCtx)
            val t = Txt(ctx)
            val v = RemoteViews(appCtx.packageName, if (wide) R.layout.widget_wide else R.layout.widget_small)

            val store = Store(appCtx)
            val state = store.load()
            val td = todayStr()
            val s = if (state.setupDone) summary(state, td.take(7), dayOf(td)) else null

            // Same numbers as the Today screen (ui/Screens.kt TodayScreen).
            var st: Money? = null
            val waiting = state.start.take(7) > td.take(7) // starts in a later month
            var ring = 0f
            var mRing = 0f
            val mOver = s != null && s.leftInMonth < 0
            if (s != null) {
                val spentToday = state.spend.filter { it.date == td }.sumOf { it.amount }
                val pot = s.available + spentToday
                st = if (s.accDays == 0) Money.Safe else moneyState(s.available, s.daily, pot)
                ring = if (st == Money.Debt) (if (s.daily > 0) min(1f, -s.available.toFloat() / s.daily) else 1f)
                else if (pot > 0) s.available.toFloat() / pot else 0f
                mRing = if (waiting) 0f else if (s.leftInMonth < 0) 1f else if (s.finalBudget > 0) s.leftInMonth.toFloat() / s.finalBudget else 0f
            }
            val label = when (st) {
                Money.Debt -> t.s(R.string.st_debt)
                Money.Danger -> t.s(R.string.st_danger)
                Money.Safe -> t.s(R.string.st_safe)
                null -> ""
            }

            // A light and a dark version, which Android swaps by itself when the phone's mode changes.
            // With Theme set to Light or Dark in the app, both are that one, like the app.
            val colors = store.colors
            val forced = when (store.theme) { "light" -> false; "dark", "black" -> true; else -> null }
            val black = store.theme == "black"
            val dayP = (forced ?: false).let { Palette(it, appColorScheme(appCtx, colors, it, black), black) }
            val nightP = (forced ?: true).let { Palette(it, appColorScheme(appCtx, colors, it, black), black) }
            val day = dayP.look(st)
            val dark = nightP.look(st)
            val debt = st == Money.Debt
            val amount = if (s == null) t.s(R.string.widget_open) else rp(s.available)
            val month = when {
                s == null -> t.s(R.string.widget_openHint)
                mOver -> t.s(R.string.legend_monthOver, "x" to rp(-s.leftInMonth))
                waiting -> t.s(R.string.today_notStarted, "date" to t.fullDate(state.start))
                else -> t.s(R.string.widget_monthLeft, "x" to rp(s.leftInMonth))
            }

            color(ctx, v, R.id.w_bg, "setColorFilter", dayP.bg, nightP.bg)
            if (wide) {
                v.setImageViewBitmap(R.id.w_rings, rings(256, dayP, day, ring, mRing, mOver))
                v.setImageViewBitmap(R.id.w_rings_dark, rings(256, nightP, dark, ring, mRing, mOver))
                v.setTextViewText(R.id.w_label, if (s == null) t.s(R.string.app_name) else t.s(R.string.today_available))
                color(ctx, v, R.id.w_label, "setTextColor", dayP.muted, nightP.muted)
                v.setTextViewText(R.id.w_amount, amount)
                color(ctx, v, R.id.w_amount, "setTextColor", if (debt) day.ink else dayP.ink, if (debt) dark.ink else nightP.ink)
                v.setTextViewText(R.id.w_status, if (label.isEmpty()) "" else "● $label")
                color(ctx, v, R.id.w_status, "setTextColor", day.ink, dark.ink)
                v.setTextViewText(R.id.w_month, month)
                color(ctx, v, R.id.w_month, "setTextColor",
                    if (mOver) dayP.money.debt.ink.toArgb() else dayP.muted, if (mOver) nightP.money.debt.ink.toArgb() else nightP.muted)
                color(ctx, v, R.id.w_add_bg, "setColorFilter", dayP.accent, nightP.accent)
                color(ctx, v, R.id.w_add_plus, "setColorFilter", dayP.onAccent, nightP.onAccent)
                val add = Intent(Intent.ACTION_VIEW, Uri.parse("allowance://add?type=spend"))
                    .setPackage(appCtx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                v.setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(appCtx, 2, add, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            } else {
                val todayWord = t.s(R.string.legend_today).uppercase(t.locale)
                v.setImageViewBitmap(R.id.w_rings, rings(360, dayP, day, ring, mRing, mOver, amount, label, todayWord, if (debt) day.ink else dayP.ink, day.ink))
                v.setImageViewBitmap(R.id.w_rings_dark, rings(360, nightP, dark, ring, mRing, mOver, amount, label, todayWord, if (debt) dark.ink else nightP.ink, dark.ink))
            }

            val open = Intent(appCtx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(appCtx, 1, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            return v
        }

        /** Draws both rings (and, for the small widget, the amount and state inside them). */
        private fun rings(
            size: Int, pal: Palette, look: Look, ring: Float, mRing: Float, mOver: Boolean,
            amount: String? = null, status: String? = null, todayWord: String? = null, amountColor: Int = 0, statusColor: Int = 0,
        ): Bitmap {
            val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val cv = Canvas(b)
            val s = size.toFloat()
            val mid = s / 2f
            val w1 = s * 0.085f
            val w2 = s * 0.038f
            val gap = s * 0.04f
            val r1 = mid - w1 / 2f - 1f
            val r2 = r1 - w1 / 2f - gap - w2 / 2f
            val o1 = RectF(mid - r1, mid - r1, mid + r1, mid + r1)
            val o2 = RectF(mid - r2, mid - r2, mid + r2, mid + r2)

            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = w1 }
            p.color = look.soft
            cv.drawArc(o1, 0f, 360f, false, p)
            if (ring > 0.005f) { p.color = look.fill; cv.drawArc(o1, -90f, 360f * min(1f, ring), false, p) }
            p.strokeWidth = w2
            p.color = pal.line
            cv.drawArc(o2, 0f, 360f, false, p)
            if (mRing > 0.005f) {
                p.color = if (mOver) pal.money.debt.fill.toArgb() else pal.accent
                cv.drawArc(o2, -90f, 360f * min(1f, mRing), false, p)
            }

            if (amount != null) {
                val maxW = (r2 - w2) * 2f * 0.86f
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                var ts = s * 0.135f
                tp.textSize = ts
                while (tp.measureText(amount) > maxW && ts > 10) { ts -= 1f; tp.textSize = ts }
                tp.color = amountColor
                val base = mid + ts * 0.35f
                cv.drawText(amount, mid, base, tp)

                val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = s * 0.052f; letterSpacing = 0.08f; color = pal.muted
                }
                if (!status.isNullOrEmpty() && todayWord != null) cv.drawText(todayWord, mid, base - ts - s * 0.02f, lp)
                if (!status.isNullOrEmpty()) {
                    lp.letterSpacing = 0f; lp.textSize = s * 0.058f; lp.color = statusColor
                    cv.drawText("● $status", mid, base + s * 0.1f, lp)
                }
            }
            return b
        }
    }
}

/** 2×2: the two rings with today's amount inside. */
class SmallWidget : BudgetWidget() { override val wide = false }

/** 4×2: the rings, today's amount, the month, and a + button for Add spending. */
class WideWidget : BudgetWidget() { override val wide = true }
