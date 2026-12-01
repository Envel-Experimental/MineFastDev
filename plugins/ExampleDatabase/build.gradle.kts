dependencies {
    // API для SQLite живёт в общем модуле.
    compileOnly(project(":common"))

    // Тестам нужны реальные классы общего модуля и драйвер SQLite,
    // потому что они открывают настоящую (временную) базу.
    val sqliteVersion: String by project
    testImplementation(project(":common"))
    testImplementation("org.xerial:sqlite-jdbc:$sqliteVersion")
}
