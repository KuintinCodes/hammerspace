package dev.q.hammerspace.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.q.hammerspace.pocket.PocketDimension;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * The sky of the pocket dimension: not stars, but the astral void itself.
 *
 * <p>A dome around the camera, coloured per vertex: near-black indigo deepening toward the zenith, violet
 * nebula banks and teal wisps drifting through it, a pale "astral river" of light arcing across the whole
 * sky, and two distant glowing astral bodies. Overhead hangs a slowly turning arcane sigil of concentric
 * rings, and a faint halo ring circles the horizon. Everything is flat colour, so it costs one small mesh
 * a frame and needs no textures.
 */
public final class AstralSky {
    private static final int LON = 80;
    private static final int LAT = 40;

    private static float[] positions;   // unit directions, (LAT + 1) * (LON + 1) * 3
    private static int[] colors;        // ARGB per vertex

    // Palette.
    private static final float[] ZENITH = rgb(0x05030E);
    private static final float[] HORIZON = rgb(0x1B1442);
    private static final float[] NADIR = rgb(0x0A1A2A);
    private static final float[] NEBULA = rgb(0x4A2A9A);
    private static final float[] NEBULA_HOT = rgb(0x9A6AF0);
    private static final float[] WISP = rgb(0x2FB8AE);
    private static final float[] RIVER = rgb(0xBFEFFF);
    private static final float[] BODY_VIOLET = rgb(0xD7B8FF);
    private static final float[] BODY_TEAL = rgb(0x9FFFF0);

    private AstralSky() {
    }

