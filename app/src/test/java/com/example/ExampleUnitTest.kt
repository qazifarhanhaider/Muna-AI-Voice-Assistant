package com.example

import com.example.audio.AudioUtils
import com.example.tools.MathEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun mathEvaluator_handlesArithmeticAndFunctions() {
    val result1 = MathEvaluator.evaluate("(250 * 1.13) + sqrt(144)")
    assertTrue(result1.isSuccess)
    assertEquals(294.5, result1.getOrThrow(), 1e-6)

    val result2 = MathEvaluator.evaluate("2^3 + 10 % 3")
    assertTrue(result2.isSuccess)
    assertEquals(9.0, result2.getOrThrow(), 1e-6)

    val divZero = MathEvaluator.evaluate("10 / 0")
    assertTrue(divZero.isFailure)
  }

  @Test
  fun audioUtils_computesRmsAndBandsSafely() {
    val silent = ByteArray(320)
    assertEquals(0f, AudioUtils.computePcm16Rms(silent), 1e-6f)
    val silentBands = AudioUtils.computeSpectrumBands(silent)
    assertEquals(AudioUtils.BAND_COUNT, silentBands.size)
    assertTrue(silentBands.all { it == 0f })

    val loud = ByteArray(64)
    for (i in loud.indices step 2) {
      loud[i] = 0x00
      loud[i + 1] = 0x40 // +16384 little-endian PCM16
    }
    assertTrue(AudioUtils.computePcm16Rms(loud) > 0.5f)
    assertTrue(AudioUtils.computeSpectrumBands(loud).all { it > 0.5f })
  }
}
