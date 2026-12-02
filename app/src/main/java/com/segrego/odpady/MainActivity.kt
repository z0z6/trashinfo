package com.segrego.odpady

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.segrego.odpady.notify.Notifier
import com.segrego.odpady.ui.AppRoot
import com.segrego.odpady.ui.AppViewModel
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        if (savedInstanceState == null && vm.settings.value.onboardingDone) {
            val last = vm.sync.value.lastSuccessAt
            if (System.currentTimeMillis() - last > 6 * 3600_000L) vm.syncNow(silent = true)
        }
        setContent { AppRoot(vm) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val date = intent?.getStringExtra(Notifier.EXTRA_DATE) ?: return
        runCatching { LocalDate.parse(date) }.getOrNull()?.let { vm.openDay(it) }
        intent?.removeExtra(Notifier.EXTRA_DATE)
    }
}
