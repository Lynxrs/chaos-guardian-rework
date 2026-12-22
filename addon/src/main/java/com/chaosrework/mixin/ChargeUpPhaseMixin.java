package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.control.ChargeUpPhase;
import com.chaosrework.FightController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ChargeUpPhase.class, remap = false)
public abstract class ChargeUpPhaseMixin {
    @Inject(method = "isInvulnerable", at = @At("RETURN"), cancellable = true)
    private void chaosrework$invulnerable(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && FightController.forceVulnerable(((PhaseAccessor) this).chaosrework$getGuardian())) {
            cir.setReturnValue(false);
        }
    }
}
