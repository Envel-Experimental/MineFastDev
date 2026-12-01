import org.gradle.jvm.toolchain.JavaToolchainService

plugins {
    java
    application
}

dependencies {
    implementation("com.google.code.gson:gson:2.11.0")
}

application {
    mainClass.set("minefast.client.Main")
}

// Запускает загрузчик клиента. Он сам скачивает всё нужное с серверов
// Mojang, запускает Minecraft в offline-режиме и завершается, оставляя
// игру работать отдельным процессом.
tasks.register<JavaExec>("runClient") {
    group = "minecraft"
    description = "Скачивает официальный клиент Minecraft и запускает его (offline)."

    val runDir = layout.projectDirectory.dir("run")
    val toolchains = project.extensions.getByType<JavaToolchainService>()
    val javaExe = toolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(project.property("runsJavaVersion").toString().toInt()))
    }.get().executablePath.asFile.absolutePath

    val mcVersion = project.property("mcVersion").toString()
    val port = project.property("serverPort").toString()
    // ./gradlew dev запускает клиент в фоне, а runClient — прямо в консоли.
    val background = gradle.startParameter.taskNames.any {
        it.contains("launchClient") || it.endsWith("dev")
    }

    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("minefast.client.Main")
    args(
        "--dir", runDir.asFile.absolutePath,
        "--version", mcVersion,
        "--java", javaExe,
        "--server", "localhost:$port",
        "--username", project.findProperty("mcUsername")?.toString()
            ?: System.getenv("MINECRAFT_USERNAME") ?: "Dev"
    )
    if (background) {
        args("--background")
    }
    if (project.hasProperty("dryRun")) {
        args("--dry-run")
    }
}
