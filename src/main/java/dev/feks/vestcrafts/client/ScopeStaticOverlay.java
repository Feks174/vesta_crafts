package dev.feks.vestcrafts.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.feks.vestcrafts.TooCloseWatcher;
import dev.feks.vestcrafts.VestCrafts;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;


/**
 * Draws the full-screen TV-static "signal loss" overlay in raw framebuffer
 * space, on top of everything. There are two entry points per frame, guarded
 * against double drawing by a frame stamp:
 * - TooCloseOverlay at RenderGuiEvent.Post (primary: after all GUI layers,
 *   so it covers the scope mask and the FCS HUD), and
 * - VestGameRendererMixin at the tail of GameRenderer#render (backup, e.g.
 *   when a screen is open or another mod swallowed the GUI event).
 *
 * IMPORTANT: the raw path must use a symmetric ortho projection
 * (-near .. +far) so that geometry at z = 0 is inside the clip range. With
 * the vanilla GUI projection (near 1000 / far 21000) z = 0 maps to NDC z of
 * -1.1 and every vertex is silently clipped - the overlay would draw
 * nothing without any error (this was the 1.3.4 regression).
 */
public final class ScopeStaticOverlay {

    private static final ResourceLocation[] NOISE = new ResourceLocation[]{
            ResourceLocation.fromNamespaceAndPath(VestCrafts.MODID, "textures/gui/static_noise_0.png"),
            ResourceLocation.fromNamespaceAndPath(VestCrafts.MODID, "textures/gui/static_noise_1.png"),
            ResourceLocation.fromNamespaceAndPath(VestCrafts.MODID, "textures/gui/static_noise_2.png"),
            ResourceLocation.fromNamespaceAndPath(VestCrafts.MODID, "textures/gui/static_noise_3.png")
    };

    private static final int TILE = 64;
    private static final float NOISE_ALPHA = 0.92f;

    /** Incremented by VestGameRendererMixin at the head of GameRenderer#render. */
    public static volatile int gameRendererFrameId;
    /** Stamp of the frame in which the overlay was last actually drawn. */
    private static volatile int drawnFrameStamp = -1;
    private static boolean drewOnce;

    private ScopeStaticOverlay() {
    }

    /** The GUI event handler calls this after a successful draw so the tail hook skips the frame. */
    public static void markDrawnThisFrame() {
        drawnFrameStamp = gameRendererFrameId;
    }

    public static boolean wasDrawnThisFrame() {
        return drawnFrameStamp == gameRendererFrameId;
    }

    /**
     * Raw framebuffer-space draw. Called from the GameRenderer tail hook only
     * when the GUI path did not draw this frame.
     */
    public static void drawOverlay() {
        if (!TooCloseWatcher.isTooClose()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.font == null) {
            return;
        }
        var window = mc.getWindow();
        int width = window.getWidth();
        int height = window.getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }

        int frame = (int) ((System.currentTimeMillis() / 80L) % (long) NOISE.length);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();

        Matrix4fStack viewStack = RenderSystem.getModelViewStack();
        viewStack.pushMatrix();
        viewStack.identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0.0f, width, height, 0.0f, -1000.0f, 1000.0f),
                VertexSorting.ORTHOGRAPHIC_Z);

        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, NOISE[frame]);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        BufferBuilder buffer = Tesselator.getInstance()
                .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (int y = 0; y < height; y += TILE) {
            int th = Math.min(TILE, height - y);
            for (int x = 0; x < width; x += TILE) {
                int tw = Math.min(TILE, width - x);
                float u = tw / (float) TILE;
                float v = th / (float) TILE;
                buffer.addVertex(x, y, 0.0f).setUv(0.0f, 0.0f).setColor(1.0f, 1.0f, 1.0f, NOISE_ALPHA);
                buffer.addVertex(x, y + th, 0.0f).setUv(0.0f, v).setColor(1.0f, 1.0f, 1.0f, NOISE_ALPHA);
                buffer.addVertex(x + tw, y + th, 0.0f).setUv(u, v).setColor(1.0f, 1.0f, 1.0f, NOISE_ALPHA);
                buffer.addVertex(x + tw, y, 0.0f).setUv(u, 0.0f).setColor(1.0f, 1.0f, 1.0f, NOISE_ALPHA);
            }
        }
        MeshData mesh = buffer.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }

        drawWarningText(mc, width, height);

        viewStack.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableDepthTest();

        markDrawnThisFrame();
        if (!drewOnce) {
            drewOnce = true;
            VestCrafts.LOGGER.info("[VestCrafts] static overlay drawn via framebuffer path ({}x{})", width, height);
        }
    }

    private static void drawWarningText(Minecraft mc, int width, int height) {
        float pulse = 0.85f + 0.15f * Mth.sin((System.currentTimeMillis() % 1000L) / 1000.0f * (float) Math.PI * 2.0f);
        float guiScale = (float) mc.getWindow().getGuiScale();
        float scale = 2.0f * pulse * guiScale;
        Component msg = Component.translatable("message.vestcrafts.too_close").withStyle(ChatFormatting.RED);
        Font font = mc.font;
        float textWidth = font.width(msg) * scale;

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Matrix4f mat = new Matrix4f()
                .translate(width / 2.0f - textWidth / 2.0f, height / 2.0f - 8.0f * scale, 0.0f)
                .scale(scale, scale, 1.0f);
        font.drawInBatch(msg, 0.0f, 0.0f, 0xFFFF3232, false, mat, buffers, Font.DisplayMode.NORMAL,
                0, 0xF000F0);
        buffers.endBatch();
    }
}
