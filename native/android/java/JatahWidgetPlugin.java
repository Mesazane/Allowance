package com.jatah.budget;

import android.content.Context;
import android.graphics.Color;
import android.view.Window;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * The app's link to Android:
 *   JatahWidget.update({ data: "<json>" })    hands the home screen widget its numbers
 *   JatahWidget.setTheme({ mode, dark })      colours the status and navigation bars to match the app's light/dark choice
 */
@CapacitorPlugin(name = "JatahWidget")
public class JatahWidgetPlugin extends Plugin {
    @PluginMethod
    public void update(PluginCall call) {
        String data = call.getString("data");
        if (data == null) {
            call.reject("No widget data");
            return;
        }
        Context ctx = getContext();
        ctx.getSharedPreferences(JatahWidgetProvider.PREFS, Context.MODE_PRIVATE).edit().putString("data", data).apply();
        JatahWidgetProvider.updateAll(ctx);
        call.resolve();
    }

    @PluginMethod
    public void setTheme(PluginCall call) {
        final boolean dark = Boolean.TRUE.equals(call.getBoolean("dark", false));
        final int bg = Color.parseColor(dark ? "#1D1814" : "#F6EFE7");
        getActivity().runOnUiThread(() -> {
            Window w = getActivity().getWindow();
            w.getDecorView().setBackgroundColor(bg);   // what shows behind see-through bars (Android 15+)
            w.setStatusBarColor(bg);                   // older Android
            w.setNavigationBarColor(bg);
            WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(w, w.getDecorView());
            bars.setAppearanceLightStatusBars(!dark);  // dark icons on a light bar, light icons on a dark one
            bars.setAppearanceLightNavigationBars(!dark);
        });
        call.resolve();
    }
}
