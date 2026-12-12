package dev.feks.vestcrafts.mixin;

import com.vestalihy.block.ScopeType;
import com.vestalihy.entity.PeriscopeEntity;
import dev.feks.vestcrafts.SableGate;
import dev.feks.vestcrafts.client.ContraptionCam;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Blocks entering any Vestalihy scope view (aiming blocks, commander scope,
 * periscopes, K/L reentry) unless the scope is placed on a Sable physical
 * build OR on a Create contraption. Prevents using scopes as wallhack
 * cameras on static structures.
 */
@Mixin(targets = "com.vestalihy.client.AimingHandler", remap = false)
public class VestScopeGateMixin {

    private static void vestcraft$denyIfNotPhysical(Level level, BlockPos pos, CallbackInfo ci) {
        if (SableGate.isOnPhysicalBuild(level, pos)) return;
        if (ContraptionCam.isOnContraption(level, pos)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(
                    Component.translatable("message.vestcrafts.scope_physical_only"), true);
        }
        ci.cancel();
    }

    // Vestalihy 2.6.x: startAiming(BlockPos, BlockPos, Direction, Vec3, ScopeType, List)
    @Inject(method = "startAiming(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/phys/Vec3;Lcom/vestalihy/block/ScopeType;Ljava/util/List;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vestcraft$gateStartAiming26(BlockPos blockPos, BlockPos mountPos, Direction facing,
                                                    Vec3 hitPos, ScopeType scopeType,
                                                    List<BlockPos> moduleList, CallbackInfo ci) {
        vestcraft$denyIfNotPhysical(Minecraft.getInstance().level, blockPos, ci);
    }

    // Vestalihy 2.5.x: startAiming(BlockPos, BlockPos, Direction, Vec3, ScopeType, BlockPos)
    @Inject(method = "startAiming(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/phys/Vec3;Lcom/vestalihy/block/ScopeType;Lnet/minecraft/core/BlockPos;)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vestcraft$gateStartAiming25(BlockPos blockPos, BlockPos mountPos, Direction facing,
                                                    Vec3 hitPos, ScopeType scopeType,
                                                    BlockPos modulePos, CallbackInfo ci) {
        vestcraft$denyIfNotPhysical(Minecraft.getInstance().level, blockPos, ci);
    }

    // All versions: startAimingPeriscope(PeriscopeEntity)
    @Inject(method = "startAimingPeriscope", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vestcraft$gateStartAimingPeriscope(PeriscopeEntity periscope, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        vestcraft$denyIfNotPhysical(mc.level, periscope.blockPosition(), ci);
    }
}
