package dev.qewzdl.throughchunks;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

// Dedicated consoles and older clients do not have the current client language pack.
public final class Messages {
    private static final Map<String, String> ENGLISH = load();

    private Messages() {}

    private static Map<String, String> load() {
        var values = new HashMap<String, String>();
        try (var stream = Messages.class.getResourceAsStream("/assets/throughchunks/lang/en_us.json")) {
            Language.loadFromJson(Objects.requireNonNull(stream), values::put);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Map.copyOf(values);
    }

    public static Component text(String key, Object... args) {
        return Component.translatableWithFallback(key, ENGLISH.get(key), args);
    }
}
