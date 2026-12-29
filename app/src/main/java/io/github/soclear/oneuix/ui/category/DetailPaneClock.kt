package io.github.soclear.oneuix.ui.category

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import io.github.soclear.oneuix.R
import io.github.soclear.oneuix.common.Package
import io.github.soclear.oneuix.common.Preference
import io.github.soclear.oneuix.ui.SettingViewModel
import io.github.soclear.oneuix.ui.component.ForceStopApp
import io.github.soclear.oneuix.ui.component.SwitchItem

@Composable
fun DetailPaneClock(
    uiState: Preference.Other,
    onEvent: (ClockEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    PackagePane(modifier) {
        ForceStopApp(Package.CLOCK)
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.nest_clock_farsight_digital),
            title = stringResource(id = R.string.enableWorkdayAlarm_title),
            summary = stringResource(id = R.string.enableWorkdayAlarm_summary),
            checked = uiState.enableWorkdayAlarm,
            onCheckedChange = { onEvent(ClockEvent.EnableWorkdayAlarm(it)) }
        )
    }
}

sealed interface ClockEvent {
    @JvmInline
    value class EnableWorkdayAlarm(val value: Boolean) : ClockEvent
}

fun SettingViewModel.onClockEvent(event: ClockEvent) {
    updateData { preference ->
        when (event) {
            is ClockEvent.EnableWorkdayAlarm -> preference.copy(
                other = preference.other.copy(
                    enableWorkdayAlarm = event.value
                )
            )
        }
    }
}
