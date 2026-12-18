package io.github.soclear.oneuix.hook.systemui

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Color
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface
import io.github.soclear.oneuix.common.ONE_UI_VERSION
import io.github.soclear.oneuix.common.Package
import io.github.soclear.oneuix.hook.util.TraditionalChineseCalendar
import io.github.soclear.oneuix.hook.util.afterAttachTry
import io.github.soclear.oneuix.hook.util.reflect
import io.github.soclear.oneuix.hook.util.xlog
import java.util.Locale
import java.util.function.DoubleSupplier
import kotlin.math.roundToInt

@SuppressLint("PrivateApi")
object QS {
    enum class QsBar {
        MediaPlayer,
        NearbyDevicesAndDeviceControl,
        SecurityFooter,
        DataUsage,
        SmartViewAndModes,
    }


    context(xposedModule: XposedModule)
    fun hideQuickQsTiles() = afterAttachTry(
        Build.VERSION.SDK_INT == Build.VERSION_CODES.UPSIDE_DOWN_CAKE && ONE_UI_VERSION in 60100 until 70000
    ) {
        val controllerClass = classLoader.loadClass("com.android.systemui.qs.SecQuickQSPanelController")
        val resourcePickerClass = classLoader.loadClass("com.android.systemui.qs.SecQSPanelResourcePicker")
        val bottomMarginMethod = resourcePickerClass.getDeclaredMethod(
            "getQuickQSCommonBottomMargin", Context::class.java
        )
        // Called once by SecQSPanelControllerBase.onInit, before the first measurement.
        val createLayoutMethod = controllerClass.getDeclaredMethod("getOrCreateTileLayout")
        xposedModule.hook(createLayoutMethod).intercept { chain ->
            val tileLayout = chain.proceed() as View
            val panel = chain.thisObject.reflect["mView"] as View
            val heightSupplier = panel.reflect["mMeasuredHeightSupplier"] as DoubleSupplier

            // Keep the layout for QsOpenAnimator's open_anim lookup; GONE also removes its margin.
            tileLayout.visibility = View.GONE
            // The supplier independently adds the QQS row's bottom margin, even when it is GONE.
            // Preserve the heights of collapsed brightness/media/device bars and read the margin
            // on every measurement so density and orientation changes still use current resources.
            panel.reflect["mMeasuredHeightSupplier"] = DoubleSupplier {
                val bottomMargin = bottomMarginMethod.invoke(null, panel.context) as Int
                (heightSupplier.asDouble - bottomMargin).coerceAtLeast(0.0)
            }
            tileLayout
        }
    }

    context(xposedModule: XposedModule)
    fun hideDeviceControlQsTile() = afterAttachTry(Build.VERSION.SDK_INT == Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val qsTileHostClass = classLoader.loadClass("com.android.systemui.qs.QSTileHost")
        val createTileMethod = qsTileHostClass.getDeclaredMethod("createTile", String::class.java)
        xposedModule.hook(createTileMethod).intercept { chain ->
            if (chain.args.firstOrNull() == "DeviceControl") {
                null
            } else {
                chain.proceed()
            }
        }
    }

    context(xposedModule: XposedModule)
    fun hideSmartViewQsTile() = afterAttachTry(Build.VERSION.SDK_INT == Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val qsTileHostClass = classLoader.loadClass("com.android.systemui.qs.QSTileHost")
        val createTileMethod = qsTileHostClass.getDeclaredMethod("createTile", String::class.java)
        xposedModule.hook(createTileMethod).intercept { chain ->
            if (chain.args.firstOrNull() == "custom(com.samsung.android.smartmirroring/.tile.SmartMirroringTile)") {
                null
            } else {
                chain.proceed()
            }
        }
    }

    // Hide the persistent "Audio Eraser" banner shown at the top of the QS panel
    // while some media apps are playing. Only AudioEraser items are removed from the
    // banner list; other banners (MicMode, VideoCallEffect, ...) are kept.
    context(xposedModule: XposedModule)
    fun hideAudioEraserBanner() = afterAttachTry(ONE_UI_VERSION >= 80500) {
        val audioEraserClassName =
            "com.android.systemui.samsung.quicksetting.ui.banner.AudioEraser"
        classLoader
            .loadClass($$"com.android.systemui.samsung.quicksetting.ui.banner.TopBannerViewModel$1$2")
            .declaredMethods
            .filter { it.name == "invokeSuspend" }
            .forEach { method ->
                xposedModule.hook(method).intercept { chain ->
                    try {
                        val continuation = chain.thisObject
                        val banners = continuation.reflect[$$"L$0"] as? List<*>
                        if (banners != null) {
                            val filtered = banners.filterNot {
                                it != null && it.javaClass.name == audioEraserClassName
                            }
                            if (filtered.size != banners.size) {
                                continuation.reflect[$$"L$0"] = filtered
                            }
                        }
                    } catch (t: Throwable) {
                        xlog(t)
                    }
                    chain.proceed()
                }
            }
    }

