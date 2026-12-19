package dev.feks.vestcrafts.client;

import dev.feks.vestcrafts.TooCloseWatcher;
import dev.feks.vestcrafts.VestCrafts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import com.mojang.blaze3d.systems.RenderSystem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Full-screen TV-static "signal loss" overlay with a red warning text,
 * shown while the scope camera is within 1 block of any non-physical
 * (world) block. Blocks belonging to a Sable physical build are ignored.
 */
@EventBusSubscriber(modid = VestCrafts.MODID, value = Dist.CLIENT)
public final class TooCloseOverlay {

    private static final ResourceLocation[] NOISE = new ResourceLocation[]{
            ResourceLocation.fromNamespaceAndPath(VestCrafts.MODID, "textures/gui/static_noise_0.png"),
            ResourceLocation.fromNamespaceAndPath(VestCrafts.MODID, "textures/gui/static_noise_1.png"),
            ResourceLocation.fromNamespaceAndPath(VestCrafts.MODID, "textures/gui/static_noise_2.png"),
            ResourceLocation.fromNamespaceAndPath(VestCrafts.MODID, "textures/gui/static_noise_3.png")
    };

    private TooCloseOverlay() {
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (!TooCloseWatcher.isTooClose()) {
            return;
        }
        // While a Vestalihy scope post-processing chain is loaded, the static
        // is drawn on top of it by the PostChain mixin (the scope vignette
        // otherwise covers the whole GUI). Skip here to avoid a double draw.
        if (ScopeStaticOverlay.isVestalihyChainActive()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.font == null) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();

        // animated static: cycle between noise frames every 80 ms
        int frame = (int) ((System.currentTimeMillis() / 80L) % (long) NOISE.length);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 0.92f);
        graphics.blit(NOISE[frame], 0, 0, 0.0f, 0.0f, width, height, width, height);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        // red warning text, centered, double size
        graphics.pose().pushPose();
        graphics.pose().translate(width / 2.0f, height / 2.0f, 0.0f);
        float pulse = 0.85f + 0.15f * Mth.sin((System.currentTimeMillis() % 1000L) / 1000.0f * (float) Math.PI * 2.0f);
        graphics.pose().scale(2.0f * pulse, 2.0f * pulse, 1.0f);
        Component msg = Component.translatable("message.vestcrafts.too_close");
        graphics.drawCenteredString(mc.font, msg, 0, -16, 0xFFFF3232);
        graphics.pose().popPose();

        graphics.flush();
        RenderSystem.disableBlend();
    }
}
