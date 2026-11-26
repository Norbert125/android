package com.example.progr3ssapp.repository

import android.content.Context
import com.example.progr3ssapp.network.ApiService
import com.example.progr3ssapp.network.RetrofitClient
import com.example.progr3ssapp.network.models.CreateCustomScheduleRequest
import com.example.progr3ssapp.network.models.CreateProgressRequest
import com.example.progr3ssapp.network.models.CreateRecurringScheduleRequest
import com.example.progr3ssapp.network.models.CreateWeekdayScheduleRequest
import com.example.progr3ssapp.network.models.ProgressResponseDto
import com.example.progr3ssapp.network.models.ScheduleResponse
import com.example.progr3ssapp.network.models.UpdateScheduleRequest
import retrofit2.HttpException

/** Az ütemezésekkel kapcsolatos hívások. Hiba esetén kivételt dob, azt a ViewModel kezeli. */
class ScheduleRepository(context: Context) {

    private val api: ApiService by lazy { RetrofitClient.getInstance(context) }

    // day: YYYY-MM-DD
    suspend fun getScheduleByDay(day: String): List<ScheduleResponse> {
        return api.getScheduleByDay(day)
    }

    suspend fun createRecurringSchedule(
        request: CreateRecurringScheduleRequest
    ): List<ScheduleResponse> {
        return api.createRecurringSchedule(request)
    }

    suspend fun createCustomSchedule(request: CreateCustomScheduleRequest): ScheduleResponse {
        return api.createCustomSchedule(request)
    }

    suspend fun getSchedule(id: Long): ScheduleResponse {
        return api.getSchedule(id)
    }

    suspend fun updateSchedule(id: Long, request: UpdateScheduleRequest): ScheduleResponse {
        return api.updateSchedule(id, request)
    }

    suspend fun deleteSchedule(id: Long) {
        val response = api.deleteSchedule(id)
        if (!response.isSuccessful) throw HttpException(response)
    }

    suspend fun createWeekdaySchedule(
        request: CreateWeekdayScheduleRequest
    ): List<ScheduleResponse> {
        return api.createWeekdaySchedule(request)
    }

    suspend fun getAllSchedules(): List<ScheduleResponse> {
        return api.getAllSchedules()
    }

    suspend fun createProgress(request: CreateProgressRequest): ProgressResponseDto {
        return api.createProgress(request)
    }
}
