package com.example.fightec

import androidx.lifecycle.SavedStateHandle
import com.example.fightec.entities.Sfx
import com.example.fightec.repositories.FightSubmitter
import com.example.fightec.viewmodels.FightViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * and-008 §7: the sounds that `FightViewModel` publishes. Same setup as [FightViewModelTest]:
 * the fight is stepped with `tick()`, and the CPU never jumps, dodges or blocks, and always punches.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FightSoundTest {

    private object NoLuck : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextFloat(): Float = 0.99f
    }

    private fun newFight() = FightViewModel(
        savedStateHandle = SavedStateHandle(mapOf("playerId" to 3, "enemyId" to 1, "arenaId" to 2)),
        submitter = FightSubmitter { },
        random = NoLuck,
        clockMillis = { 0L }
    )

    /** Everything the fight publishes from now on, in order. */
    private fun TestScope.listen(vm: FightViewModel): List<Sfx> {
        val heard = mutableListOf<Sfx>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.sounds.collect { heard += it } }
        return heard
    }

    private fun FightViewModel.tickUntil(maxTicks: Int = MAX_TICKS, done: () -> Boolean) {
        var left = maxTicks
        while (!done() && left-- > 0) tick()
        assertTrue("Not reached in $maxTicks ticks", done())
    }

    @Test
    fun start_punch_jump_and_landing() = runTest {  // CA-1, SOUND-01 and SOUND-03
        val vm = newFight()
        val heard = listen(vm)

        vm.tick()
        vm.punch()
        repeat(20) { vm.tick() }                  // the punch ends; the CPU is still far away
        vm.jump()
        vm.tickUntil { vm.player.value.y == 0f && vm.player.value.vy == 0f }
        repeat(5) { vm.tick() }

        assertEquals(listOf(Sfx.FIGHT_START, Sfx.PUNCH_SWING, Sfx.JUMP, Sfx.LAND), heard)
    }

    @Test
    fun a_second_jump_tap_in_the_same_frame_is_one_jump() = runTest {  // SOUND-01
        val vm = newFight()
        val heard = listen(vm)

        vm.jump()
        vm.jump()

        assertEquals(listOf(Sfx.JUMP), heard)
    }

    @Test
    fun cpu_punch_that_lands_sounds_light() = runTest {  // CA-2, SOUND-02
        val vm = newFight()
        val heard = listen(vm)

        vm.tickUntil { Sfx.HIT_LIGHT in heard }

        // The CPU swung first, and nothing was blocked
        assertTrue(heard.indexOf(Sfx.PUNCH_SWING) < heard.indexOf(Sfx.HIT_LIGHT))
        assertFalse(Sfx.BLOCK in heard)
    }

    @Test
    fun blocked_punch_sounds_as_block() = runTest {  // CA-2, SOUND-02
        val vm = newFight()
        val heard = listen(vm)
        vm.setBlocking(true)

        vm.tickUntil { vm.stats.value.blocks == 1 }

        assertTrue(Sfx.BLOCK in heard)
        assertFalse(Sfx.HIT_LIGHT in heard)
    }

    @Test
    fun ko_sounds_once() = runTest {  // CA-3, SOUND-01
        val vm = newFight()
        val heard = listen(vm)

        vm.tickUntil { vm.winner.value != null }
        repeat(500) { vm.tick() }                 // the loop goes on for the victory pose

        assertNotNull(vm.winner.value)
        assertEquals(1, heard.count { it == Sfx.KO })
    }

    @Test
    fun energy_full_sounds_once_while_it_stays_full() = runTest {  // CA-4, SOUND-01
        val vm = newFight()
        val heard = listen(vm)

        // Walk up to the CPU, punching, until the energy is full
        vm.setMoveDirection(1)
        vm.tickUntil {
            vm.punch()
            vm.player.value.energy == FightViewModel.MAX_ENERGY
        }
        vm.setMoveDirection(0)
        assertEquals(1, heard.count { it == Sfx.ENERGY_FULL })

        // More frames at full energy do not repeat it; the special empties it, with its own sound
        vm.tickUntil { !vm.player.value.isAttacking && !vm.player.value.isHurt }
        vm.special()
        repeat(10) { vm.tick() }
        assertEquals(1, heard.count { it == Sfx.ENERGY_FULL })
        assertTrue(Sfx.SPECIAL_CAST in heard)
    }

    @Test
    fun rematch_rings_the_bell_again() = runTest {  // SOUND-01
        val vm = newFight()
        val heard = listen(vm)

        vm.tick()
        vm.tick()
        vm.resetFight()
        vm.tick()

        assertEquals(2, heard.count { it == Sfx.FIGHT_START })
    }

    private companion object {
        const val MAX_TICKS = 10_000
    }
}
