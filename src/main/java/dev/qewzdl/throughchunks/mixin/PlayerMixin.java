package dev.qewzdl.throughchunks.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.qewzdl.throughchunks.restriction.Restrictions;

@Mixin(Player.class)
abstract class PlayerMixin {
    // Packet handlers also use these checks for ongoing actions and secondary interactions.
    @Inject(method = "isWithinBlockInteractionRange", at = @At("HEAD"), cancellable = true)
    private void throughchunks$block(BlockPos pos, double buffer, CallbackInfoReturnable<Boolean> cir) {
        if (Restrictions.denied((Player) (Object) this, pos)) cir.setReturnValue(false);
    }

    @Inject(method = "isWithinEntityInteractionRange(Lnet/minecraft/world/phys/AABB;D)Z", at = @At("HEAD"), cancellable = true)
    private void throughchunks$entity(AABB box, double buffer, CallbackInfoReturnable<Boolean> cir) {
        if (Restrictions.denied((Player) (Object) this, box)) cir.setReturnValue(false);
    }

    @Inject(method = "isWithinAttackRange", at = @At("HEAD"), cancellable = true)
    private void throughchunks$attack(ItemStack weapon, AABB box, double buffer, CallbackInfoReturnable<Boolean> cir) {
        if (Restrictions.denied((Player) (Object) this, box)) cir.setReturnValue(false);
    }
}
