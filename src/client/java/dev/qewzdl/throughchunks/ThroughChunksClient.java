package dev.qewzdl.throughchunks;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.platform.InputConstants;
import dev.qewzdl.throughchunks.config.ClientConfig;
import dev.qewzdl.throughchunks.config.ConfigFile;
import dev.qewzdl.throughchunks.network.RandomRequest;
import dev.qewzdl.throughchunks.network.TeamStatus;
import dev.qewzdl.throughchunks.rendering.ChunkBorderRenderer;
import dev.qewzdl.throughchunks.restriction.Restrictions;

public final class ThroughChunksClient implements ClientModInitializer {
    private TeamStatus status;
    private long deadline;
    private KeyMapping random;

    @Override
    public void onInitializeClient() {
        var config = ConfigFile.read("throughchunks-client", ClientConfig.DEFAULT, ClientConfig.class);
        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("throughchunks", "controls"));
        random = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.throughchunks.random", InputConstants.KEY_R, category));
        Restrictions.clientView(() -> status);
        ClientPlayNetworking.registerGlobalReceiver(TeamStatus.TYPE, (message, context) -> {
            status = message;
            deadline = System.nanoTime() + message.remainingMillis() * 1_000_000L;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> status = null);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (random.consumeClick()) {
                if (client.gui.screen() == null && visible(client) && ClientPlayNetworking.canSend(RandomRequest.TYPE)) {
                    ClientPlayNetworking.send(RandomRequest.INSTANCE);
                }
            }
        });
        if (config.showHud()) HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,
                Identifier.fromNamespaceAndPath("throughchunks", "hud"), this::hud);
        if (config.showChunkBorder()) ChunkBorderRenderer.register(config,
                () -> visible(Minecraft.getInstance()) ? status.bounds() : null);
    }

    private boolean visible(Minecraft client) {
        return status != null && status.has(TeamStatus.PARTICIPANT) && client.player != null
                && !client.player.isSpectator() && client.level != null
                && client.level.dimension().identifier().toString().equals(status.dimension());
    }

    private void hud(GuiGraphicsExtractor graphics) {
        var client = Minecraft.getInstance();
        if (!visible(client) || client.gui.hud.isHidden()) return;
        long seconds = Math.ceilDiv(deadline - System.nanoTime(), 1_000_000_000L);
        Component action;
        if (status.searching()) action = Component.translatable("throughchunks.search");
        else if (!status.has(TeamStatus.RANDOM)) action = Component.translatable("throughchunks.disabled");
        else if (seconds > 0) action = Component.translatable("throughchunks.cooldown", seconds);
        else action = Component.translatable("throughchunks.hint", random.getTranslatedKeyMessage());
        var title = Component.translatable("throughchunks.chunk", status.x(), status.z());
        graphics.text(client.font, title, 7, 7, 0xff79e2ff);
        graphics.text(client.font, action, 7, 9 + client.font.lineHeight, 0xfff0f8ff);
    }
}
