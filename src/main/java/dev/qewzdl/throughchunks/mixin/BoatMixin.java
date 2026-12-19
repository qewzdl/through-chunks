package dev.qewzdl.throughchunks.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.qewzdl.throughchunks.restriction.Restrictions;

@Mixin(BoatItem.class)
abstract class BoatMixin {
    // Boats use an independent fluid raycast and skip UseBlockCallback.
    @Inject(method = "getBoat", at = @At("RETURN"), cancellable = true)
    private void throughchunks$boat(Level level, HitResult hit, ItemStack stack, Player player,
                                    CallbackInfoReturnable<AbstractBoat> cir) {
        var boat = cir.getReturnValue();
        if (boat != null && (Restrictions.denied(player, BlockPos.containing(hit.getLocation()))
                || Restrictions.denied(player, boat.getBoundingBox()))) cir.setReturnValue(null);
    }
}
