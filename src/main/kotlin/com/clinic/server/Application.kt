package com.clinic.server

import com.clinic.server.plugins.*
import com.clinic.server.routes.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.callloging.*
import io.ktor.server.routing.*
import org.slf4j.event.Level

fun main(args: Array<String>): Unit = EngineMain.main(args)

fun Application.module() {
    DatabaseFactory.init(this)
    configureSerialization()
    configureAuthentication()
    configureCORS()
    configureStatusPages()
    install(CallLogging) {
        level = Level.INFO
    }
    configureRouting()
}

fun Application.configureRouting() {
    routing {
        authRoutes()
        doctorRoutes()
        appointmentRoutes()
        userRoutes()
    }
}
