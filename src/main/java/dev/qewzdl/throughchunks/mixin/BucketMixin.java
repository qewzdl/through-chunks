package dev.qewzdl.throughchunks.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.qewzdl.throughchunks.restriction.Restrictions;

@Mixin(BucketItem.class)
abstract class BucketMixin {
    // A bucket can retry against a neighboring block after the first placement fails.
    @Inject(method = "emptyContents", at = @At("HEAD"), cancellable = true)
    private void throughchunks$empty(LivingEntity user, Level level, BlockPos pos, BlockHitResult hit,
                                     CallbackInfoReturnable<Boolean> cir) {
        if (user instanceof Player player && (Restrictions.denied(player, pos)
                || hit != null && Restrictions.denied(player, hit.getBlockPos()))) cir.setReturnValue(false);
    }
}
