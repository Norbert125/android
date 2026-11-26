package com.example.progr3ssapp.ui.home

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
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.progr3ssapp.R
import com.example.progr3ssapp.databinding.FragmentHomeBinding
import com.example.progr3ssapp.repository.ScheduleRepository
import com.example.progr3ssapp.ui.navigateSafely
import com.example.progr3ssapp.utils.SessionManager
import java.time.LocalDate

/** A HomeViewModel-nek paraméterek kellenek, ezért saját factory hozza létre. */
class HomeViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
            val repository = ScheduleRepository(context)
            @Suppress("UNCHECKED_CAST")
            return HomeViewModel(repository, SessionManager.getInstance(context)) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null

    // Csak onCreateView és onDestroyView között érvényes
    private val binding get() = _binding!!

    // Application context: a ViewModel túléli az Activity-t, nem tarthat rá hivatkozást
    private val viewModel: HomeViewModel by viewModels {
        HomeViewModelFactory(requireContext().applicationContext)
    }

    private lateinit var adapter: HomeScheduleAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUi()
        setupMenu()
        setupObservers()
    }

    private fun setupUi() {
        // Setup RecyclerView and adapter
        adapter = HomeScheduleAdapter { item ->
            navigateSafely(
                R.id.action_homeFragment_to_scheduleDetailsFragment,
                bundleOf("scheduleId" to item.id)
            )
        }
        binding.rvSchedules.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSchedules.adapter = adapter
        // Elválasztó vonal a lista elemei között
        binding.rvSchedules.addItemDecoration(
            DividerItemDecoration(requireContext(), LinearLayoutManager.VERTICAL)
        )

        binding.fabAddHabit.setOnClickListener {
            navigateSafely(R.id.action_homeFragment_to_addHabitFragment)
        }

        // A mai ütemezések (YYYY-MM-DD). Minden megjelenéskor újratölt, így egy új
        // szokás/ütemezés felvétele után visszatérve már a friss lista látszik.
        viewModel.getScheduleByDay(LocalDate.now().toString())
    }

    private fun setupMenu() {
        // A menü csak addig látszik a toolbaron, amíg ez a képernyő aktív
        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.home_menu, menu)
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean = when (menuItem.itemId) {
                R.id.action_create_schedule -> {
                    navigateSafely(R.id.action_homeFragment_to_createScheduleFragment)
                    true
                }
                R.id.action_logout -> {
                    // A ViewModel törli a session-t, a navigációs action pedig
                    // a teljes back stacket (lásd nav_graph.xml)
                    viewModel.logout()
                    navigateSafely(R.id.action_homeFragment_to_loginFragment)
                    true
                }
                else -> false
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)
    }

    private fun setupObservers() {
        viewModel.schedules.observe(viewLifecycleOwner) { schedules ->
            adapter.submitList(schedules)
            binding.tvEmpty.isVisible = schedules.isEmpty()
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            // Csak az első betöltéskor pörög középen; frissítéskor a régi lista látszik addig
            binding.progressSchedules.isVisible = isLoading && adapter.itemCount == 0
            if (isLoading) binding.tvEmpty.isVisible = false
        }

        viewModel.errorMessage.observe(viewLifecycleOwner) { message ->
            if (message != null) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                viewModel.clearError()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
