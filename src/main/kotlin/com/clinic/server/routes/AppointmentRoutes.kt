package com.clinic.server.routes

import com.clinic.server.models.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction
import java.time.LocalDateTime
import java.util.*

fun Route.appointmentRoutes() {
    authenticate("jwt-auth") {
        post("/appointments") {
            val principal = call.principal<JWTPrincipal>()!!
            val patientId = principal.payload.getClaim("userId").asString()
            val patientName = principal.payload.getClaim("name").asString()

            val req = call.receive<CreateAppointmentRequest>()

            val slot = transaction {
                TimeSlotsTable.selectAll().where {
                    (TimeSlotsTable.id eq req.slotId) and
                    (TimeSlotsTable.doctorId eq req.doctorId) and
                    (TimeSlotsTable.isAvailable eq true)
                }.singleOrNull()
            }
            if (slot == null) {
                call.respond(HttpStatusCode.Conflict, ErrorResponse("Слот недоступен или уже занят"))
                return@post
            }

            val doctor = transaction {
                DoctorsTable.selectAll().where { DoctorsTable.id eq req.doctorId }.singleOrNull()
            }
            if (doctor == null) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Врач не найден"))
                return@post
            }

            val appointmentId = UUID.randomUUID().toString()
            val appointment = transaction {
                TimeSlotsTable.update({ TimeSlotsTable.id eq req.slotId }) {
                    it[isAvailable] = false
                }
                AppointmentsTable.insert {
                    it[id] = appointmentId
                    it[AppointmentsTable.patientId] = patientId
                    it[AppointmentsTable.patientName] = patientName
                    it[doctorId] = req.doctorId
                    it[doctorName] = doctor[DoctorsTable.name]
                    it[date] = slot[TimeSlotsTable.date]
                    it[time] = slot[TimeSlotsTable.time]
                    it[status] = "ACTIVE"
                    it[createdAt] = LocalDateTime.now().toString()
                }
                AppointmentsTable.selectAll().where { AppointmentsTable.id eq appointmentId }.single().let { row ->
                    AppointmentDto(
                        id = row[AppointmentsTable.id], patientId = row[AppointmentsTable.patientId],
                        patientName = row[AppointmentsTable.patientName], doctorId = row[AppointmentsTable.doctorId],
                        doctorName = row[AppointmentsTable.doctorName], date = row[AppointmentsTable.date],
                        time = row[AppointmentsTable.time], status = row[AppointmentsTable.status],
                        createdAt = row[AppointmentsTable.createdAt]
                    )
                }
            }
            call.respond(HttpStatusCode.Created, appointment)
        }

        get("/appointments") {
            val principal = call.principal<JWTPrincipal>()!!
            val userId = principal.payload.getClaim("userId").asString()
            val role = principal.payload.getClaim("role").asString()

            val appointments = transaction {
                val query = if (role == "ADMIN") {
                    AppointmentsTable.selectAll()
                } else {
                    AppointmentsTable.selectAll().where { AppointmentsTable.patientId eq userId }
                }
                query.orderBy(AppointmentsTable.date, SortOrder.DESC).map { row ->
                    AppointmentDto(
                        id = row[AppointmentsTable.id], patientId = row[AppointmentsTable.patientId],
                        patientName = row[AppointmentsTable.patientName], doctorId = row[AppointmentsTable.doctorId],
                        doctorName = row[AppointmentsTable.doctorName], date = row[AppointmentsTable.date],
                        time = row[AppointmentsTable.time], status = row[AppointmentsTable.status],
                        createdAt = row[AppointmentsTable.createdAt]
                    )
                }
            }
            call.respond(appointments)
        }

        delete("/appointments/{id}") {
            val principal = call.principal<JWTPrincipal>()!!
            val userId = principal.payload.getClaim("userId").asString()
            val role = principal.payload.getClaim("role").asString()
            val appointmentId = call.parameters["id"]!!

            val appointment = transaction {
                AppointmentsTable.selectAll().where { AppointmentsTable.id eq appointmentId }.singleOrNull()
            }
            if (appointment == null) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Запись не найдена"))
                return@delete
            }
            if (role != "ADMIN" && appointment[AppointmentsTable.patientId] != userId) {
                call.respond(HttpStatusCode.Forbidden, ErrorResponse("Доступ запрещён"))
                return@delete
            }

            transaction {
                val slotRow = TimeSlotsTable.selectAll().where {
                    (TimeSlotsTable.doctorId eq appointment[AppointmentsTable.doctorId]) and
                    (TimeSlotsTable.date eq appointment[AppointmentsTable.date]) and
                    (TimeSlotsTable.time eq appointment[AppointmentsTable.time])
                }.singleOrNull()
                slotRow?.let { s ->
                    TimeSlotsTable.update({ TimeSlotsTable.id eq s[TimeSlotsTable.id] }) {
                        it[isAvailable] = true
                    }
                }
                AppointmentsTable.update({ AppointmentsTable.id eq appointmentId }) {
                    it[status] = "CANCELLED"
                }
            }
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
