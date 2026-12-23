package dev.qewzdl.throughchunks.rendering;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

final class HudPanel {
    static final int LABEL = 0xbacada;
    static final int VALUE = 0xf7fbff;
    static final int ACCENT = 0x79e2ff;
    static final int WAIT = 0xffd38a;
    private static final int PADDING = 4;
    private static final int COLUMN_GAP = 12;
    private static final int ROW_GAP = 3;

    private record Row(int y, Component left, int color, Component right, int rightWidth, int rightColor) {}

    private final List<Row> rows = new ArrayList<>();
    private final ToIntFunction<Component> measure;
    private final int lineHeight;
    private int width;
    private int height;
    private int divider = -1;
    private int bar = -1;
    private double progress;

    HudPanel(ToIntFunction<Component> measure, int lineHeight) {
        this.measure = measure;
        this.lineHeight = lineHeight;
    }

    int width() { return width; }
    int height() { return height; }
    boolean empty() { return rows.isEmpty(); }

    void line(Component text, int color) {
        row(text, color, Component.empty(), VALUE);
    }

    void row(Component label, int color, Component value, int valueColor) {
        int valueWidth = measure.applyAsInt(value);
        int gap = valueWidth == 0 ? 0 : COLUMN_GAP;
        int y = empty() ? PADDING : height - PADDING + ROW_GAP;
        rows.add(new Row(y, label, color, value, valueWidth, valueColor));
        width = Math.max(width, 2 * PADDING + measure.applyAsInt(label) + gap + valueWidth);
        height = y + lineHeight + PADDING;
    }

    void separate() {
        if (empty()) return;
        divider = height - PADDING + 3;
        height += 5;
    }

    void progress(double fraction) {
        bar = height - PADDING + 2;
        height += 7;
        progress = Math.clamp(fraction, 0, 1);
    }

    void draw(GuiGraphicsExtractor graphics, Font font, int left, int top, int panelWidth, int alpha, boolean background) {
        if (empty()) return;
        if (background) graphics.fill(left, top, left + panelWidth, top + height, (alpha * 2 / 3) << 24 | 0x0c1520);
        int start = left + PADDING;
        int right = left + panelWidth - PADDING;
        if (divider >= 0) {
            graphics.fill(start, top + divider, right, top + divider + 1, (alpha / 3) << 24 | LABEL);
        }
        if (bar >= 0) {
            int fill = (int) Math.round((right - start) * progress);
            graphics.fill(start, top + bar, right, top + bar + 3, alpha << 24 | 0x405466);
            graphics.fill(start, top + bar, start + fill, top + bar + 3, alpha << 24 | ACCENT);
        }
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            graphics.text(font, row.left, start, top + row.y, alpha << 24 | row.color);
            if (row.rightWidth > 0) {
                graphics.text(font, row.right, right - row.rightWidth, top + row.y, alpha << 24 | row.rightColor);
            }
        }
    }
}
