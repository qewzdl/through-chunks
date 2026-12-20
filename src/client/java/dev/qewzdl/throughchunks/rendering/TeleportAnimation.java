package dev.qewzdl.throughchunks.rendering;

import dev.qewzdl.throughchunks.config.ClientConfig;
import dev.qewzdl.throughchunks.network.Transition;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;

public final class TeleportAnimation {
    private long operation;
    private long start;
    private boolean leaving;
    private double initial;

    public void reset() {
        operation = 0;
        start = 0;
        leaving = false;
    }

    public void accept(Transition event, ClientConfig config) {
        boolean departure = event.stage() == Transition.DEPART;
        if (event.operation() < operation || event.operation() == operation && (!leaving || departure)) return;
        var client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;
        operation = event.operation();
        boolean cancelled = event.stage() == Transition.CANCEL;
        initial = cancelled || departure ? alpha() : 0;
        leaving = departure;
        start = config.transitions() ? System.nanoTime() : 0;
        if (cancelled) return;
        if (config.teleportSound() && event.stage() != Transition.VANILLA) {
            client.player.playSound(departure ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.ENDERMAN_TELEPORT,
                    departure ? 0.35f : 0.45f, departure ? 1.25f : 1f);
        }
        if (!config.transitions()) return;
        var player = client.player;
        var random = player.getRandom();
        for (int i = 0; i < (departure ? 8 : 16); i++) {
            client.level.addParticle(ParticleTypes.PORTAL, player.getX() + random.nextDouble() - 0.5,
                    player.getY() + random.nextDouble() * 1.6, player.getZ() + random.nextDouble() - 0.5,
                    random.nextGaussian() * 0.2, 0.04, random.nextGaussian() * 0.2);
        }
    }

    public double alpha() {
        if (start == 0) return 1;
        double t = Math.clamp((System.nanoTime() - start) / (leaving ? 250_000_000.0 : 400_000_000.0), 0, 1);
        return initial + ((leaving ? 0 : 1) - initial) * t * t * (3 - 2 * t);
    }
}
