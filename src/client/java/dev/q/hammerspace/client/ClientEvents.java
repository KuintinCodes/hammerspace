package dev.q.hammerspace.client;

import dev.q.hammerspace.HammerspaceConfig;
import dev.q.hammerspace.entity.RiftEntity;
import dev.q.hammerspace.network.ModPayloads;
import dev.q.hammerspace.pocket.PocketDimension;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ClientEvents {
    private static int crossCooldown;

    public static void onClientTick(Minecraft minecraft) {
        RiftTransit.tick(minecraft);

        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            return;
        }

        while (HammerspaceClient.OPEN_KEY.consumeClick()) {
            ClientPlayNetworking.send(ModPayloads.ToggleRift.INSTANCE);
        }

        checkWalkThrough(player, level);

        if (level.dimension() == PocketDimension.LEVEL && !minecraft.isPaused() && HammerspaceConfig.POCKET_STARFIELD) {
            spawnStars(level, player);
        }
    }

    /**
     * Did the player just walk through the back of one of their own doorway cracks? The check runs here, on
     * the player's own client, against the exact path they moved this tick, so the hop happens the instant
     * they cross. The server double-checks before moving them.
     */
    private static void checkWalkThrough(LocalPlayer player, ClientLevel level) {
        if (crossCooldown > 0) {
            crossCooldown--;
            return;
        }
        if (player.isSpectator()) {
            return;
        }
        Vec3 from = new Vec3(player.xo, player.yo, player.zo);
        Vec3 to = player.position();
        if (from.distanceToSqr(to) < 1.0E-6) {
            return;
        }
        AABB area = player.getBoundingBox().inflate(3.0);
        for (RiftEntity rift : level.getEntitiesOfClass(RiftEntity.class, area, rift -> rift.kind().walkable()
                && !rift.isClosing() && rift.ownerEntityId() == player.getId() && rift.openness(0.0F) > 0.95F)) {
            Vec3 base = rift.position();
            Vec3 front = RiftEntity.frontNormal(rift.getYRot());
            double before = from.subtract(base).dot(front);
            double after = to.subtract(base).dot(front);
            if (before <= 0.0 || after > 0.0) {
                continue; // not a front-to-back crossing of this plane
            }
            double t = before / (before - after);
            Vec3 rel = from.add(to.subtract(from).scale(t)).subtract(base);
            double u = rel.dot(RiftEntity.across(rift.getYRot()));
            RiftEntity.Kind kind = rift.kind();
            if (Math.abs(u) < kind.halfWidth * 0.85 && rel.y > -0.6 && rel.y < kind.height - 1.1) {
                ClientPlayNetworking.send(new ModPayloads.CrossRift(rift.getId(), player.getDeltaMovement()));
                RiftTransit.begin(level);
                crossCooldown = 10;
                return;
            }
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
