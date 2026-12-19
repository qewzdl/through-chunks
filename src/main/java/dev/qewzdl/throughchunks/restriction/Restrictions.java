package dev.qewzdl.throughchunks.restriction;

import net.fabricmc.fabric.api.event.player.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import dev.qewzdl.throughchunks.network.TeamStatus;
import dev.qewzdl.throughchunks.session.WorldState;
import java.util.function.Supplier;

public final class Restrictions {
    private static Supplier<TeamStatus> clientView = () -> null;

    private Restrictions() {}

    public static void clientView(Supplier<TeamStatus> view) { clientView = view; }

    private static ChunkBounds bounds(Player player, int rule) {
        if (player.isSpectator()) return null;
        if (player instanceof ServerPlayer serverPlayer) {
            var session = WorldState.session(serverPlayer.level().getServer());
            var active = session.active();
            if (active == null || !session.participates(serverPlayer)) return null;
            if (rule == TeamStatus.BLOCKS && !session.config().restrictBlockInteractions()
                    || rule == TeamStatus.ENTITIES && !session.config().restrictEntityInteractions()) return null;
            return active.bounds();
        }
        var view = clientView.get();
        return view != null && view.has(TeamStatus.PARTICIPANT) && view.has(rule)
                && view.dimension().equals(player.level().dimension().identifier().toString()) ? view.bounds() : null;
    }

    public static Vec3 clip(Entity entity, Vec3 delta) {
        if (entity instanceof Player player) {
            var bounds = bounds(player, TeamStatus.PARTICIPANT);
            return bounds == null ? delta : bounds.clip(player.getBoundingBox(), delta);
        }
        if (entity.isVehicle()) {
            for (var passenger : entity.getIndirectPassengers()) {
                if (passenger instanceof Player player) {
                    var bounds = bounds(player, TeamStatus.PARTICIPANT);
                    if (bounds != null) delta = bounds.clip(entity.getBoundingBox(), bounds.clip(player.getBoundingBox(), delta));
                }
            }
        }
        return delta;
    }

    public static boolean denied(Player player, BlockPos pos) {
        if (player == null) return false;
        var bounds = bounds(player, TeamStatus.BLOCKS);
        return bounds != null && !bounds.contains(pos);
    }

    public static boolean denied(Player player, AABB box) {
        var bounds = bounds(player, TeamStatus.ENTITIES);
        return bounds != null && !bounds.contains(box);
    }

    private static InteractionResult check(boolean denied) {
        return denied ? InteractionResult.FAIL : InteractionResult.PASS;
    }

    public static void register() {
        AttackBlockCallback.EVENT.register((p, level, hand, pos, face) -> check(denied(p, pos)));
        UseBlockCallback.EVENT.register((p, level, hand, hit) -> {
            var pos = hit.getBlockPos();
            if (denied(p, pos)) return InteractionResult.FAIL;
            var item = p.getItemInHand(hand).getItem();
            if (item instanceof SpawnEggItem || item instanceof ArmorStandItem || item instanceof HangingEntityItem
                    || item instanceof EndCrystalItem || item instanceof FlintAndSteelItem || item instanceof FireChargeItem) {
                return check(denied(p, pos.relative(hit.getDirection())));
            }
            return InteractionResult.PASS;
        });
        AttackEntityCallback.EVENT.register((p, level, hand, entity, hit) -> check(denied(p, entity.getBoundingBox())));
        UseEntityCallback.EVENT.register((p, level, hand, entity, hit) -> check(denied(p, entity.getBoundingBox())));
    }
}
