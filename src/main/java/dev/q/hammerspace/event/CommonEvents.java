package dev.q.hammerspace.event;

import dev.q.hammerspace.pocket.PocketAccess;
import dev.q.hammerspace.pocket.PocketDimension;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class CommonEvents {

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(CommonEvents::onServerTick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> PocketAccess.onJoin(handler.player));
    }

    private static void onServerTick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) {
            return;
        }
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            PocketDimension.tick(player);
        }
    }

    private CommonEvents() {
    }
}
