package dev.q.hammerspace.init;

import dev.q.hammerspace.Hammerspace;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class ModCreativeTabs {
    public static final CreativeModeTab MAIN = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Hammerspace.id("main"),
            FabricCreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hammerspace"))
                    .icon(() -> new ItemStack(ModItems.RIFT_CRYSTAL))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.RIFT_CRYSTAL);
                        output.accept(ModItems.SPATIAL_FOLD);
                        output.accept(ModItems.VOID_TILE);
                    })
                    .build());

    public static void init() {
    }

    private ModCreativeTabs() {
    }
}
