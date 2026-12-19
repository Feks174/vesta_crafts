package dev.feks.vestcrafts.client;

import net.minecraft.client.renderer.PostChain;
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

import java.lang.reflect.Field;

/**
 * Draws the full-screen TV-static "signal loss" overlay AFTER the Vestalihy
 * scope post-processing chain. The scope effect (shaders/post/lens.json) is
 * rendered by GameRenderer at the very end of the frame and covers the whole
 * screen with its vignette, hiding anything the GUI layer drew before it.
 * Rendering the static in the same late phase (tail of PostChain#render)
 * puts it on top of the scope picture, so the whole screen - scope circle
 * included - is covered by interference while the camera is too close to a
 * world block.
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

    private static volatile Field postEffectField;
    private static volatile Field chainNameField;

    private ScopeStaticOverlay() {
    }

    /**
     * True when the given post-processing chain belongs to Vestalihy
     * (scope lens, thermal, ...). The chain name is read reflectively so a
     * mapping change can never break mixin application.
     */
    public static boolean isVestalihyChain(PostChain chain) {
        try {
            String name = chainName(chain);
            return name != null && name.contains("vestalihy");
        } catch (Throwable t) {
            return false;
        }
    }

    private static String chainName(PostChain chain) throws Exception {
        Field nf = chainNameField;
        if (nf == null) {
            try {
                nf = PostChain.class.getDeclaredField("name");
            } catch (NoSuchFieldException e) {
                for (Field f : PostChain.class.getDeclaredFields()) {
                    if (f.getType() == String.class) {
                        nf = f;
                        break;
                    }
                }
            }
            if (nf == null) {
                return null;
            }
            nf.setAccessible(true);
            chainNameField = nf;
        }
        Object name = nf.get(chain);
        return name instanceof String s ? s : null;
    }

    /**
     * True while a Vestalihy post-processing chain (scope lens, thermal, ...)
     * is loaded, i.e. when this overlay is drawn by the PostChain mixin and
     * the regular GUI layer draw must be skipped to avoid a double image.
     */
    public static boolean isVestalihyChainActive() {
        try {
            Object gameRenderer = Minecraft.getInstance().gameRenderer;
            if (gameRenderer == null) {
                return false;
            }
            Field f = postEffectField;
            if (f == null) {
                try {
                    f = GameRenderer.class.getDeclaredField("postEffectId");
                } catch (NoSuchFieldException e) {
                    for (Field cand : GameRenderer.class.getDeclaredFields()) {
                        if (cand.getType() == PostChain.class) {
                            f = cand;
                            break;
                        }
                    }
                }
                if (f == null) {
                    return false;
                }
                f.setAccessible(true);
                postEffectField = f;
            }
            Object chain = f.get(gameRenderer);
            if (!(chain instanceof PostChain)) {
                return false;
            }
            return isVestalihyChain((PostChain) chain);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Called from the PostChain mixin, in framebuffer pixel space, after the scope effect pass. */
    public static void drawAfterPostChain() {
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
        viewStack.setIdentity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0.0f, width, height, 0.0f, 1000.0f, 21000.0f),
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
