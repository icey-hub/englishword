package com.codex.english.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechPlaybackPolicyTest {
  @Test
  fun rateIsClampedAwayFromDistortionProneExtremes() {
    assertEquals(0.75f, SpeechPlaybackPolicy.safeRate(0.1f))
    assertEquals(0.78f, SpeechPlaybackPolicy.safeRate(0.78f))
    assertEquals(1.05f, SpeechPlaybackPolicy.safeRate(3.0f))
  }

  @Test
  fun activePlaybackRejectsAnotherRequest() {
    val request = SpeechPlaybackRequest("practice", 1.0f, "en-US").normalized()

    assertFalse(
      SpeechPlaybackPolicy.accepts(
        request = request,
        previous = null,
        nowMillis = 1_000L,
        previousAcceptedAtMillis = 0L,
        isBusy = true,
      ),
    )
  }

  @Test
  fun duplicateTapIsDebouncedButWorksAgainAfterTheWindow() {
    val request = SpeechPlaybackRequest(" practice ", 1.0f, "en-US").normalized()

    assertFalse(
      SpeechPlaybackPolicy.accepts(
        request = request,
        previous = request,
        nowMillis = 1_299L,
        previousAcceptedAtMillis = 1_000L,
        isBusy = false,
      ),
    )
    assertTrue(
      SpeechPlaybackPolicy.accepts(
        request = request,
        previous = request,
        nowMillis = 1_300L,
        previousAcceptedAtMillis = 1_000L,
        isBusy = false,
      ),
    )
  }

  @Test
  fun aDifferentRequestCanStartWhenPlaybackIsIdle() {
    val previous = SpeechPlaybackRequest("practice", 1.0f, "en-US").normalized()
    val next = SpeechPlaybackRequest("derive", 0.78f, "en-US").normalized()

    assertTrue(
      SpeechPlaybackPolicy.accepts(
        request = next,
        previous = previous,
        nowMillis = 1_001L,
        previousAcceptedAtMillis = 1_000L,
        isBusy = false,
      ),
    )
  }
}
