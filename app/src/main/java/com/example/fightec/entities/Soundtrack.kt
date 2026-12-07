package com.example.fightec.entities

import androidx.annotation.RawRes
import com.example.fightec.R

/** The music loops of and-008: one per arena (SOUND-04) and one for the menu screens (SOUND-05). */
object Soundtrack {

    @RawRes
    val menu = R.raw.music_menu

    // Kept apart from GameCatalog.arenas, by arenaId: the IDs never change (ARENA-01)
    private val byArena = mapOf(
        1 to R.raw.music_entrada,
        2 to R.raw.music_pasillo,
        3 to R.raw.music_cristal,
        4 to R.raw.music_noche,
        5 to R.raw.music_atletismo,
        6 to R.raw.music_beisbol,
        7 to R.raw.music_computo,
    )

    /** The loop of an arena, or the menu theme for an arena this version does not know. */
    @RawRes
    fun forArena(arenaId: Int): Int = byArena[arenaId] ?: menu
}
