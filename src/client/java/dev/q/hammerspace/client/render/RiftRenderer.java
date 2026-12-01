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
 * Draws a crack as a literal tear in the world: a jagged sliver of absolute void, edged by a thin astral
 * glow (teal halo, lavender rim) where light bleeds around the break, with hairline fractures splintering out into the air around it.
 * No texture: every piece is flat colour, so the inside reads as nothing at all.
 */
public class RiftRenderer extends EntityRenderer<RiftEntity, RiftRenderState> {
    private static final int ROWS = 18;
    private static final int FRACTURES = 7;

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
        state.seed = rift.getUUID().getLeastSignificantBits();
    }

    @Override
    public void submit(RiftRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.openness <= 0.002F) {
            return;
        }
        collector.submitCustomGeometry(poseStack, RenderTypes.debugFilledBox(), (pose, buffer) -> drawTear(pose, buffer, state));
    }

    private static void drawTear(PoseStack.Pose pose, VertexConsumer buffer, RiftRenderState state) {
        Random random = new Random(state.seed);
        float halfWidth = state.kind.halfWidth;
        float height = state.kind.height;
        float open = state.openness;
        float time = state.ageInTicks;

        // It rips along its full length first, then pulls apart.
        float lengthScale = Math.min(1.0F, open * 1.7F);
        float widthScale = open * open * (3.0F - 2.0F * open);

        float[] left = new float[ROWS + 1];
        float[] right = new float[ROWS + 1];
        float[] ys = new float[ROWS + 1];
        for (int i = 0; i <= ROWS; i++) {
            float t = i / (float) ROWS;
            ys[i] = height * (0.5F + (t - 0.5F) * lengthScale);
            // Lens-shaped, sharp at both tips, with every other row pinched in to make teeth.
            float profile = (float) Math.pow(Mth.sin(Mth.PI * t), 0.75);
            float teeth = (i % 2 == 0) ? 1.0F : 0.72F;
            float seam = (random.nextFloat() * 2.0F - 1.0F) * 0.16F * halfWidth;
            float shimmer = 1.0F + 0.05F * Mth.sin(time * 0.13F + i * 1.9F);
            float l = halfWidth * profile * teeth * (0.62F + 0.5F * random.nextFloat()) * shimmer * widthScale;
            float r = halfWidth * profile * teeth * (0.62F + 0.5F * random.nextFloat()) * shimmer * widthScale;
            float edgeFade = (i == 0 || i == ROWS) ? 0.0F : 1.0F;
            left[i] = seam * edgeFade * open - l;
            right[i] = seam * edgeFade * open + r;
        }

        float ax = Mth.cos(state.yRot * Mth.DEG_TO_RAD);
        float az = Mth.sin(state.yRot * Mth.DEG_TO_RAD);
        Plane plane = new Plane(pose, buffer, ax, az);

        float flicker = 0.85F + 0.15F * Mth.sin(time * 0.9F) * Mth.sin(time * 0.37F + 1.3F);
        // Astral light bleeding around the break: a teal halo, a lavender-white rim, pale teal fractures.
        int halo = argb(0.2F * open * flicker, 0.35F, 0.9F, 0.84F);
        int rim = argb(0.66F * open * flicker, 0.86F, 0.8F, 1.0F);
        int fracture = argb(0.55F * open, 0.7F, 1.0F, 0.95F);
        int black = 0xFF000000;

        float rimWidth = 0.028F;
        float haloWidth = 0.09F;

        // 1. Soft halo and bright rim just outside the black, along both edges.
        for (int i = 0; i < ROWS; i++) {
            plane.quad(left[i] - rimWidth - haloWidth, ys[i], left[i] - rimWidth, ys[i],
                    left[i + 1] - rimWidth, ys[i + 1], left[i + 1] - rimWidth - haloWidth, ys[i + 1], halo);
            plane.quad(right[i] + rimWidth, ys[i], right[i] + rimWidth + haloWidth, ys[i],
                    right[i + 1] + rimWidth + haloWidth, ys[i + 1], right[i + 1] + rimWidth, ys[i + 1], halo);
            plane.quad(left[i] - rimWidth, ys[i], left[i], ys[i], left[i + 1], ys[i + 1], left[i + 1] - rimWidth, ys[i + 1], rim);
            plane.quad(right[i], ys[i], right[i] + rimWidth, ys[i], right[i + 1] + rimWidth, ys[i + 1], right[i + 1], ys[i + 1], rim);
        }

        // 2. Hairline fractures splintering out from the edges into the surrounding air.
        for (int f = 0; f < FRACTURES; f++) {
            int row = 2 + random.nextInt(ROWS - 3);
            boolean onRight = random.nextBoolean();
            float x = onRight ? right[row] + rimWidth : left[row] - rimWidth;
            float y = ys[row];
            float angle = (random.nextFloat() - 0.5F) * 1.6F;
            float dir = onRight ? 1.0F : -1.0F;
            int segments = 2 + random.nextInt(3);
            for (int s = 0; s < segments; s++) {
                float length = (0.08F + random.nextFloat() * 0.16F) * open;
                angle += (random.nextFloat() - 0.5F) * 1.1F;
                float nx = x + dir * Mth.cos(angle) * length;
                float ny = y + Mth.sin(angle) * length;
                float thickness = 0.014F * (1.0F - s / (float) (segments + 1));
                plane.line(x, y, nx, ny, thickness, fracture);
                x = nx;
                y = ny;
            }
        }

        // 3. The tear itself: absolute black.
        for (int i = 0; i < ROWS; i++) {
            plane.quad(left[i], ys[i], right[i], ys[i], right[i + 1], ys[i + 1], left[i + 1], ys[i + 1], black);
        }
    }

    private static int argb(float alpha, float red, float green, float blue) {
        return (Mth.clamp(Math.round(alpha * 255.0F), 0, 255) << 24)
                | (Math.round(red * 255.0F) << 16)
                | (Math.round(green * 255.0F) << 8)
                | Math.round(blue * 255.0F);
    }

    /** Emits flat shapes in the crack's own plane: x runs across it, y up it. Both faces are drawn. */
    private record Plane(PoseStack.Pose pose, VertexConsumer buffer, float ax, float az) {
        void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int color) {
            vertex(x0, y0, color);
            vertex(x1, y1, color);
            vertex(x2, y2, color);
            vertex(x3, y3, color);
            vertex(x3, y3, color);
            vertex(x2, y2, color);
            vertex(x1, y1, color);
            vertex(x0, y0, color);
        }

        void line(float x0, float y0, float x1, float y1, float thickness, int color) {
            float dx = x1 - x0;
            float dy = y1 - y0;
            float length = Mth.sqrt(dx * dx + dy * dy);
            if (length < 1.0E-4F) {
                return;
            }
            float px = -dy / length * thickness * 0.5F;
            float py = dx / length * thickness * 0.5F;
            quad(x0 - px, y0 - py, x1 - px, y1 - py, x1 + px, y1 + py, x0 + px, y0 + py, color);
        }

        private void vertex(float x, float y, int color) {
            buffer.addVertex(pose, ax * x, y, az * x).setColor(color);
        }
    }
}
