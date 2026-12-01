package dev.q.hammerspace.pocket;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.data.HammerspacePath;
import dev.q.hammerspace.data.HammerspaceStatus;
import dev.q.hammerspace.data.HammerspaceTiers;
import dev.q.hammerspace.data.PocketReturn;
import dev.q.hammerspace.init.ModAttachments;
import dev.q.hammerspace.init.ModBlocks;
import dev.q.hammerspace.server.HammerspaceActions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * The pocket dimension: one shared void level (defined by the data pack in
 * {@code data/hammerspace/dimension/pocket.json}) split into widely spaced plots, one per player.
 *
 * <p>Each plot is a floor of unbreakable Void Tile enclosed by invisible barrier walls and a barrier
 * ceiling. Upgrading tears down the old shell and raises a larger one; anything the player built inside
 * stays where it is.
 */
public final class PocketDimension {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, Hammerspace.id("pocket"));

    /** Distance between plot centres. Far enough apart that plots never share a chunk or render distance. */
    public static final int SPACING = 2048;
    public static final int FLOOR_Y = 64;

    public static BlockPos center(int plot) {
        return new BlockPos(plot * SPACING, FLOOR_Y, 0);
    }

    public static ServerLevel level(MinecraftServer server) {
        return server.getLevel(LEVEL);
    }

    /**
     * Allocates the player's plot if needed and builds it out to {@code next.tier()}.
     *
     * @return the status with its plot index filled in, or null if the pocket dimension is missing
     */
    public static HammerspaceStatus prepareForTier(ServerPlayer player, HammerspaceStatus next, int oldTier) {
        MinecraftServer server = HammerspaceActions.level(player).getServer();
        ServerLevel pocket = level(server);
        if (pocket == null) {
            return null;
        }
        int plot = next.plot();
        if (plot < 0) {
            plot = PocketRegistry.get(server).plotFor(player.getUUID());
            next = next.withPlot(plot);
        }
        build(pocket, plot, oldTier, next.tier());
        return next;
    }

    /** Raises (or grows) a plot's floor, walls and ceiling. Safe to call again with the same tiers. */
    public static void build(ServerLevel level, int plot, int oldTier, int newTier) {
        BlockPos c = center(plot);
        BlockState barrier = Blocks.BARRIER.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState floor = ModBlocks.VOID_TILE.get().defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int flags = Block.UPDATE_CLIENTS;

        // 1. Tear down the old shell (walls and ceiling only; never the player's builds).
        if (oldTier > 0 && oldTier != newTier) {
            int r0 = HammerspaceTiers.pocketRadius(oldTier) + 1;
            int h0 = HammerspaceTiers.pocketHeight(oldTier);
            forEachShellBlock(c, r0, h0, (x, y, z) -> {
                pos.set(x, y, z);
                if (level.getBlockState(pos).is(Blocks.BARRIER)) {
                    level.setBlock(pos, air, flags);
                }
            });
        }

        // 2. Lay the floor.
        int r = HammerspaceTiers.pocketRadius(newTier);
        int h = HammerspaceTiers.pocketHeight(newTier);
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                pos.set(c.getX() + x, FLOOR_Y, c.getZ() + z);
                if (!level.getBlockState(pos).is(ModBlocks.VOID_TILE.get())) {
                    level.setBlock(pos, floor, flags);
                }
            }
        }

        // 3. Raise the new shell.
        forEachShellBlock(c, r + 1, h, (x, y, z) -> {
            pos.set(x, y, z);
            if (level.getBlockState(pos).isAir()) {
                level.setBlock(pos, barrier, flags);
            }
        });
    }

    @FunctionalInterface
    private interface BlockVisitor {
        void visit(int x, int y, int z);
    }

    /** Walls at {@code ring} blocks from the centre (from the floor up to {@code height}), plus a ceiling above. */
    private static void forEachShellBlock(BlockPos c, int ring, int height, BlockVisitor visitor) {
        int top = FLOOR_Y + height;
        for (int y = FLOOR_Y; y <= top; y++) {
            for (int i = -ring; i <= ring; i++) {
                visitor.visit(c.getX() + i, y, c.getZ() - ring);
                visitor.visit(c.getX() + i, y, c.getZ() + ring);
                if (i != -ring && i != ring) {
                    visitor.visit(c.getX() - ring, y, c.getZ() + i);
                    visitor.visit(c.getX() + ring, y, c.getZ() + i);
                }
            }
        }
        for (int x = -ring; x <= ring; x++) {
            for (int z = -ring; z <= ring; z++) {
                visitor.visit(c.getX() + x, top + 1, c.getZ() + z);
            }
        }
    }

    /** Steps into the pocket, or back out if the player is already inside. */
    public static void traverse(ServerPlayer player) {
        ServerLevel current = HammerspaceActions.level(player);
        MinecraftServer server = current.getServer();

        if (current.dimension() == LEVEL) {
            leave(player, server);
            return;
        }

        HammerspaceStatus status = player.getData(ModAttachments.STATUS);
        if (status.path() != HammerspacePath.POCKET || status.tier() <= 0) {
            HammerspaceActions.tell(player, "hammerspace.msg.no_pocket");
            return;
        }
        ServerLevel pocket = level(server);
        if (pocket == null) {
            HammerspaceActions.warn(player, "hammerspace.msg.pocket_missing");
            return;
        }

        int plot = status.plot();
        if (plot < 0) {
            HammerspaceStatus prepared = prepareForTier(player, status, 0);
            if (prepared == null) {
                return;
            }
            status = prepared;
            player.setData(ModAttachments.STATUS, status);
            plot = status.plot();
        } else if (!pocket.getBlockState(center(plot)).is(ModBlocks.VOID_TILE.get())) {
            // The plot was never generated or was wiped (e.g. the dimension folder was deleted): rebuild it.
            build(pocket, plot, 0, status.tier());
        }

        player.setData(ModAttachments.POCKET_RETURN, PocketReturn.of(player));
        riftEffect(current, player.position());
        player.closeContainer();

        BlockPos c = center(plot);
        Vec3 arrival = new Vec3(c.getX() + 0.5, FLOOR_Y + 1, c.getZ() + 0.5);
        player.teleport(new TeleportTransition(pocket, arrival, Vec3.ZERO, player.getYRot(), 0.0F,
                TeleportTransition.DO_NOTHING));
        player.resetFallDistance();
        riftEffect(pocket, arrival);
        HammerspaceActions.tell(player, "hammerspace.msg.entered_pocket");
    }

    private static void leave(ServerPlayer player, MinecraftServer server) {
        PocketReturn back = player.getData(ModAttachments.POCKET_RETURN);
        ServerLevel target = back.valid() ? server.getLevel(back.dimension()) : null;
        Vec3 position;
        float yRot = player.getYRot();
        float xRot = player.getXRot();
        if (target != null && target.dimension() != LEVEL) {
            position = back.position();
            yRot = back.yRot();
            xRot = back.xRot();
        } else {
            target = server.overworld();
            int y = target.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
            position = new Vec3(0.5, y + 1, 0.5);
        }
        riftEffect(HammerspaceActions.level(player), player.position());
        player.closeContainer();
        player.teleport(new TeleportTransition(target, position, Vec3.ZERO, yRot, xRot, TeleportTransition.DO_NOTHING));
        player.resetFallDistance();
        player.setData(ModAttachments.POCKET_RETURN, PocketReturn.NONE);
        riftEffect(target, position);
    }

    private static void riftEffect(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1.0, at.z, 60, 0.3, 0.9, 0.3, 0.12);
        level.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 1.0, at.z, 40, 0.4, 0.9, 0.4, 0.6);
        level.playSound((Player) null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 0.7F);
    }

    /**
     * Called every 10 ticks for each player. Keeps anyone inside the pocket dimension within their own plot;
     * the barrier shell should make this unnecessary, but it guards against /tp, ender pearls and the like.
     */
    public static void tick(ServerPlayer player) {
        ServerLevel level = HammerspaceActions.level(player);
        if (level.dimension() != LEVEL || player.isSpectator()) {
            return;
        }
        HammerspaceStatus status = player.getData(ModAttachments.STATUS);
        if (status.path() != HammerspacePath.POCKET || status.plot() < 0) {
            // Somebody without a pocket ended up here. Send them home.
            leave(player, level.getServer());
            return;
        }
        BlockPos c = center(status.plot());
        int r = HammerspaceTiers.pocketRadius(status.tier());
        double dx = Math.abs(player.getX() - (c.getX() + 0.5));
        double dz = Math.abs(player.getZ() - (c.getZ() + 0.5));
        if (dx > r + 2 || dz > r + 2 || player.getY() < FLOOR_Y - 6) {
            player.teleportTo(c.getX() + 0.5, FLOOR_Y + 1, c.getZ() + 0.5);
            player.resetFallDistance();
        }
    }

    private PocketDimension() {
    }
}
