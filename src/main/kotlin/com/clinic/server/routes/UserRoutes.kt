package com.clinic.server.routes

import com.clinic.server.models.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.transactions.transaction

fun Route.userRoutes() {
    authenticate("jwt-auth") {
        get("/users") {
            val principal = call.principal<JWTPrincipal>()!!
            if (principal.payload.getClaim("role").asString() != "ADMIN") {
                call.respond(HttpStatusCode.Forbidden, ErrorResponse("Доступ запрещён"))
                return@get
            }
            val users = transaction {
                UsersTable.selectAll().where { UsersTable.role eq "PATIENT" }
                    .orderBy(UsersTable.createdAt, SortOrder.DESC)
                    .map { row ->
                        UserDto(
                            id = row[UsersTable.id], name = row[UsersTable.name],
                            login = row[UsersTable.login], role = row[UsersTable.role],
                            createdAt = row[UsersTable.createdAt]
                        )
                    }
            }
            call.respond(users)
        }

        delete("/users/{id}") {
            val principal = call.principal<JWTPrincipal>()!!
            if (principal.payload.getClaim("role").asString() != "ADMIN") {
                call.respond(HttpStatusCode.Forbidden, ErrorResponse("Доступ запрещён"))
                return@delete
            }
            val targetUserId = call.parameters["id"]!!
            transaction {
                AppointmentsTable.deleteWhere { AppointmentsTable.patientId eq targetUserId }
                UsersTable.deleteWhere { UsersTable.id eq targetUserId }
            }
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
