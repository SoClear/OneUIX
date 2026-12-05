package io.github.soclear.oneuix.hook

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import io.github.libxposed.api.XposedModule
import io.github.soclear.oneuix.common.Package
import io.github.soclear.oneuix.hook.util.afterAttachTry
import io.github.soclear.oneuix.hook.util.longVersionCode
import io.github.soclear.oneuix.hook.util.xlog

object HoneyPlayPlus {
    private const val MAIN = Package.HONEY_PLAY_PLUS + ".main.ui.MainFragment"
    private const val FAST_FORWARD = "g7.o"
    private const val STUB = Package.HONEY_PLAY_PLUS + ".data.stub."

    context(module: XposedModule)
    fun restoreCpuSettings() = afterAttachTry {
        if (longVersionCode != 430000038L) return@afterAttachTry
        val gos = Package.GAME_OPTIMIZING_SERVICE
        val platform = classLoader.loadClass("$gos.util.j")
        val oneUi = platform.getDeclaredMethod("a").invoke(null) as Int
        if (oneUi < 80500 || platform.getDeclaredMethod("d").invoke(null) != true) return@afterAttachTry

        // In this GOS build z() contains only the One UI and country checks.
        val capability = classLoader.loadClass("$gos.feature.ipm.k").getDeclaredMethod("z")
        require(capability.returnType == Boolean::class.javaPrimitiveType)
        module.deoptimize(classLoader.loadClass("$gos.endpoint.e").getDeclaredMethod("c"))
        module.hook(capability).intercept { true }

        // CATEGORY_CHANGED (o) delegates promotion to the install handler (s).
        // Let only that handler read the new PM category instead of the CN server list.
        val controller = classLoader.loadClass("$gos.controller.j")
        val network = classLoader.loadClass("$gos.network.j")
        val userId = Integer.TYPE
        val onCategoryChanged = controller.getDeclaredMethod("o", String::class.java, userId, network)
        val onInstalled = controller.getDeclaredMethod("s", Context::class.java, String::class.java, userId, network)
        module.deoptimize(onCategoryChanged)
        module.deoptimize(onInstalled)
        module.hook(network.getDeclaredMethod("u")).intercept { chain ->
            val callers = Throwable().stackTrace.filter { it.className == controller.name }
            if (callers.getOrNull(0)?.methodName == "s" && callers.getOrNull(1)?.methodName == "o") {
                false
            } else {
                chain.proceed()
            }
        }
        syncSavedCategories(this, network)
    }

    context(module: XposedModule)
    private fun syncSavedCategories(context: Context, network: Class<*>) {
        val gos = Package.GAME_OPTIMIZING_SERVICE
        val loader = context.classLoader
        val pm = context.packageManager
        val getCategories = pm.javaClass.getMethod("getAppCategoryInfos", String::class.java)
        val effectiveCategory = loader.loadClass("$gos.util.e")
            .getDeclaredMethod("f", Array<String>::class.java).apply { isAccessible = true }

        fun explicitGames(): Set<String> {
            val categories = getCategories.invoke(pm, null as String?) as? Map<*, *> ?: return emptySet()
            return buildSet {
                for ((pkg, value) in categories) {
                    val fields = value as? Array<*> ?: continue
                    // PM field 2 is the user hint. GOS also checks higher-priority overrides.
                    if (pkg is String && fields.getOrNull(2) == "0" && effectiveCategory.invoke(null, fields) == 0) {
                        add(pkg)
                    }
                }
            }
        }

        val onCreate = loader.loadClass("$gos.app.App").getDeclaredMethod("onCreate")
        module.hook(onCreate).intercept { chain ->
            val result = chain.proceed()
            Thread({
                try {
                    for (pkg in explicitGames()) {
                        // Use GOS's serial service queue. It rechecks installation and
                        // the live PM category, and skips records that already agree.
                        context.startService(Intent().setClassName(gos, "$gos.service.GameIntentService")
                            .putExtra("type", 15)
                            .putExtra("changeType", 9)
                            .putExtra("pkgName", pkg))
                    }
                } catch (e: Exception) {
                    xlog(e)
                }
            }, "OneUIX-GosCategories").start()
            result
        }

        val categoryBatch = GosCategoryBatch(loader.loadClass("$gos.network.response.CategoryResponse"))
        val refresh = loader.loadClass("$gos.controller.c").getDeclaredMethod(
            "Z", Context::class.java, network, List::class.java, String::class.java
        )
        module.deoptimize(refresh)
        // Z consumes this batch for both new and existing rows. Correct category-only
        // replies before GOS decides which feature rows to insert or delete.
        module.hook(network.getDeclaredMethod("l", List::class.java, String::class.java)).intercept { chain ->
            val original = chain.proceed() as? List<*> ?: return@intercept null
            try {
                categoryBatch.preserveGames(original, explicitGames())
            } catch (e: Exception) {
                xlog(e)
                original
            }
        }
    }

    context(module: XposedModule)
    fun restoreMenus(category: Boolean, fastForward: Boolean) = afterAttachTry(category || fastForward) {
        if (longVersionCode != 200029000L) return@afterAttachTry

        val countryCheck = classLoader.loadClass("v5.c").getDeclaredMethod("c")
        require(countryCheck.returnType == Boolean::class.javaPrimitiveType)
        val menus = buildSet<Pair<String, String>> {
            fun includeCaller(owner: String, name: String, vararg parameters: Class<*>) {
                try {
                    val method = classLoader.loadClass(owner).getDeclaredMethod(name, *parameters)
                    module.deoptimize(method)
                    add(owner to name)
                } catch (e: ReflectiveOperationException) {
                    xlog(e)
                }
            }
            if (category) includeCaller(MAIN, "D", LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java)
            if (fastForward) includeCaller(FAST_FORWARD, "invokeSuspend", Any::class.java)
        }
        if (menus.isEmpty()) return@afterAttachTry

        module.hook(countryCheck).intercept { chain ->
            // Use the closest of the four verified DEX callers. An update request
            // nested inside the fragment must still use the device's actual CSC.
            val caller = Throwable().stackTrace.firstOrNull {
                when (it.className) {
                    MAIN -> it.methodName == "D"
                    FAST_FORWARD -> it.methodName == "invokeSuspend"
                    STUB + "RetrofitClient" -> it.methodName == "getUrl"
                    STUB + "StubUtil" -> it.methodName == "getSecondaryUniqueId"
                    else -> false
                }
            }
            if (caller != null && (caller.className to caller.methodName) in menus) false else chain.proceed()
        }
    }
}
