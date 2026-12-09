package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.HeadstockStyle
import com.example.model.InstrumentType
import com.example.model.NoteNamingMode
import com.example.model.PitchMath
import com.example.model.StringNote
import com.example.model.TuningCatalog
import com.example.model.TuningPreset
import com.example.ui.components.HexInstrumentBadge
import com.example.ui.components.StudioBackArrowIcon
import com.example.ui.components.StudioCheckCircle
import com.example.ui.components.StudioChevronRightIcon
import com.example.ui.components.StudioHeadstockSilhouetteButton
import com.example.ui.theme.StudioColors
import com.example.ui.theme.StudioTypography
import com.example.viewmodel.TunerUiState
import java.util.Locale

@Composable
fun SelectTuningScreen(
    state: TunerUiState,
    onBack: () -> Unit,
    onSelectPreset: (TuningPreset) -> Unit,
    onSelectHeadstockStyle: (HeadstockStyle) -> Unit,
    onCreateCustomTuning: (String, List<StringNote>) -> Unit,
    onDeleteCustomTuning: (String) -> Unit,
    onPreviewNote: (StringNote) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var expandedInstrument by remember { mutableStateOf<InstrumentType?>(null) }
    var showCustomBuilder by remember { mutableStateOf(false) }

    val showHeadstockSwitcher = !state.activePreset.isChromatic &&
        state.activePreset.strings.size == 6

    val expandableInstruments = remember {
        listOf(
            InstrumentType.GUITAR,
            InstrumentType.BASS,
            InstrumentType.UKULELE,
            InstrumentType.VIOLIN,
            InstrumentType.MANDOLIN,
            InstrumentType.BANJO
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioColors.ObsidianBase)
            .statusBarsPadding()
    ) {
        // Custom Studio Header (no Material TopAppBar)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .height(48.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(48.dp)
                    .testTag("select_tuning_back")
                    .clip(CircleShape)
                    .semantics { contentDescription = "Back to tuner" }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true, color = StudioColors.ElectricEmerald),
                        onClick = onBack
                    ),
                contentAlignment = Alignment.Center
            ) {
                StudioBackArrowIcon(tint = StudioColors.TextPrimary)
            }

            Text(
                text = stringResource(R.string.select_tuning_title),
                color = StudioColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 112.dp)
        ) {
            // Section 1: Recent
            item(key = "recent_header") {
                Text(
                    text = stringResource(R.string.recent_section),
                    style = StudioTypography.DisplayLarge,
                    fontSize = 24.sp,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }

            // Headstock Style Switcher (shown when a 6-string guitar tuning is active)
            if (showHeadstockSwitcher) {
                item(key = "headstock_switcher") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(42.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StudioHeadstockSilhouetteButton(
                            style = HeadstockStyle.THREE_PLUS_THREE,
                            isSelected = state.headstockStyle == HeadstockStyle.THREE_PLUS_THREE,
                            onClick = { onSelectHeadstockStyle(HeadstockStyle.THREE_PLUS_THREE) }
                        )
                        StudioHeadstockSilhouetteButton(
                            style = HeadstockStyle.SIX_IN_LINE,
                            isSelected = state.headstockStyle == HeadstockStyle.SIX_IN_LINE,
                            onClick = { onSelectHeadstockStyle(HeadstockStyle.SIX_IN_LINE) }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            // Recent tuning rows
            items(
                items = state.recentPresets,
                key = { "recent_${it.id}" }
            ) { preset ->
                TuningPresetRow(
                    preset = preset,
                    isActive = state.activePreset.id == preset.id,
                    noteNamingMode = state.noteNamingMode,
                    onClick = {
                        onSelectPreset(preset)
                        onBack()
                    }
                )
            }

            // Section 2: All instruments (100% unlocked — zero paywalls/locks)
            item(key = "all_instruments_header") {
                Spacer(modifier = Modifier.height(28.dp))
                Text(
                    text = stringResource(R.string.all_instruments_section),
                    style = StudioTypography.DisplayLarge,
                    fontSize = 24.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            // Expandable instrument categories
            items(
                items = expandableInstruments,
                key = { "inst_${it.name}" }
            ) { instrument ->
                val isExpanded = expandedInstrument == instrument
                val presets = remember(instrument) { TuningCatalog.presetsForInstrument(instrument) }
                val hasActiveChild = presets.any { it.id == state.activePreset.id }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 60.dp)
                            .testTag("instrument_row_${instrument.name.lowercase()}")
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = StudioColors.ElectricEmerald),
                                onClick = {
                                    expandedInstrument = if (isExpanded) null else instrument
                                }
                            )
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HexInstrumentBadge(
                            letter = instrument.badgeLetter,
                            accent = if (hasActiveChild || isExpanded) StudioColors.ElectricEmerald else StudioColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = instrument.displayName,
                                color = StudioColors.TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${presets.size} ${if (presets.size == 1) "tuning" else "tunings"} · ${instrument.defaultStringCount}-string",
                                color = StudioColors.TextMuted,
                                fontSize = 12.sp
                            )
                        }
                        StudioChevronRightIcon(
                            tint = if (isExpanded) StudioColors.ElectricEmerald else StudioColors.TextSecondary,
                            rotatedDown = isExpanded
                        )
                    }

                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, bottom = 8.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(StudioColors.ElevatedPanel)
                                .border(1.dp, StudioColors.HairlineBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                        ) {
                            presets.forEach { preset ->
                                TuningPresetRow(
                                    preset = preset,
                                    isActive = state.activePreset.id == preset.id,
                                    noteNamingMode = state.noteNamingMode,
                                    compact = true,
                                    onClick = {
                                        onSelectPreset(preset)
                                        onBack()
                                    }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(StudioColors.HairlineBorder)
                    )
                }
            }

            // Chromatic Tuner Row (Unlocked)
            item(key = "chromatic_row") {
                val isActive = state.activePreset.isChromatic
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 62.dp)
                            .testTag("instrument_row_chromatic")
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = StudioColors.ElectricEmerald),
                                onClick = {
                                    onSelectPreset(TuningCatalog.chromaticPreset)
                                    onBack()
                                }
                            )
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HexInstrumentBadge(
                            letter = "C",
                            accent = if (isActive) StudioColors.ElectricEmerald else StudioColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.chromatic_title),
                                color = StudioColors.TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Full range C1–B6 · Strobe & stability trail",
                                color = StudioColors.TextMuted,
                                fontSize = 12.sp
                            )
                        }
                        if (isActive) {
                            StudioCheckCircle(modifier = Modifier.size(22.dp))
                        } else {
                            StudioChevronRightIcon()
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isActive) 1.5.dp else 1.dp)
                            .background(if (isActive) StudioColors.ElectricEmerald else StudioColors.HairlineBorder)
                    )
                }
            }

            // Custom Tuning Builder Row (Unlocked)
            item(key = "custom_builder_row") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 62.dp)
                            .testTag("open_custom_tuning_builder")
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = StudioColors.ElectricEmerald),
                                onClick = { showCustomBuilder = true }
                            )
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HexInstrumentBadge(
                            letter = "+",
                            accent = StudioColors.ElectricEmerald
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.custom_tuning_title),
                                color = StudioColors.TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Build your own 4, 5, or 6-string tuning",
                                color = StudioColors.TextMuted,
                                fontSize = 12.sp
                            )
                        }
                        StudioChevronRightIcon(tint = StudioColors.ElectricEmerald)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(StudioColors.HairlineBorder)
                    )
                }
            }

            // Saved Custom Tunings (if any exist)
            if (state.customPresets.isNotEmpty()) {
                item(key = "saved_custom_header") {
                    Spacer(modifier = Modifier.height(22.dp))
                    Text(
                        text = "MY CUSTOM TUNINGS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp,
                        color = StudioColors.TextMuted,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                items(
                    items = state.customPresets,
                    key = { "custom_${it.id}" }
                ) { customPreset ->
                    TuningPresetRow(
                        preset = customPreset,
                        isActive = state.activePreset.id == customPreset.id,
                        noteNamingMode = state.noteNamingMode,
                        onDelete = { onDeleteCustomTuning(customPreset.id) },
                        onClick = {
                            onSelectPreset(customPreset)
                            onBack()
                        }
                    )
                }
            }
        }
    }

    if (showCustomBuilder) {
        CustomTuningBuilderDialog(
            a4CalibrationHz = state.a4CalibrationHz,
            noteNamingMode = state.noteNamingMode,
            onDismiss = { showCustomBuilder = false },
            onPreviewNote = onPreviewNote,
            onSave = { name, notes ->
                showCustomBuilder = false
                onCreateCustomTuning(name, notes)
                onBack()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TuningPresetRow(
    preset: TuningPreset,
    isActive: Boolean,
    noteNamingMode: NoteNamingMode,
    compact: Boolean = false,
    onDelete: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tuning_preset_${preset.id}")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = StudioColors.ElectricEmerald),
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = if (compact) 54.dp else 66.dp)
                .padding(vertical = if (compact) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (compact) preset.name else preset.instrumentLabel,
                    color = if (isActive) StudioColors.ElectricEmerald else StudioColors.TextPrimary,
                    fontSize = if (compact) 15.sp else 16.sp,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = preset.name,
                        color = StudioColors.TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Compact rounded note-octave badges
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1.25f)
            ) {
                preset.strings.forEach { note ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(StudioColors.InteractiveSurface)
                            .border(
                                width = 1.dp,
                                color = if (isActive) StudioColors.ElectricEmerald.copy(alpha = 0.25f) else StudioColors.HairlineBorder,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = note.badgeLabel(noteNamingMode),
                            style = StudioTypography.MonoBadge,
                            color = StudioColors.TextPrimary
                        )
                    }
                }
            }

            if (isActive) {
                StudioCheckCircle(modifier = Modifier.size(22.dp))
            } else if (onDelete != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(StudioColors.InteractiveSurface)
                        .border(1.dp, StudioColors.HairlineBorder, CircleShape)
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "×",
                        color = StudioColors.CoralRed,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Thin emerald bottom accent line on active tuning, hairline border otherwise
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isActive) 1.6.dp else 1.dp)
                .background(if (isActive) StudioColors.ElectricEmerald else StudioColors.HairlineBorder)
        )
    }
}

