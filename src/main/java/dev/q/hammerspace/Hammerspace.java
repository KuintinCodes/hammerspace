package dev.q.hammerspace;

import com.mojang.logging.LogUtils;
import dev.q.hammerspace.event.CommonEvents;
import dev.q.hammerspace.init.ModAttachments;
import dev.q.hammerspace.init.ModBlocks;
import dev.q.hammerspace.init.ModCreativeTabs;
import dev.q.hammerspace.init.ModItems;
import dev.q.hammerspace.init.ModMenus;
import dev.q.hammerspace.network.ModPayloads;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Hammerspace: a crack in space that opens right beside the player and works like a chest.
 *
 * <p>Progression has two branches once the crack is attuned:
 * <ul>
 *     <li><b>Expanse</b> keeps everything in a single GUI and folds more space into it:
 *     more tabs, more slots, search, sorting and depositing.</li>
 *     <li><b>Pocket</b> tears the crack open into a private void dimension attached to the player,
 *     where they can place chests and build. It grows with each upgrade.</li>
 * </ul>
 */
@Mod(Hammerspace.MODID)
public final class Hammerspace {
    public static final String MODID = "hammerspace";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Hammerspace(IEventBus modBus, ModContainer container) {
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModAttachments.ATTACHMENT_TYPES.register(modBus);
        ModCreativeTabs.TABS.register(modBus);

        modBus.addListener(ModPayloads::register);

        NeoForge.EVENT_BUS.addListener(CommonEvents::onPlayerTick);

        container.registerConfig(ModConfig.Type.SERVER, HammerspaceConfig.SERVER_SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, HammerspaceConfig.CLIENT_SPEC);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
