package com.example.progr3ssapp.network

import android.content.Context
import com.example.progr3ssapp.utils.SessionManager
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/** Az OkHttp/Retrofit példányt egyszer építjük fel, és mindenhol ezt használjuk. */
object RetrofitClient {

    // Fizikai telefon: a számítógép LAN IP-je (a telefon és a gép ugyanazon a Wi-Fi-n legyen).
    // Emulátoron "http://10.0.2.2:8080/" kell (az a gép localhost-jának álneve).
    // Perjellel kell végződnie, a Retrofit ehhez fűzi hozzá a @POST("...") útvonalat.
    private const val BASE_URL = "http://192.168.1.237:8080/"

    val json = Json {
        ignoreUnknownKeys = true // a backend új mezői ne okozzanak hibát
        explicitNulls = false
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY // a törzseket is a Logcatbe írja
            }
        )
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    val authApi: AuthApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AuthApi::class.java)
    }

    @Volatile
    private var apiService: ApiService? = null

    /** A bejelentkezést igénylő végpontok; a Context a tokent tároló SessionManager-hez kell. */
    fun getInstance(context: Context): ApiService =
        apiService ?: synchronized(this) {
            apiService ?: createApiService(SessionManager.getInstance(context)).also { apiService = it }
        }

    private fun createApiService(sessionManager: SessionManager): ApiService {
        // Ugyanaz a kliens (közös kapcsolatkészlet), plusz a tokent hozzáadó interceptor.
        // Hosszabb olvasási idő: egy ismétlődő ütemezés akár 90 alkalmat is létrehoz egyszerre.
        val client = okHttpClient.newBuilder()
            .addInterceptor(AuthInterceptor(sessionManager))
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ApiService::class.java)
    }
}
