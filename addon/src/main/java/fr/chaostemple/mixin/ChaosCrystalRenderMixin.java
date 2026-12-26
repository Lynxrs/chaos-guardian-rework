package fr.chaostemple.mixin;

import com.brandon3055.draconicevolution.blocks.tileentity.TileChaosCrystal;
import com.brandon3055.draconicevolution.client.render.tile.RenderTileChaosCrystal;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Le cristal du chaos n'apparaît qu'à la fin du combat. Le bloc reste là : Draconic Evolution en a besoin pour lancer le combat. */
@Mixin(value = RenderTileChaosCrystal.class, remap = false)
public class ChaosCrystalRenderMixin {
    @Inject(method = "render(Lcom/brandon3055/draconicevolution/blocks/tileentity/TileChaosCrystal;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("HEAD"), cancellable = true)
    private void chaostemple$hidden(TileChaosCrystal tile, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay, CallbackInfo ci) {
        if (tile.getLevel() != null && tile.getLevel().dimension() == Level.END && !tile.guardianDefeated.get()) ci.cancel();
    }
}
