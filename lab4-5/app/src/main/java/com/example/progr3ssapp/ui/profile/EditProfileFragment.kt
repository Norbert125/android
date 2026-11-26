package com.example.progr3ssapp.ui.profile

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.progr3ssapp.R
import com.example.progr3ssapp.databinding.FragmentEditProfileBinding
import com.example.progr3ssapp.repository.ProfileRepository
import com.example.progr3ssapp.utils.SessionManager
import com.example.progr3ssapp.utils.bindAvatar
import com.example.progr3ssapp.utils.makeCircular
import com.example.progr3ssapp.utils.downscaleToJpeg
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Az EditProfileViewModel-nek paraméterek kellenek, ezért saját factory hozza létre. */
class EditProfileViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(EditProfileViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return EditProfileViewModel(
                ProfileRepository(context),
                SessionManager.getInstance(context)
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

class EditProfileFragment : Fragment() {

    private var _binding: FragmentEditProfileBinding? = null

    // Csak onCreateView és onDestroyView között érvényes
    private val binding get() = _binding!!

    // Application context: a ViewModel túléli az Activity-t, nem tarthat rá hivatkozást
    private val viewModel: EditProfileViewModel by viewModels {
        EditProfileViewModelFactory(requireContext().applicationContext)
    }

    // A launchert a fragment létrehozásakor kell regisztrálni, nem később a nézetben
    private val pickImage =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            // Null: a felhasználó visszalépett a választóból, nincs teendő
            if (uri != null) processPickedImage(uri)
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEditProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUi()
        setupObservers()
    }

    private fun setupUi() {
        binding.ivAvatar.makeCircular()

        binding.btnPickImage.setOnClickListener {
            pickImage.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        binding.btnSave.setOnClickListener {
            viewModel.saveUsername(binding.etUsername.text?.toString().orEmpty())
        }
    }

    private fun setupObservers() {
        viewModel.profile.observe(viewLifecycleOwner) { profile ->
            binding.tvEmail.text = profile.email ?: SessionManager.getInstance(requireContext()).email.orEmpty()
            binding.ivAvatar.bindAvatar(profile.profileImageBase64, viewLifecycleOwner.lifecycleScope)
        }

        viewModel.initialUsername.observe(viewLifecycleOwner) { username ->
            if (username != null) {
                binding.etUsername.setText(username)
                viewModel.onInitialUsernameConsumed()
            }
        }

        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.progress.isVisible = isLoading
            binding.btnSave.isEnabled = !isLoading
            binding.btnPickImage.isEnabled = !isLoading
        }

        viewModel.errorMessage.observe(viewLifecycleOwner) { message ->
            if (message != null) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                viewModel.clearError()
            }
        }

        viewModel.saved.observe(viewLifecycleOwner) { saved ->
            if (saved) {
                // Előbb töröljük az eseményt, hogy forgatáskor ne lépjen vissza újra
                viewModel.onSavedHandled()
                findNavController().navigateUp()
            }
        }
    }

    private fun processPickedImage(uri: Uri) {
        // Az olvasás és a kicsinyítés nehéz munka, főszálon akasztana. A ViewModel-be a kész byte-ok kerülnek.
        viewLifecycleOwner.lifecycleScope.launch {
            val jpeg = try {
                withContext(Dispatchers.IO) {
                    val bytes = requireContext().contentResolver.openInputStream(uri)
                        ?.use { it.readBytes() }
                        ?: throw IllegalStateException("A kép nem olvasható")
                    downscaleToJpeg(bytes)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(requireContext(), R.string.profile_image_read_failed, Toast.LENGTH_LONG).show()
                return@launch
            }
            viewModel.uploadImage(jpeg)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
