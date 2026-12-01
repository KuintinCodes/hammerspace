package dev.q.hammerspace;

import com.mojang.logging.LogUtils;
import dev.q.hammerspace.event.CommonEvents;
import dev.q.hammerspace.init.ModAttachments;
import dev.q.hammerspace.init.ModBlocks;
import dev.q.hammerspace.init.ModCreativeTabs;
import dev.q.hammerspace.init.ModEntities;
import dev.q.hammerspace.init.ModItems;
import dev.q.hammerspace.init.ModMenus;
import dev.q.hammerspace.network.ModPayloads;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

/**
 * Hammerspace: a crack in reality that tears open right beside the player.
 *
 * <p>Press the Hammerspace key and a jagged black tear splits the air next to you. Click it to reach in
 * and it works like a chest. Once attuned, progression has two branches:
 * <ul>
 *     <li><b>Expanse</b> keeps everything in a single GUI and folds more space into it:
 *     more tabs, more slots, search, sorting and depositing.</li>
 *     <li><b>Pocket</b> tears the crack wide enough to walk through, straight into a private void
 *     dimension, with no loading screen. It grows with each upgrade.</li>
 * </ul>
 */
public final class Hammerspace implements ModInitializer {
    public static final String MODID = "hammerspace";
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        HammerspaceConfig.load();

        ModBlocks.init();
        ModItems.init();
        ModEntities.init();
        ModMenus.init();
        ModAttachments.init();
        ModCreativeTabs.init();

        ModPayloads.register();
        CommonEvents.register();
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
