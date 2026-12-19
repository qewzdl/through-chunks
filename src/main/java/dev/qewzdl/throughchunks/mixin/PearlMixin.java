package dev.qewzdl.throughchunks.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.qewzdl.throughchunks.session.WorldState;
import java.lang.ref.WeakReference;

@Mixin(ThrownEnderpearl.class)
abstract class PearlMixin {
    // The superclass calls setOwner during construction, before subclass field initializers.
    @Unique private long throughchunks$revision;
    @Unique private WeakReference<ServerPlayer> throughchunks$owner;

    // Bind the projectile to this life and this team destination, even on reconnect.
    @Inject(method = "setOwner(Lnet/minecraft/world/entity/EntityReference;)V", at = @At("TAIL"))
    private void throughchunks$remember(EntityReference<Entity> ref, CallbackInfo ci) {
        if (((ThrownEnderpearl) (Object) this).getOwner() instanceof ServerPlayer player) {
            throughchunks$revision = WorldState.session(player.level().getServer()).revision();
            throughchunks$owner = new WeakReference<>(player);
        }
    }

    // Vanilla still owns projectile disposal, effects, item cost and successful owner damage.
    @WrapOperation(method = "onHit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;"))
    private ServerPlayer throughchunks$land(ServerPlayer player, TeleportTransition transition,
                                            Operation<ServerPlayer> vanilla, HitResult hit) {
        var session = WorldState.session(player.level().getServer());
        if (!session.participates(player)) return vanilla.call(player, transition);
        if (throughchunks$owner == null || throughchunks$owner.get() != player) return null;
        return session.transfers.pearl(player, transition.newLevel(), hit.getLocation(), throughchunks$revision)
                ? player : null;
    }
}
