package dev.q.hammerspace.server;

import dev.q.hammerspace.HammerspaceConfig;
import dev.q.hammerspace.data.HammerspacePath;
import dev.q.hammerspace.data.HammerspaceStatus;
import dev.q.hammerspace.data.HammerspaceTiers;
import dev.q.hammerspace.init.ModAttachments;
import dev.q.hammerspace.menu.HammerspaceMenu;
import dev.q.hammerspace.pocket.PocketDimension;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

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
        HammerspaceStatus status = player.getData(ModAttachments.STATUS);
        if (status.attuned()) {
            tell(player, "hammerspace.msg.already_attuned");
            return;
        }
        player.setData(ModAttachments.STATUS, status.withAttuned(true));
        crystal.consume(1, player);

        ServerLevel level = level(player);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1.0, player.getZ(),
                80, 0.4, 0.8, 0.4, 0.15);
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(),
                20, 0.6, 0.8, 0.6, 0.02);
        level.playSound((Player) null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 0.5F);
        level.playSound((Player) null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7F, 1.6F);
        tell(player, "hammerspace.msg.attuned");
    }

    /** Opens the crack beside the player. Closes it instead if it is already open. */
    public static void open(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive()) {
            return;
        }
        if (player.containerMenu instanceof HammerspaceMenu) {
            player.closeContainer();
            return;
        }
        HammerspaceStatus status = player.getData(ModAttachments.STATUS);
        if (!status.attuned()) {
            if (HammerspaceConfig.REQUIRE_ATTUNEMENT.get()) {
                tell(player, "hammerspace.msg.not_attuned");
                return;
            }
            player.setData(ModAttachments.STATUS, status.withAttuned(true));
        }
        // Make sure the client's copy is current before the upgrade screen can read it.
        player.syncData(ModAttachments.STATUS.get());
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, p) -> HammerspaceMenu.forServer(containerId, inventory, player),
                Component.translatable("container.hammerspace.hammerspace")));
    }

    /** Chooses a path (from tier 0) or folds the current path to the next tier, if the player can pay. */
    public static void upgrade(ServerPlayer player, int action) {
        HammerspaceStatus status = player.getData(ModAttachments.STATUS);
        if (!status.attuned()) {
            tell(player, "hammerspace.msg.not_attuned");
            return;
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
        player.setData(ModAttachments.STATUS, next);

        ServerLevel level = level(player);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1.0, player.getZ(),
                60, 0.5, 0.9, 0.5, 0.2);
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
