package dev.qewzdl.throughchunks;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import dev.qewzdl.throughchunks.command.ThroughChunksCommand;
import dev.qewzdl.throughchunks.network.*;
import dev.qewzdl.throughchunks.restriction.Restrictions;
import dev.qewzdl.throughchunks.session.WorldState;
import dev.qewzdl.throughchunks.teleport.ChunkSearch;

public final class ThroughChunks implements ModInitializer {
    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.TICKET_TYPE, Identifier.fromNamespaceAndPath("throughchunks", "search"),
                ChunkSearch.SEARCH);
        PayloadTypeRegistry.serverboundPlay().register(RandomRequest.TYPE, RandomRequest.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(TeamStatus.TYPE, TeamStatus.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(VoteStatus.TYPE, VoteStatus.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Statistics.TYPE, Statistics.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Transition.TYPE, Transition.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(RandomRequest.TYPE, (payload, context) -> {
            var session = WorldState.session(context.player().level().getServer());
            if (payload.revision() == session.revision()) session.transfers.random(context.player());
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                ThroughChunksCommand.register(dispatcher));
        Restrictions.register();
        ServerLifecycleEvents.SERVER_STARTED.register(WorldState::session);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> WorldState.session(server).stop());
        ServerPlayerEvents.JOIN.register(player -> WorldState.session(player.level().getServer()).players.join(player));
        ServerPlayerEvents.LEAVE.register(player -> WorldState.session(player.level().getServer()).players.leave(player));
        ServerPlayerEvents.AFTER_RESPAWN.register((old, player, alive) ->
                WorldState.session(player.level().getServer()).players.respawn(old, player, alive));
        ServerLifecycleEvents.BEFORE_SAVE.register((server, flush, force) -> WorldState.session(server).checkpoint());
        ServerTickEvents.END_SERVER_TICK.register(server -> WorldState.session(server).tick());
    }
}
