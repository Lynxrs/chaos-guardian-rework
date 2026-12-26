package fr.chaostemple.mixin;

import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.draconicevolution.blocks.tileentity.TileChaosCrystal;
import fr.chaostemple.arena.EyeOpening;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Le cristal sait quand son Gardien est vaincu, quel que soit le mod de combat : c'est lui qui fait ouvrir l'oeil. */
@Mixin(value = TileChaosCrystal.class, remap = false)
public class ChaosCrystalMixin {
    @Shadow public int tick;
    @Shadow @Final public ManagedBool guardianDefeated;

    @Inject(method = "tick", at = @At("TAIL"))
    private void chaostemple$open(CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (tick % 20 == 0 && guardianDefeated.get() && self.getLevel() instanceof ServerLevel level && level.dimension() == Level.END) EyeOpening.start(level, self.getBlockPos());
    }
}
