package com.example.progr3ssapp.network

import com.example.progr3ssapp.utils.SessionManager
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Minden kérésre ráteszi az "Authorization: Bearer <token>" fejlécet.
 * A tokent kérésenként olvassa ki, így kijelentkezés/újra belépés után is az aktuálisat küldi.
 */
class AuthInterceptor(private val sessionManager: SessionManager) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val token = sessionManager.accessToken
        val request = if (token.isNullOrEmpty()) {
            chain.request()
        } else {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        }
        return chain.proceed(request)
    }
}
