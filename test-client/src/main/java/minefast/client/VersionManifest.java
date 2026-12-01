package minefast.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

/**
 * Находит описание нужной версии Minecraft в манифесте Mojang.
 * Ничего не хранит у себя — только скачивает JSON-описания.
 */
final class VersionManifest {

    private static final String MANIFEST_URL =
            "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.ALWAYS)
            .build();

    private VersionManifest() {
    }

    /** Возвращает JSON-описание версии, например "26.3". */
    static JsonObject resolve(String versionId) throws Exception {
        JsonObject manifest = getJson(MANIFEST_URL);
        for (JsonElement element : manifest.getAsJsonArray("versions")) {
            JsonObject version = element.getAsJsonObject();
            if (versionId.equals(version.get("id").getAsString())) {
                return getJson(version.get("url").getAsString());
            }
        }
        throw new IllegalStateException(
                "Версия Minecraft " + versionId + " не найдена в манифесте Mojang.");
    }

    static JsonObject getJson(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        HttpResponse<String> response =
                HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IOException("HTTP " + response.statusCode() + " для " + url);
        }
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }
}
