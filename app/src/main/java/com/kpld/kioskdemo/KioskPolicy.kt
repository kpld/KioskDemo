package com.kpld.kioskdemo

import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import android.os.UserManager

/**
 * All device-owner policy operations in one place.
 *
 * Every call is guarded: without device-owner provisioning the app still
 * runs (screen-pinning fallback), it just cannot enforce policies.
 * This mirrors how production kiosk / signage players degrade on
 * unmanaged hardware.
 */
object KioskPolicy {

    const val PREFS = "kiosk_prefs"
    const val KEY_KIOSK_ENABLED = "kiosk_enabled"
    const val KEY_PIN = "exit_pin"
    const val DEFAULT_PIN = "1234"

    private fun dpm(context: Context): DevicePolicyManager =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

    fun isDeviceOwner(context: Context): Boolean =
        dpm(context).isDeviceOwnerApp(context.packageName)

    fun isAdminActive(context: Context): Boolean =
        dpm(context).isAdminActive(KioskAdminReceiver.componentName(context))

    fun isLockTaskActive(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    /**
     * Whitelist this package for lock task mode and configure which
     * system UI elements remain visible while locked.
     * Requires device owner; no-op otherwise.
     */
    fun prepareLockTask(context: Context) {
        if (!isDeviceOwner(context)) return
        val admin = KioskAdminReceiver.componentName(context)
        val manager = dpm(context)
        manager.setLockTaskPackages(admin, arrayOf(context.packageName))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.setLockTaskFeatures(
                admin,
                DevicePolicyManager.LOCK_TASK_FEATURE_NONE
            )
        }
    }

    /** Hide status bar and keyguard while in kiosk mode. Device owner only. */
    fun setSystemUiLocked(context: Context, locked: Boolean) {
        if (!isDeviceOwner(context)) return
        val admin = KioskAdminReceiver.componentName(context)
        val manager = dpm(context)
        manager.setStatusBarDisabled(admin, locked)
        manager.setKeyguardDisabled(admin, locked)
    }

    /**
     * User restrictions a kiosk typically wants. Each toggle maps to one
     * UserManager restriction enforced by the system, not by the app.
     */
    enum class Restriction(val key: String, val label: String, val detail: String) {
        FACTORY_RESET(
            UserManager.DISALLOW_FACTORY_RESET,
            "Block factory reset",
            "DISALLOW_FACTORY_RESET"
        ),
        INSTALL_APPS(
            UserManager.DISALLOW_INSTALL_APPS,
            "Block app installs",
            "DISALLOW_INSTALL_APPS"
        ),
        UNINSTALL_APPS(
            UserManager.DISALLOW_UNINSTALL_APPS,
            "Block app uninstalls",
            "DISALLOW_UNINSTALL_APPS"
        ),
        SAFE_BOOT(
            UserManager.DISALLOW_SAFE_BOOT,
            "Block safe boot",
            "DISALLOW_SAFE_BOOT"
        ),
        DEBUGGING(
            UserManager.DISALLOW_DEBUGGING_FEATURES,
            "Block USB debugging",
            "DISALLOW_DEBUGGING_FEATURES"
        ),
        MODIFY_ACCOUNTS(
            UserManager.DISALLOW_MODIFY_ACCOUNTS,
            "Block account changes",
            "DISALLOW_MODIFY_ACCOUNTS"
        )
    }

    fun setRestriction(context: Context, restriction: Restriction, enabled: Boolean) {
        if (!isDeviceOwner(context)) return
        val admin = KioskAdminReceiver.componentName(context)
        if (enabled) {
            dpm(context).addUserRestriction(admin, restriction.key)
        } else {
            dpm(context).clearUserRestriction(admin, restriction.key)
        }
    }

    fun isRestrictionActive(context: Context, restriction: Restriction): Boolean {
        val um = context.getSystemService(Context.USER_SERVICE) as UserManager
        return um.hasUserRestriction(restriction.key)
    }

    /** Prevent uninstall of the kiosk app itself. Device owner only. */
    fun setUninstallBlocked(context: Context, blocked: Boolean) {
        if (!isDeviceOwner(context)) return
        dpm(context).setUninstallBlocked(
            KioskAdminReceiver.componentName(context),
            context.packageName,
            blocked
        )
    }

    /** Keep the screen on while plugged in (signage / STB behaviour). */
    fun setStayOnWhilePluggedIn(context: Context, enabled: Boolean) {
        if (!isDeviceOwner(context)) return
        val value = if (enabled) {
            android.os.BatteryManager.BATTERY_PLUGGED_AC or
                android.os.BatteryManager.BATTERY_PLUGGED_USB or
                android.os.BatteryManager.BATTERY_PLUGGED_WIRELESS
        } else 0
        dpm(context).setGlobalSetting(
            KioskAdminReceiver.componentName(context),
            android.provider.Settings.Global.STAY_ON_WHILE_PLUGGED_IN,
            value.toString()
        )
    }
}
