package com.example.progr3ssapp.ui.habit

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.progr3ssapp.R
import com.example.progr3ssapp.databinding.FragmentAddHabitBinding
import com.example.progr3ssapp.repository.HabitRepository
import com.example.progr3ssapp.ui.navigateSafely
import com.example.progr3ssapp.ui.schedule.CreateScheduleFragment

class AddHabitViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AddHabitViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AddHabitViewModel(HabitRepository(context)) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

/** Új szokás felvétele (POST /habit), utána egyből az ütemezése következik. */
class AddHabitFragment : Fragment() {

    private var _binding: FragmentAddHabitBinding? = null

    // Csak onCreateView és onDestroyView között érvényes
    private val binding get() = _binding!!

    private val viewModel: AddHabitViewModel by viewModels {
        AddHabitViewModelFactory(requireContext().applicationContext)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAddHabitBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnSaveHabit.setOnClickListener {
            viewModel.createHabit(
                name = binding.etName.text?.toString().orEmpty(),
                description = binding.etDescription.text?.toString().orEmpty(),
                goal = binding.etGoal.text?.toString().orEmpty()
            )
        }

        setupObservers()
    }

    private fun setupObservers() {
        viewModel.categories.observe(viewLifecycleOwner) { categories ->
            // A setSimpleItems() nem szűrő adaptert ad, így forgatás után is minden elem látszik
            binding.actvCategory.setSimpleItems(categories.map { it.name }.toTypedArray())
            binding.actvCategory.setOnItemClickListener { _, _, position, _ ->
                viewModel.onCategorySelected(categories[position])
            }
            viewModel.selectedCategory?.let { binding.actvCategory.setText(it.name, false) }
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            // Töltés közben minden le van tiltva, így nem lehet kétszer elküldeni
            binding.tilName.isEnabled = !isLoading
            binding.tilDescription.isEnabled = !isLoading
            binding.tilCategory.isEnabled = !isLoading
            binding.tilGoal.isEnabled = !isLoading
            binding.btnSaveHabit.isEnabled = !isLoading
            binding.btnSaveHabit.text = if (isLoading) null else getString(R.string.btn_save_habit)
            binding.progressSaveHabit.isVisible = isLoading
        }

        viewModel.errorMessage.observe(viewLifecycleOwner) { message ->
            if (message != null) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                viewModel.clearError()
            }
        }

        viewModel.createdHabit.observe(viewLifecycleOwner) { habit ->
            if (habit != null) {
                viewModel.onHabitCreatedHandled()
                Toast.makeText(requireContext(), R.string.habit_created, Toast.LENGTH_SHORT).show()
                navigateSafely(
                    R.id.action_addHabitFragment_to_createScheduleFragment,
                    bundleOf(CreateScheduleFragment.ARG_HABIT_ID to habit.id)
                )
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
