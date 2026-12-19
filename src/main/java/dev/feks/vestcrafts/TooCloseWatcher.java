package dev.feks.vestcrafts;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;

/**
 * Watches the active Vestalihy scope camera position and reports whether any
 * non-physical (world) block sits within a 1-block sphere of it. Blocks that
 * belong to a Sable physical build (sub-level) do not count. Result is cached
 * for 100 ms so the per-frame GUI renderer does not spam reflection + block
 * lookups every tick frame.
 */
public final class TooCloseWatcher {

    private static boolean tried = false;
    private static Method isAiming;
    private static Method getCameraPos;

    private static long checkedAt = 0L;
    private static boolean tooClose = false;
    private static boolean loggedState;
    private static boolean loggedError;

    private TooCloseWatcher() {
    }

    private static synchronized void init() {
        if (tried) {
            return;
        }
        tried = true;
        try {
            Class<?> handler = Class.forName("com.vestalihy.client.AimingHandler");
            isAiming = handler.getMethod("isAiming");
            getCameraPos = handler.getMethod("getAbsoluteWorldCameraPosition", float.class);
            VestCrafts.LOGGER.info("[VestCrafts] too-close watcher active: static overlay near world blocks");
        } catch (Throwable t) {
            isAiming = null;
        }
    }

    public static boolean isTooClose() {
        long now = System.currentTimeMillis();
        if (now - checkedAt < 100L) {
            return tooClose;
        }
        checkedAt = now;
        tooClose = compute();
        if (tooClose != loggedState) {
            loggedState = tooClose;
            VestCrafts.LOGGER.info("[VestCrafts] too-close static overlay {}", tooClose ? "ON" : "off");
        }
        return tooClose;
    }

    private static boolean compute() {
        init();
        if (isAiming == null || getCameraPos == null) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) {
            return false;
        }
        try {
            if (!(Boolean) isAiming.invoke(null)) {
                return false;
            }
            Vec3 cam = (Vec3) getCameraPos.invoke(null, 1.0f);
            if (cam == null) {
                return false;
            }
            BlockPos center = BlockPos.containing(cam.x, cam.y, cam.z);
            for (BlockPos bp : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
                // sphere of radius 1 around the camera point, measured to block centers
                double dx = bp.getX() + 0.5 - cam.x;
                double dy = bp.getY() + 0.5 - cam.y;
                double dz = bp.getZ() + 0.5 - cam.z;
                if (dx * dx + dy * dy + dz * dz > 1.0) {
                    continue;
                }
                BlockState state = level.getBlockState(bp);
                if (state.isAir() || !state.isSolidRender(level, bp)) {
                    continue; // only opaque full blocks trigger the overlay
                }
                if (!SableGate.isWorldBlock(level, bp)) {
                    continue; // block belongs to the physical build itself - allowed
                }
                return true;
            }
        } catch (Throwable t) {
            if (!loggedError) {
                loggedError = true;
                VestCrafts.LOGGER.error("[VestCrafts] too-close check failed", t);
            }
        }
        return false;
    }
}
