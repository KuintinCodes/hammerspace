package dev.q.hammerspace.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * An astral-styled tick box: a dark well with a silver edge that fills with teal and a check mark when
 * ticked. Clicking flips it immediately and reports the new value.
 */
public class AstralCheckbox extends AstralButton {
    public interface OnToggle {
        void toggled(AstralCheckbox box, boolean checked);
    }

    private boolean checked;

    public AstralCheckbox(int x, int y, boolean checked, Component narration, OnToggle onToggle) {
        super(x, y, 14, 14, narration, button -> {
            AstralCheckbox box = (AstralCheckbox) button;
            box.checked = !box.checked;
            onToggle.toggled(box, box.checked);
        }, false);
        this.checked = checked;
    }

    public boolean checked() {
        return checked;
    }

    public void setChecked(boolean checked) {
        this.checked = checked;
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        boolean hover = isHoveredOrFocused();
        graphics.fill(x, y, x + w, y + h, 0xFF0A0618);
        graphics.outline(x, y, w, h, hover ? 0xFFA6FFF2 : 0xFFB8B2D8);
        if (checked) {
            graphics.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF2FA89E);
            // A check mark, drawn in pixels.
            int[][] tick = {{3, 7}, {4, 8}, {5, 9}, {6, 8}, {7, 7}, {8, 6}, {9, 5}, {10, 4}};
            for (int[] p : tick) {
                graphics.fill(x + p[0], y + p[1], x + p[0] + 2, y + p[1] + 1, 0xFFF2FFFD);
            }
        }
    }
}
