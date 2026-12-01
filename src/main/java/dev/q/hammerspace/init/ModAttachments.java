package dev.q.hammerspace.init;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.data.HammerspaceStatus;
import dev.q.hammerspace.data.HammerspaceStorage;
import dev.q.hammerspace.data.PocketReturn;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Player data. All three attachments survive death: the hammerspace is a fold in space, not a backpack.
 */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Hammerspace.MODID);

    /** Small, synced to the owning client so screens and keybinds know the player's path and tier. */
    public static final Supplier<AttachmentType<HammerspaceStatus>> STATUS = ATTACHMENT_TYPES.register("status",
            () -> AttachmentType.builder(() -> HammerspaceStatus.DEFAULT)
                    .serialize(HammerspaceStatus.MAP_CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, HammerspaceStatus.STREAM_CODEC)
                    .build());

    /** The items. Server side only; the open menu syncs whichever page is being viewed. */
    public static final Supplier<AttachmentType<HammerspaceStorage>> STORAGE = ATTACHMENT_TYPES.register("storage",
            () -> AttachmentType.builder(HammerspaceStorage::new)
                    .serialize(HammerspaceStorage.MAP_CODEC)
                    .copyOnDeath()
                    .build());

    /** Where to send the player when they step back out of their pocket dimension. */
    public static final Supplier<AttachmentType<PocketReturn>> POCKET_RETURN = ATTACHMENT_TYPES.register("pocket_return",
            () -> AttachmentType.builder(() -> PocketReturn.NONE)
                    .serialize(PocketReturn.MAP_CODEC)
                    .copyOnDeath()
                    .build());

    private ModAttachments() {
    }
}
