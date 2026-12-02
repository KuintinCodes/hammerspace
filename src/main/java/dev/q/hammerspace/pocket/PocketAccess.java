package dev.q.hammerspace.pocket;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.network.ModPayloads;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;

/**
 * Who may enter whose pocket.
 *
 * <p>An owner can always enter their own pocket. Anyone else needs to be on the owner's guest list, which
 * starts empty (visiting is opt-in), or to hold the {@code hammerspace:bypass_pocket_access} permission,
 * which operators (permission level 2 and up) have by default and permission mods can grant or deny.
 */
public final class PocketAccess {
    public static final Identifier BYPASS = Hammerspace.id("bypass_pocket_access");

    public static boolean isAdmin(ServerPlayer player) {
        return player.checkPermission(BYPASS, PermissionLevel.GAMEMASTERS);
    }

    public static boolean mayEnter(ServerPlayer visitor, UUID owner) {
        if (visitor.getUUID().equals(owner)) {
            return true;
        }
        MinecraftServer server = visitor.level().getServer();
        return PocketRegistry.get(server).isGuest(owner, visitor.getUUID()) || isAdmin(visitor);
    }

    /** Tells a player's client whose cracks it may walk through, so it only tries the ones that will work. */
    public static void sendAccess(ServerPlayer player) {
        PocketRegistry registry = PocketRegistry.get(player.level().getServer());
        ServerPlayNetworking.send(player, new ModPayloads.AccessList(registry.ownersAdmitting(player.getUUID()), isAdmin(player)));
    }

    /** The owner's Visitors list: everyone online, plus guests who are offline. Sorted by name. */
    public static void sendVisitors(ServerPlayer owner) {
        MinecraftServer server = owner.level().getServer();
        PocketRegistry registry = PocketRegistry.get(server);
        Set<UUID> guests = registry.guestsOf(owner.getUUID());
        List<ModPayloads.VisitorEntry> entries = new ArrayList<>();
        for (ServerPlayer other : server.getPlayerList().getPlayers()) {
            if (other != owner) {
                entries.add(new ModPayloads.VisitorEntry(other.getUUID(), other.getName().getString(),
                        guests.contains(other.getUUID()), true));
            }
        }
        for (UUID guest : guests) {
            if (server.getPlayerList().getPlayer(guest) == null) {
                String name = registry.nameOf(guest);
                entries.add(new ModPayloads.VisitorEntry(guest, name != null ? name : guest.toString().substring(0, 8), true, false));
            }
        }
        entries.sort(Comparator.comparing((ModPayloads.VisitorEntry e) -> e.name().toLowerCase(java.util.Locale.ROOT)));
        ServerPlayNetworking.send(owner, new ModPayloads.VisitorList(entries));
    }

    /** An owner ticked or unticked a player in their Visitors list. */
    public static void setVisitor(ServerPlayer owner, UUID visitor, boolean allowed) {
        if (visitor.equals(owner.getUUID())) {
            return;
        }
        MinecraftServer server = owner.level().getServer();
        PocketRegistry registry = PocketRegistry.get(server);
        ServerPlayer online = server.getPlayerList().getPlayer(visitor);
        if (online != null) {
            registry.rememberName(visitor, online.getName().getString());
        } else if (allowed && registry.nameOf(visitor) == null) {
            return; // only players we have seen can be added
        }
        registry.setGuest(owner.getUUID(), visitor, allowed);
        sendVisitors(owner);
        if (online != null) {
            sendAccess(online);
        }
        // Someone just un-ticked who is inside is sent back out by PocketDimension.tick within half a second.
    }

    /** On join: refresh the player's name for anyone's list, and tell their client whose cracks it may use. */
    public static void onJoin(ServerPlayer player) {
        PocketRegistry registry = PocketRegistry.get(player.level().getServer());
        if (!registry.ownersAdmitting(player.getUUID()).isEmpty()) {
            registry.rememberName(player.getUUID(), player.getName().getString());
        }
        sendAccess(player);
    }

    private PocketAccess() {
    }
}
