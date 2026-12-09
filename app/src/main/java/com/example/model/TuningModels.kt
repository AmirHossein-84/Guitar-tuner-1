package com.example.model

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

enum class NoteNamingMode(val label: String, val example: String) {
    STANDARD("Standard", "C D E F G A B"),
    SOLFEGE("Solfège", "Do Re Mi Fa Sol La Si")
}

enum class HeadstockStyle(val label: String) {
    THREE_PLUS_THREE("3+3"),
    SIX_IN_LINE("6-in-line")
}

enum class WoodFinish(val label: String) {
    HONEY_MAPLE("Honey Maple"),
    VINTAGE_MAHOGANY("Vintage Mahogany"),
    OBSIDIAN_EBONY("Obsidian Ebony")
}

enum class InstrumentType(
    val displayName: String,
    val badgeLetter: String,
    val defaultStringCount: Int
) {
    GUITAR("Guitar", "G", 6),
    BASS("Bass", "B", 4),
    UKULELE("Ukulele", "U", 4),
    VIOLIN("Violin", "V", 4),
    MANDOLIN("Mandolin", "M", 4),
    BANJO("Banjo", "B", 5),
    CHROMATIC("Chromatic Tuner", "C", 0),
    CUSTOM("Custom Tuning", "C", 6)
}

data class StringNote(
    val midiNote: Int,
    val preferFlat: Boolean = false
) {
    val pitchClass: Int get() = ((midiNote % 12) + 12) % 12
    val octave: Int get() = (midiNote / 12) - 1

    fun letterName(mode: NoteNamingMode): String {
        return when (mode) {
            NoteNamingMode.STANDARD -> if (preferFlat) FLAT_NAMES[pitchClass] else SHARP_NAMES[pitchClass]
            NoteNamingMode.SOLFEGE -> if (preferFlat) SOLFEGE_FLAT_NAMES[pitchClass] else SOLFEGE_SHARP_NAMES[pitchClass]
        }
    }

    fun badgeLabel(mode: NoteNamingMode): String = "${letterName(mode)}$octave"

    fun frequencyHz(a4Hz: Float = 440f): Double {
        return a4Hz.toDouble() * 2.0.pow((midiNote - 69) / 12.0)
    }

    companion object {
        private val SHARP_NAMES = arrayOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
        private val FLAT_NAMES = arrayOf("C", "D♭", "D", "E♭", "E", "F", "G♭", "G", "A♭", "A", "B♭", "B")
        private val SOLFEGE_SHARP_NAMES = arrayOf("Do", "Do♯", "Re", "Re♯", "Mi", "Fa", "Fa♯", "Sol", "Sol♯", "La", "La♯", "Si")
        private val SOLFEGE_FLAT_NAMES = arrayOf("Do", "Re♭", "Re", "Mi♭", "Mi", "Fa", "Sol♭", "Sol", "La♭", "La", "Si♭", "Si")

        fun fromPitchAndOctave(pitchClass: Int, octave: Int, preferFlat: Boolean = false): StringNote {
            val clampedMidi = ((octave + 1) * 12 + pitchClass).coerceIn(24, 95)
            return StringNote(clampedMidi, preferFlat)
        }
    }
}

data class TuningPreset(
    val id: String,
    val instrument: InstrumentType,
    val instrumentLabel: String,
    val name: String,
    val strings: List<StringNote>,
    val isChromatic: Boolean = false,
    val isCustom: Boolean = false
)

data class ChromaticMatch(
    val note: StringNote,
    val targetHz: Double,
    val centsOffset: Double
)

object PitchMath {
    const val MIN_MIDI = 24 // C1 (~32.7 Hz)
    const val MAX_MIDI = 95 // B6 (~1975.5 Hz)

    fun centsBetween(detectedHz: Double, targetHz: Double): Double {
        if (detectedHz <= 0.0 || targetHz <= 0.0) return 0.0
        return 1200.0 * log2(detectedHz / targetHz)
    }

