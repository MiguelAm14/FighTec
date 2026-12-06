package com.example.fightec

import androidx.lifecycle.SavedStateHandle
import com.example.fightec.entities.FightResult
import com.example.fightec.entities.Winner
import com.example.fightec.repositories.FightSubmitter
import com.example.fightec.viewmodels.FightViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * and-002 §7: the counters and the single send of `FightViewModel`.
 *
 * The fight is stepped by calling `tick()` directly, so no coroutine or real clock is involved.
 * The CPU uses a fake [Random] that always answers 0.99: it never jumps, dodges or blocks, and it
 * always throws a punch. It walks up to the player and hits at a steady pace.
 */
class FightViewModelTest {

    /** Always 0.99, so every chance of the CPU (all below 0.3) fails. */
    private object NoLuck : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextFloat(): Float = 0.99f
    }

    private class Clock(var millis: Long = 0) : () -> Long {
        override fun invoke() = millis
    }

    private class Harness(val clock: Clock = Clock()) {
        val sent = mutableListOf<FightResult>()
        val vm = FightViewModel(
            savedStateHandle = SavedStateHandle(mapOf("playerId" to 3, "enemyId" to 1, "arenaId" to 2)),
            submitter = FightSubmitter { sent += it },
            random = NoLuck,
            clockMillis = clock
        )

        fun ticks(count: Int) = repeat(count) { vm.tick() }

        /** Steps the fight until there is a winner, or fails if it takes too long. */
        fun untilWinner(maxTicks: Int = MAX_TICKS) {
            var left = maxTicks
            while (vm.winner.value == null && left-- > 0) vm.tick()
            assertNotNull("The fight did not end in $maxTicks ticks", vm.winner.value)
        }
    }

    @Test
    fun punch_counts_only_when_attack_starts() {  // CA-1, COUNT-01
        val h = Harness()

        h.vm.punch()
        assertEquals(1, h.vm.stats.value.punches)

        // The first punch is still in progress: neither another punch nor a kick starts
        h.vm.punch()
        h.vm.kick()
        assertEquals(1, h.vm.stats.value.punches)
        assertEquals(0, h.vm.stats.value.kicks)

        // Once it ends (18 frames), the next one counts
        h.ticks(20)
        h.vm.punch()
        assertEquals(2, h.vm.stats.value.punches)
    }

    @Test
    fun special_does_not_count_without_full_energy() {  // CA-2, COUNT-01
        val h = Harness()

        h.vm.special()

        assertEquals(0, h.vm.stats.value.specials)
        assertEquals(0, h.vm.player.value.energy)
    }

    @Test
    fun special_counts_once_the_energy_is_full() {  // COUNT-01
        val h = Harness()

        // Walk up to the CPU, hitting it, until the energy is full
        h.vm.setMoveDirection(1)
        var left = MAX_TICKS
        while (h.vm.player.value.energy < FightViewModel.MAX_ENERGY && h.vm.winner.value == null && left-- > 0) {
            h.vm.punch()
            h.vm.tick()
        }
        assertEquals(FightViewModel.MAX_ENERGY, h.vm.player.value.energy)
        assertNull("The special must be possible before the fight ends", h.vm.winner.value)

        // Wait for the last attack to end, then use the special
        h.vm.setMoveDirection(0)
        while (h.vm.player.value.isAttacking || h.vm.player.value.isHurt) h.vm.tick()
        h.vm.special()

        assertEquals(1, h.vm.stats.value.specials)
        assertEquals(0, h.vm.player.value.energy)
    }

    @Test
    fun blocked_hit_counts_as_block() {  // CA-3, COUNT-02
        val h = Harness()
        h.vm.setBlocking(true)

        var left = MAX_TICKS
        while (h.vm.stats.value.blocks == 0 && left-- > 0) h.vm.tick()

        assertEquals(1, h.vm.stats.value.blocks)
        // A blocked hit still hurts, a little
        assertTrue(h.vm.player.value.hp < 100)
    }

    @Test
    fun hit_without_blocking_does_not_count_as_block() {  // COUNT-02
        val h = Harness()

        h.untilWinner()

        assertEquals(Winner.ENEMY, h.vm.winner.value)
        assertEquals(0, h.vm.stats.value.blocks)
    }

    @Test
    fun result_is_submitted_once() {  // CA-4, COUNT-06
        val h = Harness()
        h.vm.punch()

        h.untilWinner()
        // The loop keeps running for the victory pose
        h.ticks(500)

        assertEquals(1, h.sent.size)
        val result = h.sent.single()
        assertEquals(false, result.playerWon)
        assertEquals(0, result.hpLeft)
        assertEquals(h.vm.stats.value, result.stats)
        assertEquals(1, result.stats.punches)
    }

    @Test
    fun duration_and_ids_come_from_clock_and_navigation() {  // CA-5, COUNT-03 to COUNT-05
        val h = Harness()

        h.vm.tick()                  // the clock starts at the first tick
        h.clock.millis = 74_000
        h.untilWinner()

        val result = h.sent.single()
        assertEquals(74, result.durationSec)
        assertEquals(3, result.playerCharId)
        assertEquals(1, result.enemyCharId)
        assertEquals(2, result.arenaId)
        assertTrue(result.hpLeft in 0..100)
    }

    @Test
    fun duration_is_rounded_and_never_above_the_limit() {  // COUNT-03
        val rounded = Harness()
        rounded.vm.tick()
        rounded.clock.millis = 74_600
        rounded.untilWinner()
        assertEquals(75, rounded.sent.single().durationSec)

        val forgotten = Harness()
        forgotten.vm.tick()
        forgotten.clock.millis = 10 * 3600 * 1000L
        forgotten.untilWinner()
        assertEquals(FightViewModel.MAX_DURATION_SEC, forgotten.sent.single().durationSec)
    }

    @Test
    fun rematch_resets_the_counters_and_allows_a_new_submission() {  // COUNT-06
        val h = Harness()
        h.vm.punch()
        h.untilWinner()
        assertEquals(1, h.sent.size)

        h.vm.resetFight()
        assertEquals(0, h.vm.stats.value.punches)
        assertNull(h.vm.winner.value)

        h.untilWinner()
        assertEquals(2, h.sent.size)
        assertEquals(0, h.sent.last().stats.punches)
    }

    private companion object {
        /** More than enough for the CPU to win without opposition (about 1,000 frames). */
        const val MAX_TICKS = 10_000
    }
}
