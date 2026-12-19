package io.github.soclear.oneuix.hook

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.os.Build
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface
import io.github.soclear.oneuix.hook.util.reflect
import io.github.soclear.oneuix.hook.util.xlog

@SuppressLint("PrivateApi")
object Android {
    @SuppressLint("BlockedPrivateApi")
    context(xposedModule: XposedModule)
    fun setBlockableNotificationChannel() {
        try {
            val notificationChannelClass = NotificationChannel::class.java

            notificationChannelClass.declaredConstructors.forEach {
                xposedModule.hook(it).intercept { chain ->
                    val result = chain.proceed()
                    chain.thisObject.reflect["mBlockableSystem"] = true
                    chain.thisObject.reflect["mImportanceLockedByOEM"] = false
                    chain.thisObject.reflect["mImportanceLockedDefaultApp"] = false
                    result
                }
            }

            notificationChannelClass
                .getDeclaredMethod("setBlockable", Boolean::class.javaPrimitiveType)
                .let { xposedModule.hook(it) }
                .intercept { chain ->
                    val newArgs = chain.args.toTypedArray()
                    newArgs[0] = true
                    chain.proceed(newArgs)
                }

            notificationChannelClass
                .getDeclaredMethod("setImportanceLockedByOEM", Boolean::class.javaPrimitiveType)
                .let { xposedModule.hook(it) }
                .intercept { chain ->
                    val newArgs = chain.args.toTypedArray()
                    newArgs[0] = false
                    chain.proceed(newArgs)
                }

            notificationChannelClass
                .getDeclaredMethod("setImportanceLockedByCriticalDeviceFunction", Boolean::class.javaPrimitiveType)
                .let { xposedModule.hook(it) }
                .intercept { chain ->
                    val newArgs = chain.args.toTypedArray()
                    newArgs[0] = false
                    chain.proceed(newArgs)
                }
        } catch (t: Throwable) {
            xlog(t)
        }
    }


    context(xposedModule: XposedModule, param: XposedModuleInterface.SystemServerStartingParam)
    fun setMaxNeverKilledAppNum(num: Int) {
        try {
            param.classLoader.loadClass("com.android.server.am.DynamicHiddenApp").reflect["MAX_NEVERKILLEDAPP_NUM"] =
                num
        } catch (t: Throwable) {
            xlog(t)
        }
    }


    // 解除国行/港版对 GMS（含 FCM 推送）的网络限制
    context(xposedModule: XposedModule, param: XposedModuleInterface.SystemServerStartingParam)
    fun liftFcmNetworkLimit() {
        try {
            param.classLoader
                .loadClass("com.android.server.alarm.GmsAlarmManager")
                .constructors
                .forEach {
                    xposedModule.hook(it).intercept { chain ->
                        val result = chain.proceed()
                        chain.thisObject.reflect["isChinaMode"] = false
                        chain.thisObject.reflect["isHongKongMode"] = false
                        result
                    }
                }
        } catch (t: Throwable) {
            xlog(t)
        }
    }

    // 禁用每 72 小时验证锁屏密码
    context(xposedModule: XposedModule, param: XposedModuleInterface.SystemServerStartingParam)
    fun disablePinVerifyPer72h() {
        try {
            param.classLoader
                .loadClass("com.android.server.locksettings.LockSettingsStrongAuth")
                .declaredMethods
                .filter { it.name == "rescheduleStrongAuthTimeoutAlarm" }
                .forEach {
                    xposedModule.hook(it).intercept { null }
                }
        } catch (t: Throwable) {
            xlog(t)
        }
    }

