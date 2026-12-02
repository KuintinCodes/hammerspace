package dev.q.hammerspace.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.client.HammerspaceClient;
import dev.q.hammerspace.data.HammerspacePath;
import dev.q.hammerspace.network.ModPayloads;
import dev.q.hammerspace.menu.HammerSlot;
import dev.q.hammerspace.menu.HammerspaceMenu;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Reaching into the crack: an astral vault framed in silver, its slots sunk into drifting void, with tabs
 * along the top, an inventory-management column on the left and a search field on the right.
 */
public class HammerspaceScreen extends AbstractContainerScreen<HammerspaceMenu> {
    private static final Identifier BACKGROUND = Hammerspace.id("textures/gui/container/hammerspace.png");
    private static final Identifier PANEL = Hammerspace.id("astral/panel");
    private static final Identifier SEARCH_FIELD = Hammerspace.id("astral/search");
    private static final Identifier SLOT_SEALED = Hammerspace.id("astral/slot_sealed");

    private static final int TITLE_COLOR = 0xFFD9CCFF;
    private static final int HEADER_COLOR = 0xFFA6FFF2;
    private static final int STATUS_COLOR = 0xFF9C8FCC;
    private static final int DIM_COLOR = 0xC0050310;
    private static final int MATCH_COLOR = 0xFF7DFFEE;

    private static final int SIDE_WIDTH = 78;
    private static final int SIDE_PANEL_HEIGHT = 150;

    private final Button[] tabs = new Button[9];
    private Button visitorsButton;
    private EditBox search;
    private String query = "";

    public HammerspaceScreen(HammerspaceMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 222);
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();

        for (int i = 0; i < tabs.length; i++) {
            final int page = i;
            AstralButton tab = new AstralButton(leftPos + 3 + i * 19, topPos - 20, 18, 18,
                    Component.literal(String.valueOf(i + 1)), b -> pressMenuButton(page), true);
            tab.setTooltip(Tooltip.create(Component.translatable("gui.hammerspace.tab", i + 1)));
            tabs[i] = addRenderableWidget(tab);
        }

        int x = leftPos - SIDE_WIDTH - 6;
        int y = topPos + 18;
        addSideButton(x, y, "sort_page", b -> pressMenuButton(HammerspaceMenu.BTN_SORT_PAGE));
        addSideButton(x, y + 20, "sort_all", b -> pressMenuButton(HammerspaceMenu.BTN_SORT_ALL));
        addSideButton(x, y + 40, "deposit", b -> pressMenuButton(HammerspaceMenu.BTN_DEPOSIT));
        addSideButton(x, y + 60, "quick_stack", b -> pressMenuButton(HammerspaceMenu.BTN_QUICK_STACK));
        addSideButton(x, y + 88, "upgrades", b -> openUpgrades());
        visitorsButton = AstralButton.create(x, y + 108, SIDE_WIDTH, 18, Component.translatable("gui.hammerspace.visitors"),
                b -> openVisitors(), Component.translatable("gui.hammerspace.visitors.tooltip"));
        addRenderableWidget(visitorsButton);

        search = new EditBox(font, leftPos + imageWidth + 10, topPos + 22, 88, 10,
                Component.translatable("gui.hammerspace.search"));
        search.setBordered(false);
        search.setTextColor(0xFFE8F6FF);
        search.setHint(Component.translatable("gui.hammerspace.search.hint"));
        search.setMaxLength(48);
        search.setValue(query);
        search.setResponder(value -> query = value.toLowerCase(Locale.ROOT).trim());
        addRenderableWidget(search);

        refreshWidgets();
    }

    private void addSideButton(int x, int y, String name, Button.OnPress onPress) {
        addRenderableWidget(AstralButton.create(x, y, SIDE_WIDTH, 18, Component.translatable("gui.hammerspace." + name),
                onPress, Component.translatable("gui.hammerspace." + name + ".tooltip")));
    }

    private void pressMenuButton(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private void openUpgrades() {
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        minecraft.player.closeContainer();
        minecraft.gui.setScreen(new UpgradeScreen());
    }

    private void openVisitors() {
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        minecraft.player.closeContainer();
        minecraft.gui.setScreen(new VisitorsScreen());
        ClientPlayNetworking.send(ModPayloads.RequestVisitors.INSTANCE);
    }

    /** Tab count and search unlock arrive from the server after the screen opens, so poll them. */
    private void refreshWidgets() {
        int pages = menu.pageCount();
        int page = menu.currentPage();
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].visible = pages > 1 && i < pages;
            tabs[i].active = i != page;
        }

        visitorsButton.visible = menu.path() == HammerspacePath.POCKET && menu.tier() > 0;

        boolean searchable = menu.searchUnlocked();
        search.visible = searchable;
        if (!searchable && !query.isEmpty()) {
            search.setValue("");
            query = "";
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshWidgets();
    }

    // ---------------------------------------------------------------------------------------------
    // Drawing
    // ---------------------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);

        // Side panel behind the management buttons.
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PANEL, leftPos - SIDE_WIDTH - 10, topPos,
                SIDE_WIDTH + 8, SIDE_PANEL_HEIGHT);

        // Search panel, when unlocked.
        if (search.visible) {
            int sx = leftPos + imageWidth + 2;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PANEL, sx, topPos, 104, 40);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SEARCH_FIELD, sx + 4, topPos + 18, 96, 16);
        }

        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0, 0,
                imageWidth, imageHeight, 256, 256, 0xFFFFFFFF);

        // Sealed slots: space the player has not folded open yet.
        for (Slot slot : menu.slots) {
            if (slot instanceof HammerSlot && !slot.isActive()) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_SEALED, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18);
            }
        }
    }

    @Override
    public void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, titleLabelX, titleLabelY, TITLE_COLOR, false);
        graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TITLE_COLOR, false);

        Component status = Component.translatable("gui.hammerspace.status",
                menu.currentPage() + 1, menu.pageCount(), menu.capacity());
        graphics.text(font, status, imageWidth - 8 - font.width(status), titleLabelY, STATUS_COLOR, false);

        // Panel headers, relative to leftPos/topPos.
        graphics.text(font, Component.translatable("gui.hammerspace.manage"), -SIDE_WIDTH - 4, 7, HEADER_COLOR, false);
        if (search.visible) {
            graphics.text(font, Component.translatable("gui.hammerspace.search"), imageWidth + 8, 7, HEADER_COLOR, false);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (query.isEmpty()) {
            return;
        }
        // Dim everything on this page that does not match the search; ring what does.
        for (Slot slot : menu.slots) {
            if (!(slot instanceof HammerSlot) || !slot.isActive()) {
                continue;
            }
            int x = leftPos + slot.x;
            int y = topPos + slot.y;
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty() && matches(stack)) {
                graphics.outline(x - 1, y - 1, 18, 18, MATCH_COLOR);
            } else {
                graphics.fill(x, y, x + 16, y + 16, DIM_COLOR);
            }
        }
    }

    private boolean matches(ItemStack stack) {
        if (stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().contains(query);
    }

    // ---------------------------------------------------------------------------------------------
    // Input
    // ---------------------------------------------------------------------------------------------

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (search.visible && search.isFocused()) {
            if (event.key() == InputConstants.KEY_ESCAPE) {
                search.setFocused(false);
                return true;
            }
            search.keyPressed(event);
            // Swallow everything else so typing "e" doesn't close the screen.
            return true;
        }
        if (HammerspaceClient.OPEN_KEY.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (search.visible && search.isFocused() && !search.isMouseOver(event.x(), event.y())) {
            search.setFocused(false);
        }
        return super.mouseClicked(event, doubleClick);
    }
}
