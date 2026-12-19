package dev.qewzdl.throughchunks;

import com.mojang.blaze3d.platform.InputConstants;
import dev.qewzdl.throughchunks.session.WorldState;
import dev.qewzdl.throughchunks.teleport.SafePositionFinder;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class ChallengeGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        TestWorldSave save;
        WorldState.Active destination;
        try (var world = context.worldBuilder().create()) {
            save = world.getWorldSave();
            var server = world.getServer();
            world.getConnection().waitForChunksDownload();
            server.waitFor(s -> WorldState.session(s).active() != null);
            var initial = server.computeOnServer(s -> WorldState.session(s).active());
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                var bounds = initial.bounds();
                if (!bounds.contains(player.getBoundingBox())) throw new AssertionError("Spawn outside");
                player.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(30, 0, 0));
                if (!bounds.contains(player.getBoundingBox())) throw new AssertionError("Wall crossed");
                var level = player.level();
                var feet = new BlockPos(bounds.minX() + 2, player.getBlockY(), bounds.minZ() + 2);
                level.setBlockAndUpdate(feet.below(), Blocks.STONE.defaultBlockState());
                if (!SafePositionFinder.safe(level, bounds, feet)) throw new AssertionError("Safe floor rejected");
                level.setBlockAndUpdate(feet.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
                if (SafePositionFinder.safe(level, bounds, feet)) throw new AssertionError("Magma accepted");
            });
            server.runOnServer(s -> {
                var game = WorldState.session(s);
                var player = s.getPlayerList().getPlayers().getFirst();
                var bounds = initial.bounds();
                var level = player.level();
                var unsafe = new dev.qewzdl.throughchunks.chunk.ChunkBounds(bounds.x() - 1, bounds.z());
                for (int x = unsafe.minX(); x < unsafe.maxX(); x++) {
                    for (int z = unsafe.minZ(); z < unsafe.maxZ(); z++) {
                        level.setBlockAndUpdate(new BlockPos(x, player.getBlockY() - 1, z), Blocks.MAGMA_BLOCK.defaultBlockState());
                    }
                }
                if (!game.transfers.set(unsafe)) throw new AssertionError("Search did not start");
                if (game.transfers.random(player)) throw new AssertionError("Concurrent request accepted");
            });
            server.waitFor(s -> !WorldState.session(s).searching());
            server.runOnServer(s -> {
                var game = WorldState.session(s);
                var player = s.getPlayerList().getPlayers().getFirst();
                if (!game.active().equals(initial) || game.remaining() > 0) throw new AssertionError("Failed search committed");
                Vec3 local = new Vec3(initial.bounds().minX() + 4.5, player.getY(), initial.bounds().minZ() + 5.5);
                long revision = game.revision();
                if (!game.transfers.pearl(player, player.level(), local, revision)
                        || !player.position().equals(local) || game.revision() != revision) {
                    throw new AssertionError("Local pearl changed team state or missed its mark");
                }
            });
            context.waitTicks(15);
            context.takeScreenshot("spawn");
            context.getInput().pressKey(InputConstants.KEY_R);
            server.waitFor(s -> !initial.equals(WorldState.session(s).active()), 1200);
            server.runOnServer(s -> {
                var game = WorldState.session(s);
                var player = s.getPlayerList().getPlayers().getFirst();
                if (!game.active().bounds().contains(player.getBoundingBox())) throw new AssertionError("Bad landing");
                if (game.remaining() <= 0 || game.transfers.random(player)) throw new AssertionError("Cooldown bypass");
            });
            context.waitTicks(25);
            world.getConnection().waitForChunksRender();
            context.takeScreenshot("throughchunks");
            var before = server.computeOnServer(s -> WorldState.session(s).active());
            var thrown = server.computeOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                var level = player.level();
                var bounds = before.bounds();
                var outside = new BlockPos(bounds.maxX(), player.getBlockY(), bounds.minZ() + 7);
                if (level.mayInteract(player, outside)) throw new AssertionError("Interaction leaked");
                var pearl = new ThrownEnderpearl(level, player, new ItemStack(Items.ENDER_PEARL));
                pearl.setPos(outside.getX() + 2.5, player.getY() + 2, outside.getZ() + 0.5);
                pearl.setDeltaMovement(0, -1, 0);
                if (!level.addFreshEntity(pearl) || pearl.getOwner() != player) throw new AssertionError("Bad projectile");
                return pearl;
            });
            context.waitTicks(35);
            server.runOnServer(s -> {
                if (before.equals(WorldState.session(s).active())) {
                    var p = s.getPlayerList().getPlayers().getFirst();
                    throw new AssertionError("Pearl failed " + thrown + " ticks=" + thrown.tickCount
                            + " removed=" + thrown.isRemoved() + " owner=" + thrown.getOwner()
                            + " origin=" + before + " health=" + p.getHealth());
                }
            });
            destination = server.computeOnServer(s -> WorldState.session(s).active());
            if (destination.bounds().x() != before.bounds().x() + 1) throw new AssertionError("Wrong pearl chunk");
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                if (player.getHealth() >= player.getMaxHealth()) throw new AssertionError("Missing pearl damage");
                player.setGameMode(GameType.SPECTATOR);
                player.teleportTo(player.getX() + 33, player.getY(), player.getZ());
            });
            context.waitTicks(4);
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                if (destination.bounds().contains(player.getBoundingBox())) throw new AssertionError("Spectator trapped");
                player.setGameMode(GameType.SURVIVAL);
            });
            server.waitFor(s -> destination.bounds().contains(s.getPlayerList().getPlayers().getFirst().getBoundingBox()));
        }
        try (var reopened = save.open()) {
            reopened.getServer().runOnServer(s -> {
                if (!destination.equals(WorldState.session(s).active())) throw new AssertionError("Lost saved chunk");
            });
            reopened.getConnection().waitForChunksDownload();
            for (var dimension : java.util.List.of(Level.END, Level.OVERWORLD, Level.NETHER, Level.OVERWORLD)) {
                reopened.getServer().runOnServer(s -> travel(s.getPlayerList().getPlayers().getFirst(), dimension));
                context.waitFor(client -> client.level != null && client.level.dimension() == dimension, 600);
                context.waitTicks(10);
            }
        }
    }

    private static void travel(ServerPlayer player, ResourceKey<Level> dimension) {
        var origin = player.level();
        var entry = player.blockPosition();
        var exit = dimension == Level.END || origin.dimension() == Level.END
                ? ((EndPortalBlock) Blocks.END_PORTAL).getPortalDestination(origin, player, entry)
                : ((NetherPortalBlock) Blocks.NETHER_PORTAL).getPortalDestination(origin, player, entry);
        if (exit == null) throw new AssertionError("No vanilla portal exit");
        player.teleportToPortalDestination(origin, exit);
        var active = WorldState.session(origin.getServer()).active();
        if (player.level().dimension() != dimension || active.dimension() != dimension
                || !active.bounds().contains(player.getBoundingBox())
                || !SafePositionFinder.safe(player.level(), active.bounds(), player.blockPosition())) {
            throw new AssertionError("Invalid portal landing in " + dimension + " at " + exit.position() + " state " + active);
        }
    }
}