    public static void render(LevelRenderContext context) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.level.dimension() != PocketDimension.LEVEL) {
            return;
        }
        if (positions == null) {
            build();
        }
        // Inside the far plane at any render distance, but beyond anything in the plot.
        float radius = Mth.clamp(minecraft.options.getEffectiveRenderDistance() * 16.0F * 2.0F, 48.0F, 400.0F);
        float seconds = (System.nanoTime() / 1_000_000_000L % 3600L) + (System.nanoTime() % 1_000_000_000L) / 1.0E9F;

        PoseStack poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(seconds * 0.35F));
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.debugFilledBox(),
                (pose, buffer) -> emitDome(pose, buffer, radius));
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-seconds * 1.2F));
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.debugFilledBox(),
                (pose, buffer) -> emitSigil(pose, buffer, radius * 0.9F, seconds));
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(11.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(seconds * 0.8F));
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.debugFilledBox(),
                (pose, buffer) -> ring(pose, buffer, 0.0F, radius * 0.86F, radius * 0.012F, 160, argb(0.22F, 0.75F, 0.7F, 1.0F)));
        poseStack.popPose();
    }

    // ---------------------------------------------------------------------------------------------
    // The dome
    // ---------------------------------------------------------------------------------------------

    private static void build() {
        positions = new float[(LAT + 1) * (LON + 1) * 3];
        colors = new int[(LAT + 1) * (LON + 1)];
        for (int i = 0; i <= LAT; i++) {
            float phi = Mth.PI * i / LAT;               // 0 = straight up, PI = straight down
            for (int j = 0; j <= LON; j++) {
                float theta = Mth.TWO_PI * (j % LON) / LON;
                float x = Mth.sin(phi) * Mth.cos(theta);
                float y = Mth.cos(phi);
                float z = Mth.sin(phi) * Mth.sin(theta);
                int k = i * (LON + 1) + j;
                positions[k * 3] = x;
                positions[k * 3 + 1] = y;
                positions[k * 3 + 2] = z;
                colors[k] = skyColor(x, y, z);
            }
        }
    }

    private static int skyColor(float x, float y, float z) {
        float[] c = new float[3];
        // Base: indigo at the horizon, near-black at the zenith, a deep sea-teal far below.
        if (y >= 0) {
            mix(c, HORIZON, ZENITH, (float) Math.pow(y, 0.55));
        } else {
            mix(c, HORIZON, NADIR, (float) Math.pow(-y, 0.7));
        }

        // Violet nebula banks.
        float n = fbm(x * 1.6F + 3.1F, y * 1.6F, z * 1.6F - 1.7F);
        float nebula = smooth(0.42F, 0.78F, n);
        blend(c, NEBULA, nebula * 0.75F);
        blend(c, NEBULA_HOT, smooth(0.66F, 0.9F, n) * 0.45F);

        // Teal wisps.
        float w = fbm(x * 1.8F - 5.0F, y * 1.8F + 2.0F, z * 1.8F + 4.0F);
        blend(c, WISP, smooth(0.58F, 0.84F, w) * 0.5F);

        // The astral river: a band of pale light along a tilted great circle, broken up by the nebula.
        float nx = 0.32F, ny = 0.82F, nz = 0.47F;
        float along = Math.abs(x * nx + y * ny + z * nz);
        float width = 0.06F + 0.09F * fbm(x * 2.2F + 7.0F, y * 2.2F, z * 2.2F - 3.0F);
        float river = (float) Math.exp(-(along / width) * (along / width));
        float breakup = smooth(0.3F, 0.75F, fbm(x * 2.5F, y * 2.5F + 9.0F, z * 2.5F));
        blend(c, RIVER, river * breakup * 0.7F);

        // Two distant astral bodies: soft glows with brighter cores.
        body(c, x, y, z, -0.55F, 0.45F, 0.70F, BODY_VIOLET, 0.13F);
        body(c, x, y, z, 0.62F, 0.25F, -0.74F, BODY_TEAL, 0.09F);

        return argb(1.0F, c[0], c[1], c[2]);
    }

    private static void body(float[] c, float x, float y, float z, float bx, float by, float bz, float[] color, float size) {
        float len = Mth.sqrt(bx * bx + by * by + bz * bz);
        float dot = (x * bx + y * by + z * bz) / len;
        float angle = (float) Math.acos(Mth.clamp(dot, -1.0F, 1.0F));
        float halo = (float) Math.exp(-(angle / (size * 3.0F)) * (angle / (size * 3.0F)));
        float core = (float) Math.exp(-(angle / size) * (angle / size));
        blend(c, color, halo * 0.35F + core * 0.75F);
    }

    private static void emitDome(PoseStack.Pose pose, VertexConsumer buffer, float radius) {
        for (int i = 0; i < LAT; i++) {
            for (int j = 0; j < LON; j++) {
                int a = i * (LON + 1) + j;
                int b = a + 1;
                int d = a + LON + 1;
                int e = d + 1;
                vertex(pose, buffer, a, radius);
                vertex(pose, buffer, b, radius);
                vertex(pose, buffer, e, radius);
                vertex(pose, buffer, d, radius);
                vertex(pose, buffer, d, radius);
                vertex(pose, buffer, e, radius);
                vertex(pose, buffer, b, radius);
                vertex(pose, buffer, a, radius);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int k, float radius) {
        buffer.addVertex(pose, positions[k * 3] * radius, positions[k * 3 + 1] * radius, positions[k * 3 + 2] * radius)
                .setColor(colors[k]);
    }

    // ---------------------------------------------------------------------------------------------
    // The sigil overhead
    // ---------------------------------------------------------------------------------------------

    private static void emitSigil(PoseStack.Pose pose, VertexConsumer buffer, float radius, float seconds) {
        float h = radius * 0.62F;
        float r = radius * 0.34F;
        float pulse = 0.75F + 0.25F * Mth.sin(seconds * 0.6F);
        int teal = argb(0.42F * pulse, 0.55F, 1.0F, 0.94F);
        int lavender = argb(0.3F * pulse, 0.82F, 0.72F, 1.0F);
        int faint = argb(0.18F * pulse, 0.7F, 0.85F, 1.0F);

        ring(pose, buffer, h, r, r * 0.022F, 128, teal);
        ring(pose, buffer, h, r * 0.9F, r * 0.01F, 128, lavender);
        ring(pose, buffer, h, r * 0.42F, r * 0.014F, 96, teal);

        // Twelve ticks between the outer rings.
        for (int t = 0; t < 12; t++) {
            float a = Mth.TWO_PI * t / 12;
            float len = t % 3 == 0 ? 0.16F : 0.08F;
            flatLine(pose, buffer, h, Mth.cos(a) * r * 0.9F, Mth.sin(a) * r * 0.9F,
                    Mth.cos(a) * r * (0.9F - len), Mth.sin(a) * r * (0.9F - len), r * 0.012F, teal);
        }
        // Two interlaced triangles.
        for (int tri = 0; tri < 2; tri++) {
            float offset = tri * Mth.PI / 3.0F + Mth.PI / 2.0F;
            for (int s = 0; s < 3; s++) {
                float a0 = offset + Mth.TWO_PI * s / 3;
                float a1 = offset + Mth.TWO_PI * (s + 1) / 3;
                flatLine(pose, buffer, h, Mth.cos(a0) * r * 0.86F, Mth.sin(a0) * r * 0.86F,
                        Mth.cos(a1) * r * 0.86F, Mth.sin(a1) * r * 0.86F, r * 0.008F, tri == 0 ? lavender : faint);
            }
        }
    }

    /** A flat ring in the horizontal plane at height {@code y}. */
    private static void ring(PoseStack.Pose pose, VertexConsumer buffer, float y, float radius, float width, int segments, int color) {
        float inner = radius - width / 2;
        float outer = radius + width / 2;
        for (int s = 0; s < segments; s++) {
            float a0 = Mth.TWO_PI * s / segments;
            float a1 = Mth.TWO_PI * (s + 1) / segments;
            quad(pose, buffer,
                    Mth.cos(a0) * inner, y, Mth.sin(a0) * inner,
                    Mth.cos(a0) * outer, y, Mth.sin(a0) * outer,
                    Mth.cos(a1) * outer, y, Mth.sin(a1) * outer,
                    Mth.cos(a1) * inner, y, Mth.sin(a1) * inner, color);
        }
    }

    private static void flatLine(PoseStack.Pose pose, VertexConsumer buffer, float y, float x0, float z0, float x1, float z1,
                                 float width, int color) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float len = Mth.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-4F) {
            return;
        }
        float px = -dz / len * width / 2;
        float pz = dx / len * width / 2;
        quad(pose, buffer, x0 - px, y, z0 - pz, x1 - px, y, z1 - pz, x1 + px, y, z1 + pz, x0 + px, y, z0 + pz, color);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3, int color) {
        buffer.addVertex(pose, x0, y0, z0).setColor(color);
        buffer.addVertex(pose, x1, y1, z1).setColor(color);
        buffer.addVertex(pose, x2, y2, z2).setColor(color);
        buffer.addVertex(pose, x3, y3, z3).setColor(color);
        buffer.addVertex(pose, x3, y3, z3).setColor(color);
        buffer.addVertex(pose, x2, y2, z2).setColor(color);
        buffer.addVertex(pose, x1, y1, z1).setColor(color);
        buffer.addVertex(pose, x0, y0, z0).setColor(color);
    }

    // ---------------------------------------------------------------------------------------------
    // Colour and noise helpers
    // ---------------------------------------------------------------------------------------------

    private static float[] rgb(int hex) {
        return new float[]{((hex >> 16) & 0xFF) / 255.0F, ((hex >> 8) & 0xFF) / 255.0F, (hex & 0xFF) / 255.0F};
    }

    private static void mix(float[] out, float[] a, float[] b, float t) {
        for (int i = 0; i < 3; i++) {
            out[i] = a[i] + (b[i] - a[i]) * t;
        }
    }

    private static void blend(float[] c, float[] target, float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        for (int i = 0; i < 3; i++) {
            c[i] = c[i] + (target[i] - c[i]) * t;
        }
    }

    private static float smooth(float e0, float e1, float x) {
        float t = Mth.clamp((x - e0) / (e1 - e0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static int argb(float a, float r, float g, float b) {
        return (Mth.clamp(Math.round(a * 255.0F), 0, 255) << 24)
                | (Mth.clamp(Math.round(r * 255.0F), 0, 255) << 16)
                | (Mth.clamp(Math.round(g * 255.0F), 0, 255) << 8)
                | Mth.clamp(Math.round(b * 255.0F), 0, 255);
    }

    private static float fbm(float x, float y, float z) {
        float total = 0.0F;
        float amplitude = 0.5F;
        for (int o = 0; o < 4; o++) {
            total += noise(x, y, z) * amplitude;
            x *= 2.03F;
            y *= 2.03F;
            z *= 2.03F;
            amplitude *= 0.5F;
        }
        return total / 0.9375F;
    }

    private static float noise(float x, float y, float z) {
        int xi = Mth.floor(x);
        int yi = Mth.floor(y);
        int zi = Mth.floor(z);
        float xf = x - xi;
        float yf = y - yi;
        float zf = z - zi;
        float u = xf * xf * (3 - 2 * xf);
        float v = yf * yf * (3 - 2 * yf);
        float w = zf * zf * (3 - 2 * zf);
        float x00 = Mth.lerp(u, hash(xi, yi, zi), hash(xi + 1, yi, zi));
        float x10 = Mth.lerp(u, hash(xi, yi + 1, zi), hash(xi + 1, yi + 1, zi));
        float x01 = Mth.lerp(u, hash(xi, yi, zi + 1), hash(xi + 1, yi, zi + 1));
        float x11 = Mth.lerp(u, hash(xi, yi + 1, zi + 1), hash(xi + 1, yi + 1, zi + 1));
        return Mth.lerp(w, Mth.lerp(v, x00, x10), Mth.lerp(v, x01, x11));
    }

    private static float hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (float) 0xFFFFFF;
    }
}
