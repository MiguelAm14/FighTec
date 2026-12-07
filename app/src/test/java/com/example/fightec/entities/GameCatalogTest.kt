package com.example.fightec.entities

import com.example.fightec.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** and-006: the arena catalog and the "Al azar" choice. */
class GameCatalogTest {

    @Test
    fun arenas_haveSevenUniqueIdsFromOne() {  // CA-1, ARENA-01
        assertEquals((1..7).toList(), GameCatalog.arenas.map { it.id })
        assertEquals(R.string.arena_name_entrada, GameCatalog.arena(1).name)
    }

    @Test
    fun arenas_haveDistinctNames() {  // CA-1, ARENA-01; and-005 CA-7, I18N-08
        // Each name is its own string resource, so it is translated like any other text
        val names = GameCatalog.arenas.map { it.name }
        assertTrue(names.all { it != 0 })
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun randomArena_returnsCatalogArenas() {  // CA-4, ARENA-04 and ARENA-05
        val random = Random(42)
        val picked = List(500) { GameCatalog.randomArena(random) }
        assertTrue(picked.all { it in GameCatalog.arenas })
        // With 500 draws, every arena comes up: none is left out of "Al azar"
        assertEquals(GameCatalog.arenas.toSet(), picked.toSet())
    }
}
