package dev.q.hammerspace.menu;

import dev.q.hammerspace.HammerspaceConfig;
import dev.q.hammerspace.data.HammerspacePath;
import dev.q.hammerspace.data.HammerspaceStatus;
import dev.q.hammerspace.data.HammerspaceStorage;
import dev.q.hammerspace.data.HammerspaceTiers;
import dev.q.hammerspace.init.ModAttachments;
import dev.q.hammerspace.init.ModMenus;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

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

    // The visible crack, server side only.
    private Vec3 crackBase;
    private double crackRightX;
    private double crackRightZ;
    private final double[] crackJag = new double[7];
    private int crackAge;

    /** Client constructor, used by the {@code MenuType}. Slot contents and data arrive from the server. */
    public HammerspaceMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, new SimpleContainer(PAGE_SIZE), new SimpleContainerData(DATA_COUNT), null, null);
    }

    private HammerspaceMenu(int containerId, Inventory playerInventory, Container view, ContainerData data,
                            PagedContainer paged, ServerPlayer owner) {
        super(ModMenus.HAMMERSPACE.get(), containerId);
        checkContainerSize(view, PAGE_SIZE);
        checkContainerDataCount(data, DATA_COUNT);
        this.data = data;
        this.paged = paged;
        this.owner = owner;

        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new HammerSlot(this, view, row * 9 + col, 8 + col * 18, 18 + row * 18));
            }
        }
        addStandardInventorySlots(playerInventory, 8, 140);
        addDataSlots(data);
    }

    /** Server constructor: a live window onto the player's storage. */
    public static HammerspaceMenu forServer(int containerId, Inventory playerInventory, ServerPlayer owner) {
        HammerspaceStorage storage = owner.getData(ModAttachments.STORAGE);
        PagedContainer paged = new PagedContainer(storage);
        ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                HammerspaceStatus status = owner.getData(ModAttachments.STATUS);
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
        HammerspaceMenu menu = new HammerspaceMenu(containerId, playerInventory, paged, data, paged, owner);
        menu.openCrack();
        return menu;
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

    @Override
    public boolean stillValid(Player player) {
        return owner == null || (player == owner && player.isAlive());
    }

    // ---------------------------------------------------------------------------------------------
    // The crack: a jagged seam of particles hanging in the air beside the player
    // ---------------------------------------------------------------------------------------------

    private void openCrack() {
        double yaw = Math.toRadians(owner.getYRot());
        double lookX = -Math.sin(yaw);
        double lookZ = Math.cos(yaw);
        crackRightX = -lookZ;
        crackRightZ = lookX;
        crackBase = new Vec3(
                owner.getX() + crackRightX * 1.1 + lookX * 0.7,
                owner.getY() + 0.05,
                owner.getZ() + crackRightZ * 1.1 + lookZ * 0.7);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < crackJag.length; i++) {
            crackJag[i] = (i == 0 || i == crackJag.length - 1) ? 0.0 : random.nextDouble(-1.0, 1.0);
        }

        ServerLevel level = (ServerLevel) owner.level();
        level.playSound((Player) null, crackBase.x, crackBase.y + 1.0, crackBase.z,
                SoundEvents.ENDER_CHEST_OPEN, SoundSource.PLAYERS, 0.6F, 0.6F);
        level.playSound((Player) null, crackBase.x, crackBase.y + 1.0, crackBase.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 0.5F);
        if (HammerspaceConfig.CRACK_PARTICLES.get()) {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, crackBase.x, crackBase.y + 1.0, crackBase.z,
                    40, 0.05, 0.8, 0.05, 0.08);
        }
    }

    /** Lateral offset of the seam at height {@code t} (0 = bottom, 1 = top), as a jagged polyline. */
    private double seamOffset(double t) {
        double scaled = t * (crackJag.length - 1);
        int i = Math.min((int) scaled, crackJag.length - 2);
        double frac = scaled - i;
        return (crackJag[i] * (1.0 - frac) + crackJag[i + 1] * frac) * 0.16;
    }

    /** Called every server tick while the menu is open. */
    public void serverTick(ServerPlayer player) {
        if (crackBase == null || !HammerspaceConfig.CRACK_PARTICLES.get()) {
            return;
        }
        crackAge++;
        ServerLevel level = (ServerLevel) player.level();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double height = 1.9;
        for (int i = 0; i < 6; i++) {
            double t = random.nextDouble();
            double offset = seamOffset(t);
            double x = crackBase.x + crackRightX * offset;
            double y = crackBase.y + t * height;
            double z = crackBase.z + crackRightZ * offset;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y, z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        if (crackAge % 3 == 0) {
            level.sendParticles(ParticleTypes.PORTAL, crackBase.x, crackBase.y + height / 2, crackBase.z,
                    4, 0.05, 0.6, 0.05, 0.4);
        }
        if (crackAge % 12 == 0) {
            double t = random.nextDouble(0.2, 0.8);
            level.sendParticles(ParticleTypes.END_ROD, crackBase.x + crackRightX * seamOffset(t),
                    crackBase.y + t * height, crackBase.z + crackRightZ * seamOffset(t), 1, 0.0, 0.0, 0.0, 0.01);
        }
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (owner != null && crackBase != null && player.level() instanceof ServerLevel level) {
            level.playSound((Player) null, crackBase.x, crackBase.y + 1.0, crackBase.z,
                    SoundEvents.ENDER_CHEST_CLOSE, SoundSource.PLAYERS, 0.5F, 0.7F);
            if (HammerspaceConfig.CRACK_PARTICLES.get()) {
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, crackBase.x, crackBase.y + 1.0, crackBase.z,
                        25, 0.02, 0.7, 0.02, 0.02);
            }
        }
    }
}
