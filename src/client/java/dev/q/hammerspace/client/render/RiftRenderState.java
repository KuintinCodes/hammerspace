package dev.q.hammerspace.client.render;

import dev.q.hammerspace.entity.RiftEntity;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

public class RiftRenderState extends EntityRenderState {
    public float yRot;
    public RiftEntity.Kind kind = RiftEntity.Kind.STORAGE;
    /** 0 = sealed, 1 = fully torn open. */
    public float openness;
    /** 0 = open, 1 = inert (just walked through: half-sealed and dimmed). */
    public float inertness;
    /** Fixes the tear's jagged outline, so each crack keeps its own shape. */
    public long seed;
}
