package com.allowance.budget

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.allowance.budget.ui.AllowanceApp

// AppCompatActivity (not plain ComponentActivity) so the in-app language picker can switch the app's
// language with AppCompatDelegate.setApplicationLocales on every Android version.
class MainActivity : AppCompatActivity() {
    private val vm: AppVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Light / dark / follow the phone, from Setup > Appearance > Theme.
        AppCompatDelegate.setDefaultNightMode(nightMode(Store(this).theme))
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { AllowanceApp(vm) }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshDay()
    }
}
