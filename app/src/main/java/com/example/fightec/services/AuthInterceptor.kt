package com.example.fightec.services

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Adds `Authorization: Bearer <token>` to every request except POST /auth/google, and clears
 * the token when a request that carried it gets a 401 (and-001, NET-07).
 */
class AuthInterceptor(private val tokenStore: TokenStore) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.url.encodedPath.endsWith("/auth/google")) return chain.proceed(request)

        val token = tokenStore.token.value ?: return chain.proceed(request)
        val response = chain.proceed(
            request.newBuilder().header("Authorization", "Bearer $token").build()
        )
        if (response.code == 401) tokenStore.clearIfCurrent(token)
        return response
    }
}
