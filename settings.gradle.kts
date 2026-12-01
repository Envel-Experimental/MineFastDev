pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

// Если нужной JDK нет на компьютере, Gradle скачает её сам.
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "MineFastDev"

include("common")
include("test-server")
include("test-client")

// Любая папка внутри plugins/ с файлом build.gradle.kts
// автоматически становится модулем проекта.
File(rootProject.projectDir, "plugins")
    .listFiles()
    ?.filter { it.isDirectory && File(it, "build.gradle.kts").exists() }
    ?.sortedBy { it.name }
    ?.forEach { include("plugins:${it.name}") }
