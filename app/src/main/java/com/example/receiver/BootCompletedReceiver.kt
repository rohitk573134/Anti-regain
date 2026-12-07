package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.RegainApplication
import com.example.service.FocusTimerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        val app = context.applicationContext as? RegainApplication
        if (app == null) {
            pendingResult.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val state = app.regainRepository.getTimerStateOnce()
                if (state.isActive) {
                    val restoreIntent = Intent(context, FocusTimerService::class.java).apply {
                        action = FocusTimerService.ACTION_RESTORE
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(restoreIntent)
                    } else {
                        context.startService(restoreIntent)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
