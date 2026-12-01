package dev.q.hammerspace;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Two config files:
 * <ul>
 *     <li>server ({@code <world>/serverconfig/hammerspace-server.toml}): gameplay rules, per world</li>
 *     <li>client ({@code config/hammerspace-client.toml}): visuals that only affect your own screen</li>
 * </ul>
 */
public final class HammerspaceConfig {
    private static final ModConfigSpec.Builder SERVER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue REQUIRE_ATTUNEMENT = SERVER
            .comment("If true, players must use a Rift Crystal before they can open their hammerspace.",
                    "If false, every player can open it from the start.")
            .define("requireAttunement", true);

    public static final ModConfigSpec.BooleanValue CRACK_PARTICLES = SERVER
            .comment("Show the shimmering crack in the air beside a player while their hammerspace is open.")
            .define("crackParticles", true);

    public static final ModConfigSpec SERVER_SPEC = SERVER.build();

    private static final ModConfigSpec.Builder CLIENT = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue POCKET_STARFIELD = CLIENT
            .comment("Drift faint star particles around you while inside your pocket dimension.")
            .define("pocketStarfield", true);

    public static final ModConfigSpec CLIENT_SPEC = CLIENT.build();

    private HammerspaceConfig() {
    }
}
