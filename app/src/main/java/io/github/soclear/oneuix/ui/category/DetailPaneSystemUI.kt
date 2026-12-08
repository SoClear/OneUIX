package io.github.soclear.oneuix.ui.category

import android.content.Context
import android.util.TypedValue
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import io.github.soclear.oneuix.R
import io.github.soclear.oneuix.common.ONE_UI_VERSION
import io.github.soclear.oneuix.common.PowerMenuAction
import io.github.soclear.oneuix.common.Preference
import io.github.soclear.oneuix.common.Preference.SystemUI.StatusBar.NetWorkSpeed
import io.github.soclear.oneuix.common.semDisplayDeviceTypeOrNull
import io.github.soclear.oneuix.ui.SettingViewModel
import io.github.soclear.oneuix.ui.component.SelectItem
import io.github.soclear.oneuix.ui.component.SwitchItem
import io.github.soclear.oneuix.ui.component.NumericSlider
import io.github.soclear.oneuix.ui.component.rememberSystemUiDimension
import io.github.soclear.oneuix.ui.component.rememberNativeStatusBarSidePaddingDp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import io.github.soclear.oneuix.common.R as CommonR

private const val ESIM_ADAPTER_SIM_BOTH = 2

@Composable
fun DetailPaneSystemUI(
    uiState: Preference.SystemUI,
    onEvent: (SystemUIEvent) -> Unit,
    onNavigateToAppPicker: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToNetworkSpeed: () -> Unit = {}
) {
    val context = LocalContext.current
    val displayType = LocalConfiguration.current.semDisplayDeviceTypeOrNull()
    val foldable = remember { isSamsungFoldable(context) }
    val nativeSidePaddingDp = rememberNativeStatusBarSidePaddingDp()
    val innerScreen = foldable && displayType == 0
    val leftEnabled = if (innerScreen) uiState.statusBar.modifyInnerStatusBarLeftPadding
        else uiState.statusBar.modifyStatusBarLeftPadding
    val leftPaddingDp = if (innerScreen) uiState.statusBar.innerStatusBarLeftPaddingDp
        else uiState.statusBar.statusBarLeftPaddingDp
    val rightEnabled = if (innerScreen) uiState.statusBar.modifyInnerStatusBarRightPadding
        else uiState.statusBar.modifyStatusBarRightPadding
    val rightPaddingDp = if (innerScreen) uiState.statusBar.innerStatusBarRightPaddingDp
        else uiState.statusBar.statusBarRightPaddingDp
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(modifier = Modifier.height(30.dp))
        Button(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            onClick = {
                runCatching { Runtime.getRuntime().exec("su -c killall com.android.systemui") }
            }
        ) {
            Text(text = stringResource(CommonR.string.restartSystemUI))
        }
        DividerText(R.string.status_bar)
        if (foldable && (displayType == 0 || displayType == 5)) {
            Text(
                text = stringResource(if (innerScreen) R.string.statusBarPadding_innerScreen else R.string.statusBarPadding_coverScreen),
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        Column {
            var padding by remember(innerScreen, leftPaddingDp, nativeSidePaddingDp) {
                mutableFloatStateOf(leftPaddingDp ?: nativeSidePaddingDp ?: 0f)
            }
            var expanded by remember(innerScreen) { mutableStateOf(false) }

            SwitchItem(
                title = stringResource(id = R.string.statusBarLeftPaddingDp_title),
                modifier = Modifier.animateContentSize(),
                summary = if (leftEnabled) {
                    if (leftPaddingDp == null) {
                        stringResource(R.string.slider_systemDefault) +
                            (nativeSidePaddingDp?.let { " (%.1fdp)".format(it) } ?: "")
                    } else "%.1fdp".format(padding)
                } else null,
                icon = ImageVector.vectorResource(id = R.drawable.padding),
                clickable = true,
                onClick = { expanded = !expanded },
                checked = leftEnabled,
                onCheckedChange = {
                    if (it && padding == 0f) {
                        expanded = true
                    } else if (!it) {
                        expanded = false
                    }
                    onEvent(if (innerScreen) SystemUIEvent.StatusBar.ModifyInnerStatusBarLeftPadding(it)
                        else SystemUIEvent.StatusBar.ModifyStatusBarLeftPadding(it))
                }
            )
            AnimatedVisibility(expanded && leftEnabled) {
                NumericSlider(
                    label = stringResource(R.string.statusBarLeftPaddingDp_title),
                    unit = "dp",
                    decimalPlaces = 1,
                    defaultDescription = if (leftPaddingDp == null) stringResource(R.string.slider_systemDefault) else null,
                    unknownDefault = leftPaddingDp == null && nativeSidePaddingDp == null,
                    onReset = {
                        padding = nativeSidePaddingDp ?: 0f
                        onEvent(if (innerScreen) SystemUIEvent.StatusBar.InnerStatusBarLeftPaddingDp(null)
                            else SystemUIEvent.StatusBar.StatusBarLeftPaddingDp(null))
                    },
                    value = padding,
                    onValueChange = { padding = it },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    valueRange = 0f..100f,
                    onCommit = { committed ->
                        onEvent(if (innerScreen) SystemUIEvent.StatusBar.InnerStatusBarLeftPaddingDp(committed)
                            else SystemUIEvent.StatusBar.StatusBarLeftPaddingDp(committed))
                    }
                )
            }
        }
        Column {
            var padding by remember(innerScreen, rightPaddingDp, nativeSidePaddingDp) {
                mutableFloatStateOf(rightPaddingDp ?: nativeSidePaddingDp ?: 0f)
            }
            var expanded by remember(innerScreen) { mutableStateOf(false) }

            SwitchItem(
                title = stringResource(id = R.string.statusBarRightPaddingDp_title),
                modifier = Modifier.animateContentSize(),
                summary = if (rightEnabled) {
                    if (rightPaddingDp == null) {
                        stringResource(R.string.slider_systemDefault) +
                            (nativeSidePaddingDp?.let { " (%.1fdp)".format(it) } ?: "")
                    } else "%.1fdp".format(padding)
                } else null,
                icon = ImageVector.vectorResource(id = R.drawable.padding),
                clickable = true,
                onClick = { expanded = !expanded },
                checked = rightEnabled,
                onCheckedChange = {
                    if (it && padding == 0f) {
                        expanded = true
                    } else if (!it) {
                        expanded = false
                    }
                    onEvent(if (innerScreen) SystemUIEvent.StatusBar.ModifyInnerStatusBarRightPadding(it)
                        else SystemUIEvent.StatusBar.ModifyStatusBarRightPadding(it))
                }
            )
            AnimatedVisibility(expanded && rightEnabled) {
                NumericSlider(
                    label = stringResource(R.string.statusBarRightPaddingDp_title),
                    unit = "dp",
                    decimalPlaces = 1,
                    defaultDescription = if (rightPaddingDp == null) stringResource(R.string.slider_systemDefault) else null,
                    unknownDefault = rightPaddingDp == null && nativeSidePaddingDp == null,
                    onReset = {
                        padding = nativeSidePaddingDp ?: 0f
                        onEvent(if (innerScreen) SystemUIEvent.StatusBar.InnerStatusBarRightPaddingDp(null)
                            else SystemUIEvent.StatusBar.StatusBarRightPaddingDp(null))
                    },
                    value = padding,
                    onValueChange = { padding = it },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    valueRange = 0f..100f,
                    onCommit = { committed ->
                        onEvent(if (innerScreen) SystemUIEvent.StatusBar.InnerStatusBarRightPaddingDp(committed)
                            else SystemUIEvent.StatusBar.StatusBarRightPaddingDp(committed))
                    }
                )
            }
        }
        NativeStatusBarGapSetting(
            title = R.string.modifyStatusIconEndPadding_title,
            nativeDimension = "signal_cluster_battery_padding",
            enabled = uiState.statusBar.modifyStatusIconEndPadding,
            paddingDp = uiState.statusBar.statusIconEndPaddingDp,
            onEnabledChange = { onEvent(SystemUIEvent.StatusBar.ModifyStatusIconEndPadding(it)) },
            onPaddingChange = { onEvent(SystemUIEvent.StatusBar.StatusIconEndPaddingDp(it)) }
        )
        NativeStatusBarGapSetting(
            title = R.string.modifyRightClockStartMargin_title,
            nativeDimension = "status_bar_left_clock_end_padding",
            enabled = uiState.statusBar.modifyRightClockStartMargin,
            paddingDp = uiState.statusBar.rightClockStartMarginDp,
            onEnabledChange = { onEvent(SystemUIEvent.StatusBar.ModifyRightClockStartMargin(it)) },
            onPaddingChange = { onEvent(SystemUIEvent.StatusBar.RightClockStartMarginDp(it)) }
        )
        Column {
            var widthScale by remember(uiState.statusBar.batteryIconWidthScale) {
                mutableFloatStateOf(uiState.statusBar.batteryIconWidthScale)
            }
            var expanded by rememberSaveable { mutableStateOf(false) }

            SwitchItem(
                title = stringResource(id = R.string.setBatteryIconWidthScale_title),
                modifier = Modifier.animateContentSize(),
                summary = if (uiState.statusBar.setBatteryIconWidthScale) {
                    "%.2f".format(widthScale)
                } else null,
                icon = ImageVector.vectorResource(id = R.drawable.battery),
                clickable = true,
                onClick = { expanded = !expanded },
                checked = uiState.statusBar.setBatteryIconWidthScale,
                onCheckedChange = {
                    if (it && widthScale == 0f) {
                        expanded = true
                    } else if (!it) {
                        expanded = false
                    }
                    onEvent(SystemUIEvent.StatusBar.SetBatteryIconWidthScale(it))
                }
            )
            AnimatedVisibility(expanded && uiState.statusBar.setBatteryIconWidthScale) {
                NumericSlider(
                    label = stringResource(R.string.setBatteryIconWidthScale_title),
                    unit = "×",
                    decimalPlaces = 2,
                    onReset = {
                        widthScale = Preference.SystemUI.StatusBar().batteryIconWidthScale
                        onEvent(SystemUIEvent.StatusBar.BatteryIconWidthScale(widthScale))
                    },
                    value = widthScale,
                    onValueChange = { widthScale = it },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    valueRange = 0.5f..2f,
                    onCommit = { committed ->
                        onEvent(SystemUIEvent.StatusBar.BatteryIconWidthScale(committed))
                    }
                )
            }
        }
        Column {
            var heightScale by remember(uiState.statusBar.batteryIconHeightScale) {
                mutableFloatStateOf(uiState.statusBar.batteryIconHeightScale)
            }
            var expanded by rememberSaveable { mutableStateOf(false) }

            SwitchItem(
                title = stringResource(id = R.string.setBatteryIconHeightScale_title),
                modifier = Modifier.animateContentSize(),
                summary = if (uiState.statusBar.setBatteryIconHeightScale) {
                    "%.2f".format(heightScale)
                } else null,
                icon = ImageVector.vectorResource(id = R.drawable.battery),
                clickable = true,
                onClick = { expanded = !expanded },
                checked = uiState.statusBar.setBatteryIconHeightScale,
                onCheckedChange = {
                    if (it && heightScale == 0f) {
                        expanded = true
                    } else if (!it) {
                        expanded = false
                    }
                    onEvent(SystemUIEvent.StatusBar.SetBatteryIconHeightScale(it))
                }
            )
            AnimatedVisibility(expanded && uiState.statusBar.setBatteryIconHeightScale) {
                NumericSlider(
                    label = stringResource(R.string.setBatteryIconHeightScale_title),
                    unit = "×",
                    decimalPlaces = 2,
                    onReset = {
                        heightScale = Preference.SystemUI.StatusBar().batteryIconHeightScale
                        onEvent(SystemUIEvent.StatusBar.BatteryIconHeightScale(heightScale))
                    },
                    value = heightScale,
                    onValueChange = { heightScale = it },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    valueRange = 0.5f..2f,
                    onCommit = { committed ->
                        onEvent(SystemUIEvent.StatusBar.BatteryIconHeightScale(committed))
                    }
                )
            }
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.battery),
                title = stringResource(id = R.string.hideBatteryPercentageSign_title),
                summary = stringResource(id = R.string.hideBatteryPercentageSign_summary),
                checked = uiState.statusBar.hideBatteryPercentageSign,
                onCheckedChange = {
                    onEvent(SystemUIEvent.StatusBar.HideBatteryPercentageSign(it))
                }
            )
        }
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.battery),
            title = stringResource(id = R.string.hideBatteryIcon_title),
            summary = stringResource(id = R.string.hideBatteryIcon_summary),
            checked = uiState.statusBar.hideBatteryIcon,
            onCheckedChange = {
                onEvent(SystemUIEvent.StatusBar.HideBatteryIcon(it))
            }
        )
        if (ONE_UI_VERSION >= 70000) {
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.battery),
                title = stringResource(id = R.string.addBatteryLevelText_title),
                summary = stringResource(id = R.string.addBatteryLevelText_summary),
                checked = uiState.statusBar.addBatteryLevelText,
                onCheckedChange = {
                    onEvent(SystemUIEvent.StatusBar.AddBatteryLevelText(it))
                }
            )
            AnimatedVisibility(uiState.statusBar.addBatteryLevelText) {
                Column {
                    SwitchItem(
                        icon = ImageVector.vectorResource(id = R.drawable.battery),
                        title = stringResource(id = R.string.hideBatteryLevelTextPercentageSign_title),
                        checked = uiState.statusBar.hideBatteryLevelTextPercentageSign,
                        onCheckedChange = {
                            onEvent(SystemUIEvent.StatusBar.HideBatteryLevelTextPercentageSign(it))
                        }
                    )
                    SwitchItem(
                        icon = ImageVector.vectorResource(id = R.drawable.battery),
                        title = stringResource(id = R.string.hideBatteryLevelTextChargingIcon_title),
                        checked = uiState.statusBar.hideBatteryLevelTextChargingIcon,
                        onCheckedChange = {
                            onEvent(SystemUIEvent.StatusBar.HideBatteryLevelTextChargingIcon(it))
                        }
                    )
                }
            }
        }
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.net_speed),
            title = stringResource(id = R.string.supportRealTimeNetworkSpeed_title),
            summary = stringResource(id = R.string.supportRealTimeNetworkSpeed_summary),
            clickable = true,
            onClick = onNavigateToNetworkSpeed,
            checked = uiState.statusBar.networkSpeed.supportRealTime,
            onCheckedChange = {
                onEvent(SystemUIEvent.StatusBar.NetWorkSpeedChange(uiState.statusBar.networkSpeed.copy(supportRealTime = it)))
            }
        )
        Column {
            var expanded by rememberSaveable { mutableStateOf(false) }

            SwitchItem(
                title = stringResource(id = R.string.setStatusBarClockFormat_title),
                modifier = Modifier.animateContentSize(),
                summary = if (uiState.statusBar.setStatusBarClockFormat) {
                    uiState.statusBar.statusBarClockFormat
                } else null,
                icon = ImageVector.vectorResource(id = R.drawable.nest_clock_farsight_digital),
                clickable = true,
                onClick = { expanded = !expanded },
                checked = uiState.statusBar.setStatusBarClockFormat,
                onCheckedChange = {
                    if (it && uiState.statusBar.statusBarClockFormat == "HH:mm") {
                        expanded = true
                    } else if (!it) {
                        expanded = false
                    }
                    onEvent(SystemUIEvent.StatusBar.SetStatusBarClockFormat(it))
                }
            )

            AnimatedVisibility(expanded && uiState.statusBar.setStatusBarClockFormat) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    var tempDataTimeFormat by remember {
                        mutableStateOf(uiState.statusBar.statusBarClockFormat)
                    }
                    var label by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = tempDataTimeFormat,
                        onValueChange = { tempDataTimeFormat = it },
                        modifier = Modifier.weight(1f),
                        label = { Text(text = label) }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            var right = true
                            label = try {
                                DateTimeFormatter
                                    .ofPattern(tempDataTimeFormat)
                                    .format(LocalDateTime.now())
                            } catch (_: Throwable) {
                                right = false
                                "error"
                            }
                            if (right) {
                                onEvent(
                                    SystemUIEvent.StatusBar.StatusBarClockFormat(
                                        tempDataTimeFormat
                                    )
                                )
                            }
                        }
                    ) {
                        Text(text = stringResource(id = R.string.confirm))
                    }
                }
            }
        }
        Column {
            var scale by remember(uiState.statusBar.statusBarClockTextScale) {
                mutableFloatStateOf(uiState.statusBar.statusBarClockTextScale)
            }
            var expanded by rememberSaveable { mutableStateOf(false) }

            SwitchItem(
                title = stringResource(id = R.string.setStatusBarClockTextScale_title),
                modifier = Modifier.animateContentSize(),
                summary = if (uiState.statusBar.setStatusBarClockTextScale) {
                    "%.2fx".format(scale)
                } else null,
                icon = ImageVector.vectorResource(id = R.drawable.format_size),
                clickable = true,
                onClick = { expanded = !expanded },
                checked = uiState.statusBar.setStatusBarClockTextScale,
                onCheckedChange = {
                    if (it && scale == 1f) {
                        expanded = true
                    } else if (!it) {
                        expanded = false
                    }
                    onEvent(SystemUIEvent.StatusBar.SetStatusBarClockTextScale(it))
                }
            )
            AnimatedVisibility(expanded && uiState.statusBar.setStatusBarClockTextScale) {
                NumericSlider(
                    label = stringResource(R.string.setStatusBarClockTextScale_title),
                    unit = "×",
                    decimalPlaces = 2,
                    onReset = {
                        scale = Preference.SystemUI.StatusBar().statusBarClockTextScale
                        onEvent(SystemUIEvent.StatusBar.StatusBarClockTextScale(scale))
                    },
                    value = scale,
                    onValueChange = { scale = it },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    valueRange = 0.5f..2.5f,
                    onCommit = { committed ->
                        onEvent(SystemUIEvent.StatusBar.StatusBarClockTextScale(committed))
                    }
                )
            }
        }
        SwitchItem(
            title = stringResource(id = R.string.updateStatusBarClockEverySecond_title),
            summary = stringResource(id = R.string.updateStatusBarClockEverySecond_summary),
            icon = ImageVector.vectorResource(id = R.drawable.nest_clock_farsight_digital),
            checked = uiState.statusBar.updateStatusBarClockEverySecond,
            onCheckedChange = {
                onEvent(SystemUIEvent.StatusBar.UpdateStatusBarClockEverySecond(it))
            }
        )
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.folder_managed),
            title = stringResource(id = R.string.hideSecureFolderStatusBarIcon_title),
            checked = uiState.statusBar.hideSecureFolderStatusBarIcon,
            onCheckedChange = {
                onEvent(SystemUIEvent.StatusBar.HideSecureFolderStatusBarIcon(it))
            }
        )
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.bluetooth),
            title = stringResource(id = R.string.restoreBluetoothStatusBarIcon_title),
            checked = uiState.statusBar.restoreBluetoothStatusBarIcon,
            onCheckedChange = {
                onEvent(SystemUIEvent.StatusBar.RestoreBluetoothStatusBarIcon(it))
            }
        )
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.sim_card),
            title = stringResource(id = R.string.physicalEsimAdapterWorkaround_title),
            summary = stringResource(id = R.string.physicalEsimAdapterWorkaround_summary),
            checked = uiState.statusBar.physicalEsimAdapterWorkaround,
            onCheckedChange = {
                onEvent(SystemUIEvent.StatusBar.PhysicalEsimAdapterWorkaround(it))
            }
        )
        AnimatedVisibility(uiState.statusBar.physicalEsimAdapterWorkaround) {
            SelectItem(
                icon = ImageVector.vectorResource(id = R.drawable.sim_card),
                title = stringResource(id = R.string.physicalEsimAdapterSimSlot_title),
                entries = listOf(
                    stringResource(id = R.string.sim_slot_1),
                    stringResource(id = R.string.sim_slot_2),
                    stringResource(id = R.string.sim_slot_both)
                ),
                selectedIndex = uiState.statusBar.physicalEsimAdapterSimSlot.coerceIn(
                    0,
                    ESIM_ADAPTER_SIM_BOTH
                ),
                onSelectedIndexChange = {
                    onEvent(SystemUIEvent.StatusBar.PhysicalEsimAdapterSimSlot(it))
                }
            )
        }
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.mobile_screensaver),
            title = stringResource(id = R.string.doubleTapStatusBarToSleep_title),
            checked = uiState.statusBar.doubleTapStatusBarToSleep,
            onCheckedChange = {
                onEvent(SystemUIEvent.StatusBar.DoubleTapStatusBarToSleep(it))
            }
        )
        Column {
            var max by remember(uiState.statusBar.statusBarMaxNotificationIcons) {
                mutableIntStateOf(uiState.statusBar.statusBarMaxNotificationIcons)
            }
            var expanded by rememberSaveable { mutableStateOf(false) }

            SwitchItem(
                title = stringResource(id = R.string.setStatusBarMaxNotificationIcons_title),
                modifier = Modifier.animateContentSize(),
                summary = if (uiState.statusBar.modifyStatusBarMaxNotificationIcons) " $max" else null,
                icon = ImageVector.vectorResource(id = R.drawable.notifications),
                clickable = true,
                onClick = { expanded = !expanded },
                checked = uiState.statusBar.modifyStatusBarMaxNotificationIcons,
                onCheckedChange = {
                    if (it && max == 4) {
                        expanded = true
                    } else if (!it) {
                        expanded = false
                    }
                    onEvent(SystemUIEvent.StatusBar.ModifyStatusBarMaxNotificationIcons(it))
                }
            )
            AnimatedVisibility(expanded && uiState.statusBar.modifyStatusBarMaxNotificationIcons) {
                NumericSlider(
                    label = stringResource(R.string.setStatusBarMaxNotificationIcons_title),
                    unit = "",
                    decimalPlaces = 0,
                    onReset = {
                        max = Preference.SystemUI.StatusBar().statusBarMaxNotificationIcons
                        onEvent(SystemUIEvent.StatusBar.StatusBarMaxNotificationIcons(max))
                    },
                    value = max.toFloat(),
                    onValueChange = { max = it.roundToInt() },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    valueRange = 4f..20f,
                    steps = 15,
                    onCommit = { committed ->
                        onEvent(SystemUIEvent.StatusBar.StatusBarMaxNotificationIcons(committed.roundToInt()))
                    }
                )
            }
        }
        Column {
            var expanded by rememberSaveable { mutableStateOf(false) }

            SwitchItem(
                title = stringResource(id = R.string.setCustomCarrierName_title),
                modifier = Modifier.animateContentSize(),
                summary = if (uiState.statusBar.setCustomCarrierName) {
                    uiState.statusBar.customCarrierName
                } else null,
                icon = ImageVector.vectorResource(id = R.drawable.sim_card),
                clickable = true,
                onClick = { expanded = !expanded },
                checked = uiState.statusBar.setCustomCarrierName,
                onCheckedChange = {
                    if (it && uiState.statusBar.customCarrierName.isEmpty()) {
                        expanded = true
                    } else if (!it) {
                        expanded = false
                    }
                    onEvent(SystemUIEvent.StatusBar.SetCustomCarrierName(it))
                }
            )

            AnimatedVisibility(expanded && uiState.statusBar.setCustomCarrierName) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    var tempCustomCarrierName by remember {
                        mutableStateOf(uiState.statusBar.customCarrierName)
                    }

                    OutlinedTextField(
                        value = tempCustomCarrierName,
                        onValueChange = { tempCustomCarrierName = it },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onEvent(
                                SystemUIEvent.StatusBar.CustomCarrierName(
                                    tempCustomCarrierName
                                )
                            )
                        }
                    ) {
                        Text(text = stringResource(id = R.string.confirm))
                    }
                }
            }
        }
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.mobile_screensaver),
            title = stringResource(id = R.string.hideLockscreenStatusBar_title),
            checked = uiState.statusBar.hideLockscreenStatusBar,
            onCheckedChange = {
                onEvent(SystemUIEvent.StatusBar.HideLockscreenStatusBar(it))
            }
        )

        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.padding),
            title = stringResource(R.string.alignStatusBarContentToTop_title),
            summary = stringResource(R.string.alignStatusBarContentToTop_summary),
            checked = uiState.statusBar.alignStatusBarContentToTop,
            onCheckedChange = { onEvent(SystemUIEvent.StatusBar.AlignContentToTop(it)) }
        )

        DividerText(R.string.qs)
        if (ONE_UI_VERSION >= 80000) {
            val tileCounts = listOf(0, 7, 8, 9)
            SelectItem(
                icon = ImageVector.vectorResource(id = R.drawable.tile_medium),
                title = stringResource(id = R.string.quickQsTileCount_title),
                entries = listOf(stringResource(id = R.string.quickQsTileCount_default)) +
                    tileCounts.drop(1).map { it.toString() },
                selectedIndex = tileCounts.indexOf(uiState.qs.quickQsTileCount),
                onSelectedIndexChange = {
                    onEvent(SystemUIEvent.QS.QuickQsTileCount(tileCounts[it]))
                }
            )
        }
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.format_letter_spacing),
            title = stringResource(id = R.string.setQsClockMonospaced_title),
            checked = uiState.qs.setQsClockMonospaced,
            onCheckedChange = {
                onEvent(SystemUIEvent.QS.SetQsClockMonospaced(it))
            }
        )
        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (ONE_UI_VERSION in 60100 until 70000) {
                SwitchItem(
                    icon = ImageVector.vectorResource(id = R.drawable.tile_medium),
                    title = stringResource(id = R.string.hideQuickQsTiles_title),
                    summary = stringResource(id = R.string.hideQuickQsTiles_summary),
                    checked = uiState.qs.hideQuickQsTiles,
                    onCheckedChange = {
                        onEvent(SystemUIEvent.QS.HideQuickQsTiles(it))
                    }
                )
            }
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.tile_medium),
                title = stringResource(id = R.string.hideDeviceControlQsTile_title),
                checked = uiState.qs.hideDeviceControlQsTile,
                onCheckedChange = {
                    onEvent(SystemUIEvent.QS.HideDeviceControlQsTile(it))
                }
            )
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.tile_medium),
                title = stringResource(id = R.string.hideSmartViewQsTile_title),
                checked = uiState.qs.hideSmartViewQsTile,
                onCheckedChange = {
                    onEvent(SystemUIEvent.QS.HideSmartViewQsTile(it))
                }
            )
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.five_g),
                title = stringResource(id = R.string.turnOn5gQsTile_title),
                summary = stringResource(id = R.string.turnOn5gQsTile_summary),
                checked = uiState.qs.turnOn5gQsTile,
                onCheckedChange = {
                    onEvent(SystemUIEvent.QS.TurnOn5gQsTile(it))
                }
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            ListItem(
                headlineContent = { Text(stringResource(id = R.string.turnOn5gQsTile_title)) },
                leadingContent = {
                    Icon(
                        ImageVector.vectorResource(id = R.drawable.five_g),
                        stringResource(id = R.string.turnOn5gQsTile_title)
                    )
                },
                supportingContent = { Text(stringResource(id = R.string.root5gQsTile_summary)) }
            )
            ListItem(
                headlineContent = { Text(stringResource(id = R.string.immersiveModeQsTile_title)) },
                leadingContent = {
                    Icon(
                        ImageVector.vectorResource(id = R.drawable.immersive_mode),
                        stringResource(id = R.string.immersiveModeQsTile_title)
                    )
                },
                supportingContent = { Text(stringResource(id = R.string.rootImmersiveModeQsTile_summary)) }
            )
            if (ONE_UI_VERSION < 80500) {
                SwitchItem(
                    icon = ImageVector.vectorResource(id = R.drawable.tile_medium),
                    title = stringResource(id = R.string.hideQsBarMediaPlayer_title),
                    checked = uiState.qs.hideQsBarMediaPlayer,
                    onCheckedChange = {
                        onEvent(SystemUIEvent.QS.HideQsBarMediaPlayer(it))
                    }
                )
            }
            if (ONE_UI_VERSION < 80500) {
                SwitchItem(
                    icon = ImageVector.vectorResource(id = R.drawable.tile_medium),
                    title = stringResource(id = R.string.hideQsBarNearbyDevicesAndDeviceControl_title),
                    checked = uiState.qs.hideQsBarNearbyDevicesAndDeviceControl,
                    onCheckedChange = {
                        onEvent(SystemUIEvent.QS.HideQsBarNearbyDevicesAndDeviceControl(it))
                    }
                )
            }
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.tile_medium),
                title = stringResource(id = R.string.hideQsBarSecurityFooter_title),
                summary = stringResource(id = R.string.hideQsBarSecurityFooter_summary),
                checked = uiState.qs.hideQsBarSecurityFooter,
                onCheckedChange = {
                    onEvent(SystemUIEvent.QS.HideQsBarSecurityFooter(it))
                }
            )
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.tile_medium),
                title = stringResource(id = R.string.hideQsBarDataUsage_title),
                checked = uiState.qs.hideQsBarDataUsage,
                onCheckedChange = {
                    onEvent(SystemUIEvent.QS.HideQsBarDataUsage(it))
                }
            )
            if (ONE_UI_VERSION >= 80500) {
                SwitchItem(
                    icon = ImageVector.vectorResource(id = R.drawable.tile_medium),
                    title = stringResource(id = R.string.hideAudioEraserBanner_title),
                    summary = stringResource(id = R.string.hideAudioEraserBanner_summary),
                    checked = uiState.qs.hideAudioEraserBanner,
                    onCheckedChange = {
                        onEvent(SystemUIEvent.QS.HideAudioEraserBanner(it))
                    }
                )
            }
            if (ONE_UI_VERSION < 80500) {
                SwitchItem(
                    icon = ImageVector.vectorResource(id = R.drawable.tile_medium),
                    title = stringResource(id = R.string.hideQsBarSmartViewAndModes_title),
                    checked = uiState.qs.hideQsBarSmartViewAndModes,
                    onCheckedChange = {
                        onEvent(SystemUIEvent.QS.HideQsBarSmartViewAndModes(it))
                    }
                )
            }
            if (ONE_UI_VERSION < 80500) {
                SwitchItem(
                    icon = ImageVector.vectorResource(id = R.drawable.expand),
                    title = stringResource(id = R.string.alwaysExpandQsTileChunk_title),
                    checked = uiState.qs.alwaysExpandQsTileChunk,
                    onCheckedChange = {
                        onEvent(SystemUIEvent.QS.AlwaysExpandQsTileChunk(it))
                    }
                )
            }
            if (ONE_UI_VERSION < 80500) {
                SwitchItem(
                    title = stringResource(id = R.string.alwaysShowTimeDateOnQs_title),
                    icon = ImageVector.vectorResource(id = R.drawable.nest_clock_farsight_digital),
                    checked = uiState.qs.alwaysShowTimeDateOnQs,
                    onCheckedChange = {
                        onEvent(SystemUIEvent.QS.AlwaysShowTimeDateOnQs(it))
                    }
                )
            }
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.brightness_auto),
                title = stringResource(id = R.string.disableHighBrightnessDialog_title),
                summary = stringResource(id = R.string.disableHighBrightnessDialog_summary),
                checked = uiState.qs.disableHighBrightnessDialog,
                onCheckedChange = {
                    onEvent(SystemUIEvent.QS.DisableHighBrightnessDialog(it))
                }
            )
            if (ONE_UI_VERSION < 80500) {
                SwitchItem(
                    icon = ImageVector.vectorResource(id = R.drawable.light_mode),
                    title = stringResource(id = R.string.addBrightnessProgressToQsBar_title),
                    checked = uiState.qs.addBrightnessProgressToQsBar,
                    onCheckedChange = {
                        onEvent(SystemUIEvent.QS.AddBrightnessProgressToQsBar(it))
                    }
                )
            }
            if (ONE_UI_VERSION < 80500) {
                SwitchItem(
                    icon = ImageVector.vectorResource(id = R.drawable.music_note),
                    title = stringResource(id = R.string.addVolumeProgressToQsBar_title),
                    checked = uiState.qs.addVolumeProgressToQsBar,
                    onCheckedChange = {
                        onEvent(SystemUIEvent.QS.AddVolumeProgressToQsBar(it))
                    }
                )
            }
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.today),
                title = stringResource(id = R.string.showTraditionalChineseDateOnQS_title),
                checked = uiState.qs.showTraditionalChineseDateOnQS,
                onCheckedChange = {
                    onEvent(SystemUIEvent.QS.ShowTraditionalChineseDateOnQS(it))
                }
            )
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.today),
                title = stringResource(id = R.string.openCalendarWhenTappingDate_title),
                checked = uiState.qs.openCalendarWhenTappingDate,
                onCheckedChange = {
                    onEvent(SystemUIEvent.QS.OpenCalendarWhenTappingDate(it))
                }
            )
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.nest_clock_farsight_digital),
                title = stringResource(id = R.string.openClockWhenTappingTime_title),
                checked = uiState.qs.openClockWhenTappingTime,
                onCheckedChange = {
                    onEvent(SystemUIEvent.QS.OpenClockWhenTappingTime(it))
                }
            )
            Column {
                val nativeClockSize = rememberSystemUiDimension("clock_text_size", TypedValue.COMPLEX_UNIT_SP)
                    ?: Preference.SystemUI.QS().qsClockTextSize
                var textSize by remember(uiState.qs.qsClockTextSize) { mutableFloatStateOf(uiState.qs.qsClockTextSize) }
                var expanded by rememberSaveable { mutableStateOf(false) }

                SwitchItem(
                    title = stringResource(id = R.string.modifyQSClockTextSize_title),
                    modifier = Modifier.animateContentSize(),
                    summary = if (uiState.qs.modifyQSClockTextSize) {
                        " %.1fsp".format(textSize)
                    } else null,
                    icon = ImageVector.vectorResource(id = R.drawable.format_size),
                    clickable = true,
                    onClick = { expanded = !expanded },
                    checked = uiState.qs.modifyQSClockTextSize,
                    onCheckedChange = {
                        if (it && textSize == 32f) {
                            expanded = true
                        } else if (!it) {
                            expanded = false
                        }
                        onEvent(SystemUIEvent.QS.ModifyQSClockTextSize(it))
                    }
                )

                AnimatedVisibility(expanded && uiState.qs.modifyQSClockTextSize) {
                    NumericSlider(
                        label = stringResource(R.string.modifyQSClockTextSize_title),
                        unit = "sp",
                        decimalPlaces = 1,
                        onReset = {
                            textSize = nativeClockSize
                            onEvent(SystemUIEvent.QS.QSClockTextSize(textSize))
                        },
                        value = textSize,
                        onValueChange = { textSize = it },
                        modifier = Modifier.padding(horizontal = 16.dp),
                        valueRange = minOf(15f, nativeClockSize)..maxOf(70f, nativeClockSize),
                        onCommit = { committed ->
                            onEvent(SystemUIEvent.QS.QSClockTextSize(committed))
                        }
                    )
                }
            }


            DividerText(R.string.aod)
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.photo_library),
                title = stringResource(id = R.string.aodWallpaperOnly_title),
                summary = stringResource(id = R.string.aodWallpaperOnly_summary),
                checked = uiState.aod.wallpaperOnly,
                onCheckedChange = {
                    onEvent(SystemUIEvent.AOD.WallpaperOnly(it))
                }
            )
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.battery),
                title = stringResource(id = R.string.hideAODChargingInfo_title),
                checked = uiState.aod.hideAODChargingInfo,
                onCheckedChange = {
                    onEvent(SystemUIEvent.AOD.HideAODChargingInfo(it))
                }
            )
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.battery),
                title = stringResource(id = R.string.hideAODStatusBar_title),
                checked = uiState.aod.hideAODStatusBar,
                onCheckedChange = {
                    onEvent(SystemUIEvent.AOD.HideAODStatusBar(it))
                }
            )
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.light_mode),
                title = stringResource(id = R.string.removeAODBrightnessLimit_title),
                summary = stringResource(id = R.string.removeAODBrightnessLimit_summary),
                checked = uiState.aod.removeAODBrightnessLimit,
                onCheckedChange = {
                    onEvent(SystemUIEvent.AOD.RemoveAODBrightnessLimit(it))
                }
            )
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.today),
                title = stringResource(id = R.string.aodLockSupportLunar_title),
                checked = uiState.aod.aodLockSupportLunar,
                onCheckedChange = {
                    onEvent(SystemUIEvent.AOD.AODLockSupportLunar(it))
                }
            )
        }

        DividerText(R.string.notification)
        val selectedPackages = uiState.notification.hideOngoingActivityMediaPackages
            .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.music_note),
            title = stringResource(id = R.string.hideOngoingActivityMedia_title),
            summary = if (uiState.notification.hideOngoingActivityMedia && selectedPackages.isNotEmpty()) {
                stringResource(R.string.app_picker_selected_count, selectedPackages.size)
            } else {
                stringResource(id = R.string.hideOngoingActivityMedia_summary)
            },
            clickable = true,
            onClick = onNavigateToAppPicker,
            checked = uiState.notification.hideOngoingActivityMedia,
            onCheckedChange = {
                onEvent(SystemUIEvent.Notification.HideOngoingActivityMedia(it))
                if (it && selectedPackages.isEmpty()) onNavigateToAppPicker()
            }
        )
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.notifications),
            title = stringResource(id = R.string.disableNotificationGrouping_title),
            summary = stringResource(id = R.string.disableNotificationGrouping_summary),
            checked = uiState.notification.disableNotificationGrouping,
            onCheckedChange = {
                onEvent(SystemUIEvent.Notification.DisableNotificationGrouping(it))
            }
        )
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.notifications),
            title = stringResource(id = R.string.autoExpandNotifications_title),
            checked = uiState.notification.autoExpandNotifications,
            onCheckedChange = {
                onEvent(SystemUIEvent.Notification.AutoExpandNotifications(it))
            }
        )

        DividerText(R.string.other)
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.light_mode),
            title = stringResource(id = R.string.allowLowBatteryFlashlight_title),
            summary = stringResource(id = R.string.allowLowBatteryFlashlight_summary),
            checked = uiState.other.allowLowBatteryFlashlight,
            onCheckedChange = { onEvent(SystemUIEvent.Other.AllowLowBatteryFlashlight(it)) }
        )
        Column {
            var expanded by rememberSaveable { mutableStateOf(false) }
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.power_settings_new),
                title = stringResource(id = R.string.customPowerMenu_title),
                clickable = true,
                onClick = { expanded = !expanded },
                checked = uiState.other.customPowerMenu,
                onCheckedChange = {
                    expanded = it
                    onEvent(SystemUIEvent.Other.CustomPowerMenu(it))
                }
            )
            AnimatedVisibility(expanded && uiState.other.customPowerMenu) {
                PowerMenuActionEditor(
                    actions = uiState.other.powerMenuActions,
                    onActionsChange = {
                        onEvent(SystemUIEvent.Other.PowerMenuActions(it))
                    }
                )
            }
        }
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.screenshot),
            title = stringResource(id = R.string.disableScreenshotCaptureSound_title),
            checked = uiState.other.disableScreenshotCaptureSound,
            onCheckedChange = {
                onEvent(SystemUIEvent.Other.DisableScreenshotCaptureSound(it))
            }
        )
        SwitchItem(
            icon = ImageVector.vectorResource(id = R.drawable.block),
            title = stringResource(R.string.hideLockscreenEmergencyButton_title),
            summary = stringResource(R.string.hideLockscreenEmergencyButton_summary),
            checked = uiState.other.hideLockscreenEmergencyButton,
            onCheckedChange = { onEvent(SystemUIEvent.Other.HideLockscreenEmergencyButton(it)) }
        )
        if (ONE_UI_VERSION >= 80500) {
            SwitchItem(
                icon = ImageVector.vectorResource(id = R.drawable.lock_open),
                title = stringResource(R.string.deferFaceUnlockUntilSwipe_title),
                summary = stringResource(R.string.deferFaceUnlockUntilSwipe_summary),
                checked = uiState.other.deferFaceUnlockUntilSwipe,
                onCheckedChange = {
                    onEvent(SystemUIEvent.Other.DeferFaceUnlockUntilSwipe(it))
                }
            )
        }
    }
}

