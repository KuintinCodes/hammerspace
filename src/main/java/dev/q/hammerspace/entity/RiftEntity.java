package dev.q.hammerspace.entity;

import dev.q.hammerspace.HammerspaceConfig;
import dev.q.hammerspace.menu.HammerspaceMenu;
import dev.q.hammerspace.server.HammerspaceActions;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A crack in reality: a flat, jagged tear of pure black hanging in the air beside its owner.
 *
 * <p>The tear is a vertical plane. Its <i>front</i> faces the way {@link #getYRot()} points (see
 * {@link #frontNormal(float)}), which is back toward the player who opened it. Clicking it (either button)
 * reaches in and opens the hammerspace. Doorway cracks can also be walked through, front to back, which is
 * detected on the owner's client and confirmed by the server (see {@code PocketDimension#crossThrough}).
 *
 * <p>Cracks are never saved: they are momentary, and close on their own once left alone.
 */
public class RiftEntity extends Entity {
    public enum Kind {
        /** A small tear you reach into. */
        STORAGE(0.45F, 1.75F),
        /** A doorway-sized tear that leads into the owner's pocket dimension. */
        DOOR(0.68F, 2.35F),
        /** A doorway-sized tear inside the pocket dimension that leads back out. */
        EXIT(0.68F, 2.35F);

        public final float halfWidth;
        public final float height;

        Kind(float halfWidth, float height) {
            this.halfWidth = halfWidth;
            this.height = height;
        }

        public boolean walkable() {
            return this != STORAGE;
        }

        static Kind byId(int id) {
            Kind[] values = values();
            return id >= 0 && id < values.length ? values[id] : STORAGE;
        }
    }

    public static final int OPEN_TICKS = 10;
    /** Walk this far away and the crack seals itself, so it never lingers (or keeps chunks busy) unused. */
    public static final double CLOSE_DISTANCE = 16.0;
    public static final int CLOSE_TICKS = 8;

    private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.BYTE);
    /** Entity id of the owner, so their client can tell which cracks it may walk through. */
    private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.INT);
    /** Already fully open when it appears (the crack a player steps out of). */
    private static final EntityDataAccessor<Boolean> DATA_INSTANT = SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_CLOSING = SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.BOOLEAN);
    /** Just walked through: the crack half-seals and can't be walked through again for a moment. */
    private static final EntityDataAccessor<Boolean> DATA_INERT = SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.BOOLEAN);

    /** How long a crack stays inert after someone walks through it. */
    public static final int INERT_TICKS = 60;

    private @Nullable UUID ownerUuid;
    /** An anchor (the crack you arrive through) stays open while its owner is within range, however long they leave it. */
    private boolean anchor;
    private int idleTicks;
    private int closeTicks;
    private int inertTicks;
    /** Client-side easing toward the inert look, so the crack visibly narrows and then reopens. */
    private float inertBlend;
    private float inertBlendO;

    public RiftEntity(EntityType<? extends RiftEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static RiftEntity create(EntityType<RiftEntity> type, ServerLevel level, ServerPlayer owner, Kind kind,
                                    Vec3 base, float yRot, boolean instant) {
        RiftEntity rift = new RiftEntity(type, level);
        rift.setKind(kind);
        rift.ownerUuid = owner.getUUID();
        rift.entityData.set(DATA_OWNER, owner.getId());
        rift.entityData.set(DATA_INSTANT, instant);
        rift.setPos(base.x, base.y, base.z);
        rift.setYRot(yRot);
        rift.yRotO = yRot;
        return rift;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, (byte) Kind.STORAGE.ordinal());
        builder.define(DATA_OWNER, -1);
        builder.define(DATA_INSTANT, false);
        builder.define(DATA_CLOSING, false);
        builder.define(DATA_INERT, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_KIND.equals(accessor)) {
            refreshDimensions();
        }
        if (DATA_INERT.equals(accessor) && tickCount == 0 && entityData.get(DATA_INERT)) {
            // Arrived already inert (the crack you step out of): start in the narrowed look.
            inertBlend = 1.0F;
            inertBlendO = 1.0F;
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        Kind kind = kind();
        return EntityDimensions.fixed(kind.halfWidth * 2.0F, kind.height);
    }

    // ---------------------------------------------------------------------------------------------
    // State
    // ---------------------------------------------------------------------------------------------

    public Kind kind() {
        return Kind.byId(entityData.get(DATA_KIND));
    }

    public void setKind(Kind kind) {
        entityData.set(DATA_KIND, (byte) kind.ordinal());
        refreshDimensions();
    }

    public int ownerEntityId() {
        return entityData.get(DATA_OWNER);
    }

    public boolean isOwnedBy(Player player) {
        return ownerUuid != null ? ownerUuid.equals(player.getUUID()) : ownerEntityId() == player.getId();
    }

    public @Nullable ServerPlayer owner() {
        if (ownerUuid == null || !(level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        return serverLevel.getServer().getPlayerList().getPlayer(ownerUuid);
    }

    public void setAnchor(boolean anchor) {
        this.anchor = anchor;
    }

    public boolean isClosing() {
        return entityData.get(DATA_CLOSING);
    }

    public boolean isInert() {
        return entityData.get(DATA_INERT);
    }

    /** Makes the crack inert for {@code ticks}: it can still be clicked, but not walked through. */
    public void makeInert(int ticks) {
        inertTicks = Math.max(inertTicks, ticks);
        entityData.set(DATA_INERT, true);
        inertBlend = 1.0F;
        inertBlendO = 1.0F;
    }

    /** 0 = fully open, 1 = fully inert, eased, for rendering. */
    public float inertness(float partialTick) {
        return Mth.lerp(partialTick, inertBlendO, inertBlend);
    }

    /** Resets the idle timer: someone is using this crack. */
    public void touch() {
        idleTicks = 0;
    }

    /** Starts sealing the crack. It disappears {@link #CLOSE_TICKS} ticks later. */
    public void close() {
        if (isClosing() || !(level() instanceof ServerLevel level)) {
            return;
        }
        entityData.set(DATA_CLOSING, true);
        Vec3 c = center();
        level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.6F, 1.6F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.ENDER_CHEST_CLOSE, SoundSource.PLAYERS, 0.5F, 0.5F);
    }

    /** How far open the tear is, 0..1, for rendering and for deciding whether it can be walked through. */
    public float openness(float partialTick) {
        if (isClosing()) {
            return Mth.clamp(1.0F - (closeTicks + partialTick) / CLOSE_TICKS, 0.0F, 1.0F);
        }
        if (entityData.get(DATA_INSTANT)) {
            return 1.0F;
        }
        float t = Mth.clamp((tickCount + partialTick) / OPEN_TICKS, 0.0F, 1.0F);
        // Ease out: it rips open fast, then settles.
        return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
    }

    // ---------------------------------------------------------------------------------------------
    // Geometry, shared by the server, the renderer and the client's walk-through check
    // ---------------------------------------------------------------------------------------------

    /** Unit vector the front of a crack with this yaw faces. Same convention as a mob's look direction. */
    public static Vec3 frontNormal(float yRot) {
        float rad = yRot * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(rad), 0.0, Mth.cos(rad));
    }

    /** Unit vector along the crack's width. */
    public static Vec3 across(float yRot) {
        float rad = yRot * Mth.DEG_TO_RAD;
        return new Vec3(Mth.cos(rad), 0.0, Mth.sin(rad));
    }

    /** The yaw whose front normal points along {@code (dx, dz)}. */
    public static float yawFacing(double dx, double dz) {
        return (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
    }

    public Vec3 center() {
        return position().add(0.0, kind().height / 2.0, 0.0);
    }

    // ---------------------------------------------------------------------------------------------
    // Ticking
    // ---------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        inertBlendO = inertBlend;
        inertBlend += ((isInert() ? 1.0F : 0.0F) - inertBlend) * 0.2F;
        if (!level().isClientSide() && inertTicks > 0 && --inertTicks == 0) {
            entityData.set(DATA_INERT, false);
            Vec3 c = center();
            level().playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.5F, 1.4F);
        }
        if (isClosing()) {
            closeTicks++;
            if (!level().isClientSide() && closeTicks >= CLOSE_TICKS) {
                discard();
            }
            return;
        }
        if (!(level() instanceof ServerLevel level)) {
            return;
        }

        if (tickCount == 1 && !entityData.get(DATA_INSTANT)) {
            Vec3 c = center();
            level.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9F, 0.45F);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.0F, 0.5F);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.ENDER_CHEST_OPEN, SoundSource.PLAYERS, 0.5F, 0.5F);
        }

        ServerPlayer owner = owner();
        if (owner == null || owner.level() != level || !owner.isAlive()
                || owner.distanceToSqr(this) > CLOSE_DISTANCE * CLOSE_DISTANCE) {
            close();
            return;
        }

        boolean inUse = owner.containerMenu instanceof HammerspaceMenu menu && menu.rift() == this;
        if (inUse || anchor) {
            idleTicks = 0;
        } else if (++idleTicks > HammerspaceConfig.RIFT_IDLE_SECONDS * 20) {
            close();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Clicking the crack
    // ---------------------------------------------------------------------------------------------

    @Override
    public boolean isPickable() {
        return !isClosing();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND || isClosing()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            HammerspaceActions.reachInto(serverPlayer, this);
        }
        return InteractionResult.SUCCESS;
    }

    /** Left-clicking the crack reaches in too, instead of "attacking" it. */
    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        if (attacker instanceof ServerPlayer serverPlayer && !isClosing()) {
            HammerspaceActions.reachInto(serverPlayer, this);
        }
        return true;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    // Never saved (the entity type is noSave), so there is nothing to read or write.
    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
