package com.example.fightec.repositories

import android.util.Log
import com.example.fightec.entities.FightResult
import com.example.fightec.entities.FightSummary
import com.example.fightec.entities.SubmissionState
import com.example.fightec.entities.dto.toFightSummary
import com.example.fightec.entities.dto.toRequest
import com.example.fightec.entities.local.toEntity
import com.example.fightec.entities.local.toFightResult
import com.example.fightec.entities.local.toFightSummary
import com.example.fightec.entities.local.toPendingEntity
import com.example.fightec.services.ApiResult
import com.example.fightec.services.ApiService
import com.example.fightec.services.local.FightDao
import com.example.fightec.services.map
import com.example.fightec.services.safeApiCall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicInteger

class FightRepository(
    private val api: ApiService,
    private val dao: FightDao,
    /** The application scope: the fight screen is destroyed while the result is still being sent. */
    private val scope: CoroutineScope,
    /** Called after pending fights reach the server, to refresh what depends on them. */
    private val onPendingSent: suspend () -> Unit = {}
) : FightSubmitter {

    private val _lastSubmission = MutableStateFlow(SubmissionState.IDLE)
    val lastSubmission: StateFlow<SubmissionState> = _lastSubmission.asStateFlow()

    private val submissionCount = AtomicInteger()

    /** The last history downloaded, newest first (and-004, ROOM-03). */
    val history: Flow<List<FightSummary>> =
        dao.observeHistory().map { rows -> rows.map { it.toFightSummary() } }

    /** Fights still to be sent, newest first (ROOM-08). */
    val pending: Flow<List<FightSummary>> =
        dao.observePending().map { rows -> rows.map { it.toFightSummary() } }

    /** Only one flush at a time, so no fight is sent twice (ROOM-06). */
    private val flushLock = Mutex()

    /** Guards [session] and the writes that depend on it. */
    private val localLock = Mutex()

    /** Changes when the local data is wiped; work started before then must not write. */
    @Volatile
    private var session = 0

    override fun submit(result: FightResult) {
        val number = submissionCount.incrementAndGet()
        val startedIn = session
        val playedAt = System.currentTimeMillis()
        _lastSubmission.value = SubmissionState.SENDING
        scope.launch {
            val response = send(result)
            val outcome = when {
                response is ApiResult.Success -> SubmissionState.SAVED
                response.isWorthRetrying() && keepForLater(result, playedAt, startedIn) ->
                    SubmissionState.SAVED_OFFLINE
                else -> SubmissionState.FAILED
            }
            // A slow earlier fight must not overwrite the state of a newer one.
            if (number == submissionCount.get()) _lastSubmission.value = outcome
        }
    }

    /** Fire and forget: leaving the menu must not cancel a send halfway (ROOM-07). */
    fun syncPending() {
        scope.launch {
            if (flushPending() > 0) {
                delay(SERVER_QUEUE_DELAY_MS)
                refresh()
                onPendingSent()
            }
        }
    }

    /**
     * Sends the pending fights, oldest first (ROOM-06). It stops at the first failure that may
     * pass later. Returns how many the server accepted.
     */
    suspend fun flushPending(): Int = flushLock.withLock {
        var sent = 0
        val startedIn = session
        for (row in dao.pendingOldestFirst()) {
            if (startedIn != session) break
            val response = send(row.toFightResult())
            if (response is ApiResult.Success) {
                dao.deletePending(row.localId)
                sent++
            } else if (response is ApiResult.HttpError && response.code == 422) {
                // The server will never accept it; keeping it would block the ones behind.
                Log.w(TAG, "Dropping a pending fight the server rejected: ${response.detail}")
                dao.deletePending(row.localId)
            } else {
                break
            }
        }
        sent
    }

    /** Deletes the signed-in user's history and pending fights (ROOM-09). */
    suspend fun clearLocal() = localLock.withLock {
        session++
        dao.clearAll()
        _lastSubmission.value = SubmissionState.IDLE
    }

    /** GET /fights/me. On success it replaces the cached history. */
    suspend fun refresh(limit: Int = 20): ApiResult<Unit> {
        val startedIn = session
        return safeApiCall { api.myFights(limit, 0) }.map { list ->
            writeIfSameSession(startedIn) {
                dao.replaceHistory(list.mapIndexed { index, dto -> dto.toFightSummary().toEntity(index) })
            }
        }
    }

    /** POST /fights. A 202 with "queued" or "processed" is a success (contract §5.4). */
    private suspend fun send(result: FightResult): ApiResult<String> =
        safeApiCall { api.submitFight(result.toRequest()) }.map { it.fightId }

    /** No connection, a 503 or an expired token: the same fight can be accepted later (ROOM-05). */
    private fun ApiResult<*>.isWorthRetrying() = this is ApiResult.NetworkError ||
        this is ApiResult.Unauthorized ||
        (this is ApiResult.HttpError && code == 503)

    private suspend fun keepForLater(result: FightResult, playedAt: Long, startedIn: Int): Boolean =
        runCatching { writeIfSameSession(startedIn) { dao.insertPending(result.toPendingEntity(playedAt)) } }
            .onFailure { Log.w(TAG, "Could not keep the fight: ${it.javaClass.simpleName}") }
            .getOrDefault(false)

    private suspend fun writeIfSameSession(startedIn: Int, write: suspend () -> Unit): Boolean =
        localLock.withLock {
            if (startedIn != session) return@withLock false
            write()
            true
        }

    private companion object {
        const val TAG = "FightRepository"
        /** The server saves fights through a queue; about a second later they show up (contract §5.4). */
        const val SERVER_QUEUE_DELAY_MS = 1_000L
    }
}