@Composable
private fun DividerText(@StringRes id: Int) = Text(
    text = stringResource(id),
    modifier = Modifier.padding(start = 16.dp, top = 32.dp, end = 16.dp),
    color = MaterialTheme.colorScheme.primary,
)

private fun isSamsungFoldable(context: Context): Boolean = runCatching {
    val clazz = context.classLoader.loadClass("com.samsung.android.feature.SemFloatingFeature")
    val instance = clazz.getMethod("getInstance").invoke(null)
    clazz.getMethod("getBoolean", String::class.java)
        .invoke(instance, "SEC_FLOATING_FEATURE_FRAMEWORK_SUPPORT_FOLDABLE_TYPE_FOLD") as Boolean
}.getOrDefault(false)

@Composable
private fun PowerMenuActionEditor(
    actions: List<PowerMenuAction>,
    onActionsChange: (List<PowerMenuAction>) -> Unit,
) {
    val normalizedActions = PowerMenuAction.normalize(actions)
    Column {
        normalizedActions.forEachIndexed { index, action ->
            val visiblePosition = normalizedActions.take(index + 1).count { it.visible }
            ListItem(
                headlineContent = {
                    Text(text = stringResource(id = powerMenuActionTitle(action.name)))
                },
                supportingContent = {
                    Text(
                        text = if (action.visible) {
                            stringResource(
                                id = R.string.powerMenuActionVisible_summary,
                                visiblePosition
                            )
                        } else {
                            stringResource(id = R.string.powerMenuActionHidden_summary)
                        }
                    )
                },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            enabled = index > 0,
                            onClick = {
                                onActionsChange(normalizedActions.move(index, index - 1))
                            }
                        ) {
                            Text(text = stringResource(id = R.string.moveUp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            enabled = index < normalizedActions.lastIndex,
                            onClick = {
                                onActionsChange(normalizedActions.move(index, index + 1))
                            }
                        ) {
                            Text(text = stringResource(id = R.string.moveDown))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = action.visible,
                            onCheckedChange = { visible ->
                                onActionsChange(
                                    normalizedActions.mapIndexed { actionIndex, item ->
                                        if (actionIndex == index) item.copy(visible = visible) else item
                                    }
                                )
                            }
                        )
                    }
                }
            )
        }
    }
}

