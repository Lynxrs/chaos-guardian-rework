package fr.chaostemple.client;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.GuardianWither;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.chaostemple.ChaosTemple;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EnergySwirlLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Apparence du Drakelin. Sa couleur suit celle du Gardien : violet, orange, puis rouge. */
class DrakelinRenderer extends MobRenderer<GuardianWither, DrakelinModel> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(ChaosTemple.ID, "drakelin"), "main"), SHIELD = new ModelLayerLocation(LAYER.getModel(), "shield");
    static final float SIZE = 0.95F;
    private static final ResourceLocation SWIRL = ResourceLocation.withDefaultNamespace("textures/entity/wither/wither_armor.png");
    private static final ResourceLocation[] SKIN = new ResourceLocation[3], GLOW = new ResourceLocation[3];

    static {
        for (GuardianStage s : GuardianStage.values()) {
            String path = "textures/entity/drakelin_" + s.name().toLowerCase(Locale.ROOT);
            SKIN[s.ordinal()] = ResourceLocation.fromNamespaceAndPath(ChaosTemple.ID, path + ".png");
            GLOW[s.ordinal()] = ResourceLocation.fromNamespaceAndPath(ChaosTemple.ID, path + "_glow.png");
        }
    }

    DrakelinRenderer(EntityRendererProvider.Context context) {
        super(context, new DrakelinModel(context.bakeLayer(LAYER)), 1.1F);
        addLayer(new Embers(this));
        addLayer(new Shield(this, new DrakelinModel(context.bakeLayer(SHIELD))));
    }

    /** La couleur du moment, cherchée une seule fois par tick pour tous les Drakelins. */
    private static int stage(Level level) {
        long tick = level.getGameTime();
        if (tick == lookedAt) return stage;
        lookedAt = tick;
        stage = GuardianStage.DRACONIC.ordinal();
        if (Minecraft.getInstance().level != null) for (Entity e : Minecraft.getInstance().level.entitiesForRendering())
            if (e instanceof DraconicGuardianEntity g) { stage = GuardianStage.view(g).shown(g.tickCount).ordinal(); break; }
        return stage;
    }

    private static long lookedAt = -1;
    private static int stage;

    @Override
    public ResourceLocation getTextureLocation(GuardianWither wither) {
        return SKIN[stage(wither.level())];
    }

    @Override
    protected int getBlockLightLevel(GuardianWither wither, BlockPos pos) {
        return 15;
    }

    @Override
    protected void scale(GuardianWither wither, PoseStack pose, float partial) {
        int born = wither.getInvulnerableTicks();
        float size = born > 0 ? SIZE * (1 - (born - partial) / 220 * 0.3F) : SIZE;
        pose.scale(size, size, size);
    }

    /** Yeux, coeur, cornes et braises : ils brillent dans le noir et battent doucement. */
    private static final class Embers extends RenderLayer<GuardianWither, DrakelinModel> {
        Embers(RenderLayerParent<GuardianWither, DrakelinModel> parent) { super(parent); }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, GuardianWither wither, float swing, float amount, float partial, float age, float yaw, float pitch) {
            if (wither.isInvisible()) return;
            int c = Mth.floor(255 * (0.8F + 0.2F * Mth.sin(age * 0.12F + wither.getId())));
            getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(GLOW[stage(wither.level())])), light, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, c, c, c));
        }
    }

    /** Sous la moitié de sa vie, les flèches ne l'atteignent plus : le même voile que sur un Wither. */
    private static final class Shield extends EnergySwirlLayer<GuardianWither, DrakelinModel> {
        private final DrakelinModel model;

        Shield(RenderLayerParent<GuardianWither, DrakelinModel> parent, DrakelinModel model) {
            super(parent);
            this.model = model;
        }

        @Override protected float xOffset(float age) { return Mth.cos(age * 0.02F) * 3; }
        @Override protected ResourceLocation getTextureLocation() { return SWIRL; }
        @Override protected EntityModel<GuardianWither> model() { return model; }
    }
}
