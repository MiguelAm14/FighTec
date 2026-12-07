package com.example.fightec.viewmodels

import androidx.annotation.VisibleForTesting
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fightec.appContainer
import com.example.fightec.entities.AttackType
import com.example.fightec.entities.CpuTuning
import com.example.fightec.entities.FightResult
import com.example.fightec.entities.FightStats
import com.example.fightec.entities.Fighter
import com.example.fightec.entities.Sfx
import com.example.fightec.entities.Winner
import com.example.fightec.repositories.FightSubmitter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class FightViewModel(
    savedStateHandle: SavedStateHandle,
    private val submitter: FightSubmitter,
    private val random: Random = Random.Default,
    private val clockMillis: () -> Long = { System.nanoTime() / 1_000_000 },
    private val cpu: CpuTuning = CpuTuning()
) : ViewModel() {

    // Navigation arguments of the fight route (and-002, COUNT-05).
    private val playerCharId: Int = checkNotNull(savedStateHandle["playerId"])
    private val enemyCharId: Int = checkNotNull(savedStateHandle["enemyId"])
    private val arenaId: Int = checkNotNull(savedStateHandle["arenaId"])

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { FightViewModel(createSavedStateHandle(), appContainer().fightRepository) }
        }

        const val MAX_DURATION_SEC = 3600

        const val WORLD_WIDTH = 800f
        const val FIGHTER_WIDTH = 100f
        const val MAX_X = WORLD_WIDTH - FIGHTER_WIDTH
        const val SPEED = 6f
        const val GRAVITY = 1.2f
        const val JUMP_SPEED = 20f

        const val HURT_FRAMES = 20
        const val ATTACK_HEIGHT = 60f

        // Bloqueo
        const val BLOCK_DAMAGE_FACTOR = 0.2f
        const val BLOCK_KNOCKBACK = 8f

        // Energía del especial
        const val MAX_ENERGY = 100
        const val ENERGY_ON_HIT = 12        // al conectar un golpe
        const val ENERGY_ON_HURT = 8        // al recibir un golpe
        const val ENERGY_ON_BLOCK = 4       // al bloquear un golpe
        const val SHAKE_FRAMES = 14
        // The CPU's numbers are in CpuTuning (and-009)
    }

    private val _player = MutableStateFlow(Fighter(name = "Jugador", x = 150f))
    val player = _player.asStateFlow()

    private val _enemy = MutableStateFlow(Fighter(name = "CPU", x = 600f))
    val enemy = _enemy.asStateFlow()

    private val _winner = MutableStateFlow<Winner?>(null)
    val winner = _winner.asStateFlow()

    private val _shake = MutableStateFlow(0)      // frames restantes de sacudida
    val shake = _shake.asStateFlow()
    /** The sounds of the fight, for both fighters, as they happen (and-008, SOUND-01 to SOUND-03). */
    private val _sounds = MutableSharedFlow<Sfx>(extraBufferCapacity = 16)
    val sounds = _sounds.asSharedFlow()

    /** The player's counters for the fight in progress (COUNT-01 and COUNT-02). */
    private val _stats = MutableStateFlow(FightStats())
    val stats = _stats.asStateFlow()

    private var startedAtMillis: Long? = null
    private var submitted = false

    private var moveDirection = 0
    private var blockHeld = false
    private var enemyBlockFrames = 0
    private var pendingShake = false
    private var announced = false   // FIGHT_START, once per fight
    private var punishDrawn = false // the punish of the player's current attack was drawn (TUNE-04)
    private var enemyCombo = 0      // hits the CPU took in a row, without a free frame between them
    private var loopJob: Job? = null

    fun setMoveDirection(dir: Int) { moveDirection = dir }
    fun setBlocking(pressed: Boolean) { blockHeld = pressed }

    fun jump() {
        if (_winner.value != null) return
        val current = _player.value
        // vy == 0 too: a second tap before the next frame is not a second jump
        if (current.y == 0f && current.vy == 0f && !current.isBlocking) {
            _player.value = current.copy(vy = JUMP_SPEED)
            play(Sfx.JUMP)
        }
    }

    fun punch() = playerAttack(AttackType.PUNCH)
    fun kick() = playerAttack(AttackType.KICK)

    fun special() {
        if (_winner.value != null) return
        val current = _player.value
        if (current.isAttacking || current.isHurt || blockHeld || current.energy < MAX_ENERGY) return
        _player.value = current.startAttack(AttackType.SPECIAL).copy(energy = 0)
        count(AttackType.SPECIAL)
    }

    private fun playerAttack(type: AttackType) {
        if (_winner.value != null) return
        val current = _player.value
        if (current.isAttacking || current.isHurt || blockHeld) return
        _player.value = current.startAttack(type)
        count(type)
    }

    /** Counts attacks that actually start, not button taps (contract §9: thrown, not landed). */
    private fun count(type: AttackType) = _stats.update {
        when (type) {
            AttackType.PUNCH -> it.copy(punches = it.punches + 1)
            AttackType.KICK -> it.copy(kicks = it.kicks + 1)
            AttackType.SPECIAL -> it.copy(specials = it.specials + 1)
        }
    }

    /** Starts an attack of the player or the CPU, with its swing sound (SOUND-01). */
    private fun Fighter.startAttack(type: AttackType): Fighter {
        play(
            when (type) {
                AttackType.PUNCH -> Sfx.PUNCH_SWING
                AttackType.KICK -> Sfx.KICK_SWING
                AttackType.SPECIAL -> Sfx.SPECIAL_CAST
            }
        )
        return copy(attackType = type, attackTimer = type.frames, hitLanded = false)
    }

    private fun play(sfx: Sfx) {
        _sounds.tryEmit(sfx)
    }

    fun resetFight() {
        _player.value = Fighter(name = "Jugador", x = 150f)
        _enemy.value = Fighter(name = "CPU", x = 600f)
        _winner.value = null
        _shake.value = 0
        enemyBlockFrames = 0
        pendingShake = false
        announced = false
        punishDrawn = false
        enemyCombo = 0
        _stats.value = FightStats()
        startedAtMillis = null
        submitted = false
    }

    fun startFight() {
        if (loopJob?.isActive == true) return
        markStart()
        loopJob = viewModelScope.launch {
            while (isActive) {
                tick()
                delay(16L)
            }
        }
    }

    private fun markStart() {
        if (startedAtMillis == null) startedAtMillis = clockMillis()
    }

    /** One frame of the game. Internal so tests can step the fight without the real-time loop. */
    @VisibleForTesting
    internal fun tick() {
        markStart()
        if (!announced) {
            announced = true
            play(Sfx.FIGHT_START)
        }
        var p = _player.value
        var e = _enemy.value
        val over = _winner.value != null
        val energyBefore = p.energy

        // --- Estado de bloqueo del jugador ---
        p = p.copy(isBlocking = blockHeld && !over && !p.isAttacking && !p.isHurt && p.y == 0f)

        // --- IA de la CPU ---
        if (enemyBlockFrames > 0) enemyBlockFrames--
        if (!over) e = punish(p, e)
        e = e.copy(isBlocking = !over && enemyBlockFrames > 0 && !e.isHurt && !e.isAttacking)

        var enemyDir = 0
        if (!over && !e.isHurt && !e.isAttacking && !e.isBlocking) {
            val dist = abs(p.x - e.x)
            val stop = AttackType.PUNCH.range * 0.8f
            // TUNE-03: it also defends on the way in, when the player's attack can reach it
            val inReach = cpu.defendsInReach && p.isAttacking && dist < (p.attackType?.range ?: 0f)
            if (dist > stop && !inReach) {
                enemyDir = if (p.x > e.x) 1 else -1
                if (e.y == 0f && random.nextFloat() < cpu.jumpChance) {
                    e = e.copy(vy = JUMP_SPEED)
                    play(Sfx.JUMP)
                }
            } else {
                val r = random.nextFloat()
                if (e.y == 0f && p.isAttacking && r < cpu.dodgeChance) {
                    e = e.copy(vy = JUMP_SPEED)
                    play(Sfx.JUMP)
                } else if (e.y == 0f && p.isAttacking && r < cpu.dodgeChance + cpu.blockChance) {
                    enemyBlockFrames = cpu.blockFrames
                } else if (dist > stop) {
                    enemyDir = if (p.x > e.x) 1 else -1
                } else if (e.cooldown == 0) {
                    val type = when {
                        e.energy >= MAX_ENERGY -> AttackType.SPECIAL
                        random.nextFloat() < cpu.kickChance -> AttackType.KICK
                        else -> AttackType.PUNCH
                    }
                    val extraWait = if (type == AttackType.PUNCH) 0 else cpu.extraWait
                    e = e.startAttack(type).copy(
                        cooldown = cpu.cooldown + extraWait,
                        energy = if (type == AttackType.SPECIAL) 0 else e.energy
                    )
                }
            }
        }

        // --- Física y temporizadores ---
        val playerDir = if (p.isHurt || p.isBlocking || over) 0 else moveDirection
        val playerInAir = p.y > 0f
        val enemyInAir = e.y > 0f
        p = tickTimers(applyPhysics(p, playerDir, SPEED))
        e = tickTimers(applyPhysics(e, enemyDir, cpu.speed))
        if (playerInAir && p.y == 0f) play(Sfx.LAND)
        if (enemyInAir && e.y == 0f) play(Sfx.LAND)

        // --- Colisiones ---
        if (!over) {
            // Combo guard: stunned after comboLimit hits in a row, the CPU blocks the next one
            if (!e.isHurt) enemyCombo = 0
            else if (enemyCombo >= cpu.comboLimit) e = e.copy(isBlocking = true)
            val (p1, e1) = landHit(p, e, 1f)
            if (e1.hurtTimer == HURT_FRAMES) enemyCombo++
            p = p1; e = e1
            val enemyAlreadyLanded = e.hitLanded
            val (e2, p2) = landHit(e, p, cpu.damageMult)
            if (p.isBlocking && !enemyAlreadyLanded && e2.hitLanded) {
                _stats.update { it.copy(blocks = it.blocks + 1) }
            }
            e = e2; p = p2

            if (e.hp == 0) _winner.value = Winner.PLAYER
            else if (p.hp == 0) _winner.value = Winner.ENEMY
            if (_winner.value != null) play(Sfx.KO)
        }
        if (energyBefore < MAX_ENERGY && p.energy >= MAX_ENERGY) play(Sfx.ENERGY_FULL)

        // --- Sacudida de pantalla ---
        if (pendingShake) {
            _shake.value = SHAKE_FRAMES
            pendingShake = false
        } else if (_shake.value > 0) {
            _shake.value -= 1
        }

        _player.value = p
        _enemy.value = e

        _winner.value?.let { submitOnce(it, p) }
    }

    /**
     * TUNE-04: when the hit window of the player's attack is over and the CPU was not hurt by it
     * (it missed or was blocked), the CPU may hit back with a punch, without waiting for its
     * cooldown. The chance is drawn once per attack, and if the CPU cannot hit back right then
     * (in the air, attacking, out of reach), the punish is lost.
     */
    private fun punish(p: Fighter, e: Fighter): Fighter {
        val type = p.attackType
        if (type == null || !p.isAttacking) {
            punishDrawn = false
            return e
        }
        if (punishDrawn || p.attackTimer >= type.hitFrom) return e
        punishDrawn = true
        if (e.isHurt || random.nextFloat() >= cpu.punishChance) return e
        if (e.y > 0f || e.isAttacking || abs(p.x - e.x) >= AttackType.PUNCH.range) return e
        enemyBlockFrames = 0
        return e.startAttack(AttackType.PUNCH).copy(isBlocking = false, cooldown = cpu.cooldown)
    }

    /** The loop keeps running for the victory pose, so the flag guarantees a single send (COUNT-06). */
    private fun submitOnce(winner: Winner, player: Fighter) {
        if (submitted) return
        submitted = true
        val elapsedMillis = clockMillis() - (startedAtMillis ?: clockMillis())
        submitter.submit(
            FightResult(
                playerCharId = playerCharId,
                enemyCharId = enemyCharId,
                arenaId = arenaId,
                playerWon = winner == Winner.PLAYER,
                durationSec = (elapsedMillis / 1000.0).roundToInt().coerceIn(0, MAX_DURATION_SEC),
                hpLeft = player.hp.coerceIn(0, 100),
                stats = _stats.value
            )
        )
    }

    /** Devuelve (atacante, defensor) actualizados si el golpe conecta. */
    private fun landHit(attacker: Fighter, defender: Fighter, damageMult: Float): Pair<Fighter, Fighter> {
        val type = attacker.attackType ?: return attacker to defender
        val connects = attacker.isAttacking && !attacker.hitLanded &&
                attacker.attackTimer in type.hitFrom..type.hitTo &&
                abs(attacker.x - defender.x) < type.range &&
                abs(attacker.y - defender.y) < ATTACK_HEIGHT
        if (!connects) return attacker to defender

        if (type == AttackType.SPECIAL) pendingShake = true
        // A blocked blow sounds like the block; one that lands, by its type (SOUND-02)
        play(
            when {
                defender.isBlocking -> Sfx.BLOCK
                type == AttackType.PUNCH -> Sfx.HIT_LIGHT
                type == AttackType.KICK -> Sfx.HIT_HEAVY
                else -> Sfx.SPECIAL_HIT
            }
        )

        val dir = if (defender.x > attacker.x) 1 else -1
        val fullDamage = type.damage * damageMult
        // el especial no recarga energía a quien lo lanza
        val attackerGain = if (type == AttackType.SPECIAL) 0 else ENERGY_ON_HIT
        val newAttacker = attacker.copy(
            hitLanded = true,
            energy = (attacker.energy + attackerGain).coerceAtMost(MAX_ENERGY)
        )

        return if (defender.isBlocking) {
            val damage = (fullDamage * BLOCK_DAMAGE_FACTOR).roundToInt().coerceAtLeast(1)
            newAttacker to defender.copy(
                hp = (defender.hp - damage).coerceAtLeast(0),
                energy = (defender.energy + ENERGY_ON_BLOCK).coerceAtMost(MAX_ENERGY),
                x = (defender.x + dir * BLOCK_KNOCKBACK).coerceIn(0f, MAX_X)
            )
        } else {
            newAttacker to defender.copy(
                hp = (defender.hp - fullDamage.roundToInt()).coerceAtLeast(0),
                energy = (defender.energy + ENERGY_ON_HURT).coerceAtMost(MAX_ENERGY),
                hurtTimer = HURT_FRAMES,
                attackTimer = 0,
                attackType = null,
                x = (defender.x + dir * type.knockback).coerceIn(0f, MAX_X)
            )
        }
    }

    private fun tickTimers(f: Fighter): Fighter {
        val newAttackTimer = (f.attackTimer - 1).coerceAtLeast(0)
        return f.copy(
            attackTimer = newAttackTimer,
            attackType = if (newAttackTimer == 0) null else f.attackType,
            hurtTimer = (f.hurtTimer - 1).coerceAtLeast(0),
            cooldown = (f.cooldown - 1).coerceAtLeast(0),
            hitLanded = if (newAttackTimer == 0) false else f.hitLanded
        )
    }

    private fun applyPhysics(f: Fighter, dir: Int, speed: Float): Fighter {
        var y = f.y + f.vy
        var vy = f.vy - GRAVITY
        if (y <= 0f) { y = 0f; vy = 0f }
        val x = (f.x + dir * speed).coerceIn(0f, MAX_X)
        return f.copy(x = x, y = y, vy = vy)
    }
}