private fun List<PowerMenuAction>.move(fromIndex: Int, toIndex: Int): List<PowerMenuAction> =
    toMutableList().apply {
        add(toIndex, removeAt(fromIndex))
    }

@StringRes
private fun powerMenuActionTitle(actionName: String): Int = when (actionName) {
    PowerMenuAction.POWER -> R.string.powerMenuAction_power
    PowerMenuAction.DATA_MODE -> R.string.powerMenuAction_dataMode
    PowerMenuAction.RESTART -> R.string.powerMenuAction_restart
    PowerMenuAction.SAFE_MODE -> R.string.powerMenuAction_safeMode
    PowerMenuAction.LOCK_DOWN_MODE -> R.string.powerMenuAction_lockDownMode
    PowerMenuAction.EMERGENCY_CALL -> R.string.powerMenuAction_emergencyCall
    PowerMenuAction.MEDICAL_INFO -> R.string.powerMenuAction_medicalInfo
    PowerMenuAction.SIDE_KEY_SETTINGS -> R.string.sideKeySettings
    PowerMenuAction.FORCE_RESTART_MESSAGE -> R.string.powerMenuAction_forceRestartMessage
    PowerMenuAction.RESTART_SYSTEMUI -> CommonR.string.restartSystemUI
    PowerMenuAction.RESTART_RECOVERY -> CommonR.string.restartRecovery
    PowerMenuAction.RESTART_DOWNLOAD -> CommonR.string.restartDownload
    PowerMenuAction.SOFT_REBOOT -> CommonR.string.softReboot
    else -> R.string.other
}

