package dev.q.hammerspace.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.q.hammerspace.entity.RiftEntity;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The crack a player stepped through into their pocket dimension: where it hung and which way it faced.
 * Stepping back out reopens a crack in exactly that spot, so the player walks out the way they came in.
 *
 * @param position the crack's base centre
 * @param yRot     the yaw its front faces (see {@link RiftEntity#frontNormal(float)})
 */
public record PocketReturn(boolean valid, ResourceKey<Level> dimension, Vec3 position, float yRot) {
    public static final PocketReturn NONE = new PocketReturn(false, Level.OVERWORLD, Vec3.ZERO, 0.0F);

    public static final MapCodec<PocketReturn> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("valid", false).forGetter(PocketReturn::valid),
            Level.RESOURCE_KEY_CODEC.optionalFieldOf("dimension", Level.OVERWORLD).forGetter(PocketReturn::dimension),
            Vec3.CODEC.optionalFieldOf("position", Vec3.ZERO).forGetter(PocketReturn::position),
            Codec.FLOAT.optionalFieldOf("y_rot", 0.0F).forGetter(PocketReturn::yRot)
    ).apply(instance, PocketReturn::new));

    public static PocketReturn of(RiftEntity rift) {
        return new PocketReturn(true, rift.level().dimension(), rift.position(), rift.getYRot());
    }
}
