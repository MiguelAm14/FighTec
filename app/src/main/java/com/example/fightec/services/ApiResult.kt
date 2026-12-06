package com.example.fightec.services

import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException

/** Result of every API call (and-001, NET-09). Repositories never throw to the ViewModels. */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>

    /** 401: the token is missing, invalid or expired. [AuthInterceptor] already cleared it. */
    data object Unauthorized : ApiResult<Nothing>

    /** No connection or timeout (Render can take ~50 s to wake up). */
    data object NetworkError : ApiResult<Nothing>

    /** Any other non-2xx code. [code] is 0 when the response body could not be read. */
    data class HttpError(val code: Int, val detail: String?) : ApiResult<Nothing>
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.Unauthorized -> this
    is ApiResult.NetworkError -> this
    is ApiResult.HttpError -> this
}

/** Like [map], for a transformation that needs a second call. */
inline fun <T, R> ApiResult<T>.flatMap(transform: (T) -> ApiResult<R>): ApiResult<R> = when (this) {
    is ApiResult.Success -> transform(data)
    is ApiResult.Unauthorized -> this
    is ApiResult.NetworkError -> this
    is ApiResult.HttpError -> this
}

suspend fun <T> safeApiCall(call: suspend () -> Response<T>): ApiResult<T> = try {
    val response = call()
    val body = response.body()
    when {
        response.isSuccessful && body != null -> ApiResult.Success(body)
        response.isSuccessful -> ApiResult.HttpError(response.code(), null)
        response.code() == 401 -> ApiResult.Unauthorized
        else -> ApiResult.HttpError(response.code(), parseDetail(response.errorBody()?.string()))
    }
} catch (e: CancellationException) {
    throw e
} catch (e: IOException) {
    ApiResult.NetworkError
} catch (e: RuntimeException) {
    // Malformed JSON (Gson) or an unexpected response shape.
    ApiResult.HttpError(0, null)
}

/** Reads `{"detail": "..."}`. A 422 sends a list in `detail`; then there is no single message. */
private fun parseDetail(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        val detail = JsonParser.parseString(raw).asJsonObject.get("detail")
        if (detail != null && detail.isJsonPrimitive) detail.asString else null
    }.getOrNull()
}
