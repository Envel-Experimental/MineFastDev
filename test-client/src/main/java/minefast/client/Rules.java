package minefast.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Map;

/**
 * Проверяет блок "rules" из описания версии: подходит ли библиотека или
 * аргумент для текущей операционной системы.
 */
final class Rules {

    private Rules() {
    }

    static String osName() {
        String os = System.getProperty("os.name").toLowerCase();
        if (os.contains("win")) {
            return "windows";
        }
        if (os.contains("mac") || os.contains("darwin")) {
            return "osx";
        }
        return "linux";
    }

    static String arch() {
        String arch = System.getProperty("os.arch").toLowerCase();
        if (arch.equals("amd64") || arch.equals("x86_64")) {
            return "x86_64";
        }
        if (arch.equals("aarch64") || arch.equals("arm64")) {
            return "arm64";
        }
        return arch;
    }

    /** Имеет ли элемент (библиотека или аргумент) правила, разрешающие его нам. */
    static boolean allowed(JsonElement element, Map<String, Boolean> features) {
        if (element == null || !element.isJsonObject()) {
            return true;
        }
        JsonObject object = element.getAsJsonObject();
        if (!object.has("rules")) {
            return true;
        }
        boolean allow = false;
        for (JsonElement ruleElement : object.getAsJsonArray("rules")) {
            if (matches(ruleElement.getAsJsonObject(), features)) {
                allow = "allow".equals(ruleElement.getAsJsonObject().get("action").getAsString());
            }
        }
        return allow;
    }

    private static boolean matches(JsonObject rule, Map<String, Boolean> features) {
        if (rule.has("os")) {
            JsonObject os = rule.getAsJsonObject("os");
            if (os.has("name") && !os.get("name").getAsString().equals(osName())) {
                return false;
            }
            if (os.has("arch") && !os.get("arch").getAsString().equals(arch())) {
                return false;
            }
        }
        if (rule.has("features")) {
            for (Map.Entry<String, JsonElement> feature
                    : rule.getAsJsonObject("features").entrySet()) {
                boolean wanted = feature.getValue().getAsBoolean();
                if (features.getOrDefault(feature.getKey(), false) != wanted) {
                    return false;
                }
            }
        }
        return true;
    }
}
