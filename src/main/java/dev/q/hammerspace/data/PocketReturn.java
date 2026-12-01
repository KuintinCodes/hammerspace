package dev.q.hammerspace.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The spot a player left from when they stepped into their pocket dimension. */
public record PocketReturn(boolean valid, ResourceKey<Level> dimension, Vec3 position, float yRot, float xRot) {
    public static final PocketReturn NONE = new PocketReturn(false, Level.OVERWORLD, Vec3.ZERO, 0.0F, 0.0F);

    public static final MapCodec<PocketReturn> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("valid", false).forGetter(PocketReturn::valid),
            Level.RESOURCE_KEY_CODEC.optionalFieldOf("dimension", Level.OVERWORLD).forGetter(PocketReturn::dimension),
            Vec3.CODEC.optionalFieldOf("position", Vec3.ZERO).forGetter(PocketReturn::position),
            Codec.FLOAT.optionalFieldOf("y_rot", 0.0F).forGetter(PocketReturn::yRot),
            Codec.FLOAT.optionalFieldOf("x_rot", 0.0F).forGetter(PocketReturn::xRot)
    ).apply(instance, PocketReturn::new));

    public static PocketReturn of(ServerPlayer player) {
        return new PocketReturn(true, player.level().dimension(), player.position(), player.getYRot(), player.getXRot());
    }
}
