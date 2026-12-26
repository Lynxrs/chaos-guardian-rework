package fr.chaostemple.mixin;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import fr.chaostemple.guardian.GuardianMotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Le geste en cours, gardé par le Gardien lui-même des deux côtés. */
@Mixin(value = DraconicGuardianEntity.class, remap = false)
public abstract class GuardianMotionMixin implements GuardianMotion.Moving {
    @Unique private final GuardianMotion.State chaostemple$motion = new GuardianMotion.State();

    @Override
    public GuardianMotion.State chaostemple$motion() {
        return chaostemple$motion;
    }
}
