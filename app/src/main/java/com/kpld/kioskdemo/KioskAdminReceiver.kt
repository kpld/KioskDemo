package com.kpld.kioskdemo

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Device-admin receiver. When this app is provisioned as device owner
 * (see README: `adb shell dpm set-device-owner ...`), Android binds
 * policy control to this component.
 */
class KioskAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        Log.i(TAG, "Device admin enabled")
    }

    override fun onDisabled(context: Context, intent: Intent) {
        Log.i(TAG, "Device admin disabled")
    }

    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        Log.i(TAG, "Provisioning complete")
    }

    companion object {
        private const val TAG = "KioskDemo"

        fun componentName(context: Context): ComponentName =
            ComponentName(context, KioskAdminReceiver::class.java)
    }
}
