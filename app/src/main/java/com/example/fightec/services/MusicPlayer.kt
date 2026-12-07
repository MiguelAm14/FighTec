package com.example.fightec.services

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.annotation.RawRes

/**
 * Plays one music loop at a time for the whole app (and-008, SOUND-04 to SOUND-06). The screens
 * say which track to play; the activity pauses it in the background (SOUND-08). An error in the
 * player only leaves the game without music. The volume comes from the settings (and-009).
 */
class MusicPlayer(context: Context) {

    private val context = context.applicationContext
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private var player: MediaPlayer? = null
    @RawRes private var current: Int? = null
    private var inBackground = false
    private var volume = 1f

    /** Plays [track] in a loop. If it is already playing it goes on, so the menu theme does not restart. */
    fun play(@RawRes track: Int) {
        if (track == current) return
        stop()
        current = track
        if (!inBackground) start()
    }

    fun stop() {
        player?.release()
        player = null
        current = null
    }

    /**
     * The music volume, 0 to 1, already on the curve of the settings (TUNE-11). Muting is 0: the
     * track goes on, silent, so it is where it should be when the music comes back (TUNE-08).
     */
    fun setVolume(gain: Float) {
        volume = gain.coerceIn(0f, 1f)
        runCatching { player?.setVolume(volume, volume) }
    }

    /** The app went to the background. */
    fun pause() {
        inBackground = true
        runCatching { player?.takeIf { it.isPlaying }?.pause() }
    }

    /** The app came back: the track goes on where it was. */
    fun resume() {
        inBackground = false
        if (current == null) return
        val p = player
        if (p == null) start() else runCatching { p.start() }
    }

    private fun start() {
        val track = current ?: return
        player = runCatching {
            MediaPlayer.create(context, track, attributes, AudioManager.AUDIO_SESSION_ID_GENERATE)?.apply {
                isLooping = true
                setVolume(volume, volume)
                setOnErrorListener { mp, _, _ ->
                    mp.release()
                    if (player === mp) player = null
                    true
                }
                start()
            }
        }.getOrNull()
    }
}
