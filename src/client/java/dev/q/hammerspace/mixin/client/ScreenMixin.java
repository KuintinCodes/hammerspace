package dev.q.hammerspace.mixin.client;

import dev.q.hammerspace.client.RiftTransit;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Walking through a crack changes dimension, which normally flashes up the "loading terrain" screen.
 * While a hop through a crack is under way, that screen draws nothing at all, so the hop looks like
 * stepping through a doorway rather than a load.
 */
@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("HEAD"), cancellable = true, require = 0)
    private void hammerspace$hideLoadingDuringRiftHop(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a,
                                                      CallbackInfo ci) {
        if ((Object) this instanceof LevelLoadingScreen && RiftTransit.active()) {
            ci.cancel();
        }
    }
}
