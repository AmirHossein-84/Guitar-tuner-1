package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.NoteNamingMode
import com.example.model.WoodFinish
import com.example.ui.components.StudioCalibrationSlider
import com.example.ui.components.StudioToggleSwitch
import com.example.ui.theme.StudioColors
import com.example.ui.theme.StudioTypography
import com.example.ui.theme.woodPaletteFor
import com.example.viewmodel.TunerUiState
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun SettingsScreen(
    state: TunerUiState,
    onBack: () -> Unit,
    onA4CalibrationChange: (Float) -> Unit,
    onWoodFinishChange: (WoodFinish) -> Unit,
    onLeftHandedChange: (Boolean) -> Unit,
    onNoteNamingChange: (NoteNamingMode) -> Unit,
    onChimeChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onDemoModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val a4Int = state.a4CalibrationHz.roundToInt()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioColors.ObsidianBase)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 114.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.settings_title),
                style = StudioTypography.DisplayLarge
            )
            Text(
                text = "CALIBRATION · LUTHIER FINISH · HARDWARE DSP",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
                color = StudioColors.TextMuted
            )
        }

        // 1. Reference Pitch (A4 Calibration)
        StudioSettingsCard(title = "REFERENCE PITCH (A4)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$a4Int",
                        style = StudioTypography.MonoLarge,
                        fontSize = 32.sp,
                        color = StudioColors.ElectricEmerald
                    )
                    Text(
                        text = "Hz",
                        style = StudioTypography.MonoReadout,
                        color = StudioColors.TextSecondary,
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }

                // Quick Reset 440 Hz pill
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .testTag("reset_a4_button")
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (a4Int == 440) StudioColors.InteractiveSurface else StudioColors.EmeraldSoft
                        )
                        .border(
                            1.dp,
                            if (a4Int == 440) StudioColors.HairlineBorder else StudioColors.ElectricEmerald.copy(alpha = 0.5f),
                            RoundedCornerShape(18.dp)
                        )
                        .clickable { onA4CalibrationChange(440f) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset 440 Hz",
                        color = if (a4Int == 440) StudioColors.TextMuted else StudioColors.ElectricEmerald,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalibrationStepButton(
                    label = "−1",
                    testTagName = "a4_minus_button",
                    onClick = { onA4CalibrationChange((a4Int - 1).toFloat()) }
                )
                StudioCalibrationSlider(
                    value = state.a4CalibrationHz,
                    valueRange = 415f..465f,
                    onValueChange = onA4CalibrationChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("a4_calibration_slider")
                )
                CalibrationStepButton(
                    label = "+1",
                    testTagName = "a4_plus_button",
                    onClick = { onA4CalibrationChange((a4Int + 1).toFloat()) }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 56.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("415 Hz", style = StudioTypography.MonoBadge, color = StudioColors.TextMuted)
                Text("440 Hz", style = StudioTypography.MonoBadge, color = StudioColors.TextSecondary)
                Text("465 Hz", style = StudioTypography.MonoBadge, color = StudioColors.TextMuted)
            }
        }

        // 2. Headstock Finish Swatches
        StudioSettingsCard(title = "HEADSTOCK WOOD FINISH") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WoodFinish.entries.forEach { finish ->
                    WoodFinishSwatchCard(
                        finish = finish,
                        selected = state.woodFinish == finish,
                        onClick = { onWoodFinishChange(finish) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Instrument & Notation
        StudioSettingsCard(title = "INSTRUMENT & NOTATION") {
            SettingsToggleRow(
                title = "Left-Handed Mode",
                subtitle = "Mirrors the headstock and tuning pegs horizontally",
                checked = state.isLeftHanded,
                onCheckedChange = onLeftHandedChange,
                testTagName = "left_handed_switch"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .height(1.dp)
                    .background(StudioColors.HairlineBorder)
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Note Naming",
                    style = StudioTypography.CardTitle
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NoteNamingMode.entries.forEach { mode ->
                        val selected = state.noteNamingMode == mode
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 56.dp)
                                .testTag("note_naming_${mode.name.lowercase()}")
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) StudioColors.EmeraldSoft else StudioColors.InteractiveSurface)
                                .border(
                                    1.dp,
                                    if (selected) StudioColors.ElectricEmerald else StudioColors.HairlineBorder,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onNoteNamingChange(mode) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = mode.label,
                                color = if (selected) StudioColors.ElectricEmerald else StudioColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = mode.example,
                                color = StudioColors.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // 4. Audio & Haptic Feedback
        StudioSettingsCard(title = "FEEDBACK & AUDIO") {
            SettingsToggleRow(
                title = "In-Tune Chime",
                subtitle = "Play a soft harmonic bell when a string locks in tune",
                checked = state.inTuneChimeEnabled,
                onCheckedChange = onChimeChange,
                testTagName = "in_tune_chime_switch"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .height(1.dp)
                    .background(StudioColors.HairlineBorder)
            )

            SettingsToggleRow(
                title = "Haptic Feedback",
                subtitle = "Subtle tactile tick on peg taps and pitch lock",
                checked = state.hapticsEnabled,
                onCheckedChange = onHapticsChange,
                testTagName = "haptics_switch"
            )
        }

        // 5. Demo / Simulator Mode
        StudioSettingsCard(title = "TEST SIMULATOR") {
            SettingsToggleRow(
                title = "Demo / Simulator Mode",
                subtitle = "Feeds realistic drifting pitch signals so you can test the meter, strings, and lock effect without an instrument",
                checked = state.isDemoModeEnabled,
                onCheckedChange = onDemoModeChange,
                testTagName = "demo_mode_switch"
            )
        }
    }
}

@Composable
private fun StudioSettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(StudioColors.ElevatedPanel)
            .border(1.dp, StudioColors.HairlineBorder, RoundedCornerShape(18.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
            color = StudioColors.TextMuted
        )
        content()
    }
}

@Composable
private fun CalibrationStepButton(
    label: String,
    testTagName: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .testTag(testTagName)
            .clip(CircleShape)
            .background(StudioColors.InteractiveSurface)
            .border(1.dp, StudioColors.HairlineBorder, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = StudioColors.ElectricEmerald),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = StudioTypography.MonoReadout,
            color = StudioColors.TextPrimary
        )
    }
}

