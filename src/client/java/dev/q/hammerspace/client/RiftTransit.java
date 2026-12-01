package dev.q.hammerspace.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jspecify.annotations.Nullable;

/**
 * Client side of stepping through a crack.
 *
 * <p>Between the moment the player's eyes pass into the black of the crack and the moment the server has put
 * them on the far side, the view stays the same black the crack is made of. Then it opens straight onto the
 * other side. The vanilla "loading terrain" screen that a dimension change would normally show is hidden for
 * the whole hop (see {@code ScreenMixin}).
 */
public final class RiftTransit {
    /** Give up waiting for the server after this long. */
    private static final long TIMEOUT_NANOS = 3_000_000_000L;
    /** How long the black takes to clear once the player is through. */
    private static final long FADE_NANOS = 220_000_000L;

    private static boolean pending;
    private static long startedAt;
    private static long arrivedAt = -1;
    private static @Nullable ClientLevel departedFrom;

    /** The player just walked through the back of one of their doorway cracks. */
    public static void begin(ClientLevel from) {
        pending = true;
        startedAt = System.nanoTime();
        arrivedAt = -1;
        departedFrom = from;
    }

    /** Called every client tick. Notices the arrival (a new level) and times out a hop that never happened. */
    public static void tick(Minecraft minecraft) {
        if (!pending) {
            return;
        }
        long now = System.nanoTime();
        if (minecraft.level != null && minecraft.level != departedFrom && minecraft.player != null) {
            pending = false;
            arrivedAt = now;
            departedFrom = null;
        } else if (now - startedAt > TIMEOUT_NANOS) {
            pending = false;
            arrivedAt = now;
            departedFrom = null;
        }
    }

    /** True while a hop is under way, including the brief fade on arrival. */
    public static boolean active() {
        return pending || (arrivedAt >= 0 && System.nanoTime() - arrivedAt < FADE_NANOS);
    }

    private static float veilAlpha() {
        if (pending) {
            return 1.0F;
        }
        if (arrivedAt < 0) {
            return 0.0F;
        }
        float t = (System.nanoTime() - arrivedAt) / (float) FADE_NANOS;
        return t >= 1.0F ? 0.0F : 1.0F - t;
    }

    /** HUD layer, drawn under everything else on the HUD. */
    public static void extractVeil(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        float alpha = veilAlpha();
        if (alpha <= 0.0F) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        int width = minecraft.getWindow().getGuiScaledWidth();
        int height = minecraft.getWindow().getGuiScaledHeight();
        graphics.fill(0, 0, width, height, (Math.round(alpha * 255.0F) << 24));
    }

    private RiftTransit() {
    }
}
