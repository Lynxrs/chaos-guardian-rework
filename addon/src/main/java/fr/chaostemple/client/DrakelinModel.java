package fr.chaostemple.client;

import com.brandon3055.draconicevolution.entity.guardian.GuardianWither;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Le Drakelin : un petit dragon à trois têtes. Les têtes suivent leurs propres cibles, comme celles d'un Wither. */
class DrakelinModel extends EntityModel<GuardianWither> {
    private static final int NECK = 5, SIDE = 4, TAIL = 9;
    /** Têtes : celle du milieu, celle de sa gauche, celle de sa droite. */
    private static final String[] NAMES = {"neck", "left", "right"};

    private final ModelPart root, body, hips;
    private final ModelPart[][] necks = new ModelPart[3][];
    private final ModelPart[] heads = new ModelPart[3], jaws = new ModelPart[3], tail = new ModelPart[TAIL], wings = new ModelPart[2], tips = new ModelPart[2], thighs = new ModelPart[2], shins = new ModelPart[2], feet = new ModelPart[2], arms = new ModelPart[2], hands = new ModelPart[2];

    /** Réglages de l'instant : cap et hauteur du regard de chaque tête (radians), ouverture des gueules, vitesse de vol. */
    final float[] yaw = new float[3], pitch = new float[3], open = new float[3];
    float speed;

    DrakelinModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        hips = body.getChild("hips");
        for (int h = 0; h < 3; h++) {
            necks[h] = new ModelPart[h == 0 ? NECK : SIDE];
            ModelPart at = body;
            for (int i = 0; i < necks[h].length; i++) necks[h][i] = at = at.getChild(NAMES[h] + i);
            heads[h] = at.getChild(NAMES[h] + "_head");
            jaws[h] = heads[h].getChild(NAMES[h] + "_head_jaw");
        }
        ModelPart at = hips;
        for (int i = 0; i < TAIL; i++) tail[i] = at = at.getChild("tail" + i);
        for (int s = 0; s < 2; s++) {
            String q = s == 0 ? "l" : "r";
            wings[s] = body.getChild(q + "wing");
            tips[s] = wings[s].getChild(q + "wing2");
            thighs[s] = hips.getChild(q + "thigh");
            shins[s] = thighs[s].getChild(q + "shin");
            feet[s] = shins[s].getChild(q + "foot");
            arms[s] = body.getChild(q + "arm");
            hands[s] = arms[s].getChild(q + "hand");
        }
    }

    @Override
    public void setupAnim(GuardianWither wither, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - wither.tickCount;
        float facing = Mth.rotLerp(partial, wither.yBodyRotO, wither.yBodyRot);
        for (int h = 0; h < 3; h++) {
            yaw[h] = (h == 0 ? headYaw : Mth.wrapDegrees(wither.getHeadYRot(h - 1) - facing)) * Mth.DEG_TO_RAD;
            pitch[h] = (h == 0 ? headPitch : wither.getHeadXRot(h - 1)) * Mth.DEG_TO_RAD;
            boolean hunting = wither.getAlternativeTarget(h) > 0;
            open[h] = hunting ? (float) Math.pow(Math.max(0, Mth.sin(age * 0.157F + h * 2.1F)), 5) : 0;
        }
        speed = (float) Mth.clamp(wither.getDeltaMovement().horizontalDistance() * 2.2, 0, 1);
        animate(age);
    }

    /** Toute l'animation, à partir de l'âge et des réglages. */
    void animate(float age) {
        float beat = age * Mth.TWO_PI / 20, flap = Mth.sin(beat), slow = age * Mth.TWO_PI / 40;
        body.y = 3 - 1.6F * Mth.cos(beat - 0.5F);
        body.xRot = 0.42F * speed - 0.05F * flap;
        body.zRot = 0.04F * Mth.sin(slow);
        hips.xRot = -0.12F + 0.05F * Mth.sin(beat + 0.8F);
        for (int h = 0; h < 3; h++) {
            int n = necks[h].length;
            float side = h == 0 ? 0 : h == 1 ? 1 : -1, turn = Mth.clamp(yaw[h], -1.35F, 1.35F), look = Mth.clamp(pitch[h], -0.9F, 0.9F), snap = open[h];
            for (int i = 0; i < n; i++) {
                float t = i / (float) (n - 1), wave = 0.07F * Mth.sin(slow + h * 2.1F - i * 0.75F);
                // Cou en S : il monte, puis revient à l'horizontale ; il se détend d'un coup quand la gueule crache.
                necks[h][i].xRot = (h == 0 ? Mth.lerp(t, -0.72F, 0.5F) : Mth.lerp(t, -0.5F, 0.3F)) + wave + look * 0.14F * t - body.xRot * (i == 0 ? 0.7F : 0) + snap * Mth.lerp(t, 0.22F, -0.12F);
                necks[h][i].yRot = side * (i == 0 ? -0.62F : 0.13F) + turn * 0.17F * t + 0.05F * Mth.sin(slow * 2 + h * 1.7F - i * 0.6F);
                necks[h][i].zRot = 0;
            }
            heads[h].xRot = (h == 0 ? 0.42F : 0.36F) + look * 0.6F - snap * 0.35F;
            heads[h].yRot = side * 0.2F + turn * 0.55F;
            heads[h].zRot = 0.06F * Mth.sin(slow + h * 1.3F);
            jaws[h].xRot = 0.14F + 0.05F * Mth.sin(slow * 2 + h) + 0.75F * snap;
        }
        for (int i = 0; i < TAIL; i++) {
            tail[i].xRot = (i < 3 ? -0.13F : 0.11F) + 0.06F * Mth.sin(beat - i * 0.55F) - 0.03F * speed;
            tail[i].yRot = 0.15F * Mth.sin(slow - i * 0.5F);
        }
        for (int s = 0; s < 2; s++) {
            int m = s == 0 ? 1 : -1;
            wings[s].zRot = -m * (0.32F + 0.62F * flap);
            wings[s].yRot = -m * (0.12F + 0.14F * Mth.cos(beat) + 0.3F * speed);
            wings[s].xRot = -0.16F * Mth.cos(beat);
            tips[s].zRot = m * (0.34F - 0.6F * Mth.sin(beat - 1.05F));
            tips[s].yRot = -m * (0.2F + 0.16F * Mth.cos(beat - 0.6F));
            float kick = 0.09F * Mth.sin(beat + s * 0.6F);
            thighs[s].xRot = 0.15F + kick + 0.45F * speed;
            thighs[s].zRot = -m * 0.12F;
            shins[s].xRot = 0.55F - kick;
            feet[s].xRot = 0.35F + kick;
            arms[s].xRot = -0.25F + 0.08F * Mth.sin(beat + s) + 0.3F * speed;
            arms[s].zRot = -m * 0.16F;
            hands[s].xRot = 0.35F;
        }
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer out, int light, int overlay, int colour) {
        root.render(pose, out, light, overlay, colour);
    }
}
