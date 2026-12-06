package com.example.fightec.repositories

import com.example.fightec.entities.FightResult
import com.example.fightec.entities.FightSummary
import com.example.fightec.entities.SubmissionState
import com.example.fightec.entities.dto.toFightSummary
import com.example.fightec.entities.dto.toRequest
import com.example.fightec.services.ApiResult
import com.example.fightec.services.ApiService
import com.example.fightec.services.map
import com.example.fightec.services.safeApiCall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

class FightRepository(
    private val api: ApiService,
    /** The application scope: the fight screen is destroyed while the result is still being sent. */
    private val scope: CoroutineScope
) : FightSubmitter {

    private val _lastSubmission = MutableStateFlow(SubmissionState.IDLE)
    val lastSubmission: StateFlow<SubmissionState> = _lastSubmission.asStateFlow()

    private val submissionCount = AtomicInteger()

    override fun submit(result: FightResult) {
        val number = submissionCount.incrementAndGet()
        _lastSubmission.value = SubmissionState.SENDING
        scope.launch {
            val outcome = when (send(result)) {
                is ApiResult.Success -> SubmissionState.SAVED
                else -> SubmissionState.FAILED
            }
            // A slow earlier fight must not overwrite the state of a newer one.
            if (number == submissionCount.get()) _lastSubmission.value = outcome
        }
    }

    /** POST /fights. A 202 with "queued" or "processed" is a success (contract §5.4). */
    private suspend fun send(result: FightResult): ApiResult<String> =
        safeApiCall { api.submitFight(result.toRequest()) }.map { it.fightId }

    /** GET /fights/me, newest first. */
    suspend fun history(limit: Int = 20, offset: Int = 0): ApiResult<List<FightSummary>> =
        safeApiCall { api.myFights(limit, offset) }.map { list -> list.map { it.toFightSummary() } }
}
