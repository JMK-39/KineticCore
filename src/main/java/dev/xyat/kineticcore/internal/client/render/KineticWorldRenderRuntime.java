package dev.xyat.kineticcore.internal.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.xyat.kineticcore.api.client.gui.render.KineticGraphics;
import dev.xyat.kineticcore.internal.client.gui.render.GuiGraphicsAdapter;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
//? if >=1.20.5
/*import org.joml.Matrix4fStack;*/
//? if >=1.21
/*import com.mojang.blaze3d.vertex.ByteBufferBuilder;*/

/** Internal Minecraft rendering bridge used by the public Kinetic world-render API. */
public final class KineticWorldRenderRuntime {
    private static final double CHUNK_CAGE_THICKNESS = 0.04D;
    private static final RenderType THICK_WORLD_LINES =
            //? if >=26.1 {
            /*net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads();
            *///?} else {
            ThickWorldLineType.createType();
            //?}
    /** Lines that ignore depth, for the parts of a box hidden behind blocks. */
    //? if >=26.1 {
    /*private static final com.mojang.blaze3d.pipeline.RenderPipeline SEE_THROUGH_LINES_PIPELINE = com.mojang.blaze3d.pipeline.RenderPipeline
            .builder(net.minecraft.client.renderer.RenderPipelines.LINES_SNIPPET)
            .withLocation(net.minecraft.resources.Identifier.fromNamespaceAndPath("kineticcore", "pipeline/lines_see_through"))
            .withColorTargetState(new com.mojang.blaze3d.pipeline.ColorTargetState(com.mojang.blaze3d.pipeline.BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new com.mojang.blaze3d.pipeline.DepthStencilState(com.mojang.blaze3d.platform.CompareOp.ALWAYS_PASS, false))
            .build();
    private static final RenderType SEE_THROUGH_LINES = RenderType.create("kinetic_lines_see_through",
            net.minecraft.client.renderer.rendertype.RenderSetup.builder(SEE_THROUGH_LINES_PIPELINE)
                    .setLayeringTransform(net.minecraft.client.renderer.rendertype.LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                    .setOutputTarget(net.minecraft.client.renderer.rendertype.OutputTarget.ITEM_ENTITY_TARGET)
                    .createRenderSetup());
    *///?} else {
    private static final RenderType SEE_THROUGH_LINES = ThickWorldLineType.createSeeThroughLinesType();

    /** Lines that ignore depth, also for structure previews. */
    public static RenderType seeThroughLines() {
        return SEE_THROUGH_LINES;
    }
    //?}
    /**
     * Additive glow quads: lightning blending, no culling, depth-tested without writing depth. 26.1's lightning type
     * writes depth (overlapping glows would cut each other off), so there it is the dragon-ray type: the same blending
     * without depth writes, taking triangles and culling back faces.
     */
    private static final RenderType GLOW =
            //? if >=26.1 {
            /*net.minecraft.client.renderer.rendertype.RenderTypes.dragonRays();
            *///?} else {
            ThickWorldLineType.createGlowType();
            //?}
    private static final RenderType BLOCK_ATLAS =
            //? if >=26.1 {
            /*net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucentEmissive(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS, false);
            *///?} else {
            RenderType.entityTranslucentEmissive(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS, false);
            //?}
    /** Tinted quads: ordinary alpha blending, no culling, depth-tested without writing depth. */
    private static final RenderType TINT =
            //? if >=26.1 {
            /*net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads();
            *///?} else {
            ThickWorldLineType.createTintType();
            //?}
    //? if >=1.21 {
    /*// Reused by every screen overlay; it grows to the largest overlay drawn so far.
    private static final ByteBufferBuilder OVERLAY_BUFFER = new ByteBufferBuilder(256);
    *///?}
    /**
     * Kinetic's own immediate source for glow and tint batches: closing a batch draws it at once, so a tint batch closed
     * before a glow batch is always under it. Some mods wrap the level renderer's source, defer its draws and replay them
     * by type, which put the glow under the tint.
     */
    private static final MultiBufferSource.BufferSource EFFECTS =
            //? if >=1.21 {
            /*MultiBufferSource.immediate(new ByteBufferBuilder(4096));
            *///?} else {
            MultiBufferSource.immediate(new com.mojang.blaze3d.vertex.BufferBuilder(4096));
            //?}

