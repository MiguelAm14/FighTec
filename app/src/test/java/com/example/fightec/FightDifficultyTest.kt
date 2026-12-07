package com.example.fightec

import androidx.lifecycle.SavedStateHandle
import com.example.fightec.entities.AttackType
import com.example.fightec.entities.CpuTuning
import com.example.fightec.repositories.FightSubmitter
import com.example.fightec.viewmodels.FightViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * and-009 §7: the harder CPU (TUNE-01 to TUNE-04). The fight is stepped with `tick()`. The CPU's
 * chances come from [Dial], a fake [Random] whose answer the test sets: 0.99 makes every chance
 * fail, 0.1 makes the CPU block an attack (0.08 <= 0.1 < 0.08 + 0.10) and wins the punish draw.
 */
class FightDifficultyTest {

    private class Dial(var value: Float = 0.99f) : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextFloat(): Float = value
    }

    private fun newFight(dial: Dial, cpu: CpuTuning = CpuTuning()) = FightViewModel(
        savedStateHandle = SavedStateHandle(mapOf("playerId" to 3, "enemyId" to 1, "arenaId" to 2)),
        submitter = FightSubmitter { },
        random = dial,
        clockMillis = { 0L },
        cpu = cpu
    )

    private fun FightViewModel.tickUntil(maxTicks: Int = 2_000, done: () -> Boolean) {
        var left = maxTicks
        while (!done() && left-- > 0) tick()
        assertTrue("Not reached in $maxTicks ticks", done())
    }

    private val FightViewModel.distance get() = abs(player.value.x - enemy.value.x)

    /**
     * The CPU walks up, lands its first punch (its cooldown starts at 0), and walks up again.
     * With a cooldown of 1,000 frames it does not attack again on its own, so any later attack
     * is a punish. Ends with the player free to act and the CPU standing at punch range.
     */
    private fun FightViewModel.cpuStandsInRange() {
        tickUntil { player.value.isHurt }
        tickUntil {
            !player.value.isHurt && !enemy.value.isAttacking && enemy.value.vy == 0f &&
                distance <= AttackType.PUNCH.range * 0.8f
        }
    }

    /** The player punches; ticks until the punch's hit window is over, just before the punish draw. */
    private fun FightViewModel.punchUntilWindowEnds() {
        punch()
        tickUntil { player.value.attackTimer < AttackType.PUNCH.hitFrom }
    }

    @Test
    fun default_tuning_is_the_new_cpu() {  // CA-1, TUNE-01 to TUNE-04
        val cpu = CpuTuning()
        assertEquals(1.0f, cpu.damageMult)
        assertEquals(4.5f, cpu.speed)
        assertEquals(24, cpu.cooldown)
        assertEquals(14, cpu.extraWait)
        assertEquals(0.35f, cpu.kickChance)
        assertEquals(0.008f, cpu.jumpChance)
        assertEquals(0.08f, cpu.dodgeChance)
        assertEquals(0.10f, cpu.blockChance)
        assertEquals(30, cpu.blockFrames)
        assertEquals(0.5f, cpu.punishChance)
    }

    @Test
    fun cpu_punch_takes_as_much_as_the_players() {  // CA-1, TUNE-01
        val vm = newFight(Dial())

        vm.tickUntil { vm.player.value.hp < 100 }

        assertEquals(100 - AttackType.PUNCH.damage, vm.player.value.hp)
    }

    @Test
    fun blocked_punch_is_punished_without_waiting_for_the_cooldown() {  // CA-2, TUNE-04
        val dial = Dial()
        val vm = newFight(dial, CpuTuning(cooldown = 1_000))
        vm.cpuStandsInRange()
        assertTrue(vm.enemy.value.cooldown > 100)

        dial.value = 0.1f                        // blocks the punch, then wins the punish draw
        vm.punchUntilWindowEnds()
        assertTrue("The CPU blocked the punch", vm.enemy.value.isBlocking)

        vm.tick()

        assertTrue(vm.enemy.value.isAttacking)
        assertEquals(AttackType.PUNCH, vm.enemy.value.attackType)
        assertFalse(vm.enemy.value.isBlocking)
    }

    @Test
    fun lost_punish_draw_waits_for_the_cooldown() {  // CA-2, TUNE-04
        val dial = Dial()
        val vm = newFight(dial, CpuTuning(cooldown = 1_000))
        vm.cpuStandsInRange()

        dial.value = 0.1f                        // blocks the punch...
        vm.punchUntilWindowEnds()
        assertTrue(vm.enemy.value.isBlocking)
        dial.value = 0.99f                       // ...but loses the punish draw

        repeat(200) {
            vm.tick()
            assertFalse("The CPU attacked before its cooldown", vm.enemy.value.isAttacking)
        }
    }

    @Test
    fun third_hit_in_a_row_is_guarded() {  // CA-10, TUNE-13
        // 0.99: the CPU never defends on its own, so only the combo guard can block
        val vm = newFight(Dial(), CpuTuning(cooldown = 1_000))
        vm.cpuStandsInRange()

        // Chain punches, following the CPU as each hit pushes it back, and note its life after each one
        val lifeAfterHits = mutableListOf<Int>()
        var left = 2_000
        while (lifeAfterHits.size < 3 && left-- > 0) {
            vm.setMoveDirection(if (vm.distance > 60f) 1 else 0)
            vm.punch()
            val before = vm.enemy.value.hp
            vm.tick()
            if (vm.enemy.value.hp < before) lifeAfterHits += vm.enemy.value.hp
        }

        val blocked = (AttackType.PUNCH.damage * FightViewModel.BLOCK_DAMAGE_FACTOR).toInt()
        assertEquals(listOf(90, 80, 80 - blocked), lifeAfterHits)
        // It lands while the CPU is still stunned by the second hit, and does not start a new stun
        assertTrue(vm.enemy.value.hurtTimer < FightViewModel.HURT_FRAMES)
    }

    @Test
    fun punch_that_lands_is_not_punished() {  // TUNE-04
        // 0.3: the CPU neither dodges nor blocks (0.3 >= 0.18), and would win the punish draw
        val dial = Dial()
        val vm = newFight(dial, CpuTuning(cooldown = 1_000))
        vm.cpuStandsInRange()

        dial.value = 0.3f
        vm.punchUntilWindowEnds()
        assertTrue("The punch landed", vm.enemy.value.isHurt)

        repeat(200) {
            vm.tick()
            assertFalse(vm.enemy.value.isAttacking)
        }
    }
}
