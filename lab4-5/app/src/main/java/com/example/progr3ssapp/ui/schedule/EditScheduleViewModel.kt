package com.example.progr3ssapp.ui.schedule

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.progr3ssapp.network.models.ProfileDto
import com.example.progr3ssapp.network.models.ScheduleStatus
import com.example.progr3ssapp.network.models.UpdateScheduleRequest
import com.example.progr3ssapp.network.models.UserDto
import com.example.progr3ssapp.network.toUserMessage
import com.example.progr3ssapp.repository.ProfileRepository
import com.example.progr3ssapp.repository.ScheduleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/** Egy meglévő ütemezés időpontjának, időtartamának, státuszának, partnereinek és jegyzetének szerkesztése. */
class EditScheduleViewModel(
    private val scheduleRepository: ScheduleRepository,
    private val profileRepository: ProfileRepository,
    private val scheduleId: Long,
    private val currentUserId: Long
) : ViewModel() {

    // A nap nem szerkeszthető, csak az időpont: a mentésnél ehhez fűzzük hozzá a kezdést
    private var date: LocalDate = LocalDate.now()

    // A szerver nem engedi az utolsó partnert eltávolítani, ezt mentés előtt jelezzük
    private var hadPartnersInitially = false

    // A jegyzet kezdőértéke: csak egyszer töltjük a mezőbe, hogy forgatás ne írja felül a gépelést
    private var initialNotes: String? = null

    private var allUsers: List<UserDto> = emptyList()

    private val _loaded = MutableLiveData(false)
    val loaded: LiveData<Boolean> get() = _loaded

    private val _start = MutableLiveData<LocalTime>()
    val start: LiveData<LocalTime> get() = _start

    private val _durationMinutes = MutableLiveData<Int>()
    val durationMinutes: LiveData<Int> get() = _durationMinutes

    // A befejezés mindig a kezdésből és az időtartamból adódik
    val end: LiveData<LocalTime> = MediatorLiveData<LocalTime>().also { mediator ->
        fun update() {
            val s = _start.value ?: return
            val d = _durationMinutes.value ?: return
            mediator.value = s.plusMinutes(d.toLong())
        }
        mediator.addSource(_start) { update() }
        mediator.addSource(_durationMinutes) { update() }
    }

    private val _status = MutableLiveData(ScheduleStatus.PLANNED)
    val status: LiveData<String> get() = _status

    private val _partners = MutableLiveData<List<UserDto>>(emptyList())
    val partners: LiveData<List<UserDto>> get() = _partners

    // Akiket még hozzá lehet adni: a saját felhasználó és az azonosító nélküliek kiesnek
    private val _candidates = MutableLiveData<List<UserDto>>(emptyList())
    val candidates: LiveData<List<UserDto>> get() = _candidates

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> get() = _isLoading

    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> get() = _errorMessage

    // Egyszeri esemény: a fragment kezelés után visszaállítja, így forgatáskor nem navigál újra
    private val _saved = MutableLiveData(false)
    val saved: LiveData<Boolean> get() = _saved

    // Az init az összes fenti mező után fut, mert a betöltés akár azonnal lefuthat
    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val schedule = scheduleRepository.getSchedule(scheduleId)
                val users = profileRepository.getUsers()
                    .filter { it.id != null && it.id != currentUserId }

                val startDateTime = schedule.startTime
                val startTime = startDateTime?.toLocalTime()
                    ?: LocalTime.now().withSecond(0).withNano(0)
                date = startDateTime?.toLocalDate() ?: LocalDate.now()

                val betweenMinutes = schedule.endTime?.let {
                    startDateTime?.let { s -> Duration.between(s, it).toMinutes().toInt() }
                }
                val duration = schedule.durationMinutes?.takeIf { it > 0 }
                    ?: betweenMinutes?.takeIf { it > 0 }
                    ?: DEFAULT_DURATION

                // Ha egy résztvevő nincs a felhasználólistában, a válasz adataiból építjük fel,
                // különben a mentés csendben kivenné az ütemezésből
                val initialPartners = schedule.participants
                    .filter { it.id != currentUserId }
                    .map { p ->
                        users.firstOrNull { it.id == p.id }
                            ?: UserDto(p.id, p.email, null, ProfileDto(username = p.name))
                    }

                _start.value = startTime
                _durationMinutes.value = duration
                _status.value = schedule.status
                    ?.takeIf { it in STATUSES } ?: ScheduleStatus.PLANNED
                hadPartnersInitially = initialPartners.isNotEmpty()
                initialNotes = schedule.notes.orEmpty()
                allUsers = users
                setPartners(initialPartners)
                _loaded.value = true
            } catch (e: CancellationException) {
                throw e // a ViewModel megszűnésekor nem hiba
            } catch (e: Exception) {
                _errorMessage.value = e.toUserMessage("Nem sikerült betölteni az ütemezést")
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun setPartners(list: List<UserDto>) {
        _partners.value = list
        val chosenIds = list.mapNotNull { it.id }.toSet()
        _candidates.value = allUsers.filter { it.id !in chosenIds }
    }

    /** A jegyzet kezdőértéke egyszer adható ki, utána null. */
    fun consumeInitialNotes(): String? {
        val notes = initialNotes
        initialNotes = null
        return notes
    }

    fun onStartChanged(time: LocalTime) {
        // Az időtartam marad, a befejezés tolódik
        if (_start.value != time) _start.value = time
    }

    /** A mezőbe írt időtartam; érvénytelen szövegnél a régi érték marad, a mentés úgyis ellenőriz. */
    fun onDurationChanged(text: String) {
        val minutes = text.trim().toIntOrNull() ?: return
        if (minutes !in MIN_DURATION..MAX_DURATION) return
        if (_durationMinutes.value != minutes) _durationMinutes.value = minutes
    }

    fun onEndChanged(time: LocalTime) {
        val start = _start.value ?: return
        val minutes = Duration.between(start, time).toMinutes().toInt()
        if (minutes <= 0) {
            _errorMessage.value = "A befejezés a kezdés után legyen"
            return
        }
        if (_durationMinutes.value != minutes) _durationMinutes.value = minutes
    }

    fun onStatusChanged(status: String) {
        if (_status.value != status) _status.value = status
    }

    fun addPartner(user: UserDto) {
        val current = _partners.value.orEmpty()
        // Ugyanazt a felhasználót ne lehessen kétszer felvenni
        if (user.id == null || current.any { it.id == user.id }) return
        setPartners(current + user)
    }

    fun removePartner(user: UserDto) {
        setPartners(_partners.value.orEmpty().filter { it.id != user.id })
    }

    fun save(durationText: String, notes: String) {
        if (_isLoading.value == true || _loaded.value != true) return
        val duration = durationText.trim().toIntOrNull()
        if (duration == null || duration !in MIN_DURATION..MAX_DURATION) {
            _errorMessage.value = "Az időtartam 1 és 1440 perc között legyen"
            return
        }
        val partners = _partners.value.orEmpty()
        if (hadPartnersInitially && partners.isEmpty()) {
            _errorMessage.value =
                "Legalább egy partnernek maradnia kell (a szerver nem engedi mindet eltávolítani)"
            return
        }
        val start = _start.value ?: return
        val startDateTime = date.atTime(start)

        viewModelScope.launch {
            _isLoading.value = true
            try {
                scheduleRepository.updateSchedule(
                    scheduleId,
                    UpdateScheduleRequest(
                        startTime = startDateTime,
                        endTime = startDateTime.plusMinutes(duration.toLong()),
                        durationMinutes = duration,
                        status = _status.value,
                        // A szerver az üres/hiányzó listát figyelmen kívül hagyja, ezért null
                        participantIds = partners.mapNotNull { it.id }.ifEmpty { null },
                        // A null kimarad a JSON-ból, ezért a törlés is üres szöveggel megy
                        notes = notes
                    )
                )
                _errorMessage.value = null
                _saved.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.toUserMessage("Nem sikerült menteni az ütemezést")
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun onSavedHandled() {
        _saved.value = false
    }

    private companion object {
        const val DEFAULT_DURATION = 30
        const val MIN_DURATION = 1
        const val MAX_DURATION = 1440
        val STATUSES = setOf(ScheduleStatus.PLANNED, ScheduleStatus.COMPLETED, ScheduleStatus.SKIPPED)
    }
}
