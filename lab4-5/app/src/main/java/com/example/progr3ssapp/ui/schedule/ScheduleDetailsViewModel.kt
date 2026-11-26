package com.example.progr3ssapp.ui.schedule

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.progr3ssapp.network.models.CreateProgressRequest
import com.example.progr3ssapp.network.models.ScheduleResponse
import com.example.progr3ssapp.network.models.ScheduleStatus
import com.example.progr3ssapp.network.models.UpdateScheduleRequest
import com.example.progr3ssapp.network.toUserMessage
import com.example.progr3ssapp.repository.ScheduleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Teljesítési arány százalékban: kész státusznál 100, egyébként a rögzített idők az időtartamhoz mérve. */
fun completionPercent(schedule: ScheduleResponse): Int {
    if (schedule.status == ScheduleStatus.COMPLETED) return 100
    val duration = schedule.durationMinutes ?: return 0
    if (duration <= 0) return 0
    // Long: sok bejegyzésnél a szorzás ne csorduljon túl
    val logged = schedule.progress.sumOf { (it.loggedTime ?: 0).toLong() }
    return minOf(100L, logged * 100 / duration).toInt()
}

class ScheduleDetailsViewModel(
    private val repository: ScheduleRepository,
    private val scheduleId: Long
) : ViewModel() {

    private val _schedule = MutableLiveData<ScheduleResponse?>()
    val schedule: LiveData<ScheduleResponse?> get() = _schedule

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> get() = _isLoading

    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> get() = _errorMessage

    private val _deleted = MutableLiveData(false)
    val deleted: LiveData<Boolean> get() = _deleted

    // Egyszeri esemény: a jegyzet mentése sikerült, a szerkesztő mód bezárható
    private val _notesSaved = MutableLiveData(false)
    val notesSaved: LiveData<Boolean> get() = _notesSaved

    fun load() {
        viewModelScope.launch {
            execute(fallback = "Nem sikerült betölteni az ütemezést") { reload() }
        }
    }

    // "" is érvényes: a backend a null-t nem veszi figyelembe, így csak üres szöveggel törölhető a jegyzet
    fun saveNotes(text: String) {
        viewModelScope.launch {
            val ok = execute(fallback = "Nem sikerült menteni a jegyzetet") {
                repository.updateSchedule(scheduleId, UpdateScheduleRequest(notes = text))
                reload()
            }
            if (ok) _notesSaved.value = true
        }
    }

    fun addProgress(loggedMinutes: Int?, notes: String?, completed: Boolean) {
        viewModelScope.launch {
            execute(fallback = "Nem sikerült rögzíteni a haladást") {
                repository.createProgress(
                    CreateProgressRequest(
                        scheduleId = scheduleId,
                        date = LocalDate.now().toString(),
                        loggedTime = loggedMinutes,
                        notes = notes,
                        isCompleted = completed
                    )
                )
                // A státusz is megváltozhat (Completed), ezért újratöltjük
                reload()
            }
        }
    }

    fun delete() {
        viewModelScope.launch {
            val ok = execute(fallback = "Nem sikerült törölni az ütemezést") {
                repository.deleteSchedule(scheduleId)
            }
            if (ok) _deleted.value = true
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun clearNotesSaved() {
        _notesSaved.value = false
    }

    private suspend fun reload() {
        _schedule.value = repository.getSchedule(scheduleId)
    }

    /** Közös futtató: töltésjelző + hibaüzenet-leképezés. Igaz, ha hiba nélkül lefutott. */
    private suspend fun execute(fallback: String, block: suspend () -> Unit): Boolean {
        _isLoading.value = true
        return try {
            block()
            _errorMessage.value = null
            true
        } catch (e: CancellationException) {
            throw e // a ViewModel megszűnésekor nem hiba
        } catch (e: Exception) {
            _errorMessage.value = e.toUserMessage(fallback)
            false
        } finally {
            _isLoading.value = false
        }
    }
}
