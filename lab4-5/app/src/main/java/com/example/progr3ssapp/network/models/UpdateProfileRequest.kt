package com.example.progr3ssapp.network.models

import kotlinx.serialization.Serializable

/** Profil módosítása (PATCH /profile). */
@Serializable
data class UpdateProfileRequest(
    val username: String
)
