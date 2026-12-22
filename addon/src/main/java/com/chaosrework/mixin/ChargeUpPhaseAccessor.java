package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.control.ChargeUpPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ChargeUpPhase.class, remap = false)
public interface ChargeUpPhaseAccessor {
    @Accessor("requiredChargeTime")
    int chaosrework$getRequiredChargeTime();

    @Accessor("requiredChargeTime")
    void chaosrework$setRequiredChargeTime(int ticks);
}
