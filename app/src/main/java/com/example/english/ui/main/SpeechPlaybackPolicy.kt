package com.codex.english.ui.main

internal data class SpeechPlaybackRequest(
  val text: String,
  val rate: Float,
  val languageTag: String,
) {
  fun normalized(): SpeechPlaybackRequest =
    copy(
      text = text.trim(),
      rate = SpeechPlaybackPolicy.safeRate(rate),
      languageTag = languageTag.trim(),
    )
}

/** Stable settings shared by every system TTS entry point in the app. */
internal object SpeechPlaybackPolicy {
  const val NORMAL_RATE = 1.0f
  const val SLOW_RATE = 0.78f
  const val OUTPUT_VOLUME = 0.82f
  const val REPEAT_DEBOUNCE_MILLIS = 300L

  private const val MIN_RATE = 0.75f
  private const val MAX_RATE = 1.05f

  fun safeRate(requested: Float): Float = requested.coerceIn(MIN_RATE, MAX_RATE)

  fun accepts(
    request: SpeechPlaybackRequest,
    previous: SpeechPlaybackRequest?,
    nowMillis: Long,
    previousAcceptedAtMillis: Long,
    isBusy: Boolean,
  ): Boolean {
    if (isBusy) return false
    if (previous != request) return true
    return nowMillis - previousAcceptedAtMillis >= REPEAT_DEBOUNCE_MILLIS
  }
}
