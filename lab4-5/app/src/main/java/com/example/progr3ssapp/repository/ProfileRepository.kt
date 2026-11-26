package com.example.progr3ssapp.repository

import android.content.Context
import com.example.progr3ssapp.network.ApiService
import com.example.progr3ssapp.network.RetrofitClient
import com.example.progr3ssapp.network.models.ProfileDto
import com.example.progr3ssapp.network.models.UpdateProfileRequest
import com.example.progr3ssapp.network.models.UserDto
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException

/** A profillal és a felhasználókkal kapcsolatos hívások. Hiba esetén kivételt dob, azt a ViewModel kezeli. */
class ProfileRepository(context: Context) {

    private val api: ApiService by lazy { RetrofitClient.getInstance(context) }

    suspend fun getProfile(): ProfileDto {
        return api.getProfile()
    }

    suspend fun updateUsername(username: String) {
        val response = api.updateProfile(UpdateProfileRequest(username))
        if (!response.isSuccessful) throw HttpException(response)
    }

    suspend fun uploadProfileImage(jpegBytes: ByteArray): ProfileDto {
        val part = MultipartBody.Part.createFormData(
            "profileImage",
            "profile.jpg",
            jpegBytes.toRequestBody("image/jpeg".toMediaType())
        )
        return api.uploadProfileImage(part)
    }

    suspend fun getUsers(): List<UserDto> {
        return api.getUsers()
    }

    suspend fun logout() {
        val response = api.logout()
        if (!response.isSuccessful) throw HttpException(response)
    }
}