@Composable
private fun WoodFinishSwatchCard(
    finish: WoodFinish,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = woodPaletteFor(finish)
    Column(
        modifier = modifier
            .testTag("wood_finish_${finish.name.lowercase()}")
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) StudioColors.EmeraldSoft else StudioColors.InteractiveSurface)
            .border(
                width = if (selected) 1.6.dp else 1.dp,
                color = if (selected) StudioColors.ElectricEmerald else StudioColors.HairlineBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = StudioColors.ElectricEmerald),
                onClick = onClick
            )
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Procedural wood-grain swatch preview
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(9.dp))
                .border(1.dp, StudioColors.HairlineBorder, RoundedCornerShape(9.dp))
        ) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(palette.light, palette.mid, palette.dark),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
            )
            for (i in 0..7) {
                val y = size.height * (i + 0.5f) / 8f
                val path = Path().apply {
                    moveTo(0f, y)
                    cubicTo(
                        size.width * 0.35f, y + sin(i * 1.4f) * 3.dp.toPx(),
                        size.width * 0.70f, y - sin(i * 1.9f) * 3.dp.toPx(),
                        size.width, y
                    )
                }
                drawPath(
                    path = path,
                    color = palette.grain,
                    style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        Text(
            text = finish.label.replace(" ", "\n"),
            color = if (selected) StudioColors.ElectricEmerald else StudioColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            lineHeight = 14.sp,
            maxLines = 2
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTagName: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = StudioTypography.CardTitle
            )
            Text(
                text = subtitle,
                color = StudioColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }

        StudioToggleSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            contentDesc = title,
            modifier = Modifier.testTag(testTagName)
        )
    }
}
