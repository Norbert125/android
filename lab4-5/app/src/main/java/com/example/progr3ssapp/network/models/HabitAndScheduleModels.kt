// A fájl minden LocalDateTime mezőjét a LocalDateTimeAdapter (de)szerializálja
@file:UseSerializers(LocalDateTimeAdapter::class)

package com.example.progr3ssapp.network.models

import com.example.progr3ssapp.utils.LocalDateTimeAdapter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDateTime

/** GET /habit/categories egy eleme, pl. {"id":6,"name":"Running","iconUrl":"/icons/run.svg"}. */
@Serializable
data class HabitCategory(
    val id: Long,
    val name: String,
    val iconUrl: String? = null
)

@Serializable
data class HabitResponse(
    val id: Long,
    val name: String,
    val description: String? = null,
    val category: HabitCategory? = null,
    val goal: String? = null,
    @SerialName("created_at") val createdAt: LocalDateTime? = null,
    @SerialName("updated_at") val updatedAt: LocalDateTime? = null
)

/** Új szokás (POST /habit). */
@Serializable
data class CreateHabitRequest(
    val name: String,
    val description: String? = null,
    val categoryId: Long,
    val goal: String
)

/** Egy ütemezett alkalom (GET /schedule/day és a létrehozó végpontok válasza). */
@Serializable
data class ScheduleResponse(
    val id: Long,
    @SerialName("start_time") val startTime: LocalDateTime? = null,
    @SerialName("end_time") val endTime: LocalDateTime? = null,
    val status: String? = null, // Planned, Completed, Skipped
    val date: String? = null,
    @SerialName("is_custom") val isCustom: Boolean = false,
    @SerialName("created_at") val createdAt: LocalDateTime? = null,
    @SerialName("updated_at") val updatedAt: LocalDateTime? = null,
    val type: String? = null, // custom, recurring
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    val notes: String? = null,
    val participants: List<ParticipantDto> = emptyList(),
    val habit: HabitResponse? = null,
    val progress: List<ProgressResponseDto> = emptyList(),
    @SerialName("is_participant_only") val isParticipantOnly: Boolean = false
)

/** A backend valódi progress formátuma (a labor mintája ettől eltér). */
@Serializable
data class ProgressResponseDto(
    val id: Long,
    val scheduleId: Long? = null,
    val date: String? = null,
    @SerialName("logged_time") val loggedTime: Int? = null,
    val notes: String? = null,
    @SerialName("is_completed") val isCompleted: Boolean = false,
    @SerialName("created_at") val createdAt: LocalDateTime? = null,
    @SerialName("updated_at") val updatedAt: LocalDateTime? = null
)

@Serializable
data class ParticipantDto(
    val id: Long,
    val name: String? = null,
    val email: String? = null,
    @SerialName("profile_image") val profileImage: String? = null
)

/** A backend által elfogadott ismétlődési minták (weekly/monthly nincs, azt 400-zal elutasítja). */
@Serializable
enum class RepeatPattern {
    @SerialName("none") NONE,
    @SerialName("daily") DAILY,
    @SerialName("weekdays") WEEKDAYS,
    @SerialName("weekends") WEEKENDS
}

/**
 * Ismétlődő ütemezés (POST /schedule/recurring). A backend a mai naptól kezdve repeatDays napon át
 * hozza létre az alkalmakat, a start_time-ból csak az órát és a percet veszi át.
 */
@Serializable
data class CreateRecurringScheduleRequest(
    val habitId: Long,
    @SerialName("start_time") val startTime: LocalDateTime,
    @SerialName("end_time") val endTime: LocalDateTime? = null,
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    val repeatPattern: RepeatPattern,
    val repeatDays: Int? = null,
    @SerialName("is_custom") val isCustom: Boolean = true,
    val participantIds: List<Long> = emptyList(),
    val notes: String? = null
)

/**
 * Egyszeri ütemezés (POST /schedule/custom). A backend ellenőrzi, hogy a date és a start_time
 * ugyanarra a (UTC) napra essen.
 */
@Serializable
data class CreateCustomScheduleRequest(
    val habitId: Long,
    val date: String, // YYYY-MM-DD
    @SerialName("start_time") val startTime: LocalDateTime,
    @SerialName("end_time") val endTime: LocalDateTime? = null,
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    @SerialName("is_custom") val isCustom: Boolean = true,
    val participantIds: List<Long> = emptyList(),
    val notes: String? = null
)

/** Ütemezés módosítása (PATCH /schedule/{id}); csak a megadott mezők változnak. */
@Serializable
data class UpdateScheduleRequest(
    @SerialName("start_time") val startTime: LocalDateTime? = null,
    @SerialName("end_time") val endTime: LocalDateTime? = null,
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    val status: String? = null,
    val participantIds: List<Long>? = null,
    val notes: String? = null
)

/** Heti napokra ismétlődő ütemezés (POST /schedule/recurring/weekdays). */
@Serializable
data class CreateWeekdayScheduleRequest(
    val habitId: Long,
    @SerialName("start_time") val startTime: LocalDateTime,
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    val daysOfWeek: List<Int>,
    val numberOfWeeks: Int,
    val notes: String? = null
)

/** Haladás rögzítése egy ütemezett alkalomhoz (POST /progress). */
@Serializable
data class CreateProgressRequest(
    val scheduleId: Long,
    val date: String, // YYYY-MM-DD
    @SerialName("logged_time") val loggedTime: Int? = null,
    val notes: String? = null,
    @SerialName("is_completed") val isCompleted: Boolean? = null
)

/** Az ütemezés státuszának értékei, ahogy a backend várja. */
object ScheduleStatus {
    const val PLANNED = "Planned"
    const val COMPLETED = "Completed"
    const val SKIPPED = "Skipped"
}