/** An unset value follows the ROM's own dimension, including resource overlays. */
@Composable
private fun NativeStatusBarGapSetting(
    @StringRes title: Int,
    nativeDimension: String,
    enabled: Boolean,
    paddingDp: Float?,
    onEnabledChange: (Boolean) -> Unit,
    onPaddingChange: (Float?) -> Unit
) {
    val nativeDp = rememberSystemUiDimension(nativeDimension)
    var padding by remember(paddingDp, nativeDp) {
        mutableFloatStateOf(paddingDp ?: nativeDp ?: 0f)
    }
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column {
        SwitchItem(
            title = stringResource(title),
            summary = if (enabled) {
                if (paddingDp != null || nativeDp != null) "%.1fdp".format(padding)
                else stringResource(R.string.slider_systemDefault)
            } else null,
            icon = ImageVector.vectorResource(R.drawable.padding),
            clickable = true,
            onClick = { expanded = !expanded },
            checked = enabled,
            onCheckedChange = {
                expanded = it
                onEnabledChange(it)
            }
        )
        AnimatedVisibility(expanded && enabled) {
            NumericSlider(
                label = stringResource(title),
                unit = "dp",
                decimalPlaces = 1,
                defaultDescription = if (paddingDp == null) stringResource(R.string.slider_systemDefault) else null,
                unknownDefault = paddingDp == null && nativeDp == null,
                value = padding,
                onValueChange = { padding = it },
                onReset = {
                    padding = nativeDp ?: 0f
                    onPaddingChange(null)
                },
                modifier = Modifier.padding(horizontal = 16.dp),
                valueRange = 0f..maxOf(100f, nativeDp ?: 0f, paddingDp ?: 0f),
                onCommit = { committed -> onPaddingChange(committed) }
            )
        }
    }
}

