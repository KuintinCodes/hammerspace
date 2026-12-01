package dev.q.hammerspace.client.screen;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.data.HammerspacePath;
import dev.q.hammerspace.data.HammerspaceStatus;
import dev.q.hammerspace.data.HammerspaceTiers;
import dev.q.hammerspace.init.ModAttachments;
import dev.q.hammerspace.network.ModPayloads;
import dev.q.hammerspace.server.HammerspaceActions;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * The fork in the road. At tier 0 it offers both paths side by side; afterwards it shows the next fold
 * of the chosen path and what it costs. Reads the synced {@link HammerspaceStatus} every frame, so it
 * updates the moment the server accepts an upgrade.
 */
public class UpgradeScreen extends Screen {
    private static final Identifier CARD_EXPANSE = Hammerspace.id("astral/card_expanse");
    private static final Identifier CARD_POCKET = Hammerspace.id("astral/card_pocket");
    private static final int EXPANSE_EDGE = 0xFF9CC4FF;
    private static final int POCKET_EDGE = 0xFFD0A6FF;
    private static final int TITLE = 0xFFA6FFF2;
    private static final int TEXT = 0xFFE8E0FF;
    private static final int MUTED = 0xFF9D93C8;
    private static final int GOOD = 0xFF7DFFD8;
    private static final int BAD = 0xFFFF8FA8;

    private static final int CARD_W = 150;
    private static final int CARD_H = 170;

    private HammerspaceStatus shownStatus;
    private Button upgradeButton;
    private Button chooseExpanse;
    private Button choosePocket;

    public UpgradeScreen() {
        super(Component.translatable("gui.hammerspace.upgrades.title"));
    }

    private HammerspaceStatus status() {
        LocalPlayer player = minecraft == null ? null : minecraft.player;
        return player == null ? HammerspaceStatus.DEFAULT : player.getAttachedOrElse(ModAttachments.STATUS, HammerspaceStatus.DEFAULT);
    }

    @Override
    protected void init() {
        shownStatus = status();
        upgradeButton = null;
        chooseExpanse = null;
        choosePocket = null;

        int cx = width / 2;
        int top = height / 2 - CARD_H / 2;

        if (shownStatus.path() == HammerspacePath.NONE) {
            chooseExpanse = addRenderableWidget(AstralButton.create(cx - CARD_W - 4 + 10, top + CARD_H - 28, CARD_W - 20, 20,
                    Component.translatable("gui.hammerspace.choose_expanse"), b -> send(HammerspaceActions.ACTION_CHOOSE_EXPANSE), null));
            choosePocket = addRenderableWidget(AstralButton.create(cx + 4 + 10, top + CARD_H - 28, CARD_W - 20, 20,
                    Component.translatable("gui.hammerspace.choose_pocket"), b -> send(HammerspaceActions.ACTION_CHOOSE_POCKET), null));
        } else {
            upgradeButton = addRenderableWidget(AstralButton.create(cx - 70, top + CARD_H - 28, 140, 20,
                    Component.translatable("gui.hammerspace.fold"), b -> send(HammerspaceActions.ACTION_UPGRADE), null));
        }

        addRenderableWidget(AstralButton.create(cx - 50, top + CARD_H + 8, 100, 20,
                Component.translatable("gui.hammerspace.back"), b -> ClientPlayNetworking.send(ModPayloads.ReopenStorage.INSTANCE), null));

        updateButtons();
    }

    private void send(int action) {
        ClientPlayNetworking.send(new ModPayloads.Upgrade(action));
    }

