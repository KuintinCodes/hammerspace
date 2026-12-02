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

        if (level.dimension() == PocketDimension.LEVEL && !minecraft.isPaused() && HammerspaceConfig.POCKET_AMBIENCE) {
            spawnAstralMotes(level, player);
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
                && !rift.isClosing() && !rift.isInert() && rift.ownerEntityId() == player.getId() && rift.openness(0.0F) > 0.95F)) {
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

    /**
     * Astral motes: soft teal glows that hang in the air around the player and drift slowly upward. Glow
     * particles are always full-bright, so they stay luminous in the dark of the pocket.
     */
    private static void spawnAstralMotes(ClientLevel level, LocalPlayer player) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (random.nextInt(3) != 0) {
            return;
        }
        double angle = random.nextDouble(0, Math.PI * 2);
        double distance = random.nextDouble(3.0, 18.0);
        level.addParticle(ParticleTypes.GLOW, player.getX() + Math.cos(angle) * distance,
                PocketDimension.FLOOR_Y + 1.0 + random.nextDouble(0.3, 7.0), player.getZ() + Math.sin(angle) * distance,
                random.nextDouble(-0.006, 0.006), random.nextDouble(0.004, 0.016), random.nextDouble(-0.006, 0.006));
    }

    private ClientEvents() {
    }
}
