package dev.q.hammerspace.server;

import dev.q.hammerspace.HammerspaceConfig;
import dev.q.hammerspace.data.HammerspacePath;
import dev.q.hammerspace.data.HammerspaceStatus;
import dev.q.hammerspace.data.HammerspaceTiers;
import dev.q.hammerspace.init.ModAttachments;
import dev.q.hammerspace.menu.HammerspaceMenu;
import dev.q.hammerspace.pocket.PocketDimension;
import dev.q.hammerspace.entity.RiftEntity;
import dev.q.hammerspace.init.ModEntities;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Server-side entry points for everything a player can ask their hammerspace to do. */
public final class HammerspaceActions {
    public static final int ACTION_CHOOSE_EXPANSE = 0;
    public static final int ACTION_CHOOSE_POCKET = 1;
    public static final int ACTION_UPGRADE = 2;

    public static final int MESSAGE_COLOR = 0xB58CFF;
    public static final int ERROR_COLOR = 0xFF7A8A;

    public static void tell(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable(key, args).withColor(MESSAGE_COLOR));
    }

    public static void warn(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable(key, args).withColor(ERROR_COLOR));
    }

    public static ServerLevel level(ServerPlayer player) {
        return (ServerLevel) player.level();
    }

    /** Consumes one Rift Crystal and unlocks the hammerspace. */
    public static void attune(ServerPlayer player, ItemStack crystal) {
        HammerspaceStatus status = ModAttachments.status(player);
        if (status.attuned()) {
            tell(player, "hammerspace.msg.already_attuned");
            return;
        }
        ModAttachments.setStatus(player, status.withAttuned(true));
        crystal.consume(1, player);

        ServerLevel level = level(player);
        level.sendParticles(ParticleTypes.GLOW, player.getX(), player.getY() + 1.0, player.getZ(),
                24, 0.6, 0.8, 0.6, 0.02);
        level.playSound((Player) null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 0.5F);
        level.playSound((Player) null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7F, 1.6F);
        tell(player, "hammerspace.msg.attuned");
    }

    // ---------------------------------------------------------------------------------------------
    // Cracks
    // ---------------------------------------------------------------------------------------------

    /** Each player's most recent crack, so the key can seal it again. */
    private static final Map<UUID, RiftEntity> ACTIVE_RIFTS = new HashMap<>();

    /** How close a player must be to a crack to reach into it. */
    private static final double REACH = 6.0;

    public static @Nullable RiftEntity activeRift(ServerPlayer player) {
        RiftEntity rift = ACTIVE_RIFTS.get(player.getUUID());
        if (rift == null || rift.isRemoved() || rift.isClosing() || rift.level() != player.level()) {
            ACTIVE_RIFTS.remove(player.getUUID());
            return null;
        }
        return rift;
    }

    public static void setActiveRift(ServerPlayer player, RiftEntity rift) {
        ACTIVE_RIFTS.put(player.getUUID(), rift);
    }

    /** The kind of crack this player tears open right now. */
    public static RiftEntity.Kind kindFor(ServerPlayer player, HammerspaceStatus status) {
        if (level(player).dimension() == PocketDimension.LEVEL) {
            return RiftEntity.Kind.EXIT; // anyone inside a pocket, owner or visitor, can always tear a way out
        }
        return status.path() == HammerspacePath.POCKET && status.tier() > 0 ? RiftEntity.Kind.DOOR : RiftEntity.Kind.STORAGE;
    }

    /** The Hammerspace key: tears a crack open beside the player, or seals the one they already have open. */
    public static void toggleRift(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive()) {
            return;
        }
        RiftEntity existing = activeRift(player);
        if (existing != null) {
            if (player.containerMenu instanceof HammerspaceMenu) {
                player.closeContainer();
            }
            existing.close();
            ACTIVE_RIFTS.remove(player.getUUID());
            return;
        }

        HammerspaceStatus status = ModAttachments.status(player);
        boolean inPocket = level(player).dimension() == PocketDimension.LEVEL;
        if (!status.attuned() && !inPocket) {
            if (HammerspaceConfig.REQUIRE_ATTUNEMENT) {
                tell(player, "hammerspace.msg.not_attuned");
                return;
            }
            status = status.withAttuned(true);
            ModAttachments.setStatus(player, status);
        }

        RiftEntity.Kind kind = kindFor(player, status);
        RiftEntity rift = tearOpen(player, kind);
        if (rift == null) {
            warn(player, "hammerspace.msg.no_room");
            return;
        }
        setActiveRift(player, rift);
    }

    /**
     * Finds open air beside the player and splits it. A small storage crack hangs at the player's side; a
     * doorway prefers the space straight ahead, so the player can simply keep walking into it.
     */
    private static @Nullable RiftEntity tearOpen(ServerPlayer player, RiftEntity.Kind kind) {
        ServerLevel level = level(player);
        Vec3 look = RiftEntity.frontNormal(player.getYRot());
        Vec3 side = RiftEntity.across(player.getYRot());
        double[][] spots = kind.walkable()
                ? new double[][]{{0.0, 2.2}, {1.4, 1.4}, {-1.4, 1.4}}
                : new double[][]{{1.2, 1.0}, {-1.2, 1.0}, {0.0, 1.7}};
        double lift = kind.walkable() ? 0.0 : 0.2;

        for (double[] spot : spots) {
            Vec3 base = player.position().add(side.scale(spot[0])).add(look.scale(spot[1])).add(0.0, lift, 0.0);
            AABB box = new AABB(base.x - kind.halfWidth, base.y + 0.05, base.z - kind.halfWidth,
                    base.x + kind.halfWidth, base.y + kind.height, base.z + kind.halfWidth).deflate(0.1);
            if (!level.noCollision(box)) {
                continue;
            }
            // Face back toward the player.
            float yaw = RiftEntity.yawFacing(player.getX() - base.x, player.getZ() - base.z);
            RiftEntity rift = RiftEntity.create(ModEntities.RIFT, level, player, kind, base, yaw, false);
            level.addFreshEntity(rift);
            return rift;
        }
        return null;
    }

    /** Clicking a crack: reach in and open the hammerspace. */
    public static void reachInto(ServerPlayer player, RiftEntity rift) {
        if (player.isSpectator() || !player.isAlive() || rift.isClosing()) {
            return;
        }
        if (!rift.isOwnedBy(player)) {
            tell(player, "hammerspace.msg.not_yours");
            return;
        }
        if (player.distanceToSqr(rift.center()) > REACH * REACH) {
            return;
        }
        if (player.containerMenu instanceof HammerspaceMenu) {
            return;
        }
        rift.touch();
        setActiveRift(player, rift);
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, p) -> HammerspaceMenu.forServer(containerId, inventory, player, rift),
                Component.translatable("container.hammerspace.hammerspace")));
    }

    /** The upgrade screen's Back button: reach back into the crack that is still hanging open. */
    public static void reopen(ServerPlayer player) {
        RiftEntity rift = activeRift(player);
        if (rift != null) {
            reachInto(player, rift);
        }
    }

    /** Chooses a path (from tier 0) or folds the current path to the next tier, if the player can pay. */
    public static void upgrade(ServerPlayer player, int action) {
        HammerspaceStatus status = ModAttachments.status(player);
        if (!status.attuned()) {
            tell(player, "hammerspace.msg.not_attuned");
            return;
        }
        RiftEntity rift = activeRift(player);
        if (rift != null) {
            rift.touch();
        }

        HammerspacePath path;
        int targetTier;
        switch (action) {
            case ACTION_CHOOSE_EXPANSE, ACTION_CHOOSE_POCKET -> {
                if (status.path() != HammerspacePath.NONE) {
                    return;
                }
                path = action == ACTION_CHOOSE_EXPANSE ? HammerspacePath.EXPANSE : HammerspacePath.POCKET;
                targetTier = 1;
            }
            case ACTION_UPGRADE -> {
                if (status.path() == HammerspacePath.NONE) {
                    return;
                }
                if (status.isMaxTier()) {
                    tell(player, "hammerspace.msg.max_tier");
                    return;
                }
                path = status.path();
                targetTier = status.tier() + 1;
            }
            default -> {
                return;
            }
        }

        List<HammerspaceTiers.Cost> costs = HammerspaceTiers.costFor(path, targetTier);
        boolean free = player.isCreative();
        if (!free && !HammerspaceTiers.canAfford(player, costs)) {
            warn(player, "hammerspace.msg.cannot_afford");
            return;
        }

        HammerspaceStatus next = status.withPath(path).withTier(targetTier);

        if (path == HammerspacePath.POCKET) {
            // Build (or grow) the plot before taking payment, so a missing dimension never eats items.
            HammerspaceStatus built = PocketDimension.prepareForTier(player, next, status.tier());
            if (built == null) {
                warn(player, "hammerspace.msg.pocket_missing");
                return;
            }
            next = built;
        }

        if (!free) {
            HammerspaceTiers.consume(player, costs);
        }
        ModAttachments.setStatus(player, next);

        // Choosing the pocket path tears the open crack wide enough to walk through, right away.
        if (rift != null && rift.kind() == RiftEntity.Kind.STORAGE && path == HammerspacePath.POCKET) {
            rift.setKind(kindFor(player, next));
        }

        ServerLevel level = level(player);
        level.playSound((Player) null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.3F);
        level.playSound((Player) null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 0.6F + 0.15F * targetTier);

        if (targetTier == 1) {
            tell(player, path == HammerspacePath.EXPANSE ? "hammerspace.msg.chose_expanse" : "hammerspace.msg.chose_pocket");
        } else {
            tell(player, "hammerspace.msg.upgraded", Component.translatable(path.translationKey()), targetTier);
        }
    }

    private HammerspaceActions() {
    }
}
