package dev.q.hammerspace.data;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Which branch of progression the player has committed to. Chosen once, at the first upgrade. */
public enum HammerspacePath {
    /** Attuned, but no branch chosen yet: a plain 27-slot crack. */
    NONE,
    /** Upgrade the crack itself: more tabs and inventory management, all in one GUI. */
    EXPANSE,
    /** Tear the crack into a private, upgradable void dimension attached to the player. */
    POCKET;

    private static final HammerspacePath[] VALUES = values();

    public static final Codec<HammerspacePath> CODEC =
            Codec.STRING.xmap(HammerspacePath::byName, HammerspacePath::serializedName);

    public static final StreamCodec<ByteBuf, HammerspacePath> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(HammerspacePath::byId, HammerspacePath::ordinal);

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "hammerspace.path." + serializedName();
    }

    public static HammerspacePath byName(String name) {
        for (HammerspacePath path : VALUES) {
            if (path.serializedName().equals(name)) {
                return path;
            }
        }
        return NONE;
    }

    public static HammerspacePath byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : NONE;
    }
}
