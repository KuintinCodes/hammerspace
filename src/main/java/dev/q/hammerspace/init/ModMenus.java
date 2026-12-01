package dev.q.hammerspace.init;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.menu.HammerspaceMenu;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

public final class ModMenus {
    public static final MenuType<HammerspaceMenu> HAMMERSPACE = Registry.register(BuiltInRegistries.MENU,
            Hammerspace.id("hammerspace"), new MenuType<>(HammerspaceMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static void init() {
    }

    private ModMenus() {
    }
}
