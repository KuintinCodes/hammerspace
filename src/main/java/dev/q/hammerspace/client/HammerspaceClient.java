package dev.q.hammerspace.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.client.screen.HammerspaceScreen;
import dev.q.hammerspace.init.ModMenus;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.Lazy;

/** Client-only entry point: keybinds, the screen registration and client tick handling. */
@Mod(value = Hammerspace.MODID, dist = Dist.CLIENT)
public final class HammerspaceClient {
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(Hammerspace.id("hammerspace"));

    /** Open or close the crack. Default H. */
    public static final Lazy<KeyMapping> OPEN_KEY = Lazy.of(() -> {
        KeyMapping key = new KeyMapping("key.hammerspace.open", InputConstants.KEY_H, CATEGORY);
        key.setKeyConflictContext(KeyConflictContext.UNIVERSAL);
        return key;
    });

    /** Step into or out of the pocket dimension. Default J. */
    public static final Lazy<KeyMapping> TRAVERSE_KEY = Lazy.of(() -> {
        KeyMapping key = new KeyMapping("key.hammerspace.traverse", InputConstants.KEY_J, CATEGORY);
        key.setKeyConflictContext(KeyConflictContext.IN_GAME);
        return key;
    });

    public HammerspaceClient(IEventBus modBus, ModContainer container) {
        modBus.addListener(HammerspaceClient::registerKeys);
        modBus.addListener(HammerspaceClient::registerScreens);
        NeoForge.EVENT_BUS.addListener(ClientEvents::onClientTick);
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(OPEN_KEY.get());
        event.register(TRAVERSE_KEY.get());
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.HAMMERSPACE.get(), HammerspaceScreen::new);
    }
}
