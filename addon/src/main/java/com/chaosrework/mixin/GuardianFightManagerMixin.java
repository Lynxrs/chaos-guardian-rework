package com.chaosrework.mixin;

import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import com.chaosrework.Config;
import com.brandon3055.draconicevolution.world.ShieldedServerBossInfo;
import com.brandon3055.draconicevolution.entity.GuardianCrystalEntity;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.GuardianFightManager;
import com.chaosrework.FightController;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GuardianFightManager.class, remap = false)
public abstract class GuardianFightManagerMixin {
    /** active_crystal_only : un cristal non actif reste stable face au Gardien et aux dégâts chaotiques. */
    @Inject(method = "getCrystalDamageModifier", at = @At("HEAD"), cancellable = true)
    private void chaosrework$onlyActive(GuardianCrystalEntity crystal, DamageSource source, CallbackInfoReturnable<Float> cir) {
        if (FightController.blockCrystalDestabilize((GuardianFightManager) (Object) this, crystal, source)) {
            cir.setReturnValue(crystal.getUnstableTime() > 0 ? 1.0F : 0.0F);
        }
    }

    @Inject(method = "onCrystalAttacked", at = @At("TAIL"))
    private void chaosrework$crystalAttacked(GuardianCrystalEntity crystal, DamageSource source, float damage, boolean destroyed, CallbackInfo ci) {
        if (destroyed) FightController.onCrystalDestroyed((GuardianFightManager) (Object) this, crystal);
    }

    @Shadow
    @Final
    private ShieldedServerBossInfo bossInfo;

    /** Le brouillard de boss de DE noyait l'arène dans le noir pour qui joue sans shaders. Rien n'est envoyé tant que la valeur ne change pas. */
    @Inject(method = "tick", at = @At("HEAD"))
    private void chaosrework$fog(CallbackInfo ci) {
        bossInfo.setCreateWorldFog(!Config.on() || Config.BOSS_FOG.get());
    }

    /** DE fabrique un autre Gardien s'il ne revoit pas le sien assez vite : tant que l'île n'est pas entièrement chargée, il est peut-être encore en route. */
    @Inject(method = "findOrCreateGuardian", at = @At("HEAD"), cancellable = true)
    private void chaosrework$patience(CallbackInfo ci) {
        if (!FightController.islandLoaded((GuardianFightManager) (Object) this)) ci.cancel();
    }

    @Inject(method = "processDragonDeath", at = @At("HEAD"))
    private void chaosrework$death(DraconicGuardianEntity guardian, CallbackInfo ci) {
        FightController.onGuardianDefeated(guardian);
    }
}
