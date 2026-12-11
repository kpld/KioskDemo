# Kiosk Demo — Android Enterprise 设备所有者锁定演示（Kotlin）

一个小而完整的 Kotlin 应用，演示 kiosk、数字标牌、机顶盒部署背后的
设备管控层：将应用配置为**设备所有者（device owner）**，用
**lock task 模式**钉住界面，通过 `DevicePolicyManager` 强制
**用户限制**，并在重启后自动拉起。

无 AndroidX、无第三方依赖，只用框架 API；界面用代码构建，
整个示例四个 Kotlin 文件读完。

## 演示内容

| 能力 | API |
|---|---|
| 设备所有者配置 | `DeviceAdminReceiver`、`dpm set-device-owner` |
| Lock task（kiosk）模式 | `setLockTaskPackages`、`startLockTask()`、`LOCK_TASK_FEATURE_NONE` |
| 状态栏/锁屏禁用 | `setStatusBarDisabled`、`setKeyguardDisabled` |
| 用户限制 | `addUserRestriction`——恢复出厂、安装、卸载、安全模式、USB 调试、账号变更 |
| 防卸载 | `setUninstallBlocked` |
| 插电常亮 | 经 `setGlobalSetting` 写 `STAY_ON_WHILE_PLUGGED_IN` |
| 开机自启 | `BOOT_COMPLETED` 接收器 + HOME 类别 |
| PIN 退出 | 输对运维 PIN 才能 `stopLockTask()` |
| 优雅降级 | 未配置 device owner 时退回屏幕固定，策略开关只报告状态不崩溃 |

主界面实时显示配置状态（device owner / admin / lock task）、
设备型号与 Android 版本，每个限制一个开关并标注底层
`UserManager` 键名。

## 试用

1. 在备用机或模拟器上安装 APK。
2. 打开应用即可运行；Enter Kiosk 使用屏幕固定。
3. 完整锁定：恢复出厂、跳过账号登录、装 APK，然后配置
   device owner：

   ```bash
   adb shell dpm set-device-owner com.kpld.kioskdemo/.KioskAdminReceiver
   ```

4. 重新打开应用：device owner 显示 **YES**，配置卡片消失，
   所有限制开关由系统强制执行。
5. 进入 kiosk 模式：Home/最近任务/返回被屏蔽，状态栏与锁屏
   隐藏。用运维 PIN 退出（默认 `1234`）。
6. kiosk 模式下重启：应用自动拉起并回到锁定界面。

移除 device owner：

```bash
adb shell dpm remove-active-admin com.kpld.kioskdemo/.KioskAdminReceiver
```

## 构建

```bash
./gradlew assembleDebug
```

- Kotlin 2.0.20、AGP 8.5.2、compileSdk/targetSdk 34、minSdk 26
- 仓库内附一次性演示 keystore（`demo-debug.keystore`），保证每次
  构建签名一致、可覆盖安装。生产构建切勿使用。

## 生产环境说明

- 退出 PIN 为演示方便存在 `SharedPreferences`；生产环境应服务端
  校验或加密存储，并做尝试次数限制。
- 真实部署通常还会加：MDM 服务器下发托管配置、
  `PackageInstaller` 静默更新、网络用量日志、看门狗服务。
  本示例的策略层正是这些功能挂载的基础。
- Manifest 里的 `lockTaskMode="if_whitelisted"` 加 HOME 类别，
  是应用能充当设备主屏幕的关键。
