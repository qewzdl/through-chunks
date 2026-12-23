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
import dev.qewzdl.throughchunks.network.*;
import dev.qewzdl.throughchunks.rendering.*;
import dev.qewzdl.throughchunks.restriction.Restrictions;
import dev.qewzdl.throughchunks.screen.ThroughChunksSettingsScreen;
import dev.qewzdl.throughchunks.session.GameTimer;
import net.minecraft.sounds.SoundEvents;

public final class ThroughChunksClient implements ClientModInitializer {
    private final ChunkHud hud = new ChunkHud();
    private final TeleportAnimation animation = new TeleportAnimation();
    private GameTimer timer = new GameTimer(0);
    private TeamStatus status;
    private Statistics stats;
    private VoteStatus vote;
    private ClientConfig config;
    private long deadline;
    private long voteEnd;
    private KeyMapping random;
    private KeyMapping settings;
    private int connectedTicks;

    @Override
    public void onInitializeClient() {
        config = ConfigFile.read("throughchunks-client", ClientConfig.DEFAULT, ClientConfig.class);
        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("throughchunks", "controls"));
        random = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.throughchunks.random", InputConstants.KEY_R, category));
        settings = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.throughchunks.settings", InputConstants.KEY_H, category));
        Restrictions.clientView(() -> status);
        ClientPlayNetworking.registerGlobalReceiver(TeamStatus.TYPE, (message, context) -> {
            if (status != null && status.revision() > message.revision()) return;
            status = message;
            if (!status.has(TeamStatus.PARTICIPANT)) animation.reset();
            deadline = System.nanoTime() + message.remainingMillis() * 1_000_000L;
        });
        ClientPlayNetworking.registerGlobalReceiver(Statistics.TYPE, (message, context) -> {
            if (status == null || message.revision() != status.revision()) return;
            stats = message;
            timer = new GameTimer(message.nanos());
            timer.sample(System.nanoTime(), message.running() && !context.client().isPaused());
        });
        ClientPlayNetworking.registerGlobalReceiver(VoteStatus.TYPE, (message, context) -> receiveVote(message));
        ClientPlayNetworking.registerGlobalReceiver(Transition.TYPE, (message, context) -> {
            if (status != null && status.revision() == message.revision()) animation.accept(message, config);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> {
            status = null;
            stats = null;
            vote = null;
            connectedTicks = 0;
            timer = new GameTimer(0);
            animation.reset();
        });
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,
                Identifier.fromNamespaceAndPath("throughchunks", "hud"), this::draw);
        ChunkBorderRenderer.register(this::settings, () -> visible(Minecraft.getInstance()) ? status.bounds() : null,
                animation::alpha);
    }

    private ClientConfig settings() {
        return Minecraft.getInstance().gui.screen() instanceof ThroughChunksSettingsScreen.Preview preview
                ? preview.settings : config;
    }

    private void receiveVote(VoteStatus next) {
        if (status == null || next.revision() != status.revision()) return;
        boolean started = vote == null || vote.id() != next.id() || vote.votes() == 0;
        vote = next;
        voteEnd = timer.nanos() + vote.remainingNanos();
        var client = Minecraft.getInstance();
        if (vote.votes() == 0 || client.player == null) return;
        if (started && config.voteSound()) client.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 1f);
        client.gui.hud.setOverlayMessage(Component.translatable("throughchunks.vote.notice", vote.initiator(),
                vote.votes(), vote.eligible(), vote.percent(), vote.required(),
                Component.translatable(vote.voted() ? "throughchunks.vote.withdraw" : "throughchunks.vote.hint",
                        random.getTranslatedKeyMessage())), false);
    }

    private void tick(Minecraft client) {
        if (client.player == null || client.level == null) return;
        if (++connectedTicks == 100 && !ClientPlayNetworking.canSend(RandomRequest.TYPE)) {
            client.player.connection.getConnection().disconnect(Component.translatable("throughchunks.protocol"));
            return;
        }
        while (settings.consumeClick()) {
            if (client.gui.screen() == null) client.gui.setScreen(new ThroughChunksSettingsScreen(config, next -> config = next));
        }
        while (random.consumeClick()) {
            if (client.gui.screen() == null && visible(client) && ClientPlayNetworking.canSend(RandomRequest.TYPE)) {
                ClientPlayNetworking.send(new RandomRequest(status.revision()));
            }
        }
        if (stats == null) return;
        long now = System.nanoTime();
        timer.sample(now, stats.running() && !client.isPaused());
        if (!visible(client) || !settings().showHud()) return;
        hud.update(settings(), status, stats, vote, client.player.getBlockY(), timer.nanos() / 1_000_000_000L,
                Math.ceilDiv(voteEnd - timer.nanos(), 1_000_000_000L),
                Math.ceilDiv(deadline - now, 1_000_000_000L), random.getTranslatedKeyMessage());
    }

    private boolean visible(Minecraft client) {
        return status != null && status.has(TeamStatus.PARTICIPANT) && client.player != null
                && !client.player.isSpectator() && client.level != null
                && client.level.dimension().identifier().toString().equals(status.dimension());
    }

    private void draw(GuiGraphicsExtractor graphics) {
        var client = Minecraft.getInstance();
        if (visible(client) && !client.gui.hud.isHidden()
                && (client.gui.screen() == null || client.gui.screen() instanceof ThroughChunksSettingsScreen.Preview)) {
            hud.draw(graphics, settings());
        }
    }
}
