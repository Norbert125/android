package com.example.progr3ssapp.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.progr3ssapp.network.models.ScheduleResponse
import com.example.progr3ssapp.network.toUserMessage
import com.example.progr3ssapp.repository.ScheduleRepository
import com.example.progr3ssapp.utils.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class HomeViewModel(
    private val repository: ScheduleRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _schedules = MutableLiveData<List<ScheduleResponse>>()
    val schedules: LiveData<List<ScheduleResponse>> get() = _schedules

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> get() = _isLoading

    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> get() = _errorMessage

    fun getScheduleByDay(day: LocalDate) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                // A backend a date oszlopot UTC-s napként tárolja, a helyi nap viszont két UTC-s napra is eshet
                // (pl. 00:30 helyi idő UTC+2-n az előző UTC-s napra esik): mindkettőt lekérjük, majd helyi nap szerint szűrünk
                val zone = ZoneId.systemDefault()
                val utcDays = setOf(
                    day.atStartOfDay(zone).withZoneSameInstant(ZoneOffset.UTC).toLocalDate(),
                    day.plusDays(1).atStartOfDay(zone).minusNanos(1).withZoneSameInstant(ZoneOffset.UTC).toLocalDate()
                )
                val response = utcDays
                    .flatMap { repository.getScheduleByDay(it.toString()) }
                    .distinctBy { it.id }
                    .filter { s -> s.startTime.let { it == null || it.toLocalDate() == day } }
                // Időrendben (a backend nem rendezi)
                _schedules.value = response.sortedBy { it.startTime }
                _errorMessage.value = null
            } catch (e: CancellationException) {
                throw e // a ViewModel megszűnésekor nem hiba
            } catch (e: Exception) {
                _errorMessage.value = e.toUserMessage("Nem sikerült betölteni az ütemezéseket")
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun logout() = sessionManager.clear()
}