    // related classes: BarFactory BarController  BarOrderInteractor
    context(xposedModule: XposedModule)
    fun hideQsBar(qsBarSet: Set<QsBar>) =
        afterAttachTry(qsBarSet.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            val hideBarCallback = XposedInterface.Hooker { chain ->
                val result = chain.proceed()
                val view = chain.thisObject.reflect["mBarRootView"] as? View
                view?.visibility = View.GONE
                result
            }

            if (QsBar.NearbyDevicesAndDeviceControl in qsBarSet && ONE_UI_VERSION < 80500) {
                try {
                    if (applicationInfo.targetSdkVersion >= Build.VERSION_CODES.BAKLAVA) {
                        val bottomLargeTileBarClass = classLoader.loadClass(
                            "com.android.systemui.qs.bar.BottomLargeTileBar"
                        )
                        val showBarMethod = bottomLargeTileBarClass.getDeclaredMethod(
                            "showBar",
                            Boolean::class.javaPrimitiveType
                        )
                        xposedModule.hook(showBarMethod).intercept(hideBarCallback)
                    } else {
                        val largeTileBarClass = classLoader.loadClass(
                            "com.android.systemui.qs.bar.LargeTileBar"
                        )
                        val updateLayoutMethod = largeTileBarClass.getDeclaredMethod(
                            "updateLayout",
                            LinearLayout::class.java
                        )
                        xposedModule.hook(updateLayoutMethod).intercept { chain ->
                            val result = chain.proceed()
                            val string = chain.thisObject.reflect["TAG"] as? String
                            if (string == "BottomLargeTileBar") {
                                val view = chain.thisObject.reflect["mBarRootView"] as? View
                                view?.visibility = View.GONE
                            }
                            result
                        }
                    }
                } catch (t: Throwable) {
                    xlog(t)
                }
            }

            if (QsBar.MediaPlayer in qsBarSet && ONE_UI_VERSION < 80500) {
                try {
                    val qsMediaPlayerBarClass = classLoader.loadClass(
                        "com.android.systemui.qs.bar.QSMediaPlayerBar"
                    )
                    val inflateViewsMethod = qsMediaPlayerBarClass.getDeclaredMethod(
                        "inflateViews",
                        ViewGroup::class.java
                    )
                    xposedModule.hook(inflateViewsMethod).intercept(hideBarCallback)

                    @SuppressLint("DiscouragedApi")
                    val barId = resources.getIdentifier("brightness_media_device_bar", "id", Package.SYSTEMUI)
                    val setBarsToPanel = classLoader.loadClass("com.android.systemui.qs.QSPanelHost")
                        .getDeclaredMethod("setBarsToPanel", List::class.java)
                    xposedModule.hook(setBarsToPanel).intercept { chain ->
                        for (row in chain.args[0] as List<*>) {
                            if (row !is LinearLayout || row.childCount != 1) continue
                            val bar = row.getChildAt(0)
                            if (bar.id != barId) continue
                            // Let the lone slider card take the whole landscape row.
                            row.weightSum = 0f
                            (bar.layoutParams as LinearLayout.LayoutParams).marginEnd = 0
                        }
                        chain.proceed()
                    }
                } catch (t: Throwable) {
                    xlog(t)
                }
            }

            if (QsBar.SecurityFooter in qsBarSet) {
                try {
                    if (ONE_UI_VERSION >= 80500) {
                        val bottomBannerTransformClass = runCatching {
                            classLoader.loadClass(
                                $$"com.android.systemui.samsung.quicksetting.ui.banner.BottomBannerViewModel$1$1"
                            )
                        }.getOrNull()
                        bottomBannerTransformClass?.declaredMethods
                            ?.filter { it.name == "invoke" }
                            ?.forEach { method ->
                                xposedModule.hook(method).intercept { chain ->
                                    if (chain.args.getOrNull(1) is Boolean) {
                                        val newArgs = chain.args.toTypedArray()
                                        newArgs[1] = false
                                        chain.proceed(newArgs)
                                    } else {
                                        chain.proceed()
                                    }
                                }
                            }
                    } else if (applicationInfo.targetSdkVersion >= Build.VERSION_CODES.BAKLAVA) {
                        val barItemImplClass = classLoader.loadClass(
                            "com.android.systemui.qs.bar.BarItemImpl"
                        )
                        val showBarMethod = barItemImplClass.getDeclaredMethod(
                            "showBar",
                            Boolean::class.javaPrimitiveType
                        )
                        xposedModule.hook(showBarMethod).intercept { chain ->
                            val tag = chain.thisObject.reflect["TAG"]
                            if (tag == "SecurityFooterBar") {
                                val newArgs = chain.args.toTypedArray()
                                newArgs[0] = false
                                chain.proceed(newArgs)
                            } else {
                                chain.proceed()
                            }
                        }
                    } else {
                        val securityFooterBarClass = classLoader.loadClass(
                            "com.android.systemui.qs.bar.SecurityFooterBar"
                        )
                        val onVisibilityChangedMethod = securityFooterBarClass.getDeclaredMethod(
                            "onVisibilityChanged",
                            Int::class.javaPrimitiveType
                        )
                        xposedModule.hook(onVisibilityChangedMethod).intercept(hideBarCallback)
                    }
                } catch (t: Throwable) {
                    xlog(t)
                }
            }

            if (QsBar.DataUsage in qsBarSet) {
                try {
                    if (ONE_UI_VERSION >= 80500) {
                        val bottomBannerTransformClass = runCatching {
                            classLoader.loadClass(
                                $$"com.android.systemui.samsung.quicksetting.ui.banner.BottomBannerViewModel$1$1"
                            )
                        }.getOrNull()
                        bottomBannerTransformClass?.declaredMethods
                            ?.filter { it.name == "invoke" }
                            ?.forEach { method ->
                                xposedModule.hook(method).intercept { chain ->
                                    if (chain.args.getOrNull(2) is Boolean) {
                                        val newArgs = chain.args.toTypedArray()
                                        newArgs[2] = false
                                        chain.proceed(newArgs)
                                    } else {
                                        chain.proceed()
                                    }
                                }
                            }
                    } else {
                        val dataUsageBarClass = classLoader.loadClass(
                            "com.android.systemui.qs.bar.DataUsageBar"
                        )
                        val isAvailableMethod = dataUsageBarClass.getDeclaredMethod("isAvailable")
                        xposedModule.hook(isAvailableMethod).intercept { false }
                    }
                } catch (t: Throwable) {
                    xlog(t)
                }
            }

            if (QsBar.SmartViewAndModes in qsBarSet && ONE_UI_VERSION < 80500) {
                try {
                    val barItemImplClass = classLoader.loadClass(
                        "com.android.systemui.qs.bar.BarItemImpl"
                    )
                    val showBarMethod = barItemImplClass.getDeclaredMethod(
                        "showBar",
                        Boolean::class.javaPrimitiveType
                    )
                    xposedModule.hook(showBarMethod).intercept { chain ->
                        val tag = chain.thisObject.reflect["TAG"]
                        if (tag == "SmartViewLargeTileBar") {
                            val newArgs = chain.args.toTypedArray()
                            newArgs[0] = false
                            chain.proceed(newArgs)
                        } else {
                            chain.proceed()
                        }
                    }
                } catch (t: Throwable) {
                    xlog(t)
                }
            }

            // 横屏
            try {
                if (ONE_UI_VERSION >= 80500) return@afterAttachTry
                val nearbyDevicesAndDeviceControl = QsBar.NearbyDevicesAndDeviceControl in qsBarSet
                val smartViewAndModes = QsBar.SmartViewAndModes in qsBarSet
                if (!nearbyDevicesAndDeviceControl && !smartViewAndModes) {
                    return@afterAttachTry
                }
                val topLargeTileBarClass = classLoader.loadClass(
                    "com.android.systemui.qs.bar.TopLargeTileBar"
                )
                val tileRecordClass = classLoader.loadClass(
                    $$"com.android.systemui.qs.SecQSPanelControllerBase$TileRecord"
                )
                val addTileMethod = topLargeTileBarClass.getDeclaredMethod("addTile", tileRecordClass)
                xposedModule.hook(addTileMethod).intercept { chain ->
                    val tile = chain.args[0]?.reflect?.get("tile")
                    val tileSpec = tile?.reflect?.call("getTileSpec")
                    val flag = when (tileSpec) {
                        "DeviceControl" if nearbyDevicesAndDeviceControl -> true
                        "custom(com.samsung.android.mydevice/.quicksettings.MyDeviceTileService)" if nearbyDevicesAndDeviceControl -> true
                        "custom(com.samsung.android.smartmirroring/.tile.SmartMirroringTile)" if smartViewAndModes -> true
                        "custom(com.samsung.android.app.routines/.LifestyleModeTile)" if smartViewAndModes -> true
                        else -> false
                    }
                    if (flag) {
                        null
                    } else {
                        chain.proceed()
                    }
                }
            } catch (t: Throwable) {
                xlog(t)
            }
        }

