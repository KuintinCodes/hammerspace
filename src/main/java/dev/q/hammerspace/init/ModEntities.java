package dev.q.hammerspace.init;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.entity.RiftEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    private static final ResourceKey<EntityType<?>> RIFT_KEY = ResourceKey.create(Registries.ENTITY_TYPE, Hammerspace.id("rift"));

    /** The crack in reality. Sized per kind at runtime (see {@link RiftEntity#getDimensions}). */
    public static final EntityType<RiftEntity> RIFT = Registry.register(BuiltInRegistries.ENTITY_TYPE, RIFT_KEY,
            EntityType.Builder.<RiftEntity>of(RiftEntity::new, MobCategory.MISC)
                    .sized(1.36F, 2.35F)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build(RIFT_KEY));

    public static void init() {
    }

    private ModEntities() {
    }
}
