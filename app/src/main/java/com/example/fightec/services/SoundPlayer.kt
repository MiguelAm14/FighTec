package com.example.fightec.services

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.example.fightec.R

/** Plays the short fight sound effects (and-008). */
class SoundPlayer(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val hitId = pool.load(context.applicationContext, R.raw.hit1, 1)

    fun playHit() { pool.play(hitId, 1f, 1f, 1, 0, 1f) }

    fun release() = pool.release()
}