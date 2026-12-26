package fr.chaostemple.mixin;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianPartEntity;
import fr.chaostemple.guardian.GuardianHitboxes;
import fr.chaostemple.guardian.GuardianHitboxes.Zone;
import fr.chaostemple.guardian.Resizable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/** Le Gardien est dessiné deux fois plus grand : ses zones de collision suivent, et couvrent aussi hanches, bouts d'ailes et fin de queue. */
@Mixin(value = DraconicGuardianEntity.class, remap = false)
public abstract class GuardianHitboxMixin {
    @Shadow @Final @Mutable private DraconicGuardianPartEntity[] dragonParts;
    @Unique private Vector3f[] chaostemple$centres;

    @Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V", at = @At("RETURN"))
    private void chaostemple$grow(EntityType<?> type, Level level, CallbackInfo ci) {
        DraconicGuardianEntity self = (DraconicGuardianEntity) (Object) this;
        Zone[] zones = Zone.values();
        if (dragonParts.length != GuardianHitboxes.ORIGINAL) return; // un autre mod les a déjà changées : on n'y touche pas
        DraconicGuardianPartEntity[] all = Arrays.copyOf(dragonParts, zones.length);
        String[] names = {"body", "wing", "wing", "tail", "tail"};
        for (int i = GuardianHitboxes.ORIGINAL; i < all.length; i++) all[i] = new DraconicGuardianPartEntity(self, names[i - GuardianHitboxes.ORIGINAL], zones[i].width, zones[i].height);
        for (int i = 0; i < all.length; i++) ((Resizable) all[i]).chaostemple$resize(zones[i].width, zones[i].height);
        dragonParts = all;
        // Le jeu réserve un numéro par zone : il en faut maintenant davantage à la suite.
        self.setId(EntityCounterAccessor.chaostemple$counter().getAndAdd(all.length + 1) + 1);
    }

    @Inject(method = "setPartPosition", at = @At("HEAD"), cancellable = true)
    private void chaostemple$follow(DraconicGuardianPartEntity part, double x, double y, double z, CallbackInfo ci) {
        Zone[] zones = Zone.values();
        if (dragonParts.length != zones.length) return;
        if (chaostemple$centres == null || part == dragonParts[Zone.BODY.ordinal()]) chaostemple$centres = GuardianHitboxes.centres((DraconicGuardianEntity) (Object) this);
        for (int i = 0; i < GuardianHitboxes.ORIGINAL; i++) if (dragonParts[i] == part) chaostemple$put(i, zones[i]);
        if (part == dragonParts[Zone.TAIL3.ordinal()]) for (int i = GuardianHitboxes.ORIGINAL; i < zones.length; i++) chaostemple$put(i, zones[i]);
        ci.cancel();
    }

    @Unique
    private void chaostemple$put(int i, Zone zone) {
        DraconicGuardianEntity self = (DraconicGuardianEntity) (Object) this;
        Vector3f c = chaostemple$centres[i];
        dragonParts[i].setPos(self.getX() + c.x, self.getY() + c.y - zone.height / 2, self.getZ() + c.z);
    }

    /** Le frottement contre les blocs garde l'ampleur d'origine, sinon le dragon serait freiné près du sol. */
    @ModifyVariable(method = "destroyBlocksInAABB", at = @At("HEAD"), argsOnly = true)
    private AABB chaostemple$sameWake(AABB area) {
        return area.deflate(area.getXsize() * 0.22, area.getYsize() * 0.22, area.getZsize() * 0.22);
    }
}
