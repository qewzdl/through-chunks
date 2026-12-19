package dev.qewzdl.throughchunks.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.qewzdl.throughchunks.restriction.Restrictions;
import dev.qewzdl.throughchunks.session.WorldState;

@Mixin(Entity.class)
abstract class EntityMixin {
    // Resolve the wall in the same movement step as terrain, including vehicle prediction.
    @ModifyReturnValue(method = "collide", at = @At("RETURN"))
    private Vec3 throughchunks$clip(Vec3 resolved) {
        return Restrictions.clip((Entity) (Object) this, resolved);
    }

    // Capture the resolved vanilla portal exit before any member changes dimension.
    @Inject(method = "teleportToPortalDestination", at = @At("HEAD"), cancellable = true)
    private void throughchunks$portal(ServerLevel origin, TeleportTransition exit, CallbackInfo ci) {
        if (!((Object) this instanceof ServerPlayer player)) return;
        var session = WorldState.session(origin.getServer());
        if (!session.participates(player)) return;
        ci.cancel();
        if (origin.isAllowedToEnterPortal(exit.newLevel())
                && (origin == exit.newLevel() || player.canTeleport(origin, exit.newLevel()))) {
            session.transfers.portal(player, exit);
        }
    }
}
