package com.example.progr3ssapp.ui.profile

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.progr3ssapp.R
import com.example.progr3ssapp.databinding.FragmentProfileBinding
import com.example.progr3ssapp.databinding.ItemProfileHabitBinding
import com.example.progr3ssapp.repository.HabitRepository
import com.example.progr3ssapp.repository.ProfileRepository
import com.example.progr3ssapp.repository.ScheduleRepository
import com.example.progr3ssapp.ui.navigateSafely
import com.example.progr3ssapp.utils.SessionManager
import com.example.progr3ssapp.utils.bindAvatar
import com.example.progr3ssapp.utils.makeCircular
import com.example.progr3ssapp.utils.categoryIconRes
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** A ProfileViewModel-nek paraméterek kellenek, ezért saját factory hozza létre. */
class ProfileViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ProfileViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ProfileViewModel(
                ProfileRepository(context),
                HabitRepository(context),
                ScheduleRepository(context),
                SessionManager.getInstance(context)
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null

    // Csak onCreateView és onDestroyView között érvényes
    private val binding get() = _binding!!

    // Application context: a ViewModel túléli az Activity-t, nem tarthat rá hivatkozást
    private val viewModel: ProfileViewModel by viewModels {
        ProfileViewModelFactory(requireContext().applicationContext)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUi()
        setupObservers()
        // Minden megjelenéskor friss adat (pl. a szerkesztő képernyőről visszatérve)
        viewModel.load()
    }

    private fun setupUi() {
        binding.ivAvatar.makeCircular()

        binding.btnEditProfile.setOnClickListener {
            navigateSafely(R.id.action_profileFragment_to_editProfileFragment)
        }
        binding.btnAddHabit.setOnClickListener {
            navigateSafely(R.id.action_profileFragment_to_addHabitFragment)
        }
        binding.btnBackHome.setOnClickListener {
            navigateSafely(R.id.action_profileFragment_to_homeFragment)
        }
        binding.btnLogout.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.profile_logout_title)
                .setMessage(R.string.profile_logout_message)
                .setNegativeButton(R.string.profile_cancel, null)
                .setPositiveButton(R.string.profile_logout_title) { _, _ -> viewModel.logout() }
                .show()
        }
    }

    private fun setupObservers() {
        viewModel.header.observe(viewLifecycleOwner) { header ->
            binding.tvUsername.text = header.username ?: getString(R.string.profile_guest)
            binding.tvEmail.text = header.email.orEmpty()
            binding.ivAvatar.bindAvatar(header.avatarBase64, viewLifecycleOwner.lifecycleScope)
        }

        viewModel.habits.observe(viewLifecycleOwner) { habits ->
            binding.llHabits.removeAllViews()
            habits.forEach { item ->
                val row = ItemProfileHabitBinding.inflate(layoutInflater, binding.llHabits, false)
                row.ivHabitIcon.setImageResource(categoryIconRes(item.habit.category))
                row.tvHabitName.text = item.habit.name
                row.pbHabit.progress = item.percent
                row.tvHabitPercent.text = getString(R.string.profile_habit_percent, item.percent)
                binding.llHabits.addView(row.root)
            }
            binding.tvNoHabits.isVisible = habits.isEmpty() && viewModel.isLoading.value != true
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            // Csak az első betöltéskor pörög; frissítéskor a régi lista látszik addig
            binding.progressHabits.isVisible = isLoading && binding.llHabits.childCount == 0
            binding.tvNoHabits.isVisible = !isLoading && binding.llHabits.childCount == 0
        }

        viewModel.errorMessage.observe(viewLifecycleOwner) { message ->
            if (message != null) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                viewModel.clearError()
            }
        }

        viewModel.loggedOut.observe(viewLifecycleOwner) { loggedOut ->
            if (loggedOut) {
                // Előbb töröljük az eseményt, hogy forgatáskor ne navigáljon újra
                viewModel.onLoggedOutHandled()
                navigateSafely(R.id.action_profileFragment_to_loginFragment)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
