plugins {
    kotlin("jvm") version "2.4.21"
    application
}

group = "goose"
version = "0.1.0"

repositories {
    mavenCentral()
}

val ktorVersion = "3.6.1"

dependencies {
    implementation("io.ktor:ktor-server-core:$ktorVersion")
    // CIO er ren Kotlin og bruker mindre minne enn Netty – fint for små containere.
    implementation("io.ktor:ktor-server-cio:$ktorVersion")
    implementation("io.ktor:ktor-server-html-builder:$ktorVersion")
    implementation("io.ktor:ktor-server-call-logging:$ktorVersion")
    implementation("io.ktor:ktor-server-compression:$ktorVersion")
    implementation("ch.qos.logback:logback-classic:1.6.6")
    // Inneholder native biblioteker for macOS, Linux (glibc og musl/Alpine) og Windows.
    implementation("org.xerial:sqlite-jdbc:3.54.1.0")
    implementation("org.postgresql:postgresql:42.7.15")
    // Postgres er en nettverkstjeneste: en liten pool sparer oppkoblingstid per forespørsel.
    implementation("com.zaxxer:HikariCP:7.1.0")
    // Community-utgaven (FSL-1.1-ALv2 fra 5.0).
    implementation("org.liquibase:liquibase-core:5.0.4")

    testImplementation("io.ktor:ktor-server-test-host:$ktorVersion")
    testImplementation("org.testcontainers:testcontainers-postgresql:2.0.5")
    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(25)
}

application {
    mainClass.set("goose.ApplicationKt")
}

tasks.test {
    useJUnitPlatform()
}
