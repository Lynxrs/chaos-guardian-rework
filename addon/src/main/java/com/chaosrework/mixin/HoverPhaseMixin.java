package com.chaosrework.mixin;

import com.brandon3055.draconicevolution.entity.guardian.control.HoverPhase;
import com.chaosrework.FightController;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Quand c'est nous qui le tenons, DE ne le pousse plus et surtout ne le fait plus tourner : pendant un piqué, il pivotait sur lui-même. */
@Mixin(value = HoverPhase.class, remap = false)
public abstract class HoverPhaseMixin {
    @Inject(method = "getTargetLocation", at = @At("HEAD"), cancellable = true)
    private void chaosrework$still(CallbackInfoReturnable<Vec3> cir) {
        if (FightController.holds(((PhaseAccessor) this).chaosrework$getGuardian())) cir.setReturnValue(null);
    }
}
