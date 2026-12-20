package dev.qewzdl.throughchunks.rendering;

import dev.qewzdl.throughchunks.config.ClientConfig;
import dev.qewzdl.throughchunks.network.*;
import dev.qewzdl.throughchunks.session.GameTimer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

import static dev.qewzdl.throughchunks.rendering.HudPanel.*;

public final class ChunkHud {
    private static final int PANEL_GAP = 4;
    private static final int STATS_WIDTH = 108;
    private HudPanel stats;
    private HudPanel action;
    private Display last;

    private record Display(ClientConfig config, TeamStatus status, Statistics stats, VoteStatus vote,
                           long seconds, long remaining, long cooldown, Component key, Language language) {}

    private static Component text(String key, Object... values) {
        return Component.translatable("throughchunks." + key, values);
    }

    public void update(ClientConfig config, TeamStatus status, Statistics data, VoteStatus vote,
                       long seconds, long remaining, long cooldown, Component random) {
        var display = new Display(config, status, data, vote, config.showTimer() ? seconds : 0,
                Math.max(remaining, 0), Math.max(cooldown, 0), random, Language.getInstance());
        if (display.equals(last)) return;
        last = display;
        var font = Minecraft.getInstance().font;
        stats = new HudPanel(font::width, font.lineHeight);
        action = new HudPanel(font::width, font.lineHeight);
        if (config.showCoordinates()) {
            stats.row(text("chunk"), LABEL, text("coordinates", status.x(), status.z()), ACCENT);
        }
        if (config.showTimer()) {
            stats.row(text("time"), LABEL, Component.literal(GameTimer.format(seconds)), VALUE);
        }
        if (config.showTotal() || config.showRandom()) stats.separate();
        if (config.showTotal()) stats.row(text("total"), LABEL, Component.literal(Long.toString(data.total())), VALUE);
        if (config.showRandom()) stats.row(text("random"), LABEL, Component.literal(Long.toString(data.random())), VALUE);

        var key = random.copy().withColor(ACCENT);
        if (status.searching()) action.line(text("search"), WAIT);
        else if (vote != null && vote.votes() > 0 && remaining > 0) {
            if (config.showVoting()) {
                action.row(text("vote.title"), ACCENT, text("vote.remaining", remaining), WAIT);
                action.row(text("vote.progress", vote.votes(), vote.eligible(), vote.percent()), VALUE,
                        text("vote.required", vote.required()), LABEL);
                action.progress((double) vote.votes() / vote.eligible());
            }
            if (config.showHints()) action.line(text(vote.voted() ? "vote.withdraw" : "vote.hint", key), VALUE);
        } else if (!status.has(TeamStatus.RANDOM)) {
            if (config.showHints()) action.line(text("disabled"), LABEL);
        } else if (cooldown > 0) {
            if (config.showCooldown()) action.line(text("cooldown", cooldown), WAIT);
        } else if (config.showHints()) action.line(text("hint", key), VALUE);
    }

    public void draw(GuiGraphicsExtractor graphics, ClientConfig config) {
        if (!config.showHud() || config.opacity() <= 0 || last == null || stats.empty() && action.empty()) return;
        var client = Minecraft.getInstance();
        int statsWidth = stats.empty() ? 0 : Math.max(STATS_WIDTH, stats.width());
        int width = Math.max(statsWidth, action.width());
        int gap = stats.empty() || action.empty() ? 0 : PANEL_GAP;
        int height = stats.height() + gap + action.height();
        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        boolean right = config.position().endsWith("Right");
        boolean bottom = config.position().startsWith("bottom");
        int topMargin = right && !client.player.getActiveEffects().isEmpty() ? 56 : 4;
        int bottomMargin = bottom ? 64 : 4;
        float scale = (float) Math.min(config.scale(), Math.min((screenWidth - 8.0) / width,
                (screenHeight - bottomMargin - topMargin) / (double) height));
        if (scale <= 0) return;
        int maxX = screenWidth - (int) Math.round(width * scale);
        int maxY = screenHeight - (int) Math.round(height * scale);
        int x = Math.clamp(right ? maxX - config.offsetX() : config.offsetX(), 4, maxX - 4);
        int y = Math.clamp(bottom ? maxY - bottomMargin - config.offsetY() : config.offsetY(), topMargin, maxY - bottomMargin);
        int alpha = (int) Math.round(config.opacity() * 255);
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y).scale(scale);
        // Keep the statistics anchored when an action needs extra room.
        int actionTop = bottom ? 0 : stats.height() + gap;
        action.draw(graphics, client.font, actionTop, width, alpha, config.showBackground());
        if (right) pose.translate(width - statsWidth, 0);
        int statsTop = bottom ? action.height() + gap : 0;
        stats.draw(graphics, client.font, statsTop, statsWidth, alpha, config.showBackground());
        pose.popMatrix();
    }
}