    context(xposedModule: XposedModule)
    fun expandQsSlidersInLandscape() = afterAttachTry(ONE_UI_VERSION >= 80500) {
        val qs = "com.android.systemui.samsung.quicksetting"
        val groupClass = classLoader.loadClass("$qs.domain.model.GroupSpannable")
        val placeTiles = classLoader.loadClass("$qs.ui.base.reorder.TilePackingKt")
            .declaredMethods.single { it.name == "placeTiles" }

        fun Any.tileType() = reflect["gridTileItem"]?.reflect?.call("getType")

        fun widenSliders(group: Any, extraColumns: Int) {
            for (item in group.reflect["spannableList"] as List<*>) {
                if (item == null) continue
                if (groupClass.isInstance(item)) {
                    // One UI 9 groups each slider with its own shortcut.
                    widenSliders(item, extraColumns)
                } else when (item.tileType()) {
                    "BrightBarWithTile", "VolumeBarWithTile", "BrightBar", "VolumeBar" ->
                        item.reflect["spanWidth"] = (item.reflect["spanWidth"] as Int) + extraColumns
                }
            }
        }

        xposedModule.hook(placeTiles).intercept { chain ->
            val items = chain.args[1] as List<*>
            // Only arrangeLandscapeTiles creates this group of copied slider items.
            val group = items.firstOrNull {
                it != null && groupClass.isInstance(it) && it.reflect["id"] == "GroupKey"
            } ?: return@intercept chain.proceed()
            if (items.none { it != null && !groupClass.isInstance(it) && it.tileType() == "MediaPlayer" }) {
                val columns = chain.args[0] as Int
                widenSliders(group, columns - (group.reflect.call("getSpanWidth") as Int))
            }
            chain.proceed()
        }
    }