    context(xposedModule: XposedModule, param: XposedModuleInterface.SystemServerStartingParam)
    fun disableLowBatteryDimming() {
        for (name in listOf("DisplayPowerController", "DisplayPowerController2")) {
            val controller = runCatching {
                param.classLoader.loadClass("com.android.server.display.$name")
            }.getOrNull() ?: continue
            // Newer One UI already exposes auto_dim_screen in Battery settings.
            if (controller.declaredFields.any { it.name == "mForceDimSettingEnabled" }) continue

            try {
                val method = controller.declaredMethods.first { it.name == "requestPowerState" }
                val requestClass = method.parameterTypes[0]
                val copyConstructor = requestClass.getConstructor(requestClass)
                val critical = requestClass.getField("batteryLevelCritical")
                xposedModule.hook(method).intercept { chain ->
                    val request = chain.args[0]
                    if (critical.getBoolean(request)) {
                        val copy = copyConstructor.newInstance(request)
                        critical.setBoolean(copy, false)
                        val args = chain.args.toTypedArray()
                        args[0] = copy
                        chain.proceed(args)
                    } else {
                        chain.proceed()
                    }
                }
            } catch (t: Throwable) {
                xlog(t)
            }
        }
    }

    // 移除充电器时禁止亮屏
    // PowerManagerService.updateIsPoweredLocked 在插拔充电器时会调用 wakePowerGroupLocked 点亮屏幕，
    // 唤醒理由字符串为 "android.server.power:PLUGGED:" + mIsPowered。
    // 拔出充电器时 mIsPowered 为 false，拦截该次唤醒即可（插入仍正常亮屏）。
    context(xposedModule: XposedModule, param: XposedModuleInterface.SystemServerStartingParam)
    fun disableScreenWakeOnPowerUnplugged() {
        try {
            param.classLoader
                .loadClass("com.android.server.power.PowerManagerService")
                .declaredMethods
                .filter { it.name == "wakePowerGroupLocked" }
                .forEach {
                    xposedModule.hook(it).intercept { chain ->
                        if (chain.args.getOrNull(3) == "android.server.power:PLUGGED:false") {
                            null
                        } else {
                            chain.proceed()
                        }
                    }
                }
        } catch (t: Throwable) {
            xlog(t)
        }
    }

    context(xposedModule: XposedModule, param: XposedModuleInterface.SystemServerStartingParam)
    fun disableSafeMediaVolume() {
        try {
            val helper = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                param.classLoader.loadClass("com.android.server.audio.SoundDoseHelper")
            } else {
                param.classLoader.loadClass("com.android.server.audio.AudioService")
            }
            // 三星在蓝牙重连时单独检查蓝牙状态。仅修改内存，不覆盖系统保存的状态。
            val states = helper.declaredFields.filter {
                it.name == "mSafeMediaVolumeState" || it.name == "mSafeMediaVolumeStateForBlueTooth"
            }.onEach { it.isAccessible = true }

            // 部分 One UI 8.5 固件将构造逻辑内联到 AudioService$Lifecycle，两个状态赋值后才调用 initCsd。
            val initializers = helper.declaredConstructors.toList().ifEmpty {
                listOf(helper.getDeclaredMethod("initCsd"))
            }
            initializers.forEach { initializer ->
                xposedModule.hook(initializer).intercept { chain ->
                    val result = chain.proceed()
                    states.forEach { it.setInt(chain.thisObject, 1) } // SAFE_MEDIA_VOLUME_DISABLED
                    result
                }
            }

            helper.declaredMethods
                .filter { it.name == "updateSafeMediaVolume_l" || it.name == "onConfigureSafeVolume" }
                .forEach { xposedModule.hook(it).intercept { null } }
        } catch (t: Throwable) {
            xlog(t)
        }
    }

    context(xposedModule: XposedModule, param: XposedModuleInterface.SystemServerStartingParam)
    fun removeAasaInstallRestriction() {
        try {
            param.classLoader
                .loadClass("com.android.server.asks.ASKSManagerService")
                .declaredMethods
                .filter { it.name == "verifyToken" }
                .forEach {
                    xposedModule.hook(it).intercept { chain -> 0 }
                }
        } catch (t: Throwable) {
            xlog(t)
        }
    }
}
