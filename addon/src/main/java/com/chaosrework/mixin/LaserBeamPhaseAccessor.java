package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.control.LaserBeamPhase;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = LaserBeamPhase.class, remap = false)
public interface LaserBeamPhaseAccessor {
    @Accessor("attackTarget")
    Player chaosrework$getTarget();

    @Accessor("attackTarget")
    void chaosrework$setTarget(Player player);
}
