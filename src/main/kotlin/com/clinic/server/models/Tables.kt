package com.clinic.server.models

import org.jetbrains.exposed.sql.Table

object UsersTable : Table("users") {
    val id = varchar("id", 36)
    val name = varchar("name", 150)
    val login = varchar("login", 100).uniqueIndex()
    val passwordHash = varchar("password_hash", 200)
    val role = varchar("role", 20)
    val createdAt = varchar("created_at", 30)
    override val primaryKey = PrimaryKey(id)
}

object DoctorsTable : Table("doctors") {
    val id = varchar("id", 36)
    val name = varchar("name", 150)
    val specialty = varchar("specialty", 100)
    val description = text("description")
    val cabinet = varchar("cabinet", 20)
    val phone = varchar("phone", 30)
    override val primaryKey = PrimaryKey(id)
}

object TimeSlotsTable : Table("time_slots") {
    val id = varchar("id", 36)
    val doctorId = varchar("doctor_id", 36).references(DoctorsTable.id)
    val date = varchar("date", 10)
    val time = varchar("time", 5)
    val isAvailable = bool("is_available").default(true)
    override val primaryKey = PrimaryKey(id)
}

object AppointmentsTable : Table("appointments") {
    val id = varchar("id", 36)
    val patientId = varchar("patient_id", 36)
    val patientName = varchar("patient_name", 150)
    val doctorId = varchar("doctor_id", 36)
    val doctorName = varchar("doctor_name", 150)
    val date = varchar("date", 10)
    val time = varchar("time", 5)
    val status = varchar("status", 20).default("ACTIVE")
    val createdAt = varchar("created_at", 30)
    override val primaryKey = PrimaryKey(id)
}