    context(xposedModule: XposedModule)
    fun alwaysExpandQsTileChunk() =
        afterAttachTry(Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM && ONE_UI_VERSION < 80500) {
            try {
                val tileChunkLayoutBarClass = classLoader.loadClass(
                    "com.android.systemui.qs.bar.TileChunkLayoutBar"
                )
                val setContainerHeightMethod = tileChunkLayoutBarClass.getDeclaredMethod(
                    "setContainerHeight",
                    Int::class.javaPrimitiveType
                )
                xposedModule.hook(setContainerHeightMethod).intercept { chain ->
                    val expandedHeight = chain.thisObject.reflect["mContainerExpandedHeight"] as? Int
                    if (expandedHeight != null) {
                        val newArgs = chain.args.toTypedArray()
                        newArgs[0] = expandedHeight
                        chain.proceed(newArgs)
                    } else {
                        chain.proceed()
                    }
                }

                val inflateViewsMethod = tileChunkLayoutBarClass.getDeclaredMethod(
                    "inflateViews",
                    ViewGroup::class.java
                )
                xposedModule.hook(inflateViewsMethod).intercept { chain ->
                    val result = chain.proceed()
                    val scrollIndicator = chain.thisObject.reflect["mScrollIndicatorClickContainer"] as? View
                    scrollIndicator?.visibility = View.GONE
                    result
                }
            } catch (t: Throwable) {
                xlog(t)
            }
        }

    context(xposedModule: XposedModule)
    fun alwaysShowTimeDateOnQs() =
        afterAttachTry(Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM && ONE_UI_VERSION < 80500) {
            val isLegacyAnimator = applicationInfo.targetSdkVersion >= Build.VERSION_CODES.BAKLAVA
            try {
                // The panel transition owns clockDateContainer, independently of the expand animator.
                val panelTransitionAnimatorClass = classLoader.loadClass(
                    "com.android.systemui.qs.animator.PanelTransitionAnimator"
                )
                val qsClass = classLoader.loadClass("com.android.systemui.plugins.qs.QS")
                val setQsMethod = panelTransitionAnimatorClass.reflect.findMethodExact("setQs", qsClass)
                xposedModule.hook(setQsMethod).intercept { chain ->
                    val result = chain.proceed()
                    if (isLegacyAnimator) {
                        chain.thisObject.reflect["clockDateContainer"] = null
                    } else {
                        val context = chain.thisObject.reflect["context"] as? Context
                        if (context != null) {
                            chain.thisObject.reflect["clockDateContainer"] = View(context)
                        }
                    }
                    result
                }
            } catch (t: Throwable) {
                xlog(t)
            }

            try {
                val callback = XposedInterface.Hooker { chain ->
                    val result = chain.proceed()
                    val mContext = chain.thisObject.reflect["mContext"] as? Context
                    if (mContext != null) {
                        chain.thisObject.reflect["mClockDateContainer"] = View(mContext)
                    }
                    result
                }
                val expandAnimatorClass = classLoader.loadClass(
                    if (isLegacyAnimator) {
                        "com.android.systemui.qs.animator.LegacyQsExpandAnimator"
                    } else {
                        "com.android.systemui.qs.animator.QsExpandAnimator"
                    }
                )
                val method = expandAnimatorClass.getDeclaredMethod(
                    if (isLegacyAnimator) $$"updateViews$2" else "updateViews"
                )
                xposedModule.hook(method).intercept(callback)
            } catch (t: Throwable) {
                xlog(t)
            }
        }

