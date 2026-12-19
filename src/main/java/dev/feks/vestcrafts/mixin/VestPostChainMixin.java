package dev.feks.vestcrafts.mixin;

import net.minecraft.client.renderer.PostChain;
import dev.feks.vestcrafts.client.ScopeStaticOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the too-close static overlay right after the Vestalihy scope
 * post-processing chain renders. The scope chain is the very last thing
 * GameRenderer draws each frame and it covers the whole screen, so anything
 * the GUI layer drew before it (including the previous overlay draw) ends up
 * hidden behind the scope vignette - the static was only visible inside the
 * scope circle. Rendering at the tail of PostChain#render puts it on top.
 *
 * require = 0: if the chain API changes, the GUI layer draw keeps working.
 */
@Mixin(PostChain.class)
public class VestPostChainMixin {

    @Inject(method = "render", at = @At("TAIL"), require = 0, remap = false)
    private void vestcraft$staticAfterScope(float partialTick, CallbackInfo ci) {
        try {
            if (ScopeStaticOverlay.isVestalihyChain((PostChain) (Object) this)) {
                ScopeStaticOverlay.drawAfterPostChain();
            }
        } catch (Throwable ignored) {
        }
    }
}
