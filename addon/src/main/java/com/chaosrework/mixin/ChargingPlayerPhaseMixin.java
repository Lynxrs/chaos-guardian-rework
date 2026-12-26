package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.control.ChargingPlayerPhase;
import com.chaosrework.Config;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.phys.Vec3;
import com.chaosrework.FightController;

/**
 * DE 3.1.4.633 teste « cible valide » à l'envers dans ChargingPlayerPhase.serverTick :
 * la charge est annulée dès qu'elle commence. Si fix_base_charge_bug est vrai, on corrige le test.
 */
@Mixin(value = ChargingPlayerPhase.class, remap = false)
public abstract class ChargingPlayerPhaseMixin {
    @Redirect(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lcom/brandon3055/draconicevolution/entity/guardian/control/ChargingPlayerPhase;isValidTarget(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean chaosrework$fixValidTarget(ChargingPlayerPhase phase, LivingEntity target) {
        boolean valid = phase.isValidTarget(target);
        return Config.on() && Config.FIX_CHARGE_BUG.get() ? !valid : valid;
    }

    /** Sans point à rejoindre, DE ne déplace plus le Gardien : la charge en vol (FightController.tickCharge) le conduit. */
    @Inject(method = "getTargetLocation", at = @At("HEAD"), cancellable = true)
    private void chaosrework$steer(CallbackInfoReturnable<Vec3> cir) {
        if (FightController.steersCharge(((PhaseAccessor) this).chaosrework$getGuardian())) cir.setReturnValue(null);
    }

    @Shadow
    private double closestApproach;

    /** Il recule parfois pour prendre son élan : DE croyait que le joueur s'était enfui et annulait la charge juste avant le départ. */
    @Inject(method = "serverTick", at = @At("HEAD"))
    private void chaosrework$keepCharging(CallbackInfo ci) {
        if (FightController.steersCharge(((PhaseAccessor) this).chaosrework$getGuardian())) closestApproach = 256;
    }
}
