package io.github.soclear.oneuix.hook

import android.content.Context
import android.util.Log
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface
import io.github.soclear.oneuix.common.Package
import io.github.soclear.oneuix.common.Preference
import io.github.soclear.oneuix.common.Preference.Camera.MenuFeature
import io.github.soclear.oneuix.hook.util.HookConfig
import io.github.soclear.oneuix.hook.util.afterAttach
import io.github.soclear.oneuix.hook.util.getHookConfig
import io.github.soclear.oneuix.hook.util.longVersionCode
import io.github.soclear.oneuix.hook.util.xlog
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.wrap.DexClass
import org.luckypray.dexkit.wrap.DexField
import org.luckypray.dexkit.wrap.DexMethod
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Modifier
import java.util.EnumMap

object Camera {
    private const val HOOK_CONFIG_FILE_NAME = "camera_hook_config.json"
    private const val SUPPORT_THERMISTOR_TEMPERATURE = "SUPPORT_THERMISTOR_TEMPERATURE"

    context(xposedModule: XposedModule, param: XposedModuleInterface.PackageReadyParam)
    fun setBooleanFeature(preference: Preference.Camera) {
        if (param.packageName != Package.CAMERA) {
            return
        }
        val overrides = buildMap {
            for (feature in preference.menuFeatures) {
                put(feature.name, true)
            }
            if (preference.disableCameraTemperatureCheck) {
                put(SUPPORT_THERMISTOR_TEMPERATURE, false)
            }
        }
        afterAttach {
            xlog("Camera flags: versionCode=$longVersionCode, requested=$overrides", priority = Log.INFO)
            if (overrides.isEmpty()) return@afterAttach

            val file = File(filesDir, HOOK_CONFIG_FILE_NAME)
            val hookConfig = getHookConfig(file) { getHookConfigFromDexKit() }
            if (hookConfig == null) {
                xlog("Camera flags: feature hook not found", priority = Log.WARN)
                return@afterAttach
            }
            setBooleanFeature(hookConfig, overrides)
        }
    }

    context(xposedModule: XposedModule)
    private fun Context.setBooleanFeature(
        hookConfig: CameraHookConfig,
        overrides: Map<String, Boolean>,
    ) {
        val enumValueOfMethod = DexMethod(hookConfig.booleanFeatureEnumValueOfMethod)
            .getMethodInstance(classLoader)
        val supportShutterSoundMenuEnum = enumValueOfMethod(
            null, MenuFeature.SUPPORT_SHUTTER_SOUND_MENU.name
        )

        fun getBooleanFeatureMap(thisObject: Any): Any =
            hookConfig.booleanFeatureMapField
                ?.let {
                    DexField(it)
                        .getFieldInstance(classLoader)
                        .get(thisObject)
                }
                ?: thisObject
                    .javaClass
                    .declaredFields
                    .filter { EnumMap::class.java.isAssignableFrom(it.type) }
                    .first {
                        it.isAccessible = true
                        val enumMap = it.get(thisObject) as EnumMap<*, *>
                        enumMap[supportShutterSoundMenuEnum] is Boolean
                    }
                    .also {
                        val newHookConfig =
                            hookConfig.copy(booleanFeatureMapField = DexField(it).serialize())
                        val string = Json.encodeToString(newHookConfig)
                        File(filesDir, HOOK_CONFIG_FILE_NAME).writeText(string)
                    }
                    .get(thisObject)

        val interceptor = XposedInterface.Hooker { chain ->
            val result = chain.proceed()
            try {
                @Suppress("UNCHECKED_CAST")
                val booleanFeatureMap = getBooleanFeatureMap(chain.thisObject) as MutableMap<Any, Boolean>
                val changes = overrides.entries.joinToString("\n") { (name, enabled) ->
                    val feature = try {
                        enumValueOfMethod(null, name)
                    } catch (e: InvocationTargetException) {
                        if (e.cause !is IllegalArgumentException) throw e
                        return@joinToString "$name: not present in camera APK"
                    }
                    val original = booleanFeatureMap.put(feature, enabled)
                    "$name: $original -> $enabled"
                }
                xlog("Camera flags: applied overrides\n$changes", priority = Log.INFO)
            } catch (t: Throwable) {
                xlog("Camera flags: failed to apply overrides", t)
            }
            result
        }

        try {
            if (hookConfig.initializeBooleanFeatureMapMethod.contains("<init>")) {
                val clazz =
                    DexClass(hookConfig.deviceFeatureClass).getInstance(classLoader)
                clazz.declaredConstructors.forEach { constructor ->
                    xposedModule.hook(constructor).intercept(interceptor)
                }
            } else {
                val method = DexMethod(hookConfig.initializeBooleanFeatureMapMethod)
                    .getMethodInstance(classLoader)
                xposedModule.hook(method).intercept(interceptor)
            }
        } catch (t: Throwable) {
            xlog("Camera flags: failed to install feature hook", t)
        }
    }

    @Serializable
    private data class CameraHookConfig(
        override val versionCode: Long,
        val deviceFeatureClass: String,
        val initializeBooleanFeatureMapMethod: String,
        val booleanFeatureMapField: String?,
        val booleanFeatureEnumValueOfMethod: String,
    ) : HookConfig

    private fun Context.getHookConfigFromDexKit(): CameraHookConfig? {
        System.loadLibrary("dexkit")
        DexKitBridge.create(classLoader, true).use { bridge ->
            val excludes = listOf("androidx", "camera", "co", "com", "kotlin", "vizinsight")
            val usingString = "initializeBooleanFeatureMap : Tag size = "

            val deviceFeatureClassData = bridge.findClass {
                // class DeviceFeature
                excludePackages(excludes)
                matcher {
                    usingStrings(usingString)
                }
            }.singleOrNull() ?: return null

            val initializeBooleanFeatureMapMethodData = deviceFeatureClassData.findMethod {
                matcher {
                    returnType = "void"
                    paramCount = 0
                    usingStrings(usingString)
                }
            }.singleOrNull() ?: return null

            val booleanFeatureMapFieldData = deviceFeatureClassData.findField {
                matcher {
                    modifiers = Modifier.FINAL
                    type(EnumMap::class.java)
                    addReadMethod(initializeBooleanFeatureMapMethodData.descriptor)
                }
            }.singleOrNull()

            val booleanTagValueOfMethodData = bridge.findClass {
                // enum BooleanTag
                excludePackages(excludes)
                matcher {
                    modifiers = Modifier.PUBLIC or Modifier.FINAL
                    superClass = "java.lang.Enum"
                    usingStrings(
                        MenuFeature.SUPPORT_SHUTTER_SOUND_MENU.name,
                        MenuFeature.SUPPORT_AUTO_HDR_MENU.name,
                    )
                }
            }.findMethod {
                matcher { name = "valueOf" }
            }.singleOrNull() ?: return null

            return CameraHookConfig(
                versionCode = longVersionCode,
                deviceFeatureClass = deviceFeatureClassData.toDexClass().serialize(),
                initializeBooleanFeatureMapMethod = initializeBooleanFeatureMapMethodData.toDexMethod()
                    .serialize(),
                booleanFeatureMapField = booleanFeatureMapFieldData?.toDexField()?.serialize(),
                booleanFeatureEnumValueOfMethod = booleanTagValueOfMethodData.toDexMethod()
                    .serialize(),
            )
        }
    }
}
