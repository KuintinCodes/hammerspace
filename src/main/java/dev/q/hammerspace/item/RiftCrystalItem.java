package dev.q.hammerspace.item;

import dev.q.hammerspace.init.ModAttachments;
import dev.q.hammerspace.server.HammerspaceActions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Right-click to attune: the crystal shatters and the player can open their hammerspace from then on. */
public class RiftCrystalItem extends Item {
    public RiftCrystalItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        // The status attachment is synced to its owner, so the client can predict the outcome.
        if (player.getData(ModAttachments.STATUS).attuned()) {
            if (player instanceof ServerPlayer serverPlayer) {
                HammerspaceActions.tell(serverPlayer, "hammerspace.msg.already_attuned");
            }
            return InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            ItemStack stack = player.getItemInHand(hand);
            HammerspaceActions.attune(serverPlayer, stack);
        }
        return InteractionResult.SUCCESS;
    }
}
