package dev.qewzdl.throughchunks;

import com.mojang.blaze3d.platform.InputConstants;
import dev.qewzdl.throughchunks.session.WorldState;
import net.minecraft.core.Direction;
import com.mojang.authlib.GameProfile;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import io.netty.channel.embedded.EmbeddedChannel;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import dev.qewzdl.throughchunks.teleport.ChunkSearch;
import dev.qewzdl.throughchunks.teleport.TeleportCause;
import net.minecraft.server.level.ServerLevel;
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
            context.waitTicks(15);
            context.takeScreenshot("spawn");
            context.runOnClient(client -> {
                var languages = client.getLanguageManager();
                languages.setSelected("ru_ru");
                languages.onResourceManagerReload(client.getResourceManager());
            });
            context.waitTicks(5);
            context.takeScreenshot("hud-ru");
            int groundY = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getBlockY());
            context.getInput().holdKey(InputConstants.KEY_SPACE);
            try {
                context.waitFor(client -> client.player.getBlockY() > groundY, 40);
            } finally {
                context.getInput().releaseKey(InputConstants.KEY_SPACE);
            }
            context.takeScreenshot("hud-jump");
            context.waitFor(client -> client.player.onGround() && client.player.getBlockY() == groundY, 40);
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
                var unsafe = new ChunkBounds(bounds.x() - 1, bounds.z());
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
            context.getInput().pressKey(InputConstants.KEY_H);
            context.waitFor(client -> client.gui.screen() != null, 100);
            context.waitTicks(8);
            context.takeScreenshot("settings");
            long paused = server.computeOnServer(s -> WorldState.session(s).elapsed());
            context.waitTicks(8);
            server.runOnServer(s -> {
                if (!s.isPaused() || WorldState.session(s).elapsed() != paused) throw new AssertionError("Timer ran while paused");
            });
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitFor(client -> client.gui.screen() == null, 100);
            long preparation = System.nanoTime();
            server.runOnServer(s -> {
                var source = s.createCommandSourceStack();
                var game = WorldState.session(s);
                if (game.statistics().total() != 0) throw new AssertionError("Counted recovery or failed transfer");
                s.getCommands().performPrefixedCommand(source, "tc config set preloadDelay 0");
                if (game.config().teleportPreloadDelaySeconds() != 0) throw new AssertionError("Console command failed");
                s.getCommands().performPrefixedCommand(source, "tc config set minDistance 513");
                if (game.config().minimumTeleportDistanceChunks() != 8) throw new AssertionError("Invalid range accepted");
            });
            server.waitFor(s -> WorldState.session(s).transfers.prepared(), 1200);
            System.out.println("TC preparation ms=" + (System.nanoTime() - preparation) / 1_000_000);
            server.waitFor(s -> WorldState.session(s).transfers.ticketCount() == 9, 600);
            context.waitTicks(5);
            server.runOnServer(s -> {
                var game = WorldState.session(s);
                int tickets = game.transfers.ticketCount();
                if (tickets < 1 || tickets > 9) throw new AssertionError("Ticket limit " + tickets);
                System.out.println("TC prepared and warmed ms=" + (System.nanoTime() - preparation) / 1_000_000
                        + " tickets=" + tickets + " tick ns=" + s.getAverageTickTimeNanos()
                        + " loaded=" + s.overworld().getChunkSource().getLoadedChunksCount());
            });
            long request = System.nanoTime();
            context.getInput().pressKey(InputConstants.KEY_R);
            server.waitFor(s -> !initial.equals(WorldState.session(s).active()), 1200);
            server.runOnServer(s -> {
                var game = WorldState.session(s);
                var player = s.getPlayerList().getPlayers().getFirst();
                System.out.println("TC input to commit ms=" + (System.nanoTime() - request) / 1_000_000);
                if (game.statistics().random() != 1 || game.statistics().total() != 1 || game.elapsed() <= 0) {
                    throw new AssertionError("Invalid random statistics");
                }
                if (!game.active().bounds().contains(player.getBoundingBox())) throw new AssertionError("Bad landing");
                if (game.remaining() <= 0 || game.transfers.random(player)) throw new AssertionError("Cooldown bypass");
            });
            server.waitFor(s -> WorldState.session(s).transfers.ticketCount() > 0, 600);
            server.runOnServer(s -> {
                var game = WorldState.session(s);
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "tc config set minDistance 64");
                if (game.transfers.ticketCount() != 0) throw new AssertionError("Stale target");
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "tc config reset all");
                if (game.remaining() <= 0 || game.statistics().total() != 1) throw new AssertionError("Reset game data");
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
                if (WorldState.session(s).transfers.random(player) || !WorldState.session(s).team().isEmpty()) {
                    throw new AssertionError("Spectator included in vote");
                }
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
                var game = WorldState.session(s);
                if (game.statistics().total() != 2 || game.statistics().random() != 1 || game.elapsed() <= 0) {
                    throw new AssertionError("Lost statistics");
                }
                if (!destination.equals(WorldState.session(s).active())) throw new AssertionError("Lost saved chunk");
            });
            reopened.getConnection().waitForChunksDownload();
            for (var dimension : java.util.List.of(Level.END, Level.OVERWORLD, Level.NETHER, Level.OVERWORLD)) {
                reopened.getServer().runOnServer(s -> travel(s.getPlayerList().getPlayers().getFirst(), dimension));
                context.waitFor(client -> client.level != null && client.level.dimension() == dimension, 600);
                context.waitTicks(10);
            }
            reopened.getServer().runOnServer(s -> travel(s.getPlayerList().getPlayers().getFirst(), Level.NETHER));
            context.waitFor(client -> client.level != null && client.level.dimension() == Level.NETHER, 600);
            context.waitTicks(10);
            reopened.getServer().runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                var origin = player.level();
                var exit = ((NetherPortalBlock) Blocks.NETHER_PORTAL).getPortalDestination(origin, player, player.blockPosition());
                if (exit == null) throw new AssertionError("No return portal");
                createPortal(s.overworld(), Direction.Axis.X, -17, 32, 2);
                player.teleportToPortalDestination(origin, exit.withPosition(new Vec3(-16.5, 125, 32.5)));
                var active = WorldState.session(s).active();
                if (active.dimension() != Level.OVERWORLD || !active.bounds().equals(new ChunkBounds(-2, 2))
                        || !active.bounds().contains(player.getBoundingBox())
                        || !player.level().mayInteract(player, new BlockPos(-17, 124, 32))
                        || player.level().mayInteract(player, new BlockPos(-16, 124, 32))) {
                    throw new AssertionError("Portal exceeded its exit chunk " + active);
                }
            });
            context.waitFor(client -> client.level != null && client.level.dimension() == Level.OVERWORLD, 600);
            context.waitTicks(15);
            context.takeScreenshot("portal-border");
        }
        dev.qewzdl.throughchunks.session.GameSession session;
        try (var savedWorld = save.open()) {
            savedWorld.getConnection().waitForChunksDownload();
            savedWorld.getServer().runOnServer(s -> {
                var game = WorldState.session(s);
                if (!game.active().bounds().equals(new ChunkBounds(-2, 2))) throw new AssertionError("Lost exit chunk");
                var player = s.getPlayerList().getPlayers().getFirst();
                player.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(1, 0, 0));
                if (player.getBoundingBox().maxX > -16 || player.level().mayInteract(player, new BlockPos(-16, 125, 32))) {
                    throw new AssertionError("Portal crossed the wall after reload");
                }
                s.overworld().setBlockAndUpdate(new BlockPos(-18, 125, 32), Blocks.AIR.defaultBlockState());
                if (!game.active().bounds().contains(player.getBoundingBox())) throw new AssertionError("Trapped player");
                if (!game.transfers.set(new ChunkBounds(0, 0))) {
                    throw new AssertionError("Admin transfer rejected");
                }
            });
            savedWorld.getServer().waitFor(s -> !WorldState.session(s).searching(), 600);
            var server = savedWorld.getServer();
            session = server.computeOnServer(WorldState::session);
            server.runOnServer(s -> {
                if (!session.active().bounds().equals(new ChunkBounds(0, 0))) throw new AssertionError("Wrong admin chunk");
            });
            var search = server.computeOnServer(s -> new ChunkSearch(s.overworld(), TeleportCause.RANDOM,
                    session.revision(), () -> new ChunkBounds(4, 0), 1, 0));
            server.waitFor(s -> search.poll(1, true, false), 600);
            server.runOnServer(s -> {
                try (search) {
                    if (search.ticketCount() != 1 || !search.canLand(1)) throw new AssertionError("Cold target");
                    var chunk = search.chunk();
                    var point = SafePositionFinder.find(s.overworld(), chunk, null, 1).getFirst();
                    s.overworld().setBlockAndUpdate(BlockPos.containing(point).below(), Blocks.MAGMA_BLOCK.defaultBlockState());
                    if (search.canLand(1)) throw new AssertionError("Unsafe destination reused");
                }
                if (!search.exhausted() || search.ticketCount() != 0) throw new AssertionError("Unbounded preload");
            });
            server.waitFor(s -> session.remaining() == 0, 300);
            var mock = server.computeOnServer(s -> {
                var cookie = CommonListenerCookie.createInitial(new GameProfile(java.util.UUID.randomUUID(), "TC_Test"), false);
                var player = new ServerPlayer(s, s.overworld(), cookie.gameProfile(), cookie.clientInformation());
                var connection = new Connection(PacketFlow.SERVERBOUND);
                var channel = new EmbeddedChannel(connection);
                s.getPlayerList().placeNewPlayer(connection, player, cookie);
                player.teleportTo(3.5, player.getY(), 3.5);
                return channel;
            });
            try {
                context.getInput().pressKey(InputConstants.KEY_R);
                context.waitTicks(12);
                context.takeScreenshot("vote");
                long decidingVote = System.nanoTime();
                server.runOnServer(s -> {
                    if (session.team().size() != 2 || session.searching()) throw new AssertionError("50% passed");
                    if (!session.transfers.random(session.team().getLast()) || !session.searching()) {
                        throw new AssertionError("Unanimous vote failed");
                    }
                });
                server.waitFor(s -> !session.searching(), 300);
                server.runOnServer(s -> {
                    System.out.println("TC majority to commit ms=" + (System.nanoTime() - decidingVote) / 1_000_000);
                    var stats = session.statistics();
                    if (stats.random() != 2 || stats.total() != 10 || session.team().size() != 2) {
                        throw new AssertionError("Group counted incorrectly " + stats);
                    }
                    for (var player : session.team()) {
                        if (!session.active().bounds().contains(player.getBoundingBox())) throw new AssertionError("Team split");
                    }
                    System.out.println("TC after 10 transfers tick ns=" + s.getAverageTickTimeNanos()
                            + " heap bytes=" + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()));
                });
            } finally {
                server.runOnServer(s -> {
                    if (s.getPlayerList().getPlayers().size() == 2) {
                        s.getPlayerList().remove(s.getPlayerList().getPlayers().getLast());
                    }
                    mock.finishAndReleaseAll();
                });
            }
            server.runOnServer(s -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),
                    "tc config set preloadDelay 0"));
            server.waitFor(s -> session.transfers.ticketCount() > 0, 600);
        }
        if (session.transfers.ticketCount() != 0) throw new AssertionError("Leaked ticket on shutdown");
    }

    private static void createPortal(ServerLevel level, Direction.Axis axis, int x, int z, int width) {
        var base = new BlockPos(x, 125, z);
        for (int i = -1; i <= width; i++) {
            for (int y = -1; y <= 3; y++) {
                boolean frame = i == -1 || i == width || y == -1 || y == 3;
                var block = frame ? Blocks.OBSIDIAN : Blocks.AIR;
                level.setBlock(base.relative(axis, i).above(y), block.defaultBlockState(), 18);
            }
        }
        var shape = net.minecraft.world.level.portal.PortalShape.findEmptyPortalShape(level, base, axis).orElseThrow();
        shape.createPortalBlocks(level);
        if (!net.minecraft.world.level.portal.PortalShape.findAnyShape(level, base, axis).isComplete()) {
            throw new AssertionError("Incomplete test portal");
        }
    }

    private static void travel(ServerPlayer player, ResourceKey<Level> dimension) {
        var origin = player.level();
        var entry = player.blockPosition();
        var exit = dimension == Level.END || origin.dimension() == Level.END
                ? ((EndPortalBlock) Blocks.END_PORTAL).getPortalDestination(origin, player, entry)
                : ((NetherPortalBlock) Blocks.NETHER_PORTAL).getPortalDestination(origin, player, entry);
        if (exit == null) throw new AssertionError("No vanilla portal exit");
        var game = WorldState.session(origin.getServer());
        long total = game.statistics().total();
        player.teleportToPortalDestination(origin, exit);
        if (game.statistics().total() != total + 1 || game.transfers.ticketCount() != 0) {
            throw new AssertionError("Portal statistics or preload invalidation");
        }
        var active = WorldState.session(origin.getServer()).active();
        if (player.level().dimension() != dimension || active.dimension() != dimension
                || !active.bounds().contains(player.getBoundingBox())
                || !SafePositionFinder.safe(player.level(), active.bounds(), player.blockPosition())) {
            throw new AssertionError("Invalid portal landing in " + dimension + " at " + exit.position() + " state " + active);
        }
    }
}
