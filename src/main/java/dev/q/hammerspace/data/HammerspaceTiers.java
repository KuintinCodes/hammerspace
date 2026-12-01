package dev.q.hammerspace.data;

import dev.q.hammerspace.init.ModItems;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Every number that defines progression lives here, so balancing is a one-file job.
 * Shared by server (validation) and client (upgrade screen).
 */
public final class HammerspaceTiers {
    public static final int MAX_TIER = 5;

    /** Slots in the basic crack, before a path is chosen. */
    public static final int BASE_CAPACITY = 27;

    /** Expanse path: pages (54 slots each) unlocked at tiers 0..5. */
    private static final int[] EXPANSE_PAGES = {0, 2, 3, 5, 7, 9};

    /** Pocket path: plot half-width (the plot is 2r+1 blocks across) and interior height at tiers 1..5. */
    private static final int[] POCKET_RADIUS = {0, 8, 16, 24, 40, 64};
    private static final int[] POCKET_HEIGHT = {0, 10, 16, 24, 32, 48};

    public record Cost(Supplier<? extends Item> item, int count) {
        public ItemStack display() {
            return new ItemStack(item.get(), count);
        }
    }

    private static Cost cost(Supplier<? extends Item> item, int count) {
        return new Cost(item, count);
    }

    /** What it costs to reach {@code targetTier} on {@code path}. Tier 1 is the cost of choosing the path. */
    public static List<Cost> costFor(HammerspacePath path, int targetTier) {
        return switch (path) {
            case EXPANSE -> switch (targetTier) {
                case 1 -> List.of(cost(() -> ModItems.SPATIAL_FOLD, 2), cost(() -> Items.AMETHYST_SHARD, 16));
                case 2 -> List.of(cost(() -> ModItems.SPATIAL_FOLD, 4), cost(() -> Items.DIAMOND, 8));
                case 3 -> List.of(cost(() -> ModItems.SPATIAL_FOLD, 6), cost(() -> Items.NETHERITE_SCRAP, 4));
                case 4 -> List.of(cost(() -> ModItems.SPATIAL_FOLD, 8), cost(() -> Items.SHULKER_SHELL, 4));
                case 5 -> List.of(cost(() -> ModItems.SPATIAL_FOLD, 12), cost(() -> Items.NETHER_STAR, 1));
                default -> List.of();
            };
            case POCKET -> switch (targetTier) {
                case 1 -> List.of(cost(() -> ModItems.SPATIAL_FOLD, 4), cost(() -> Items.ENDER_PEARL, 8), cost(() -> Items.CRYING_OBSIDIAN, 4));
                case 2 -> List.of(cost(() -> ModItems.SPATIAL_FOLD, 6), cost(() -> Items.DIAMOND, 4), cost(() -> Items.END_STONE, 16));
                case 3 -> List.of(cost(() -> ModItems.SPATIAL_FOLD, 8), cost(() -> Items.SHULKER_SHELL, 4), cost(() -> Items.CHORUS_FRUIT, 8));
                case 4 -> List.of(cost(() -> ModItems.SPATIAL_FOLD, 10), cost(() -> Items.NETHERITE_SCRAP, 4));
                case 5 -> List.of(cost(() -> ModItems.SPATIAL_FOLD, 14), cost(() -> Items.NETHER_STAR, 1));
                default -> List.of();
            };
            case NONE -> List.of();
        };
    }

    /** How many hammerspace slots the player can use. */
    public static int capacity(HammerspacePath path, int tier) {
        if (tier <= 0 || path == HammerspacePath.NONE) {
            return BASE_CAPACITY;
        }
        if (path == HammerspacePath.EXPANSE) {
            return EXPANSE_PAGES[Math.min(tier, MAX_TIER)] * HammerspaceStorage.PAGE_SIZE;
        }
        // The pocket path keeps a small crack as an entry foyer; it widens to a full page at tier 3.
        return tier >= 3 ? HammerspaceStorage.PAGE_SIZE : BASE_CAPACITY;
    }

    public static int capacity(HammerspaceStatus status) {
        return capacity(status.path(), status.tier());
    }

    public static int pages(HammerspacePath path, int tier) {
        int capacity = capacity(path, tier);
        return Math.max(1, (capacity + HammerspaceStorage.PAGE_SIZE - 1) / HammerspaceStorage.PAGE_SIZE);
    }

    public static boolean searchUnlocked(HammerspacePath path, int tier) {
        return path == HammerspacePath.EXPANSE && tier >= 2;
    }

    public static int pocketRadius(int tier) {
        return POCKET_RADIUS[Math.max(1, Math.min(tier, MAX_TIER))];
    }

    public static int pocketHeight(int tier) {
        return POCKET_HEIGHT[Math.max(1, Math.min(tier, MAX_TIER))];
    }

    public static int count(Player player, Item item) {
        Inventory inventory = player.getInventory();
        int total = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    public static boolean canAfford(Player player, List<Cost> costs) {
        for (Cost cost : costs) {
            if (count(player, cost.item().get()) < cost.count()) {
                return false;
            }
        }
        return true;
    }

    /** Removes the cost from the player's inventory. Call {@link #canAfford} first. */
    public static void consume(Player player, List<Cost> costs) {
        Inventory inventory = player.getInventory();
        for (Cost cost : costs) {
            Item item = cost.item().get();
            int left = cost.count();
            for (int i = 0; i < inventory.getContainerSize() && left > 0; i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack.is(item)) {
                    int taken = Math.min(left, stack.getCount());
                    stack.shrink(taken);
                    left -= taken;
                }
            }
        }
        inventory.setChanged();
    }

    private HammerspaceTiers() {
    }
}
