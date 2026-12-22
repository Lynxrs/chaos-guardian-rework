package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.control.GroundEffectPhase;
import com.chaosrework.Config;
import com.chaosrework.FightController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Boules de feu supplémentaires de l'attaque multi-étapes (multistage_extra_fireballs_percent). */
@Mixin(value = GroundEffectPhase.class, remap = false)
public abstract class GroundEffectPhaseMixin {
    @Unique private boolean chaosrework$extra;
    @Shadow private int initialWithers;
    @Shadow private int withersKilled;

    /** multistage_wither_count_min / max : moins de Withers à tuer que dans DE (8 à 13). */
    @Inject(method = "initPhase", at = @At("TAIL"))
    private void chaosrework$fewerWithers(CallbackInfo ci) {
        initialWithers = FightController.multistageWithers(initialWithers);
    }

    /** Une fois les premiers Withers tués, DE en renvoie sans arrêt pendant les tirs : retiré sauf multistage_wither_reinforcements. */
    @Inject(method = "summonWither", at = @At("HEAD"), cancellable = true)
    private void chaosrework$noReinforcements(boolean canLoot, CallbackInfo ci) {
        if (Config.on() && !Config.MULTISTAGE_REINFORCEMENTS.get() && withersKilled >= initialWithers) ci.cancel();
    }

    @Shadow
    private void updateSpinFire() {}

    @Shadow
    private void updateRandomFire() {}

    @Inject(method = "updateSpinFire", at = @At("TAIL"))
    private void chaosrework$moreSpin(CallbackInfo ci) {
        if (chaosrework$extra) return;
        int count = FightController.extraFireballs(((PhaseAccessor) this).chaosrework$getGuardian());
        chaosrework$extra = true;
        try {
            for (int i = 0; i < count; i++) updateSpinFire();
        } finally {
            chaosrework$extra = false;
        }
    }

    @Inject(method = "updateRandomFire", at = @At("TAIL"))
    private void chaosrework$moreRandom(CallbackInfo ci) {
        if (chaosrework$extra) return;
        int count = FightController.extraFireballs(((PhaseAccessor) this).chaosrework$getGuardian());
        chaosrework$extra = true;
        try {
            for (int i = 0; i < count; i++) updateRandomFire();
        } finally {
            chaosrework$extra = false;
        }
    }
}
