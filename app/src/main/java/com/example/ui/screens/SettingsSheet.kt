package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.io.File
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.billing.BazaarProducts
import kotlinx.coroutines.delay
import com.example.core.CameraPreferences
import com.example.core.CoordinateFormat
import com.example.core.NorthReference
import com.example.core.VideoQualityOption
import com.example.core.WatermarkCorner
import com.example.core.formatNumber
import kotlin.math.roundToInt
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SolarAmber
import com.example.viewmodel.ShamsCamViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    preferences: CameraPreferences,
    viewModel: ShamsCamViewModel,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.importCustomLogo(uri)
        }
    }
    val logoFile = preferences.customLogoPath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }

    // Keep local TextFieldValue state so fast Persian typing / IME composition never loses characters
    // to asynchronous DataStore emissions.
    var customTextDraft by remember {
        mutableStateOf(
            TextFieldValue(
                text = preferences.customWatermarkText,
                selection = TextRange(preferences.customWatermarkText.length),
            ),
        )
    }
    var isCustomTextFocused by remember { mutableStateOf(false) }

    LaunchedEffect(preferences.customWatermarkText) {
        if (!isCustomTextFocused && customTextDraft.text != preferences.customWatermarkText) {
            customTextDraft = TextFieldValue(
                text = preferences.customWatermarkText,
                selection = TextRange(preferences.customWatermarkText.length),
            )
        }
    }

    LaunchedEffect(customTextDraft.text) {
        if (customTextDraft.text != preferences.customWatermarkText) {
            delay(300L)
            viewModel.setCustomWatermarkText(customTextDraft.text)
        }
    }

    val latestDraftText by rememberUpdatedState(customTextDraft.text)
    val latestSavedText by rememberUpdatedState(preferences.customWatermarkText)

    DisposableEffect(Unit) {
        onDispose {
            if (latestDraftText != latestSavedText) {
                viewModel.setCustomWatermarkText(latestDraftText)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = SlateTextPrimary,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge.copy(color = SlateTextPrimary),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = SlateTextSecondary,
                    )
                }
            }

            // Section 1: Geology & Compass
            SectionHeader(icon = Icons.Rounded.Explore, title = stringResource(R.string.section_geology))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurfaceHigh,
                border = BorderStroke(1.dp, HairlineBorder),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.setting_north_ref),
                        style = MaterialTheme.typography.labelLarge.copy(color = SlateTextPrimary),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NorthReference.entries.forEach { ref ->
                            ChoiceChipPill(
                                label = stringResource(ref.labelRes),
                                selected = preferences.northReference == ref,
                                onClick = { viewModel.setNorthReference(ref) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("north_ref_${ref.name.lowercase()}"),
                            )
                        }
                    }

                    HorizontalDivider(color = HairlineBorder)

                    Text(
                        text = stringResource(R.string.setting_coord_format),
                        style = MaterialTheme.typography.labelLarge.copy(color = SlateTextPrimary),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CoordinateFormat.entries.forEach { format ->
                            ChoiceChipPill(
                                label = format.labelFa,
                                selected = preferences.coordinateFormat == format,
                                onClick = { viewModel.setCoordinateFormat(format) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("coord_fmt_${format.name.lowercase()}"),
                            )
                        }
                    }

                    HorizontalDivider(color = HairlineBorder)

                    SwitchSettingRow(
                        label = stringResource(R.string.setting_show_compass_hud),
                        checked = preferences.showCompassHud,
                        onCheckedChange = viewModel::setShowCompassHud,
                        testTag = "toggle_compass_hud",
                    )

                    Text(
                        text = stringResource(R.string.compass_calibrate_tip),
                        style = MaterialTheme.typography.bodySmall.copy(color = SolarAmber.copy(alpha = 0.9f)),
                    )
                }
            }

            // Section 2: Watermark card
            SectionHeader(icon = Icons.Rounded.Layers, title = stringResource(R.string.section_watermark))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurfaceHigh,
                border = BorderStroke(1.dp, HairlineBorder),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SwitchSettingRow(
                        label = stringResource(R.string.setting_show_watermark),
                        checked = preferences.showWatermark,
                        onCheckedChange = viewModel::setShowWatermark,
                        testTag = "toggle_watermark",
                    )

                    Text(
                        text = stringResource(R.string.setting_watermark_corner),
                        style = MaterialTheme.typography.labelLarge.copy(color = SlateTextPrimary),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ChoiceChipPill(
                                label = stringResource(WatermarkCorner.TOP_START.labelRes),
                                selected = preferences.watermarkCorner == WatermarkCorner.TOP_START,
                                onClick = { viewModel.setWatermarkCorner(WatermarkCorner.TOP_START) },
                                modifier = Modifier.weight(1f),
                            )
                            ChoiceChipPill(
                                label = stringResource(WatermarkCorner.TOP_END.labelRes),
                                selected = preferences.watermarkCorner == WatermarkCorner.TOP_END,
                                onClick = { viewModel.setWatermarkCorner(WatermarkCorner.TOP_END) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ChoiceChipPill(
                                label = stringResource(WatermarkCorner.BOTTOM_START.labelRes),
                                selected = preferences.watermarkCorner == WatermarkCorner.BOTTOM_START,
                                onClick = { viewModel.setWatermarkCorner(WatermarkCorner.BOTTOM_START) },
                                modifier = Modifier.weight(1f),
                            )
                            ChoiceChipPill(
                                label = stringResource(WatermarkCorner.BOTTOM_END.labelRes),
                                selected = preferences.watermarkCorner == WatermarkCorner.BOTTOM_END,
                                onClick = { viewModel.setWatermarkCorner(WatermarkCorner.BOTTOM_END) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    HorizontalDivider(color = HairlineBorder)

                    // Watermark size slider + quick presets
                    val sizePercent = (preferences.watermarkScale * 100f).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.setting_watermark_size),
                            style = MaterialTheme.typography.labelLarge.copy(color = SlateTextPrimary),
                        )
                        Text(
                            text = formatNumber("${sizePercent}٪", preferences.persianDigits),
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = SolarAmber,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    Slider(
                        value = preferences.watermarkScale,
                        onValueChange = { viewModel.setWatermarkScale(it) },
                        valueRange = 0.55f..1.35f,
                        colors = SliderDefaults.colors(
                            thumbColor = SolarAmber,
                            activeTrackColor = SolarAmber,
                            inactiveTrackColor = ObsidianBackground,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("watermark_size_slider"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val presets = listOf(
                            R.string.size_small to 0.65f,
                            R.string.size_medium to 0.85f,
                            R.string.size_large to 1.15f,
                        )
                        presets.forEach { (labelRes, presetVal) ->
                            val isSelected = kotlin.math.abs(preferences.watermarkScale - presetVal) < 0.04f
                            ChoiceChipPill(
                                label = stringResource(labelRes),
                                selected = isSelected,
                                onClick = { viewModel.setWatermarkScale(presetVal) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("watermark_size_${(presetVal * 100).roundToInt()}"),
                            )
                        }
                    }

                    HorizontalDivider(color = HairlineBorder)

                    // Custom word / project title on watermark (Pro via Cafe Bazaar)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.setting_custom_text_label),
                            style = MaterialTheme.typography.labelLarge.copy(color = SlateTextPrimary),
                            modifier = Modifier.weight(1f),
                        )
                        if (!preferences.proTextUnlocked) {
                            ProBadgeChip()
                        }
                    }
                    if (preferences.proTextUnlocked) {
                        OutlinedTextField(
                            value = customTextDraft,
                            onValueChange = { incoming ->
                                customTextDraft = if (incoming.text.length <= 48) {
                                    incoming
                                } else {
                                    val clipped = incoming.text.take(48)
                                    incoming.copy(
                                        text = clipped,
                                        selection = TextRange(incoming.selection.start.coerceAtMost(48), incoming.selection.end.coerceAtMost(48)),
                                    )
                                }
                            },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.setting_custom_text_hint),
                                    style = MaterialTheme.typography.bodySmall.copy(color = SlateTextSecondary.copy(alpha = 0.7f)),
                                )
                            },
                            trailingIcon = if (customTextDraft.text.isNotEmpty()) {
                                {
                                    IconButton(
                                        onClick = {
                                            customTextDraft = TextFieldValue("")
                                            viewModel.setCustomWatermarkText("")
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cancel),
                                            tint = SlateTextSecondary,
                                        )
                                    }
                                }
                            } else {
                                null
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SolarAmber,
                                unfocusedBorderColor = HairlineBorder,
                                focusedTextColor = SlateTextPrimary,
                                unfocusedTextColor = SlateTextPrimary,
                                cursorColor = SolarAmber,
                                focusedContainerColor = ObsidianBackground,
                                unfocusedContainerColor = ObsidianBackground,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { focusState ->
                                    val lostFocus = isCustomTextFocused && !focusState.isFocused
                                    isCustomTextFocused = focusState.isFocused
                                    if (lostFocus && customTextDraft.text != preferences.customWatermarkText) {
                                        viewModel.setCustomWatermarkText(customTextDraft.text)
                                    }
                                }
                                .testTag("custom_watermark_text_input"),
                        )
                        if (customTextDraft.text.isNotBlank()) {
                            SwitchSettingRow(
                                label = stringResource(R.string.setting_show_custom_text),
                                checked = preferences.showCustomText,
                                onCheckedChange = viewModel::setShowCustomText,
                                testTag = "toggle_custom_text",
                            )
                        }
                    } else {
                        LockedFeatureRow(
                            label = stringResource(R.string.pro_unlock_cta),
                            hint = stringResource(R.string.setting_custom_text_hint),
                            onClick = { viewModel.openProSheet(BazaarProducts.CUSTOM_TEXT) },
                            testTag = "unlock_custom_text_button",
                        )
                    }

                    HorizontalDivider(color = HairlineBorder)

                    // Custom logo via zero-permission Android Photo Picker (Pro via Cafe Bazaar)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.setting_custom_logo),
                            style = MaterialTheme.typography.labelLarge.copy(color = SlateTextPrimary),
                            modifier = Modifier.weight(1f),
                        )
                        if (!preferences.proLogoUnlocked) {
                            ProBadgeChip()
                        }
                    }
                    if (preferences.proLogoUnlocked) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (logoFile != null) {
                                AsyncImage(
                                    model = logoFile,
                                    contentDescription = stringResource(R.string.setting_custom_logo),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ObsidianBackground)
                                        .border(1.dp, SolarAmber.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                                        .padding(4.dp),
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    logoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SolarAmber),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pick_custom_logo_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        if (logoFile != null) R.string.setting_change_logo else R.string.setting_pick_logo,
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                            if (logoFile != null) {
                                TextButton(
                                    onClick = viewModel::removeCustomLogo,
                                    modifier = Modifier.testTag("remove_custom_logo_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.setting_remove_logo),
                                        tint = com.example.ui.theme.SignalRed,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                        if (logoFile != null) {
                            SwitchSettingRow(
                                label = stringResource(R.string.setting_show_custom_logo),
                                checked = preferences.showCustomLogo,
                                onCheckedChange = viewModel::setShowCustomLogo,
                                testTag = "toggle_custom_logo",
                            )
                        }
                    } else {
                        LockedFeatureRow(
                            label = stringResource(R.string.pro_unlock_cta),
                            hint = stringResource(R.string.pro_custom_logo_desc),
                            onClick = { viewModel.openProSheet(BazaarProducts.CUSTOM_LOGO) },
                            testTag = "unlock_custom_logo_button",
                        )
                    }

                    HorizontalDivider(color = HairlineBorder)

                    Text(
                        text = stringResource(R.string.setting_watermark_items),
                        style = MaterialTheme.typography.labelLarge.copy(color = SlateTextPrimary),
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.setting_show_direction),
                        checked = preferences.showDirection,
                        onCheckedChange = viewModel::setShowDirection,
                        testTag = "toggle_direction",
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.setting_show_coordinates),
                        checked = preferences.showCoordinates,
                        onCheckedChange = viewModel::setShowCoordinates,
                        testTag = "toggle_coordinates",
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.setting_show_altitude),
                        checked = preferences.showAltitude,
                        onCheckedChange = viewModel::setShowAltitude,
                        testTag = "toggle_altitude",
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.setting_show_accuracy),
                        checked = preferences.showAccuracy,
                        onCheckedChange = viewModel::setShowAccuracy,
                        testTag = "toggle_accuracy",
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.setting_show_date),
                        checked = preferences.showDate,
                        onCheckedChange = viewModel::setShowDate,
                        testTag = "toggle_date",
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.setting_show_clock),
                        checked = preferences.showClock,
                        onCheckedChange = viewModel::setShowClock,
                        testTag = "toggle_clock",
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.setting_show_pitch),
                        checked = preferences.showPitch,
                        onCheckedChange = viewModel::setShowPitch,
                        testTag = "toggle_pitch",
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.setting_show_creator),
                        checked = preferences.showCreator,
                        onCheckedChange = viewModel::setShowCreator,
                        testTag = "toggle_creator",
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.setting_persian_digits),
                        checked = preferences.persianDigits,
                        onCheckedChange = viewModel::setPersianDigits,
                        testTag = "toggle_persian_digits",
                    )
                }
            }

            // Section 3: Camera & Video Quality
            SectionHeader(icon = Icons.Rounded.Videocam, title = stringResource(R.string.section_camera))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurfaceHigh,
                border = BorderStroke(1.dp, HairlineBorder),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.setting_video_quality),
                        style = MaterialTheme.typography.labelLarge.copy(color = SlateTextPrimary),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VideoQualityOption.entries.forEach { q ->
                            ChoiceChipPill(
                                label = q.label,
                                selected = preferences.videoQuality == q,
                                onClick = { viewModel.setVideoQuality(q) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quality_${q.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            // Section 4: About & Creator Credit
            SectionHeader(icon = Icons.Rounded.Info, title = stringResource(R.string.section_about))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurfaceHigh,
                border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.shamscam_icon_1798132480845),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = SlateTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Text(
                                text = stringResource(R.string.creator_credit),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = SolarAmber,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.about_description),
                        style = MaterialTheme.typography.bodyMedium.copy(color = SlateTextSecondary),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SolarAmber,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(color = SlateTextPrimary),
        )
    }
}

@Composable
private fun SwitchSettingRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(color = SlateTextPrimary),
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBackground,
                checkedTrackColor = SolarAmber,
                uncheckedThumbColor = SlateTextSecondary,
                uncheckedTrackColor = ObsidianBackground,
            ),
        )
    }
}

@Composable
private fun ChoiceChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) SolarAmber.copy(alpha = 0.2f) else ObsidianBackground,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) SolarAmber else HairlineBorder,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (selected) SolarAmber else SlateTextSecondary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ProBadgeChip() {
    Surface(
        shape = RoundedCornerShape(50),
        color = SolarAmber.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = null,
                tint = SolarAmber,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = stringResource(R.string.pro_badge),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = SolarAmber,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

@Composable
private fun LockedFeatureRow(
    label: String,
    hint: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBackground,
        border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = SolarAmber,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = SolarAmber,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall.copy(color = SlateTextSecondary.copy(alpha = 0.8f)),
                    maxLines = 1,
                )
            }
        }
    }
}

