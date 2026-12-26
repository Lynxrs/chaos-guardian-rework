package com.chaosrework.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.chaosrework.Config;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianPartEntity;
import com.brandon3055.draconicevolution.entity.guardian.GuardianWither;
import com.chaosrework.FightController;
import java.util.List;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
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

    @Inject(method = "attackEntityPartFrom", at = @At("HEAD"), cancellable = true)
    private void chaosrework$captureSource(DraconicGuardianPartEntity part, DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
        // Une boule perdue d'un Drakelin ne le blesse pas et ne le met pas en colère.
        if (source.getEntity() instanceof GuardianWither) {
            cir.setReturnValue(false);
            return;
        }
        chaosrework$source = source;
    }

    @ModifyVariable(method = "attackEntityPartFrom", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float chaosrework$damage(float damage) {
        DamageSource source = chaosrework$source;
        chaosrework$source = null;
        return source == null ? damage : FightController.modifyIncomingDamage((DraconicGuardianEntity) (Object) this, source, damage);
    }

    /** Touché à mort alors qu'il est immobile (enchaîné au sol), DE le laissait mourir sur place : il a droit à sa fin comme les autres fois. */
    @ModifyExpressionValue(method = "attackEntityPartFrom", at = @At(value = "INVOKE", target = "Lcom/brandon3055/draconicevolution/entity/guardian/control/IPhase;getIsStationary()Z"))
    private boolean chaosrework$alwaysLastRun(boolean stationary) {
        return stationary && !(Config.on() && ((DraconicGuardianEntity) (Object) this).getArenaOrigin() != null);
    }

    /** Pendant une apparition, il passe sans rien casser. */
    @Inject(method = "destroyBlocksInAABB", at = @At("HEAD"), cancellable = true)
    private void chaosrework$gentle(net.minecraft.world.phys.AABB area, CallbackInfoReturnable<Boolean> cir) {
        if (FightController.harmless((DraconicGuardianEntity) (Object) this)) cir.setReturnValue(false);
    }

    /** Il ne bouscule ni ne mord ses propres Drakelins. */
    @ModifyVariable(method = {"collideWithEntities", "attackEntitiesInList"}, at = @At("HEAD"), argsOnly = true)
    private List<Entity> chaosrework$spareBrood(List<Entity> entities) {
        if (FightController.harmless((DraconicGuardianEntity) (Object) this)) return List.of();
        return entities.stream().filter(e -> !(e instanceof GuardianWither)).toList();
    }
}
