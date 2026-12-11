package dev.feks.vestcrafts.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.feks.vestcrafts.ScopeProximity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 1) Fixes scope cameras seeing through a SINGLE solid block (push past its
 *    far edge, only when the next block is free).
 * 2) Updates the "too close" state: when the scope camera has an opaque block
 *    right in front of it (within 1 block along the scope facing), the HUD
 *    overlay shows a black screen with "Too close!" instead of the scope view.
 */
@Mixin(targets = "com.vestalihy.client.AimingHandler", remap = false)
public class VestScopeCameraClipMixin {

    @ModifyReturnValue(
            method = "getCameraLocalPosition(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN"), remap = false, require = 0)
    private static Vec3 vestcraft$pushCameraOutOfBlocks(Vec3 original, Level level, BlockPos blockPos, Direction facing) {
        Vec3 result = vestcraft$pushImpl(original, level, facing);
        vestcraft$updateProximity(level, facing, result);
        return result;
    }

    private static Vec3 vestcraft$pushImpl(Vec3 original, Level level, Direction facing) {
        if (original == null || level == null || facing == null) {
            return original;
        }
        Vec3 dir = Vec3.atLowerCornerOf(facing.getNormal());
        if (dir.lengthSqr() == 0.0) {
            return original;
        }
        BlockPos startBlock = BlockPos.containing(original.x, original.y, original.z);
        if (!vestcraft$isOpaqueAt(level, startBlock)) {
            return original; // camera is already in a free spot
        }
        double step = 1.0 / 16.0;
        for (double d = step; d <= 2.25; d += step) {
            Vec3 candidate = original.add(dir.scale(d));
            BlockPos candBlock = BlockPos.containing(candidate.x, candidate.y, candidate.z);
            if (!candBlock.equals(startBlock)) {
                if (!vestcraft$isOpaqueAt(level, candBlock)) {
                    return candidate; // free behind - place camera past the far edge of the single block
                }
                return original; // mass of blocks - keep vanilla behaviour
            }
        }
        return original;
    }

    private static void vestcraft$updateProximity(Level level, Direction facing, Vec3 cameraPos) {
        ScopeProximity.lastUpdateNanos = System.nanoTime();
        ScopeProximity.tooClose = false;
        if (level == null || facing == null || cameraPos == null) {
            return;
        }
        Vec3 dir = Vec3.atLowerCornerOf(facing.getNormal());
        if (dir.lengthSqr() == 0.0) {
            return;
        }
        for (double d = 0.25; d <= 1.0 + 1.0e-9; d += 0.25) {
            Vec3 p = cameraPos.add(dir.scale(d));
            BlockPos bp = BlockPos.containing(p.x, p.y, p.z);
            BlockState state = level.getBlockState(bp);
            if (state.isSolidRender(level, bp)) {
                ScopeProximity.tooClose = true;
                return;
            }
        }
    }

    private static boolean vestcraft$isOpaqueAt(Level level, BlockPos bp) {
        BlockState state = level.getBlockState(bp);
        return state.isSolidRender(level, bp);
    }
}
