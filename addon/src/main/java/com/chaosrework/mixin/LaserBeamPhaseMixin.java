package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.control.LaserBeamPhase;
import com.chaosrework.FightController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LaserBeamPhase.class, remap = false)
public abstract class LaserBeamPhaseMixin {
    /** Au début d'un laser : cible (balise ou hasard) et durée de charge. */
    @Inject(method = "initPhase", at = @At("TAIL"))
    private void chaosrework$init(CallbackInfo ci) {
        FightController.onLaserInit((LaserBeamPhase) (Object) this);
    }

    /** Gardien rabaissé et anchor_keeps_vulnerable : il reste vulnérable. */
    @Inject(method = "isInvulnerable", at = @At("RETURN"), cancellable = true)
    private void chaosrework$invulnerable(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && FightController.forceVulnerable(((PhaseAccessor) this).chaosrework$getGuardian())) {
            cir.setReturnValue(false);
        }
    }
}
