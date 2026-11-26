package com.example.progr3ssapp.ui.schedule

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.example.progr3ssapp.R
import com.example.progr3ssapp.databinding.FragmentEditScheduleBinding
import com.example.progr3ssapp.network.models.ScheduleStatus
import com.example.progr3ssapp.network.models.UserDto
import com.example.progr3ssapp.repository.ProfileRepository
import com.example.progr3ssapp.repository.ScheduleRepository
import com.example.progr3ssapp.utils.SessionManager
import com.google.android.material.chip.Chip
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Az EditScheduleViewModel-nek paraméterek kellenek, ezért saját factory hozza létre. */
class EditScheduleViewModelFactory(
    private val context: Context,
    private val scheduleId: Long
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(EditScheduleViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return EditScheduleViewModel(
                ScheduleRepository(context),
                ProfileRepository(context),
                scheduleId,
                SessionManager.getInstance(context).userId
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

/** Egy meglévő ütemezés szerkesztése: időpont, időtartam, státusz, partnerek, jegyzet. */
class EditScheduleFragment : Fragment() {

    private var _binding: FragmentEditScheduleBinding? = null

    // Csak onCreateView és onDestroyView között érvényes
    private val binding get() = _binding!!

    private val viewModel: EditScheduleViewModel by viewModels {
        EditScheduleViewModelFactory(
            requireContext().applicationContext,
            arguments?.getLong(ARG_SCHEDULE_ID) ?: 0L
        )
    }

    /** A partnerválasztó listaeleme: a szűrés és a megjelenítés a toString()-et használja. */
    private class PartnerOption(val user: UserDto, val label: String) {
        override fun toString() = label
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEditScheduleBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.etStart.setOnClickListener { showTimePicker(TAG_START_PICKER) }
        binding.etEnd.setOnClickListener { showTimePicker(TAG_END_PICKER) }

        // Forgatás után a választó dialógus magától visszaáll, de a figyelője elveszik
        (childFragmentManager.findFragmentByTag(TAG_START_PICKER) as? MaterialTimePicker)
            ?.let { listenToTimePicker(it, isStart = true) }
        (childFragmentManager.findFragmentByTag(TAG_END_PICKER) as? MaterialTimePicker)
            ?.let { listenToTimePicker(it, isStart = false) }

        binding.etDuration.doAfterTextChanged { viewModel.onDurationChanged(it?.toString().orEmpty()) }

        binding.toggleStatus.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) viewModel.onStatusChanged(statusForButton(checkedId))
        }

        binding.actvPartner.setOnItemClickListener { parent, _, position, _ ->
            val option = parent.getItemAtPosition(position) as PartnerOption
            viewModel.addPartner(option.user)
            binding.actvPartner.setText("", false)
        }

        binding.btnSave.setOnClickListener {
            viewModel.save(
                durationText = binding.etDuration.text?.toString().orEmpty(),
                notes = binding.etNotes.text?.toString().orEmpty()
            )
        }

        setupObservers()
    }

    private fun setupObservers() {
        viewModel.start.observe(viewLifecycleOwner) { time ->
            binding.etStart.setText(time.format(TIME_FORMAT))
        }

        viewModel.end.observe(viewLifecycleOwner) { time ->
            binding.etEnd.setText(time.format(TIME_FORMAT))
        }

        viewModel.durationMinutes.observe(viewLifecycleOwner) { minutes ->
            // Csak eltérésnél írjuk át, hogy gépelés közben ne ugorjon a kurzor
            if (binding.etDuration.text?.toString()?.trim() != minutes.toString()) {
                binding.etDuration.setText(minutes.toString())
            }
        }

        viewModel.status.observe(viewLifecycleOwner) { status ->
            binding.toggleStatus.check(buttonForStatus(status))
        }

        viewModel.loaded.observe(viewLifecycleOwner) { loaded ->
            // A jegyzetet csak az első betöltéskor töltjük be, forgatáskor a mező maga megőrzi
            if (loaded) viewModel.consumeInitialNotes()?.let { binding.etNotes.setText(it) }
            updateEnabledState()
        }

        viewModel.candidates.observe(viewLifecycleOwner) { users ->
            val options = users.map { PartnerOption(it, userLabel(it)) }
            binding.actvPartner.setAdapter(
                ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, options)
            )
        }

        viewModel.partners.observe(viewLifecycleOwner) { partners ->
            binding.cgPartners.removeAllViews()
            partners.forEach { user ->
                val chip = Chip(requireContext()).apply {
                    text = userLabel(user)
                    isCloseIconVisible = true
                    setOnCloseIconClickListener { viewModel.removePartner(user) }
                }
                binding.cgPartners.addView(chip)
            }
            binding.cgPartners.isVisible = partners.isNotEmpty()
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            updateEnabledState()
            binding.btnSave.text = if (isLoading) null else getString(R.string.edit_schedule_btn_save)
            binding.progressSave.isVisible = isLoading
        }

        viewModel.errorMessage.observe(viewLifecycleOwner) { message ->
            if (message != null) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                viewModel.clearError()
            }
        }

        viewModel.saved.observe(viewLifecycleOwner) { saved ->
            if (saved) {
                // Előbb visszaállítjuk, hogy forgatás után ne navigáljon újra
                viewModel.onSavedHandled()
                Toast.makeText(requireContext(), R.string.edit_schedule_saved, Toast.LENGTH_SHORT).show()
                findNavController().navigateUp()
            }
        }
    }

    /** Betöltés és mentés közben (és amíg nincs adat) minden le van tiltva, így nem küldhető el kétszer. */
    private fun updateEnabledState() {
        val enabled = viewModel.isLoading.value != true && viewModel.loaded.value == true
        listOf(
            binding.tilStart, binding.tilEnd, binding.tilDuration,
            binding.tilPartner, binding.tilNotes
        ).forEach { it.isEnabled = enabled }
        for (i in 0 until binding.toggleStatus.childCount) {
            binding.toggleStatus.getChildAt(i).isEnabled = enabled
        }
        binding.btnSave.isEnabled = enabled
    }

    private fun showTimePicker(tag: String) {
        // Gyors dupla koppintásra se nyíljon meg kétszer
        if (childFragmentManager.findFragmentByTag(tag) != null) return

        val isStart = tag == TAG_START_PICKER
        val time = (if (isStart) viewModel.start.value else viewModel.end.value) ?: LocalTime.now()
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(time.hour)
            .setMinute(time.minute)
            .setTitleText(
                if (isStart) R.string.edit_schedule_picker_start else R.string.edit_schedule_picker_end
            )
            .build()
        listenToTimePicker(picker, isStart)
        picker.show(childFragmentManager, tag)
    }

    private fun listenToTimePicker(picker: MaterialTimePicker, isStart: Boolean) {
        picker.addOnPositiveButtonClickListener {
            val time = LocalTime.of(picker.hour, picker.minute)
            if (isStart) viewModel.onStartChanged(time) else viewModel.onEndChanged(time)
        }
    }

    private fun statusForButton(buttonId: Int): String = when (buttonId) {
        R.id.btnStatusSkipped -> ScheduleStatus.SKIPPED
        R.id.btnStatusCompleted -> ScheduleStatus.COMPLETED
        else -> ScheduleStatus.PLANNED
    }

    private fun buttonForStatus(status: String): Int = when (status) {
        ScheduleStatus.SKIPPED -> R.id.btnStatusSkipped
        ScheduleStatus.COMPLETED -> R.id.btnStatusCompleted
        else -> R.id.btnStatusPlanned
    }

    /** "felhasználónév (email)"; ha valamelyik hiányzik, csak a másik, végső esetben általános szöveg. */
    private fun userLabel(user: UserDto): String {
        val username = user.profile?.username?.takeIf { it.isNotBlank() }
        val email = user.email?.takeIf { it.isNotBlank() }
        return when {
            username != null && email != null -> "$username ($email)"
            else -> username ?: email ?: getString(R.string.edit_schedule_partner_fallback)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        /** A nav_graph.xml argumentumának neve: a szerkesztett ütemezés azonosítója. */
        const val ARG_SCHEDULE_ID = "scheduleId"

        private const val TAG_START_PICKER = "edit_start_picker"
        private const val TAG_END_PICKER = "edit_end_picker"

        private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}
