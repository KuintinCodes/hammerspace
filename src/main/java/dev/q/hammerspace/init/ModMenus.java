package dev.q.hammerspace.init;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.menu.HammerspaceMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Hammerspace.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<HammerspaceMenu>> HAMMERSPACE =
            MENUS.register("hammerspace", () -> new MenuType<>(HammerspaceMenu::new, FeatureFlags.DEFAULT_FLAGS));

    private ModMenus() {
    }
}
