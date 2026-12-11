package com.kpld.kioskdemo

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/**
 * Kiosk dashboard.
 *
 * Shows provisioning state (device owner / admin / lock task), lets the
 * operator enter and leave lock task mode (PIN-protected exit), and
 * toggles the user restrictions a signage / set-top-box deployment
 * normally enforces.
 *
 * Without device-owner provisioning everything still renders; policy
 * toggles report that provisioning is required, and Enter Kiosk falls
 * back to screen pinning. See README for the one-line adb provisioning.
 */
class MainActivity : Activity() {

    private lateinit var statusOwner: TextView
    private lateinit var statusAdmin: TextView
    private lateinit var statusLockTask: TextView
    private lateinit var setupCard: LinearLayout
    private val restrictionSwitches = mutableMapOf<KioskPolicy.Restriction, Switch>()

    private val prefs by lazy {
        getSharedPreferences(KioskPolicy.PREFS, Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(buildUi())
        // If kiosk mode was left on across a reboot, go straight back in.
        if (prefs.getBoolean(KioskPolicy.KEY_KIOSK_ENABLED, false) &&
            !KioskPolicy.isLockTaskActive(this)
        ) {
            enterKiosk()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    // ------------------------------------------------------------------ UI

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(Color.parseColor("#1B222B"))
            setStroke(dp(1), Color.parseColor("#2A3442"))
        }
        setPadding(dp(18), dp(16), dp(18), dp(16))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(14) }
    }

    private fun title(text: String, size: Float = 15f): TextView = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(Color.parseColor("#E8EEF4"))
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private fun body(text: String, mono: Boolean = false): TextView = TextView(this).apply {
        this.text = text
        textSize = 13.5f
        setTextColor(Color.parseColor("#9FB0C1"))
        if (mono) typeface = Typeface.MONOSPACE
        setLineSpacing(0f, 1.25f)
    }

    private fun statusRow(label: String): Pair<LinearLayout, TextView> {
        val value = TextView(this).apply {
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.END
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(5), 0, dp(5))
            addView(body(label), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(value)
        }
        return row to value
    }

