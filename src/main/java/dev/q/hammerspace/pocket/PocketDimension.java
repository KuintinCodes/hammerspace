package dev.q.hammerspace.pocket;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.block.VoidTileBlock;
import dev.q.hammerspace.data.HammerspacePath;
import dev.q.hammerspace.data.HammerspaceStatus;
import dev.q.hammerspace.data.HammerspaceTiers;
import dev.q.hammerspace.data.PocketReturn;
import dev.q.hammerspace.entity.RiftEntity;
import dev.q.hammerspace.init.ModAttachments;
import dev.q.hammerspace.init.ModBlocks;
import dev.q.hammerspace.init.ModEntities;
import dev.q.hammerspace.server.HammerspaceActions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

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
        PocketRegistry.get(server).setTier(player.getUUID(), next.tier());
        return next;
    }

    /** Raises (or grows) a plot's floor, walls and ceiling. Safe to call again with the same tiers. */
    public static void build(ServerLevel level, int plot, int oldTier, int newTier) {
        BlockPos c = center(plot);
        BlockState barrier = Blocks.BARRIER.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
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
        // Each tile shows its slice of the inlay and connects to every neighbour inside the floor, so only the
        // floor's outline gets a trim. Tiles from a smaller tier are reconnected as the floor grows around them.
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                pos.set(c.getX() + x, FLOOR_Y, c.getZ() + z);
                BlockState tile = ModBlocks.VOID_TILE.slice(pos)
                        .setValue(VoidTileBlock.NORTH, z > -r)
                        .setValue(VoidTileBlock.SOUTH, z < r)
                        .setValue(VoidTileBlock.WEST, x > -r)
                        .setValue(VoidTileBlock.EAST, x < r);
                if (level.getBlockState(pos) != tile) {
                    level.setBlock(pos, tile, flags);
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

    // ---------------------------------------------------------------------------------------------
    // Walking through a crack
    // ---------------------------------------------------------------------------------------------

    /** Where the crack you arrive through hangs in a plot: just behind the centre, facing into it. */
    private static Vec3 arrivalBase(int plot) {
        BlockPos c = center(plot);
        return new Vec3(c.getX() + 0.5, FLOOR_Y + 1, c.getZ() + 0.5 - 2.5);
    }

    private static final float ARRIVAL_YAW = 0.0F; // front faces +Z, toward the plot centre

    /**
     * The owner's client saw them walk through a doorway crack, front to back. Checks the claim and carries
     * them across.
     *
     * @param motion the player's velocity on their own client, carried through so they keep walking
     */
    public static void crossThrough(ServerPlayer player, int riftId, Vec3 motion) {
        ServerLevel level = HammerspaceActions.level(player);
        if (!(level.getEntity(riftId) instanceof RiftEntity rift)
                || !rift.kind().walkable() || rift.isClosing() || rift.isInert() || player.isSpectator() || !player.isAlive()) {
            return;
        }
        // Your own cracks always; someone else's doorway only if they let you in (or you bypass the lists).
        ServerPlayer owner = rift.owner();
        if (!rift.isOwnedBy(player)) {
            if (rift.kind() != RiftEntity.Kind.DOOR || owner == null || !PocketAccess.mayEnter(player, owner.getUUID())) {
                return;
            }
        }
        if (player.distanceToSqr(rift.center()) > 3.0 * 3.0) {
            return;
        }
        // A crack always faces whoever looks at it, so it has no fixed front: it is treated as facing the
        // player at the moment they walk into it, from whichever direction they came.
        Vec3 heading = new Vec3(motion.x, 0.0, motion.z);
        if (heading.lengthSqr() < 1.0E-4) {
            heading = RiftEntity.frontNormal(player.getYRot());
        }
        float approachYaw = RiftEntity.yawFacing(-heading.x, -heading.z);
        if (rift.kind() == RiftEntity.Kind.DOOR && level.dimension() != LEVEL && owner != null) {
            enter(player, owner, rift, approachYaw, motion);
        } else if (rift.kind() == RiftEntity.Kind.EXIT && level.dimension() == LEVEL) {
            exit(player, rift, approachYaw, motion);
        }
    }

    /** Walks {@code player} into {@code owner}'s pocket (their own, or one they are a guest of). */
    private static void enter(ServerPlayer player, ServerPlayer owner, RiftEntity from, float approachYaw, Vec3 motion) {
        MinecraftServer server = HammerspaceActions.level(player).getServer();
        HammerspaceStatus status = ModAttachments.status(owner);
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
            HammerspaceStatus prepared = prepareForTier(owner, status, 0);
            if (prepared == null) {
                return;
            }
            status = prepared;
            ModAttachments.setStatus(owner, status);
            plot = status.plot();
        } else if (!pocket.getBlockState(center(plot)).is(ModBlocks.VOID_TILE)) {
            // The plot was never generated or was wiped (e.g. the dimension folder was deleted): rebuild it.
            build(pocket, plot, 0, status.tier());
        }
        PocketRegistry.get(server).setTier(owner.getUUID(), status.tier());

        ModAttachments.setPocketReturn(player, PocketReturn.of(from, approachYaw));

        // The crack on the far side is already open, so the player steps straight out of it.
        Vec3 base = arrivalBase(plot);
        pocket.getChunk(BlockPos.containing(base));
        RiftEntity exit = RiftEntity.create(ModEntities.RIFT, pocket, player, RiftEntity.Kind.EXIT, base, ARRIVAL_YAW, true);
        exit.setAnchor(true);
        exit.makeInert(RiftEntity.INERT_TICKS);
        pocket.addFreshEntity(exit);
        from.makeInert(RiftEntity.INERT_TICKS);

        carryAcross(player, from.position(), approachYaw, pocket, base, ARRIVAL_YAW, RiftEntity.Kind.EXIT, motion);
        HammerspaceActions.setActiveRift(player, exit);
        if (player != owner) {
            HammerspaceActions.tell(player, "hammerspace.msg.visiting", owner.getName());
            HammerspaceActions.tell(owner, "hammerspace.msg.visitor_arrived", player.getName());
        }
    }

    private static void exit(ServerPlayer player, RiftEntity from, float approachYaw, Vec3 motion) {
        MinecraftServer server = HammerspaceActions.level(player).getServer();
        PocketReturn back = ModAttachments.pocketReturn(player);
        ServerLevel target = back.valid() ? server.getLevel(back.dimension()) : null;
        if (target == null || target.dimension() == LEVEL) {
            ejectHome(player, server);
            return;
        }

        // Reopen the crack the player came in through, in exactly the same place.
        target.getChunk(BlockPos.containing(back.position()));
        // A visitor with no pocket of their own comes back out of a plain crack, not a doorway.
        HammerspaceStatus status = ModAttachments.status(player);
        RiftEntity.Kind kind = status.path() == HammerspacePath.POCKET && status.tier() > 0 ? RiftEntity.Kind.DOOR : RiftEntity.Kind.STORAGE;
        RiftEntity door = RiftEntity.create(ModEntities.RIFT, target, player, kind, back.position(), back.yRot(), true);
        door.makeInert(RiftEntity.INERT_TICKS);
        target.addFreshEntity(door);
        from.makeInert(RiftEntity.INERT_TICKS);

        carryAcross(player, from.position(), approachYaw, target, back.position(), back.yRot(), RiftEntity.Kind.DOOR, motion);
        ModAttachments.setPocketReturn(player, PocketReturn.NONE);
        HammerspaceActions.setActiveRift(player, door);
    }

    /**
     * Moves the player from the heart of one crack to just in front of another, like walking through a
     * doorway: same offset across the opening, same height, same speed, and the same heading relative to
     * the crack. {@code fromYaw} is the way the first crack faced the player as they walked into it.
     */
    private static void carryAcross(ServerPlayer player, Vec3 fromBase, float fromYaw, ServerLevel to,
                                    Vec3 toBase, float toYaw, RiftEntity.Kind toKind, Vec3 motion) {
        Vec3 fromFront = RiftEntity.frontNormal(fromYaw);
        Vec3 fromAcross = RiftEntity.across(fromYaw);
        Vec3 toFront = RiftEntity.frontNormal(toYaw);
        Vec3 toAcross = RiftEntity.across(toYaw);

        Vec3 rel = player.position().subtract(fromBase);
        double u = Mth.clamp(rel.dot(fromAcross), -toKind.halfWidth * 0.5, toKind.halfWidth * 0.5);
        double v = Mth.clamp(rel.y, 0.0, Math.max(0.0, toKind.height - 1.85));
        double depth = 0.6; // step out clear of the far crack's heart, so you don't fall straight back in

        // Entering the back of one crack means leaving the front of the other: a half turn about the vertical.
        Vec3 arrival = toBase.add(toAcross.scale(-u)).add(0.0, v, 0.0).add(toFront.scale(depth));

        if (motion.lengthSqr() > 4.0) {
            motion = motion.normalize().scale(2.0);
        }
        Vec3 velocity = toAcross.scale(-motion.dot(fromAcross))
                .add(toFront.scale(-motion.dot(fromFront)))
                .add(0.0, motion.y, 0.0);
        float yaw = Mth.wrapDegrees(player.getYRot() + (toYaw - fromYaw + 180.0F));

        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
        player.teleport(new TeleportTransition(to, arrival, velocity, yaw, player.getXRot(), TeleportTransition.DO_NOTHING));
        player.resetFallDistance();
        to.playSound((Player) null, arrival.x, arrival.y + 1.0, arrival.z,
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.7F, 0.5F);
    }

    /** Fallback when there is no crack to walk back out of: drop the player at the overworld's centre. */
    private static void ejectHome(ServerPlayer player, MinecraftServer server) {
        ServerLevel target = server.overworld();
        int y = target.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
        Vec3 position = new Vec3(0.5, y + 1, 0.5);
        player.closeContainer();
        player.teleport(new TeleportTransition(target, position, Vec3.ZERO, player.getYRot(), player.getXRot(),
                TeleportTransition.DO_NOTHING));
        player.resetFallDistance();
        ModAttachments.setPocketReturn(player, PocketReturn.NONE);
    }

    /**
     * Called every 10 ticks for each player. Works out whose plot the player is standing in and checks they
     * may be there: the owner, a guest on the owner's list, or someone who bypasses the lists. Anyone else
     * (an un-ticked guest, someone who wandered or was teleported in) is sent back out. Also keeps people
     * inside the plot's walls, guarding against /tp, ender pearls and the like.
     */
    public static void tick(ServerPlayer player) {
        ServerLevel level = HammerspaceActions.level(player);
        if (level.dimension() != LEVEL || player.isSpectator()) {
            return;
        }
        MinecraftServer server = level.getServer();
        PocketRegistry registry = PocketRegistry.get(server);
        int plot = Math.round((float) (player.getX() / SPACING));
        UUID owner = plot >= 0 ? registry.ownerOfPlot(plot) : null;
        if (owner == null || !PocketAccess.mayEnter(player, owner)) {
            if (owner != null) {
                HammerspaceActions.warn(player, "hammerspace.msg.not_welcome");
            }
            eject(player, server);
            return;
        }

        int tier = registry.tierOf(owner);
        if (tier < 0) {
            ServerPlayer ownerPlayer = server.getPlayerList().getPlayer(owner);
            tier = ownerPlayer != null ? ModAttachments.status(ownerPlayer).tier() : HammerspaceTiers.MAX_TIER;
        }
        BlockPos c = center(plot);
        int r = HammerspaceTiers.pocketRadius(Math.max(1, tier));
        double dx = Math.abs(player.getX() - (c.getX() + 0.5));
        double dz = Math.abs(player.getZ() - (c.getZ() + 0.5));
        if (dx > r + 2 || dz > r + 2 || player.getY() < FLOOR_Y - 6) {
            player.teleportTo(c.getX() + 0.5, FLOOR_Y + 1, c.getZ() + 0.5);
            player.resetFallDistance();
        }
    }

    /** Sends a player out of the pocket dimension: back where they came in if we know it, else home. */
    private static void eject(ServerPlayer player, MinecraftServer server) {
        PocketReturn back = ModAttachments.pocketReturn(player);
        ServerLevel target = back.valid() ? server.getLevel(back.dimension()) : null;
        if (target == null || target.dimension() == LEVEL) {
            ejectHome(player, server);
            return;
        }
        player.closeContainer();
        Vec3 out = back.position().add(RiftEntity.frontNormal(back.yRot()).scale(0.8));
        player.teleport(new TeleportTransition(target, out, Vec3.ZERO, back.yRot(), player.getXRot(), TeleportTransition.DO_NOTHING));
        player.resetFallDistance();
        ModAttachments.setPocketReturn(player, PocketReturn.NONE);
    }

    private PocketDimension() {
    }
}
