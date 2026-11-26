package com.example.progr3ssapp.ui.schedule

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.progr3ssapp.R
import com.example.progr3ssapp.databinding.FragmentCreateScheduleBinding
import com.example.progr3ssapp.repository.HabitRepository
import com.example.progr3ssapp.repository.ScheduleRepository
import com.example.progr3ssapp.ui.habit.AddHabitFragment
import com.example.progr3ssapp.ui.navigateSafely
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.chip.Chip
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class CreateScheduleViewModelFactory(
    private val context: Context,
    private val habitId: Long
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CreateScheduleViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return CreateScheduleViewModel(
                HabitRepository(context),
                ScheduleRepository(context),
                habitId
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

/** Egy szokás beütemezése egyszeri vagy ismétlődő alkalmakra. */
class CreateScheduleFragment : Fragment() {

    private var _binding: FragmentCreateScheduleBinding? = null

    // Csak onCreateView és onDestroyView között érvényes
    private val binding get() = _binding!!

    private val viewModel: CreateScheduleViewModel by viewModels {
        CreateScheduleViewModelFactory(
            requireContext().applicationContext,
            arguments?.getLong(ARG_HABIT_ID, NO_HABIT) ?: NO_HABIT
        )
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCreateScheduleBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Ismétlődés lista (fix elemek)
        val repeatOptions = RepeatOption.entries
        binding.actvRepeat.setSimpleItems(repeatOptions.map { getString(it.label) }.toTypedArray())
        binding.actvRepeat.setOnItemClickListener { _, _, position, _ ->
            viewModel.onRepeatSelected(repeatOptions[position])
        }

        binding.etDate.setOnClickListener { showDatePicker() }
        binding.etTime.setOnClickListener { showTimePicker() }

        // Forgatás után a választó dialógus magától visszaáll, de a figyelője elveszik
        @Suppress("UNCHECKED_CAST")
        val restoredDatePicker =
            childFragmentManager.findFragmentByTag(TAG_DATE_PICKER) as? MaterialDatePicker<Long>
        restoredDatePicker?.let(::listenToDatePicker)
        val restoredTimePicker =
            childFragmentManager.findFragmentByTag(TAG_TIME_PICKER) as? MaterialTimePicker
        restoredTimePicker?.let(::listenToTimePicker)

        binding.btnNewHabit.setOnClickListener {
            navigateSafely(R.id.action_createScheduleFragment_to_addHabitFragment)
        }
        binding.btnCancel.setOnClickListener { findNavController().navigateUp() }

        binding.btnSaveSchedule.setOnClickListener {
            viewModel.createSchedule(
                durationText = binding.etDuration.text?.toString().orEmpty(),
                repeatDaysText = binding.etRepeatDays.text?.toString().orEmpty(),
                notes = binding.etNotes.text?.toString().orEmpty(),
                selectedDays = selectedDays(),
                weeksText = binding.etWeeks.text?.toString().orEmpty()
            )
        }

        setupObservers()
    }

    /** A bejelölt napok chipjeinek tag-je (backend napszám: H-Szo 1-6, vasárnap 0). */
    private fun selectedDays(): List<Int> =
        binding.cgDays.checkedChipIds.mapNotNull { id ->
            binding.cgDays.findViewById<Chip>(id)?.tag?.toString()?.toIntOrNull()
        }

    private fun setupObservers() {
        // Az AddHabit képernyő ezen keresztül adja vissza az új szokás azonosítóját
        findNavController().currentBackStackEntry?.savedStateHandle
            ?.getLiveData<Long>(AddHabitFragment.NEW_HABIT_ID_KEY)
            ?.observe(viewLifecycleOwner) { habitId ->
                if (habitId != null) {
                    findNavController().currentBackStackEntry?.savedStateHandle
                        ?.remove<Long>(AddHabitFragment.NEW_HABIT_ID_KEY)
                    viewModel.reloadHabits(habitId)
                }
            }

        viewModel.habits.observe(viewLifecycleOwner) { habits ->
            binding.actvHabit.setSimpleItems(habits.map { it.name }.toTypedArray())
            binding.actvHabit.setOnItemClickListener { _, _, position, _ ->
                viewModel.onHabitSelected(habits[position])
            }
            viewModel.selectedHabit?.let { binding.actvHabit.setText(it.name, false) }
            binding.tilHabit.helperText =
                if (habits.isEmpty()) getString(R.string.no_habits_yet) else null
        }

        viewModel.repeatOption.observe(viewLifecycleOwner) { option ->
            binding.actvRepeat.setText(getString(option.label), false)
            // Egyszerinél dátum kell, ismétlődőnél a napok száma (az mindig a mai naptól indul),
            // egyéni napoknál a hét napjai és a hetek száma
            val isOnce = option == RepeatOption.ONCE
            val isCustomDays = option == RepeatOption.CUSTOM_DAYS
            binding.tilDate.isVisible = isOnce
            binding.tilRepeatDays.isVisible = !isOnce && !isCustomDays
            binding.cgDays.isVisible = isCustomDays
            binding.tilWeeks.isVisible = isCustomDays
        }

        viewModel.date.observe(viewLifecycleOwner) { date ->
            binding.etDate.setText(date.format(DATE_FORMAT))
        }

        viewModel.time.observe(viewLifecycleOwner) { time ->
            binding.etTime.setText(time.format(TIME_FORMAT))
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            // Töltés közben minden le van tiltva, így nem lehet kétszer elküldeni
            listOf(
                binding.tilHabit, binding.tilRepeat, binding.tilDate, binding.tilTime,
                binding.tilDuration, binding.tilRepeatDays, binding.tilWeeks, binding.tilNotes
            ).forEach { it.isEnabled = !isLoading }
            binding.btnNewHabit.isEnabled = !isLoading
            for (i in 0 until binding.cgDays.childCount) binding.cgDays.getChildAt(i).isEnabled = !isLoading
            binding.btnSaveSchedule.isEnabled = !isLoading
            binding.btnSaveSchedule.text =
                if (isLoading) null else getString(R.string.btn_save_schedule)
            binding.progressSaveSchedule.isVisible = isLoading
        }

        viewModel.errorMessage.observe(viewLifecycleOwner) { message ->
            if (message != null) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                viewModel.clearError()
            }
        }

        viewModel.scheduleCreated.observe(viewLifecycleOwner) { created ->
            if (created) {
                viewModel.onScheduleCreatedHandled()
                Toast.makeText(requireContext(), R.string.schedule_created, Toast.LENGTH_SHORT).show()
                navigateSafely(R.id.action_createScheduleFragment_to_homeFragment)
            }
        }
    }

    private fun showDatePicker() {
        // Gyors dupla koppintásra se nyíljon meg kétszer
        if (childFragmentManager.findFragmentByTag(TAG_DATE_PICKER) != null) return

        // A MaterialDatePicker a nap UTC éjfelét használja (ezredmásodpercben)
        val selection = (viewModel.date.value ?: LocalDate.now())
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.hint_schedule_date)
            .setSelection(selection)
            .setCalendarConstraints(
                // Múltbeli napra nem lehet ütemezni
                CalendarConstraints.Builder()
                    .setValidator(DateValidatorPointForward.now())
                    .build()
            )
            .build()
        listenToDatePicker(picker)
        picker.show(childFragmentManager, TAG_DATE_PICKER)
    }

    private fun listenToDatePicker(picker: MaterialDatePicker<Long>) {
        picker.addOnPositiveButtonClickListener { millis ->
            viewModel.onDateSelected(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
        }
    }

    private fun showTimePicker() {
        if (childFragmentManager.findFragmentByTag(TAG_TIME_PICKER) != null) return

        val time = viewModel.time.value ?: LocalTime.now()
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(time.hour)
            .setMinute(time.minute)
            .setTitleText(R.string.hint_schedule_time)
            .build()
        listenToTimePicker(picker)
        picker.show(childFragmentManager, TAG_TIME_PICKER)
    }

    private fun listenToTimePicker(picker: MaterialTimePicker) {
        picker.addOnPositiveButtonClickListener {
            viewModel.onTimeSelected(LocalTime.of(picker.hour, picker.minute))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        /** A nav_graph.xml argumentumának neve: az előre kiválasztott szokás azonosítója. */
        const val ARG_HABIT_ID = "habitId"
        private const val NO_HABIT = -1L

        private const val TAG_DATE_PICKER = "date_picker"
        private const val TAG_TIME_PICKER = "time_picker"

        private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}
