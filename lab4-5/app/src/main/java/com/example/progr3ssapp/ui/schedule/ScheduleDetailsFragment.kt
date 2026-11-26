package com.example.progr3ssapp.ui.schedule

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.core.view.MenuProvider
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.example.progr3ssapp.R
import com.example.progr3ssapp.databinding.DialogAddProgressBinding
import com.example.progr3ssapp.databinding.FragmentScheduleDetailsBinding
import com.example.progr3ssapp.databinding.ItemProgressEntryBinding
import com.example.progr3ssapp.network.models.ScheduleResponse
import com.example.progr3ssapp.repository.ScheduleRepository
import com.example.progr3ssapp.ui.navigateSafely
import com.example.progr3ssapp.utils.categoryIconRes
import com.example.progr3ssapp.utils.formatTimeRange
import com.example.progr3ssapp.utils.statusIconRes
import com.example.progr3ssapp.utils.statusLabelRes
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.time.format.DateTimeFormatter

/** A ViewModel-nek az ütemezés azonosítója is kell, ezért saját factory hozza létre. */
class ScheduleDetailsViewModelFactory(
    private val context: Context,
    private val scheduleId: Long
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ScheduleDetailsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ScheduleDetailsViewModel(ScheduleRepository(context), scheduleId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

class ScheduleDetailsFragment : Fragment() {

    private var _binding: FragmentScheduleDetailsBinding? = null

    // Csak onCreateView és onDestroyView között érvényes
    private val binding get() = _binding!!

    private val scheduleId: Long by lazy { requireArguments().getLong("scheduleId") }

    // Application context: a ViewModel túléli az Activity-t, nem tarthat rá hivatkozást
    private val viewModel: ScheduleDetailsViewModel by viewModels {
        ScheduleDetailsViewModelFactory(requireContext().applicationContext, scheduleId)
    }

    private var editingNotes = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentScheduleDetailsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUi()
        setupMenu()
        setupObservers()
        // Minden megjelenéskor friss adat (pl. a szerkesztő képernyőről visszatérve)
        viewModel.load()
    }

    private fun setupUi() {
        binding.btnEditNotes.setOnClickListener {
            setNotesEditing(true)
            binding.etNotesEdit.setText(viewModel.schedule.value?.notes.orEmpty())
        }
        binding.btnCancelNotes.setOnClickListener { setNotesEditing(false) }
        binding.btnSaveNotes.setOnClickListener {
            // Üres szöveg is megy: így törölhető a jegyzet
            viewModel.saveNotes(binding.etNotesEdit.text?.toString().orEmpty().trim())
        }
        binding.btnAddProgress.setOnClickListener { showAddProgressDialog() }
    }

    private fun setNotesEditing(editing: Boolean) {
        editingNotes = editing
        val schedule = viewModel.schedule.value
        val canEdit = schedule != null && !schedule.isParticipantOnly
        binding.tvNotes.isVisible = !editing
        binding.btnEditNotes.isVisible = !editing && canEdit
        binding.tilNotesEdit.isVisible = editing
        binding.layoutNotesButtons.isVisible = editing
    }

    private fun setupMenu() {
        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.schedule_details_menu, menu)
            }

            override fun onPrepareMenu(menu: Menu) {
                // Betöltés előtt, illetve résztvevőként (nem tulajdonosként) nincs szerkesztés/törlés
                val schedule = viewModel.schedule.value
                val visible = schedule != null && !schedule.isParticipantOnly
                menu.findItem(R.id.action_edit_schedule)?.isVisible = visible
                menu.findItem(R.id.action_delete_schedule)?.isVisible = visible
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean = when (menuItem.itemId) {
                R.id.action_edit_schedule -> {
                    navigateSafely(
                        R.id.action_scheduleDetailsFragment_to_editScheduleFragment,
                        bundleOf("scheduleId" to scheduleId)
                    )
                    true
                }
                R.id.action_delete_schedule -> {
                    showDeleteDialog()
                    true
                }
                else -> false
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)
    }

    private fun setupObservers() {
        viewModel.schedule.observe(viewLifecycleOwner) { schedule ->
            if (schedule != null) {
                render(schedule)
                // A menü láthatósága a betöltött adattól függ
                requireActivity().invalidateMenu()
            }
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.progressLoading.isVisible = isLoading && viewModel.schedule.value == null
            // Mentés közben ne lehessen duplán elküldeni
            binding.btnSaveNotes.isEnabled = !isLoading
            binding.btnAddProgress.isEnabled = !isLoading
        }

        viewModel.errorMessage.observe(viewLifecycleOwner) { message ->
            if (message != null) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                viewModel.clearError()
            }
        }

        viewModel.notesSaved.observe(viewLifecycleOwner) { saved ->
            if (saved) {
                setNotesEditing(false)
                viewModel.clearNotesSaved()
            }
        }

        viewModel.deleted.observe(viewLifecycleOwner) { deleted ->
            if (deleted) {
                Toast.makeText(requireContext(), R.string.details_deleted, Toast.LENGTH_SHORT).show()
                findNavController().navigateUp()
            }
        }
    }

    private fun render(schedule: ScheduleResponse) {
        val context = requireContext()
        val habit = schedule.habit
        val ownerView = !schedule.isParticipantOnly

        binding.scrollContent.isVisible = true

        // Fejléc
        binding.ivHabitIcon.setImageResource(categoryIconRes(habit?.category))
        binding.tvHabitName.text = habit?.name ?: getString(R.string.unknown_habit)
        binding.tvTimeRange.text = formatTimeRange(schedule.startTime, schedule.endTime, schedule.durationMinutes)
            ?: getString(R.string.schedule_time_unknown)
        binding.ivStatus.setImageResource(statusIconRes(schedule.status))
        binding.tvStatus.setText(statusLabelRes(schedule.status))

        // Információs sorok: érték nélkül rejtve
        showRow(
            binding.rowDuration, binding.tvDuration,
            schedule.durationMinutes?.let { getString(R.string.details_duration_value, it) }
        )
        showRow(
            binding.rowRepeat, binding.tvRepeat,
            when (schedule.type) {
                null -> null
                "custom" -> getString(R.string.details_repeat_once)
                else -> getString(R.string.details_repeat_recurring)
            }
        )
        // A partnerek a nem tulajdonos számára rejtve maradnak
        showRow(
            binding.rowPartners, binding.tvPartners,
            if (ownerView) {
                schedule.participants.mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } }
                    .joinToString(", ").ifEmpty { null }
            } else null
        )
        showRow(binding.rowDescription, binding.tvDescription, habit?.description?.takeIf { it.isNotBlank() })
        showRow(binding.rowGoal, binding.tvGoal, habit?.goal?.takeIf { it.isNotBlank() })

        // Haladás
        val percent = completionPercent(schedule)
        binding.progressCompletion.setProgressCompat(percent, true)
        binding.tvPercent.text = getString(R.string.details_percent, percent)

        // Jegyzet (szerkesztés közben a beírt szöveget nem írjuk felül)
        binding.tvNotes.text = schedule.notes?.takeIf { it.isNotBlank() }
            ?: getString(R.string.details_notes_empty)
        setNotesEditing(editingNotes && ownerView)
        binding.btnAddProgress.isVisible = ownerView

        renderProgressList(schedule)
    }

    private fun showRow(row: View, valueView: android.widget.TextView, value: String?) {
        row.isVisible = value != null
        valueView.text = value
    }

    private fun renderProgressList(schedule: ScheduleResponse) {
        val list = binding.layoutProgressList
        list.removeAllViews()
        val entries = schedule.progress.sortedByDescending { it.createdAt }
        binding.tvNoProgress.isVisible = entries.isEmpty()

        val inflater = LayoutInflater.from(requireContext())
        for (entry in entries) {
            val row = ItemProgressEntryBinding.inflate(inflater, list, false)
            row.tvProgressWhen.text = entry.createdAt?.format(WHEN_FORMAT) ?: entry.date.orEmpty()
            row.tvProgressMinutes.text = entry.loggedTime?.let {
                getString(R.string.details_progress_minutes, it)
            }
            row.tvProgressNote.text = entry.notes
            row.tvProgressNote.isVisible = !entry.notes.isNullOrBlank()
            row.ivProgressDone.setImageResource(
                if (entry.isCompleted) R.drawable.ic_status_completed else R.drawable.ic_status_planned
            )
            row.ivProgressDone.contentDescription = getString(
                if (entry.isCompleted) R.string.details_progress_done else R.string.details_progress_not_done
            )
            list.addView(row.root)
        }
    }

    private fun showAddProgressDialog() {
        val dialogBinding = DialogAddProgressBinding.inflate(layoutInflater)
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.details_dialog_progress_title)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.details_dialog_cancel, null)
            // A listener-t lent felülírjuk, hogy hibás érték esetén ne záródjon be a dialógus
            .setPositiveButton(R.string.details_dialog_save, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val minutesText = dialogBinding.etLoggedMinutes.text?.toString().orEmpty().trim()
                val minutes = if (minutesText.isEmpty()) null else minutesText.toIntOrNull()
                if (minutesText.isNotEmpty() && (minutes == null || minutes !in 0..1440)) {
                    Toast.makeText(requireContext(), R.string.details_minutes_out_of_range, Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val notes = dialogBinding.etProgressNotes.text?.toString().orEmpty().trim()
                    .ifEmpty { null }
                viewModel.addProgress(minutes, notes, dialogBinding.cbCompleted.isChecked)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun showDeleteDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.details_delete_title)
            .setMessage(R.string.details_delete_message)
            .setNegativeButton(R.string.details_delete_cancel, null)
            .setPositiveButton(R.string.details_delete_confirm) { _, _ -> viewModel.delete() }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        val WHEN_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm")
    }
}
