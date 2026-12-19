package dev.feks.vestcrafts.mixin;

import dev.feks.vestcrafts.VestCrafts;
import dev.feks.vestcrafts.client.ScopeStaticOverlay;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Frame-stamp + backup draw path for the too-close static overlay.
 *
 * At the HEAD of GameRenderer#render the frame id is bumped; the primary
 * draw happens in TooCloseOverlay at RenderGuiEvent.Post (after every GUI
 * layer). If for some frame the GUI event did not draw (screen open, event
 * cancelled, another mod interference), the TAIL inject draws the overlay
 * as the very last thing in the frame. Double drawing is prevented by the
 * frame stamp in ScopeStaticOverlay.
 *
 * require = 0 and full error logging: if the injection point ever fails to
 * resolve, the GUI path still works on its own, and any exception in the
 * draw is logged once instead of being swallowed silently.
 */
@Mixin(GameRenderer.class)
public class VestGameRendererMixin {

    @Unique
    private static boolean vestcraft$loggedHook;

    @Inject(method = "render", at = @At("HEAD"), require = 0, remap = false)
    private void vestcraft$frameStart(CallbackInfo ci) {
        ScopeStaticOverlay.gameRendererFrameId++;
    }

    @Inject(method = "render", at = @At("TAIL"), require = 0, remap = false)
    private void vestcraft$staticAfterEverything(CallbackInfo ci) {
        if (!vestcraft$loggedHook) {
            vestcraft$loggedHook = true;
            VestCrafts.LOGGER.info("[VestCrafts] GameRenderer tail hook active (backup static path)");
        }
        if (ScopeStaticOverlay.wasDrawnThisFrame()) {
            return;
        }
        try {
            ScopeStaticOverlay.drawOverlay();
        } catch (Throwable t) {
            VestCrafts.LOGGER.error("[VestCrafts] static overlay framebuffer draw failed", t);
        }
    }
}
