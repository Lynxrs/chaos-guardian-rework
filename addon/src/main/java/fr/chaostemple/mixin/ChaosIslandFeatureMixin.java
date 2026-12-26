package fr.chaostemple.mixin;

import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.world.ChaosIslandFeature;
import fr.chaostemple.arena.TempleBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remplace les piliers des cristaux par les tours du temple. Position et cage du cristal inchangées. */
@Mixin(value = ChaosIslandFeature.class, remap = false)
public class ChaosIslandFeatureMixin {
    @Inject(method = "generateObelisk", at = @At("HEAD"), cancellable = true)
    private static void chaostemple$tower(ServerLevel level, BlockPos crystal, RandomSource rand, CallbackInfo ci) {
        if (DEConfig.chaosIslandVoidMode) return;
        TempleBuilder.raiseTower(level, crystal, rand);
        ci.cancel();
    }
}
