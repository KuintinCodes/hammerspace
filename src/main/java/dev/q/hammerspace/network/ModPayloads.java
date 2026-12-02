package dev.q.hammerspace.network;

import dev.q.hammerspace.Hammerspace;
import dev.q.hammerspace.pocket.PocketAccess;
import dev.q.hammerspace.pocket.PocketDimension;
import dev.q.hammerspace.server.HammerspaceActions;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Network messages. Client to server: the key, walking through a crack, the upgrade and Visitors screens.
 * Server to client: the Visitors list and whose pockets a player may enter.
 *
 * <p>Client-to-server requests. Everything inside the hammerspace GUI itself (tabs, sorting, depositing) goes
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

    /** Open the Visitors list: the server answers with {@link VisitorList}. */
    public record RequestVisitors() implements CustomPacketPayload {
        public static final RequestVisitors INSTANCE = new RequestVisitors();
        public static final Type<RequestVisitors> TYPE = new Type<>(Hammerspace.id("request_visitors"));
        public static final StreamCodec<ByteBuf, RequestVisitors> STREAM_CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Tick or untick a player in the Visitors list. */
    public record SetVisitor(UUID player, boolean allowed) implements CustomPacketPayload {
        public static final Type<SetVisitor> TYPE = new Type<>(Hammerspace.id("set_visitor"));
        public static final StreamCodec<ByteBuf, SetVisitor> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, SetVisitor::player,
                ByteBufCodecs.BOOL, SetVisitor::allowed,
                SetVisitor::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record VisitorEntry(UUID player, String name, boolean allowed, boolean online) {
        public static final StreamCodec<ByteBuf, VisitorEntry> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, VisitorEntry::player,
                ByteBufCodecs.STRING_UTF8, VisitorEntry::name,
                ByteBufCodecs.BOOL, VisitorEntry::allowed,
                ByteBufCodecs.BOOL, VisitorEntry::online,
                VisitorEntry::new);
    }

    /** Server to client: the owner's Visitors list. */
    public record VisitorList(List<VisitorEntry> entries) implements CustomPacketPayload {
        public static final Type<VisitorList> TYPE = new Type<>(Hammerspace.id("visitor_list"));
        public static final StreamCodec<ByteBuf, VisitorList> STREAM_CODEC =
                VisitorEntry.STREAM_CODEC.apply(ByteBufCodecs.list()).map(VisitorList::new, VisitorList::entries);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Server to client: whose pockets this player may walk into, and whether they bypass the lists. */
    public record AccessList(List<UUID> owners, boolean admin) implements CustomPacketPayload {
        public static final Type<AccessList> TYPE = new Type<>(Hammerspace.id("access_list"));
        public static final StreamCodec<ByteBuf, AccessList> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list()), AccessList::owners,
                ByteBufCodecs.BOOL, AccessList::admin,
                AccessList::new);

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
        PayloadTypeRegistry.serverboundPlay().register(RequestVisitors.TYPE, RequestVisitors.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SetVisitor.TYPE, SetVisitor.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(VisitorList.TYPE, VisitorList.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(AccessList.TYPE, AccessList.STREAM_CODEC);

        // Fabric runs these on the server thread.
        ServerPlayNetworking.registerGlobalReceiver(ToggleRift.TYPE,
                (payload, context) -> HammerspaceActions.toggleRift(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(CrossRift.TYPE,
                (payload, context) -> PocketDimension.crossThrough(context.player(), payload.riftId(), payload.motion()));
        ServerPlayNetworking.registerGlobalReceiver(ReopenStorage.TYPE,
                (payload, context) -> HammerspaceActions.reopen(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(Upgrade.TYPE,
                (payload, context) -> HammerspaceActions.upgrade(context.player(), payload.action()));
        ServerPlayNetworking.registerGlobalReceiver(RequestVisitors.TYPE,
                (payload, context) -> PocketAccess.sendVisitors(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(SetVisitor.TYPE,
                (payload, context) -> PocketAccess.setVisitor(context.player(), payload.player(), payload.allowed()));
    }

    private ModPayloads() {
    }
}