    //? if <26.1 {
    /**
     * The camera's view rotation for this frame (model view times stage pose), recorded after entities, where every
     * version sets it up the same way vanilla draws entities. Later stages disagree: on 1.20.1 weather leaves the
     * rotation both in the pose and in the model view, on 1.21.1 only in the model view.
     */
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f IDENTITY = new Matrix4f();
    private static boolean viewRecorded;
    //?}

    private KineticWorldRenderRuntime() {
    }

    private static boolean viewCaptureInstalled;

    /** Records the frame's view rotation after entities and forgets it when the level is done (installed once). */
    public static void installViewCapture() {
        if (viewCaptureInstalled) return;
        viewCaptureInstalled = true;
        //? if <26.1 {
        dev.xyat.kineticcore.api.client.event.KineticClientEvents.onLevelRender(
                dev.xyat.kineticcore.api.client.event.KineticClientEvents.LevelRenderStage.AFTER_ENTITIES, context -> {
                    VIEW.set(RenderSystem.getModelViewMatrix()).mul(context.poseStack().last().pose());
                    viewRecorded = true;
                });
        dev.xyat.kineticcore.api.client.event.KineticClientEvents.onLevelRender(
                dev.xyat.kineticcore.api.client.event.KineticClientEvents.LevelRenderStage.AFTER_LEVEL, context -> viewRecorded = false);
        //?}
    }

