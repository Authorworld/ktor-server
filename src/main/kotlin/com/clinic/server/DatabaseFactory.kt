package com.clinic.server

import com.clinic.server.models.*
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.server.application.*
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import org.mindrot.jbcrypt.BCrypt
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.*

object DatabaseFactory {

    fun init(application: Application) {
        val dbUrl  = application.environment.config.property("database.url").getString()
        val dbUser = application.environment.config.property("database.user").getString()
        val dbPass = application.environment.config.property("database.password").getString()
        val dbDriver = application.environment.config.propertyOrNull("database.driver")?.getString() ?: "org.postgresql.Driver"
        val poolSize = application.environment.config
            .propertyOrNull("database.maxPoolSize")?.getString()?.toIntOrNull() ?: 10

        val hikariConfig = HikariConfig().apply {
            jdbcUrl         = dbUrl
            username        = dbUser
            password        = dbPass
            driverClassName = dbDriver
            maximumPoolSize = poolSize
            isAutoCommit    = false
            transactionIsolation = "TRANSACTION_REPEATABLE_READ"
            validate()
        }

        Database.connect(HikariDataSource(hikariConfig))

        transaction {
            SchemaUtils.create(UsersTable, DoctorsTable, TimeSlotsTable, AppointmentsTable)
            seedInitialData()
        }
    }

    private fun seedInitialData() {
        if (UsersTable.selectAll().count() > 0L) return

        val now = LocalDateTime.now().toString()

        UsersTable.insert {
            it[id] = UUID.randomUUID().toString()
            it[name] = "Администратор"
            it[login] = "admin"
            it[passwordHash] = BCrypt.hashpw("admin123", BCrypt.gensalt())
            it[role] = "ADMIN"
            it[createdAt] = now
        }
        UsersTable.insert {
            it[id] = UUID.randomUUID().toString()
            it[name] = "Пациент Тестовый"
            it[login] = "patient"
            it[passwordHash] = BCrypt.hashpw("patient123", BCrypt.gensalt())
            it[role] = "PATIENT"
            it[createdAt] = now
        }

        val doctorList = listOf(
            Triple("Иванов Сергей Петрович", "Терапевт",
                "Специалист широкого профиля. Стаж 15 лет.") to "101",
            Triple("Смирнова Елена Владимировна", "Кардиолог",
                "Лечение заболеваний сердечно-сосудистой системы. Стаж 12 лет.") to "205",
            Triple("Козлов Андрей Игоревич", "Стоматолог",
                "Терапевтическая и хирургическая стоматология. Стаж 10 лет.") to "312",
            Triple("Петрова Наталья Александровна", "Хирург",
                "Общая и полостная хирургия. Стаж 18 лет.") to "408",
            Triple("Новиков Дмитрий Олегович", "Офтальмолог",
                "Диагностика и лечение заболеваний органов зрения. Стаж 8 лет.") to "115"
        )

        val phones = listOf(
            "+7 (495) 123-45-67", "+7 (495) 234-56-78", "+7 (495) 345-67-89",
            "+7 (495) 456-78-90", "+7 (495) 567-89-01"
        )

        val doctorIds = mutableListOf<String>()
        doctorList.forEachIndexed { i, (info, cabinet) ->
            val (docName, specialty, description) = info
            val docId = UUID.randomUUID().toString()
            doctorIds.add(docId)
            DoctorsTable.insert {
                it[id] = docId
                it[name] = docName
                it[DoctorsTable.specialty] = specialty
                it[DoctorsTable.description] = description
                it[DoctorsTable.cabinet] = cabinet
                it[phone] = phones[i]
            }
        }

        val times = listOf("09:00", "09:30", "10:00", "10:30", "11:00", "11:30", "14:00", "14:30")
        doctorIds.forEach { docId ->
            repeat(5) { dayOffset ->
                val date = LocalDate.now().plusDays(dayOffset.toLong() + 1).toString()
                times.shuffled().take(4).forEach { slotTime ->
                    TimeSlotsTable.insert {
                        it[id] = UUID.randomUUID().toString()
                        it[doctorId] = docId
                        it[TimeSlotsTable.date] = date
                        it[TimeSlotsTable.time] = slotTime
                        it[isAvailable] = true
                    }
                }
            }
        }
    }
}
