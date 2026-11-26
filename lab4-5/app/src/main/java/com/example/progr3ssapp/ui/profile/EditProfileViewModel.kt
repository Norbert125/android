package com.example.progr3ssapp.ui.profile

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.progr3ssapp.network.models.ProfileDto
import com.example.progr3ssapp.network.toUserMessage
import com.example.progr3ssapp.repository.ProfileRepository
import com.example.progr3ssapp.utils.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException

class EditProfileViewModel(
    private val profileRepository: ProfileRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _profile = MutableLiveData<ProfileDto>()
    val profile: LiveData<ProfileDto> get() = _profile

    // A mező kezdőértéke: csak egyszer töltjük be, hogy forgatás vagy képfeltöltés ne írja felül a gépelést
    private val _initialUsername = MutableLiveData<String?>()
    val initialUsername: LiveData<String?> get() = _initialUsername

    private val _isLoading = MutableLiveData(false)
    val isLoading: LiveData<Boolean> get() = _isLoading

    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> get() = _errorMessage

    // Egyszeri esemény: a fragment kezelés után visszaállítja, így forgatáskor nem navigál újra
    private val _saved = MutableLiveData(false)
    val saved: LiveData<Boolean> get() = _saved

    private var isUploading = false

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val loaded = profileRepository.getProfile()
                _profile.value = loaded
                _initialUsername.value = loaded.username ?: sessionManager.username
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.toUserMessage("Nem sikerült betölteni a profilt")
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun saveUsername(name: String) {
        if (_isLoading.value == true) return

        val username = name.trim()
        if (username.isEmpty()) {
            _errorMessage.value = "Add meg a felhasználónevet"
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            try {
                profileRepository.updateUsername(username)
                // A munkamenetben is frissítjük, hogy a többi képernyő az új nevet lássa
                sessionManager.saveSession(
                    sessionManager.accessToken,
                    sessionManager.refreshToken,
                    sessionManager.userId,
                    sessionManager.email,
                    username
                )
                _saved.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                // A backend foglalt felhasználónévnél 500-at ad vissza
                _errorMessage.value = if (e.code() == 500) {
                    "Ez a felhasználónév már foglalt"
                } else {
                    e.toUserMessage("Nem sikerült menteni a profilt")
                }
            } catch (e: Exception) {
                _errorMessage.value = e.toUserMessage("Nem sikerült menteni a profilt")
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun uploadImage(jpegBytes: ByteArray) {
        // Külön jelző, hogy a még futó kezdeti betöltés ne dobja el a kiválasztott képet
        if (isUploading) return
        isUploading = true

        viewModelScope.launch {
            _isLoading.value = true
            try {
                _profile.value = profileRepository.uploadProfileImage(jpegBytes)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = e.toUserMessage("Nem sikerült feltölteni a képet")
            } finally {
                isUploading = false
                _isLoading.value = false
            }
        }
    }

    fun onInitialUsernameConsumed() {
        _initialUsername.value = null
    }

    fun onSavedHandled() {
        _saved.value = false
    }

    fun clearError() {
        _errorMessage.value = null
    }
}
