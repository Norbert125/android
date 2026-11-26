package com.example.progr3ssapp.ui.habit

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.progr3ssapp.R
import com.example.progr3ssapp.databinding.FragmentAddHabitBinding
import com.example.progr3ssapp.network.models.HabitCategory
import com.example.progr3ssapp.repository.HabitRepository
import com.example.progr3ssapp.ui.navigateSafely
import com.example.progr3ssapp.ui.schedule.CreateScheduleFragment
import com.example.progr3ssapp.utils.categoryIconRes
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipDrawable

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
            // Forgatás után a nézet újra felépül, ezért a chipeket és a kijelölést is újra létrehozzuk
            binding.cgCategories.setOnCheckedStateChangeListener(null)
            binding.cgCategories.removeAllViews()
            categories.forEach { category ->
                val chip = Chip(requireContext()).apply {
                    // A Chip alapstílusa nem kijelölhető szűrő chip, ezért a stílust itt adjuk meg
                    setChipDrawable(
                        ChipDrawable.createFromAttributes(
                            requireContext(), null, 0,
                            com.google.android.material.R.style.Widget_Material3_Chip_Filter
                        )
                    )
                    id = View.generateViewId()
                    tag = category
                    text = category.name
                    // Az ikonok saját színűek, a tint elrontaná őket
                    chipIcon = ContextCompat.getDrawable(requireContext(), categoryIconRes(category))
                    chipIconTint = null
                    isChipIconVisible = true
                    isChecked = category.id == viewModel.selectedCategory?.id
                }
                binding.cgCategories.addView(chip)
            }
            binding.cgCategories.setOnCheckedStateChangeListener { group, checkedIds ->
                val chip = checkedIds.firstOrNull()?.let { group.findViewById<Chip>(it) }
                (chip?.tag as? HabitCategory)?.let(viewModel::onCategorySelected)
            }
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            // Töltés közben minden le van tiltva, így nem lehet kétszer elküldeni
            binding.tilName.isEnabled = !isLoading
            binding.tilDescription.isEnabled = !isLoading
            for (i in 0 until binding.cgCategories.childCount) {
                binding.cgCategories.getChildAt(i).isEnabled = !isLoading
            }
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
                val navController = findNavController()
                val previous = navController.previousBackStackEntry
                if (previous?.destination?.id == R.id.createScheduleFragment) {
                    // Az ütemezés képernyőről jöttünk: oda vissza, az új szokás kijelölésével
                    previous.savedStateHandle[NEW_HABIT_ID_KEY] = habit.id
                    navController.popBackStack()
                } else {
                    navigateSafely(
                        R.id.action_addHabitFragment_to_createScheduleFragment,
                        bundleOf(CreateScheduleFragment.ARG_HABIT_ID to habit.id)
                    )
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        /** A Create Schedule képernyő savedStateHandle-jébe írt kulcs: az újonnan létrehozott szokás azonosítója. */
        const val NEW_HABIT_ID_KEY = "newHabitId"
    }
}
