package dev.q.hammerspace.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The player's progression state. Immutable: change it with the {@code with*} helpers and
 * {@code ModAttachments.setStatus(...)}, which also syncs it to the owning client.
 *
 * @param attuned whether the player has used a Rift Crystal (or attunement is disabled in config)
 * @param path    the branch chosen at the first upgrade
 * @param tier    0 = basic crack, 1..{@link HammerspaceTiers#MAX_TIER} along the chosen path
 * @param plot    index of the player's plot in the pocket dimension, or -1 if none was allocated
 */
public record HammerspaceStatus(boolean attuned, HammerspacePath path, int tier, int plot) {
    public static final HammerspaceStatus DEFAULT = new HammerspaceStatus(false, HammerspacePath.NONE, 0, -1);

    public static final MapCodec<HammerspaceStatus> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("attuned", false).forGetter(HammerspaceStatus::attuned),
            HammerspacePath.CODEC.optionalFieldOf("path", HammerspacePath.NONE).forGetter(HammerspaceStatus::path),
            Codec.INT.optionalFieldOf("tier", 0).forGetter(HammerspaceStatus::tier),
            Codec.INT.optionalFieldOf("plot", -1).forGetter(HammerspaceStatus::plot)
    ).apply(instance, HammerspaceStatus::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, HammerspaceStatus> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, HammerspaceStatus::attuned,
            HammerspacePath.STREAM_CODEC, HammerspaceStatus::path,
            ByteBufCodecs.VAR_INT, HammerspaceStatus::tier,
            ByteBufCodecs.VAR_INT, HammerspaceStatus::plot,
            HammerspaceStatus::new);

    public HammerspaceStatus withAttuned(boolean value) {
        return new HammerspaceStatus(value, path, tier, plot);
    }

    public HammerspaceStatus withPath(HammerspacePath value) {
        return new HammerspaceStatus(attuned, value, tier, plot);
    }

    public HammerspaceStatus withTier(int value) {
        return new HammerspaceStatus(attuned, path, value, plot);
    }

    public HammerspaceStatus withPlot(int value) {
        return new HammerspaceStatus(attuned, path, tier, value);
    }

    public boolean isMaxTier() {
        return tier >= HammerspaceTiers.MAX_TIER;
    }
}
