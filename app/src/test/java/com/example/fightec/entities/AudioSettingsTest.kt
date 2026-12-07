package com.example.fightec.entities

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** and-009 §7: the volume scale, the curve and the mute of [AudioSettings]. */
class AudioSettingsTest {

    @Test
    fun defaults_sound_like_before() {  // TUNE-10
        val settings = AudioSettings()
        assertEquals(1f, settings.musicGain)
        assertEquals(1f, settings.sfxGain)
        assertFalse(settings.musicMuted)
    }

    @Test
    fun gain_follows_the_square_curve() {  // CA-4, TUNE-11
        assertEquals(0f, AudioSettings.gain(0))
        assertEquals(0.25f, AudioSettings.gain(50), 1e-6f)
        assertEquals(1f, AudioSettings.gain(100))
        assertEquals(0f, AudioSettings.gain(-30))
        assertEquals(1f, AudioSettings.gain(250))
    }

    @Test
    fun steps_stay_between_0_and_100() {  // CA-4, TUNE-07
        val top = AudioSettings()
        assertEquals(100, top.musicUp().musicVolume)
        assertEquals(100, top.sfxUp().sfxVolume)
        assertEquals(90, top.musicDown().musicVolume)
        assertEquals(90, top.sfxDown().sfxVolume)

        var bottom = AudioSettings()
        repeat(15) { bottom = bottom.musicDown().sfxDown() }
        assertEquals(0, bottom.musicVolume)
        assertEquals(0, bottom.sfxVolume)
        assertEquals(0f, bottom.musicGain)
        assertEquals(0f, bottom.sfxGain)
    }

    @Test
    fun mute_keeps_the_volume() {  // CA-5, TUNE-08
        val muted = AudioSettings(musicVolume = 70).toggleMute()
        assertTrue(muted.musicMuted)
        assertEquals(0f, muted.musicGain)
        assertEquals(70, muted.musicVolume)
        assertEquals(1f, muted.sfxGain)          // the effects are not muted

        val back = muted.toggleMute()
        assertFalse(back.musicMuted)
        assertEquals(AudioSettings.gain(70), back.musicGain)
    }

    @Test
    fun raising_the_music_unmutes_it() {  // CA-5, TUNE-08
        val raised = AudioSettings(musicVolume = 70, musicMuted = true).musicUp()
        assertFalse(raised.musicMuted)
        assertEquals(80, raised.musicVolume)

        // Lowering it does not
        assertTrue(AudioSettings(musicVolume = 70, musicMuted = true).musicDown().musicMuted)
    }

    @Test
    fun stored_values_are_brought_back_onto_the_scale() {  // TUNE-10
        val odd = AudioSettings(musicVolume = 73, sfxVolume = 140).normalized()
        assertEquals(70, odd.musicVolume)
        assertEquals(100, odd.sfxVolume)
        assertEquals(0, AudioSettings(musicVolume = -5).normalized().musicVolume)
    }
}
