package fr.chaostemple.client;

import com.brandon3055.draconicevolution.entity.guardian.GuardianProjectileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Les boules de feu du Gardien sont dessinées avec les autres effets du combat (EffectRenderer) : ici, plus rien. */
final class CometRenderer extends EntityRenderer<GuardianProjectileEntity> {
    CometRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(GuardianProjectileEntity ball, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {}

    @Override
    public ResourceLocation getTextureLocation(GuardianProjectileEntity ball) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