sealed interface SystemUIEvent {
    sealed interface StatusBar : SystemUIEvent {
        @JvmInline
        value class AlignContentToTop(val value: Boolean) : StatusBar

        @JvmInline
        value class ModifyStatusBarLeftPadding(val value: Boolean) : StatusBar

        @JvmInline
        value class StatusBarLeftPaddingDp(val value: Float?) : StatusBar

        @JvmInline
        value class ModifyStatusBarRightPadding(val value: Boolean) : StatusBar

        @JvmInline
        value class StatusBarRightPaddingDp(val value: Float?) : StatusBar

        @JvmInline
        value class ModifyInnerStatusBarLeftPadding(val value: Boolean) : StatusBar

        @JvmInline
        value class InnerStatusBarLeftPaddingDp(val value: Float?) : StatusBar

        @JvmInline
        value class ModifyInnerStatusBarRightPadding(val value: Boolean) : StatusBar

        @JvmInline
        value class InnerStatusBarRightPaddingDp(val value: Float?) : StatusBar

        @JvmInline
        value class ModifyStatusIconEndPadding(val value: Boolean) : StatusBar

        @JvmInline
        value class StatusIconEndPaddingDp(val value: Float?) : StatusBar

        @JvmInline
        value class ModifyRightClockStartMargin(val value: Boolean) : StatusBar

