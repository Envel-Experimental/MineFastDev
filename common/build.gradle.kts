plugins {
    `java-library`
    id("com.gradleup.shadow") version "8.3.5"
}

base {
    archivesName.set("MineFastCommon")
}

dependencies {
    val paperApiVersion: String by project
    val sqliteVersion: String by project

    compileOnly("io.papermc.paper:paper-api:$paperApiVersion")
    implementation("org.xerial:sqlite-jdbc:$sqliteVersion")
}

// Нам нужен только «толстый» shadowJar с драйвером SQLite внутри.
tasks.named<Jar>("jar") {
    enabled = false
}

val shadowJarTask = tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    archiveClassifier.set("")
    mergeServiceFiles()
}

// Обычный jar выключен, поэтому сообщаем Gradle, что именно shadowJar —
// артефакт этого модуля. Иначе задачи-потребители (например, тесты
// ExampleDatabase) читают файл shadowJar, не объявив зависимость, и Gradle
// останавливает сборку с ошибкой про implicit dependency.
listOf("apiElements", "runtimeElements").forEach { configurationName ->
    configurations.named(configurationName) {
        outgoing.artifacts.clear()
        outgoing.artifact(shadowJarTask)
    }
}

tasks.assemble {
    dependsOn(shadowJarTask)
}
