package com.example.fightec.entities

import androidx.annotation.DrawableRes
import com.example.fightec.R
import kotlin.random.Random

data class CharacterInfo(
    val id: Int,
    val name: String,
    @DrawableRes val attack: Int,
    @DrawableRes val hurt: Int,
    @DrawableRes val victory: Int,
    val facesRight: Boolean = true      // hacia dónde mira la imagen original
)

data class ArenaInfo(
    val id: Int,
    val name: String,
    @DrawableRes val image: Int
)

object GameCatalog {

    val characters = listOf(
        CharacterInfo(1, "Ing. Lamia Hamda", R.drawable.lamia_ataque, R.drawable.lamia_dano, R.drawable.lamia_win),
        CharacterInfo(2, "Ing. Ulloa", R.drawable.ulloa_ataque, R.drawable.ulloa_dano, R.drawable.ulloa_win, facesRight = false),
        CharacterInfo(3, "Captain QT", R.drawable.oswi_qt_ataque, R.drawable.oswi_qt_dano, R.drawable.oswi_qt_win),
        CharacterInfo(4, "Oswaldo", R.drawable.oswi_ataque, R.drawable.oswi_dano, R.drawable.oswi_win, facesRight = false),
        CharacterInfo(5, "Ing. Chespi", R.drawable.chespi_ataque, R.drawable.chespi_dano, R.drawable.chespi_win)


    )

    // 16-bit arenas, 320x144 px in drawable-nodpi (and-006). ID 1 stays the entrance, so fights
    // already saved with arenaId = 1 keep pointing to it (ARENA-01).
    val arenas = listOf(
        ArenaInfo(1, "Puerta del Tec", R.drawable.arena_entrada),
        ArenaInfo(2, "Pasillo del 19", R.drawable.arena_pasillo),
        ArenaInfo(3, "Cristal al Atardecer", R.drawable.arena_cristal),
        ArenaInfo(4, "Turno Nocturno", R.drawable.arena_noche),
        ArenaInfo(5, "La Tolvanera", R.drawable.arena_atletismo),
        ArenaInfo(6, "Diamante al Ocaso", R.drawable.arena_beisbol),
        ArenaInfo(7, "Lab 404", R.drawable.arena_computo),
    )

    fun character(id: Int) = characters.first { it.id == id }
    /** For IDs that come from the server, which may know characters this version does not. */
    fun characterOrNull(id: Int) = characters.firstOrNull { it.id == id }
    fun arena(id: Int) = arenas.first { it.id == id }
    /** The arena for the "random" choice of the select screen (ARENA-04). */
    fun randomArena(random: Random = Random.Default) = arenas.random(random)
}