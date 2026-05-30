package com.clinic.server.routes

import com.clinic.server.models.*
import com.clinic.server.plugins.generateToken
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import org.mindrot.jbcrypt.BCrypt
import java.time.LocalDateTime
import java.util.*

fun Route.authRoutes() {
    val jwtSecret = application.environment.config.property("jwt.secret").getString()
    val jwtIssuer = application.environment.config.property("jwt.issuer").getString()
    val jwtAudience = application.environment.config.property("jwt.audience").getString()

    route("/auth") {
        post("/register") {
            val req = call.receive<RegisterRequest>()

            if (req.name.isBlank() || req.login.isBlank() || req.password.isBlank()) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Все поля обязательны"))
                return@post
            }
            if (req.role !in listOf("PATIENT", "ADMIN")) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Недопустимая роль"))
                return@post
            }

            val exists = transaction {
                UsersTable.selectAll().where { UsersTable.login eq req.login }.count() > 0
            }
            if (exists) {
                call.respond(HttpStatusCode.Conflict, ErrorResponse("Пользователь с таким логином уже существует"))
                return@post
            }

            transaction {
                UsersTable.insert {
                    it[id] = UUID.randomUUID().toString()
                    it[name] = req.name
                    it[login] = req.login
                    it[passwordHash] = BCrypt.hashpw(req.password, BCrypt.gensalt())
                    it[role] = req.role
                    it[createdAt] = LocalDateTime.now().toString()
                }
            }
            call.respond(HttpStatusCode.Created)
        }

        post("/login") {
            val req = call.receive<LoginRequest>()

            val user = transaction {
                UsersTable.selectAll().where { UsersTable.login eq req.login }.singleOrNull()
            }
            if (user == null || !BCrypt.checkpw(req.password, user[UsersTable.passwordHash])) {
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Неверный логин или пароль"))
                return@post
            }

            val token = generateToken(
                userId = user[UsersTable.id],
                role = user[UsersTable.role],
                name = user[UsersTable.name],
                secret = jwtSecret,
                issuer = jwtIssuer,
                audience = jwtAudience
            )
            call.respond(AuthResponse(token = token, role = user[UsersTable.role], name = user[UsersTable.name]))
        }
    }
}
