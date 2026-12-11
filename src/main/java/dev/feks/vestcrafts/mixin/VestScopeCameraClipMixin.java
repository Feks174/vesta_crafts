package dev.feks.vestcrafts.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fixes scope cameras clipping into solid blocks (seeing through the block
 * above/behind the scope). Vestalihy places the scope camera exactly on the
 * boundary of the next block when blocks are in front of it; BlockPos.containing
 * then counts the camera as INSIDE that solid block, so the block is culled and
 * the scope sees through it. We push the camera further along the scope facing
 * until it sits in a free (non-opaque) spot - i.e. to the far edge of the block.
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
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return original;
        }
        Vec3 dir = Vec3.atLowerCornerOf(facing.getNormal());
        if (dir.lengthSqr() == 0.0) {
            return original;
        }
        if (!vestcraft$isOpaqueAt(level, original)) {
            return original; // camera is already in a free spot
        }
        double step = 1.0 / 16.0;
        for (double d = step; d <= 3.0; d += step) {
            Vec3 candidate = original.add(dir.scale(d));
            if (!vestcraft$isOpaqueAt(level, candidate)) {
                return candidate; // just past the far edge of the blocking block
            }
        }
        return original; // fully surrounded - leave as is
    }

    private static boolean vestcraft$isOpaqueAt(Level level, Vec3 pos) {
        BlockPos bp = BlockPos.containing(pos.x, pos.y, pos.z);
        BlockState state = level.getBlockState(bp);
        return state.isSolidRender(level, bp);
    }
}
