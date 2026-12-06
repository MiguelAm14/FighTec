package com.example.fightec.repositories

import com.example.fightec.entities.FightResult

/**
 * What FightViewModel needs when a fight ends. Tests replace [FightRepository] with a fake.
 * [submit] returns at once: sending must not depend on the fight screen staying alive.
 */
fun interface FightSubmitter {
    fun submit(result: FightResult)
}
