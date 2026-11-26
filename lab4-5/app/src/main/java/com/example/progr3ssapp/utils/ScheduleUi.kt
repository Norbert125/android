package com.example.progr3ssapp.utils

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.progr3ssapp.R
import com.example.progr3ssapp.network.models.HabitCategory
import com.example.progr3ssapp.network.models.ScheduleStatus
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** A backend iconUrl-je (pl. "/icons/run.svg") alapján a hozzá tartozó helyi ikon. */
@DrawableRes
fun categoryIconRes(category: HabitCategory?): Int =
    when (category?.iconUrl?.substringAfterLast('/')) {
        "gym.svg" -> R.drawable.ic_gym
        "read.svg" -> R.drawable.ic_read
        "code.svg" -> R.drawable.ic_code
        "water.svg" -> R.drawable.ic_water
        "write.svg" -> R.drawable.ic_write
        "run.svg" -> R.drawable.ic_run
        else -> R.drawable.ic_other
    }

/** "10:00 – 10:30"; kezdés nélkül null. */
fun formatTimeRange(start: LocalDateTime?, end: LocalDateTime?, durationMinutes: Int?): String? {
    if (start == null) return null
    // Ha nincs end_time, a kezdésből és az időtartamból számoljuk
    val endTime = end ?: durationMinutes?.let { start.plusMinutes(it.toLong()) }
    val startText = start.format(TIME_FORMAT)
    return if (endTime != null) "$startText – ${endTime.format(TIME_FORMAT)}" else startText
}

@DrawableRes
fun statusIconRes(status: String?): Int =
    when (status) {
        ScheduleStatus.COMPLETED -> R.drawable.ic_status_completed
        ScheduleStatus.SKIPPED -> R.drawable.ic_status_skipped
        else -> R.drawable.ic_status_planned
    }

@StringRes
fun statusLabelRes(status: String?): Int =
    when (status) {
        ScheduleStatus.COMPLETED -> R.string.status_completed
        ScheduleStatus.SKIPPED -> R.string.status_skipped
        else -> R.string.status_planned
    }
