package dev.feks.vestcrafts.client;

import dev.feks.vestcrafts.SableGate;
import dev.feks.vestcrafts.VestCrafts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Create contraption support for Vestalihy scope cameras (pure reflection -
 * Create is not needed at compile time and only consulted when loaded).
 *
 * Problems in the original mod for contraptions:
 * 1. The scope camera is derived from a static world BlockPos, so on a moving
 *    contraption the camera is left behind at the click position.
 * 2. onClientTick calls stopAiming() one tick after aiming starts, because
 *    the scope's BlockEntity does not exist in the world (it lives inside the
 *    contraption storage).
 *
 * Solution: find the ContraptionEntity near the static position, remember the
 * camera point's LOCAL offset inside the contraption once (on the first frame
 * after aiming starts, when the contraption is still at the click position),
 * then re-apply the contraption's current transform every frame. Rotation is
 * derived numerically by transforming a local basis through toGlobalVector,
 * so any yaw/pitch/roll combination works without depending on Create's
 * angle conventions.
 */
public final class ContraptionCam {

    private static boolean tried = false;
    private static boolean ready = false;
    private static Class<?> contraptionEntityClass;
    private static Method toGlobal;
    private static Method toLocal;
    private static Method getContraption;
    private static Method isPresent;
    private static Field activePeriscopeField;
    private static Field aimingBlockPosField;
    private static Field opticsModulePosField;

    private static final Map<Long, Vec3> LOCAL_CACHE = new HashMap<>();
    private static final Map<Long, Entity> ENTITY_CACHE = new HashMap<>();
    private static final Set<Long> NEGATIVE = new HashSet<>();
    private static long lastKey = Long.MIN_VALUE;

    private ContraptionCam() {
    }

    private static synchronized void init() {
        if (tried) {
            return;
        }
        tried = true;
        try {
            contraptionEntityClass = Class.forName("com.simibubi.create.content.contraptions.ContraptionEntity");
            toGlobal = contraptionEntityClass.getMethod("toGlobalVector", Vec3.class, float.class);
            try {
                toLocal = contraptionEntityClass.getMethod("toLocalVector", Vec3.class, float.class);
            } catch (Throwable t) {
                toLocal = null;
            }
            try {
                getContraption = contraptionEntityClass.getMethod("getContraption");
                isPresent = getContraption.getReturnType().getMethod("isPresent", BlockPos.class);
            } catch (Throwable t) {
                getContraption = null;
                isPresent = null;
            }
            Class<?> handler = Class.forName("com.vestalihy.client.AimingHandler");
            activePeriscopeField = handler.getDeclaredField("activePeriscope");
            aimingBlockPosField = handler.getDeclaredField("aimingBlockPos");
            opticsModulePosField = handler.getDeclaredField("opticsModulePos");
            for (Field f : new Field[]{activePeriscopeField, aimingBlockPosField, opticsModulePosField}) {
                f.setAccessible(true);
            }
            ready = true;
            VestCrafts.LOGGER.info("[VestCrafts] contraption camera support active");
        } catch (Throwable t) {
            ready = false;
        }
    }

    /** True if the given world position belongs to a Create contraption. */
    public static boolean isOnContraption(Level level, BlockPos pos) {
        init();
        if (!ready || level == null || pos == null) {
            return false;
        }
        Entity entity = findContraption(level, Vec3.atCenterOf(pos));
        if (entity == null) {
            return false;
        }
        if (toLocal != null && isPresent != null && getContraption != null) {
            try {
                Vec3 local = (Vec3) toLocal.invoke(entity, Vec3.atCenterOf(pos), 1.0f);
                Object contraption = getContraption.invoke(entity);
                return (Boolean) isPresent.invoke(contraption, BlockPos.containing(local.x, local.y, local.z));
            } catch (Throwable t) {
                return true; // AABB contained the block - assume it belongs
            }
        }
        return true;
    }

