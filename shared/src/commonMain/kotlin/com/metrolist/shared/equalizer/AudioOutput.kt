/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.equalizer

/** A short human-readable description of the current audio output, for the sound shape page. */
data class AudioOutputSummary(
    val title: String,
    val subtitle: String,
)

expect fun currentAudioOutputSummary(): AudioOutputSummary?
