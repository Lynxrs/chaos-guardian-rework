package fr.chaostemple.mixin;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fin plus rapide : l'agonie de dix secondes commence à la quatrième. L'expérience et le butin, donnés à la fin, ne changent pas. */
@Mixin(value = DraconicGuardianEntity.class, remap = false)
public abstract class GuardianDeathMixin {
    @Shadow public int deathTicks;

    /** DE le fait tournoyer de vingt degrés par tick pendant son agonie : il reste face à toi. */
    @ModifyArg(method = "tickDeath", at = @At(value = "INVOKE", target = "Lcom/brandon3055/draconicevolution/entity/guardian/DraconicGuardianEntity;setYRot(F)V"))
    private float chaostemple$steady(float yaw) {
        return ((DraconicGuardianEntity) (Object) this).getYRot();
    }

    @Inject(method = "tickDeath", at = @At("HEAD"))
    private void chaostemple$hurry(CallbackInfo ci) {
        if (deathTicks != 0) return;
        deathTicks = 80; // DeathBlast.DEATH_START
        DraconicGuardianEntity self = (DraconicGuardianEntity) (Object) this;
        if (!self.level().isClientSide && !self.isSilent()) self.level().globalLevelEvent(1028, self.blockPosition(), 0);
    }
}
