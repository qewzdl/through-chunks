package dev.qewzdl.throughchunks.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import dev.qewzdl.throughchunks.session.WorldState;

@Mixin(ServerPlayer.class)
abstract class RespawnMixin {
    // Ignore a remote bed or anchor before vanilla consumes a charge. End exits keep their destination.
    @ModifyExpressionValue(method = "findRespawnPositionAndUseSpawnBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;getRespawnConfig()Lnet/minecraft/server/level/ServerPlayer$RespawnConfig;"))
    private ServerPlayer.RespawnConfig throughchunks$spawn(ServerPlayer.RespawnConfig config, boolean consume) {
        if (!consume || config == null) return config;
        var player = (ServerPlayer) (Object) this;
        var session = WorldState.session(player.level().getServer());
        var active = session.active();
        var point = config.respawnData();
        if (active == null || !session.participates(player)) return config;
        return point.dimension() == active.dimension() && active.bounds().contains(point.pos()) ? config : null;
    }
}
