package dev.feks.vestcrafts.mixin;

import dev.feks.vestcrafts.client.ScopeStaticOverlay;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the too-close static overlay at the very end of the frame, after the
 * GUI and after the scope post-processing chain. In 1.21 the scope post
 * effect renders BEFORE the GUI, and the scope overlay (vignette, FCS HUD,
 * periscope letterbox) is a GUI layer - so anything drawn earlier (GUI
 * layer or PostChain tail) ends up hidden behind the scope picture and the
 * static was only visible inside the scope circle. GameRenderer#render tail
 * is the last point of the frame, so the static covers the whole screen:
 * scope circle, FCS HUD and periscope letterbox included.
 *
 * require = 0: if the hook fails, the GUI-layer draw keeps working (the
 * overlay then shows behind the scope picture, as before).
 */
@Mixin(GameRenderer.class)
public class VestGameRendererMixin {

    @Inject(method = "render", at = @At("TAIL"), require = 0, remap = false)
    private void vestcraft$staticAfterEverything(CallbackInfo ci) {
        try {
            ScopeStaticOverlay.gameRendererHookApplied = true;
            ScopeStaticOverlay.drawOverlay();
        } catch (Throwable ignored) {
        }
    }
}
