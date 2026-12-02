package dev.q.hammerspace.client;

import dev.q.hammerspace.entity.RiftEntity;
import dev.q.hammerspace.network.ModPayloads;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;

/**
 * What the server told this client about pocket access: whose pockets it may walk into. Used only to decide
 * which cracks are worth trying; the server checks again before anyone is moved.
 */
public final class ClientAccess {
    private static Set<UUID> owners = Set.of();
    private static boolean admin;

    public static void update(ModPayloads.AccessList list) {
        owners = Set.copyOf(list.owners());
        admin = list.admin();
    }

    public static void reset() {
        owners = Set.of();
        admin = false;
    }

    /** May the local player walk through this crack? Their own always; another's doorway if they were let in. */
    public static boolean mayWalkThrough(RiftEntity rift, LocalPlayer player, ClientLevel level) {
        if (rift.ownerEntityId() == player.getId()) {
            return true;
        }
        if (rift.kind() != RiftEntity.Kind.DOOR) {
            return false;
        }
        Entity owner = level.getEntity(rift.ownerEntityId());
        return owner != null && (admin || owners.contains(owner.getUUID()));
    }

    private ClientAccess() {
    }
}
