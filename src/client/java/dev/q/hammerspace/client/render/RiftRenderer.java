package dev.q.hammerspace.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.q.hammerspace.entity.RiftEntity;
import java.util.Random;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;

/**
 * Draws a crack as reality breaking like glass: a torn hole of absolute void, violet light bleeding in from
 * its broken edges, a hot white rim with a soft teal halo, hairline fractures racing out across the air
 * (branching, joined by spider-web cross cracks, continuing past both tips), and a few loose shards
 * catching the light. When it opens, the fractures spread first and the hole tears open after them. Just
 * after someone walks through, it goes inert: half-sealed, dimmed, then it reopens. It always turns to face
 * the viewer, so it is never seen from the side.
 *
 * <p>Everything is flat or gradient colour; the shape is fixed per crack by its UUID.
 */
public class RiftRenderer extends EntityRenderer<RiftEntity, RiftRenderState> {
    private static final int ROWS = 26;
    private static final float RIM = 0.016F;
    private static final float HALO = 0.075F;

    public RiftRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public RiftRenderState createRenderState() {
        return new RiftRenderState();
    }

    @Override
    public void extractRenderState(RiftEntity rift, RiftRenderState state, float partialTick) {
        super.extractRenderState(rift, state, partialTick);
        state.yRot = rift.getYRot();
        state.kind = rift.kind();
        state.openness = rift.openness(partialTick);
        state.inertness = rift.inertness(partialTick);
        state.seed = rift.getUUID().getLeastSignificantBits();
    }

