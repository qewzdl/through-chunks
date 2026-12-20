package dev.qewzdl.throughchunks.rendering;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HudPanelTest {
    private final HudPanel panel = new HudPanel(text -> text.getString().length() * 6, 9);

    @Test
    void hiddenFirstGroupLeavesNoDividerOrBlankSpace() {
        panel.separate();
        assertTrue(panel.empty());
        assertEquals(0, panel.height());
        panel.row(Component.literal("Total"), HudPanel.LABEL, Component.literal("1"), HudPanel.VALUE);
        assertEquals(17, panel.height());
    }

    @Test
    void separateColumnsFitWideValues() {
        panel.row(Component.literal("Чанк"), HudPanel.LABEL, Component.literal("-1875000, -1875000"), HudPanel.ACCENT);
        int width = panel.width();
        assertTrue(width > 6 * ("Чанк".length() + "-1875000, -1875000".length()));
        int first = panel.height();
        panel.separate();
        panel.row(Component.literal("Время"), HudPanel.LABEL, Component.literal("126:18:34"), HudPanel.VALUE);
        assertEquals(width, panel.width());
        assertTrue(panel.height() > first + 12);
    }

    @Test
    void progressReservesSpaceWithOrWithoutKeyHint() {
        panel.line(Component.literal("Vote"), HudPanel.ACCENT);
        int before = panel.height();
        panel.progress(0.5);
        int withBar = panel.height();
        assertTrue(withBar > before);
        panel.line(Component.literal("[R]"), HudPanel.VALUE);
        assertTrue(panel.height() >= withBar + 9);
    }
}
