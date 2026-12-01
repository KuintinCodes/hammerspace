package dev.q.hammerspace.init;

import dev.q.hammerspace.Hammerspace;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Hammerspace.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hammerspace"))
                    .icon(() -> new ItemStack(ModItems.RIFT_CRYSTAL.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.RIFT_CRYSTAL.get());
                        output.accept(ModItems.SPATIAL_FOLD.get());
                        output.accept(ModItems.VOID_TILE.get());
                    })
                    .build());

    private ModCreativeTabs() {
    }
}
