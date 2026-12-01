package dev.q.hammerspace.event;

import dev.q.hammerspace.menu.HammerspaceMenu;
import dev.q.hammerspace.pocket.PocketDimension;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class CommonEvents {

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.containerMenu instanceof HammerspaceMenu menu) {
            menu.serverTick(player);
        }
        if (player.tickCount % 10 == 0) {
            PocketDimension.tick(player);
        }
    }

    private CommonEvents() {
    }
}
