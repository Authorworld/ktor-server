package com.clinic.server.models

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(
    val name: String,
    val login: String,
    val password: String,
    val role: String
)

@Serializable
data class LoginRequest(
    val login: String,
    val password: String
)

@Serializable
data class AuthResponse(
    val token: String,
    val role: String,
    val name: String
)

@Serializable
data class DoctorDto(
    val id: String = "",
    val name: String,
    val specialty: String,
    val description: String,
    val cabinet: String,
    val phone: String
)

@Serializable
data class TimeSlotDto(
    val id: String,
    val doctorId: String,
    val date: String,
    val time: String,
    val isAvailable: Boolean
)

@Serializable
data class AppointmentDto(
    val id: String,
    val patientId: String,
    val patientName: String,
    val doctorId: String,
    val doctorName: String,
    val date: String,
    val time: String,
    val status: String,
    val createdAt: String
)

@Serializable
data class UserDto(
    val id: String,
    val name: String,
    val login: String,
    val role: String,
    val createdAt: String
)

@Serializable
data class AddSlotsRequest(
    val date: String,
    val times: List<String>
)

@Serializable
data class CreateAppointmentRequest(
    val doctorId: String,
    val slotId: String
)

@Serializable
data class ErrorResponse(
    val error: String
)
