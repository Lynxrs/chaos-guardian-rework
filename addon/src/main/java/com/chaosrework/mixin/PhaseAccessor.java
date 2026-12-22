package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.control.Phase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = Phase.class, remap = false)
public interface PhaseAccessor {
    @Accessor("guardian")
    DraconicGuardianEntity chaosrework$getGuardian();
}
