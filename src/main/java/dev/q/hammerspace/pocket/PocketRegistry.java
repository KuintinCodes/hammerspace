package dev.q.hammerspace.pocket;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.q.hammerspace.Hammerspace;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * World-wide pocket bookkeeping, stored once per world so it applies whether or not the owner is online:
 * which plot belongs to whom, how large each plot is, and who each owner lets in.
 *
 * <p>Visiting is opt-in: an owner's guest list starts empty.
 */
public final class PocketRegistry extends SavedData {
    private static final Codec<Map<UUID, List<UUID>>> GUESTS_CODEC =
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.STRING_CODEC.listOf());

    public static final Codec<PocketRegistry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("next_plot", 0).forGetter(registry -> registry.nextPlot),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("owners", Map.of())
                    .forGetter(registry -> registry.owners),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("tiers", Map.of())
                    .forGetter(registry -> registry.tiers),
            GUESTS_CODEC.optionalFieldOf("guests", Map.of()).forGetter(PocketRegistry::guestsForSave),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING).optionalFieldOf("names", Map.of())
                    .forGetter(registry -> registry.names)
    ).apply(instance, PocketRegistry::new));

    public static final SavedDataType<PocketRegistry> TYPE =
            new SavedDataType<>(Hammerspace.id("pocket_plots"), PocketRegistry::new, CODEC, null);

    private int nextPlot;
    private final Map<UUID, Integer> owners;
    private final Map<Integer, UUID> plotOwners = new HashMap<>();
    private final Map<UUID, Integer> tiers;
    private final Map<UUID, Set<UUID>> guests = new HashMap<>();
    /** Last known names, so guests who are offline still show up by name in the Visitors list. */
    private final Map<UUID, String> names;

    public PocketRegistry() {
        this(0, Map.of(), Map.of(), Map.of(), Map.of());
    }

    private PocketRegistry(int nextPlot, Map<UUID, Integer> owners, Map<UUID, Integer> tiers,
                           Map<UUID, List<UUID>> guests, Map<UUID, String> names) {
        this.nextPlot = nextPlot;
        this.owners = new HashMap<>(owners);
        this.owners.forEach((owner, plot) -> plotOwners.put(plot, owner));
        this.tiers = new HashMap<>(tiers);
        guests.forEach((owner, list) -> this.guests.put(owner, new HashSet<>(list)));
        this.names = new HashMap<>(names);
    }

    private Map<UUID, List<UUID>> guestsForSave() {
        Map<UUID, List<UUID>> out = new HashMap<>();
        guests.forEach((owner, set) -> {
            if (!set.isEmpty()) {
                out.put(owner, new ArrayList<>(set));
            }
        });
        return out;
    }

    public static PocketRegistry get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    // ---------------------------------------------------------------------------------------------
    // Plots
    // ---------------------------------------------------------------------------------------------

    /** The player's plot, allocating a fresh one the first time. */
    public int plotFor(UUID player) {
        Integer existing = owners.get(player);
        if (existing != null) {
            return existing;
        }
        int plot = nextPlot++;
        owners.put(player, plot);
        plotOwners.put(plot, player);
        setDirty();
        return plot;
    }

    public @Nullable UUID ownerOfPlot(int plot) {
        return plotOwners.get(plot);
    }

    /** The tier a plot was last built to, or -1 if unknown (plots from before this was recorded). */
    public int tierOf(UUID owner) {
        return tiers.getOrDefault(owner, -1);
    }

    public void setTier(UUID owner, int tier) {
        Integer old = tiers.put(owner, tier);
        if (old == null || old != tier) {
            setDirty();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Guests
    // ---------------------------------------------------------------------------------------------

    public boolean isGuest(UUID owner, UUID visitor) {
        Set<UUID> set = guests.get(owner);
        return set != null && set.contains(visitor);
    }

    public Set<UUID> guestsOf(UUID owner) {
        return Set.copyOf(guests.getOrDefault(owner, Set.of()));
    }

    /** Every owner who lets {@code visitor} in. */
    public List<UUID> ownersAdmitting(UUID visitor) {
        List<UUID> out = new ArrayList<>();
        guests.forEach((owner, set) -> {
            if (set.contains(visitor)) {
                out.add(owner);
            }
        });
        return out;
    }

    public void setGuest(UUID owner, UUID visitor, boolean allowed) {
        Set<UUID> set = guests.computeIfAbsent(owner, key -> new HashSet<>());
        if (allowed ? set.add(visitor) : set.remove(visitor)) {
            setDirty();
        }
    }

    public void rememberName(UUID player, String name) {
        if (!name.equals(names.put(player, name))) {
            setDirty();
        }
    }

    public @Nullable String nameOf(UUID player) {
        return names.get(player);
    }
}
