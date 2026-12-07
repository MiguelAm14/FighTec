package com.example.fightec.entities

/**
 * Every sound effect of the game (and-008). Plain Kotlin with no Android references, so the
 * fight can publish them and be tested without a device (SOUND-03).
 */
enum class Sfx {
    FIGHT_START, PUNCH_SWING, KICK_SWING, SPECIAL_CAST,
    HIT_LIGHT, HIT_HEAVY, SPECIAL_HIT, BLOCK,
    JUMP, LAND, ENERGY_FULL, KO,
    VICTORY, DEFEAT,
    UI_MOVE, UI_CONFIRM, UI_BACK
}
