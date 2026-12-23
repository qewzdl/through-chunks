package dev.qewzdl.throughchunks.config;

public record ClientConfig(boolean showChunkBorder, boolean showHud, String borderColor,
                           double borderOpacity, boolean animateBorder, boolean showCoordinates, boolean showPlayerY,
                           boolean showTimer, boolean showRandom, boolean showTotal, boolean showCooldown,
                           boolean showHints, boolean showVoting, boolean showBackground, String position,
                           double scale, double opacity, int offsetX, int offsetY, boolean transitions,
                           boolean teleportSound, boolean voteSound) {
    public static final ClientConfig DEFAULT = new ClientConfig(true, true, "#55D9FF", 0.22, true, true,
            true, true, true, true, true, true, true, true, "topLeft", 1, 1, 7, 7, true, true, true);

    public ClientConfig {
        if (!borderColor.matches("#[0-9a-fA-F]{6}") || !(borderOpacity >= 0 && borderOpacity <= 1)
                || !position.matches("(top|bottom)(Left|Right)") || !(scale >= 0.5 && scale <= 2)
                || !(opacity >= 0 && opacity <= 1) || offsetX < 0 || offsetY < 0 || offsetX > 500 || offsetY > 500) {
            throw new IllegalArgumentException("Invalid HUD or border style");
        }
    }

    public ClientConfig with(String field, Object value) {
        return ConfigFile.replace(this, field, value, ClientConfig.class);
    }
}
