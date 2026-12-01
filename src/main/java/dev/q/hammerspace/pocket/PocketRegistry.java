package dev.q.hammerspace.pocket;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.q.hammerspace.Hammerspace;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Hands out pocket dimension plots. Stored once per world in the server's data storage, so plot
 * indices stay unique even if a player's own data is reset.
 */
public final class PocketRegistry extends SavedData {
    public static final Codec<PocketRegistry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("next_plot", 0).forGetter(registry -> registry.nextPlot),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("owners", Map.of())
                    .forGetter(registry -> registry.owners)
    ).apply(instance, PocketRegistry::new));

    public static final SavedDataType<PocketRegistry> TYPE =
            new SavedDataType<>(Hammerspace.id("pocket_plots"), PocketRegistry::new, CODEC, null);

    private int nextPlot;
    private final Map<UUID, Integer> owners;

    public PocketRegistry() {
        this(0, Map.of());
    }

    private PocketRegistry(int nextPlot, Map<UUID, Integer> owners) {
        this.nextPlot = nextPlot;
        this.owners = new HashMap<>(owners);
    }

    public static PocketRegistry get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** The player's plot, allocating a fresh one the first time. */
    public int plotFor(UUID player) {
        Integer existing = owners.get(player);
        if (existing != null) {
            return existing;
        }
        int plot = nextPlot++;
        owners.put(player, plot);
        setDirty();
        return plot;
    }
}
