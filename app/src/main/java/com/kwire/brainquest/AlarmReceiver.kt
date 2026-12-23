package com.kwire.brainquest

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/** Fires at 8 PM: sets tomorrow's alarm and starts the quest check. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Scheduler.schedule(ctx)
        if (Store.code(ctx) == null) return
        ContextCompat.startForegroundService(ctx, Intent(ctx, BuzzerService::class.java).setAction(BuzzerService.ACTION_CHECK))
    }
}

/** Puts the 8 PM alarm back after a restart, app update or time change. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Scheduler.schedule(ctx)
    }
}
