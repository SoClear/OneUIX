package io.github.soclear.oneuix.ui.category

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.soclear.oneuix.R
import io.github.soclear.oneuix.common.Preference
import io.github.soclear.oneuix.ui.component.SwitchItem

@Composable
fun DetailPaneHoneyPlayPlus(
    uiState: Preference.Other,
    onCategoryChange: (Boolean) -> Unit,
    onCpuSettingsChange: (Boolean) -> Unit,
    onFastForwardChange: (Boolean) -> Unit,
) {
    PackagePane {
        SwitchItem(
            title = stringResource(R.string.honeyPlayCategory),
            summary = stringResource(R.string.honeyPlaySupport),
            checked = uiState.showHoneyPlayGameCategory,
            onCheckedChange = onCategoryChange,
        )
        SwitchItem(
            title = stringResource(R.string.honeyPlayCpu),
            summary = stringResource(R.string.honeyPlayCpuSupport),
            checked = uiState.showHoneyPlayCpuSettings,
            onCheckedChange = onCpuSettingsChange,
        )
        SwitchItem(
            title = stringResource(R.string.honeyPlayFastForward),
            summary = stringResource(R.string.honeyPlaySupport),
            checked = uiState.showHoneyPlayIntroFastForward,
            onCheckedChange = onFastForwardChange,
        )
    }
}
