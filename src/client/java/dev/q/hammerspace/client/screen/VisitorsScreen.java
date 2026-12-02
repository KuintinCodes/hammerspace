package dev.q.hammerspace.client.screen;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.network.ModPayloads;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Who may walk into your pocket. Everyone online is listed (plus anyone you already let in who is offline),
 * each with a tick box. Nobody is ticked to begin with: visiting is opt-in. Ticking or unticking takes
 * effect at once; someone un-ticked while inside is sent back out.
 */
public class VisitorsScreen extends Screen {
    private static final Identifier PANEL = Hammerspace.id("astral/panel");
    private static final int WIDTH = 220;
    private static final int ROWS = 8;
    private static final int ROW_H = 18;
    private static final int TITLE = 0xFFA6FFF2;
    private static final int TEXT = 0xFFE8E0FF;
    private static final int MUTED = 0xFF9D93C8;

    private List<ModPayloads.VisitorEntry> entries = new ArrayList<>();
    private boolean loaded;
    private int page;
    private final List<AstralCheckbox> boxes = new ArrayList<>();
    private AstralButton prev;
    private AstralButton next;

    private static VisitorsScreen open;

    public VisitorsScreen() {
        super(Component.translatable("gui.hammerspace.visitors.title"));
        open = this;
    }

    /** The Visitors screen currently showing, if any, so the server's list can be delivered to it. */
    public static VisitorsScreen open() {
        return open;
    }

    @Override
    public void removed() {
        super.removed();
        if (open == this) {
            open = null;
        }
    }

    /** Called when the server sends (or re-sends) the list. */
    public void setEntries(List<ModPayloads.VisitorEntry> entries) {
        this.entries = new ArrayList<>(entries);
        this.loaded = true;
        int pages = pageCount();
        if (page >= pages) {
            page = pages - 1;
        }
        rebuildWidgets();
    }

    private int pageCount() {
        return Math.max(1, (entries.size() + ROWS - 1) / ROWS);
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - (ROWS * ROW_H + 74)) / 2;
    }

    @Override
    protected void init() {
        boxes.clear();
        int x = left();
        int y = top() + 34;
        int start = page * ROWS;
        for (int i = 0; i < ROWS && start + i < entries.size(); i++) {
            final int index = start + i;
            ModPayloads.VisitorEntry entry = entries.get(index);
            AstralCheckbox box = new AstralCheckbox(x + 12, y + i * ROW_H + 2, entry.allowed(),
                    Component.literal(entry.name()), (b, checked) -> toggle(index, checked));
            boxes.add(addRenderableWidget(box));
        }

        int bottom = top() + 34 + ROWS * ROW_H + 8;
        prev = addRenderableWidget(new AstralButton(x + 10, bottom, 20, 18, Component.literal("<"), b -> turn(-1), false));
        next = addRenderableWidget(new AstralButton(x + WIDTH - 30, bottom, 20, 18, Component.literal(">"), b -> turn(1), false));
        prev.visible = pageCount() > 1;
        next.visible = pageCount() > 1;
        prev.active = page > 0;
        next.active = page < pageCount() - 1;
        addRenderableWidget(new AstralButton(x + WIDTH / 2 - 40, bottom, 80, 18, Component.translatable("gui.hammerspace.back"),
                b -> ClientPlayNetworking.send(ModPayloads.ReopenStorage.INSTANCE), false));
    }

    private void turn(int delta) {
        page = Math.max(0, Math.min(pageCount() - 1, page + delta));
        rebuildWidgets();
    }

    private void toggle(int index, boolean allowed) {
        ModPayloads.VisitorEntry entry = entries.get(index);
        // Show the change straight away; the server's reply confirms it.
        entries.set(index, new ModPayloads.VisitorEntry(entry.player(), entry.name(), allowed, entry.online()));
        ClientPlayNetworking.send(new ModPayloads.SetVisitor(entry.player(), allowed));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = left();
        int y = top();
        int h = ROWS * ROW_H + 74;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PANEL, x, y, WIDTH, h);
        graphics.centeredText(font, title, x + WIDTH / 2, y + 9, TITLE);
        graphics.centeredText(font, Component.translatable("gui.hammerspace.visitors.hint"), x + WIDTH / 2, y + 21, MUTED);

        if (!loaded) {
            graphics.centeredText(font, Component.translatable("gui.hammerspace.visitors.loading"), x + WIDTH / 2, y + 60, MUTED);
        } else if (entries.isEmpty()) {
            graphics.centeredText(font, Component.translatable("gui.hammerspace.visitors.empty"), x + WIDTH / 2, y + 60, MUTED);
        }

        int start = page * ROWS;
        for (int i = 0; i < ROWS && start + i < entries.size(); i++) {
            ModPayloads.VisitorEntry entry = entries.get(start + i);
            int rowY = y + 34 + i * ROW_H;
            graphics.text(font, Component.literal(entry.name()), x + 32, rowY + 5, entry.online() ? TEXT : MUTED, false);
            Component state = Component.translatable(entry.allowed() ? "gui.hammerspace.visitors.allowed" : "gui.hammerspace.visitors.denied");
            if (!entry.online()) {
                state = Component.translatable("gui.hammerspace.visitors.offline", state);
            }
            graphics.text(font, state, x + WIDTH - 12 - font.width(state), rowY + 5, entry.allowed() ? 0xFF7DFFD8 : MUTED, false);
        }
        if (pageCount() > 1) {
            Component pageText = Component.literal((page + 1) + " / " + pageCount());
            graphics.centeredText(font, pageText, x + 50, y + 34 + ROWS * ROW_H + 13, MUTED);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && pageCount() > 1) {
            turn(scrollY > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
