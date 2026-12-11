package dev.feks.vestcrafts;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.bus.api.SubscribeEvent;

/**
 * Fullscreen black overlay with "Too close!" shown instead of the scope view
 * when the scope camera is right next to an opaque block.
 */
@EventBusSubscriber(modid = "vestcrafts", value = Dist.CLIENT)
public final class ScopeTooCloseOverlay {

    private ScopeTooCloseOverlay() {}

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (!ScopeProximity.tooClose) {
            return;
        }
        long age = System.nanoTime() - ScopeProximity.lastUpdateNanos;
        if (age > 200_000_000L) {
            return; // stale (periscope/commander path or not aiming) - do not draw
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        var g = event.getGuiGraphics();
        int w = g.guiWidth();
        int h = g.guiHeight();
        g.fill(0, 0, w, h, 0xFF000000);
        g.drawCenteredString(mc.font,
                Component.translatable("message.vestcrafts.scope_too_close"),
                w / 2, h / 2 - 10, 0xFFFF5555);
    }
}
