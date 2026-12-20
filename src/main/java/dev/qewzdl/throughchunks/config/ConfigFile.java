package dev.qewzdl.throughchunks.config;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

public final class ConfigFile {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().setStrictness(Strictness.STRICT).create();

    private ConfigFile() {}

    public static <T> T read(String name, T defaults, Class<T> type) {
        var file = FabricLoader.getInstance().getConfigDir().resolve(name + ".json");
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, JSON.toJson(defaults), StandardOpenOption.CREATE_NEW);
                return defaults;
            }
            return parse(Files.readString(file), defaults, type);
        } catch (IOException | RuntimeException e) {
            LoggerFactory.getLogger("throughchunks").warn("Using defaults, leaving {} intact", file, e);
            return defaults;
        }
    }

    public static void save(String name, Object value) throws IOException {
        save(FabricLoader.getInstance().getConfigDir().resolve(name + ".json"), value);
    }

    static void save(Path path, Object value) throws IOException {
        Files.createDirectories(path.getParent());
        var temp = Files.createTempFile(path.getParent(), "throughchunks-", ".tmp");
        try {
            Files.writeString(temp, JSON.toJson(value));
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public static JsonObject properties(Object settings) {
        return JSON.toJsonTree(settings).getAsJsonObject();
    }

    public static <T> T replace(T current, String field, Object value, Class<T> type) {
        var settings = properties(current);
        if (!settings.has(field)) throw new IllegalArgumentException(field);
        settings.add(field, JSON.toJsonTree(value));
        return JSON.fromJson(settings, type);
    }

    static <T> T parse(String data, T defaults, Class<T> type) {
        var merged = JSON.toJsonTree(defaults).getAsJsonObject();
        var incoming = JSON.fromJson(data, JsonObject.class);
        for (var key : merged.keySet()) {
            if (!incoming.has(key)) continue;
            var value = incoming.getAsJsonPrimitive(key);
            var original = merged.getAsJsonPrimitive(key);
            if (value.isNumber() != original.isNumber() || value.isBoolean() != original.isBoolean()) {
                throw new IllegalArgumentException("Wrong type for " + key);
            }
            merged.add(key, value);
        }
        return JSON.fromJson(merged, type);
    }
}
