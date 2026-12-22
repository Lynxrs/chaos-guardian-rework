package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.control.StartPhase;
import com.chaosrework.FightController;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Attaques de base : elles visent le joueur marqué, et une pause minimale les sépare. */
@Mixin(value = StartPhase.class, remap = false)
public abstract class StartPhaseMixin {
    /** « Faux » laisse le Gardien voler ; sa colère reste pleine, donc il attaque dès la fin de la pause. */
    @Inject(method = "startNextAttack", at = @At("HEAD"), cancellable = true)
    private void chaosrework$pause(CallbackInfoReturnable<Boolean> cir) {
        if (FightController.baseAttackTooSoon(((PhaseAccessor) this).chaosrework$getGuardian())) cir.setReturnValue(false);
    }

    @ModifyArg(method = "startNextAttack", at = @At(value = "INVOKE",
            target = "Lcom/brandon3055/draconicevolution/entity/guardian/control/IPhase;targetPlayer(Lnet/minecraft/world/entity/player/Player;)V"))
    private Player chaosrework$target(Player original) {
        return FightController.overrideTarget(((PhaseAccessor) this).chaosrework$getGuardian(), original);
    }

    @ModifyVariable(method = "attackPlayer", at = @At("HEAD"), argsOnly = true)
    private Player chaosrework$attackTarget(Player original) {
        return FightController.overrideTarget(((PhaseAccessor) this).chaosrework$getGuardian(), original);
    }
}
