package dev.feks.vestcrafts;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/**
 * Reflection-based check: is the given position managed by a Sable sub-level
 * (i.e. part of a physical build). Uses Vestalihy's own SableHelper so the
 * semantics match exactly what Vestalihy itself uses for scope transforms.
 */
public final class SableGate {
    private static boolean tried = false;
    private static boolean helperPresent = false;
    private static Method getSubLevelManagingPos;

    private SableGate() {}

    private static synchronized void init() {
        if (tried) return;
        tried = true;
        try {
            if (!ModList.get().isLoaded("sable")) return;
            Class<?> helper = Class.forName("com.vestalihy.compat.SableHelper");
            getSubLevelManagingPos = helper.getMethod("getSubLevelManagingPos", Level.class, BlockPos.class);
            helperPresent = true;
            VestCrafts.LOGGER.info("[VestCrafts] scope gate active: scopes only work on Sable physical builds");
        } catch (Throwable t) {
            helperPresent = false;
        }
    }

    /**
     * True if the block at this position is a regular world block (NOT part of
     * a Sable sub-level / physical build). Fails open (true) when Sable is not
     * installed - then every solid block is a world block by definition.
     */
    public static boolean isWorldBlock(Level level, BlockPos pos) {
        init();
        if (level == null || pos == null) return false;
        if (!helperPresent || getSubLevelManagingPos == null) return true;
        try {
            return getSubLevelManagingPos.invoke(null, level, pos) == null;
        } catch (Throwable t) {
            return true;
        }
    }

    /**
     * True ONLY if a Sable sub-level really manages this position. Unlike
     * {@link #isOnPhysicalBuild} this fails CLOSED when Sable is missing -
     * used by camera logic that must not skip its own correction.
     */
    public static boolean hasSubLevelAt(Level level, BlockPos pos) {
        init();
        if (level == null || pos == null) return false;
        if (!helperPresent || getSubLevelManagingPos == null) return false;
        try {
            return getSubLevelManagingPos.invoke(null, level, pos) != null;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * @return true if the scope at this position may be used. Fails open when
     *         Sable or Vestalihy's helper is unavailable (no physical builds
     *         exist at all in that case, so there is nothing to gate).
     */
    public static boolean isOnPhysicalBuild(Level level, BlockPos pos) {
        init();
        if (!helperPresent || getSubLevelManagingPos == null) return true;
        if (level == null || pos == null) return true;
        try {
            return getSubLevelManagingPos.invoke(null, level, pos) != null;
        } catch (Throwable t) {
            return true;
        }
    }
}
