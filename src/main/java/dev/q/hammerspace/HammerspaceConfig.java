package dev.q.hammerspace;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Common config, stored in config/hammerspace-common.toml. */
public final class HammerspaceConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue REQUIRE_ATTUNEMENT = BUILDER
            .comment("If true, players must use a Rift Crystal before they can open their hammerspace.",
                    "If false, every player can open it from the start.")
            .define("requireAttunement", true);

    public static final ModConfigSpec.BooleanValue CRACK_PARTICLES = BUILDER
            .comment("Show the shimmering crack in the air beside a player while their hammerspace is open.")
            .define("crackParticles", true);

    public static final ModConfigSpec.BooleanValue POCKET_STARFIELD = BUILDER
            .comment("Client side: drift faint star particles around you while inside your pocket dimension.")
            .define("pocketStarfield", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private HammerspaceConfig() {
    }
}
