package dev.q.hammerspace.init;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.block.VoidTileBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class ModBlocks {
    private static final ResourceKey<Block> VOID_TILE_KEY = ResourceKey.create(Registries.BLOCK, Hammerspace.id("void_tile"));

    /**
     * The floor of every pocket dimension plot. Unbreakable so a player can never fall out of their pocket.
     * Softly glowing so the void never feels pitch black. Connected textures: see {@link VoidTileBlock}.
     */
    public static final VoidTileBlock VOID_TILE = Registry.register(BuiltInRegistries.BLOCK, VOID_TILE_KEY, new VoidTileBlock(
            BlockBehaviour.Properties.of()
                    .setId(VOID_TILE_KEY)
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .sound(SoundType.AMETHYST)
                    .lightLevel(state -> 4)));

    /** Forces class loading, which registers everything above. */
    public static void init() {
    }

    private ModBlocks() {
    }
}
