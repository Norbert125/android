package com.example.progr3ssapp.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.progr3ssapp.R
import com.example.progr3ssapp.databinding.ItemHomeScheduleBinding
import com.example.progr3ssapp.network.models.HabitCategory
import com.example.progr3ssapp.network.models.ScheduleResponse
import java.time.format.DateTimeFormatter

class HomeScheduleAdapter :
    ListAdapter<ScheduleResponse, HomeScheduleAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemHomeScheduleBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        holder.bind(item)
    }

    class ViewHolder(private val binding: ItemHomeScheduleBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ScheduleResponse) {
            val context = binding.root.context
            val habit = item.habit

            binding.tvTitle.text = habit?.name ?: context.getString(R.string.unknown_habit)

            // A leírás és a megjegyzés csak akkor látszik, ha van
            binding.tvDescription.text = habit?.description
            binding.tvDescription.isVisible = !habit?.description.isNullOrBlank()
            binding.tvNotes.text = item.notes
            binding.tvNotes.isVisible = !item.notes.isNullOrBlank()

            // Idő: "10:00 – 10:30", mellette a kategória neve
            val time = formatTime(item) ?: context.getString(R.string.schedule_time_unknown)
            val categoryName = habit?.category?.name
            binding.tvTime.text = if (categoryName != null) {
                context.getString(R.string.schedule_time_category, time, categoryName)
            } else {
                time
            }

            binding.ivIcon.setImageResource(iconFor(habit?.category))
        }

        private fun formatTime(item: ScheduleResponse): String? {
            val start = item.startTime ?: return null
            // Ha nincs end_time, a kezdésből és az időtartamból számoljuk
            val end = item.endTime ?: item.durationMinutes?.let { start.plusMinutes(it.toLong()) }
            val startText = start.format(TIME_FORMAT)
            return if (end != null) {
                binding.root.context.getString(
                    R.string.schedule_time_range, startText, end.format(TIME_FORMAT)
                )
            } else {
                startText
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<ScheduleResponse>() {
        override fun areItemsTheSame(oldItem: ScheduleResponse, newItem: ScheduleResponse): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: ScheduleResponse, newItem: ScheduleResponse): Boolean {
            return oldItem == newItem
        }
    }

    companion object {
        private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        /** A backend iconUrl-je (pl. "/icons/run.svg") alapján a hozzá tartozó helyi ikon. */
        @DrawableRes
        fun iconFor(category: HabitCategory?): Int =
            when (category?.iconUrl?.substringAfterLast('/')) {
                "gym.svg" -> R.drawable.ic_gym
                "read.svg" -> R.drawable.ic_read
                "code.svg" -> R.drawable.ic_code
                "water.svg" -> R.drawable.ic_water
                "write.svg" -> R.drawable.ic_write
                "run.svg" -> R.drawable.ic_run
                else -> R.drawable.ic_other
            }
    }
}
