package com.jatah.budget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Jatah. home screen widget: today's ring (outside) and the month's ring (inside).
 *
 * The app saves a small table (see widgetData() in www/index.html) with one row per day for the rest of
 * the month, worked out as if nothing else gets spent. The widget shows today's row, so it keeps going
 * up at midnight without the app being opened. It refreshes when the app saves, about every 30 minutes,
 * and just after midnight.
 */
public abstract class JatahWidgetProvider extends AppWidgetProvider {
    static final String PREFS = "jatah_widget";
    static final String ACTION_TICK = "com.jatah.budget.WIDGET_TICK";

    protected abstract boolean isWide();

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) mgr.updateAppWidget(id, build(ctx, isWide()));
        scheduleMidnight(ctx);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String a = intent.getAction();
        if (ACTION_TICK.equals(a) || Intent.ACTION_TIME_CHANGED.equals(a) || Intent.ACTION_TIMEZONE_CHANGED.equals(a)) {
            updateAll(ctx);
        }
    }

    /** Redraws every Jatah. widget on the home screen. */
    static void updateAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] small = mgr.getAppWidgetIds(new ComponentName(ctx, JatahWidgetSmall.class));
        for (int id : small) mgr.updateAppWidget(id, build(ctx, false));
        int[] wide = mgr.getAppWidgetIds(new ComponentName(ctx, JatahWidgetWide.class));
        for (int id : wide) mgr.updateAppWidget(id, build(ctx, true));
        if (small.length + wide.length > 0) scheduleMidnight(ctx);
    }

    /** Wake up a minute after midnight to move on to the next day's row. */
    static void scheduleMidnight(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(ctx, JatahWidgetSmall.class).setAction(ACTION_TICK);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 7, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 1);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        am.setAndAllowWhileIdle(AlarmManager.RTC, c.getTimeInMillis(), pi);
    }

    // Same colours as www/index.html: { light, dark }.
    static final String[] INK = { "#4A3B30", "#F2E7DB" }, MUTED = { "#8A7766", "#B19F8E" },
        LINE = { "#EBDFD2", "#3B3129" }, ACCENT = { "#B08968", "#CBA383" },
        SAFE = { "#93C5A0", "#94C9A1" }, SAFE_SOFT = { "#E4F2E7", "#25332A" }, SAFE_INK = { "#4C8A5D", "#A9D9B5" },
        DANGER = { "#F3B37C", "#F2B784" }, DANGER_SOFT = { "#FDEBD9", "#3D2E20" }, DANGER_INK = { "#B4692B", "#F6C79D" },
        DEBT = { "#EC9590", "#EE9C97" }, DEBT_SOFT = { "#FBE1DF", "#402624" }, DEBT_INK = { "#B54C47", "#F4B1AC" };

    static int c(String[] pair, boolean night) { return Color.parseColor(pair[night ? 1 : 0]); }

    static boolean isNight(Context ctx) {
        return (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** The colours for one state in one mode: ring fill, ring background, and text. */
    static final class Look { int fill, soft, ink; boolean night; }

    static Look look(String state, boolean night) {
        Look l = new Look();
        l.night = night;
        switch (state) {
            case "debt": l.fill = c(DEBT, night); l.soft = c(DEBT_SOFT, night); l.ink = c(DEBT_INK, night); break;
            case "danger": l.fill = c(DANGER, night); l.soft = c(DANGER_SOFT, night); l.ink = c(DANGER_INK, night); break;
            case "safe": l.fill = c(SAFE, night); l.soft = c(SAFE_SOFT, night); l.ink = c(SAFE_INK, night); break;
            default: l.fill = c(ACCENT, night); l.soft = c(LINE, night); l.ink = c(MUTED, night);
        }
        return l;
    }

    /** Text colour that follows the phone's light/dark mode. Android 12+ switches it by itself; older phones get the current mode's colour. */
    static void textColor(Context ctx, RemoteViews v, int id, int dayColor, int nightColor) {
        if (Build.VERSION.SDK_INT >= 31) v.setColorInt(id, "setTextColor", dayColor, nightColor);
        else v.setTextColor(id, isNight(ctx) ? nightColor : dayColor);
    }

    /** A label from the app (in its language), or the English default. */
    static String text(JSONObject labels, String key, String fallback) {
        if (labels == null) return fallback;
        String v = labels.optString(key, "");
        return v.isEmpty() ? fallback : v;
    }

    static String rp(long v) {
        DecimalFormatSymbols sy = new DecimalFormatSymbols(Locale.US);
        sy.setGroupingSeparator('.');
        DecimalFormat f = new DecimalFormat("#,##0", sy);
        return (v < 0 ? "\u2212" : "") + "Rp" + f.format(Math.abs(v));
    }

    static RemoteViews build(Context ctx, boolean wide) {
        RemoteViews v = new RemoteViews(ctx.getPackageName(), wide ? R.layout.jatah_widget_wide : R.layout.jatah_widget_small);

        JSONObject today = null, labels = null;
        try {
            String raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("data", null);
            if (raw != null) {
                JSONObject data = new JSONObject(raw);
                labels = data.optJSONObject("labels");
                JSONObject days = data.optJSONObject("days");
                if (days != null) today = days.optJSONObject(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
            }
        } catch (Exception ignored) { }

        String state = today == null ? "none" : today.optString("state", "safe");
        long avail = today == null ? 0 : today.optLong("avail", 0);
        double ring = today == null ? 0 : today.optDouble("ring", 0);
        double mRing = today == null ? 0 : today.optDouble("mRing", 0);
        boolean mOver = today != null && today.optBoolean("mOver", false);
        long mLeft = today == null ? 0 : today.optLong("mLeft", 0);

        String label;
        switch (state) {
            case "debt": label = text(labels, "debt", "In debt"); break;
            case "danger": label = text(labels, "danger", "Running low"); break;
            case "safe": label = text(labels, "safe", "Safe"); break;
            default: label = "";
        }
        // Both looks are prepared; Android shows the light or dark one by itself when the phone's theme changes.
        Look day = look(state, false), dark = look(state, true);
        boolean debt = "debt".equals(state);
        String amount = today == null ? text(labels, "open", "Open Jatah.") : rp(avail);
        String month = today == null ? text(labels, "openHint", "to see your budget here")
            : (mOver ? text(labels, "monthOver", "Month: {x} over budget").replace("{x}", rp(-mLeft)) : text(labels, "monthLeft", "Month: {x} left").replace("{x}", rp(mLeft)));

        if (wide) {
            v.setImageViewBitmap(R.id.jw_rings, rings(256, false, day, ring, mRing, mOver, null, null, null, 0, 0));
            v.setImageViewBitmap(R.id.jw_rings_dark, rings(256, true, dark, ring, mRing, mOver, null, null, null, 0, 0));
            // Plain text takes its colour from the day/night colour files; only the coloured bits are set here.
            v.setTextViewText(R.id.jw_label, today == null ? "Jatah." : text(labels, "available", "Available today"));
            v.setTextViewText(R.id.jw_amount, amount);
            if (debt) textColor(ctx, v, R.id.jw_amount, day.ink, dark.ink);
            v.setTextViewText(R.id.jw_status, label.isEmpty() ? "" : "\u25CF " + label);
            textColor(ctx, v, R.id.jw_status, day.ink, dark.ink);
            v.setTextViewText(R.id.jw_month, month);
            if (mOver) textColor(ctx, v, R.id.jw_month, c(DEBT_INK, false), c(DEBT_INK, true));
            Intent add = new Intent(Intent.ACTION_VIEW, Uri.parse("jatah://add")).setPackage(ctx.getPackageName());
            add.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            v.setOnClickPendingIntent(R.id.jw_add, PendingIntent.getActivity(ctx, 2, add, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        } else {
            String todayWord = text(labels, "today", "TODAY");
            v.setImageViewBitmap(R.id.jw_rings, rings(360, false, day, ring, mRing, mOver, amount, label, todayWord, debt ? day.ink : c(INK, false), day.ink));
            v.setImageViewBitmap(R.id.jw_rings_dark, rings(360, true, dark, ring, mRing, mOver, amount, label, todayWord, debt ? dark.ink : c(INK, true), dark.ink));
        }

        Intent open = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        if (open == null) open = new Intent(ctx, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.jw_root, PendingIntent.getActivity(ctx, 1, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return v;
    }

    /** Draws both rings (and, for the small widget, the amount and status inside them). */
    static Bitmap rings(int size, boolean night, Look look, double ring, double mRing, boolean mOver,
                        String amount, String status, String todayWord, int amountColor, int statusColor) {
        int fill = look.fill, soft = look.soft;
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        float s = size, mid = s / 2f;
        float w1 = s * 0.085f, w2 = s * 0.038f, gap = s * 0.04f;
        float r1 = mid - w1 / 2f - 1f, r2 = r1 - w1 / 2f - gap - w2 / 2f;
        RectF o1 = new RectF(mid - r1, mid - r1, mid + r1, mid + r1);
        RectF o2 = new RectF(mid - r2, mid - r2, mid + r2, mid + r2);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(w1);
        p.setColor(soft);
        cv.drawArc(o1, 0, 360, false, p);
        if (ring > 0.005) { p.setColor(fill); cv.drawArc(o1, -90, (float) (360 * Math.min(1, ring)), false, p); }
        p.setStrokeWidth(w2);
        p.setColor(c(LINE, night));
        cv.drawArc(o2, 0, 360, false, p);
        if (mRing > 0.005) { p.setColor(mOver ? c(DEBT, night) : c(ACCENT, night)); cv.drawArc(o2, -90, (float) (360 * Math.min(1, mRing)), false, p); }

        if (amount != null) {
            float maxW = (r2 - w2) * 2f * 0.86f;
            Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
            t.setTextAlign(Paint.Align.CENTER);
            t.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            float ts = s * 0.135f;
            t.setTextSize(ts);
            while (t.measureText(amount) > maxW && ts > 10) { ts -= 1f; t.setTextSize(ts); }
            t.setColor(amountColor);
            float base = mid + ts * 0.35f;
            cv.drawText(amount, mid, base, t);

            Paint l = new Paint(Paint.ANTI_ALIAS_FLAG);
            l.setTextAlign(Paint.Align.CENTER);
            l.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            l.setTextSize(s * 0.052f);
            l.setLetterSpacing(0.08f);
            l.setColor(c(MUTED, night));
            cv.drawText(status == null || status.isEmpty() || todayWord == null ? "" : todayWord, mid, base - ts - s * 0.02f, l);
            if (status != null && !status.isEmpty()) {
                l.setLetterSpacing(0f);
                l.setTextSize(s * 0.058f);
                l.setColor(statusColor);
                cv.drawText("\u25CF " + status, mid, base + s * 0.1f, l);
            }
        }
        return b;
    }
}