    fun nearestChromaticNote(freqHz: Double, a4Hz: Float): ChromaticMatch {
        val midiFloat = 69.0 + 12.0 * log2(freqHz / a4Hz.toDouble())
        val nearestMidi = midiFloat.roundToInt().coerceIn(MIN_MIDI, MAX_MIDI)
        val note = StringNote(nearestMidi)
        val targetHz = note.frequencyHz(a4Hz)
        val cents = centsBetween(freqHz, targetHz)
        return ChromaticMatch(note = note, targetHz = targetHz, centsOffset = cents)
    }

    fun findNearestStringIndex(
        freqHz: Double,
        strings: List<StringNote>,
        a4Hz: Float,
        currentIndex: Int? = null
    ): Int {
        if (strings.isEmpty()) return 0
        var bestIndex = 0
        var bestAbsCents = Double.MAX_VALUE
        strings.forEachIndexed { index, stringNote ->
            val targetHz = stringNote.frequencyHz(a4Hz)
            val absCents = abs(centsBetween(freqHz, targetHz))
            // Slight hysteresis toward currently locked string to prevent rapid jumping near midpoints
            val adjusted = if (currentIndex == index) absCents - 18.0 else absCents
            if (adjusted < bestAbsCents) {
                bestAbsCents = adjusted
                bestIndex = index
            }
        }
        return bestIndex
    }
}

object TuningCatalog {
    // MIDI reference: E1=28, A1=33, D2=38, E2=40, G2=43, A2=45, D3=50, G3=55, B3=59, C4=60, D4=62, E4=64, G4=67, A4=69, E5=76

    val guitarStandard = TuningPreset(
        id = "guitar_standard",
        instrument = InstrumentType.GUITAR,
        instrumentLabel = "Guitar 6-string",
        name = "Standard",
        strings = listOf(
            StringNote(40), // E2
            StringNote(45), // A2
            StringNote(50), // D3
            StringNote(55), // G3
            StringNote(59), // B3
            StringNote(64)  // E4
        )
    )

    val guitarDropD = TuningPreset(
        id = "guitar_drop_d",
        instrument = InstrumentType.GUITAR,
        instrumentLabel = "Guitar 6-string",
        name = "Drop D",
        strings = listOf(
            StringNote(38), // D2
            StringNote(45), // A2
            StringNote(50), // D3
            StringNote(55), // G3
            StringNote(59), // B3
            StringNote(64)  // E4
        )
    )

    val guitarHalfStepDown = TuningPreset(
        id = "guitar_eb",
        instrument = InstrumentType.GUITAR,
        instrumentLabel = "Guitar 6-string",
        name = "Half-Step Down (E♭)",
        strings = listOf(
            StringNote(39, preferFlat = true), // Eb2
            StringNote(44, preferFlat = true), // Ab2
            StringNote(49, preferFlat = true), // Db3
            StringNote(54, preferFlat = true), // Gb3
            StringNote(58, preferFlat = true), // Bb3
            StringNote(63, preferFlat = true)  // Eb4
        )
    )

    val guitarDStandard = TuningPreset(
        id = "guitar_d_standard",
        instrument = InstrumentType.GUITAR,
        instrumentLabel = "Guitar 6-string",
        name = "D Standard",
        strings = listOf(
            StringNote(38), // D2
            StringNote(43), // G2
            StringNote(48), // C3
            StringNote(53), // F3
            StringNote(57), // A3
            StringNote(62)  // D4
        )
    )

    val guitarOpenG = TuningPreset(
        id = "guitar_open_g",
        instrument = InstrumentType.GUITAR,
        instrumentLabel = "Guitar 6-string",
        name = "Open G",
        strings = listOf(
            StringNote(38), // D2
            StringNote(43), // G2
            StringNote(50), // D3
            StringNote(55), // G3
            StringNote(59), // B3
            StringNote(62)  // D4
        )
    )

    val guitarOpenD = TuningPreset(
        id = "guitar_open_d",
        instrument = InstrumentType.GUITAR,
        instrumentLabel = "Guitar 6-string",
        name = "Open D",
        strings = listOf(
            StringNote(38), // D2
            StringNote(45), // A2
            StringNote(50), // D3
            StringNote(54), // F#3
            StringNote(57), // A3
            StringNote(62)  // D4
        )
    )

