package io.github.soclear.oneuix.ui.category

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import io.github.soclear.oneuix.R
import io.github.soclear.oneuix.common.Package
import io.github.soclear.oneuix.common.Preference
import io.github.soclear.oneuix.common.Preference.Camera.MenuFeature
import io.github.soclear.oneuix.ui.SettingViewModel
import io.github.soclear.oneuix.ui.component.ForceStopApp
import io.github.soclear.oneuix.ui.component.SwitchItem

@Composable
fun DetailPaneCamera(
    uiState: Preference.Camera,
    onEvent: (CameraEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        ForceStopApp(Package.CAMERA)
        val icon = ImageVector.vectorResource(id = R.drawable.camera)
        SwitchItem(
            icon = icon,
            title = stringResource(id = R.string.supportAllCameraMenu_title),
            checked = uiState.menuFeatures.size == MenuFeature.entries.size,
            onCheckedChange = { onEvent(CameraEvent.SupportAllCameraMenu(it)) }
        )
        for (feature in MenuFeature.entries) {
            val title = when (feature) {
                MenuFeature.SUPPORT_SHUTTER_SOUND_MENU -> R.string.supportCameraShutterSoundMenu_title
                MenuFeature.SUPPORT_AUTO_HDR_MENU -> R.string.supportCameraAutoHdrMenu_title
                MenuFeature.SUPPORT_LOG_VIDEO -> R.string.supportCameraLogVideo_title
                MenuFeature.SUPPORT_FRONT_LOG_VIDEO -> R.string.supportCameraFrontLogVideo_title
                MenuFeature.SUPPORT_MOTION_PHOTO_CAPTURE_MODE -> R.string.supportCameraMotionPhoto_title
                MenuFeature.SUPPORT_MOTION_PHOTO_BEFORE_AND_AFTER_AS_DEFAULT_CAPTURE_MODE ->
                    R.string.supportCameraMotionPhotoBeforeAndAfter_title
                MenuFeature.SUPPORT_FRAME_WATERMARK -> R.string.supportCameraFrameWatermark_title
                MenuFeature.SUPPORT_WATERMARK_FONT_SAMSUNG_SHARP_SANS ->
                    R.string.supportCameraWatermarkFont_title
            }
            SwitchItem(
                icon = icon,
                title = stringResource(id = title),
                checked = feature in uiState.menuFeatures,
                onCheckedChange = { onEvent(CameraEvent.SetMenuFeature(feature, it)) }
            )
        }
        SwitchItem(
            icon = icon,
            title = stringResource(id = R.string.disableCameraTemperatureCheck_title),
            checked = uiState.disableCameraTemperatureCheck,
            onCheckedChange = { onEvent(CameraEvent.DisableCameraTemperatureCheck(it)) }
        )
    }
}

sealed interface CameraEvent {
    @JvmInline
    value class SupportAllCameraMenu(val value: Boolean) : CameraEvent

    data class SetMenuFeature(val feature: MenuFeature, val enabled: Boolean) : CameraEvent

    @JvmInline
    value class DisableCameraTemperatureCheck(val value: Boolean) : CameraEvent
}

fun SettingViewModel.onCameraEvent(event: CameraEvent) {
    updateData { preference ->
        when (event) {
            is CameraEvent.SupportAllCameraMenu -> {
                preference.copy(
                    camera = preference.camera.copy(
                        menuFeatures = if (event.value) MenuFeature.entries.toSet() else emptySet()
                    )
                )
            }

            is CameraEvent.SetMenuFeature -> {
                val features = preference.camera.menuFeatures
                preference.copy(
                    camera = preference.camera.copy(
                        menuFeatures = if (event.enabled) features + event.feature else features - event.feature
                    )
                )
            }

            is CameraEvent.DisableCameraTemperatureCheck -> {
                preference.copy(
                    camera = preference.camera.copy(
                        disableCameraTemperatureCheck = event.value
                    )
                )
            }
        }
    }
}
