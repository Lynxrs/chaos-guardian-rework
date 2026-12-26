package fr.chaostemple.mixin;

import com.brandon3055.draconicevolution.entity.guardian.control.GroundEffectPhase;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fr.chaostemple.guardian.Drakelin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** L'attaque multi-étapes de DE appelle (et renvoie) des Drakelins au lieu de Guardian Withers. */
@Mixin(value = GroundEffectPhase.class, remap = false)
public abstract class DrakelinSummonMixin {
    @ModifyExpressionValue(method = {"serverTick", "summonWither"}, at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/registries/DeferredHolder;get()Ljava/lang/Object;"))
    private Object chaostemple$drakelin(Object guardianWither) {
        return Drakelin.TYPE.get();
    }

    @ModifyConstant(method = "summonWither", constant = @Constant(stringValue = "entity.draconicevolution.guardian_wither"))
    private String chaostemple$name(String key) {
        return "entity.betterchaosguardian.drakelin";
    }
}
