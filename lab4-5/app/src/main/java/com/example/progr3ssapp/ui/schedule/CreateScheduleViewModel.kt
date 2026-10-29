package com.example.progr3ssapp.ui.schedule

import androidx.annotation.StringRes
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.progr3ssapp.R
import com.example.progr3ssapp.network.models.CreateCustomScheduleRequest
import com.example.progr3ssapp.network.models.CreateRecurringScheduleRequest
import com.example.progr3ssapp.network.models.HabitResponse
import com.example.progr3ssapp.network.models.RepeatPattern
import com.example.progr3ssapp.network.toUserMessage
import com.example.progr3ssapp.repository.HabitRepository
import com.example.progr3ssapp.repository.ScheduleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** A választható ismétlődések. Az Egyszeri a /schedule/custom, a többi a /schedule/recurring végpontra megy. */
enum class RepeatOption(@get:StringRes val label: Int, val pattern: RepeatPattern?) {
    ONCE(R.string.repeat_once, null),
    DAILY(R.string.repeat_daily, RepeatPattern.DAILY),
    WEEKDAYS(R.string.repeat_weekdays, RepeatPattern.WEEKDAYS),
    WEEKENDS(R.string.repeat_weekends, RepeatPattern.WEEKENDS)
}

class CreateScheduleViewModel(
    private val habitRepository: HabitRepository,
    private val scheduleRepository: ScheduleRepository,
    initialHabitId: Long
) : ViewModel() {

    private val _habits = MutableLiveData<List<HabitResponse>>()
    val habits: LiveData<List<HabitResponse>> get() = _habits

    // A választások a ViewModelben vannak, így forgatás után is megmaradnak.
    // Az AddHabit képernyőről érkezve az új szokás már ki van választva.
    private var selectedHabitId: Long? = initialHabitId.takeIf { it > 0 }
    val selectedHabit: HabitResponse?
        get() = _habits.value?.firstOrNull { it.id == selectedHabitId }

    private val _repeatOption = MutableLiveData(RepeatOption.ONCE)
    val repeatOption: LiveData<RepeatOption> get() = _repeatOption

    private val _date = MutableLiveData<LocalDate>(LocalDate.now())
    val date: LiveData<LocalDate> get() = _date

    // Alapból a következő egész óra
    private val _time = MutableLiveData<LocalTime>(
        LocalTime.now().plusHours(1).truncatedTo(ChronoUnit.HOURS)
    )
    val time: LiveData<LocalTime> get() = _time

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> get() = _isLoading

    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> get() = _errorMessage

    // Egyszeri esemény: sikeres mentés után a képernyő visszanavigál, majd törli
    private val _scheduleCreated = MutableLiveData(false)
    val scheduleCreated: LiveData<Boolean> get() = _scheduleCreated

    init {
        loadHabits()
    }

    fun loadHabits() {
        viewModelScope.launch {
            try {
                _habits.value = habitRepository.getHabits()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.toUserMessage("Nem sikerült betölteni a szokásokat")
            }
        }
    }

    fun onHabitSelected(habit: HabitResponse) {
        selectedHabitId = habit.id
    }

    fun onRepeatSelected(option: RepeatOption) {
        _repeatOption.value = option
    }

    fun onDateSelected(date: LocalDate) {
        _date.value = date
    }

    fun onTimeSelected(time: LocalTime) {
        _time.value = time
    }

    fun createSchedule(durationText: String, repeatDaysText: String, notes: String) {
        if (_isLoading.value == true) return

        val habit = selectedHabit
        if (habit == null) {
            _errorMessage.value = "Válassz szokást"
            return
        }
        val duration = durationText.trim().toIntOrNull()
        if (duration == null || duration !in 1..MAX_DURATION_MINUTES) {
            _errorMessage.value = "Az időtartam 1 és $MAX_DURATION_MINUTES perc között legyen"
            return
        }
        val pattern = _repeatOption.value?.pattern
        val repeatDays = repeatDaysText.trim().toIntOrNull()
        if (pattern != null && (repeatDays == null || repeatDays !in 1..MAX_REPEAT_DAYS)) {
            _errorMessage.value = "A napok száma 1 és $MAX_REPEAT_DAYS között legyen"
            return
        }
        val time = _time.value ?: return
        val date = _date.value ?: return
        val start = LocalDateTime.of(date, time)
        if (pattern == null && start.isBefore(LocalDateTime.now())) {
            _errorMessage.value = "A kezdés nem lehet a múltban"
            return
        }
        val note = notes.trim().ifEmpty { null }

        viewModelScope.launch {
            _isLoading.value = true
            try {
                if (pattern == null) {
                    scheduleRepository.createCustomSchedule(
                        CreateCustomScheduleRequest(
                            habitId = habit.id,
                            date = utcDateOf(start),
                            startTime = start,
                            durationMinutes = duration,
                            notes = note
                        )
                    )
                } else {
                    // A backend a mai naptól indul, a start_time-ból csak az órát és a percet veszi át
                    scheduleRepository.createRecurringSchedule(
                        CreateRecurringScheduleRequest(
                            habitId = habit.id,
                            startTime = LocalDateTime.of(LocalDate.now(), time),
                            durationMinutes = duration,
                            repeatPattern = pattern,
                            repeatDays = repeatDays,
                            notes = note
                        )
                    )
                }
                _scheduleCreated.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.toUserMessage("Nem sikerült létrehozni az ütemezést")
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun onScheduleCreatedHandled() {
        _scheduleCreated.value = false
    }

    fun clearError() {
        _errorMessage.value = null
    }

    /**
     * A backend a date-et és a start_time-ot UTC szerint veti össze ("ugyanarra a napra essen"),
     * ezért a dátumot a kezdés UTC-s napjaként küldjük (YYYY-MM-DD).
     */
    private fun utcDateOf(start: LocalDateTime): String =
        start.atZone(ZoneId.systemDefault())
            .withZoneSameInstant(ZoneOffset.UTC)
            .toLocalDate()
            .toString()

    private companion object {
        const val MAX_DURATION_MINUTES = 1440 // egy nap
        const val MAX_REPEAT_DAYS = 365
    }
}
