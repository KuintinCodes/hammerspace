package dev.q.hammerspace.init;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.data.HammerspaceStatus;
import dev.q.hammerspace.data.HammerspaceStorage;
import dev.q.hammerspace.data.PocketReturn;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.player.Player;

/**
 * Player data, via Fabric's data attachment API. All three survive death: the hammerspace is a fold in
 * space, not a backpack.
 */
public final class ModAttachments {
    /** Small, synced to the owning client so screens know the player's path and tier. */
    public static final AttachmentType<HammerspaceStatus> STATUS = AttachmentRegistry.create(Hammerspace.id("status"),
            builder -> builder
                    .initializer(() -> HammerspaceStatus.DEFAULT)
                    .persistent(HammerspaceStatus.MAP_CODEC.codec())
                    .copyOnDeath()
                    .syncWith(HammerspaceStatus.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    /** The items. Server side only; the open menu syncs whichever page is being viewed. */
    public static final AttachmentType<HammerspaceStorage> STORAGE = AttachmentRegistry.create(Hammerspace.id("storage"),
            builder -> builder
                    .initializer(HammerspaceStorage::new)
                    .persistent(HammerspaceStorage.MAP_CODEC.codec())
                    .copyOnDeath());

    /** The crack the player stepped through into their pocket, so stepping back out lands them there again. */
    public static final AttachmentType<PocketReturn> POCKET_RETURN = AttachmentRegistry.create(Hammerspace.id("pocket_return"),
            builder -> builder
                    .initializer(() -> PocketReturn.NONE)
                    .persistent(PocketReturn.MAP_CODEC.codec())
                    .copyOnDeath());

    public static HammerspaceStatus status(Player player) {
        return player.getAttachedOrCreate(STATUS);
    }

    public static void setStatus(Player player, HammerspaceStatus status) {
        player.setAttached(STATUS, status);
    }

    public static HammerspaceStorage storage(Player player) {
        return player.getAttachedOrCreate(STORAGE);
    }

    public static PocketReturn pocketReturn(Player player) {
        return player.getAttachedOrCreate(POCKET_RETURN);
    }

    public static void setPocketReturn(Player player, PocketReturn value) {
        player.setAttached(POCKET_RETURN, value);
    }

    public static void init() {
    }

    private ModAttachments() {
    }
}