    val guitarDadgad = TuningPreset(
        id = "guitar_dadgad",
        instrument = InstrumentType.GUITAR,
        instrumentLabel = "Guitar 6-string",
        name = "DADGAD",
        strings = listOf(
            StringNote(38), // D2
            StringNote(45), // A2
            StringNote(50), // D3
            StringNote(55), // G3
            StringNote(57), // A3
            StringNote(62)  // D4
        )
    )

    val bassStandard = TuningPreset(
        id = "bass_standard",
        instrument = InstrumentType.BASS,
        instrumentLabel = "Bass 4-string",
        name = "Standard",
        strings = listOf(
            StringNote(28), // E1
            StringNote(33), // A1
            StringNote(38), // D2
            StringNote(43)  // G2
        )
    )

    val bassDropD = TuningPreset(
        id = "bass_drop_d",
        instrument = InstrumentType.BASS,
        instrumentLabel = "Bass 4-string",
        name = "Drop D",
        strings = listOf(
            StringNote(26), // D1
            StringNote(33), // A1
            StringNote(38), // D2
            StringNote(43)  // G2
        )
    )

    val ukuleleStandard = TuningPreset(
        id = "ukulele_standard",
        instrument = InstrumentType.UKULELE,
        instrumentLabel = "Ukulele",
        name = "Standard",
        strings = listOf(
            StringNote(67), // G4
            StringNote(60), // C4
            StringNote(64), // E4
            StringNote(69)  // A4
        )
    )

    val ukuleleLowG = TuningPreset(
        id = "ukulele_low_g",
        instrument = InstrumentType.UKULELE,
        instrumentLabel = "Ukulele",
        name = "Low G",
        strings = listOf(
            StringNote(55), // G3
            StringNote(60), // C4
            StringNote(64), // E4
            StringNote(69)  // A4
        )
    )

    val violinStandard = TuningPreset(
        id = "violin_standard",
        instrument = InstrumentType.VIOLIN,
        instrumentLabel = "Violin",
        name = "Standard",
        strings = listOf(
            StringNote(55), // G3
            StringNote(62), // D4
            StringNote(69), // A4
            StringNote(76)  // E5
        )
    )

    val mandolinStandard = TuningPreset(
        id = "mandolin_standard",
        instrument = InstrumentType.MANDOLIN,
        instrumentLabel = "Mandolin",
        name = "Standard",
        strings = listOf(
            StringNote(55), // G3
            StringNote(62), // D4
            StringNote(69), // A4
            StringNote(76)  // E5
        )
    )

    val banjoOpenG = TuningPreset(
        id = "banjo_open_g",
        instrument = InstrumentType.BANJO,
        instrumentLabel = "Banjo 5-string",
        name = "Open G",
        strings = listOf(
            StringNote(67), // G4 (5th drone)
            StringNote(50), // D3
            StringNote(55), // G3
            StringNote(59), // B3
            StringNote(62)  // D4
        )
    )

    val chromaticPreset = TuningPreset(
        id = "chromatic_full",
        instrument = InstrumentType.CHROMATIC,
        instrumentLabel = "Chromatic",
        name = "Full Range (C1–B6)",
        strings = emptyList(),
        isChromatic = true
    )

    val allBuiltInPresets: List<TuningPreset> = listOf(
        guitarStandard,
        guitarDropD,
        guitarHalfStepDown,
        guitarDStandard,
        guitarOpenG,
        guitarOpenD,
        guitarDadgad,
        bassStandard,
        bassDropD,
        ukuleleStandard,
        ukuleleLowG,
        violinStandard,
        mandolinStandard,
        banjoOpenG,
        chromaticPreset
    )

    val defaultRecentIds: List<String> = listOf(
        guitarStandard.id,
        bassStandard.id,
        ukuleleStandard.id
    )

    fun presetsForInstrument(type: InstrumentType): List<TuningPreset> {
        return allBuiltInPresets.filter { it.instrument == type }
    }

    fun findById(id: String, customTunings: List<TuningPreset> = emptyList()): TuningPreset? {
        return customTunings.firstOrNull { it.id == id }
            ?: allBuiltInPresets.firstOrNull { it.id == id }
    }
}
