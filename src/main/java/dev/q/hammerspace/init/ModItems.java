package dev.q.hammerspace.init;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.item.RiftCrystalItem;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;

public final class ModItems {
    /** Consumed on use. Attunes the player to their hammerspace, unlocking the crack. */
    public static final RiftCrystalItem RIFT_CRYSTAL = register("rift_crystal", props -> new RiftCrystalItem(props
            .stacksTo(16)
            .rarity(Rarity.UNCOMMON)
            .component(DataComponents.LORE, lore("item.hammerspace.rift_crystal.lore"))));

    /** The universal upgrade material for both hammerspace paths. */
    public static final Item SPATIAL_FOLD = register("spatial_fold", props -> new Item(props
            .component(DataComponents.LORE, lore("item.hammerspace.spatial_fold.lore"))));

    public static final BlockItem VOID_TILE = register("void_tile",
            props -> new BlockItem(ModBlocks.VOID_TILE, props.useBlockDescriptionPrefix()));

    private static <T extends Item> T register(String name, Function<Item.Properties, T> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Hammerspace.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
    }

    private static ItemLore lore(String key) {
        return new ItemLore(List.of(Component.translatable(key).withColor(0x9C7BD6)));
    }

    public static void init() {
    }

    private ModItems() {
    }
}
