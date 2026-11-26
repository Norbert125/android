package com.example.progr3ssapp.network

import com.example.progr3ssapp.network.models.LoginRequest
import com.example.progr3ssapp.network.models.LoginResponse
import com.example.progr3ssapp.network.models.TokensDto
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

/** Az auth végpontok. A Response<T> miatt a státuszkódot mi magunk vizsgáljuk. */
interface AuthApi {

    @POST("auth/local/signin")
    suspend fun signIn(@Body body: LoginRequest): Response<LoginResponse>

    @Multipart
    @POST("auth/local/signup")
    suspend fun signUp(
        @Part("username") username: RequestBody,
        @Part("email") email: RequestBody,
        @Part("password") password: RequestBody,
        @Part profileImage: MultipartBody.Part? // opcionális fájl
    ): Response<LoginResponse>

    // A refresh token a Bearer fejlécben megy, nem az AuthInterceptor teszi rá
    @POST("auth/local/refresh")
    suspend fun refresh(@Header("Authorization") authorization: String): Response<TokensDto>
}
