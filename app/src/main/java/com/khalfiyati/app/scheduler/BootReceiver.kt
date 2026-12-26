package com.khalfiyati.app.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.khalfiyati.app.KhalfiyatiApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }

        val pendingResult = goAsync()
        val app = context.applicationContext as KhalfiyatiApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val enabled = app.database.scheduleDao().getAllEnabled()
                enabled.forEach { app.alarmScheduler.schedule(it) }
                val settings = app.settingsRepository.getSnapshot()
                app.periodicScheduler.sync(settings.periodicConfig)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
