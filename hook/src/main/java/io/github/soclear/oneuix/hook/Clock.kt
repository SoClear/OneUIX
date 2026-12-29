package io.github.soclear.oneuix.hook

import android.content.Context
import io.github.libxposed.api.XposedModule
import io.github.soclear.oneuix.common.Package
import io.github.soclear.oneuix.hook.util.afterAttachTry
import java.lang.reflect.Method

object Clock {
    context(xposedModule: XposedModule)
    fun enableWorkdayAlarm() = afterAttachTry {
        val feature = classLoader.loadClass("${Package.CLOCK}.common.util.Feature")
        val workday = feature.getDeclaredMethod("isSupportAlarmOptionMenuForWorkingDay")
        // 日韩版的节假日选项与工作日选项共用一个 ViewStub。
        xposedModule.hook(feature.getDeclaredMethod("isSupportHolidayAlarm")).intercept { false }
        xposedModule.hook(workday).intercept { true }

        // 列表还会检查 isChina，借用提前关闭闹钟时的可见性标记显示同一个文本框。
        fun showWorkdayLabel(method: Method, workdayIndex: Int, preDismissedIndex: Int) {
            xposedModule.hook(method).intercept { chain ->
                if (chain.args[workdayIndex] != true) return@intercept chain.proceed()
                chain.proceed(chain.args.toTypedArray().apply { this[preDismissedIndex] = true })
            }
        }

        val holder = classLoader.loadClass("${Package.CLOCK}.alarm.ui.view.AlarmItemViewHolder")
        val bool = Boolean::class.javaPrimitiveType
        val string = String::class.java
        showWorkdayLabel(
            holder.getDeclaredMethod("setLayoutAlarmNameAndHolidayTextView", bool, bool, string, string, bool),
            0, 1
        )
        showWorkdayLabel(
            holder.getDeclaredMethod("setAlarmItemDescription", Context::class.java, bool, bool, bool, bool),
            1, 3
        )
    }
}
