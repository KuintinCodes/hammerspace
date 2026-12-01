package dev.q.hammerspace.init;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.item.RiftCrystalItem;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Hammerspace.MODID);

    /** Consumed on use. Attunes the player to their hammerspace, unlocking the crack. */
    public static final DeferredItem<RiftCrystalItem> RIFT_CRYSTAL = ITEMS.register("rift_crystal", id ->
            new RiftCrystalItem(props(id)
                    .stacksTo(16)
                    .rarity(Rarity.UNCOMMON)
                    .component(DataComponents.LORE, lore("item.hammerspace.rift_crystal.lore"))));

    /** The universal upgrade material for both hammerspace paths. */
    public static final DeferredItem<Item> SPATIAL_FOLD = ITEMS.register("spatial_fold", id ->
            new Item(props(id)
                    .component(DataComponents.LORE, lore("item.hammerspace.spatial_fold.lore"))));

    public static final DeferredItem<BlockItem> VOID_TILE = ITEMS.register("void_tile", id ->
            new BlockItem(ModBlocks.VOID_TILE.get(), props(id).useBlockDescriptionPrefix()));

    private static Item.Properties props(Identifier id) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id));
    }

    private static ItemLore lore(String key) {
        return new ItemLore(List.of(Component.translatable(key).withColor(0x9C7BD6)));
    }

    private ModItems() {
    }
}
