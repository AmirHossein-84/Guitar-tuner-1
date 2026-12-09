package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.AureaTuneWordmark
import com.example.ui.components.ChromaticPrecisionPanel
import com.example.ui.components.HeadstockInteractivePanel
import com.example.ui.components.PrecisionMeterCanvas
import com.example.ui.components.StudioChevronRightIcon
import com.example.ui.components.StudioToggleSwitch
import com.example.ui.theme.StudioColors
import com.example.ui.theme.StudioTypography
import com.example.ui.theme.pitchColorForCents
import com.example.viewmodel.TunerUiState
import kotlin.math.roundToInt

@Composable
fun TunerScreen(
    state: TunerUiState,
    onOpenSelectTuning: () -> Unit,
    onToggleAutoMode: (Boolean) -> Unit,
    onStringButtonTapped: (Int) -> Unit,
    onRequestMicPermission: () -> Unit,
    onEnableDemoMode: () -> Unit,
    onDisableDemoMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAccent by animateColorAsState(
        targetValue = pitchColorForCents(state.centsOffset, state.hasSignal, state.isInTuneLocked),
        animationSpec = tween(180),
        label = "tuner_status_accent"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioColors.ObsidianBase)
            .statusBarsPadding()
            .padding(bottom = 86.dp) // Clearance above floating glass nav dock
    ) {
        // 1. Custom Bespoke Top Bar (zero Material TopAppBar)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AureaTuneWordmark()
                    if (state.isDemoModeEnabled) {
                        Box(
                            modifier = Modifier
                                .testTag("demo_mode_chip")
                                .clip(RoundedCornerShape(10.dp))
                                .background(StudioColors.EmeraldSoft)
                                .border(1.dp, StudioColors.ElectricEmerald.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onDisableDemoMode)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "DEMO",
                                color = StudioColors.ElectricEmerald,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }
                    if (state.a4CalibrationHz.roundToInt() != 440) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(StudioColors.InteractiveSurface)
                                .border(1.dp, StudioColors.HairlineBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "A=${state.a4CalibrationHz.roundToInt()}",
                                style = StudioTypography.MonoBadge,
                                color = StudioColors.TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Tappable active instrument & tuning pill
                Row(
                    modifier = Modifier
                        .testTag("active_tuning_selector")
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true, color = StudioColors.ElectricEmerald),
                            onClick = onOpenSelectTuning
                        )
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = state.activePreset.instrumentLabel,
                                color = StudioColors.TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            StudioChevronRightIcon(
                                tint = StudioColors.TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = state.activePreset.name,
                            color = StudioColors.TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Right side: Custom smooth AUTO pill switch (hidden only in Chromatic mode where it's always chromatic auto)
            if (!state.activePreset.isChromatic) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.auto_label),
                        color = if (state.isAutoMode) StudioColors.TextPrimary else StudioColors.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )
                    StudioToggleSwitch(
                        checked = state.isAutoMode,
                        onCheckedChange = onToggleAutoMode,
                        contentDesc = "Auto string detection",
                        modifier = Modifier.testTag("auto_mode_switch")
                    )
                }
            }
        }

        // 2. Upper Half — Precision Oscilloscope Tuning Meter
        PrecisionMeterCanvas(
            centsOffset = state.centsOffset,
            hasSignal = state.hasSignal,
            isInTuneLocked = state.isInTuneLocked,
            detectedNoteLabel = state.detectedNoteLabel,
            detectedHz = state.detectedFrequencyHz,
            targetHz = state.targetFrequencyHz,
            lockPulseId = state.lockPulseId,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.36f)
        )

        // 3. Floating Real-Time Status Guidance Pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            val pillBorderColor by animateColorAsState(
                targetValue = when {
                    state.isInTuneLocked -> StudioColors.ElectricEmerald.copy(alpha = 0.65f)
                    state.hasSignal -> activeAccent.copy(alpha = 0.40f)
                    else -> StudioColors.HairlineBorder
                },
                animationSpec = tween(180),
                label = "status_pill_border"
            )
            val pillBg by animateColorAsState(
                targetValue = when {
                    state.isInTuneLocked -> StudioColors.EmeraldSoft
                    else -> StudioColors.InteractiveSurface.copy(alpha = 0.92f)
                },
                animationSpec = tween(180),
                label = "status_pill_bg"
            )

            Row(
                modifier = Modifier
                    .testTag("tuner_status_pill")
                    .clip(RoundedCornerShape(24.dp))
                    .background(pillBg)
                    .border(1.dp, pillBorderColor, RoundedCornerShape(24.dp))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.hasSignal) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(activeAccent)
                    )
                }
                Text(
                    text = state.statusGuidance,
                    color = if (state.isInTuneLocked) StudioColors.ElectricEmerald else StudioColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = if (state.isInTuneLocked) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Sleek Microphone Permission Prompt Banner (non-blocking — reference string buttons still work!)
        AnimatedVisibility(
            visible = !state.hasMicPermission && !state.isDemoModeEnabled,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            MicPermissionPromptCard(
                onGrantClick = onRequestMicPermission,
                onDemoClick = onEnableDemoMode,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
        }

        // 4. Lower Half — Procedural Vector Headstock OR Chromatic Precision Studio Readout
        if (state.activePreset.isChromatic) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.64f),
                contentAlignment = Alignment.Center
            ) {
                ChromaticPrecisionPanel(
                    noteName = state.detectedNoteLabel,
                    octave = state.detectedOctave,
                    centsOffset = state.centsOffset,
                    hasSignal = state.hasSignal,
                    isInTuneLocked = state.isInTuneLocked,
                    detectedHz = state.detectedFrequencyHz,
                    targetHz = state.targetFrequencyHz,
                    centsHistory = state.centsHistory
                )
            }
        } else {
            HeadstockInteractivePanel(
                preset = state.activePreset,
                headstockStyle = state.headstockStyle,
                woodFinish = state.woodFinish,
                isLeftHanded = state.isLeftHanded,
                noteNamingMode = state.noteNamingMode,
                activeStringIndex = state.selectedStringIndex,
                tunedStringIndices = state.tunedStringIndices,
                centsOffset = state.centsOffset,
                hasSignal = state.hasSignal,
                isInTuneLocked = state.isInTuneLocked,
                vibrationEnergy = state.vibrationEnergy,
                onStringButtonClick = onStringButtonTapped,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.64f)
            )
        }
    }
}

@Composable
private fun MicPermissionPromptCard(
    onGrantClick: () -> Unit,
    onDemoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StudioColors.ElevatedPanel)
            .border(1.dp, StudioColors.ElectricEmerald.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.mic_permission_title),
            color = StudioColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = stringResource(R.string.mic_permission_body),
            color = StudioColors.TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp)
                    .testTag("grant_mic_button")
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.ElectricEmerald)
                    .clickable(onClick = onGrantClick)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.mic_permission_grant),
                    color = StudioColors.ObsidianBase,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp)
                    .testTag("try_demo_button")
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioColors.InteractiveSurface)
                    .border(1.dp, StudioColors.HairlineBorder, RoundedCornerShape(12.dp))
                    .clickable(onClick = onDemoClick)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.mic_permission_demo),
                    color = StudioColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
