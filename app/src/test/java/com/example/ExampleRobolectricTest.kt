package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.YinPitchDetector
import com.example.model.PitchMath
import com.example.model.TuningCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches AureaTune`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("AureaTune", appName)
    }

    @Test
    fun `yin pitch detector accurately measures low E2, bass E1, and A4`() {
        val sampleRate = 44100
        val bufferSize = 4096
        val testFreqs = listOf(41.203, 82.407, 110.0, 246.942, 440.0)

        for (targetHz in testFreqs) {
            val detector = YinPitchDetector(sampleRate = sampleRate, bufferSize = bufferSize)
            val pcm = ShortArray(bufferSize) { i ->
                val sample = sin(2.0 * PI * targetHz * i / sampleRate) * 0.65
                (sample * Short.MAX_VALUE).roundToInt().toShort()
            }
            val result = detector.detect(pcm)
            assertNotNull("Expected pitch detection for $targetHz Hz", result)
            val centsError = abs(PitchMath.centsBetween(result!!.frequencyHz, targetHz))
            assertTrue(
                "Expected < 3 cents error for $targetHz Hz, got $centsError cents (detected ${result.frequencyHz} Hz)",
                centsError < 3.0
            )
        }
    }

    @Test
    fun `a4 calibration recalculates target string frequencies accurately`() {
        val e2At440 = TuningCatalog.guitarStandard.strings.first().frequencyHz(440f)
        val e2At432 = TuningCatalog.guitarStandard.strings.first().frequencyHz(432f)
        assertEquals(82.407, e2At440, 0.01)
        assertEquals(80.908, e2At432, 0.01)
    }
}
