package dev.q.hammerspace.network;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.pocket.PocketDimension;
import dev.q.hammerspace.server.HammerspaceActions;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Client-to-server requests. Everything inside the hammerspace GUI itself (tabs, sorting, depositing) goes
 * through vanilla menu buttons, and clicking a crack goes through vanilla entity interaction; these cover the
 * key, walking through a crack and the upgrade screen.
 */
public final class ModPayloads {

    /** The Hammerspace key: tear a crack open beside the player, or seal it again. */
    public record ToggleRift() implements CustomPacketPayload {
        public static final ToggleRift INSTANCE = new ToggleRift();
        public static final Type<ToggleRift> TYPE = new Type<>(Hammerspace.id("toggle_rift"));
        public static final StreamCodec<ByteBuf, ToggleRift> STREAM_CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The player just walked through the back of one of their doorway cracks. */
    public record CrossRift(int riftId, float motionX, float motionY, float motionZ) implements CustomPacketPayload {
        public static final Type<CrossRift> TYPE = new Type<>(Hammerspace.id("cross_rift"));
        public static final StreamCodec<ByteBuf, CrossRift> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CrossRift::riftId,
                ByteBufCodecs.FLOAT, CrossRift::motionX,
                ByteBufCodecs.FLOAT, CrossRift::motionY,
                ByteBufCodecs.FLOAT, CrossRift::motionZ,
                CrossRift::new);

        public CrossRift(int riftId, Vec3 motion) {
            this(riftId, (float) motion.x, (float) motion.y, (float) motion.z);
        }

        public Vec3 motion() {
            return new Vec3(motionX, motionY, motionZ);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The upgrade screen's Back button: reach back into the crack that is still open. */
    public record ReopenStorage() implements CustomPacketPayload {
        public static final ReopenStorage INSTANCE = new ReopenStorage();
        public static final Type<ReopenStorage> TYPE = new Type<>(Hammerspace.id("reopen"));
        public static final StreamCodec<ByteBuf, ReopenStorage> STREAM_CODEC = StreamCodec.unit(INSTANCE);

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

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(ToggleRift.TYPE, ToggleRift.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CrossRift.TYPE, CrossRift.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ReopenStorage.TYPE, ReopenStorage.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Upgrade.TYPE, Upgrade.STREAM_CODEC);

        // Fabric runs these on the server thread.
        ServerPlayNetworking.registerGlobalReceiver(ToggleRift.TYPE,
                (payload, context) -> HammerspaceActions.toggleRift(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(CrossRift.TYPE,
                (payload, context) -> PocketDimension.crossThrough(context.player(), payload.riftId(), payload.motion()));
        ServerPlayNetworking.registerGlobalReceiver(ReopenStorage.TYPE,
                (payload, context) -> HammerspaceActions.reopen(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(Upgrade.TYPE,
                (payload, context) -> HammerspaceActions.upgrade(context.player(), payload.action()));
    }

    private ModPayloads() {
    }
}
