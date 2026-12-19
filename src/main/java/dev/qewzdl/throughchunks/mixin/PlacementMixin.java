package dev.qewzdl.throughchunks.mixin;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.qewzdl.throughchunks.restriction.Restrictions;

@Mixin(BlockItem.class)
abstract class PlacementMixin {
    // The adjusted placement context can point across the wall from the clicked face.
    @Inject(method = "canPlace", at = @At("HEAD"), cancellable = true)
    private void throughchunks$place(BlockPlaceContext context, BlockState state, CallbackInfoReturnable<Boolean> cir) {
        var pos = context.getClickedPos();
        if (Restrictions.denied(context.getPlayer(), pos)
                || state.getBlock() instanceof AbstractBedBlock
                && Restrictions.denied(context.getPlayer(), pos.relative(AbstractBedBlock.getConnectedDirection(state)))) {
            cir.setReturnValue(false);
        }
    }
}
