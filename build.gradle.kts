plugins {
    application
    kotlin("jvm") version "2.2.20"
    id("io.gitlab.arturbosch.detekt") version "1.23.8"
}

group = "org.example"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.xerial:sqlite-jdbc:3.47.2.0")
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}
kotlin {
    jvmToolchain(17)
}
detekt {
    toolVersion = "1.23.8"
    buildUponDefaultConfig = true
    ignoreFailures = false
}

application {
    mainClass.set("jukebox.cli.MainKt")
    applicationName = "dorm-jukebox"
}
