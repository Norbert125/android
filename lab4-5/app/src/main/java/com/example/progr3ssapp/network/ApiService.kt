package com.example.progr3ssapp.network

import com.example.progr3ssapp.network.models.CreateCustomScheduleRequest
import com.example.progr3ssapp.network.models.CreateHabitRequest
import com.example.progr3ssapp.network.models.CreateRecurringScheduleRequest
import com.example.progr3ssapp.network.models.HabitCategory
import com.example.progr3ssapp.network.models.HabitResponse
import com.example.progr3ssapp.network.models.ScheduleResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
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
}
