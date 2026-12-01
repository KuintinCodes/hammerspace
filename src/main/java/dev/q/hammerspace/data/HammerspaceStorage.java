package dev.q.hammerspace.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * The contents of a player's hammerspace: one flat list of up to {@link #MAX_SLOTS} stacks, viewed a
 * page ({@link #PAGE_SIZE} slots) at a time. How much of it the player can use is decided by
 * {@link HammerspaceTiers#capacity(HammerspaceStatus)}; the list itself is always full size.
 */
public final class HammerspaceStorage {
    public static final int PAGE_SIZE = 54;
    public static final int MAX_PAGES = 9;
    public static final int MAX_SLOTS = PAGE_SIZE * MAX_PAGES;

    private record Entry(int slot, ItemStack stack) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("slot").forGetter(Entry::slot),
                ItemStack.CODEC.fieldOf("item").forGetter(Entry::stack)
        ).apply(instance, Entry::new));
    }

    public static final MapCodec<HammerspaceStorage> MAP_CODEC = Entry.CODEC.listOf()
            .optionalFieldOf("items", List.of())
            .xmap(HammerspaceStorage::fromEntries, HammerspaceStorage::toEntries);

    private static final Comparator<ItemStack> SORT_ORDER = Comparator
            .comparing((ItemStack stack) -> BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
            .thenComparing(stack -> stack.getHoverName().getString())
            .thenComparing(ItemStack::getCount, Comparator.reverseOrder());

    private final NonNullList<ItemStack> items = NonNullList.withSize(MAX_SLOTS, ItemStack.EMPTY);

    public HammerspaceStorage() {
    }

    private static HammerspaceStorage fromEntries(List<Entry> entries) {
        HammerspaceStorage storage = new HammerspaceStorage();
        for (Entry entry : entries) {
            if (entry.slot() >= 0 && entry.slot() < MAX_SLOTS) {
                storage.items.set(entry.slot(), entry.stack());
            }
        }
        return storage;
    }

    private List<Entry> toEntries() {
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < MAX_SLOTS; i++) {
            ItemStack stack = items.get(i);
            if (!stack.isEmpty()) {
                entries.add(new Entry(i, stack));
            }
        }
        return entries;
    }

    public ItemStack get(int slot) {
        return slot >= 0 && slot < MAX_SLOTS ? items.get(slot) : ItemStack.EMPTY;
    }

    public void set(int slot, ItemStack stack) {
        if (slot >= 0 && slot < MAX_SLOTS) {
            items.set(slot, stack);
        }
    }

    public int usedSlots(int capacity) {
        int used = 0;
        for (int i = 0; i < Math.min(capacity, MAX_SLOTS); i++) {
            if (!items.get(i).isEmpty()) {
                used++;
            }
        }
        return used;
    }

    public boolean containsItemLike(ItemStack stack, int capacity) {
        for (int i = 0; i < Math.min(capacity, MAX_SLOTS); i++) {
            if (ItemStack.isSameItemSameComponents(items.get(i), stack)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Inserts as much of {@code stack} as fits within the first {@code capacity} slots, topping up
     * matching stacks first and then filling empty slots. Both passes start at {@code preferredStart}
     * (usually the first slot of the page being viewed) and wrap around.
     *
     * @return what did not fit; empty if everything went in
     */
    public ItemStack insert(ItemStack stack, int capacity, int preferredStart) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int limit = Math.min(capacity, MAX_SLOTS);
        if (limit <= 0) {
            return stack;
        }
        int start = Math.floorMod(preferredStart, limit);
        ItemStack remaining = stack.copy();

        for (int n = 0; n < limit && !remaining.isEmpty(); n++) {
            int i = (start + n) % limit;
            ItemStack existing = items.get(i);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, remaining)) {
                int space = existing.getMaxStackSize() - existing.getCount();
                if (space > 0) {
                    int moved = Math.min(space, remaining.getCount());
                    existing.grow(moved);
                    remaining.shrink(moved);
                }
            }
        }
        for (int n = 0; n < limit && !remaining.isEmpty(); n++) {
            int i = (start + n) % limit;
            if (items.get(i).isEmpty()) {
                int moved = Math.min(remaining.getMaxStackSize(), remaining.getCount());
                items.set(i, remaining.split(moved));
            }
        }
        return remaining;
    }

    /** Merges partial stacks and sorts slots {@code [from, to)} by item id, then name, then count. */
    public void sortRange(int from, int to) {
        from = Math.max(0, from);
        to = Math.min(MAX_SLOTS, to);
        if (from >= to) {
            return;
        }
        List<ItemStack> merged = new ArrayList<>();
        for (int i = from; i < to; i++) {
            ItemStack stack = items.get(i);
            items.set(i, ItemStack.EMPTY);
            if (stack.isEmpty()) {
                continue;
            }
            for (ItemStack target : merged) {
                if (stack.isEmpty()) {
                    break;
                }
                if (ItemStack.isSameItemSameComponents(target, stack)) {
                    int space = target.getMaxStackSize() - target.getCount();
                    int moved = Math.min(space, stack.getCount());
                    if (moved > 0) {
                        target.grow(moved);
                        stack.shrink(moved);
                    }
                }
            }
            if (!stack.isEmpty()) {
                merged.add(stack);
            }
        }
        merged.sort(SORT_ORDER);
        int slot = from;
        for (ItemStack stack : merged) {
            items.set(slot++, stack);
        }
    }

    /**
     * Moves items from the player's main inventory (never the hotbar, armor or offhand) into the hammerspace.
     *
     * @param onlyMatching if true, only moves items that the hammerspace already holds ("quick stack")
     * @return how many items were moved
     */
    public int depositFrom(Inventory inventory, int capacity, boolean onlyMatching, int preferredStart) {
        int moved = 0;
        for (int i = 9; i < 36; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (onlyMatching && !containsItemLike(stack, capacity)) {
                continue;
            }
            ItemStack rest = insert(stack, capacity, preferredStart);
            moved += stack.getCount() - rest.getCount();
            inventory.setItem(i, rest);
        }
        if (moved > 0) {
            inventory.setChanged();
        }
        return moved;
    }
}
