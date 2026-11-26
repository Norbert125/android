package com.example.progr3ssapp.repository

import android.content.Context
import com.example.progr3ssapp.network.ApiService
import com.example.progr3ssapp.network.RetrofitClient
import com.example.progr3ssapp.network.models.CreateHabitRequest
import com.example.progr3ssapp.network.models.HabitCategory
import com.example.progr3ssapp.network.models.HabitResponse

/** A szokásokkal kapcsolatos hívások. Hiba esetén kivételt dob, azt a ViewModel kezeli. */
class HabitRepository(context: Context) {

    private val api: ApiService by lazy { RetrofitClient.getInstance(context) }

    suspend fun getHabits(): List<HabitResponse> {
        return api.getHabits()
    }

    suspend fun getCategories(): List<HabitCategory> {
        return api.getHabitCategories()
    }

    suspend fun createHabit(request: CreateHabitRequest): HabitResponse {
        return api.createHabit(request)
    }

    suspend fun getHabitsByUser(userId: Long): List<HabitResponse> {
        return api.getHabitsByUser(userId)
    }
}
