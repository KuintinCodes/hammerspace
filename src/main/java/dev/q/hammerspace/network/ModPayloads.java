package dev.q.hammerspace.network;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.pocket.PocketDimension;
import dev.q.hammerspace.server.HammerspaceActions;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Client-to-server requests. Everything inside the hammerspace GUI itself (tabs, sorting, depositing)
 * goes through vanilla menu buttons instead; these cover the keybinds and the upgrade screen.
 */
public final class ModPayloads {

    /** Keybind or "back" button: open (or close) the crack. */
    public record OpenHammerspace() implements CustomPacketPayload {
        public static final OpenHammerspace INSTANCE = new OpenHammerspace();
        public static final Type<OpenHammerspace> TYPE = new Type<>(Hammerspace.id("open"));
        public static final StreamCodec<ByteBuf, OpenHammerspace> STREAM_CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Keybind or button: step into or out of the pocket dimension. */
    public record TraversePocket() implements CustomPacketPayload {
        public static final TraversePocket INSTANCE = new TraversePocket();
        public static final Type<TraversePocket> TYPE = new Type<>(Hammerspace.id("traverse"));
        public static final StreamCodec<ByteBuf, TraversePocket> STREAM_CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Upgrade screen: choose a path or fold to the next tier. See {@link HammerspaceActions} for action ids. */
    public record Upgrade(int action) implements CustomPacketPayload {
        public static final Type<Upgrade> TYPE = new Type<>(Hammerspace.id("upgrade"));
        public static final StreamCodec<ByteBuf, Upgrade> STREAM_CODEC =
                ByteBufCodecs.VAR_INT.map(Upgrade::new, Upgrade::action);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        registrar.playToServer(OpenHammerspace.TYPE, OpenHammerspace.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                HammerspaceActions.open(player);
            }
        });

        registrar.playToServer(TraversePocket.TYPE, TraversePocket.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                PocketDimension.traverse(player);
            }
        });

        registrar.playToServer(Upgrade.TYPE, Upgrade.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                HammerspaceActions.upgrade(player, payload.action());
            }
        });
    }

    private ModPayloads() {
    }
}