@Composable
private fun CustomTuningBuilderDialog(
    a4CalibrationHz: Float,
    noteNamingMode: NoteNamingMode,
    onDismiss: () -> Unit,
    onPreviewNote: (StringNote) -> Unit,
    onSave: (String, List<StringNote>) -> Unit
) {
    var name by remember { mutableStateOf("My Studio Tuning") }
    var stringCount by remember { mutableIntStateOf(6) }

    val defaultSix = remember { listOf(40, 45, 50, 55, 59, 64) }
    val defaultFive = remember { listOf(67, 50, 55, 59, 62) }
    val defaultFour = remember { listOf(28, 33, 38, 43) }

    val midiNotes = remember {
        mutableStateListOf<Int>().apply { addAll(defaultSix) }
    }

    fun applyStringCount(count: Int) {
        stringCount = count
        midiNotes.clear()
        when (count) {
            4 -> midiNotes.addAll(defaultFour)
            5 -> midiNotes.addAll(defaultFive)
            else -> midiNotes.addAll(defaultSix)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(StudioColors.ElevatedPanel)
                .border(1.dp, StudioColors.StrongBorder, RoundedCornerShape(22.dp))
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Custom Tuning Builder",
                        style = StudioTypography.SectionTitle
                    )
                    Text(
                        text = "Tap any note badge to hear its reference tone",
                        fontSize = 12.sp,
                        color = StudioColors.TextMuted
                    )
                }
            }

            // Custom Name Input (no generic M3 OutlinedTextField)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "TUNING NAME",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = StudioColors.TextMuted
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.InteractiveSurface)
                        .border(1.dp, StudioColors.HairlineBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 13.dp)
                ) {
                    BasicTextField(
                        value = name,
                        onValueChange = { if (it.length <= 28) name = it },
                        singleLine = true,
                        cursorBrush = SolidColor(StudioColors.ElectricEmerald),
                        textStyle = TextStyle(
                            color = StudioColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_tuning_name_input")
                    )
                }
            }

            // String Count Selector (4, 5, 6)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "STRINGS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = StudioColors.TextMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 5, 6).forEach { count ->
                        val selected = stringCount == count
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("custom_count_$count")
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) StudioColors.EmeraldSoft else StudioColors.InteractiveSurface)
                                .border(
                                    1.dp,
                                    if (selected) StudioColors.ElectricEmerald else StudioColors.HairlineBorder,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { applyStringCount(count) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$count Strings",
                                color = if (selected) StudioColors.ElectricEmerald else StudioColors.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Per-string tactile - / + semitone steppers
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                midiNotes.forEachIndexed { idx, midi ->
                    val note = StringNote(midi)
                    val freq = note.frequencyHz(a4CalibrationHz)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioColors.ObsidianBase)
                            .border(1.dp, StudioColors.HairlineBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "String ${stringCount - idx}",
                            color = StudioColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )

                        // Tappable note preview badge
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(StudioColors.InteractiveSurface)
                                .clickable { onPreviewNote(note) }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = note.badgeLabel(noteNamingMode),
                                style = StudioTypography.MonoReadout,
                                color = StudioColors.ElectricEmerald
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f Hz", freq),
                                style = StudioTypography.MonoBadge,
                                fontSize = 10.sp,
                                color = StudioColors.TextMuted
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(StudioColors.InteractiveSurface)
                                    .border(1.dp, StudioColors.HairlineBorder, CircleShape)
                                    .clickable {
                                        if (midi > PitchMath.MIN_MIDI) {
                                            val next = midi - 1
                                            midiNotes[idx] = next
                                            onPreviewNote(StringNote(next))
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "−",
                                    color = StudioColors.TextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(StudioColors.InteractiveSurface)
                                    .border(1.dp, StudioColors.HairlineBorder, CircleShape)
                                    .clickable {
                                        if (midi < PitchMath.MAX_MIDI) {
                                            val next = midi + 1
                                            midiNotes[idx] = next
                                            onPreviewNote(StringNote(next))
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+",
                                    color = StudioColors.TextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioColors.InteractiveSurface)
                        .border(1.dp, StudioColors.HairlineBorder, RoundedCornerShape(14.dp))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        color = StudioColors.TextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1.3f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("save_custom_tuning_button")
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioColors.ElectricEmerald)
                        .clickable {
                            onSave(name, midiNotes.map { StringNote(it) })
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Save & Apply",
                        color = StudioColors.ObsidianBase,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