        @JvmInline
        value class RightClockStartMarginDp(val value: Float?) : StatusBar

        @JvmInline
        value class SetBatteryIconWidthScale(val value: Boolean) : StatusBar

        @JvmInline
        value class BatteryIconWidthScale(val value: Float) : StatusBar

        @JvmInline
        value class SetBatteryIconHeightScale(val value: Boolean) : StatusBar

        @JvmInline
        value class BatteryIconHeightScale(val value: Float) : StatusBar

        @JvmInline
        value class HideBatteryPercentageSign(val value: Boolean) : StatusBar

        @JvmInline
        value class HideBatteryIcon(val value: Boolean) : StatusBar

        @JvmInline
        value class AddBatteryLevelText(val value: Boolean) : StatusBar

        @JvmInline
        value class HideBatteryLevelTextPercentageSign(val value: Boolean) : StatusBar

        @JvmInline
        value class HideBatteryLevelTextChargingIcon(val value: Boolean) : StatusBar

        @JvmInline
        value class NetWorkSpeedChange(val value: NetWorkSpeed) : StatusBar

        @JvmInline
        value class SetStatusBarClockFormat(val value: Boolean) : StatusBar

        @JvmInline
        value class StatusBarClockFormat(val value: String) : StatusBar

        @JvmInline
        value class SetStatusBarClockTextScale(val value: Boolean) : StatusBar

