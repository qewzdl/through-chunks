package dev.qewzdl.throughchunks.config;

public record ClientConfig(boolean showChunkBorder, boolean showHud, String borderColor,
                           double borderOpacity, boolean animateBorder) {
    public static final ClientConfig DEFAULT = new ClientConfig(true, true, "#55D9FF", 0.22, true);

    public ClientConfig {
        if (!borderColor.matches("#[0-9a-fA-F]{6}") || !(borderOpacity >= 0 && borderOpacity <= 1)) {
            throw new IllegalArgumentException("Invalid border style");
        }
    }
}
