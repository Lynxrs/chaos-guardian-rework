package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianPartEntity;
import com.chaosrework.FightController;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dégâts reçus par le Gardien : bouclier adapté au nombre de joueurs, bonus d'étourdissement, suivi des participants. */
@Mixin(value = DraconicGuardianEntity.class, remap = false)
public abstract class DraconicGuardianEntityMixin {
    @Unique private DamageSource chaosrework$source;

    @Inject(method = "attackEntityPartFrom", at = @At("HEAD"))
    private void chaosrework$captureSource(DraconicGuardianPartEntity part, DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
        chaosrework$source = source;
    }

    @ModifyVariable(method = "attackEntityPartFrom", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float chaosrework$damage(float damage) {
        DamageSource source = chaosrework$source;
        chaosrework$source = null;
        return source == null ? damage : FightController.modifyIncomingDamage((DraconicGuardianEntity) (Object) this, source, damage);
    }
}
