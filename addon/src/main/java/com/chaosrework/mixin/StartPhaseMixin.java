package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.control.StartPhase;
import com.chaosrework.FightController;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Changement de cible : les attaques de base visent le joueur marqué. */
@Mixin(value = StartPhase.class, remap = false)
public abstract class StartPhaseMixin {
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
