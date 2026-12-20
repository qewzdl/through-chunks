package dev.qewzdl.throughchunks.rendering;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import dev.qewzdl.throughchunks.chunk.ChunkBounds;
import dev.qewzdl.throughchunks.config.ClientConfig;
import java.util.function.Supplier;
import java.util.function.DoubleSupplier;

public final class ChunkBorderRenderer {
    private record Frame(ChunkBounds chunk, ClientConfig config, double opacity) {}
    private static final RenderStateDataKey<Frame> BOUNDS = RenderStateDataKey.create(() -> "throughchunks:bounds");
    private static final int RANGE = 48;
    private static final float INSET = 0.002f;
    private static final float LINE = 0.018f;

    private ChunkBorderRenderer() {}

    public static void register(Supplier<ClientConfig> settings, Supplier<ChunkBounds> bounds, DoubleSupplier fade) {
        LevelExtractionEvents.END_EXTRACTION.register(ctx -> {
            var config = settings.get();
            var chunk = config.showChunkBorder() ? bounds.get() : null;
            ctx.levelState().setData(BOUNDS, chunk == null ? null : new Frame(chunk, config, config.borderOpacity() * fade.getAsDouble()));
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> {
            var state = ctx.levelState();
            var frame = state.getData(BOUNDS);
            if (frame == null || frame.opacity <= 0) return;
            var config = frame.config;
            int rgb = Integer.parseInt(config.borderColor().substring(1), 16);
            Vec3 camera = state.cameraRenderState.pos;
            double phase = config.animateBorder() ? (state.gameTime % 200 + state.worldPartialTicks) * Math.PI / 100 : 0;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.debugQuads(), (pose, vertices) -> {
                float base = (float) (Math.floor(camera.y) - camera.y);
                var grid = new Grid(pose, vertices, rgb, frame.opacity, phase, base);
                float x = (float) (frame.chunk.minX() - camera.x);
                float z = (float) (frame.chunk.minZ() - camera.z);
                grid.wall(x, z + INSET, false);
                grid.wall(x, z + ChunkBounds.SIZE - INSET, false);
                grid.wall(z, x + INSET, true);
                grid.wall(z, x + ChunkBounds.SIZE - INSET, true);
            });
        });
    }

    private record Grid(PoseStack.Pose pose, VertexConsumer vertices, int rgb, double opacity, double phase, float base) {
        void wall(float start, float plane, boolean alongZ) {
            double alpha = opacity * (0.4 + 0.6 * Math.exp(-Math.abs(plane) / 3));
            int tint = color(alpha * (0.19 + 0.03 * Math.cos(phase)));
            int grid = color(alpha);
            quad(start, start + ChunkBounds.SIZE, base - RANGE, base + RANGE, plane, alongZ, tint);
            for (int i = 0; i <= ChunkBounds.SIZE; i++) {
                quad(start + i - LINE, start + i + LINE, base - RANGE, base + RANGE, plane, alongZ, grid);
            }
            for (int i = -RANGE; i < RANGE; i++) {
                double wave = 0.8 + 0.2 * Math.sin(i * 0.45 - phase);
                quad(start, start + ChunkBounds.SIZE, base + i - LINE, base + i + LINE, plane, alongZ, color(alpha * wave));
            }
        }

        int color(double alpha) { return ((int) Math.round(255 * alpha) << 24) | rgb; }

        void quad(float left, float right, float bottom, float top, float plane, boolean alongZ, int color) {
            vertex(left, bottom, plane, alongZ, color);
            vertex(right, bottom, plane, alongZ, color);
            vertex(right, top, plane, alongZ, color);
            vertex(left, top, plane, alongZ, color);
        }

        void vertex(float offset, float y, float plane, boolean alongZ, int color) {
            vertices.addVertex(pose, alongZ ? plane : offset, y, alongZ ? offset : plane).setColor(color);
        }
    }
}