    context(xposedModule: XposedModule)
    fun setQuickQsTileCount(count: Int) = afterAttachTry(ONE_UI_VERSION >= 80000) {
        val layoutClass = classLoader.loadClass("com.android.systemui.qs.SecHeaderTileLayout")
        val onMeasureMethod = layoutClass.getDeclaredMethod(
            "onMeasure",
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType
        )
        xposedModule.hook(onMeasureMethod).intercept { chain ->
            chain.thisObject.reflect["mSidePadding"] = 0
            chain.proceed()
        }

        val topCustomizerClass = classLoader.loadClass("com.android.systemui.qs.customize.view.QSTopTileCustomizer")
        xposedModule.deoptimize(topCustomizerClass.getDeclaredMethod(
            "onMeasure", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType
        ))
        @SuppressLint("DiscouragedApi")
        val activeParentId = resources.getIdentifier("qs_active_page_parent", "id", Package.SYSTEMUI)
        val customizerClass = classLoader.loadClass("com.android.systemui.qs.customize.view.QSTileCustomizerBase")
        xposedModule.hook(customizerClass.getDeclaredMethod(
            "setTileLayoutRowColumn",
            Int::class.javaPrimitiveType, Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType, Int::class.javaPrimitiveType
        )).intercept { chain ->
            if (topCustomizerClass.isInstance(chain.thisObject)) {
                val parent = (chain.thisObject as View).findViewById<View>(activeParentId)
                (parent.layoutParams as ViewGroup.MarginLayoutParams).apply {
                    leftMargin = 0
                    rightMargin = 0
                }
                val args = chain.args.toTypedArray()
                args[0] = 1
                args[1] = count
                chain.proceed(args)
            } else {
                chain.proceed()
            }
        }

        val editorLayoutClass = classLoader.loadClass("com.android.systemui.qs.customize.CustomizerTileLayout")
        xposedModule.hook(editorLayoutClass.getDeclaredMethod(
            "onMeasure", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType
        )).intercept { chain ->
            val layout = chain.thisObject as View
            if (layout.reflect["mShowLabel"] == false) {
                val tiles = layout.reflect["mCustomTilesInfo"] as List<*>
                val firstTile = tiles.firstOrNull()?.reflect?.get("customTileView") as? View
                    ?: return@intercept chain.proceed()
                val size = (firstTile.reflect["mBg"] as View).layoutParams.width
                layout.reflect["mCellWidth"] = size
                val result = chain.proceed()
                val gap = (layout.measuredWidth - count * size) / (count - 1)
                layout.reflect["mTileHorizontalMargin"] = gap
                layout.reflect["mSidePadding"] = (layout.measuredWidth - count * size - (count - 1) * gap) / 2
                tiles.forEach { tile ->
                    val tileView = tile!!.reflect["customTileView"] as? View ?: return@forEach
                    val icon = tileView.reflect["mCustomizeIcon"]!!
                    val remove = icon.reflect["mIconRemove"] as? View ?: return@forEach
                    remove.translationX = ((icon.reflect["mRemoveIconSizePx"] as Int) / 4).toFloat()
                }
                result
            } else {
                chain.proceed()
            }
        }

        val controllerClass = classLoader.loadClass("com.android.systemui.qs.SecQuickQSPanelController")
        xposedModule.hook(controllerClass.getDeclaredMethod("updatePaddingAndMargins")).intercept { chain ->
            val result = chain.proceed()
            val layout = chain.thisObject.reflect["mTileLayout"] as? View ?: return@intercept result
            layout.setPadding(0, layout.paddingTop, 0, layout.paddingBottom)
            val container = layout.parent as? View ?: return@intercept result
            val panel = container.parent as? View ?: return@intercept result
            container.layoutParams = (container.layoutParams as ViewGroup.MarginLayoutParams).apply {
                leftMargin = -panel.paddingLeft
                rightMargin = -panel.paddingRight
            }
            result
        }

        val settingsClass = classLoader.loadClass("com.android.systemui.util.settings.SecureSettingsImpl")
        val getStringMethod = settingsClass.getDeclaredMethod(
            "getStringForUser",
            String::class.java,
            Int::class.javaPrimitiveType
        )
        xposedModule.hook(getStringMethod).intercept { chain ->
            val result = chain.proceed()
            if (chain.args[0] == "sysui_quick_qs_tiles" && !((result as? String).isNullOrEmpty())) {
                val tiles = chain.proceed(arrayOf("sysui_qs_tiles", chain.args[1])) as? String
                (result.split(',') + tiles.orEmpty().split(','))
                    .filter { it.isNotEmpty() }.distinct().joinToString(",")
            } else {
                result
            }
        }

        @SuppressLint("DiscouragedApi")
        val countIds = listOf("sec_quick_qs_panel_max_columns", "quick_qs_tile_min_num")
            .map { resources.getIdentifier(it, "integer", Package.SYSTEMUI) }.filter { it != 0 }
        if (countIds.isNotEmpty()) {
            val getIntegerMethod = Resources::class.java.getDeclaredMethod("getInteger", Int::class.javaPrimitiveType)
            xposedModule.hook(getIntegerMethod).intercept { chain ->
                if (chain.args[0] in countIds) count else chain.proceed()
            }
        }
    }

    context(xposedModule: XposedModule)
    fun setQsClockStyle(
        monospaced: Boolean,
        modifyTextSize: Boolean,
        textSize: Float
    ) = afterAttachTry(monospaced || modifyTextSize) {
        // 布局在 res/layout/sec_qqs_date_buttons.xml
        val headerClass = classLoader.loadClass(
            "com.android.systemui.qs.SecQuickStatusBarHeader"
        )
        val onFinishInflateMethod = headerClass.getDeclaredMethod("onFinishInflate")
        xposedModule.hook(onFinishInflateMethod).intercept { chain ->
            val result = chain.proceed()
            try {
                val clockView = chain.thisObject.reflect["mClockView"] as? TextView
                if (clockView != null) {
                    // 启用 tabular (等宽) 数字: 'tnum' 1
                    // 禁用 proportional (不等宽) 数字: 'pnum' 0
                    if (monospaced) {
                        clockView.fontFeatureSettings = "'tnum' 1, 'pnum' 0"
                    }
                    if (modifyTextSize) {
                        clockView.textSize = textSize

                        val density = clockView.context.resources.displayMetrics.density
                        // 15sp 到 70sp
                        val ratio = 0.00218181f * textSize * textSize + 0.16727272f * textSize
                        val padding = -(density * ratio).roundToInt()
                        clockView.setPadding(
                            clockView.paddingLeft,
                            padding,
                            clockView.paddingRight,
                            padding
                        )
                    }
                }
            } catch (t: Throwable) {
                xlog(t)
            }
            result
        }
    }