    /**
     * Switches to a GUI-scaled orthographic projection with an identity model view, blending on and depth testing off,
     * and returns a graphics surface drawing into a fresh immediate buffer.
     */
    public static KineticGraphics beginScreenOverlay(int width, int height) {
        //? if >=26.1 {
        /*throw new UnsupportedOperationException(
                "Screen overlays during level rendering are not available on Minecraft 26.1; draw through the HUD render events instead");
        *///?} else {
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, width, height, 0, -1000, 1000), RenderSystem.getVertexSorting());
        //? if >=1.20.5 {
        /*Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.identity();
        *///?} else {
        PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity();
        //?}
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        //? if >=1.21 {
        /*MultiBufferSource.BufferSource bufferSource = MultiBufferSource.immediate(OVERLAY_BUFFER);
        *///?} else {
        MultiBufferSource.BufferSource bufferSource = MultiBufferSource.immediate(Tesselator.getInstance().getBuilder());
        //?}
        return GuiGraphicsAdapter.wrap(new GuiGraphics(Minecraft.getInstance(), bufferSource));
        //?}
    }

    /** Flushes a surface from {@link #beginScreenOverlay(int, int)} and restores the world render state. */
    public static void endScreenOverlay(KineticGraphics graphics) {
        //? if <26.1 {
        GuiGraphicsAdapter.unwrap(graphics).flush();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        //? if >=1.20.5 {
        /*RenderSystem.getModelViewStack().popMatrix();
        *///?} else {
        RenderSystem.getModelViewStack().popPose();
        //?}
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
        //?}
    }

    public static Vec3 cameraPosition(Camera camera) {
        return camera.getPosition();
    }

    public static float cameraYaw(Camera camera) {
        //? if >=26.1 {
        /*return camera.yRot();
        *///?} else {
        return camera.getYRot();
        //?}
    }

    public static float cameraPitch(Camera camera) {
        //? if >=26.1 {
        /*return camera.xRot();
        *///?} else {
        return camera.getXRot();
        //?}
    }

    /** Adds one glow (additive) or tint (alpha-blended) quad with a colour per corner; points are world positions. */
    public static void glowQuad(PoseStack poseStack, Vec3 cameraPosition, boolean additive,
                                Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argbA, int argbB, int argbC, int argbD) {
        if (poseStack == null) {
            return;
        }
        VertexConsumer consumer = EFFECTS.getBuffer(additive ? GLOW : TINT);
        //? if >=26.1 {
        /*Matrix4f pose = poseStack.last().pose();
        *///?} else {
        // Camera-relative positions only: the view rotation is applied once, as the model view, when the batch draws.
        Matrix4f pose = viewRecorded ? IDENTITY : poseStack.last().pose();
        //?}
        //? if >=26.1 {
        /*if (additive) {
            // Triangles with back faces culled: both halves of the quad in both windings.
            glowVertex(consumer, pose, cameraPosition, a, argbA);
            glowVertex(consumer, pose, cameraPosition, b, argbB);
            glowVertex(consumer, pose, cameraPosition, c, argbC);
            glowVertex(consumer, pose, cameraPosition, a, argbA);
            glowVertex(consumer, pose, cameraPosition, c, argbC);
            glowVertex(consumer, pose, cameraPosition, d, argbD);
            glowVertex(consumer, pose, cameraPosition, c, argbC);
            glowVertex(consumer, pose, cameraPosition, b, argbB);
            glowVertex(consumer, pose, cameraPosition, a, argbA);
            glowVertex(consumer, pose, cameraPosition, d, argbD);
            glowVertex(consumer, pose, cameraPosition, c, argbC);
            glowVertex(consumer, pose, cameraPosition, a, argbA);
            return;
        }
        *///?}
        glowVertex(consumer, pose, cameraPosition, a, argbA);
        glowVertex(consumer, pose, cameraPosition, b, argbB);
        glowVertex(consumer, pose, cameraPosition, c, argbC);
        glowVertex(consumer, pose, cameraPosition, d, argbD);
    }

    public static void blockAtlasQuad(PoseStack poseStack, double x, double y, double z, float width, float height,
                                      float depth, float[] vertices, int argb) {
        VertexConsumer consumer = EFFECTS.getBuffer(BLOCK_ATLAS);
        //? if >=26.1 {
        /*Matrix4f pose = poseStack.last().pose();
        *///?} else {
        Matrix4f pose = viewRecorded ? IDENTITY : poseStack.last().pose();
        //?}
        for (int i = 0; i < vertices.length; i += 5) {
            float vx = (float)(x + width * vertices[i]);
            float vy = (float)(y + height * vertices[i + 1]);
            float vz = (float)(z + depth * vertices[i + 2]);
            //? if >=1.21 {
            /*consumer.addVertex(pose, vx, vy, vz).setColor(argb).setUv(vertices[i + 3], vertices[i + 4])
                    .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(15728880)
                    .setNormal(0, 1, 0);
            *///?} else {
            consumer.vertex(pose, vx, vy, vz).color(argb >>> 16 & 255, argb >>> 8 & 255, argb & 255, argb >>> 24)
                    .uv(vertices[i + 3], vertices[i + 4]).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                    .uv2(15728880).normal(0, 1, 0).endVertex();
            //?}
        }
    }

    public static void endBlockAtlasBatch(Matrix4f projection) {
        endEffectBatch(BLOCK_ATLAS, projection);
    }

    private static void glowVertex(VertexConsumer consumer, Matrix4f pose, Vec3 camera, Vec3 point, int argb) {
        float x = (float) (point.x - camera.x);
        float y = (float) (point.y - camera.y);
        float z = (float) (point.z - camera.z);
        float alpha = ((argb >>> 24) & 0xFF) / 255.0F;
        float red = ((argb >>> 16) & 0xFF) / 255.0F;
        float green = ((argb >>> 8) & 0xFF) / 255.0F;
        float blue = (argb & 0xFF) / 255.0F;
        //? if >=1.21 {
        /*consumer.addVertex(pose, x, y, z).setColor(red, green, blue, alpha);
        *///?} else {
        consumer.vertex(pose, x, y, z).color(red, green, blue, alpha).endVertex();
        //?}
    }

    /**
     * Draws the quads of one public glow or tint batch now, with the frame's recorded view rotation as the model view
     * (the quads are camera-relative), so the effects sit on what they belong to at every stage. Before entities, or if
     * no rotation was recorded, the quads carry the stage's pose and draw under the game's model view as it is. The
     * stage's own projection is set as well.
     */
    public static void endGlowBatch(boolean additive, Matrix4f projection) {
        endEffectBatch(additive ? GLOW : TINT, projection);
    }

    private static void endEffectBatch(RenderType layer, Matrix4f projection) {
        //? if >=26.1 {
        /*EFFECTS.endBatch(layer);
        *///?} else {
        //? if >=1.20.5 {
        /*Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        if (viewRecorded) modelView.set(VIEW);
        *///?} else {
        PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        if (viewRecorded) {
            modelView.setIdentity();
            modelView.last().pose().set(VIEW);
        }
        //?}
        RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        if (projection != null) RenderSystem.setProjectionMatrix(projection, RenderSystem.getVertexSorting());
        try {
            EFFECTS.endBatch(layer);
        } finally {
            RenderSystem.restoreProjectionMatrix();
            //? if >=1.20.5 {
            /*modelView.popMatrix();
            *///?} else {
            modelView.popPose();
            //?}
            RenderSystem.applyModelViewMatrix();
        }
        //?}
    }

    /** Draws one camera-relative line box into the shared line buffer. */
    public static void lineBox(
            PoseStack poseStack,
            Camera camera,
            MultiBufferSource.BufferSource bufferSource,
            AABB worldBox,
            int argb
    ) {
        if (poseStack == null || camera == null || bufferSource == null || worldBox == null) {
            return;
        }
        //? if >=26.1 {
        /*Vec3 cameraPosition = camera.position();
        net.minecraft.client.renderer.ShapeRenderer.renderShape(poseStack,
                bufferSource.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.lines()),
                net.minecraft.world.phys.shapes.Shapes.create(worldBox),
                -cameraPosition.x, -cameraPosition.y, -cameraPosition.z, argb, 1.0F);
        *///?} else {
        Vec3 cameraPosition = camera.getPosition();
        AABB relativeBox = worldBox.move(-cameraPosition.x, -cameraPosition.y, -cameraPosition.z);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.lines());
        float alpha = ((argb >>> 24) & 0xFF) / 255.0F;
        float red = ((argb >>> 16) & 0xFF) / 255.0F;
        float green = ((argb >>> 8) & 0xFF) / 255.0F;
        float blue = (argb & 0xFF) / 255.0F;
        LevelRenderer.renderLineBox(poseStack, consumer, relativeBox, red, green, blue, alpha);
        //?}
    }

    /** Draws one camera-relative line box that is not hidden by blocks, into its own line buffer. */
    public static void lineBoxSeeThrough(
            PoseStack poseStack,
            Camera camera,
            MultiBufferSource.BufferSource bufferSource,
            AABB worldBox,
            int argb
    ) {
        if (poseStack == null || camera == null || bufferSource == null || worldBox == null) {
            return;
        }
        //? if >=26.1 {
        /*Vec3 cameraPosition = camera.position();
        net.minecraft.client.renderer.ShapeRenderer.renderShape(poseStack, bufferSource.getBuffer(SEE_THROUGH_LINES),
                net.minecraft.world.phys.shapes.Shapes.create(worldBox),
                -cameraPosition.x, -cameraPosition.y, -cameraPosition.z, argb, 1.0F);
        *///?} else {
        Vec3 cameraPosition = camera.getPosition();
        AABB relativeBox = worldBox.move(-cameraPosition.x, -cameraPosition.y, -cameraPosition.z);
        LevelRenderer.renderLineBox(poseStack, bufferSource.getBuffer(SEE_THROUGH_LINES), relativeBox,
                ((argb >>> 16) & 0xFF) / 255.0F, ((argb >>> 8) & 0xFF) / 255.0F, (argb & 0xFF) / 255.0F, ((argb >>> 24) & 0xFF) / 255.0F);
        //?}
    }

    /** Draws one camera-relative chunk cage with internal 16-block grid lines. */
    public static void chunkCage(
            PoseStack poseStack,
            Camera camera,
            MultiBufferSource.BufferSource bufferSource,
            ChunkPos center,
            int radius,
            double minY,
            double maxY,
            int argb
    ) {
        if (poseStack == null || camera == null || bufferSource == null || center == null || radius < 0) {
            return;
        }

        double lowY = Math.min(minY, maxY);
        double highY = Math.max(minY, maxY);
        int minChunkX = center.x - radius;
        int maxChunkX = center.x + radius;
        int minChunkZ = center.z - radius;
        int maxChunkZ = center.z + radius;
        double minX = minChunkX * 16.0D;
        double maxX = (maxChunkX + 1) * 16.0D;
        double minZ = minChunkZ * 16.0D;
        double maxZ = (maxChunkZ + 1) * 16.0D;

        float alpha = ((argb >>> 24) & 0xFF) / 255.0F;
        float red = ((argb >>> 16) & 0xFF) / 255.0F;
        float green = ((argb >>> 8) & 0xFF) / 255.0F;
        float blue = (argb & 0xFF) / 255.0F;

        Vec3 cameraPosition = camera.getPosition();
        VertexConsumer consumer = bufferSource.getBuffer(THICK_WORLD_LINES);
        poseStack.pushPose();
        poseStack.translate(-cameraPosition.x, -cameraPosition.y, -cameraPosition.z);
        Matrix4f matrix = poseStack.last().pose();

        drawSolidLine(consumer, matrix, minX, lowY, minZ, maxX, lowY, minZ, red, green, blue, alpha);
        drawSolidLine(consumer, matrix, minX, highY, minZ, maxX, highY, minZ, red, green, blue, alpha);
        drawSolidLine(consumer, matrix, minX, lowY, maxZ, maxX, lowY, maxZ, red, green, blue, alpha);
        drawSolidLine(consumer, matrix, minX, highY, maxZ, maxX, highY, maxZ, red, green, blue, alpha);

        drawSolidLine(consumer, matrix, minX, lowY, minZ, minX, lowY, maxZ, red, green, blue, alpha);
        drawSolidLine(consumer, matrix, minX, highY, minZ, minX, highY, maxZ, red, green, blue, alpha);
        drawSolidLine(consumer, matrix, maxX, lowY, minZ, maxX, lowY, maxZ, red, green, blue, alpha);
        drawSolidLine(consumer, matrix, maxX, highY, minZ, maxX, highY, maxZ, red, green, blue, alpha);

        drawSolidLine(consumer, matrix, minX, lowY, minZ, minX, highY, minZ, red, green, blue, alpha);
        drawSolidLine(consumer, matrix, maxX, lowY, minZ, maxX, highY, minZ, red, green, blue, alpha);
        drawSolidLine(consumer, matrix, minX, lowY, maxZ, minX, highY, maxZ, red, green, blue, alpha);
        drawSolidLine(consumer, matrix, maxX, lowY, maxZ, maxX, highY, maxZ, red, green, blue, alpha);

        for (double x = minX + 16.0D; x < maxX; x += 16.0D) {
            drawSolidLine(consumer, matrix, x, lowY, minZ, x, highY, minZ, red, green, blue, alpha);
            drawSolidLine(consumer, matrix, x, lowY, maxZ, x, highY, maxZ, red, green, blue, alpha);
        }
        for (double z = minZ + 16.0D; z < maxZ; z += 16.0D) {
            drawSolidLine(consumer, matrix, minX, lowY, z, minX, highY, z, red, green, blue, alpha);
            drawSolidLine(consumer, matrix, maxX, lowY, z, maxX, highY, z, red, green, blue, alpha);
        }

        poseStack.popPose();
    }

    /** Flushes all shared world-line render types after one public batch finishes. */
    public static void endLineBatch(MultiBufferSource.BufferSource bufferSource) {
        if (bufferSource != null) {
            // The faint see-through lines go first so the depth-tested ones draw over them where they are visible.
            bufferSource.endBatch(SEE_THROUGH_LINES);
            //? if >=26.1 {
            /*bufferSource.endBatch(net.minecraft.client.renderer.rendertype.RenderTypes.lines());
            *///?} else {
            bufferSource.endBatch(RenderType.lines());
            //?}
            bufferSource.endBatch(THICK_WORLD_LINES);
        }
    }

    private static void drawSolidLine(
            VertexConsumer consumer,
            Matrix4f pose,
            double x1,
            double y1,
            double z1,
            double x2,
            double y2,
            double z2,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        double tx = x1 == x2 ? CHUNK_CAGE_THICKNESS : 0.0D;
        double ty = y1 == y2 ? CHUNK_CAGE_THICKNESS : 0.0D;
        double tz = z1 == z2 ? CHUNK_CAGE_THICKNESS : 0.0D;
        double minX = Math.min(x1, x2) - tx;
        double maxX = Math.max(x1, x2) + tx;
        double minY = Math.min(y1, y2) - ty;
        double maxY = Math.max(y1, y2) + ty;
        double minZ = Math.min(z1, z2) - tz;
        double maxZ = Math.max(z1, z2) + tz;

        addQuad(consumer, pose, minX, minY, minZ, minX, maxY, minZ, minX, maxY, maxZ, minX, minY, maxZ, red, green, blue, alpha);
        addQuad(consumer, pose, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, maxX, minY, maxZ, red, green, blue, alpha);
        addQuad(consumer, pose, minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ, red, green, blue, alpha);
        addQuad(consumer, pose, minX, maxY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, minX, maxY, maxZ, red, green, blue, alpha);
        addQuad(consumer, pose, minX, minY, minZ, maxX, minY, minZ, maxX, maxY, minZ, minX, maxY, minZ, red, green, blue, alpha);
        addQuad(consumer, pose, minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ, red, green, blue, alpha);
    }

    private static void addQuad(
            VertexConsumer consumer,
            Matrix4f pose,
            double x1,
            double y1,
            double z1,
            double x2,
            double y2,
            double z2,
            double x3,
            double y3,
            double z3,
            double x4,
            double y4,
            double z4,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        //? if >=1.21 {
        /*consumer.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(red, green, blue, alpha);
        consumer.addVertex(pose, (float) x2, (float) y2, (float) z2).setColor(red, green, blue, alpha);
        consumer.addVertex(pose, (float) x3, (float) y3, (float) z3).setColor(red, green, blue, alpha);
        consumer.addVertex(pose, (float) x4, (float) y4, (float) z4).setColor(red, green, blue, alpha);
        *///?} else {
        consumer.vertex(pose, (float) x1, (float) y1, (float) z1).color(red, green, blue, alpha).endVertex();
        consumer.vertex(pose, (float) x2, (float) y2, (float) z2).color(red, green, blue, alpha).endVertex();
        consumer.vertex(pose, (float) x3, (float) y3, (float) z3).color(red, green, blue, alpha).endVertex();
        consumer.vertex(pose, (float) x4, (float) y4, (float) z4).color(red, green, blue, alpha).endVertex();
        //?}
    }

    //? if <26.1 {
    private static final class ThickWorldLineType extends RenderType {
        private ThickWorldLineType(
                String name,
                VertexFormat format,
                VertexFormat.Mode mode,
                int bufferSize,
                boolean affectsCrumbling,
                boolean sortOnUpload,
                Runnable setupState,
                Runnable clearState
        ) {
            super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
        }

        private static RenderType createGlowType() {
            return RenderType.create(
                    "kinetic_glow",
                    DefaultVertexFormat.POSITION_COLOR,
                    VertexFormat.Mode.QUADS,
                    2048,
                    false,
                    false,
                    RenderType.CompositeState.builder()
                            .setShaderState(POSITION_COLOR_SHADER)
                            .setTransparencyState(LIGHTNING_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setDepthTestState(LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(COLOR_WRITE)
                            .createCompositeState(false)
            );
        }

        private static RenderType createTintType() {
            return RenderType.create(
                    "kinetic_tint",
                    DefaultVertexFormat.POSITION_COLOR,
                    VertexFormat.Mode.QUADS,
                    2048,
                    false,
                    false,
                    RenderType.CompositeState.builder()
                            .setShaderState(POSITION_COLOR_SHADER)
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setDepthTestState(LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(COLOR_WRITE)
                            .createCompositeState(false)
            );
        }

        private static RenderType createSeeThroughLinesType() {
            return RenderType.create(
                    "kinetic_lines_see_through",
                    DefaultVertexFormat.POSITION_COLOR_NORMAL,
                    VertexFormat.Mode.LINES,
                    256,
                    false,
                    false,
                    RenderType.CompositeState.builder()
                            .setShaderState(RENDERTYPE_LINES_SHADER)
                            .setLineState(new LineStateShard(java.util.OptionalDouble.empty()))
                            .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setOutputState(ITEM_ENTITY_TARGET)
                            .setWriteMaskState(COLOR_WRITE)
                            .setCullState(NO_CULL)
                            .setDepthTestState(NO_DEPTH_TEST)
                            .createCompositeState(false)
            );
        }

        private static RenderType createType() {
            return RenderType.create(
                    "kinetic_thick_world_lines",
                    DefaultVertexFormat.POSITION_COLOR,
                    VertexFormat.Mode.QUADS,
                    256,
                    false,
                    false,
                    RenderType.CompositeState.builder()
                            .setShaderState(POSITION_COLOR_SHADER)
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setDepthTestState(LEQUAL_DEPTH_TEST)
                            .setWriteMaskState(COLOR_DEPTH_WRITE)
                            .createCompositeState(false)
            );
        }
    }
    //?}
}
