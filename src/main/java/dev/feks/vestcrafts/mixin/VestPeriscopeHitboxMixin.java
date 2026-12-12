package dev.feks.vestcrafts.mixin;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Invisible hitbox for periscope scopes: the periscope becomes solid
 * (blocks can no longer be placed inside its volume) and its bounding box is
 * extended 1 block UP, so players cannot place blocks right above the
 * periscope head - which previously caused the scope to see through them.
 *
 * Implemented by adding overrides to PeriscopeEntity; @Unique methods are
 * silently skipped if a future Vestalihy version declares them itself.
 */
@Mixin(targets = "com.vestalihy.entity.PeriscopeEntity", remap = false)
public class VestPeriscopeHitboxMixin {

    @Unique
    public boolean canBeCollidedWith() {
        return true;
    }

    @Unique
    public boolean isPushable() {
        return false;
    }

    @Unique
    protected AABB makeBoundingBox(Vec3 pos, EntityDimensions dims) {
        double hw = dims.width() / 2.0;
        // same box vanilla computes for scalable dimensions, extended 1 block up
        return new AABB(pos.x - hw, pos.y, pos.z - hw,
                        pos.x + hw, pos.y + dims.height() + 1.0, pos.z + hw);
    }
}
