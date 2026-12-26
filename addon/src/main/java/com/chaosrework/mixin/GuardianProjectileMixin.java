package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.GuardianProjectileEntity;
import com.chaosrework.FightController;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Les boules de feu : une vraie explosion du Chaos à l'arrivée, et leur traînée de flammes à la place des particules. */
@Mixin(value = GuardianProjectileEntity.class, remap = false)
public abstract class GuardianProjectileMixin {
    @Inject(method = "detonate", at = @At("HEAD"))
    private void chaosrework$impact(CallbackInfo ci) {
        FightController.onFireball((GuardianProjectileEntity) (Object) this);
    }

    @Inject(method = "getTrailParticle", at = @At("HEAD"), cancellable = true)
    private void chaosrework$trail(CallbackInfoReturnable<ParticleOptions> cir) {
        cir.setReturnValue(null);
    }
}
