package dev.q.hammerspace.menu;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;

/** A hammerspace slot. Slots beyond the player's current capacity are sealed: hidden and unusable. */
public class HammerSlot extends Slot {
    private final HammerspaceMenu menu;

    public HammerSlot(HammerspaceMenu menu, Container container, int index, int x, int y) {
        super(container, index, x, y);
        this.menu = menu;
    }

    @Override
    public boolean isActive() {
        return menu.isUnlocked(getContainerSlot());
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return isActive() && super.mayPlace(stack);
    }

    @Override
    public boolean mayPickup(Player player) {
        return isActive() && super.mayPickup(player);
    }
}
