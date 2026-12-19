package dev.qewzdl.throughchunks.config;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.nio.file.Files;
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