    private fun actionButton(text: String, primary: Boolean): Button = Button(this).apply {
        this.text = text
        textSize = 15f
        isAllCaps = false
        setTextColor(if (primary) Color.parseColor("#0B0F13") else Color.parseColor("#E8EEF4"))
        background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(Color.parseColor(if (primary) "#4CC38A" else "#2A3442"))
        }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(52)
        ).apply { topMargin = dp(8) }
    }

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }

        root.addView(title("Kiosk Demo", 26f))
        root.addView(body(
            "Android Enterprise device-owner lockdown: lock task mode, " +
                "user restrictions, boot auto-start. Kotlin, no AndroidX."
        ).apply { setPadding(0, dp(4), 0, dp(18)) })

        // --- status card ---
        val status = card()
        status.addView(title("Device state"))
        val (rowOwner, valueOwner) = statusRow("Device owner")
        val (rowAdmin, valueAdmin) = statusRow("Device admin")
        val (rowLock, valueLock) = statusRow("Lock task mode")
        statusOwner = valueOwner
        statusAdmin = valueAdmin
        statusLockTask = valueLock
        status.addView(rowOwner)
        status.addView(rowAdmin)
        status.addView(rowLock)
        status.addView(body(
            "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} " +
                "(API ${Build.VERSION.SDK_INT})"
        ).apply { setPadding(0, dp(8), 0, 0) })
        root.addView(status)

        // --- setup card (hidden once provisioned) ---
        setupCard = card()
        setupCard.addView(title("Provision as device owner"))
        setupCard.addView(body(
            "On a factory-reset device with no accounts added, run:"
        ).apply { setPadding(0, dp(6), 0, dp(8)) })
        setupCard.addView(body(
            "adb shell dpm set-device-owner \\\n" +
                "  com.kpld.kioskdemo/.KioskAdminReceiver",
            mono = true
        ))
        setupCard.addView(body(
            "Until then, Enter Kiosk uses screen pinning and policy " +
                "toggles stay unenforced."
        ).apply { setPadding(0, dp(8), 0, 0) })
        root.addView(setupCard)

        // --- kiosk control card ---
        val control = card()
        control.addView(title("Kiosk mode"))
        control.addView(body(
            "Entering kiosk mode pins this app with lock task mode, hides " +
                "the status bar and keyguard, blocks uninstall, keeps the " +
                "screen on while plugged in, and relaunches after reboot. " +
                "Exit requires the operator PIN (default ${KioskPolicy.DEFAULT_PIN})."
        ).apply { setPadding(0, dp(6), 0, dp(6)) })
        control.addView(actionButton("Enter kiosk mode", primary = true).apply {
            setOnClickListener { enterKiosk() }
        })
        control.addView(actionButton("Exit kiosk mode", primary = false).apply {
            setOnClickListener { promptPinToExit() }
        })
        root.addView(control)

        // --- restrictions card ---
        val restrictions = card()
        restrictions.addView(title("User restrictions"))
        restrictions.addView(body(
            "Enforced by the system via DevicePolicyManager. " +
                "Requires device owner."
        ).apply { setPadding(0, dp(6), 0, dp(6)) })
        for (restriction in KioskPolicy.Restriction.values()) {
            val switch = Switch(this).apply {
                text = restriction.label
                textSize = 14.5f
                setTextColor(Color.parseColor("#E8EEF4"))
                setPadding(0, dp(7), 0, dp(7))
                setOnCheckedChangeListener { _, checked ->
                    if (!KioskPolicy.isDeviceOwner(this@MainActivity)) {
                        Toast.makeText(
                            this@MainActivity,
                            "Provision as device owner first",
                            Toast.LENGTH_SHORT
                        ).show()
                        isChecked = false
                        return@setOnCheckedChangeListener
                    }
                    KioskPolicy.setRestriction(this@MainActivity, restriction, checked)
                }
            }
            restrictionSwitches[restriction] = switch
            restrictions.addView(switch)
            restrictions.addView(body(restriction.detail, mono = true).apply {
                setPadding(dp(4), 0, 0, dp(4))
                textSize = 11.5f
            })
        }
        root.addView(restrictions)

        root.addView(body(
            "Exit PIN is stored in SharedPreferences for the demo; " +
                "production builds should keep it server-side or in " +
                "encrypted storage."
        ))

        return ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#101418"))
            addView(root)
        }
    }

    // -------------------------------------------------------------- actions

    private fun refreshStatus() {
        fun paint(view: TextView, on: Boolean, onText: String, offText: String) {
            view.text = if (on) onText else offText
            view.setTextColor(
                Color.parseColor(if (on) "#4CC38A" else "#E5534B")
            )
        }
        val owner = KioskPolicy.isDeviceOwner(this)
        paint(statusOwner, owner, "YES", "NO")
        paint(statusAdmin, KioskPolicy.isAdminActive(this), "ACTIVE", "INACTIVE")
        paint(statusLockTask, KioskPolicy.isLockTaskActive(this), "LOCKED", "UNLOCKED")
        setupCard.visibility = if (owner) View.GONE else View.VISIBLE
        for ((restriction, switch) in restrictionSwitches) {
            switch.isChecked = KioskPolicy.isRestrictionActive(this, restriction)
        }
    }

    private fun enterKiosk() {
        KioskPolicy.prepareLockTask(this)
        KioskPolicy.setSystemUiLocked(this, locked = true)
        KioskPolicy.setUninstallBlocked(this, blocked = true)
        KioskPolicy.setStayOnWhilePluggedIn(this, enabled = true)
        prefs.edit().putBoolean(KioskPolicy.KEY_KIOSK_ENABLED, true).apply()
        try {
            startLockTask()
        } catch (e: Exception) {
            Toast.makeText(this, "startLockTask failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
        refreshStatus()
    }

    private fun exitKiosk() {
        prefs.edit().putBoolean(KioskPolicy.KEY_KIOSK_ENABLED, false).apply()
        KioskPolicy.setSystemUiLocked(this, locked = false)
        KioskPolicy.setUninstallBlocked(this, blocked = false)
        KioskPolicy.setStayOnWhilePluggedIn(this, enabled = false)
        try {
            stopLockTask()
        } catch (e: Exception) {
            // Not in lock task mode; nothing to stop.
        }
        refreshStatus()
    }

    private fun promptPinToExit() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = "Operator PIN"
            gravity = Gravity.CENTER
        }
        AlertDialog.Builder(this)
            .setTitle("Exit kiosk mode")
            .setView(input)
            .setPositiveButton("Exit") { _, _ ->
                val expected = prefs.getString(KioskPolicy.KEY_PIN, KioskPolicy.DEFAULT_PIN)
                if (input.text.toString() == expected) {
                    exitKiosk()
                } else {
                    Toast.makeText(this, "Wrong PIN", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // In kiosk mode Back must not leave the app. Lock task mode
        // already blocks Home/Recents; swallow Back here as well.
        if (prefs.getBoolean(KioskPolicy.KEY_KIOSK_ENABLED, false)) return
        super.onBackPressed()
    }
}
