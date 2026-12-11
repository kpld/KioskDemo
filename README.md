# Kiosk Demo — Android Enterprise Device-Owner Lockdown (Kotlin)

A small, self-contained Kotlin app demonstrating the device-management
layer behind kiosk, digital-signage and set-top-box deployments:
provision the app as **device owner**, pin it with **lock task mode**,
enforce **user restrictions** through `DevicePolicyManager`, and
relaunch automatically after reboot.

No AndroidX, no third-party dependencies — framework APIs only, UI built
programmatically so the whole sample stays readable in four Kotlin files.

![Dashboard](docs/screenshot-dashboard.jpg)
![PIN exit](docs/screenshot-pin-exit.jpg)
![Restrictions](docs/screenshot-restrictions.jpg)

*Screenshots: OnePlus Ace 2 Pro, Android 15, screen-pinning mode
(not yet provisioned as device owner).*

## What it shows

| Capability | API surface |
|---|---|
| Device-owner provisioning | `DeviceAdminReceiver`, `dpm set-device-owner` |
| Lock task (kiosk) mode | `setLockTaskPackages`, `startLockTask()`, `LOCK_TASK_FEATURE_NONE` |
| Status bar / keyguard lockdown | `setStatusBarDisabled`, `setKeyguardDisabled` |
| User restrictions | `addUserRestriction` — factory reset, installs, uninstalls, safe boot, USB debugging, account changes |
| Uninstall protection | `setUninstallBlocked` |
| Screen-on while plugged in | `Settings.Global.STAY_ON_WHILE_PLUGGED_IN` via `setGlobalSetting` |
| Boot auto-start | `BOOT_COMPLETED` receiver + HOME category |
| PIN-protected exit | Operator PIN gate before `stopLockTask()` |
| Graceful degradation | Without provisioning: screen-pinning fallback, policy toggles report state instead of crashing |

The dashboard shows live provisioning state (device owner / admin /
lock task), device model and Android version, and one switch per
restriction with the underlying `UserManager` key named.

## Try it

1. Install the APK on a spare device or emulator.
2. Open the app — it runs immediately; Enter Kiosk uses screen pinning.
3. For full lockdown, factory-reset the device, skip account setup,
   install the APK, then provision device owner:

   ```bash
   adb shell dpm set-device-owner com.kpld.kioskdemo/.KioskAdminReceiver
   ```

4. Relaunch the app: device owner reads **YES**, the setup card
   disappears, and every restriction toggle is now enforced by the
   system.
5. Enter kiosk mode. Home/Recents/Back are blocked, status bar and
   keyguard are hidden. Exit with the operator PIN (default `1234`).
6. Reboot with kiosk mode on: the app relaunches straight into the
   locked UI.

To remove device owner again:

```bash
adb shell dpm remove-active-admin com.kpld.kioskdemo/.KioskAdminReceiver
```

## Build

```bash
./gradlew assembleDebug
```

- Kotlin 2.0.20, AGP 8.5.2, compileSdk/targetSdk 34, minSdk 26
- A throwaway demo keystore is committed (`demo-debug.keystore`) so
  every build signs identically and overlay installs keep working.
  Never ship production builds with it.

## Notes for production use

- The exit PIN lives in `SharedPreferences` for demo simplicity;
  production builds should verify it server-side or in encrypted
  storage, with attempt throttling.
- Real deployments usually add: managed configuration from an MDM
  server, silent app updates via `PackageInstaller`, network usage
  logging, and a watchdog service. The policy layer here is the part
  those features hang off.
- `lockTaskMode="if_whitelisted"` in the manifest plus the HOME
  category is what lets the app act as the device's home screen.
