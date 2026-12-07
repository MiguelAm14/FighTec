package com.example.fightec

import com.example.fightec.entities.GameCatalog
import com.example.fightec.entities.Sfx
import com.example.fightec.entities.Soundtrack
import com.example.fightec.services.SoundPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** and-008 CA-5: every effect and every arena has its own audio file (SOUND-04 and SOUND-09). */
class SoundAssetsTest {

    // Gradle runs unit tests from the module folder (app/)
    private val raw = File("src/main/res/raw")

    @Test
    fun every_effect_has_its_file() {
        Sfx.entries.forEach {
            val file = File(raw, "sfx_${it.name.lowercase()}.ogg")
            assertTrue("Missing ${file.name}", file.isFile && file.length() > 0)
        }
    }

    @Test
    fun every_effect_has_its_own_resource() {
        val ids = Sfx.entries.map(SoundPlayer::rawOf)
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun every_arena_has_its_own_track() {
        val tracks = GameCatalog.arenas.map { Soundtrack.forArena(it.id) }
        assertEquals(tracks.size, tracks.toSet().size)
        assertFalse("An arena falls back to the menu theme", Soundtrack.menu in tracks)
    }

    @Test
    fun every_track_has_its_file() {
        listOf("menu", "entrada", "pasillo", "cristal", "noche", "atletismo", "beisbol", "computo").forEach {
            val file = File(raw, "music_$it.ogg")
            assertTrue("Missing ${file.name}", file.isFile && file.length() > 0)
        }
    }
}
