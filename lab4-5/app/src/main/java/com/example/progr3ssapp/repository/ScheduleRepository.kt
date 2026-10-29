package com.example.progr3ssapp.repository

import android.content.Context
import com.example.progr3ssapp.network.ApiService
import com.example.progr3ssapp.network.RetrofitClient
import com.example.progr3ssapp.network.models.CreateCustomScheduleRequest
import com.example.progr3ssapp.network.models.CreateRecurringScheduleRequest
import com.example.progr3ssapp.network.models.ScheduleResponse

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
}
