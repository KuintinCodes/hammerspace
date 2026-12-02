package dev.q.hammerspace.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.client.render.AstralSky;
import dev.q.hammerspace.client.render.RiftRenderer;
import dev.q.hammerspace.client.screen.HammerspaceScreen;
import dev.q.hammerspace.client.screen.VisitorsScreen;
import dev.q.hammerspace.network.ModPayloads;
import dev.q.hammerspace.init.ModEntities;
import dev.q.hammerspace.init.ModMenus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;

/** Client entry point: the key, the crack's renderer, the astral sky, the hammerspace screen and per-tick client logic. */
public final class HammerspaceClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Hammerspace.id("hammerspace"));

    /** Tear a crack open beside you, or seal it. Default H. */
    public static final KeyMapping OPEN_KEY = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.hammerspace.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_H, CATEGORY));

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.RIFT, RiftRenderer::new);
        MenuScreens.register(ModMenus.HAMMERSPACE, HammerspaceScreen::new);
        ClientTickEvents.END_CLIENT_TICK.register(ClientEvents::onClientTick);
        LevelRenderEvents.COLLECT_SUBMITS.register(AstralSky::render);
        HudElementRegistry.addFirst(Hammerspace.id("rift_veil"), RiftTransit::extractVeil);

        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.AccessList.TYPE, (payload, context) -> ClientAccess.update(payload));
        ClientPlayNetworking.registerGlobalReceiver(ModPayloads.VisitorList.TYPE, (payload, context) -> {
            VisitorsScreen screen = VisitorsScreen.open();
            if (screen != null) {
                screen.setEntries(payload.entries());
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientAccess.reset());
    }
}
