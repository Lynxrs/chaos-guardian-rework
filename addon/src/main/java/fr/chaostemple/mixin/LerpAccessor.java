package fr.chaostemple.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Déplacement que le client est en train de rattraper : pendant une scène, il est calculé sur place. */
@Mixin(LivingEntity.class)
public interface LerpAccessor {
    @Accessor("lerpSteps")
    int chaostemple$steps();

    @Accessor("lerpX")
    void chaostemple$x(double x);

    @Accessor("lerpY")
    void chaostemple$y(double y);

    @Accessor("lerpZ")
    void chaostemple$z(double z);
}
