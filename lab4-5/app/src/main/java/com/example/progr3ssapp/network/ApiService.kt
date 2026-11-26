package com.example.progr3ssapp.network

import com.example.progr3ssapp.network.models.CreateCustomScheduleRequest
import com.example.progr3ssapp.network.models.CreateHabitRequest
import com.example.progr3ssapp.network.models.CreateRecurringScheduleRequest
import com.example.progr3ssapp.network.models.HabitCategory
import com.example.progr3ssapp.network.models.CreateProgressRequest
import com.example.progr3ssapp.network.models.CreateWeekdayScheduleRequest
import com.example.progr3ssapp.network.models.HabitResponse
import com.example.progr3ssapp.network.models.ProfileDto
import com.example.progr3ssapp.network.models.ProgressResponseDto
import com.example.progr3ssapp.network.models.ScheduleResponse
import com.example.progr3ssapp.network.models.UpdateProfileRequest
import com.example.progr3ssapp.network.models.UpdateScheduleRequest
import com.example.progr3ssapp.network.models.UserDto
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * A bejelentkezést igénylő végpontok (az access tokent az AuthInterceptor teszi rá a kérésekre).
 * Hibás státuszkódnál a Retrofit HttpException-t dob.
 */
interface ApiService {

    // Date in YYYY-MM-DD format
    @GET("schedule/day")
    suspend fun getScheduleByDay(@Query("date") day: String): List<ScheduleResponse>

    @POST("schedule/recurring")
    suspend fun createRecurringSchedule(
        @Body body: CreateRecurringScheduleRequest
    ): List<ScheduleResponse>

    @POST("schedule/custom")
    suspend fun createCustomSchedule(@Body body: CreateCustomScheduleRequest): ScheduleResponse

    @GET("habit")
    suspend fun getHabits(): List<HabitResponse>

    @GET("habit/categories")
    suspend fun getHabitCategories(): List<HabitCategory>

    @POST("habit")
    suspend fun createHabit(@Body body: CreateHabitRequest): HabitResponse

    @GET("habit/user/{userId}")
    suspend fun getHabitsByUser(@Path("userId") userId: Long): List<HabitResponse>

    @GET("schedule")
    suspend fun getAllSchedules(): List<ScheduleResponse>

    @GET("schedule/{id}")
    suspend fun getSchedule(@Path("id") id: Long): ScheduleResponse

    @PATCH("schedule/{id}")
    suspend fun updateSchedule(
        @Path("id") id: Long,
        @Body request: UpdateScheduleRequest
    ): ScheduleResponse

    @DELETE("schedule/{id}")
    suspend fun deleteSchedule(@Path("id") id: Long): Response<Unit>

    @POST("schedule/recurring/weekdays")
    suspend fun createWeekdaySchedule(
        @Body request: CreateWeekdayScheduleRequest
    ): List<ScheduleResponse>

    @POST("progress")
    suspend fun createProgress(@Body request: CreateProgressRequest): ProgressResponseDto

    @GET("profile")
    suspend fun getProfile(): ProfileDto

    @PATCH("profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): Response<Unit>

    @Multipart
    @POST("profile/upload-profile-image")
    suspend fun uploadProfileImage(@Part profileImage: MultipartBody.Part): ProfileDto

    @GET("users")
    suspend fun getUsers(): List<UserDto>

    @POST("auth/local/logout")
    suspend fun logout(): Response<Unit>
}
