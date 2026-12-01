package dev.q.hammerspace.menu;

import dev.q.hammerspace.data.HammerspacePath;
import dev.q.hammerspace.data.HammerspaceStatus;
import dev.q.hammerspace.data.HammerspaceStorage;
import dev.q.hammerspace.data.HammerspaceTiers;
import dev.q.hammerspace.entity.RiftEntity;
import dev.q.hammerspace.init.ModAttachments;
import dev.q.hammerspace.init.ModMenus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The hammerspace GUI backend: one page of 54 storage slots plus the player inventory.
 *
 * <p>Tabs, sorting and depositing go through vanilla's menu-button channel
 * ({@link #clickMenuButton}), so no custom packets are needed for anything inside this screen.
 */
public class HammerspaceMenu extends AbstractContainerMenu {
    public static final int PAGE_SIZE = HammerspaceStorage.PAGE_SIZE;
    public static final int ROWS = 6;

    // Button ids 0..8 switch to that tab.
    public static final int BTN_SORT_PAGE = 20;
    public static final int BTN_SORT_ALL = 21;
    public static final int BTN_DEPOSIT = 22;
    public static final int BTN_QUICK_STACK = 23;

    private static final int DATA_PAGE = 0;
    private static final int DATA_CAPACITY = 1;
    private static final int DATA_PAGES = 2;
    private static final int DATA_TIER = 3;
    private static final int DATA_PATH = 4;
    private static final int DATA_COUNT = 5;

    private final ContainerData data;
    private final PagedContainer paged;      // null on the client
    private final ServerPlayer owner;        // null on the client

    private final RiftEntity rift;           // the crack this window reaches through; null on the client

    /** Client constructor, used by the {@code MenuType}. Slot contents and data arrive from the server. */
    public HammerspaceMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, new SimpleContainer(PAGE_SIZE), new SimpleContainerData(DATA_COUNT), null, null, null);
    }

    private HammerspaceMenu(int containerId, Inventory playerInventory, Container view, ContainerData data,
                            PagedContainer paged, ServerPlayer owner, RiftEntity rift) {
        super(ModMenus.HAMMERSPACE, containerId);
        checkContainerSize(view, PAGE_SIZE);
        checkContainerDataCount(data, DATA_COUNT);
        this.data = data;
        this.paged = paged;
        this.owner = owner;
        this.rift = rift;

        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new HammerSlot(this, view, row * 9 + col, 8 + col * 18, 18 + row * 18));
            }
        }
        addStandardInventorySlots(playerInventory, 8, 140);
        addDataSlots(data);
    }

    /** Server constructor: a live window onto the player's storage, held open through {@code rift}. */
    public static HammerspaceMenu forServer(int containerId, Inventory playerInventory, ServerPlayer owner, RiftEntity rift) {
        HammerspaceStorage storage = ModAttachments.storage(owner);
        PagedContainer paged = new PagedContainer(storage);
        ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                HammerspaceStatus status = ModAttachments.status(owner);
                return switch (index) {
                    case DATA_PAGE -> paged.page();
                    case DATA_CAPACITY -> HammerspaceTiers.capacity(status);
                    case DATA_PAGES -> HammerspaceTiers.pages(status.path(), status.tier());
                    case DATA_TIER -> status.tier();
                    case DATA_PATH -> status.path().ordinal();
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                if (index == DATA_PAGE) {
                    paged.setPage(value);
                }
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
        return new HammerspaceMenu(containerId, playerInventory, paged, data, paged, owner, rift);
    }

    // ---------------------------------------------------------------------------------------------
    // State, readable on both sides
    // ---------------------------------------------------------------------------------------------

    public int currentPage() {
        return data.get(DATA_PAGE);
    }

    public int capacity() {
        return data.get(DATA_CAPACITY);
    }

    public int pageCount() {
        return Math.max(1, data.get(DATA_PAGES));
    }

    public int tier() {
        return data.get(DATA_TIER);
    }

    public HammerspacePath path() {
        return HammerspacePath.byId(data.get(DATA_PATH));
    }

    public boolean searchUnlocked() {
        return HammerspaceTiers.searchUnlocked(path(), tier());
    }

    public boolean isUnlocked(int slotInPage) {
        return currentPage() * PAGE_SIZE + slotInPage < capacity();
    }

    // ---------------------------------------------------------------------------------------------
    // Buttons: tabs, sorting and depositing
    // ---------------------------------------------------------------------------------------------

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (paged == null) {
            return false;
        }
        int capacity = capacity();
        HammerspaceStorage storage = paged.storage();
        if (id >= 0 && id < HammerspaceStorage.MAX_PAGES) {
            if (id < pageCount()) {
                paged.setPage(id);
                return true;
            }
            return false;
        }
        switch (id) {
            case BTN_SORT_PAGE -> storage.sortRange(paged.firstSlot(), Math.min(capacity, paged.firstSlot() + PAGE_SIZE));
            case BTN_SORT_ALL -> storage.sortRange(0, capacity);
            case BTN_DEPOSIT -> storage.depositFrom(player.getInventory(), capacity, false, paged.firstSlot());
            case BTN_QUICK_STACK -> storage.depositFrom(player.getInventory(), capacity, true, paged.firstSlot());
            default -> {
                return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------------------------------------
    // Shift-clicking
    // ---------------------------------------------------------------------------------------------

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack raw = slot.getItem();
        ItemStack original = raw.copy();
        int playerStart = PAGE_SIZE;
        int playerEnd = slots.size();

        if (index < PAGE_SIZE) {
            // Hammerspace -> player inventory, hotbar last.
            if (!moveItemStackTo(raw, playerStart, playerEnd, true)) {
                return ItemStack.EMPTY;
            }
        } else if (paged != null) {
            // Player -> hammerspace. On the server this reaches every unlocked page, starting with the open one.
            ItemStack rest = paged.storage().insert(raw, capacity(), paged.firstSlot());
            if (rest.getCount() == raw.getCount()) {
                return ItemStack.EMPTY;
            }
            raw.setCount(rest.getCount());
        } else if (!moveItemStackTo(raw, 0, PAGE_SIZE, false)) {
            // Client-side prediction for the visible page; the server's result wins.
            return ItemStack.EMPTY;
        }

        if (raw.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    /** The crack this window reaches through (server side). */
    public RiftEntity rift() {
        return rift;
    }

    /** Your hand has to stay in the crack: walk away or let it seal and the window closes. */
    @Override
    public boolean stillValid(Player player) {
        if (owner == null) {
            return true;
        }
        return player == owner && player.isAlive() && rift != null && !rift.isRemoved() && !rift.isClosing()
                && rift.level() == player.level() && player.distanceToSqr(rift.center()) < 7.0 * 7.0;
    }
}
