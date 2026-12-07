package com.example.fightec

import androidx.lifecycle.SavedStateHandle
import com.example.fightec.entities.AttackType
import com.example.fightec.entities.CpuTuning
import com.example.fightec.entities.Winner
import com.example.fightec.repositories.FightSubmitter
import com.example.fightec.viewmodels.FightViewModel
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * and-009 §4, *Prueba de balance* (TUNE-05): scripted players fight [FIGHTS] times against the
 * CPU before and-009 ([PREVIOUS]) and against the new one, each fight with its own seeds. The
 * new CPU must beat the button mashers more often, and stay beatable for a careful player.
 */
class FightBalanceTest {

    /** A player that decides what to press before each frame. */
    private fun interface Bot {
        fun act(vm: FightViewModel)
    }

    private val FightViewModel.distance get() = abs(player.value.x - enemy.value.x)

    private fun FightViewModel.walkToward() =
        setMoveDirection(if (enemy.value.x > player.value.x) 1 else -1)

    /** Walks toward the CPU and presses punch on every frame. */
    private val masher = Bot { vm ->
        if (vm.distance > MASHER_STOP) vm.walkToward() else vm.setMoveDirection(0)
        vm.punch()
    }

    /**
     * Like [masher], but presses punch on about one frame in seven, at random: a steady rhythm
     * could happen to suit one cooldown of the CPU, and a person does not keep one.
     */
    private fun sloppyMasher(seed: Int): Bot {
        val fingers = Random(seed + 10_000)
        return Bot { vm ->
            if (vm.distance > MASHER_STOP) vm.walkToward() else vm.setMoveDirection(0)
            if (fingers.nextFloat() < 0.15f) vm.punch()
        }
    }

    /**
     * Blocks while the CPU attacks within kick range. Otherwise walks up to punch range and
     * punches, and throws the special when the energy is full.
     */
    private val careful = Bot { vm ->
        val cpu = vm.enemy.value
        if (cpu.isAttacking && vm.distance < AttackType.KICK.range) {
            vm.setMoveDirection(0)
            vm.setBlocking(true)
            return@Bot
        }
        vm.setBlocking(false)
        when {
            vm.player.value.energy >= FightViewModel.MAX_ENERGY && vm.distance < AttackType.SPECIAL.range -> {
                vm.setMoveDirection(0)
                vm.special()
            }
            vm.distance < AttackType.PUNCH.range -> {
                vm.setMoveDirection(0)
                vm.punch()
            }
            else -> vm.walkToward()
        }
    }

    private fun wins(bot: Bot, cpu: CpuTuning): Int = wins({ bot }, cpu)

    private fun wins(botFor: (seed: Int) -> Bot, cpu: CpuTuning): Int = (0 until FIGHTS).count { seed ->
        val bot = botFor(seed)
        val vm = FightViewModel(
            savedStateHandle = SavedStateHandle(mapOf("playerId" to 3, "enemyId" to 1, "arenaId" to 2)),
            submitter = FightSubmitter { },
            random = Random(seed),
            clockMillis = { 0L },
            cpu = cpu
        )
        var left = MAX_TICKS
        while (vm.winner.value == null && left-- > 0) {
            bot.act(vm)
            vm.tick()
        }
        vm.winner.value == Winner.PLAYER
    }

    @Test
    fun masher_wins_less_against_the_new_cpu() {  // CA-3, TUNE-05
        val before = wins(masher, PREVIOUS)
        val now = wins(masher, CpuTuning())
        println("Masher: $before / $FIGHTS before, $now / $FIGHTS now")
        assertTrue("Masher: $before before, $now now", now < before && now <= MASHER_MAX_WINS)
    }

    @Test
    fun sloppy_masher_wins_less_against_the_new_cpu() {  // CA-3, TUNE-05
        val before = wins(::sloppyMasher, PREVIOUS)
        val now = wins(::sloppyMasher, CpuTuning())
        println("Sloppy masher: $before / $FIGHTS before, $now / $FIGHTS now")
        assertTrue("Sloppy masher: $before before, $now now", now < before && now <= MASHER_MAX_WINS)
    }

    @Test
    fun careful_player_can_still_win() {  // CA-3, TUNE-05
        val before = wins(careful, PREVIOUS)
        val now = wins(careful, CpuTuning())
        println("Careful: $before / $FIGHTS before, $now / $FIGHTS now")
        assertTrue("Careful: $now / $FIGHTS now", now >= FIGHTS / 4)
    }

    private companion object {
        const val FIGHTS = 200
        /** The level Persona 1 chose (4 of 10): a masher still wins some, but not most, fights. */
        const val MASHER_MAX_WINS = FIGHTS * 3 / 4
        /** A fight without a winner after about 5 minutes counts as not won. */
        const val MAX_TICKS = 20_000
        /** So the masher does not walk through the CPU. */
        const val MASHER_STOP = 60f

        /** The CPU before and-009: the "Hoy" column of the spec. */
        val PREVIOUS = CpuTuning(
            damageMult = 0.8f, speed = 3.5f, cooldown = 50, extraWait = 20, kickChance = 0.30f,
            jumpChance = 0.008f, dodgeChance = 0.08f, blockChance = 0.06f, blockFrames = 30,
            defendsInReach = false,
            punishChance = 0f, comboLimit = Int.MAX_VALUE   // no punish, no combo guard
        )
    }
}
