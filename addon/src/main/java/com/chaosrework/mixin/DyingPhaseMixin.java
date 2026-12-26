package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.control.DyingPhase;
import com.chaosrework.Config;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** DE le tue dès qu'il passe à dix blocs du centre, même au ras du sol : c'est DeathBlast.bringHome qui décide, une fois qu'il est monté. */
@Mixin(value = DyingPhase.class, remap = false)
public abstract class DyingPhaseMixin {
    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private void chaosrework$wait(CallbackInfo ci) {
        DraconicGuardianEntity guardian = ((PhaseAccessor) this).chaosrework$getGuardian();
        if (Config.on() && guardian.getArenaOrigin() != null) ci.cancel();
    }
}
