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

        // The Latte palette from ui/Theme.kt: light, dark.
        private class Pair2(val day: Int, val night: Int) { fun of(n: Boolean) = if (n) night else day }
        private fun p(d: Long, n: Long) = Pair2(d.toInt(), n.toInt())
        private val INK = p(0xFF4A3B30, 0xFFF2E7DB)
        private val MUTED = p(0xFF8A7766, 0xFFB19F8E)
        private val LINE = p(0xFFEBDFD2, 0xFF3B3129)
        private val ACCENT = p(0xFFB08968, 0xFFCBA383)
        private val SAFE = Triple(p(0xFF93C5A0, 0xFF94C9A1), p(0xFFE4F2E7, 0xFF25332A), p(0xFF4C8A5D, 0xFFA9D9B5))
        private val DANGER = Triple(p(0xFFF3B37C, 0xFFF2B784), p(0xFFFDEBD9, 0xFF3D2E20), p(0xFFB4692B, 0xFFF6C79D))
        private val DEBT = Triple(p(0xFFEC9590, 0xFFEE9C97), p(0xFFFBE1DF, 0xFF402624), p(0xFFB54C47, 0xFFF4B1AC))

        /** Ring fill, ring background and text colour for one state in one mode. */
        private class Look(val fill: Int, val soft: Int, val ink: Int)

        private fun look(st: Money?, night: Boolean): Look {
            val t = when (st) {
                Money.Debt -> DEBT
                Money.Danger -> DANGER
                Money.Safe -> SAFE
                null -> return Look(ACCENT.of(night), LINE.of(night), MUTED.of(night))
            }
            return Look(t.first.of(night), t.second.of(night), t.third.of(night))
        }

        private fun isNight(ctx: Context) =
            ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

        /** Text colour that follows the phone's light/dark mode. Android 12+ switches it by itself. */
        private fun textColor(ctx: Context, v: RemoteViews, id: Int, day: Int, night: Int) {
            if (Build.VERSION.SDK_INT >= 31) v.setColorInt(id, "setTextColor", day, night)
            else v.setTextColor(id, if (isNight(ctx)) night else day)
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

            val state = Store(appCtx).load()
            val td = todayStr()
            val s = if (state.setupDone) summary(state, td.take(7), dayOf(td)) else null

            // Same numbers as the Today screen (ui/Screens.kt TodayScreen).
            var st: Money? = null
            var ring = 0f
            var mRing = 0f
            val mOver = s != null && s.leftInMonth < 0
            if (s != null) {
                val spentToday = state.spend.filter { it.date == td }.sumOf { it.amount }
                val pot = s.available + spentToday
                st = if (s.accDays == 0) Money.Safe else moneyState(s.available, s.daily, pot)
                ring = if (st == Money.Debt) (if (s.daily > 0) min(1f, -s.available.toFloat() / s.daily) else 1f)
                else if (pot > 0) s.available.toFloat() / pot else 0f
                mRing = if (s.leftInMonth < 0) 1f else if (s.finalBudget > 0) s.leftInMonth.toFloat() / s.finalBudget else 0f
            }
            val label = when (st) {
                Money.Debt -> t.s(R.string.st_debt)
                Money.Danger -> t.s(R.string.st_danger)
                Money.Safe -> t.s(R.string.st_safe)
                null -> ""
            }
            // Both looks are drawn; Android shows the light or dark one by itself when the phone's theme changes.
            val day = look(st, false)
            val dark = look(st, true)
            val debt = st == Money.Debt
            val amount = if (s == null) t.s(R.string.widget_open) else rp(s.available)
            val month = when {
                s == null -> t.s(R.string.widget_openHint)
                mOver -> t.s(R.string.legend_monthOver, "x" to rp(-s.leftInMonth))
                else -> t.s(R.string.widget_monthLeft, "x" to rp(s.leftInMonth))
            }

            if (wide) {
                v.setImageViewBitmap(R.id.w_rings, rings(256, false, day, ring, mRing, mOver))
                v.setImageViewBitmap(R.id.w_rings_dark, rings(256, true, dark, ring, mRing, mOver))
                // Plain text takes its colour from the day/night colour files; only the coloured bits are set here.
                v.setTextViewText(R.id.w_label, if (s == null) t.s(R.string.app_name) else t.s(R.string.today_available))
                v.setTextViewText(R.id.w_amount, amount)
                if (debt) textColor(ctx, v, R.id.w_amount, day.ink, dark.ink)
                v.setTextViewText(R.id.w_status, if (label.isEmpty()) "" else "● $label")
                textColor(ctx, v, R.id.w_status, day.ink, dark.ink)
                v.setTextViewText(R.id.w_month, month)
                if (mOver) textColor(ctx, v, R.id.w_month, DEBT.third.day, DEBT.third.night)
                val add = Intent(Intent.ACTION_VIEW, Uri.parse("allowance://add?type=spend"))
                    .setPackage(appCtx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                v.setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(appCtx, 2, add, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            } else {
                val todayWord = t.s(R.string.legend_today).uppercase(t.locale)
                v.setImageViewBitmap(R.id.w_rings, rings(360, false, day, ring, mRing, mOver, amount, label, todayWord, if (debt) day.ink else INK.day, day.ink))
                v.setImageViewBitmap(R.id.w_rings_dark, rings(360, true, dark, ring, mRing, mOver, amount, label, todayWord, if (debt) dark.ink else INK.night, dark.ink))
            }

            val open = Intent(appCtx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(appCtx, 1, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            return v
        }

        /** Draws both rings (and, for the small widget, the amount and state inside them). */
        private fun rings(
            size: Int, night: Boolean, look: Look, ring: Float, mRing: Float, mOver: Boolean,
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
            p.color = LINE.of(night)
            cv.drawArc(o2, 0f, 360f, false, p)
            if (mRing > 0.005f) {
                p.color = if (mOver) DEBT.first.of(night) else ACCENT.of(night)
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
                    textSize = s * 0.052f; letterSpacing = 0.08f; color = MUTED.of(night)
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
