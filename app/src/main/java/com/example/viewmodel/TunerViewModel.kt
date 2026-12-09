package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioEngine
import com.example.audio.AudioFrameSignal
import com.example.audio.ToneSynthesizer
import com.example.model.HeadstockStyle
import com.example.model.InstrumentType
import com.example.model.NoteNamingMode
import com.example.model.PitchMath
import com.example.model.StringNote
import com.example.model.TuningCatalog
import com.example.model.TuningPreset
import com.example.model.WoodFinish
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

data class TunerUiState(
    val activePreset: TuningPreset = TuningCatalog.guitarStandard,
    val headstockStyle: HeadstockStyle = HeadstockStyle.THREE_PLUS_THREE,
    val woodFinish: WoodFinish = WoodFinish.VINTAGE_MAHOGANY,
    val isAutoMode: Boolean = true,
    val selectedStringIndex: Int? = null,
    val tunedStringIndices: Set<Int> = emptySet(),
    val hasSignal: Boolean = false,
    val detectedFrequencyHz: Double? = null,
    val targetFrequencyHz: Double? = null,
    val centsOffset: Float = 0f,
    val detectedNoteLabel: String = "",
    val detectedOctave: Int? = null,
    val isInTuneLocked: Boolean = false,
    val lockPulseId: Int = 0,
    val vibrationEnergy: Float = 0f,
    val centsHistory: List<Float> = emptyList(),
    val statusGuidance: String = "Start tuning by playing any string",
    val recentPresets: List<TuningPreset> = listOf(
        TuningCatalog.guitarStandard,
        TuningCatalog.bassStandard,
        TuningCatalog.ukuleleStandard
    ),
    val customPresets: List<TuningPreset> = emptyList(),
    val a4CalibrationHz: Float = 440f,
    val isLeftHanded: Boolean = false,
    val noteNamingMode: NoteNamingMode = NoteNamingMode.STANDARD,
    val inTuneChimeEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val isDemoModeEnabled: Boolean = false,
    val hasMicPermission: Boolean = false
)

class TunerViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val toneSynthesizer = ToneSynthesizer(viewModelScope)
    private val audioEngine = AudioEngine(viewModelScope, ::onAudioSignal)

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<TunerUiState> = _uiState.asStateFlow()

    private var isHostActive = false
    private var inTuneSinceMs: Long = 0L
    private var lastSignalMs: Long = 0L
    private var lastLockFiredAtMs: Long = 0L
    private var pluckDecayJob: Job? = null
    private var manualPluckEnergy: Float = 0f
    private var simAutoStringCursor: Int = 0

    private fun loadInitialState(): TunerUiState {
        val a4 = prefs.getFloat(KEY_A4_HZ, 440f).coerceIn(415f, 465f)
        val style = prefs.getString(KEY_HEADSTOCK_STYLE, HeadstockStyle.THREE_PLUS_THREE.name)
            ?.let { runCatching { HeadstockStyle.valueOf(it) }.getOrNull() }
            ?: HeadstockStyle.THREE_PLUS_THREE
        val wood = prefs.getString(KEY_WOOD_FINISH, WoodFinish.VINTAGE_MAHOGANY.name)
            ?.let { runCatching { WoodFinish.valueOf(it) }.getOrNull() }
            ?: WoodFinish.VINTAGE_MAHOGANY
        val naming = prefs.getString(KEY_NOTE_NAMING, NoteNamingMode.STANDARD.name)
            ?.let { runCatching { NoteNamingMode.valueOf(it) }.getOrNull() }
            ?: NoteNamingMode.STANDARD
        val leftHanded = prefs.getBoolean(KEY_LEFT_HANDED, false)
        val chime = prefs.getBoolean(KEY_CHIME, true)
        val haptics = prefs.getBoolean(KEY_HAPTICS, true)
        val demo = prefs.getBoolean(KEY_DEMO_MODE, false)

        val customList = loadCustomPresets()
        val recentIds = prefs.getString(KEY_RECENT_IDS, null)
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?: TuningCatalog.defaultRecentIds

        val recents = recentIds.mapNotNull { TuningCatalog.findById(it, customList) }
            .ifEmpty { TuningCatalog.defaultRecentIds.mapNotNull { TuningCatalog.findById(it) } }

        val activeId = prefs.getString(KEY_ACTIVE_PRESET_ID, TuningCatalog.guitarStandard.id)
            ?: TuningCatalog.guitarStandard.id
        val active = TuningCatalog.findById(activeId, customList) ?: TuningCatalog.guitarStandard

        return TunerUiState(
            activePreset = active,
            headstockStyle = style,
            woodFinish = wood,
            recentPresets = recents,
            customPresets = customList,
            a4CalibrationHz = a4,
            isLeftHanded = leftHanded,
            noteNamingMode = naming,
            inTuneChimeEnabled = chime,
            hapticsEnabled = haptics,
            isDemoModeEnabled = demo
        )
    }

    fun updateMicPermission(granted: Boolean) {
        val changed = _uiState.value.hasMicPermission != granted
        _uiState.update { it.copy(hasMicPermission = granted) }
        if (changed || isHostActive) {
            syncAudioEngine()
        }
    }

    fun onHostResumed() {
        isHostActive = true
        syncAudioEngine()
    }

    fun onHostPaused() {
        isHostActive = false
        audioEngine.stop()
    }

    private fun syncAudioEngine() {
        if (!isHostActive) {
            audioEngine.stop()
            return
        }
        val state = _uiState.value
        when {
            state.isDemoModeEnabled -> {
                audioEngine.startSimulator { resolveSimulationTargetHz() }
            }
            state.hasMicPermission -> {
                audioEngine.startMicrophone()
            }
            else -> {
                audioEngine.stop()
            }
        }
    }

    private fun resolveSimulationTargetHz(): Double {
        val state = _uiState.value
        if (state.activePreset.isChromatic) {
            val chromaticNotes = intArrayOf(69, 64, 62, 57, 55, 60) // A4, E4, D4, A3, G3, C4
            val midi = chromaticNotes[simAutoStringCursor % chromaticNotes.size]
            return StringNote(midi).frequencyHz(state.a4CalibrationHz)
        }
        val strings = state.activePreset.strings
        if (strings.isEmpty()) return state.a4CalibrationHz.toDouble()
        val idx = if (!state.isAutoMode && state.selectedStringIndex != null) {
            state.selectedStringIndex.coerceIn(0, strings.lastIndex)
        } else {
            simAutoStringCursor % strings.size
        }
        return strings[idx].frequencyHz(state.a4CalibrationHz)
    }

    private fun onAudioSignal(frame: AudioFrameSignal) {
        val now = System.currentTimeMillis()
        val state = _uiState.value
        val freq = frame.frequencyHz

        if (freq == null || freq <= 0.0) {
            val elapsedSinceSignal = now - lastSignalMs
            // Short 480ms hold so meter stays calm between plucks, then return gracefully to idle
            if (elapsedSinceSignal > 480L && state.hasSignal) {
                inTuneSinceMs = 0L
                if (frame.isSimulated && state.isAutoMode) {
                    simAutoStringCursor++
                }
                _uiState.update {
                    it.copy(
                        hasSignal = false,
                        detectedFrequencyHz = null,
                        centsOffset = 0f,
                        isInTuneLocked = false,
                        vibrationEnergy = manualPluckEnergy,
                        statusGuidance = if (it.isAutoMode || it.activePreset.isChromatic) {
                            "Start tuning by playing any string"
                        } else {
                            val targetNote = it.selectedStringIndex
                                ?.let { idx -> it.activePreset.strings.getOrNull(idx) }
                            if (targetNote != null) {
                                "Play ${targetNote.badgeLabel(it.noteNamingMode)} string"
                            } else {
                                "Start tuning by playing any string"
                            }
                        }
                    )
                }
            }
            return
        }

        lastSignalMs = now

        if (state.activePreset.isChromatic) {
            val match = PitchMath.nearestChromaticNote(freq, state.a4CalibrationHz)
            val cents = match.centsOffset.toFloat()
            val clampedCents = cents.coerceIn(-50f, 50f)
            val (locked, newPulseId) = evaluateInTuneLock(cents, now, state, null)
            val updatedHistory = (state.centsHistory + clampedCents).takeLast(48)

            _uiState.update {
                it.copy(
                    hasSignal = true,
                    detectedFrequencyHz = freq,
                    targetFrequencyHz = match.targetHz,
                    centsOffset = clampedCents,
                    detectedNoteLabel = match.note.letterName(it.noteNamingMode),
                    detectedOctave = match.note.octave,
                    isInTuneLocked = locked,
                    lockPulseId = newPulseId,
                    vibrationEnergy = maxOf(manualPluckEnergy, (frame.amplitude * 2.4f).coerceIn(0.2f, 1f)),
                    centsHistory = updatedHistory,
                    statusGuidance = guidanceFor(cents, locked)
                )
            }
        } else {
            val strings = state.activePreset.strings
            if (strings.isEmpty()) return

            val targetIdx = if (state.isAutoMode) {
                PitchMath.findNearestStringIndex(
                    freqHz = freq,
                    strings = strings,
                    a4Hz = state.a4CalibrationHz,
                    currentIndex = state.selectedStringIndex
                )
            } else {
                (state.selectedStringIndex ?: 0).coerceIn(0, strings.lastIndex)
            }

            val targetNote = strings[targetIdx]
            val targetHz = targetNote.frequencyHz(state.a4CalibrationHz)
            val cents = PitchMath.centsBetween(freq, targetHz).toFloat()
            val clampedCents = cents.coerceIn(-50f, 50f)

            // Reset lock hold timer if auto-detection switched strings
            if (state.selectedStringIndex != targetIdx) {
                inTuneSinceMs = 0L
            }

            val (locked, newPulseId) = evaluateInTuneLock(cents, now, state, targetIdx)
            val updatedTuned = if (locked) state.tunedStringIndices + targetIdx else state.tunedStringIndices

            _uiState.update {
                it.copy(
                    hasSignal = true,
                    selectedStringIndex = targetIdx,
                    detectedFrequencyHz = freq,
                    targetFrequencyHz = targetHz,
                    centsOffset = clampedCents,
                    detectedNoteLabel = targetNote.letterName(it.noteNamingMode),
                    detectedOctave = targetNote.octave,
                    isInTuneLocked = locked,
                    lockPulseId = newPulseId,
                    tunedStringIndices = updatedTuned,
                    vibrationEnergy = maxOf(manualPluckEnergy, (frame.amplitude * 2.4f).coerceIn(0.25f, 1f)),
                    statusGuidance = guidanceFor(cents, locked)
                )
            }
        }
    }

    private fun evaluateInTuneLock(
        cents: Float,
        nowMs: Long,
        state: TunerUiState,
        targetStringIndex: Int?
    ): Pair<Boolean, Int> {
        val absCents = abs(cents)
        return if (absCents <= IN_TUNE_TOLERANCE_CENTS) {
            if (inTuneSinceMs == 0L) {
                inTuneSinceMs = nowMs
            }
            val heldMs = nowMs - inTuneSinceMs
            if (heldMs >= IN_TUNE_HOLD_MS) {
                val newlyLocked = !state.isInTuneLocked && (nowMs - lastLockFiredAtMs > 900L)
                if (newlyLocked) {
                    lastLockFiredAtMs = nowMs
                    if (state.hapticsEnabled) triggerLockHaptic()
                    if (state.inTuneChimeEnabled) toneSynthesizer.playInTuneChime()
                    true to (state.lockPulseId + 1)
                } else {
                    true to state.lockPulseId
                }
            } else {
                state.isInTuneLocked to state.lockPulseId
            }
        } else if (state.isInTuneLocked && absCents <= IN_TUNE_RELEASE_CENTS) {
            true to state.lockPulseId
        } else {
            inTuneSinceMs = 0L
            false to state.lockPulseId
        }
    }

    private fun guidanceFor(cents: Float, isLocked: Boolean): String {
        if (isLocked) return "In Tune ✓"
        val absC = abs(cents)
        return when {
            absC <= 3f -> "Hold steady…"
            cents < -14f -> "Tune Up · Flat"
            cents < 0f -> "Slightly Flat · Tune Up"
            cents > 14f -> "Tune Down · Sharp"
            else -> "Slightly Sharp · Tune Down"
        }
    }

    fun setAutoMode(enabled: Boolean) {
        inTuneSinceMs = 0L
        _uiState.update { state ->
            val nextIdx = if (enabled) {
                if (state.hasSignal) state.selectedStringIndex else null
            } else {
                state.selectedStringIndex ?: 0
            }
            val targetNote = nextIdx?.let { state.activePreset.strings.getOrNull(it) }
            state.copy(
                isAutoMode = enabled,
                selectedStringIndex = nextIdx,
                targetFrequencyHz = targetNote?.frequencyHz(state.a4CalibrationHz),
                isInTuneLocked = false,
                statusGuidance = if (enabled) {
                    "Start tuning by playing any string"
                } else if (targetNote != null) {
                    "Play ${targetNote.badgeLabel(state.noteNamingMode)} string"
                } else {
                    "Select a string to tune"
                }
            )
        }
    }

    fun onStringButtonTapped(stringIndex: Int) {
        val state = _uiState.value
        val note = state.activePreset.strings.getOrNull(stringIndex) ?: return
        val freq = note.frequencyHz(state.a4CalibrationHz)

        inTuneSinceMs = 0L
        _uiState.update {
            it.copy(
                isAutoMode = false,
                selectedStringIndex = stringIndex,
                targetFrequencyHz = freq,
                isInTuneLocked = false,
                detectedNoteLabel = note.letterName(it.noteNamingMode),
                statusGuidance = "Play ${note.badgeLabel(it.noteNamingMode)} string"
            )
        }

        // Play warm Karplus-Strong plucked acoustic reference tone
        toneSynthesizer.playPluckedString(freq)

        // Subtle tactile tap feedback
        if (state.hapticsEnabled) {
            triggerLightTapHaptic()
        }

        // Visually vibrate the tapped string with smooth natural decay
        startPluckVibrationDecay()

        // If simulator is active, immediately restart simulated tuning onto this string
        if (state.isDemoModeEnabled) {
            audioEngine.triggerSimulationPluck()
        }
    }

    fun previewNote(note: StringNote) {
        val freq = note.frequencyHz(_uiState.value.a4CalibrationHz)
        toneSynthesizer.playPluckedString(freq, durationSec = 1.2)
    }

    private fun startPluckVibrationDecay() {
        pluckDecayJob?.cancel()
        manualPluckEnergy = 1.0f
        pluckDecayJob = viewModelScope.launch {
            var energy = 1.0f
            while (energy > 0.03f) {
                manualPluckEnergy = energy
                _uiState.update { it.copy(vibrationEnergy = maxOf(it.vibrationEnergy, energy)) }
                delay(32)
                energy *= 0.91f
            }
            manualPluckEnergy = 0f
            _uiState.update { state ->
                if (!state.hasSignal) state.copy(vibrationEnergy = 0f) else state
            }
        }
    }

    fun selectPreset(preset: TuningPreset) {
        inTuneSinceMs = 0L
        simAutoStringCursor = 0
        val current = _uiState.value
        val updatedRecents = if (preset.isChromatic) {
            current.recentPresets
        } else {
            (listOf(preset) + current.recentPresets.filter { it.id != preset.id }).take(5)
        }

        prefs.edit()
            .putString(KEY_ACTIVE_PRESET_ID, preset.id)
            .putString(KEY_RECENT_IDS, updatedRecents.joinToString(",") { it.id })
            .apply()

        _uiState.update {
            it.copy(
                activePreset = preset,
                recentPresets = updatedRecents,
                selectedStringIndex = if (it.isAutoMode || preset.isChromatic) null else 0,
                tunedStringIndices = emptySet(),
                hasSignal = false,
                detectedFrequencyHz = null,
                targetFrequencyHz = null,
                centsOffset = 0f,
                isInTuneLocked = false,
                centsHistory = emptyList(),
                statusGuidance = if (preset.isChromatic) {
                    "Play any note to detect pitch"
                } else {
                    "Start tuning by playing any string"
                }
            )
        }

        if (current.isDemoModeEnabled) {
            audioEngine.triggerSimulationPluck()
        }
    }

    fun saveAndApplyCustomTuning(name: String, strings: List<StringNote>) {
        val cleanName = name.trim().ifEmpty { "Custom ${strings.size}-String" }
        val preset = TuningPreset(
            id = "custom_${System.currentTimeMillis()}",
            instrument = InstrumentType.CUSTOM,
            instrumentLabel = "Custom ${strings.size}-string",
            name = cleanName,
            strings = strings,
            isCustom = true
        )
        val updatedCustom = listOf(preset) + _uiState.value.customPresets
        persistCustomPresets(updatedCustom)
        _uiState.update { it.copy(customPresets = updatedCustom) }
        selectPreset(preset)
    }

    fun deleteCustomTuning(presetId: String) {
        val current = _uiState.value
        val updatedCustom = current.customPresets.filterNot { it.id == presetId }
        val updatedRecents = current.recentPresets.filterNot { it.id == presetId }
            .ifEmpty { listOf(TuningCatalog.guitarStandard) }
        persistCustomPresets(updatedCustom)
        prefs.edit().putString(KEY_RECENT_IDS, updatedRecents.joinToString(",") { it.id }).apply()

        val nextActive = if (current.activePreset.id == presetId) {
            TuningCatalog.guitarStandard
        } else {
            current.activePreset
        }
        _uiState.update {
            it.copy(
                customPresets = updatedCustom,
                recentPresets = updatedRecents,
                activePreset = nextActive
            )
        }
    }

    fun setHeadstockStyle(style: HeadstockStyle) {
        prefs.edit().putString(KEY_HEADSTOCK_STYLE, style.name).apply()
        _uiState.update { it.copy(headstockStyle = style) }
    }

    fun setWoodFinish(finish: WoodFinish) {
        prefs.edit().putString(KEY_WOOD_FINISH, finish.name).apply()
        _uiState.update { it.copy(woodFinish = finish) }
    }

    fun setA4Calibration(hz: Float) {
        val clamped = hz.coerceIn(415f, 465f)
        prefs.edit().putFloat(KEY_A4_HZ, clamped).apply()
        _uiState.update { state ->
            val targetNote = state.selectedStringIndex?.let { state.activePreset.strings.getOrNull(it) }
            state.copy(
                a4CalibrationHz = clamped,
                targetFrequencyHz = targetNote?.frequencyHz(clamped) ?: state.targetFrequencyHz
            )
        }
    }

    fun setLeftHanded(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LEFT_HANDED, enabled).apply()
        _uiState.update { it.copy(isLeftHanded = enabled) }
    }

    fun setNoteNamingMode(mode: NoteNamingMode) {
        prefs.edit().putString(KEY_NOTE_NAMING, mode.name).apply()
        _uiState.update { it.copy(noteNamingMode = mode) }
    }

    fun setInTuneChimeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CHIME, enabled).apply()
        _uiState.update { it.copy(inTuneChimeEnabled = enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
        _uiState.update { it.copy(hapticsEnabled = enabled) }
    }

    fun setDemoModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DEMO_MODE, enabled).apply()
        inTuneSinceMs = 0L
        _uiState.update {
            it.copy(
                isDemoModeEnabled = enabled,
                hasSignal = false,
                isInTuneLocked = false,
                centsOffset = 0f,
                statusGuidance = if (enabled) "Simulator active — tuning automatically…" else "Start tuning by playing any string"
            )
        }
        syncAudioEngine()
    }

    private fun triggerLockHaptic() {
        vibrateSafe(durationMs = 26L, effectType = VibrationEffect.EFFECT_HEAVY_CLICK)
    }

    private fun triggerLightTapHaptic() {
        vibrateSafe(durationMs = 12L, effectType = VibrationEffect.EFFECT_TICK)
    }

    @Suppress("DEPRECATION")
    private fun vibrateSafe(durationMs: Long, effectType: Int) {
        try {
            val ctx = getApplication<Application>()
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(effectType))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vibrator.vibrate(durationMs)
            }
        } catch (_: Throwable) {
        }
    }

    private fun persistCustomPresets(presets: List<TuningPreset>) {
        // Simple, deterministic pipe-delimited serialization (zero extra dependencies)
        // Format per entry: id|name|midi1,midi2,...
        val encoded = presets.joinToString("\n") { p ->
            val safeName = p.name.replace("|", " ").replace("\n", " ")
            val midis = p.strings.joinToString(",") { it.midiNote.toString() }
            "${p.id}|$safeName|$midis"
        }
        prefs.edit().putString(KEY_CUSTOM_PRESETS, encoded).apply()
    }

    private fun loadCustomPresets(): List<TuningPreset> {
        val raw = prefs.getString(KEY_CUSTOM_PRESETS, null) ?: return emptyList()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size != 3) return@mapNotNull null
            val id = parts[0].trim()
            val name = parts[1].trim()
            val notes = parts[2].split(",").mapNotNull { it.trim().toIntOrNull() }
                .map { StringNote(it) }
            if (id.isEmpty() || notes.size !in 4..6) return@mapNotNull null
            TuningPreset(
                id = id,
                instrument = InstrumentType.CUSTOM,
                instrumentLabel = "Custom ${notes.size}-string",
                name = name,
                strings = notes,
                isCustom = true
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        pluckDecayJob?.cancel()
        audioEngine.stop()
        toneSynthesizer.releaseAll()
    }

    companion object {
        private const val PREFS_NAME = "aureatune_studio_prefs"
        private const val KEY_A4_HZ = "a4_hz"
        private const val KEY_HEADSTOCK_STYLE = "headstock_style"
        private const val KEY_WOOD_FINISH = "wood_finish"
        private const val KEY_NOTE_NAMING = "note_naming"
        private const val KEY_LEFT_HANDED = "left_handed"
        private const val KEY_CHIME = "in_tune_chime"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_DEMO_MODE = "demo_mode"
        private const val KEY_ACTIVE_PRESET_ID = "active_preset_id"
        private const val KEY_RECENT_IDS = "recent_preset_ids"
        private const val KEY_CUSTOM_PRESETS = "custom_presets"

        private const val IN_TUNE_TOLERANCE_CENTS = 3.0f
        private const val IN_TUNE_RELEASE_CENTS = 5.5f
        private const val IN_TUNE_HOLD_MS = 350L
    }
}
