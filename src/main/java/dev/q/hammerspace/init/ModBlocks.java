package dev.q.hammerspace.init;

import dev.q.hammerspace.Hammerspace;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Hammerspace.MODID);

    /**
     * The floor of every pocket dimension plot. Unbreakable so a player can never fall out of their pocket.
     * Softly glowing so the void never feels pitch black.
     */
    public static final DeferredBlock<Block> VOID_TILE = BLOCKS.register("void_tile", id -> new Block(
            BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .sound(SoundType.AMETHYST)
                    .lightLevel(state -> 4)));

    private ModBlocks() {
    }
}