        @JvmInline
        value class StatusBarClockTextScale(val value: Float) : StatusBar

        @JvmInline
        value class UpdateStatusBarClockEverySecond(val value: Boolean) : StatusBar

        @JvmInline
        value class HideSecureFolderStatusBarIcon(val value: Boolean) : StatusBar

        @JvmInline
        value class RestoreBluetoothStatusBarIcon(val value: Boolean) : StatusBar

        @JvmInline
        value class PhysicalEsimAdapterWorkaround(val value: Boolean) : StatusBar

        @JvmInline
        value class PhysicalEsimAdapterSimSlot(val value: Int) : StatusBar

        @JvmInline
        value class DoubleTapStatusBarToSleep(val value: Boolean) : StatusBar

        @JvmInline
        value class ModifyStatusBarMaxNotificationIcons(val value: Boolean) : StatusBar

        @JvmInline
        value class StatusBarMaxNotificationIcons(val value: Int) : StatusBar

        @JvmInline
        value class SetCustomCarrierName(val value: Boolean) : StatusBar

        @JvmInline
        value class CustomCarrierName(val value: String) : StatusBar

        @JvmInline
        value class HideLockscreenStatusBar(val value: Boolean) : StatusBar
    }

    sealed interface QS : SystemUIEvent {
        @JvmInline
        value class QuickQsTileCount(val value: Int) : QS

        @JvmInline
        value class SetQsClockMonospaced(val value: Boolean) : QS

        @JvmInline
        value class HideQuickQsTiles(val value: Boolean) : QS

        @JvmInline
        value class HideDeviceControlQsTile(val value: Boolean) : QS

        @JvmInline
        value class HideSmartViewQsTile(val value: Boolean) : QS

        @JvmInline
        value class HideAudioEraserBanner(val value: Boolean) : QS

        @JvmInline
        value class TurnOn5gQsTile(val value: Boolean) : QS

        @JvmInline
        value class HideQsBarMediaPlayer(val value: Boolean) : QS

        @JvmInline
        value class HideQsBarNearbyDevicesAndDeviceControl(val value: Boolean) : QS

        @JvmInline
        value class HideQsBarSecurityFooter(val value: Boolean) : QS

        @JvmInline
        value class HideQsBarDataUsage(val value: Boolean) : QS

        @JvmInline
        value class HideQsBarSmartViewAndModes(val value: Boolean) : QS

        @JvmInline
        value class AlwaysExpandQsTileChunk(val value: Boolean) : QS

        @JvmInline
        value class AlwaysShowTimeDateOnQs(val value: Boolean) : QS

        @JvmInline
        value class DisableHighBrightnessDialog(val value: Boolean) : QS

        @JvmInline
        value class AddBrightnessProgressToQsBar(val value: Boolean) : QS

        @JvmInline
        value class AddVolumeProgressToQsBar(val value: Boolean) : QS

        @JvmInline
        value class ShowTraditionalChineseDateOnQS(val value: Boolean) : QS

        @JvmInline
        value class OpenCalendarWhenTappingDate(val value: Boolean) : QS

        @JvmInline
        value class OpenClockWhenTappingTime(val value: Boolean) : QS

        @JvmInline
        value class ModifyQSClockTextSize(val value: Boolean) : QS

        @JvmInline
        value class QSClockTextSize(val value: Float) : QS
    }

    sealed interface AOD : SystemUIEvent {
        @JvmInline
        value class WallpaperOnly(val value: Boolean) : AOD

        @JvmInline
        value class HideAODChargingInfo(val value: Boolean) : AOD

        @JvmInline
        value class HideAODStatusBar(val value: Boolean) : AOD
        @JvmInline
        value class RemoveAODBrightnessLimit(val value: Boolean) : AOD

        @JvmInline
        value class AODLockSupportLunar(val value: Boolean) : AOD
    }

    sealed interface Notification : SystemUIEvent {
        @JvmInline
        value class HideOngoingActivityMedia(val value: Boolean) : Notification

        @JvmInline
        value class HideOngoingActivityMediaPackages(val value: String) : Notification

        @JvmInline
        value class DisableNotificationGrouping(val value: Boolean) : Notification

        @JvmInline
        value class AutoExpandNotifications(val value: Boolean) : Notification
    }

    sealed interface Other : SystemUIEvent {
        @JvmInline
        value class AllowLowBatteryFlashlight(val value: Boolean) : Other

        @JvmInline
        value class HideLockscreenEmergencyButton(val value: Boolean) : Other

        @JvmInline
        value class CustomPowerMenu(val value: Boolean) : Other

        @JvmInline
        value class PowerMenuActions(val value: List<PowerMenuAction>) : Other

        @JvmInline
        value class DisableScreenshotCaptureSound(val value: Boolean) : Other

        @JvmInline
        value class DeferFaceUnlockUntilSwipe(val value: Boolean) : Other
    }
}

fun SettingViewModel.onSystemUIEvent(event: SystemUIEvent) {
    when (event) {
        is SystemUIEvent.StatusBar -> onStatusBarEvent(event)
        is SystemUIEvent.QS -> onQSEvent(event)
        is SystemUIEvent.AOD -> onAODEvent(event)
        is SystemUIEvent.Notification -> onNotification(event)
        is SystemUIEvent.Other -> onOtherEvent(event)
    }
}

