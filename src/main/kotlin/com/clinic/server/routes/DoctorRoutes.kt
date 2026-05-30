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
import java.util.*

fun Route.doctorRoutes() {

    get("/doctors") {
        val search = call.request.queryParameters["search"]
        val specialty = call.request.queryParameters["specialty"]

        val doctors = transaction {
            val query = DoctorsTable.selectAll()
            if (!search.isNullOrBlank()) {
                query.andWhere {
                    (DoctorsTable.name.lowerCase() like "%${search.lowercase()}%") or
                    (DoctorsTable.specialty.lowerCase() like "%${search.lowercase()}%")
                }
            }
            if (!specialty.isNullOrBlank()) {
                query.andWhere { DoctorsTable.specialty eq specialty }
            }
            query.map { row ->
                DoctorDto(
                    id = row[DoctorsTable.id],
                    name = row[DoctorsTable.name],
                    specialty = row[DoctorsTable.specialty],
                    description = row[DoctorsTable.description],
                    cabinet = row[DoctorsTable.cabinet],
                    phone = row[DoctorsTable.phone]
                )
            }
        }
        call.respond(doctors)
    }

    get("/specialties") {
        val specialties = transaction {
            DoctorsTable.selectAll()
                .map { it[DoctorsTable.specialty] }
                .distinct()
                .sorted()
        }
        call.respond(specialties)
    }

    get("/doctors/{id}") {
        val doctorId = call.parameters["id"] ?: run {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("ID врача не указан"))
            return@get
        }
        val doctor = transaction {
            DoctorsTable.selectAll().where { DoctorsTable.id eq doctorId }.singleOrNull()?.let { row ->
                DoctorDto(
                    id = row[DoctorsTable.id],
                    name = row[DoctorsTable.name],
                    specialty = row[DoctorsTable.specialty],
                    description = row[DoctorsTable.description],
                    cabinet = row[DoctorsTable.cabinet],
                    phone = row[DoctorsTable.phone]
                )
            }
        }
        if (doctor == null) {
            call.respond(HttpStatusCode.NotFound, ErrorResponse("Врач не найден"))
        } else {
            call.respond(doctor)
        }
    }

    get("/doctors/{id}/slots") {
        val doctorId = call.parameters["id"] ?: run {
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("ID врача не указан"))
            return@get
        }
        val date = call.request.queryParameters["date"]
        
        val slots = transaction {
            val query = TimeSlotsTable.selectAll().where { TimeSlotsTable.doctorId eq doctorId }
            if (date != null) {
                query.andWhere { TimeSlotsTable.date eq date }
            } else {
                // Если дата не указана, возвращаем все доступные слоты начиная с сегодняшнего дня
                val today = java.time.LocalDate.now().toString()
                query.andWhere { (TimeSlotsTable.date greaterEq today) and (TimeSlotsTable.isAvailable eq true) }
            }
            
            query.orderBy(TimeSlotsTable.date to SortOrder.ASC, TimeSlotsTable.time to SortOrder.ASC)
                .map { row ->
                    TimeSlotDto(
                        id = row[TimeSlotsTable.id],
                        doctorId = row[TimeSlotsTable.doctorId],
                        date = row[TimeSlotsTable.date],
                        time = row[TimeSlotsTable.time],
                        isAvailable = row[TimeSlotsTable.isAvailable]
                    )
                }
        }
        call.respond(slots)
    }

    authenticate("jwt-auth") {
        post("/doctors") {
            val principal = call.principal<JWTPrincipal>()!!
            if (principal.payload.getClaim("role").asString() != "ADMIN") {
                call.respond(HttpStatusCode.Forbidden, ErrorResponse("Доступ запрещён"))
                return@post
            }
            val dto = call.receive<DoctorDto>()
            val newId = UUID.randomUUID().toString()
            val doctor = transaction {
                DoctorsTable.insert {
                    it[id] = newId
                    it[name] = dto.name
                    it[specialty] = dto.specialty
                    it[description] = dto.description
                    it[cabinet] = dto.cabinet
                    it[phone] = dto.phone
                }
                DoctorsTable.selectAll().where { DoctorsTable.id eq newId }.single().let { row ->
                    DoctorDto(
                        id = row[DoctorsTable.id], name = row[DoctorsTable.name],
                        specialty = row[DoctorsTable.specialty], description = row[DoctorsTable.description],
                        cabinet = row[DoctorsTable.cabinet], phone = row[DoctorsTable.phone]
                    )
                }
            }
            call.respond(HttpStatusCode.Created, doctor)
        }

        put("/doctors/{id}") {
            val principal = call.principal<JWTPrincipal>()!!
            if (principal.payload.getClaim("role").asString() != "ADMIN") {
                call.respond(HttpStatusCode.Forbidden, ErrorResponse("Доступ запрещён"))
                return@put
            }
            val doctorId = call.parameters["id"]!!
            val dto = call.receive<DoctorDto>()
            val updated = transaction {
                val count = DoctorsTable.update({ DoctorsTable.id eq doctorId }) {
                    it[name] = dto.name; it[specialty] = dto.specialty
                    it[description] = dto.description; it[cabinet] = dto.cabinet; it[phone] = dto.phone
                }
                if (count == 0) null
                else DoctorsTable.selectAll().where { DoctorsTable.id eq doctorId }.single().let { row ->
                    DoctorDto(row[DoctorsTable.id], row[DoctorsTable.name], row[DoctorsTable.specialty],
                        row[DoctorsTable.description], row[DoctorsTable.cabinet], row[DoctorsTable.phone])
                }
            }
            if (updated == null) call.respond(HttpStatusCode.NotFound, ErrorResponse("Врач не найден"))
            else call.respond(updated)
        }

        delete("/doctors/{id}") {
            val principal = call.principal<JWTPrincipal>()!!
            if (principal.payload.getClaim("role").asString() != "ADMIN") {
                call.respond(HttpStatusCode.Forbidden, ErrorResponse("Доступ запрещён"))
                return@delete
            }
            val targetId = call.parameters["id"]!!
            transaction {
                TimeSlotsTable.deleteWhere { TimeSlotsTable.doctorId eq targetId }
                DoctorsTable.deleteWhere { DoctorsTable.id eq targetId }
            }
            call.respond(HttpStatusCode.NoContent)
        }

        post("/doctors/{id}/slots") {
            val principal = call.principal<JWTPrincipal>()!!
            if (principal.payload.getClaim("role").asString() != "ADMIN") {
                call.respond(HttpStatusCode.Forbidden, ErrorResponse("Доступ запрещён"))
                return@post
            }
            val targetDoctorId = call.parameters["id"]!!
            val req = call.receive<AddSlotsRequest>()
            transaction {
                req.times.forEach { slotTime ->
                    val exists = TimeSlotsTable.selectAll().where {
                        (TimeSlotsTable.doctorId eq targetDoctorId) and
                        (TimeSlotsTable.date eq req.date) and
                        (TimeSlotsTable.time eq slotTime)
                    }.count() > 0
                    if (!exists) {
                        TimeSlotsTable.insert {
                            it[id] = UUID.randomUUID().toString()
                            it[doctorId] = targetDoctorId
                            it[date] = req.date
                            it[time] = slotTime
                            it[isAvailable] = true
                        }
                    }
                }
            }
            call.respond(HttpStatusCode.Created)
        }

        delete("/doctors/{id}/slots/{slotId}") {
            val principal = call.principal<JWTPrincipal>()!!
            if (principal.payload.getClaim("role").asString() != "ADMIN") {
                call.respond(HttpStatusCode.Forbidden, ErrorResponse("Доступ запрещён"))
                return@delete
            }
            val targetSlotId = call.parameters["slotId"]!!
            transaction {
                TimeSlotsTable.deleteWhere { TimeSlotsTable.id eq targetSlotId }
            }
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
