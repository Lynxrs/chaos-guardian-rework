package fr.chaostemple.client;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import fr.chaostemple.ChaosTemple;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import org.joml.Vector3f;

/** Textures du chaos liquide, et ce qu'on voit la tête dessous : une brume de sa couleur. */
final class LiquidLook implements IClientFluidTypeExtensions {
    private final ResourceLocation still, flow;
    private final float red, green, blue;

    LiquidLook(String name, float red, float green, float blue) {
        still = ResourceLocation.fromNamespaceAndPath(ChaosTemple.ID, "block/" + name + "_still");
        flow = ResourceLocation.fromNamespaceAndPath(ChaosTemple.ID, "block/" + name + "_flow");
        this.red = red;
        this.green = green;
        this.blue = blue;
    }

    @Override
    public ResourceLocation getStillTexture() { return still; }

    @Override
    public ResourceLocation getFlowingTexture() { return flow; }

    @Override
    public Vector3f modifyFogColor(Camera camera, float partial, ClientLevel level, int distance, float darken, Vector3f color) { return new Vector3f(red, green, blue); }

    @Override
    public void modifyFogRender(Camera camera, FogRenderer.FogMode mode, float distance, float partial, float near, float far, FogShape shape) {
        RenderSystem.setShaderFogStart(-2);
        RenderSystem.setShaderFogEnd(14);
    }
}
