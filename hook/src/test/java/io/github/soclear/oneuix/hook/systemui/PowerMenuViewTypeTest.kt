package io.github.soclear.oneuix.hook.systemui

import com.samsung.android.globalactions.presentation.viewmodel.ViewType
import io.github.soclear.oneuix.common.PowerMenuAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerMenuViewTypeTest {

    @Test
    fun `side key settings keeps its dedicated view type`() {
        assertEquals(
            ViewType.KEY_SETTINGS_VIEW,
            powerMenuViewType(PowerMenuAction.SIDE_KEY_SETTINGS, centerIndex = 7),
        )
        assertFalse(usesCenterSlot(PowerMenuAction.SIDE_KEY_SETTINGS))
    }

    @Test
    fun `force restart message keeps its dedicated view type`() {
        assertEquals(
            ViewType.BOTTOM_FORCE_RESTART_MSG_VIEW,
            powerMenuViewType(PowerMenuAction.FORCE_RESTART_MESSAGE, centerIndex = 8),
        )
        assertFalse(usesCenterSlot(PowerMenuAction.FORCE_RESTART_MESSAGE))
    }

    @Test
    fun `center actions use grid slots in order and overflow to custom`() {
        assertEquals(ViewType.CENTER_ICON_1P_VIEW, powerMenuViewType(PowerMenuAction.POWER, 0))
        assertEquals(ViewType.CENTER_ICON_8P_VIEW, powerMenuViewType(PowerMenuAction.RESTART, 7))
        assertEquals(
            ViewType.CENTER_ICON_CUSTOM_VIEW,
            powerMenuViewType(PowerMenuAction.SOFT_REBOOT, 8),
        )
        assertTrue(usesCenterSlot(PowerMenuAction.POWER))
    }

    @Test
    fun `dedicated actions do not shift center grid numbering`() {
        // Default order: 7 center actions, then the two dedicated actions,
        // then the custom actions. The first custom action must still get
        // the 8th center slot, not overflow into CENTER_ICON_CUSTOM_VIEW.
        val names = PowerMenuAction.DEFAULT_ORDER
        var centerIndex = 0
        val assigned = names.associateWith { name ->
            powerMenuViewType(name, centerIndex).also {
                if (usesCenterSlot(name)) centerIndex++
            }
        }
        assertEquals(ViewType.KEY_SETTINGS_VIEW, assigned[PowerMenuAction.SIDE_KEY_SETTINGS])
        assertEquals(
            ViewType.BOTTOM_FORCE_RESTART_MSG_VIEW,
            assigned[PowerMenuAction.FORCE_RESTART_MESSAGE],
        )
        assertEquals(
            ViewType.CENTER_ICON_8P_VIEW,
            assigned[PowerMenuAction.RESTART_SYSTEMUI],
        )
        assertEquals(
            ViewType.CENTER_ICON_CUSTOM_VIEW,
            assigned[PowerMenuAction.RESTART_RECOVERY],
        )
    }
}
