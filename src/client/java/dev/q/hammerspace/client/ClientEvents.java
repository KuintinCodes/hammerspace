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
import net.minecraft.core.particles.DustParticleOptions;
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

    /**
     * Astral motes: soft teal and lavender flecks that hang in the air around the player and drift slowly
     * upward, plus the occasional brighter glow, so the pocket feels like a living astral plane.
     */
    private static void spawnAstralMotes(ClientLevel level, LocalPlayer player) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 3; i++) {
            double angle = random.nextDouble(0, Math.PI * 2);
            double distance = random.nextDouble(3.0, 22.0);
            double x = player.getX() + Math.cos(angle) * distance;
            double z = player.getZ() + Math.sin(angle) * distance;
            double y = PocketDimension.FLOOR_Y + 1.0 + random.nextDouble(0.0, 9.0);
            int color = MOTE_COLORS[random.nextInt(MOTE_COLORS.length)];
            level.addParticle(new DustParticleOptions(color, (float) random.nextDouble(0.6, 1.6)), x, y, z,
                    0.0, random.nextDouble(0.002, 0.012), 0.0);
        }
        if (random.nextInt(6) == 0) {
            double angle = random.nextDouble(0, Math.PI * 2);
            double distance = random.nextDouble(4.0, 16.0);
            level.addParticle(ParticleTypes.GLOW, player.getX() + Math.cos(angle) * distance,
                    PocketDimension.FLOOR_Y + 1.0 + random.nextDouble(0.5, 6.0), player.getZ() + Math.sin(angle) * distance,
                    random.nextDouble(-0.01, 0.01), random.nextDouble(0.005, 0.02), random.nextDouble(-0.01, 0.01));
        }
    }

    private static final int[] MOTE_COLORS = {0x7FF5E6, 0xB9A2FF, 0x9BE7FF, 0xD9C8FF};

    private ClientEvents() {
    }
}
