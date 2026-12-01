package minefast.client;

import com.google.gson.JsonObject;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

/**
 * Скачивает официальный клиент Minecraft с серверов Mojang и запускает его
 * в offline-режиме (без входа в аккаунт Microsoft). Нужен только для
 * локальной разработки и проверки плагинов.
 *
 * NOT AN OFFICIAL MINECRAFT PRODUCT.
 * NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
 */
public final class Main {

    public static void main(String[] args) throws Exception {
        Map<String, String> options = parse(args);
        String versionId = required(options, "version");
        Path root = Paths.get(options.getOrDefault("dir", "run")).toAbsolutePath();
        Path gameDir = root.resolve("game");
        Path nativesDir = root.resolve("natives");
        String javaExecutable = options.getOrDefault("java", "java");
        String username = options.getOrDefault("username", "Dev");
        String server = options.get("server");
        boolean dryRun = options.containsKey("dry-run");
        boolean background = options.containsKey("background");

        System.out.println(banner());

        JsonObject version = VersionManifest.resolve(versionId);
        Downloader downloader = new Downloader(root, dryRun);

        List<Path> classpath = downloader.downloadLibraries(version, nativesDir);
        classpath.add(downloader.downloadClient(version, versionId));
        downloader.downloadAssets(version);
        Path logConfig = downloader.downloadLogConfig(version);

        String assetsIndexId = version.getAsJsonObject("assetIndex").get("id").getAsString();
        Arguments.JavaLaunchContext context = new Arguments.JavaLaunchContext(
                username,
                versionId,
                gameDir,
                root.resolve("assets"),
                assetsIndexId,
                nativesDir,
                classpath.stream().map(path -> path.toAbsolutePath().toString()).toList(),
                logConfig,
                server);

        List<String> command = Arguments.build(version, context, javaExecutable, server != null);

        if (dryRun) {
            System.out.println(String.join(" ", command));
            return;
        }

        spawn(command, gameDir, root, background);
    }

    private static void spawn(List<String> command, Path gameDir, Path root, boolean background)
            throws Exception {
        Files.createDirectories(gameDir);
        ProcessBuilder builder = new ProcessBuilder(command)
                .directory(gameDir.toFile())
                .redirectErrorStream(true);

        Process process;
        if (background) {
            // Для ./gradlew dev: клиент уходит в фон, консоль нужна серверу.
            Path log = root.resolve("client.log");
            builder.redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()));
            process = builder.start();
            System.out.println("Клиент запущен в фоне (PID " + process.pid() + ").");
            System.out.println("Лог клиента: " + log.toAbsolutePath());
        } else {
            // Обычный запуск: лог клиента виден прямо в этой консоли.
            builder.inheritIO();
            process = builder.start();
            System.out.println("Клиент запущен (PID " + process.pid() + ").");
        }

        System.out.println();
        System.out.println("NOT AN OFFICIAL MINECRAFT PRODUCT.");
        System.out.println("NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.");
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> options = new HashMap<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.startsWith("--")) {
                String key = arg.substring(2);
                if (i + 1 < args.length && !args[i + 1].startsWith("--")) {
                    options.put(key, args[++i]);
                } else {
                    options.put(key, "");
                }
            }
        }
        return options;
    }

    private static String required(Map<String, String> options, String key) {
        String value = options.get(key);
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("Не указан параметр --" + key);
        }
        return value;
    }

    private static String banner() {
        return """
                ────────────────────────────────────────────────────────────
                  MineFastDev — запуск тестового клиента Minecraft
                  Версия берётся из gradle.properties (mcVersion).
                  Клиент скачивается с официальных серверов Mojang.
                  Нужна лицензионная копия Minecraft: Java Edition.
                ────────────────────────────────────────────────────────────
                NOT AN OFFICIAL MINECRAFT PRODUCT.
                NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
                ────────────────────────────────────────────────────────────""";
    }
}