    context(xposedModule: XposedModule)
    fun supportOutdoorMode() {
        val outdoorModeRowTag = "io.github.soclear.oneuix.outdoor_mode_row"

        fun isOutdoorModeEnabled(context: Context): Boolean {
            return (android.provider.Settings.System::class.java.reflect.call(
                "getIntForUser",
                context.contentResolver,
                "display_outdoor_mode",
                0,
                -2
            ) as Int) != 0
        }

        fun setOutdoorModeEnabled(context: Context, enabled: Boolean) {
            android.provider.Settings.System::class.java.reflect.call(
                "putIntForUser",
                context.contentResolver,
                "display_outdoor_mode",
                if (enabled) 1 else 0,
                -2
            )
        }

        @SuppressLint("DiscouragedApi")
        fun addOutdoorModeRow(
            context: Context,
            detailView: ViewGroup,
            switchPreferenceClass: Class<*>
        ) {
            try {
                val outdoorContainer = switchPreferenceClass.reflect.call(
                    "inflateSwitch",
                    context,
                    detailView
                ) as View
                outdoorContainer.tag = outdoorModeRowTag

                val res = context.resources
                val titleId = res.getIdentifier(
                    "sec_brightness_outdoor_mode_title",
                    "string",
                    Package.SYSTEMUI
                )
                val summaryId = res.getIdentifier(
                    "sec_brightness_outdoor_mode_summary",
                    "string",
                    Package.SYSTEMUI
                )
                val titleViewId = res.getIdentifier("title", "id", Package.SYSTEMUI)
                val summaryViewId = res.getIdentifier("title_summary", "id", Package.SYSTEMUI)
                val switchViewId = res.getIdentifier("title_switch", "id", Package.SYSTEMUI)
                if (titleId == 0 || titleViewId == 0 || switchViewId == 0) return

                outdoorContainer.findViewById<TextView>(titleViewId)?.text =
                    res.getString(titleId)

                outdoorContainer.findViewById<TextView>(summaryViewId)?.apply {
                    text = if (summaryId != 0) res.getString(summaryId) else ""
                    visibility = if (summaryId != 0) View.VISIBLE else View.GONE
                }

                val outdoorSwitch: CompoundButton? = outdoorContainer.findViewById(switchViewId)
                outdoorSwitch?.isChecked = isOutdoorModeEnabled(context)
                outdoorSwitch?.setOnCheckedChangeListener { _, isChecked ->
                    setOutdoorModeEnabled(context, isChecked)
                }
                outdoorContainer.setOnClickListener {
                    val switch = outdoorSwitch ?: return@setOnClickListener
                    switch.isChecked = !switch.isChecked
                }

                // Keep the row directly below Samsung's Adaptive brightness row.
                val index = minOf(2, detailView.childCount)
                detailView.addView(outdoorContainer, index)
            } catch (t: Throwable) {
                xlog(t)
            }
        }

        afterAttachTry {
            val switchPreferenceClass = classLoader.loadClass(
                "com.android.systemui.qs.SecQSSwitchPreference"
            )
            val brightnessDetailClass = runCatching {
                classLoader.loadClass("com.android.systemui.settings.brightness.BrightnessDetailAdapter")
            }.getOrNull() ?: runCatching {
                classLoader.loadClass($$"com.android.systemui.settings.brightness.BrightnessDetail$1")
            }.getOrNull()

            if (brightnessDetailClass != null) {
                val createDetailViewMethod = brightnessDetailClass.getDeclaredMethod(
                    "createDetailView",
                    Context::class.java,
                    View::class.java,
                    ViewGroup::class.java
                )
                xposedModule.hook(createDetailViewMethod).intercept { chain ->
                    val result = chain.proceed()
                    val context = chain.args[0] as Context
                    val detailView = result as? ViewGroup
                    if (detailView != null) {
                        addOutdoorModeRow(context, detailView, switchPreferenceClass)
                    }
                    result
                }
            }
        }
    }

    context(xposedModule: XposedModule)
    fun showTraditionalChineseDateOnQS() = afterAttachTry(
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
    ) {
        val qsShortenDateClass = classLoader.loadClass(
            "com.android.systemui.statusbar.policy.QSShortenDate"
        )
        qsShortenDateClass.declaredConstructors.forEach { constructor ->
            xposedModule.hook(constructor).intercept { chain ->
                val result = chain.proceed()
                val textView = chain.thisObject as? TextView
                textView?.apply {
                    isSingleLine = false
                    setLines(2)
                    ellipsize = null
                    setPadding(paddingLeft, -10, paddingRight, -10)
                    setLineSpacing(0f, 0.8f)
                    val density = context.resources.displayMetrics.density
                    translationY = -10 * density
                }
                result
            }
        }

        val qsClockBellSoundClass = classLoader.loadClass(
            "com.android.systemui.statusbar.policy.QSClockBellSound"
        )
        val notifyTimeChangedMethod = qsShortenDateClass.getDeclaredMethod(
            "notifyTimeChanged",
            qsClockBellSoundClass
        )
        var previousDate = ""
        var result = ""
        xposedModule.hook(notifyTimeChangedMethod).intercept { chain ->
            val shortDateText = chain.args[0]?.reflect?.get("ShortDateText") as? String ?: ""
            if (shortDateText != previousDate) {
                previousDate = shortDateText
                result = "$shortDateText\n${TraditionalChineseCalendar.getMonthAndDay()}"
            }
            val dateTextView = chain.thisObject as? TextView
            if (dateTextView?.text != result) {
                dateTextView?.text = result
            }
            null
        }
    }

