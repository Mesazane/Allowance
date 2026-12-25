package com.allowance.budget

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.allowance.budget.ui.AllowanceApp
import com.allowance.budget.widget.BudgetWidget

// AppCompatActivity (not plain ComponentActivity) so the in-app language picker can switch the app's
// language with AppCompatDelegate.setApplicationLocales on every Android version.
class MainActivity : AppCompatActivity() {
    private val vm: AppVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Light / dark / follow the phone, from Setup > Appearance > Theme.
        val theme = Store(this).theme
        AppCompatDelegate.setDefaultNightMode(nightMode(theme))
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (theme == "black") window.setBackgroundDrawable(ColorDrawable(Color.BLACK))
        setContent { AllowanceApp(vm) }
        // Only a fresh start: after a rotation or theme change the sheet is already open (or was closed on purpose).
        if (savedInstanceState == null) openLink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openLink(intent)
    }

    /**
     * allowance://add?type=spend|in&amount=25000&note=Kopi&date=2026-11-28, or text=25 ribu kopi to have it
     * read the sentence. Nothing is saved until you tap Add.
     */
    private fun openLink(i: Intent?) {
        val u = i?.data ?: return
        if (i.action != Intent.ACTION_VIEW || u.scheme != "allowance") return
        val q = { k: String -> runCatching { u.getQueryParameter(k) }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() } }
        if (u.host == "add") vm.openAdd(
            kind = q("type"), amount = q("amount")?.filter { it.isDigit() }?.take(12)?.toLongOrNull(),
            note = q("note"), text = q("text"), date = q("date"),
        )
    }

    override fun onResume() {
        super.onResume()
        vm.refreshDay()
    }

    // Leaving the app: bring the home screen widgets up to date (a new day, or a new in-app language).
    override fun onStop() {
        super.onStop()
        BudgetWidget.updateAll(this)
    }
}