private fun SettingViewModel.onStatusBarEvent(event: SystemUIEvent.StatusBar) {
    updateData { preference ->
        when (event) {
            is SystemUIEvent.StatusBar.AlignContentToTop -> preference.copy(
                systemUI = preference.systemUI.copy(
                    statusBar = preference.systemUI.statusBar.copy(
                        alignStatusBarContentToTop = event.value
                    )
                )
            )

            is SystemUIEvent.StatusBar.ModifyStatusBarLeftPadding -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            modifyStatusBarLeftPadding = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.StatusBarLeftPaddingDp -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            statusBarLeftPaddingDp = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.ModifyStatusBarRightPadding -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            modifyStatusBarRightPadding = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.StatusBarRightPaddingDp -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            statusBarRightPaddingDp = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.ModifyInnerStatusBarLeftPadding -> preference.copy(
                systemUI = preference.systemUI.copy(
                    statusBar = preference.systemUI.statusBar.copy(modifyInnerStatusBarLeftPadding = event.value)
                )
            )

            is SystemUIEvent.StatusBar.InnerStatusBarLeftPaddingDp -> preference.copy(
                systemUI = preference.systemUI.copy(
                    statusBar = preference.systemUI.statusBar.copy(innerStatusBarLeftPaddingDp = event.value)
                )
            )

            is SystemUIEvent.StatusBar.ModifyInnerStatusBarRightPadding -> preference.copy(
                systemUI = preference.systemUI.copy(
                    statusBar = preference.systemUI.statusBar.copy(modifyInnerStatusBarRightPadding = event.value)
                )
            )

            is SystemUIEvent.StatusBar.InnerStatusBarRightPaddingDp -> preference.copy(
                systemUI = preference.systemUI.copy(
                    statusBar = preference.systemUI.statusBar.copy(innerStatusBarRightPaddingDp = event.value)
                )
            )

            is SystemUIEvent.StatusBar.ModifyStatusIconEndPadding -> preference.copy(
                systemUI = preference.systemUI.copy(
                    statusBar = preference.systemUI.statusBar.copy(modifyStatusIconEndPadding = event.value)
                )
            )

            is SystemUIEvent.StatusBar.StatusIconEndPaddingDp -> preference.copy(
                systemUI = preference.systemUI.copy(
                    statusBar = preference.systemUI.statusBar.copy(statusIconEndPaddingDp = event.value)
                )
            )

            is SystemUIEvent.StatusBar.RightClockStartMarginDp -> preference.copy(
                systemUI = preference.systemUI.copy(
                    statusBar = preference.systemUI.statusBar.copy(rightClockStartMarginDp = event.value)
                )
            )

            is SystemUIEvent.StatusBar.ModifyRightClockStartMargin -> preference.copy(
                systemUI = preference.systemUI.copy(
                    statusBar = preference.systemUI.statusBar.copy(modifyRightClockStartMargin = event.value)
                )
            )

            is SystemUIEvent.StatusBar.SetBatteryIconWidthScale -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            setBatteryIconWidthScale = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.BatteryIconWidthScale -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            batteryIconWidthScale = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.HideLockscreenStatusBar -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            hideLockscreenStatusBar = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.SetBatteryIconHeightScale -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            setBatteryIconHeightScale = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.BatteryIconHeightScale -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            batteryIconHeightScale = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.HideBatteryPercentageSign -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            hideBatteryPercentageSign = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.HideBatteryIcon -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            hideBatteryIcon = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.AddBatteryLevelText -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            addBatteryLevelText = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.HideBatteryLevelTextPercentageSign -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            hideBatteryLevelTextPercentageSign = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.HideBatteryLevelTextChargingIcon -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            hideBatteryLevelTextChargingIcon = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.NetWorkSpeedChange -> preference.copy(
                systemUI = preference.systemUI.copy(
                    statusBar = preference.systemUI.statusBar.copy(networkSpeed = event.value)
                )
            )

            is SystemUIEvent.StatusBar.SetStatusBarClockFormat -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            setStatusBarClockFormat = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.StatusBarClockFormat -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            statusBarClockFormat = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.SetStatusBarClockTextScale -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            setStatusBarClockTextScale = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.StatusBarClockTextScale -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            statusBarClockTextScale = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.UpdateStatusBarClockEverySecond -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            updateStatusBarClockEverySecond = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.HideSecureFolderStatusBarIcon -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            hideSecureFolderStatusBarIcon = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.RestoreBluetoothStatusBarIcon -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            restoreBluetoothStatusBarIcon = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.PhysicalEsimAdapterWorkaround -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            physicalEsimAdapterWorkaround = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.PhysicalEsimAdapterSimSlot -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            physicalEsimAdapterSimSlot = event.value.coerceIn(
                                0,
                                ESIM_ADAPTER_SIM_BOTH
                            )
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.DoubleTapStatusBarToSleep -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            doubleTapStatusBarToSleep = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.ModifyStatusBarMaxNotificationIcons -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            modifyStatusBarMaxNotificationIcons = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.StatusBarMaxNotificationIcons -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            statusBarMaxNotificationIcons = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.SetCustomCarrierName -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            setCustomCarrierName = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.StatusBar.CustomCarrierName -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        statusBar = preference.systemUI.statusBar.copy(
                            customCarrierName = event.value
                        )
                    )
                )
            }
        }
    }
}

private fun SettingViewModel.onQSEvent(event: SystemUIEvent.QS) {
    updateData { preference ->
        when (event) {
            is SystemUIEvent.QS.QuickQsTileCount -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            quickQsTileCount = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.SetQsClockMonospaced -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            setQsClockMonospaced = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.HideQuickQsTiles -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            hideQuickQsTiles = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.HideDeviceControlQsTile -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            hideDeviceControlQsTile = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.HideSmartViewQsTile -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            hideSmartViewQsTile = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.HideAudioEraserBanner -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            hideAudioEraserBanner = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.TurnOn5gQsTile -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            turnOn5gQsTile = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.HideQsBarMediaPlayer -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            hideQsBarMediaPlayer = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.HideQsBarNearbyDevicesAndDeviceControl -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            hideQsBarNearbyDevicesAndDeviceControl = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.HideQsBarSecurityFooter -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            hideQsBarSecurityFooter = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.HideQsBarDataUsage -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            hideQsBarDataUsage = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.HideQsBarSmartViewAndModes -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            hideQsBarSmartViewAndModes = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.AlwaysExpandQsTileChunk -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            alwaysExpandQsTileChunk = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.AlwaysShowTimeDateOnQs -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            alwaysShowTimeDateOnQs = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.DisableHighBrightnessDialog -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            disableHighBrightnessDialog = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.AddBrightnessProgressToQsBar -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            addBrightnessProgressToQsBar = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.AddVolumeProgressToQsBar -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            addVolumeProgressToQsBar = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.ShowTraditionalChineseDateOnQS -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            showTraditionalChineseDateOnQS = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.OpenCalendarWhenTappingDate -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            openCalendarWhenTappingDate = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.OpenClockWhenTappingTime -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            openClockWhenTappingTime = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.ModifyQSClockTextSize -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            modifyQSClockTextSize = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.QS.QSClockTextSize -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        qs = preference.systemUI.qs.copy(
                            qsClockTextSize = event.value
                        )
                    )
                )
            }
        }
    }
}

private fun SettingViewModel.onAODEvent(event: SystemUIEvent.AOD) {
    updateData { preference ->
        when (event) {
            is SystemUIEvent.AOD.WallpaperOnly -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        aod = preference.systemUI.aod.copy(
                            wallpaperOnly = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.AOD.HideAODChargingInfo -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        aod = preference.systemUI.aod.copy(
                            hideAODChargingInfo = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.AOD.HideAODStatusBar -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        aod = preference.systemUI.aod.copy(
                            hideAODStatusBar = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.AOD.RemoveAODBrightnessLimit -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        aod = preference.systemUI.aod.copy(
                            removeAODBrightnessLimit = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.AOD.AODLockSupportLunar -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        aod = preference.systemUI.aod.copy(
                            aodLockSupportLunar = event.value
                        )
                    )
                )
            }
        }
    }
}

private fun SettingViewModel.onNotification(event: SystemUIEvent.Notification) {
    updateData { preference ->
        when (event) {
            is SystemUIEvent.Notification.HideOngoingActivityMedia -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        notification = preference.systemUI.notification.copy(
                            hideOngoingActivityMedia = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.Notification.HideOngoingActivityMediaPackages -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        notification = preference.systemUI.notification.copy(
                            hideOngoingActivityMediaPackages = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.Notification.DisableNotificationGrouping -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        notification = preference.systemUI.notification.copy(
                            disableNotificationGrouping = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.Notification.AutoExpandNotifications -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        notification = preference.systemUI.notification.copy(
                            autoExpandNotifications = event.value
                        )
                    )
                )
            }
        }
    }
}

private fun SettingViewModel.onOtherEvent(event: SystemUIEvent.Other) {
    updateData { preference ->
        when (event) {
            is SystemUIEvent.Other.AllowLowBatteryFlashlight -> preference.copy(
                systemUI = preference.systemUI.copy(
                    other = preference.systemUI.other.copy(
                        allowLowBatteryFlashlight = event.value
                    )
                )
            )

            is SystemUIEvent.Other.HideLockscreenEmergencyButton -> preference.copy(
                systemUI = preference.systemUI.copy(
                    other = preference.systemUI.other.copy(
                        hideLockscreenEmergencyButton = event.value
                    )
                )
            )

            is SystemUIEvent.Other.CustomPowerMenu -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        other = preference.systemUI.other.copy(
                            customPowerMenu = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.Other.PowerMenuActions -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        other = preference.systemUI.other.copy(
                            powerMenuActions = PowerMenuAction.normalize(event.value)
                        )
                    )
                )
            }

            is SystemUIEvent.Other.DisableScreenshotCaptureSound -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        other = preference.systemUI.other.copy(
                            disableScreenshotCaptureSound = event.value
                        )
                    )
                )
            }

            is SystemUIEvent.Other.DeferFaceUnlockUntilSwipe -> {
                preference.copy(
                    systemUI = preference.systemUI.copy(
                        other = preference.systemUI.other.copy(
                            deferFaceUnlockUntilSwipe = event.value
                        )
                    )
                )
            }
        }
    }
}
