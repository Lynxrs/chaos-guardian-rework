package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.control.LaserBeamPhase;
import com.brandon3055.draconicevolution.network.DraconicNetwork;
import codechicken.lib.vec.Vector3;
import com.chaosrework.Config;
import com.chaosrework.FightController;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LaserBeamPhase.class, remap = false)
public abstract class LaserBeamPhaseMixin {
    /** Au début d'un laser : cible (balise ou hasard) et durée de charge. */
    @Inject(method = "initPhase", at = @At("TAIL"))
    private void chaosrework$init(CallbackInfo ci) {
        FightController.onLaserInit((LaserBeamPhase) (Object) this);
    }

    /** Il se tourne vers sa cible, il ne se retourne plus d'un coup. */
    @ModifyArg(method = "serverTick", at = @At(value = "INVOKE", target = "Lcom/brandon3055/draconicevolution/entity/guardian/DraconicGuardianEntity;setYRot(F)V"))
    private float chaosrework$face(float yaw) {
        return Config.on() ? Mth.approachDegrees(((PhaseAccessor) this).chaosrework$getGuardian().getYRot(), yaw, 9) : yaw;
    }

    /** Le rayon part de sa vraie gueule, et c'est de là qu'on regarde si un mur protège. */
    @ModifyArg(method = "serverTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private ClipContext chaosrework$sight(ClipContext original) {
        return FightController.laserSight((LaserBeamPhase) (Object) this, original);
    }

    /** Notre rayon à la place des particules d'origine. */
    @Redirect(method = "serverTick", at = @At(value = "INVOKE", target = "Lcom/brandon3055/draconicevolution/network/DraconicNetwork;sendGuardianBeam(Lnet/minecraft/world/level/Level;Lcodechicken/lib/vec/Vector3;Lcodechicken/lib/vec/Vector3;F)V"))
    private void chaosrework$beam(Level level, Vector3 source, Vector3 target, float power) {
        if (!FightController.onLaserBeam((LaserBeamPhase) (Object) this, target.vec3())) DraconicNetwork.sendGuardianBeam(level, source, target, power);
    }

    /** Gardien rabaissé et anchor_keeps_vulnerable : il reste vulnérable. */
    @Inject(method = "isInvulnerable", at = @At("RETURN"), cancellable = true)
    private void chaosrework$invulnerable(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && FightController.forceVulnerable(((PhaseAccessor) this).chaosrework$getGuardian())) {
            cir.setReturnValue(false);
        }
    }
}
