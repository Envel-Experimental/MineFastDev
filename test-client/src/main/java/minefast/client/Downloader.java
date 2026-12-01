package minefast.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Качает файлы игры с официальных серверов Mojang и кладёт их в кэш.
 * Повторный запуск ничего лишнего не скачивает: файлы проверяются по SHA-1.
 */
final class Downloader {

    private static final String ASSET_BASE = "https://resources.download.minecraft.net/";
    private static final int ASSET_THREADS = 16;

    private final HttpClient http = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.ALWAYS)
            .build();
    private final Path root;
    /** В режиме --dry-run ничего не качаем, только собираем команду. */
    private final boolean offline;

    Downloader(Path root, boolean offline) {
        this.root = root;
        this.offline = offline;
    }

    /** Скачивает client.jar и возвращает путь к нему. */
    Path downloadClient(JsonObject version, String versionId) throws Exception {
        JsonObject download = version.getAsJsonObject("downloads").getAsJsonObject("client");
        Path target = root.resolve("versions").resolve(versionId).resolve("client.jar");
        System.out.println("Клиент Minecraft...");
        download(download.get("url").getAsString(), target, download.get("sha1").getAsString());
        return target;
    }

    /**
     * Скачивает нужные библиотеки (включая нативные) и распаковывает
     * нативные файлы. Возвращает список jar-файлов для classpath.
     */
    List<Path> downloadLibraries(JsonObject version, Path nativesDir) throws Exception {
        Path librariesDir = root.resolve("libraries");
        List<Path> classpath = new ArrayList<>();
        System.out.println("Библиотеки...");
        for (JsonElement element : version.getAsJsonArray("libraries")) {
            if (!Rules.allowed(element, Map.of())) {
                continue;
            }
            JsonObject library = element.getAsJsonObject();
            JsonObject downloads = library.getAsJsonObject("downloads");
            if (downloads == null || !downloads.has("artifact")) {
                continue;
            }
            JsonObject artifact = downloads.getAsJsonObject("artifact");
            Path target = librariesDir.resolve(artifact.get("path").getAsString());
            download(artifact.get("url").getAsString(), target, artifact.get("sha1").getAsString());
            classpath.add(target);

            String name = library.get("name").getAsString();
            if (!offline && name.contains(":natives-")) {
                extractNatives(target, nativesDir);
            }
        }
        return classpath;
    }

    /** Скачивает индекс ассетов и сами ассеты (звуки, текстуры, языки). */
    void downloadAssets(JsonObject version) throws Exception {
        if (offline) {
            return;
        }
        JsonObject assetIndex = version.getAsJsonObject("assetIndex");
        String id = assetIndex.get("id").getAsString();
        Path indexFile = root.resolve("assets").resolve("indexes").resolve(id + ".json");
        System.out.println("Индекс ассетов...");
        download(assetIndex.get("url").getAsString(), indexFile, assetIndex.get("sha1").getAsString());

        JsonObject index = VersionManifest.getJson(assetIndex.get("url").getAsString());
        List<Item> items = new ArrayList<>();
        long totalBytes = 0;
        for (Map.Entry<String, JsonElement> entry
                : index.getAsJsonObject("objects").entrySet()) {
            JsonObject object = entry.getValue().getAsJsonObject();
            String hash = object.get("hash").getAsString();
            String url = ASSET_BASE + hash.substring(0, 2) + "/" + hash;
            Path target = root.resolve("assets").resolve("objects")
                    .resolve(hash.substring(0, 2)).resolve(hash);
            items.add(new Item(url, target, hash));
            totalBytes += object.get("size").getAsLong();
        }
        System.out.println("Ассеты (" + items.size() + " файлов, ~"
                + Math.round(totalBytes / 1024 / 1024) + " МБ)...");
        downloadAll(items);
    }

    /** Скачивает конфиг log4j, если он указан в описании версии. */
    Path downloadLogConfig(JsonObject version) throws Exception {
        if (!version.has("logging")) {
            return null;
        }
        JsonObject client = version.getAsJsonObject("logging").getAsJsonObject("client");
        JsonObject file = client.getAsJsonObject("file");
        Path target = root.resolve("logging").resolve(file.get("id").getAsString());
        download(file.get("url").getAsString(), target, file.get("sha1").getAsString());
        return target;
    }

    /** Скачивает один файл, если его ещё нет или он повреждён. */
    void download(String url, Path target, String expectedSha1) throws Exception {
        if (offline) {
            return;
        }
        if (Files.exists(target) && (expectedSha1 == null || expectedSha1.equals(sha1(target)))) {
            return;
        }
        Files.createDirectories(target.getParent());
        Path temp = target.resolveSibling(target.getFileName() + ".part");
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        HttpResponse<Path> response = http.send(request,
                HttpResponse.BodyHandlers.ofFile(temp,
                        StandardOpenOption.CREATE,
                        StandardOpenOption.TRUNCATE_EXISTING,
                        StandardOpenOption.WRITE));
        if (response.statusCode() != 200) {
            Files.deleteIfExists(temp);
            throw new IOException("HTTP " + response.statusCode() + " для " + url);
        }
        if (expectedSha1 != null && !expectedSha1.equals(sha1(temp))) {
            Files.deleteIfExists(temp);
            throw new IOException("Файл повреждён (SHA-1 не совпал): " + url);
        }
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    private void downloadAll(List<Item> items) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(ASSET_THREADS);
        AtomicInteger done = new AtomicInteger();
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (Item item : items) {
                futures.add(pool.submit(() -> {
                    download(item.url, item.target, item.sha1);
                    int count = done.incrementAndGet();
                    if (count % 250 == 0 || count == items.size()) {
                        System.out.println("    " + count + " / " + items.size());
                    }
                    return null;
                }));
            }
            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            pool.shutdown();
        }
    }

    private static void extractNatives(Path jar, Path nativesDir) throws IOException {
        Files.createDirectories(nativesDir);
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : java.util.Collections.list(zip.entries())) {
                String name = entry.getName();
                if (entry.isDirectory() || name.startsWith("META-INF/")) {
                    continue;
                }
                if (!(name.endsWith(".so") || name.endsWith(".dll")
                        || name.endsWith(".dylib") || name.endsWith(".jnilib"))) {
                    continue;
                }
                Path output = nativesDir.resolve(Path.of(name).getFileName().toString());
                try (InputStream in = zip.getInputStream(entry)) {
                    Files.copy(in, output, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    static String sha1(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        try (InputStream in = Files.newInputStream(path)) {
            byte[] buffer = new byte[1 << 16];
            int read;
            while ((read = in.read(buffer)) > 0) {
                digest.update(buffer, 0, read);
            }
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest()) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    private record Item(String url, Path target, String sha1) {
    }
}
