package dev.feks.vestcrafts;

import com.vestalihy.block.AimingBlock;
import com.vestalihy.block.CommanderScopeBlock;
import com.vestalihy.block.OpticsModuleBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Protection zone for aiming-block scopes (server-side): players cannot place
 * blocks in the two cells directly in front of a scope block - the cells its
 * camera occupies. This prevents the see-through problem at the source while
 * leaving all other building around the scope free.
 */
@EventBusSubscriber(modid = "vestcrafts")
public final class ScopePlacementGuard {

    private ScopePlacementGuard() {}

    @SubscribeEvent
    public static void onEntityPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() == null || event.getLevel() == null) {
            return;
        }
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        LevelAccessor level = event.getLevel();
        BlockPos placed = event.getPos();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = placed.offset(dx, dy, dz);
                    BlockState st = level.getBlockState(p);
                    Direction facing = vestcraft$scopeFacing(st);
                    if (facing == null) {
                        continue;
                    }
                    if (placed.equals(p.relative(facing)) || placed.equals(p.relative(facing, 2))) {
                        event.setCanceled(true);
                        player.displayClientMessage(
                                Component.translatable("message.vestcrafts.scope_protected_zone"), true);
                        return;
                    }
                }
            }
        }
    }

    private static Direction vestcraft$scopeFacing(BlockState st) {
        if (st.getBlock() instanceof AimingBlock
                || st.getBlock() instanceof OpticsModuleBlock
                || st.getBlock() instanceof CommanderScopeBlock) {
            if (st.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                return st.getValue(BlockStateProperties.HORIZONTAL_FACING);
            }
        }
        return null;
    }
}
