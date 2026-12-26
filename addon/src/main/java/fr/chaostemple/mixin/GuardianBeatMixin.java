package fr.chaostemple.mixin;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import fr.chaostemple.guardian.WingBeat;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Le battement d'origine change de vitesse à chaque tick selon le vol, ce qui fait sauter de grandes ailes. Celui-ci est lissé. */
@Mixin(value = DraconicGuardianEntity.class, remap = false)
public abstract class GuardianBeatMixin implements WingBeat.Flapping {
    @Shadow public float oFlapTime;
    @Shadow public float flapTime;
    @Unique private float chaostemple$before, chaostemple$now, chaostemple$pace = 0.045F;

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void chaostemple$advance(CallbackInfo ci) {
        chaostemple$before = chaostemple$now;
        fr.chaostemple.guardian.GuardianMotion.tick((DraconicGuardianEntity) (Object) this, fr.chaostemple.guardian.GuardianMotion.of((DraconicGuardianEntity) (Object) this));
        if (((DraconicGuardianEntity) (Object) this).isDeadOrDying()) return;
        chaostemple$follow((DraconicGuardianEntity) (Object) this);
        chaostemple$pace = WingBeat.pace(chaostemple$pace, flapTime - oFlapTime);
        chaostemple$now += chaostemple$pace;
        if (chaostemple$now > 64) { // un nombre entier de tours : invisible, et la précision reste bonne après des heures
            chaostemple$now -= 64;
            chaostemple$before -= 64;
        }
    }

    /** Pendant une apparition, le client calcule lui-même la place du Gardien : aucun retard, aucun tremblement. */
    @Unique
    private static void chaostemple$follow(DraconicGuardianEntity self) {
        if (!self.level().isClientSide) return;
        net.minecraft.world.phys.Vec3 at = fr.chaostemple.guardian.Entrance.place(self, fr.chaostemple.guardian.GuardianMotion.elapsed(self) + 1);
        if (at == null) return;
        LerpAccessor lerp = (LerpAccessor) self;
        int steps = lerp.chaostemple$steps();
        if (steps <= 0) {
            self.setPos(at);
            return;
        }
        // Le jeu avance d'une part du chemin restant : on lui donne la cible qui le fait tomber juste.
        lerp.chaostemple$x(self.getX() + (at.x - self.getX()) * steps);
        lerp.chaostemple$y(self.getY() + (at.y - self.getY()) * steps);
        lerp.chaostemple$z(self.getZ() + (at.z - self.getZ()) * steps);
    }

    @Override
    public float chaostemple$beat(float partial) {
        return Mth.lerp(partial, chaostemple$before, chaostemple$now);
    }
}
