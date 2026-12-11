package dev.feks.vestcrafts;

import net.minecraft.world.phys.Vec3;

/**
 * Shared client-side state between the camera mixin and the HUD overlay.
 * Updated every frame while a block-scope camera position is computed.
 */
public final class ScopeProximity {
    /** True when an opaque block sits within 1 block in front of the scope camera. */
    public static volatile boolean tooClose = false;
    /** Timestamp (nanoTime) of the last proximity update, for freshness checks. */
    public static volatile long lastUpdateNanos = 0L;

    private ScopeProximity() {}
}
