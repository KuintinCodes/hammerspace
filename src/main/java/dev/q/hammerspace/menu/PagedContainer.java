package dev.q.hammerspace.menu;

import dev.q.hammerspace.data.HammerspaceStorage;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** A 54-slot window onto one page of a player's {@link HammerspaceStorage}. Server side only. */
public final class PagedContainer implements Container {
    private final HammerspaceStorage storage;
    private int page;

    public PagedContainer(HammerspaceStorage storage) {
        this.storage = storage;
    }

    public HammerspaceStorage storage() {
        return storage;
    }

    public int page() {
        return page;
    }

    public void setPage(int page) {
        this.page = Math.max(0, Math.min(page, HammerspaceStorage.MAX_PAGES - 1));
    }

    public int firstSlot() {
        return page * HammerspaceStorage.PAGE_SIZE;
    }

    @Override
    public int getContainerSize() {
        return HammerspaceStorage.PAGE_SIZE;
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < HammerspaceStorage.PAGE_SIZE; i++) {
            if (!getItem(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return storage.get(firstSlot() + slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack stack = getItem(slot);
        if (stack.isEmpty() || amount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack taken = stack.split(amount);
        if (stack.isEmpty()) {
            storage.set(firstSlot() + slot, ItemStack.EMPTY);
        }
        setChanged();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = getItem(slot);
        storage.set(firstSlot() + slot, ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        storage.set(firstSlot() + slot, stack.isEmpty() ? ItemStack.EMPTY : stack);
        setChanged();
    }

    @Override
    public void setChanged() {
        // Player attachments are saved with the player; nothing to mark here.
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < HammerspaceStorage.PAGE_SIZE; i++) {
            storage.set(firstSlot() + i, ItemStack.EMPTY);
        }
    }
}
