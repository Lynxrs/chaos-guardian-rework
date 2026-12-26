package fr.chaostemple.client;

import com.brandon3055.draconicevolution.init.DEContent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class ChaosTempleClient {
    private ChaosTempleClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) -> {
            e.registerLayerDefinition(GuardianRenderer.LAYER, GuardianGeometry::create);
            e.registerLayerDefinition(DrakelinRenderer.LAYER, () -> DrakelinGeometry.create(net.minecraft.client.model.geom.builders.CubeDeformation.NONE));
            e.registerLayerDefinition(DrakelinRenderer.SHIELD, () -> DrakelinGeometry.create(new net.minecraft.client.model.geom.builders.CubeDeformation(0.4F)));
        });
        // Priorité basse : passe après l'enregistrement de Draconic Evolution et le remplace.
        modBus.addListener(EventPriority.LOWEST, (EntityRenderersEvent.RegisterRenderers e) ->
        {
            e.registerEntityRenderer(DEContent.ENTITY_DRACONIC_GUARDIAN.get(), GuardianRenderer::new);
            e.registerEntityRenderer(fr.chaostemple.guardian.Drakelin.TYPE.get(), DrakelinRenderer::new);
            e.registerEntityRenderer(DEContent.ENTITY_GUARDIAN_PROJECTILE.get(), CometRenderer::new);
        });
        modBus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) -> {
            e.registerFluidType(new LiquidLook("chaos_liquid", 0.24F, 0.05F, 0.46F), fr.chaostemple.ChaosFluid.LIQUID_TYPE.get());
            e.registerFluidType(new LiquidLook("molten_chaos", 0.72F, 0.24F, 0.03F), fr.chaostemple.ChaosFluid.MOLTEN_TYPE.get());
        });
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            net.minecraft.client.renderer.Sheets.addWoodType(fr.chaostemple.DraconiumWood.TYPE);
            for (net.minecraft.world.level.material.Fluid f : new net.minecraft.world.level.material.Fluid[]{fr.chaostemple.ChaosFluid.LIQUID.get(), fr.chaostemple.ChaosFluid.MOLTEN.get()})
                net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(f, net.minecraft.client.renderer.RenderType.translucent());
        }));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post e) -> fr.chaostemple.guardian.GrabPacket.hold(net.minecraft.client.Minecraft.getInstance().player));
        NeoForge.EVENT_BUS.addListener(GuardianVoice::replace);
        NeoForge.EVENT_BUS.addListener(GuardianVoice::tick);
    }
}