    /**
     * True while the player is aiming through a BLOCK scope that sits on a
     * Create contraption (used to suppress Vestalihy's auto stopAiming).
     */
    public static boolean isAimingOnContraption() {
        init();
        if (!ready) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) {
            return false;
        }
        try {
            if (activePeriscopeField.get(null) != null) {
                return false; // periscopes on contraptions are not supported
            }
            BlockPos scopePos = currentScopePos();
            if (scopePos == null || SableGate.hasSubLevelAt(level, scopePos)) {
                return false;
            }
            return isOnContraption(level, scopePos);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Corrects the static scope camera position to ride with a contraption. */
    public static Vec3 correctedPosition(Vec3 original, float partialTicks) {
        if (original == null) {
            return null;
        }
        lastKey = Long.MIN_VALUE;
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) {
            return original;
        }
        try {
            if (!ready || toGlobal == null || toLocal == null) {
                return original;
            }
            if (activePeriscopeField.get(null) != null) {
                return original; // periscope camera is entity-based already
            }
            BlockPos scopePos = currentScopePos();
            if (scopePos == null || SableGate.hasSubLevelAt(level, scopePos)) {
                return original; // Sable path already transformed it
            }
            long key = keyOf(original);
            Entity entity = ENTITY_CACHE.get(key);
            Vec3 local = LOCAL_CACHE.get(key);
            if (local == null && !NEGATIVE.contains(key)) {
                entity = findContraption(level, original);
                if (entity != null) {
                    Vec3 local0 = (Vec3) toLocal.invoke(entity, original, 1.0f);
                    boolean belongs = true;
                    if (isPresent != null && getContraption != null) {
                        try {
                            belongs = (Boolean) isPresent.invoke(getContraption.invoke(entity),
                                    BlockPos.containing(local0.x, local0.y, local0.z));
                        } catch (Throwable ignored) {
                        }
                    }
                    if (belongs) {
                        LOCAL_CACHE.put(key, local0);
                        ENTITY_CACHE.put(key, entity);
                        local = local0;
                    }
                }
                if (local == null) {
                    NEGATIVE.add(key);
                }
                trimCaches();
            }
            if (local == null || entity == null) {
                return original;
            }
            lastKey = key;
            return (Vec3) toGlobal.invoke(entity, local, partialTicks);
        } catch (Throwable t) {
            lastKey = Long.MIN_VALUE;
            return original;
        }
    }

    /** Corrects the camera rotation by the contraption's current orientation. */
    public static Quaternionf correctedRotation(Quaternionf original, float partialTicks) {
        if (original == null) {
            return null;
        }
        if (lastKey == Long.MIN_VALUE) {
            return original;
        }
        try {
            if (!ready || toGlobal == null) {
                return original;
            }
            Entity entity = ENTITY_CACHE.get(lastKey);
            Vec3 local = LOCAL_CACHE.get(lastKey);
            if (entity == null || local == null) {
                return original;
            }
            // numerically derive the contraption's rotation from a local basis
            Vec3 base = (Vec3) toGlobal.invoke(entity, local, partialTicks);
            Vec3 gx = ((Vec3) toGlobal.invoke(entity, local.add(1.0, 0.0, 0.0), partialTicks)).subtract(base);
            Vec3 gy = ((Vec3) toGlobal.invoke(entity, local.add(0.0, 1.0, 0.0), partialTicks)).subtract(base);
            Vec3 gz = ((Vec3) toGlobal.invoke(entity, local.add(0.0, 0.0, 1.0), partialTicks)).subtract(base);
            Matrix3f basis = new Matrix3f();
            basis.setColumn(0, (float) gx.x, (float) gx.y, (float) gx.z);
            basis.setColumn(1, (float) gy.x, (float) gy.y, (float) gy.z);
            basis.setColumn(2, (float) gz.x, (float) gz.y, (float) gz.z);
            Quaternionf contraptionRot = basis.normal().getNormalizedRotation(new Quaternionf());
            return new Quaternionf(contraptionRot).mul(original);
        } catch (Throwable t) {
            return original;
        }
    }

    private static BlockPos currentScopePos() {
        try {
            BlockPos optics = (BlockPos) opticsModulePosField.get(null);
            if (optics != null) {
                return optics;
            }
            return (BlockPos) aimingBlockPosField.get(null);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Entity findContraption(Level level, Vec3 pos) {
        if (!(level instanceof ClientLevel clientLevel)) {
            return null;
        }
        Entity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity entity : clientLevel.entitiesForRendering()) {
            if (!contraptionEntityClass.isInstance(entity)) {
                continue;
            }
            if (!entity.getBoundingBox().inflate(2.0).contains(pos)) {
                continue;
            }
            double dist = entity.position().distanceToSqr(pos);
            if (dist < bestDist) {
                bestDist = dist;
                best = entity;
            }
        }
        return best;
    }

    private static long keyOf(Vec3 pos) {
        return BlockPos.asLong((int) Math.floor(pos.x * 4.0),
                (int) Math.floor(pos.y * 4.0),
                (int) Math.floor(pos.z * 4.0));
    }

    private static void trimCaches() {
        if (NEGATIVE.size() > 512 || LOCAL_CACHE.size() > 512) {
            NEGATIVE.clear();
            LOCAL_CACHE.clear();
            ENTITY_CACHE.clear();
        }
    }
}
