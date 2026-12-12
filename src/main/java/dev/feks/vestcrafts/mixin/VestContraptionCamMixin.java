package dev.feks.vestcrafts.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.vestalihy.compat.SableHelper;
import dev.feks.vestcrafts.client.ContraptionCam;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Makes Vestalihy scope cameras follow Create contraptions:
 * - camera position is re-transformed by the contraption's current pose;
 * - camera rotation is multiplied by the contraption's current orientation;
 * - the per-tick auto stopAiming() (which fires because the scope's BlockEntity
 *   does not exist in the world while it is inside a contraption) is suppressed
 *   for contraption scopes.
 */
@Mixin(targets = "com.vestalihy.client.AimingHandler", remap = false)
public class VestContraptionCamMixin {

    @ModifyReturnValue(method = "getAbsoluteWorldCameraPosition(F)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN"), remap = false, require = 0)
    private static Vec3 vestcraft$contraptionCameraPosition(Vec3 original, float partialTicks) {
        return ContraptionCam.correctedPosition(original, partialTicks);
    }

    @ModifyReturnValue(method = "getAbsoluteWorldCameraRotation(F)Lorg/joml/Quaternionf;",
            at = @At("RETURN"), remap = false, require = 0)
    private static Quaternionf vestcraft$contraptionCameraRotation(Quaternionf original, float partialTicks) {
        return ContraptionCam.correctedRotation(original, partialTicks);
    }

    // 2nd getBlockEntitySafely call inside onClientTick is the "mount gone ->
    // stopAiming" check in both 2.5.x and 2.6.x
    @Redirect(method = "onClientTick",
            at = @At(value = "INVOKE",
                    target = "Lcom/vestalihy/compat/SableHelper;getBlockEntitySafely(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;",
                    ordinal = 1),
            remap = false, require = 0)
    private static BlockEntity vestcraft$keepAimingOnContraption(Level level, BlockPos pos) {
        if (ContraptionCam.isAimingOnContraption()) {
            // dummy non-null BE: suppresses the auto-stop; never added to the world
            return BlockEntityType.BARREL.create(pos, Blocks.BARREL.defaultBlockState());
        }
        return SableHelper.getBlockEntitySafely(level, pos);
    }
}
