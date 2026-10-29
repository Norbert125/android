package com.example.progr3ssapp.ui.habit

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.progr3ssapp.network.models.CreateHabitRequest
import com.example.progr3ssapp.network.models.HabitCategory
import com.example.progr3ssapp.network.models.HabitResponse
import com.example.progr3ssapp.network.toUserMessage
import com.example.progr3ssapp.repository.HabitRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class AddHabitViewModel(private val repository: HabitRepository) : ViewModel() {

    private val _categories = MutableLiveData<List<HabitCategory>>()
    val categories: LiveData<List<HabitCategory>> get() = _categories

    // A kiválasztott kategória itt van, nem a nézetben, így forgatás után is megmarad
    var selectedCategory: HabitCategory? = null
        private set

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> get() = _isLoading

    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> get() = _errorMessage

    // Egyszeri esemény: a sikeresen létrehozott szokás (a képernyő továbbnavigál, majd törli)
    private val _createdHabit = MutableLiveData<HabitResponse?>()
    val createdHabit: LiveData<HabitResponse?> get() = _createdHabit

    init {
        loadCategories()
    }

    fun loadCategories() {
        viewModelScope.launch {
            try {
                _categories.value = repository.getCategories()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.toUserMessage("Nem sikerült betölteni a kategóriákat")
            }
        }
    }

    fun onCategorySelected(category: HabitCategory) {
        selectedCategory = category
    }

    fun createHabit(name: String, description: String, goal: String) {
        if (_isLoading.value == true) return

        val category = selectedCategory
        val error = when {
            name.isBlank() -> "Add meg a szokás nevét"
            category == null -> "Válassz kategóriát"
            goal.isBlank() -> "Add meg a célt"
            else -> null
        }
        if (error != null || category == null) {
            _errorMessage.value = error
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            try {
                _createdHabit.value = repository.createHabit(
                    CreateHabitRequest(
                        name = name.trim(),
                        description = description.trim().ifEmpty { null },
                        categoryId = category.id,
                        goal = goal.trim()
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.toUserMessage("Nem sikerült menteni a szokást")
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun onHabitCreatedHandled() {
        _createdHabit.value = null
    }

    fun clearError() {
        _errorMessage.value = null
    }
}
