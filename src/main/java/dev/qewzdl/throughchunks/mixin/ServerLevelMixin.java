package dev.qewzdl.throughchunks.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.qewzdl.throughchunks.restriction.Restrictions;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    // Fluid pickup and air-use items check world permissions directly.
    @Inject(method = "mayInteract", at = @At("HEAD"), cancellable = true)
    private void throughchunks$interact(Entity actor, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (actor instanceof Player player && Restrictions.denied(player, pos)) cir.setReturnValue(false);
    }
}
