package dev.q.hammerspace.client.screen;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import dev.q.hammerspace.Hammerspace;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;

/** A button in the Astral-Void style: a dark void bed with a lavender lip that lights up teal on hover. */
public class AstralButton extends Button {
    public static final Identifier BUTTON = Hammerspace.id("astral/button");
    public static final Identifier BUTTON_HIGHLIGHTED = Hammerspace.id("astral/button_highlighted");
    public static final Identifier BUTTON_DISABLED = Hammerspace.id("astral/button_disabled");
    public static final Identifier TAB = Hammerspace.id("astral/tab");
    public static final Identifier TAB_SELECTED = Hammerspace.id("astral/tab_selected");

    public static final int TEXT = 0xFFE4DAFF;
    public static final int TEXT_HOVER = 0xFFFFFFFF;
    public static final int TEXT_DISABLED = 0xFF6F6795;
    public static final int TEXT_SELECTED = 0xFFB4FFF5;

    /** A tab shows its inactive state as "selected" (it is the tab you are on) instead of greyed out. */
    private final boolean tab;

    public AstralButton(int x, int y, int width, int height, Component message, OnPress onPress, boolean tab) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        this.tab = tab;
    }

    public static AstralButton create(int x, int y, int width, int height, Component message, OnPress onPress,
                                      Component tooltip) {
        AstralButton button = new AstralButton(x, y, width, height, message, onPress, false);
        if (tooltip != null) {
            button.setTooltip(Tooltip.create(tooltip));
        }
        return button;
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Identifier sprite;
        int color;
        if (!this.active) {
            sprite = tab ? TAB_SELECTED : BUTTON_DISABLED;
            color = tab ? TEXT_SELECTED : TEXT_DISABLED;
        } else if (this.isHoveredOrFocused()) {
            sprite = BUTTON_HIGHLIGHTED;
            color = TEXT_HOVER;
        } else {
            sprite = tab ? TAB : BUTTON;
            color = TEXT;
        }
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, this.getX(), this.getY(), this.getWidth(), this.getHeight());

        Font font = Minecraft.getInstance().font;
        FormattedText text = font.substrByWidth(this.getMessage(), this.width - 6);
        graphics.centeredText(font, Language.getInstance().getVisualOrder(text),
                this.getX() + this.width / 2, this.getY() + (this.height - 8) / 2, color);

        if (this.isHovered()) {
            graphics.requestCursor(this.isActive() ? CursorTypes.POINTING_HAND : CursorTypes.NOT_ALLOWED);
        }
    }
}
