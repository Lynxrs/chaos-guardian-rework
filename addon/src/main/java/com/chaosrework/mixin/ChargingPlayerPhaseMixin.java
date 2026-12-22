package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.control.ChargingPlayerPhase;
import com.chaosrework.Config;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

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
}
