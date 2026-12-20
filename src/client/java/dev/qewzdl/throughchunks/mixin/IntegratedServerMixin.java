package dev.qewzdl.throughchunks.mixin;

import dev.qewzdl.throughchunks.session.WorldState;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IntegratedServer.class)
abstract class IntegratedServerMixin {
    @Inject(method = "tickPaused", at = @At("HEAD"))
    private void throughchunks$pause(CallbackInfo ci) {
        WorldState.session((IntegratedServer) (Object) this).pause();
    }
}
