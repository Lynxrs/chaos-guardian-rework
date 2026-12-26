package fr.chaostemple.mixin;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianPartEntity;
import fr.chaostemple.guardian.Resizable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DraconicGuardianPartEntity.class, remap = false)
public class GuardianPartMixin implements Resizable {
    @Unique private EntityDimensions chaostemple$size;

    @Override
    public void chaostemple$resize(float width, float height) {
        chaostemple$size = EntityDimensions.scalable(width, height);
        ((Entity) (Object) this).refreshDimensions();
    }

    @Inject(method = "getDimensions", at = @At("HEAD"), cancellable = true)
    private void chaostemple$size(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        if (chaostemple$size != null) cir.setReturnValue(chaostemple$size);
    }
}