    context(xposedModule: XposedModule)
    fun openCalendarAndClockWhenTappingDateAndTime(
        openCalendar: Boolean,
        openClock: Boolean,
    ) = afterAttachTry(openCalendar || openClock) {
        val dependencyClass = classLoader.loadClass("com.android.systemui.Dependency")
        val activityStarterClass = classLoader.loadClass("com.android.systemui.plugins.ActivityStarter")

        fun startActivityDismissingKeyguard(intent: Intent, fallbackPackage: String) {
            try {
                val launchIntent = if (packageManager.resolveActivity(
                        intent,
                        PackageManager.MATCH_DEFAULT_ONLY
                    ) != null
                ) {
                    intent
                } else {
                    packageManager.getLaunchIntentForPackage(fallbackPackage)
                } ?: return

                val dependency = dependencyClass.reflect["sDependency"]
                    ?: error("Dependency is not initialized")
                val activityStarter = dependency.reflect.call(
                    "getDependencyInner",
                    activityStarterClass
                ) ?: error("ActivityStarter is unavailable")
                activityStarter.reflect.call("postStartActivityDismissingKeyguard", launchIntent, 0)
            } catch (t: Throwable) {
                xlog(t)
            }
        }

        val calendarClickListener = View.OnClickListener {
            startActivityDismissingKeyguard(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR),
                Package.CALENDAR,
            )
        }
        val clockClickListener = View.OnClickListener {
            // ACTION_SHOW_ALARMS resolves to AlarmWidgetListActivity on Samsung
            // Clock, which has no bottom tab bar.
            val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
            val alarmPackage = runCatching {
                packageManager.resolveActivity(alarmIntent, PackageManager.MATCH_DEFAULT_ONLY)
                    ?.activityInfo?.packageName
            }.getOrNull()
            val launchIntent = alarmPackage?.let(packageManager::getLaunchIntentForPackage)
            startActivityDismissingKeyguard(launchIntent ?: alarmIntent, Package.CLOCK)
        }

        fun View.findHeaderView(idName: String): View? {
            @SuppressLint("DiscouragedApi")
            val id = resources.getIdentifier(idName, "id", Package.SYSTEMUI)
            return if (id != 0) findViewById(id) else null
        }

        // Old QS header
        try {
            val headerClass = classLoader.loadClass("com.android.systemui.qs.SecQuickStatusBarHeader")
            xposedModule.hook(headerClass.getDeclaredMethod("onFinishInflate")).intercept { chain ->
                val result = chain.proceed()
                try {
                    val header = chain.thisObject as View
                    if (openCalendar) {
                        val dateView = runCatching {
                            header.reflect["mDateView"] as? View
                        }.getOrNull() ?: header.findHeaderView("header_date")
                        dateView?.setOnClickListener(calendarClickListener)
                    }
                    if (openClock) {
                        val clockView = runCatching {
                            header.reflect["mClockView"] as? View
                        }.getOrNull() ?: header.findHeaderView("header_clock")
                        clockView?.setOnClickListener(clockClickListener)
                    }
                } catch (t: Throwable) {
                    xlog(t)
                }
                result
            }
        } catch (t: Throwable) {
            xlog(t)
        }

        fun hookHeaderViewClick(className: String, listener: View.OnClickListener) {
            val viewClass = runCatching {
                classLoader.loadClass("com.android.systemui.statusbar.policy.$className")
            }.getOrNull() ?: return
            viewClass.declaredConstructors.forEach { constructor ->
                xposedModule.hook(constructor).intercept { chain ->
                    val result = chain.proceed()
                    (chain.thisObject as View).setOnClickListener(listener)
                    result
                }
            }
        }

