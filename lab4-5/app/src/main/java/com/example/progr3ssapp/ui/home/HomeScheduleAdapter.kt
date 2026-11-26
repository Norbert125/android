package com.example.progr3ssapp.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.progr3ssapp.R
import com.example.progr3ssapp.databinding.ItemHomeScheduleBinding
import com.example.progr3ssapp.network.models.ScheduleResponse
import com.example.progr3ssapp.utils.categoryIconRes
import com.example.progr3ssapp.utils.formatTimeRange
import com.example.progr3ssapp.utils.statusIconRes
import com.example.progr3ssapp.utils.statusLabelRes

class HomeScheduleAdapter(private val onItemClick: (ScheduleResponse) -> Unit) :
    ListAdapter<ScheduleResponse, HomeScheduleAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemHomeScheduleBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding, onItemClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        holder.bind(item)
    }

    class ViewHolder(
        private val binding: ItemHomeScheduleBinding,
        private val onItemClick: (ScheduleResponse) -> Unit
    ) :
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
            val time = formatTimeRange(item.startTime, item.endTime, item.durationMinutes) ?: context.getString(R.string.schedule_time_unknown)
            val categoryName = habit?.category?.name
            binding.tvTime.text = if (categoryName != null) {
                context.getString(R.string.schedule_time_category, time, categoryName)
            } else {
                time
            }

            binding.ivIcon.setImageResource(categoryIconRes(habit?.category))

            binding.ivStatus.setImageResource(statusIconRes(item.status))
            binding.ivStatus.contentDescription = context.getString(statusLabelRes(item.status))

            binding.root.setOnClickListener { onItemClick(item) }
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
}
