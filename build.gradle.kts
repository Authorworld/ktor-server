plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.shadow)
    application
}

group = "com.clinic.server"
version = "1.0.0"

application {
    mainClass.set("com.clinic.server.ApplicationKt")
}

kotlin {
    jvmToolchain(17)
}

val ktorVersion = "2.3.12"
val exposedVersion = "0.51.1"

dependencies {
    implementation("io.ktor:ktor-server-core-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-netty-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-content-negotiation-jvm:$ktorVersion")
    implementation("io.ktor:ktor-serialization-kotlinx-json-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-auth-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-auth-jwt-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-cors-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-status-pages-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-call-logging-jvm:$ktorVersion")

    implementation("org.jetbrains.exposed:exposed-core:$exposedVersion")
    implementation("org.jetbrains.exposed:exposed-jdbc:$exposedVersion")

    // PostgreSQL
    implementation("org.postgresql:postgresql:42.7.4")
    // H2 Database (for easy local start)
    implementation("com.h2database:h2:2.2.224")

    // Connection pool
    implementation("com.zaxxer:HikariCP:5.1.0")

    implementation("org.mindrot:jbcrypt:0.4")
    implementation("ch.qos.logback:logback-classic:1.4.14")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
}

// Fat JAR: всё в одном файле для деплоя на VPS
tasks.shadowJar {
    archiveBaseName.set("clinic-server")
    archiveClassifier.set("")
    archiveVersion.set("1.0.0")
    manifest {
        attributes["Main-Class"] = "com.clinic.server.ApplicationKt"
        attributes["Implementation-Version"] = project.version
    }
    // Объединить service-файлы Netty/Ktor (нужно для корректной работы)
    mergeServiceFiles()
}

// Сборка fat JAR вместо обычного при вызове `build`
tasks.build {
    dependsOn(tasks.shadowJar)
}

// Автоматически читать .env из корня проекта при локальном запуске через `./gradlew :ktor-server:run`
tasks.named<JavaExec>("run") {
    val envFile = rootProject.file(".env")
    if (envFile.exists()) {
        envFile.readLines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") && it.contains("=") }
            .forEach { line ->
                val idx = line.indexOf('=')
                val key = line.substring(0, idx).trim()
                val value = line.substring(idx + 1).trim()
                environment(key, value)
            }
    }
}
