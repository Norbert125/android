package com.example.progr3ssapp.ui.profile

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.progr3ssapp.network.models.HabitResponse
import com.example.progr3ssapp.network.models.ScheduleStatus
import com.example.progr3ssapp.network.toUserMessage
import com.example.progr3ssapp.repository.HabitRepository
import com.example.progr3ssapp.repository.ProfileRepository
import com.example.progr3ssapp.repository.ScheduleRepository
import com.example.progr3ssapp.utils.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Egy szokás és az elvégzett ütemezései aránya (0-100). */
data class HabitProgress(val habit: HabitResponse, val percent: Int)

data class ProfileHeader(
    val username: String?,
    val email: String?,
    val avatarBase64: String?
)

class ProfileViewModel(
    private val profileRepository: ProfileRepository,
    private val habitRepository: HabitRepository,
    private val scheduleRepository: ScheduleRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    // A session adataival indul, így a fejléc a betöltés előtt is kitöltött
    private val _header = MutableLiveData(
        ProfileHeader(sessionManager.username, sessionManager.email, null)
    )
    val header: LiveData<ProfileHeader> get() = _header

    private val _habits = MutableLiveData<List<HabitProgress>>(emptyList())
    val habits: LiveData<List<HabitProgress>> get() = _habits

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> get() = _isLoading

    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> get() = _errorMessage

    // Egyszeri esemény: a fragment navigálás után törli, így forgatáskor nem navigál újra
    private val _loggedOut = MutableLiveData(false)
    val loggedOut: LiveData<Boolean> get() = _loggedOut

    private var isLoggingOut = false

    fun load() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                // A profil hibája nem akadályozza a szokások megjelenítését: session adatokra esünk vissza
                try {
                    val profile = profileRepository.getProfile()
                    _header.value = ProfileHeader(
                        username = profile.username ?: sessionManager.username,
                        email = profile.email ?: sessionManager.email,
                        avatarBase64 = profile.profileImageBase64
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _header.value = ProfileHeader(
                        sessionManager.username,
                        sessionManager.email,
                        _header.value?.avatarBase64
                    )
                }

                val habits = habitRepository.getHabitsByUser(sessionManager.userId)
                val schedulesByHabit = scheduleRepository.getAllSchedules()
                    .filter { it.habit != null }
                    .groupBy { it.habit!!.id }
                _habits.value = habits.map { habit ->
                    val schedules = schedulesByHabit[habit.id].orEmpty()
                    val completed = schedules.count { it.status == ScheduleStatus.COMPLETED }
                    HabitProgress(
                        habit,
                        if (schedules.isEmpty()) 0 else completed * 100 / schedules.size
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.toUserMessage("Nem sikerült betölteni a szokásokat")
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun logout() {
        // Második megerősítés ne indítson újabb kijelentkezést
        if (isLoggingOut) return
        isLoggingOut = true
        viewModelScope.launch {
            // NonCancellable: a munkamenet törlésének akkor is le kell futnia, ha a ViewModel közben megszűnik
            withContext(NonCancellable) {
                try {
                    // A szerver oldali kijelentkezéshez még kell a token, ezért a törlés előtt hívjuk
                    profileRepository.logout()
                } catch (e: Exception) {
                    // Hiba esetén is kilépünk helyben
                }
                sessionManager.clear()
                _loggedOut.value = true
                isLoggingOut = false
            }
        }
    }

    fun onLoggedOutHandled() {
        _loggedOut.value = false
    }

    fun clearError() {
        _errorMessage.value = null
    }
}
