package dev.feks.vestcrafts.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fixes scope cameras seeing through a SINGLE solid block: Vestalihy places
 * the scope camera exactly on the boundary of the next block when blocks are
 * in front of it; BlockPos.containing then counts the camera as INSIDE that
 * solid block, so the block is culled and the scope sees through it.
 *
 * We push the camera just past the far edge of the block it is currently in -
 * but ONLY if the block right behind it is free. If there is a mass of solid
 * blocks (hull walls), the camera is left in place (vanilla see-through is
 * kept, building with scopes stays convenient).
 */
@Mixin(targets = "com.vestalihy.client.AimingHandler", remap = false)
public class VestScopeCameraClipMixin {

    @ModifyReturnValue(
            method = "getCameraLocalPosition(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN"), remap = false, require = 0)
    private static Vec3 vestcraft$pushCameraOutOfBlocks(Vec3 original, Level level, BlockPos blockPos, Direction facing) {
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

    private static boolean vestcraft$isOpaqueAt(Level level, BlockPos bp) {
        BlockState state = level.getBlockState(bp);
        return state.isSolidRender(level, bp);
    }
}
