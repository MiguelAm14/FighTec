package com.example.fightec.services

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.annotation.RawRes
import com.example.fightec.R
import com.example.fightec.entities.Sfx

/**
 * Plays the short sound effects of and-008. One for the whole app (AppContainer), so the
 * effects load once and not on every fight. A sound that has not loaded yet is skipped.
 */
class SoundPlayer(context: Context) {

    private val pool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val ids: Map<Sfx, Int> = Sfx.entries.associateWith {
        pool.load(context.applicationContext, rawOf(it), 1)
    }

    fun play(sfx: Sfx) {
        ids[sfx]?.let { pool.play(it, 1f, 1f, 1, 0, 1f) }
    }

    companion object {
        /** The file of each effect, sfx_<name>.ogg, made by tools/sound (SOUND-09). */
        @RawRes
        fun rawOf(sfx: Sfx): Int = when (sfx) {
            Sfx.FIGHT_START -> R.raw.sfx_fight_start
            Sfx.PUNCH_SWING -> R.raw.sfx_punch_swing
            Sfx.KICK_SWING -> R.raw.sfx_kick_swing
            Sfx.SPECIAL_CAST -> R.raw.sfx_special_cast
            Sfx.HIT_LIGHT -> R.raw.sfx_hit_light
            Sfx.HIT_HEAVY -> R.raw.sfx_hit_heavy
            Sfx.SPECIAL_HIT -> R.raw.sfx_special_hit
            Sfx.BLOCK -> R.raw.sfx_block
            Sfx.JUMP -> R.raw.sfx_jump
            Sfx.LAND -> R.raw.sfx_land
            Sfx.ENERGY_FULL -> R.raw.sfx_energy_full
            Sfx.KO -> R.raw.sfx_ko
            Sfx.VICTORY -> R.raw.sfx_victory
            Sfx.DEFEAT -> R.raw.sfx_defeat
            Sfx.UI_MOVE -> R.raw.sfx_ui_move
            Sfx.UI_CONFIRM -> R.raw.sfx_ui_confirm
            Sfx.UI_BACK -> R.raw.sfx_ui_back
        }
    }
}
