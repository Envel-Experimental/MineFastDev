plugins {
    id("com.gradleup.shadow") version "8.3.5" apply false
    id("xyz.jpenilla.run-paper") version "3.0.2" apply false
}

group = "minefast"
version = "1.0.0"

allprojects {
    group = "minefast"
    version = "1.0.0"

    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

subprojects {
    // Промежуточный проект ":plugins" — просто папка с плагинами, кода в нём нет.
    if (path == ":plugins") {
        return@subprojects
    }

    apply(plugin = "java")

    val javaVersion = property("javaVersion").toString().toInt()

    extensions.configure<JavaPluginExtension> {
        sourceCompatibility = JavaVersion.toVersion(javaVersion)
        targetCompatibility = JavaVersion.toVersion(javaVersion)
        // Если нужной JDK нет — Gradle скачает её сам (см. settings.gradle.kts).
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(javaVersion))
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(javaVersion)
    }

    // Красивое имя jar-файла: ExampleBasic-1.0.0.jar, MineFastCommon-1.0.0.jar
    extensions.configure<org.gradle.api.plugins.BasePluginExtension> {
        archivesName.set(if (path == ":common") "MineFastCommon" else name)
    }

    if (path != ":test-server" && path != ":test-client") {
        // Paper API есть у common и у всех плагинов одинаково.
        dependencies {
            "compileOnly"("io.papermc.paper:paper-api:${property("paperApiVersion")}")
            "testImplementation"("io.papermc.paper:paper-api:${property("paperApiVersion")}")
            "testImplementation"("org.junit.jupiter:junit-jupiter:5.11.0")
            "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
        }

        tasks.withType<Test>().configureEach {
            useJUnitPlatform()
        }

        // Подставляет ${version} из Gradle в plugin.yml.
        tasks.named<ProcessResources>("processResources") {
            filesMatching("plugin.yml") {
                expand("version" to project.version)
            }
        }
    }

    // Все плагины собираются в один «толстый» jar с зависимостями.
    if (path.startsWith(":plugins:")) {
        apply(plugin = "com.gradleup.shadow")
        // Обычный jar отключаем: нам нужен только «толстый» shadowJar.
        tasks.named<Jar>("jar") { enabled = false }
        tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
            archiveClassifier.set("")
            mergeServiceFiles()
        }
        tasks.named("assemble") {
            dependsOn("shadowJar")
        }
    }
}

// ── Модули, которые попадают в релиз ────────────────────────────────────
val pluginModules: List<Project> by lazy {
    subprojects
        .filter { it.path.startsWith(":plugins:") || it.name == "common" }
        .sortedBy { it.path }
}

// ── Команды Gradle ──────────────────────────────────────────────────────

tasks.register("buildAll") {
    group = "minecraft"
    description = "Собирает общий API и все плагины."
    dependsOn(pluginModules.map { "${it.path}:build" })
}

tasks.register("assembleAll") {
    group = "minecraft"
    description = "Собирает jar-файлы без запуска тестов."
    dependsOn(pluginModules.map { "${it.path}:assemble" })
}

tasks.register("cleanAll") {
    group = "minecraft"
    description = "Удаляет build/ у всех модулей и папку releases/."
    dependsOn(pluginModules.map { "${it.path}:clean" })
    doLast {
        delete(layout.projectDirectory.dir("releases"))
    }
}

tasks.register("release") {
    group = "minecraft"
    description = "Собирает все плагины и складывает готовые jar в папку releases/."
    dependsOn("buildAll")

    doLast {
        val releaseDir = layout.projectDirectory.dir("releases").asFile
        releaseDir.deleteRecursively()
        releaseDir.mkdirs()

        pluginModules.forEach { module ->
            val libsDir = module.layout.buildDirectory.dir("libs").get().asFile
            libsDir.listFiles { file ->
                file.isFile &&
                    file.extension == "jar" &&
                    !file.name.contains("-plain") &&
                    !file.name.contains("-sources") &&
                    !file.name.contains("-javadoc")
            }?.forEach { jar ->
                jar.copyTo(File(releaseDir, jar.name), overwrite = true)
                println("  + ${jar.name}")
            }
        }

        println()
        println("Готово! Jar-файлы лежат в: ${releaseDir.absolutePath}")
    }
}

tasks.register("runServer") {
    group = "minecraft"
    description = "Запускает тестовый Paper-сервер со всеми плагинами."
    dependsOn(":test-server:runServer")
}

// Скачивает официальный клиент с серверов Mojang и запускает его (offline).
tasks.register("runClient") {
    group = "minecraft"
    description = "Скачивает клиент с серверов Mojang и запускает его (без аккаунта)."
    dependsOn(":test-client:runClient")
}

// То же самое, но используется командой dev.
val launchClient = tasks.register("launchClient") {
    group = "minecraft"
    description = "Скачивает и запускает клиент (используется командой dev)."
    dependsOn(":test-client:runClient")
}

tasks.register("dev") {
    group = "minecraft"
    description = "Собирает всё, открывает клиент в фоне и запускает сервер в этой консоли."
    dependsOn(launchClient, "runServer")
}

// Сервер должен стартовать уже после того, как клиент ушёл в фон.
tasks.named("runServer") {
    mustRunAfter(launchClient)
}

tasks.register("info") {
    group = "minecraft"
    description = "Показывает версии и список модулей."
    doLast {
        println("MineFastDev ${project.version}")
        println("Minecraft : ${project.property("mcVersion")}")
        println("Paper API : ${project.property("paperApiVersion")}")
        println("Java      : ${project.property("javaVersion")}+")
        println()
        println("Модули:")
        pluginModules.forEach { println("  - ${it.path}") }
    }
}
