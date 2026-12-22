package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.GuardianCrystalEntity;
import com.chaosrework.Config;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** shield_window_seconds : durée de la fenêtre de destruction (0 = valeur de DE). */
@Mixin(value = GuardianCrystalEntity.class, remap = false)
public abstract class GuardianCrystalEntityMixin {
    @Inject(method = "destabilize", at = @At("TAIL"))
    private void chaosrework$window(CallbackInfo ci) {
        if (Config.on() && Config.SHIELD_WINDOW.get() > 0) {
            ((GuardianCrystalEntity) (Object) this).setUnstableTime((int) Math.round(Config.SHIELD_WINDOW.get() * 20));
        }
    }
}
