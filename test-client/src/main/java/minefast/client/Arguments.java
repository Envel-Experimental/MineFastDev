package minefast.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Собирает командную строку для запуска клиента Minecraft в offline-режиме. */
final class Arguments {

    private Arguments() {
    }

    static List<String> build(
            JsonObject version,
            JavaLaunchContext context,
            String javaExecutable,
            boolean quickPlay) {

        Map<String, String> placeholders = placeholders(context, quickPlay);
        Map<String, Boolean> features = new HashMap<>();
        features.put("is_quick_play_multiplayer", quickPlay);

        List<String> command = new ArrayList<>();
        command.add(javaExecutable);

        // 1. Память и системные JVM-флаги (default-user-jvm).
        if (version.has("arguments")) {
            add(defaultUserJvm(version), command, placeholders, features);
            add(version.getAsJsonObject("arguments").getAsJsonArray("jvm"),
                    command, placeholders, features);
        }

        // 2. Конфиг логирования.
        if (context.logConfig != null) {
            command.add("-Dlog4j.configurationFile=" + context.logConfig.toAbsolutePath());
        }

        // 3. Главный класс игры.
        command.add(version.get("mainClass").getAsString());

        // 4. Аргументы самой игры.
        add(version.getAsJsonObject("arguments").getAsJsonArray("game"),
                command, placeholders, features);

        return command;
    }

    private static JsonArray defaultUserJvm(JsonObject version) {
        JsonObject arguments = version.getAsJsonObject("arguments");
        return arguments.has("default-user-jvm")
                ? arguments.getAsJsonArray("default-user-jvm")
                : new JsonArray();
    }

    private static Map<String, String> placeholders(JavaLaunchContext context, boolean quickPlay) {
        Map<String, String> map = new HashMap<>();
        map.put("auth_player_name", context.username);
        map.put("version_name", context.versionId);
        map.put("game_directory", context.gameDir.toAbsolutePath().toString());
        map.put("assets_root", context.assetsDir.toAbsolutePath().toString());
        map.put("assets_index_name", context.assetsIndexId);
        map.put("auth_uuid", offlineUuid(context.username));
        map.put("auth_access_token", "0");
        map.put("clientid", "0");
        map.put("auth_xuid", "0");
        map.put("version_type", "MineFastDev");
        map.put("natives_directory", context.nativesDir.toAbsolutePath().toString());
        map.put("launcher_name", "MineFastDev");
        map.put("launcher_version", "1.0.0");
        map.put("classpath", String.join(File.pathSeparator, context.classpath));
        if (quickPlay) {
            map.put("quickPlayMultiplayer", context.serverAddress);
        }
        return map;
    }

    /**
     * UUID офлайн-игрока. Mojang использует версию 3 (на основе имени),
     * поэтому сервер в online-mode=false узнаёт игрока по никнейму.
     */
    static String offlineUuid(String username) {
        return UUID.nameUUIDFromBytes(
                ("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8)).toString();
    }

    private static void add(
            JsonArray elements,
            List<String> command,
            Map<String, String> placeholders,
            Map<String, Boolean> features) {

        for (JsonElement element : elements) {
            if (!element.isJsonObject()) {
                command.add(substitute(element.getAsString(), placeholders));
                continue;
            }
            JsonObject object = element.getAsJsonObject();
            if (!Rules.allowed(object, features)) {
                continue;
            }
            JsonElement valueElement = object.get("value");
            if (valueElement.isJsonArray()) {
                for (JsonElement part : valueElement.getAsJsonArray()) {
                    String value = substitute(part.getAsString(), placeholders);
                    if (value != null && !value.isEmpty()) {
                        command.add(value);
                    }
                }
            } else {
                String value = substitute(valueElement.getAsString(), placeholders);
                if (value != null && !value.isEmpty()) {
                    command.add(value);
                }
            }
        }
    }

    private static String substitute(String value, Map<String, String> placeholders) {
        String result = value;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace("${" + entry.getKey() + "}", entry.getValue());
        }
        return result;
    }

    /** Всё, что нужно для сборки аргументов. */
    static final class JavaLaunchContext {
        final String username;
        final String versionId;
        final Path gameDir;
        final Path assetsDir;
        final String assetsIndexId;
        final Path nativesDir;
        final List<String> classpath;
        final Path logConfig;
        final String serverAddress;

        JavaLaunchContext(String username, String versionId, Path gameDir, Path assetsDir,
                          String assetsIndexId, Path nativesDir, List<String> classpath,
                          Path logConfig, String serverAddress) {
            this.username = username;
            this.versionId = versionId;
            this.gameDir = gameDir;
            this.assetsDir = assetsDir;
            this.assetsIndexId = assetsIndexId;
            this.nativesDir = nativesDir;
            this.classpath = classpath;
            this.logConfig = logConfig;
            this.serverAddress = serverAddress;
        }
    }
}
