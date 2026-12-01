package dev.q.hammerspace.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.q.hammerspace.client.HammerspaceClient;
import dev.q.hammerspace.data.HammerspacePath;
import dev.q.hammerspace.menu.HammerSlot;
import dev.q.hammerspace.menu.HammerspaceMenu;
import dev.q.hammerspace.network.ModPayloads;
import java.util.Locale;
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
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * The crack, seen from the inside: a violet-tinted 6-row chest view with tabs along the top,
 * an inventory-management column on the left and a search field on the right.
 */
public class HammerspaceScreen extends AbstractContainerScreen<HammerspaceMenu> {
    /** Vanilla's double-chest background, drawn with a violet tint. */
    private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int TINT = 0xFFD2C0FF;

    private static final int PANEL_COLOR = 0xE0170E28;
    private static final int PANEL_EDGE = 0xFF6B4FA8;
    private static final int SEALED_FILL = 0xFF1C1230;
    private static final int SEALED_EDGE = 0xFF3B2A5C;
    private static final int TITLE_COLOR = 0xFF3A2466;
    private static final int DIM_COLOR = 0xB0120A1E;
    private static final int MATCH_COLOR = 0xFFE8C547;

    private static final int SIDE_WIDTH = 78;

    private final Button[] tabs = new Button[9];
    private Button traverseButton;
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
            tabs[i] = addRenderableWidget(Button.builder(Component.literal(String.valueOf(i + 1)), b -> pressMenuButton(page))
                    .bounds(leftPos + 3 + i * 19, topPos - 20, 18, 18)
                    .tooltip(Tooltip.create(Component.translatable("gui.hammerspace.tab", i + 1)))
                    .build());
        }

        int x = leftPos - SIDE_WIDTH - 6;
        int y = topPos + 18;
        addSideButton(x, y, "sort_page", b -> pressMenuButton(HammerspaceMenu.BTN_SORT_PAGE));
        addSideButton(x, y + 20, "sort_all", b -> pressMenuButton(HammerspaceMenu.BTN_SORT_ALL));
        addSideButton(x, y + 40, "deposit", b -> pressMenuButton(HammerspaceMenu.BTN_DEPOSIT));
        addSideButton(x, y + 60, "quick_stack", b -> pressMenuButton(HammerspaceMenu.BTN_QUICK_STACK));
        addSideButton(x, y + 88, "upgrades", b -> openUpgrades());
        traverseButton = addSideButton(x, y + 108, "traverse",
                b -> ClientPacketDistributor.sendToServer(ModPayloads.TraversePocket.INSTANCE));

        search = new EditBox(font, leftPos + imageWidth + 6, topPos + 18, 96, 16,
                Component.translatable("gui.hammerspace.search"));
        search.setHint(Component.translatable("gui.hammerspace.search.hint"));
        search.setMaxLength(48);
        search.setValue(query);
        search.setResponder(value -> query = value.toLowerCase(Locale.ROOT).trim());
        addRenderableWidget(search);

        refreshWidgets();
    }

    private Button addSideButton(int x, int y, String name, Button.OnPress onPress) {
        return addRenderableWidget(Button.builder(Component.translatable("gui.hammerspace." + name), onPress)
                .bounds(x, y, SIDE_WIDTH, 18)
                .tooltip(Tooltip.create(Component.translatable("gui.hammerspace." + name + ".tooltip")))
                .build());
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

    /** Tab count, path and search unlock all arrive from the server after the screen opens, so poll them. */
    private void refreshWidgets() {
        int pages = menu.pageCount();
        int page = menu.currentPage();
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].visible = pages > 1 && i < pages;
            tabs[i].active = i != page;
        }
        traverseButton.visible = menu.path() == HammerspacePath.POCKET && menu.tier() > 0;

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
        int px0 = leftPos - SIDE_WIDTH - 10;
        int px1 = leftPos - 2;
        graphics.fill(px0, topPos, px1, topPos + 150, PANEL_COLOR);
        graphics.outline(px0, topPos, px1 - px0, 150, PANEL_EDGE);

        // Search panel, when unlocked.
        if (search.visible) {
            int sx0 = leftPos + imageWidth + 2;
            graphics.fill(sx0, topPos, sx0 + 104, topPos + 40, PANEL_COLOR);
            graphics.outline(sx0, topPos, 104, 40, PANEL_EDGE);
        }

        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0, 0,
                imageWidth, imageHeight, 256, 256, TINT);

        // Sealed slots: space the player has not folded open yet.
        for (Slot slot : menu.slots) {
            if (slot instanceof HammerSlot && !slot.isActive()) {
                int x = leftPos + slot.x;
                int y = topPos + slot.y;
                graphics.fill(x - 1, y - 1, x + 17, y + 17, SEALED_EDGE);
                graphics.fill(x, y, x + 16, y + 16, SEALED_FILL);
            }
        }
    }

    @Override
    public void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, titleLabelX, titleLabelY, TITLE_COLOR, false);
        graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TITLE_COLOR, false);

        Component status = Component.translatable("gui.hammerspace.status",
                menu.currentPage() + 1, menu.pageCount(), menu.capacity());
        graphics.text(font, status, imageWidth - 8 - font.width(status), titleLabelY, TITLE_COLOR, false);

        // Panel headers, relative to leftPos/topPos.
        graphics.text(font, Component.translatable("gui.hammerspace.manage"), -SIDE_WIDTH - 6, 6, 0xFFCDB8FF, false);
        if (search.visible) {
            graphics.text(font, Component.translatable("gui.hammerspace.search"), imageWidth + 6, 6, 0xFFCDB8FF, false);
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
        if (HammerspaceClient.OPEN_KEY.get().isActiveAndMatches(InputConstants.getKey(event))) {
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
