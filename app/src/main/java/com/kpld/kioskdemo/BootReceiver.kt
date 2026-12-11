package com.kpld.kioskdemo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Relaunches the kiosk UI after reboot when kiosk mode was left on.
 * Combined with HOME category + lock task mode this gives the classic
 * set-top-box / signage behaviour: power on -> straight into the app.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != "android.intent.action.QUICKBOOT_POWERON"
        ) return

        val prefs = context.getSharedPreferences(KioskPolicy.PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KioskPolicy.KEY_KIOSK_ENABLED, false)) {
            Log.i(TAG, "Boot: kiosk mode off, not launching")
            return
        }
        Log.i(TAG, "Boot: kiosk mode on, launching MainActivity")
        val launch = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        context.startActivity(launch)
    }

    companion object {
        private const val TAG = "KioskDemo"
    }
}
