plugins {
    application
    kotlin("jvm") version "2.2.20"
    id("io.gitlab.arturbosch.detekt") version "1.23.8"
    id("com.gradleup.shadow") version "9.2.2"
}

group = "org.example"
version = providers.gradleProperty("releaseVersion").getOrElse("1.0-SNAPSHOT")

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

// Keep runtime dependencies and service providers in the standalone release JAR.
tasks.shadowJar {
    archiveBaseName.set("dorm-jukebox")
    archiveClassifier.set("")
    manifest {
        attributes(
            "Main-Class" to application.mainClass.get(),
            "Implementation-Version" to project.version.toString(),
        )
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    filesMatching("META-INF/services/**") {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }
    mergeServiceFiles()
    exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA")
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