        if (openCalendar) {
            hookHeaderViewClick("QSShortenDate", calendarClickListener)
            hookHeaderViewClick("QSShortenDatePanelView", calendarClickListener)
        }
        if (openClock) {
            hookHeaderViewClick("QSClockPanelView", clockClickListener)
        }
    }

    context(xposedModule: XposedModule)
    fun addVolumeProgressToQsBar() = afterAttachTry(
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM && ONE_UI_VERSION < 80500
    ) {
        var textView: TextView? = null

        val volumeBarClass = classLoader.loadClass("com.android.systemui.qs.bar.VolumeBar")
        val inflateViewsMethod = volumeBarClass.getDeclaredMethod("inflateViews", ViewGroup::class.java)
        xposedModule.hook(inflateViewsMethod).intercept { chain ->
            val result = chain.proceed()
            try {
                val slider = chain.thisObject.reflect["mSlider"] as? View
                val sliderParent = slider?.parent as? FrameLayout
                if (sliderParent != null) {
                    val volumeSeekBar = chain.thisObject.reflect["mVolumeSeekBar"]
                    val progress = volumeSeekBar?.reflect?.get("progress") as? Int ?: 0
                    textView = TextView(sliderParent.context).apply {
                        setTextColor(Color.WHITE)
                        text = "%d".format(Locale.getDefault(), progress)
                    }
                    val layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        gravity = Gravity.END or Gravity.CENTER_VERTICAL
                        marginEnd = TypedValue.applyDimension(
                            TypedValue.COMPLEX_UNIT_DIP,
                            8.0f,
                            sliderParent.context.resources.displayMetrics
                        ).roundToInt()
                    }
                    sliderParent.addView(textView, layoutParams)
                }
            } catch (t: Throwable) {
                xlog(t)
            }
            result
        }

        val listenerClass = classLoader.loadClass(
            $$"com.android.systemui.qs.bar.VolumeToggleSeekBar$VolumeSeekbarChangeListener"
        )
        val onProgressChangedMethod = listenerClass.getDeclaredMethod(
            "onProgressChanged",
            SeekBar::class.java,
            Int::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType
        )
        xposedModule.hook(onProgressChangedMethod).intercept { chain ->
            val result = chain.proceed()
            textView?.text = "%d".format(Locale.getDefault(), chain.args[1])
            result
        }
    }

    @SuppressLint("DiscouragedPrivateApi")
    context(xposedModule: XposedModule)
    fun disableHighBrightnessDialog() = afterAttachTry {
        val getIntForUserMethod = Settings.System::class.java.getDeclaredMethod(
            "getIntForUser",
            ContentResolver::class.java,
            String::class.java,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType
        )
        xposedModule.hook(getIntForUserMethod).intercept { chain ->
            if (chain.args[1] == "shown_max_brightness_dialog") {
                1
            } else {
                chain.proceed()
            }
        }
    }

    context(xposedModule: XposedModule)
    fun addBrightnessProgressToQsBar() = afterAttachTry(
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM && ONE_UI_VERSION < 80500
    ) {
        val textViewList = mutableListOf<TextView>()

        val controllerClass = classLoader.loadClass(
            "com.android.systemui.settings.brightness.BrightnessSliderController"
        )
        val onViewAttachedMethod = controllerClass.getDeclaredMethod("onViewAttached")
        xposedModule.hook(onViewAttachedMethod).intercept { chain ->
            val result = chain.proceed()
            try {
                val view = chain.thisObject.reflect["mView"]
                val slider = view?.reflect?.get("mSlider") as? View
                val frameLayout = slider?.parent as? FrameLayout
                if (frameLayout != null) {
                    val textView = TextView(frameLayout.context).apply {
                        setTextColor(Color.WHITE)
                    }
                    val layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        gravity = Gravity.END or Gravity.CENTER_VERTICAL
                        marginEnd = TypedValue.applyDimension(
                            TypedValue.COMPLEX_UNIT_DIP,
                            8.0f,
                            frameLayout.context.resources.displayMetrics
                        ).roundToInt()
                    }
                    textViewList.add(textView)
                    frameLayout.addView(textView, layoutParams)
                }
            } catch (t: Throwable) {
                xlog(t)
            }
            result
        }

        val listenerClass = classLoader.loadClass(
            $$"com.android.systemui.settings.brightness.BrightnessSliderController$2"
        )
        val onProgressChangedMethod = listenerClass.getDeclaredMethod(
            "onProgressChanged",
            SeekBar::class.java,
            Int::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType
        )
        xposedModule.hook(onProgressChangedMethod).intercept { chain ->
            val result = chain.proceed()
            val progress = chain.args[1].toString()
            textViewList.forEach {
                it.text = progress
            }
            result
        }
    }

    @SuppressLint("PrivateApi")
    context(xposedModule: XposedModule, param: XposedModuleInterface.PackageReadyParam)
    fun turnOn5gQsTile() {
        if (Build.VERSION.SDK_INT != Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return
        }
        if (param.packageName == Package.SYSTEMUI ||
            param.packageName == Package.TELEPHONYUI
        ) {
            try {
                val semCscFeatureClass =
                    param.classLoader.loadClass("com.samsung.android.feature.SemCscFeature")
                semCscFeatureClass.declaredMethods
                    .filter { it.name == "getString" }
                    .forEach { method ->
                        xposedModule.hook(method).intercept { chain ->
                            val result = chain.proceed()
                            if (chain.args.firstOrNull() == "CscFeature_SystemUI_ConfigDefQuickSettingItem") {
                                val quickSettingItem = result as? String ?: ""
                                if (!quickSettingItem.contains("TurnOn5g")) {
                                    "$quickSettingItem,TurnOn5g"
                                } else {
                                    quickSettingItem
                                }
                            } else {
                                result
                            }
                        }
                    }
            } catch (t: Throwable) {
                xlog(t)
            }
        }
        if (param.packageName == Package.SYSTEMUI) {
            try {
                val qsTileHostClass = param.classLoader.loadClass("com.android.systemui.qs.QSTileHost")
                val isAvailableCustomTileMethod =
                    qsTileHostClass.getDeclaredMethod("isAvailableCustomTile", String::class.java)
                xposedModule.hook(isAvailableCustomTileMethod).intercept { chain ->
                    if (chain.args.firstOrNull() == "TurnOn5g") {
                        true
                    } else {
                        chain.proceed()
                    }
                }
            } catch (t: Throwable) {
                xlog(t)
            }
        }
    }
}
