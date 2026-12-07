package com.example.fightec.entities

/**
 * The player's sound settings (and-009, TUNE-07, TUNE-08 and TUNE-11). Volumes go from 0 to 100
 * in steps of 10. Muting keeps the music volume, so unmuting brings it back.
 */
data class AudioSettings(
    val musicVolume: Int = MAX_VOLUME,
    val sfxVolume: Int = MAX_VOLUME,
    val musicMuted: Boolean = false
) {
    /** What the music player gets: 0 while muted. */
    val musicGain: Float get() = if (musicMuted) 0f else gain(musicVolume)
    val sfxGain: Float get() = gain(sfxVolume)

    /** Raising the music also unmutes it (TUNE-08). */
    fun musicUp() = copy(musicVolume = step(musicVolume, 1), musicMuted = false)
    fun musicDown() = copy(musicVolume = step(musicVolume, -1))
    fun sfxUp() = copy(sfxVolume = step(sfxVolume, 1))
    fun sfxDown() = copy(sfxVolume = step(sfxVolume, -1))
    fun toggleMute() = copy(musicMuted = !musicMuted)

    /** Brings stored values back onto the scale, in case the file holds something else. */
    fun normalized() = copy(musicVolume = onScale(musicVolume), sfxVolume = onScale(sfxVolume))

    companion object {
        const val MAX_VOLUME = 100
        const val STEP = 10

        /** Volume to amplitude, (v / 100)², so 50 % sounds about half as loud (TUNE-11). */
        fun gain(volume: Int): Float {
            val v = volume.coerceIn(0, MAX_VOLUME) / MAX_VOLUME.toFloat()
            return v * v
        }

        private fun step(volume: Int, direction: Int) = onScale(volume + direction * STEP)

        private fun onScale(volume: Int) =
            ((volume.coerceIn(0, MAX_VOLUME) + STEP / 2) / STEP * STEP).coerceAtMost(MAX_VOLUME)
    }
}
