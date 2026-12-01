import java.util.Properties

plugins {
    id("xyz.jpenilla.run-paper") version "3.0.2"
}

// У этого модуля нет кода — это только тестовый сервер.
// Отключаем jar и авто-определение плагина, чтобы run-paper не пытался
// загрузить пустой jar сервера как плагин.
tasks.jar {
    enabled = false
}

runPaper {
    detectPluginJar.set(false)
}

dependencies {
    // Тестовый сервер сам ничего не компилирует — ему нужны только готовые jar.
}

// Все плагины ищем автоматически: любая папка plugins/<Имя> с build.gradle.kts,
// плюс общий модуль common. Новый плагин не нужно нигде регистрировать вручную.
val pluginProjects = buildList {
    add(project(":common"))
    rootProject.file("plugins")
        .listFiles()
        ?.filter { it.isDirectory && File(it, "build.gradle.kts").exists() }
        ?.sortedBy { it.name }
        ?.forEach { add(project(":plugins:${it.name}")) }
}

val copyPlugins = tasks.register<Copy>("copyPlugins") {
    group = "minecraft"
    description = "Копирует собранные плагины в run/plugins тестового сервера."

    dependsOn(pluginProjects.map { "${it.path}:shadowJar" })
    into(layout.projectDirectory.dir("run/plugins"))

    pluginProjects.forEach { proj ->
        from(proj.tasks.named("shadowJar"))
    }
}

tasks.runServer {
    group = "minecraft"
    description = "Запускает тестовый Paper-сервер с примерами плагинов."

    val mcVersion = project.property("mcVersion").toString()
    val runsJavaVersion = project.property("runsJavaVersion").toString().toInt()
    minecraftVersion(mcVersion)

    // Paper 26.x запускается на Java 25. Компилируем и запускаем на 25
    // (Gradle возьмёт нужную JVM из установленных).
    val toolchains = project.extensions.getByType<JavaToolchainService>()
    javaLauncher.set(toolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(runsJavaVersion))
    })

    runDirectory(layout.projectDirectory.dir("run").asFile)
    jvmArgs("-Dcom.mojang.eula.agree=true", "-Xmx2G", "-Xms2G")
    args("--nogui")

    dependsOn(copyPlugins)

    // Dev-сервер работает в offline-mode: заходить можно без аккаунта
    // Microsoft. Это удобно для локальной разработки.
    doFirst {
        val propsFile = layout.projectDirectory.file("run/server.properties").asFile
        propsFile.parentFile.mkdirs()

        val props = Properties()
        if (propsFile.exists()) propsFile.inputStream().use { props.load(it) }

        props.setProperty("online-mode", "false")
        props.setProperty("enforce-secure-profile", "false")
        // Локальная разработка: пускаем на сервер без вайтлиста.
        props.setProperty("white-list", "false")
        props.setProperty("enforce-whitelist", "false")
        if (!props.containsKey("motd")) props.setProperty("motd", "MineFastDev test server")
        if (!props.containsKey("server-port")) props.setProperty("server-port", "25565")
        if (!props.containsKey("level-type")) props.setProperty("level-type", "minecraft:flat")
        if (!props.containsKey("spawn-protection")) props.setProperty("spawn-protection", "0")

        propsFile.outputStream().use { props.store(it, "MineFastDev dev server (offline mode)") }
        logger.lifecycle("==> Тестовый сервер в offline-mode: вход без аккаунта разрешён.")
    }

    // При ./gradlew dev клиент сначала уходит в фон, потом стартует сервер.
    mustRunAfter(rootProject.tasks.named("launchClient"))
}
