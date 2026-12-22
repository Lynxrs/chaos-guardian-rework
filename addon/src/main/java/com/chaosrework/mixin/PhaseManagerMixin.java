package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.control.IPhase;
import com.brandon3055.draconicevolution.entity.guardian.control.PhaseManager;
import com.brandon3055.draconicevolution.entity.guardian.control.PhaseType;
import com.chaosrework.FightController;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prévient l'addon de chaque changement de phase du Gardien (sans rien modifier). */
@Mixin(value = PhaseManager.class, remap = false)
public abstract class PhaseManagerMixin {
    @Shadow @Final private DraconicGuardianEntity dragon;
    @Shadow private IPhase phase;
    @Unique private PhaseType<?> chaosrework$previous;

    @Inject(method = "setPhase", at = @At("HEAD"))
    private void chaosrework$before(PhaseType<?> next, CallbackInfoReturnable<IPhase> cir) {
        chaosrework$previous = phase == null ? null : phase.getType();
    }

    @Inject(method = "setPhase", at = @At("RETURN"))
    private void chaosrework$after(PhaseType<?> next, CallbackInfoReturnable<IPhase> cir) {
        if (dragon != null && !dragon.level().isClientSide && chaosrework$previous != next) {
            FightController.onPhaseChanged(dragon, chaosrework$previous, next);
        }
    }
}