    @Override
    public void submit(RiftRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.openness <= 0.002F) {
            return;
        }
        // Always turned to face the viewer, so it is never seen edge-on.
        float facing = RiftEntity.yawFacing(camera.pos.x - state.x, camera.pos.z - state.z);
        collector.submitCustomGeometry(poseStack, RenderTypes.debugFilledBox(), (pose, buffer) -> drawCrack(pose, buffer, state, facing));
    }

    private static void drawCrack(PoseStack.Pose pose, VertexConsumer buffer, RiftRenderState state, float facing) {
        Random random = new Random(state.seed);
        float hw = state.kind.halfWidth;
        float h = state.kind.height;
        float open = state.openness;
        float inert = state.inertness;
        float time = state.ageInTicks;
        Plane plane = new Plane(pose, buffer, Mth.cos(facing * Mth.DEG_TO_RAD), Mth.sin(facing * Mth.DEG_TO_RAD));

        float spread = Math.min(1.0F, open * 2.2F);                 // the fractures race out first
        float length = Math.min(1.0F, open * 1.6F);
        float tOpen = Mth.clamp((open - 0.2F) / 0.8F, 0.0F, 1.0F);   // then the hole tears open
        float width = tOpen * tOpen * (3.0F - 2.0F * tOpen) * (1.0F - 0.68F * inert);
        float flicker = 0.85F + 0.15F * Mth.sin(time * 0.9F) * Mth.sin(time * 0.37F + 1.3F);

        // --- the outline: a random-walk seam with interlocking broken teeth on either side -------------
        float[] ys = new float[ROWS + 1];
        float[] left = new float[ROWS + 1];
        float[] right = new float[ROWS + 1];
        float[] seams = new float[ROWS + 1];
        float seam = 0.0F;
        for (int i = 0; i <= ROWS; i++) {
            float t = i / (float) ROWS;
            ys[i] = h * (0.5F + (t - 0.5F) * length);
            seam = Mth.clamp(seam + (random.nextFloat() - 0.5F) * 0.14F * hw, -0.22F * hw, 0.22F * hw);
            float profile = (float) Math.pow(Mth.sin(Mth.PI * t), 0.65);
            float toothL = i % 2 == 0 ? 1.0F : 0.8F + 0.12F * random.nextFloat();
            float toothR = i % 2 == 1 ? 1.0F : 0.8F + 0.12F * random.nextFloat();
            float shimmer = 1.0F + 0.04F * Mth.sin(time * 0.2F + i * 1.7F);
            float wl = hw * profile * (0.68F + 0.32F * random.nextFloat()) * toothL * shimmer * width;
            float wr = hw * profile * (0.68F + 0.32F * random.nextFloat()) * toothR * shimmer * width;
            float s = seam * (i > 0 && i < ROWS ? 1.0F : 0.4F);
            seams[i] = s;
            left[i] = s - wl;
            right[i] = s + wr;
        }

        int rim = mix(rgba(0.93F, 0.96F, 1.0F, 0.95F * flicker), rgba(0.45F, 0.42F, 0.55F, 0.5F), inert);
        int haloIn = rgba(0.35F, 0.95F, 0.88F, 0.38F * flicker * (1.0F - 0.8F * inert));
        int haloOut = rgba(0.35F, 0.95F, 0.88F, 0.0F);
        int glowEdge = rgba(0.22F, 0.10F, 0.42F, 1.0F);
        int black = 0xFF000000;
        float fractureAlpha = 0.85F * spread * (1.0F - 0.5F * inert);

        // --- 1. soft teal halo, fading outward ---------------------------------------------------------
        for (int i = 0; i < ROWS; i++) {
            plane.quad(left[i] - RIM - HALO, ys[i], left[i] - RIM, ys[i], left[i + 1] - RIM, ys[i + 1], left[i + 1] - RIM - HALO, ys[i + 1],
                    haloOut, haloIn, haloIn, haloOut);
            plane.quad(right[i] + RIM, ys[i], right[i] + RIM + HALO, ys[i], right[i + 1] + RIM + HALO, ys[i + 1], right[i + 1] + RIM, ys[i + 1],
                    haloIn, haloOut, haloOut, haloIn);
        }

        // --- 2. loose shards of reality catching the light ---------------------------------------------
        for (int n = 0; n < 12; n++) {
            int row = 3 + (int) (random.nextFloat() * (ROWS - 6));
            boolean onRight = random.nextFloat() < 0.5F;
            float bx = (onRight ? right[row] : left[row]) + (onRight ? 1 : -1) * (0.04F + random.nextFloat() * 0.22F) * hw * 1.6F * spread;
            float by = ys[row] + (random.nextFloat() - 0.5F) * 0.15F;
            float size = (0.04F + random.nextFloat() * 0.07F) * spread;
            float a0 = random.nextFloat() * Mth.TWO_PI;
            float[] px = new float[3];
            float[] py = new float[3];
            for (int k = 0; k < 3; k++) {
                float a = a0 + k * 2.1F + random.nextFloat() * 0.6F;
                px[k] = bx + Mth.cos(a) * size;
                py[k] = by + Mth.sin(a) * size;
            }
            int shard = rgba(0.85F, 0.9F, 1.0F, (0.05F + random.nextFloat() * 0.08F) * spread * (1.0F - 0.6F * inert));
            plane.quad(px[0], py[0], px[1], py[1], px[2], py[2], px[2], py[2], shard, shard, shard, shard);
        }

        // --- 3. fractures: from the edges and past both tips, branching, with web cracks between them ---
        Fractures fractures = new Fractures(plane, random, spread);
        float[][] leftMid = new float[ROWS + 1][];
        float[][] rightMid = new float[ROWS + 1][];
        for (int n = 0; n < 9; n++) {
            int row = 2 + (int) (random.nextFloat() * (ROWS - 4));
            boolean onRight = random.nextFloat() < 0.5F;
            float x = onRight ? right[row] + RIM : left[row] - RIM;
            float angle = (onRight ? 0.0F : Mth.PI) + (random.nextFloat() - 0.5F) * 1.4F;
            float[] mid = fractures.crack(x, ys[row], angle, 3 + (int) (random.nextFloat() * 3), 0.016F, fractureAlpha, true);
            (onRight ? rightMid : leftMid)[row] = mid;
        }
        fractures.crack(seams[ROWS], ys[ROWS], Mth.HALF_PI + (random.nextFloat() - 0.5F) * 0.6F, 4, 0.014F, fractureAlpha, true);
        fractures.crack(seams[0], ys[0], -Mth.HALF_PI + (random.nextFloat() - 0.5F) * 0.6F, 2, 0.012F, fractureAlpha * 0.8F, true);
        for (float[][] side : new float[][][]{leftMid, rightMid}) {
            float[] previous = null;
            for (float[] point : side) {
                if (point == null) {
                    continue;
                }
                if (previous != null && Math.hypot(point[0] - previous[0], point[1] - previous[1]) < 0.55) {
                    float mx = (point[0] + previous[0]) / 2 + (random.nextFloat() - 0.5F) * 0.06F;
                    float my = (point[1] + previous[1]) / 2 + (random.nextFloat() - 0.5F) * 0.06F;
                    int web = rgba(0.9F, 0.97F, 1.0F, fractureAlpha * 0.4F);
                    plane.line(previous[0], previous[1], mx, my, 0.006F, 0.006F, web, web);
                    plane.line(mx, my, point[0], point[1], 0.006F, 0.006F, web, web);
                }
                previous = point;
            }
        }

        // --- 4. the white-hot rim right at the broken edge --------------------------------------------
        for (int i = 0; i < ROWS; i++) {
            plane.quad(left[i] - RIM, ys[i], left[i], ys[i], left[i + 1], ys[i + 1], left[i + 1] - RIM, ys[i + 1], rim, rim, rim, rim);
            plane.quad(right[i], ys[i], right[i] + RIM, ys[i], right[i + 1] + RIM, ys[i + 1], right[i + 1], ys[i + 1], rim, rim, rim, rim);
        }

        // --- 5. the void: violet light bleeding in at the edges, absolute black at the heart -----------
        for (int i = 0; i < ROWS; i++) {
            float li0 = left[i] + (seams[i] - left[i]) * 0.38F;
            float li1 = left[i + 1] + (seams[i + 1] - left[i + 1]) * 0.38F;
            float ri0 = right[i] + (seams[i] - right[i]) * 0.38F;
            float ri1 = right[i + 1] + (seams[i + 1] - right[i + 1]) * 0.38F;
            plane.quad(left[i], ys[i], li0, ys[i], li1, ys[i + 1], left[i + 1], ys[i + 1], glowEdge, black, black, glowEdge);
            plane.quad(li0, ys[i], ri0, ys[i], ri1, ys[i + 1], li1, ys[i + 1], black, black, black, black);
            plane.quad(ri0, ys[i], right[i], ys[i], right[i + 1], ys[i + 1], ri1, ys[i + 1], black, glowEdge, glowEdge, black);
        }
    }

    /** Draws jagged, tapering, fading fracture lines that sometimes branch. */
    private record Fractures(Plane plane, Random random, float spread) {
        /** Returns the point two segments along, where web cracks attach. */
        float[] crack(float x, float y, float angle, int segments, float width, float alpha, boolean main) {
            float[] attach = null;
            for (int s = 0; s < segments; s++) {
                float length = (0.05F + random.nextFloat() * 0.11F) * spread * (main ? 1.3F : 0.8F);
                angle += (random.nextFloat() - 0.5F) * 0.9F;
                float nx = x + Mth.cos(angle) * length;
                float ny = Math.max(0.02F, y + Mth.sin(angle) * length);
                float k0 = 1.0F - s / (float) segments;
                float k1 = 1.0F - (s + 1) / (float) segments;
                plane.line(x, y, nx, ny, width * (0.35F + 0.65F * k0), width * (0.35F + 0.65F * k1),
                        rgba(0.9F, 0.97F, 1.0F, alpha * (0.3F + 0.7F * k0)), rgba(0.9F, 0.97F, 1.0F, alpha * (0.3F + 0.7F * k1)));
                if (main && s == 1 && random.nextFloat() < 0.65F) {
                    crack(nx, ny, angle + (random.nextFloat() < 0.5F ? 0.6F : -0.6F), 2, width * 0.6F, alpha * 0.7F, false);
                }
                x = nx;
                y = ny;
                if (s == 1) {
                    attach = new float[]{x, y};
                }
            }
            return attach;
        }
    }

    private static int rgba(float r, float g, float b, float a) {
        return (Mth.clamp(Math.round(a * 255.0F), 0, 255) << 24)
                | (Mth.clamp(Math.round(r * 255.0F), 0, 255) << 16)
                | (Mth.clamp(Math.round(g * 255.0F), 0, 255) << 8)
                | Mth.clamp(Math.round(b * 255.0F), 0, 255);
    }

    private static int mix(int from, int to, float t) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = (from >>> shift) & 0xFF;
            int b = (to >>> shift) & 0xFF;
            out |= (Math.round(a + (b - a) * t) & 0xFF) << shift;
        }
        return out;
    }

    /** Emits shapes in the crack's own plane (x across it, y up it), with a colour per corner. Both faces drawn. */
    private record Plane(PoseStack.Pose pose, VertexConsumer buffer, float ax, float az) {
        void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3,
                  int c0, int c1, int c2, int c3) {
            vertex(x0, y0, c0);
            vertex(x1, y1, c1);
            vertex(x2, y2, c2);
            vertex(x3, y3, c3);
            vertex(x3, y3, c3);
            vertex(x2, y2, c2);
            vertex(x1, y1, c1);
            vertex(x0, y0, c0);
        }

        void line(float x0, float y0, float x1, float y1, float w0, float w1, int c0, int c1) {
            float dx = x1 - x0;
            float dy = y1 - y0;
            float len = Mth.sqrt(dx * dx + dy * dy);
            if (len < 1.0E-5F) {
                return;
            }
            float nx = -dy / len;
            float ny = dx / len;
            quad(x0 - nx * w0 / 2, y0 - ny * w0 / 2, x1 - nx * w1 / 2, y1 - ny * w1 / 2,
                    x1 + nx * w1 / 2, y1 + ny * w1 / 2, x0 + nx * w0 / 2, y0 + ny * w0 / 2, c0, c1, c1, c0);
        }

        private void vertex(float x, float y, int color) {
            buffer.addVertex(pose, ax * x, y, az * x).setColor(color);
        }
    }
}
