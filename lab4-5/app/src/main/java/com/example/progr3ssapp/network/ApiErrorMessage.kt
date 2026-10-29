package com.example.progr3ssapp.network

import com.example.progr3ssapp.network.models.ApiError
import retrofit2.HttpException

/**
 * Olvasható hibaüzenet egy ApiService hívás kivételéből.
 * HttpException esetén a backend {"statusCode", "message"} törzséből veszi az üzenetet.
 */
fun Throwable.toUserMessage(fallbackMessage: String): String {
    if (this is HttpException) {
        // A Retrofit a hibatörzset már a memóriába olvasta, így ez nem hálózati hívás
        val raw = response()?.errorBody()?.string()
        val parsed = raw?.let {
            try {
                RetrofitClient.json.decodeFromString(ApiError.serializer(), it)
            } catch (e: Exception) {
                null
            }
        }
        return parsed?.message ?: "$fallbackMessage (${code()})"
    }
    return message ?: fallbackMessage
}