    private void updateButtons() {
        LocalPlayer player = minecraft == null ? null : minecraft.player;
        if (player == null) {
            return;
        }
        boolean creative = player.isCreative();
        if (chooseExpanse != null) {
            chooseExpanse.active = creative || HammerspaceTiers.canAfford(player, HammerspaceTiers.costFor(HammerspacePath.EXPANSE, 1));
        }
        if (choosePocket != null) {
            choosePocket.active = creative || HammerspaceTiers.canAfford(player, HammerspaceTiers.costFor(HammerspacePath.POCKET, 1));
        }
        if (upgradeButton != null) {
            HammerspaceStatus status = status();
            upgradeButton.active = !status.isMaxTier()
                    && (creative || HammerspaceTiers.canAfford(player, HammerspaceTiers.costFor(status.path(), status.tier() + 1)));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!status().equals(shownStatus)) {
            rebuildWidgets();
        }
        updateButtons();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------------------------------------
    // Drawing
    // ---------------------------------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int cx = width / 2;
        int top = height / 2 - CARD_H / 2;
        HammerspaceStatus status = status();

        graphics.centeredText(font, title, cx, top - 18, TITLE);

        if (status.path() == HammerspacePath.NONE) {
            drawChoiceCard(graphics, cx - CARD_W - 4, top, HammerspacePath.EXPANSE, EXPANSE_EDGE);
            drawChoiceCard(graphics, cx + 4, top, HammerspacePath.POCKET, POCKET_EDGE);
        } else {
            drawProgressCard(graphics, cx - CARD_W, top, status);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void drawPanel(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int edge) {
        Identifier card = edge == EXPANSE_EDGE ? CARD_EXPANSE : CARD_POCKET;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, card, x, y, w, h);
    }

    private void drawChoiceCard(GuiGraphicsExtractor graphics, int x, int y, HammerspacePath path, int edge) {
        drawPanel(graphics, x, y, CARD_W, CARD_H, edge);
        String key = "gui.hammerspace.card." + path.serializedName();
        graphics.centeredText(font, Component.translatable(path.translationKey()), x + CARD_W / 2, y + 8, edge);
        int next = graphics.textWithWordWrap(font, Component.translatable(key + ".desc"), x + 8, y + 24, CARD_W - 16, TEXT);
        next = graphics.textWithWordWrap(font, Component.translatable(key + ".perks"), x + 8, next + 4, CARD_W - 16, MUTED);
        drawCosts(graphics, x + 8, Math.max(next + 6, y + CARD_H - 76), HammerspaceTiers.costFor(path, 1));
    }

    private void drawProgressCard(GuiGraphicsExtractor graphics, int x, int y, HammerspaceStatus status) {
        int w = CARD_W * 2;
        int edge = status.path() == HammerspacePath.EXPANSE ? EXPANSE_EDGE : POCKET_EDGE;
        drawPanel(graphics, x, y, w, CARD_H, edge);

        graphics.centeredText(font, Component.translatable("gui.hammerspace.path_tier",
                Component.translatable(status.path().translationKey()), status.tier(), HammerspaceTiers.MAX_TIER),
                x + w / 2, y + 8, edge);

        graphics.text(font, Component.translatable("gui.hammerspace.now"), x + 10, y + 26, MUTED, false);
        graphics.text(font, describe(status.path(), status.tier()), x + 10, y + 38, TEXT, false);

        if (status.isMaxTier()) {
            graphics.textWithWordWrap(font, Component.translatable("gui.hammerspace.maxed"), x + 10, y + 62, w - 20, GOOD);
            return;
        }
        int nextTier = status.tier() + 1;
        graphics.text(font, Component.translatable("gui.hammerspace.next"), x + 10, y + 58, MUTED, false);
        graphics.text(font, describe(status.path(), nextTier), x + 10, y + 70, TEXT, false);
        drawCosts(graphics, x + 10, y + 90, HammerspaceTiers.costFor(status.path(), nextTier));
    }

    private Component describe(HammerspacePath path, int tier) {
        if (path == HammerspacePath.POCKET) {
            int size = HammerspaceTiers.pocketRadius(tier) * 2 + 1;
            return Component.translatable("gui.hammerspace.describe.pocket", size, size,
                    HammerspaceTiers.pocketHeight(tier), HammerspaceTiers.capacity(path, tier));
        }
        Component base = Component.translatable("gui.hammerspace.describe.expanse",
                HammerspaceTiers.pages(path, tier), HammerspaceTiers.capacity(path, tier));
        if (HammerspaceTiers.searchUnlocked(path, tier)) {
            return Component.translatable("gui.hammerspace.describe.with_search", base);
        }
        return base;
    }

    private void drawCosts(GuiGraphicsExtractor graphics, int x, int y, List<HammerspaceTiers.Cost> costs) {
        LocalPlayer player = minecraft == null ? null : minecraft.player;
        graphics.text(font, Component.translatable("gui.hammerspace.cost"), x, y, MUTED, false);
        int row = y + 11;
        for (HammerspaceTiers.Cost cost : costs) {
            ItemStack stack = cost.display();
            int have = player == null ? 0 : HammerspaceTiers.count(player, cost.item().get());
            boolean enough = have >= cost.count() || (player != null && player.isCreative());
            graphics.item(stack, x, row - 4);
            graphics.text(font, Component.translatable("gui.hammerspace.cost_line",
                    Math.min(have, cost.count()), cost.count(), stack.getHoverName()), x + 20, row, enough ? GOOD : BAD, false);
            row += 18;
        }
    }
}
