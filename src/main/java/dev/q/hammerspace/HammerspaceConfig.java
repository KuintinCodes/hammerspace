package dev.q.hammerspace;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/**
 * A small properties file at {@code config/hammerspace.properties}. Created with defaults on first launch.
 *
 * <p>On a dedicated server the gameplay values come from the server's file; {@link #POCKET_AMBIENCE} only
 * matters on the client.
 */
public final class HammerspaceConfig {
    /** Players must use a Rift Crystal before they can tear open their hammerspace. */
    public static boolean REQUIRE_ATTUNEMENT = true;

    /** Seconds a crack stays open once nobody is using it. */
    public static int RIFT_IDLE_SECONDS = 20;

    /** Drift astral motes around you while inside your pocket dimension (client). */
    public static boolean POCKET_AMBIENCE = true;

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("hammerspace.properties");
        Properties props = new Properties();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                props.load(reader);
            } catch (IOException e) {
                Hammerspace.LOGGER.warn("Could not read {}, using defaults", file, e);
            }
        }
        REQUIRE_ATTUNEMENT = Boolean.parseBoolean(props.getProperty("requireAttunement", String.valueOf(REQUIRE_ATTUNEMENT)));
        POCKET_AMBIENCE = Boolean.parseBoolean(props.getProperty("pocketAmbience", String.valueOf(POCKET_AMBIENCE)));
        try {
            RIFT_IDLE_SECONDS = Math.max(3, Integer.parseInt(props.getProperty("riftIdleSeconds", String.valueOf(RIFT_IDLE_SECONDS)).trim()));
        } catch (NumberFormatException e) {
            Hammerspace.LOGGER.warn("riftIdleSeconds in {} is not a number, using {}", file, RIFT_IDLE_SECONDS);
        }

        props.setProperty("requireAttunement", String.valueOf(REQUIRE_ATTUNEMENT));
        props.setProperty("riftIdleSeconds", String.valueOf(RIFT_IDLE_SECONDS));
        props.remove("pocketStarfield");
        props.setProperty("pocketAmbience", String.valueOf(POCKET_AMBIENCE));
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file)) {
                props.store(writer, """
                        Hammerspace
                         requireAttunement: players must use a Rift Crystal before they can tear open their hammerspace
                         riftIdleSeconds: how long a crack stays open once nobody is using it (minimum 3)
                         pocketAmbience: drift astral motes around you inside your pocket dimension (client only)""");
            }
        } catch (IOException e) {
            Hammerspace.LOGGER.warn("Could not write {}", file, e);
        }
    }

    private HammerspaceConfig() {
    }
}
