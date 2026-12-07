package com.example.fightec.entities

/**
 * How the CPU fights (and-009, TUNE-01 to TUNE-04 and TUNE-13). The defaults are the game's only difficulty.
 * The chances are per frame, except [punishChance], drawn once per attack of the player. All of
 * them stay below 0.99, the value the fight tests use for "never" (and-009 §4, decision 5).
 */
data class CpuTuning(
    val damageMult: Float = 1.0f,      // of the attack's damage; the player's is 1.0
    val speed: Float = 4.5f,           // the player walks at 6
    val cooldown: Int = 24,            // frames between attacks
    val extraWait: Int = 14,           // added to the cooldown after a kick or a special
    val kickChance: Float = 0.35f,
    val jumpChance: Float = 0.008f,    // while walking up to the player
    val dodgeChance: Float = 0.08f,    // jump over an attack of the player
    val blockChance: Float = 0.10f,    // block an attack of the player
    val blockFrames: Int = 30,
    val defendsInReach: Boolean = true, // false: it only defends once it stands at punch distance
    val punishChance: Float = 0.5f,    // hit back after a missed or blocked attack
    val comboLimit: Int = 2            // hits in a row it takes before guarding the next one
)
