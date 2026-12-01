package dev.q.hammerspace.client;

import dev.q.hammerspace.HammerspaceConfig;
import dev.q.hammerspace.network.ModPayloads;
import dev.q.hammerspace.pocket.PocketDimension;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class ClientEvents {

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            return;
        }

        while (HammerspaceClient.OPEN_KEY.get().consumeClick()) {
            ClientPacketDistributor.sendToServer(ModPayloads.OpenHammerspace.INSTANCE);
        }
        while (HammerspaceClient.TRAVERSE_KEY.get().consumeClick()) {
            ClientPacketDistributor.sendToServer(ModPayloads.TraversePocket.INSTANCE);
        }

        if (level.dimension() == PocketDimension.LEVEL && !minecraft.isPaused() && HammerspaceConfig.POCKET_STARFIELD.get()) {
            spawnStars(level, player);
        }
    }

    /** Faint, slow motes far around the player, so the pocket feels like open space rather than a black room. */
    private static void spawnStars(ClientLevel level, LocalPlayer player) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 2; i++) {
            double theta = random.nextDouble(0, Math.PI * 2);
            double phi = Math.acos(random.nextDouble(-1.0, 1.0));
            double distance = random.nextDouble(18.0, 48.0);
            double x = player.getX() + distance * Math.sin(phi) * Math.cos(theta);
            double y = player.getY() + distance * Math.cos(phi);
            double z = player.getZ() + distance * Math.sin(phi) * Math.sin(theta);
            level.addParticle(ParticleTypes.END_ROD, x, y, z,
                    random.nextDouble(-0.004, 0.004), random.nextDouble(-0.004, 0.004), random.nextDouble(-0.004, 0.004));
        }
    }

    private ClientEvents() {
    }
}
