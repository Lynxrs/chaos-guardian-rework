package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.control.ArialBombardPhase;
import com.chaosrework.Config;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** DE ajoute l'angle de la cible au sien au lieu de le remplacer : il tournait comme une toupie pendant toute la salve. Il se tourne maintenant vers sa cible. */
@Mixin(value = ArialBombardPhase.class, remap = false)
public abstract class ArialBombardPhaseMixin {
    @ModifyArg(method = "serverTick", at = @At(value = "INVOKE", target = "Lcom/brandon3055/draconicevolution/entity/guardian/DraconicGuardianEntity;setYRot(F)V", ordinal = 1))
    private float chaosrework$face(float yaw) {
        DraconicGuardianEntity guardian = ((PhaseAccessor) this).chaosrework$getGuardian();
        return Config.on() ? Mth.approachDegrees(guardian.getYRot(), Mth.wrapDegrees(yaw - guardian.getYRot()), 8) : yaw;
    }
}
