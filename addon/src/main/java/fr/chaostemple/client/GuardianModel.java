package fr.chaostemple.client;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.chaostemple.guardian.Pose;
import fr.chaostemple.guardian.WingBeat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;

/**
 * Squelette animé du Gardien. Les articulations principales (cou, corps, ailes, pattes, queue) gardent
 * les proportions du modèle d'origine : les zones de collision du combat restent alignées avec ce que l'on voit.
 */
public class GuardianModel {
    /** État figé pour une image : la même pose sert à toutes les passes (peau, lueur, bouclier). */
    public static final class Frame {
        /** Lacet et altitude passés du dragon, indices 0 à 23. */
        public final double[][] trail = new double[24][];
        /** Décalage vertical du cou (0 à 4) et de la tête (5). */
        public final float[] neckLift = new float[6];
        /** Hurlement, 0 à 1 : gueule ouverte, cou dressé, corps qui tremble. */
        public float flap, age, roar;
        /** Geste d'attaque en cours, voir GuardianMotion. */
        public float[] pose = Pose.REST;
        /** Scène des cristaux : où se trouve chaque morceau du corps tant qu'il n'est pas accroché (voir PIECES) ; nul le reste du temps. */
        public org.joml.Matrix4f[] pieces;
    }

    /** Morceaux du corps, dans l'ordre où ils arrivent. */
    static final int PIECES = 14, CORE = 0, BODY = 1, LOIN = 2, PELVIS = 3, TAIL_ROOT = 4, NECKS = 5, HIND_LEFT = 6, HIND_RIGHT = 7, FRONT_LEFT = 8, FRONT_RIGHT = 9, TAIL_END = 10, HEAD = 11, WING_LEFT = 12, WING_RIGHT = 13;

    private static void draw(Frame f, int piece, ModelPart part, PoseStack pose, VertexConsumer out, int light, int overlay, int colour) {
        org.joml.Matrix4f way = f.pieces == null ? null : f.pieces[piece];
        if (way == null) {
            part.render(pose, out, light, overlay, colour);
            return;
        }
        if (Math.abs(way.m11()) < 1.0E-4F) return; // pas encore parti
        pose.pushPose();
        org.joml.Matrix4f here = pose.last().pose();
        here.set(new org.joml.Matrix4f(way).mul(here));
        pose.last().normal().set(new org.joml.Matrix3f().set(way.getNormalizedRotation(new org.joml.Quaternionf())).mul(pose.last().normal()));
        part.render(pose, out, light, overlay, colour);
        pose.popPose();
    }

    private static final float RAD = Mth.DEG_TO_RAD, TURN = Mth.TWO_PI;
    private static final int NECK = Pose.NECK, TAIL = Pose.TAIL;

    private final Loose[] rings = new Loose[2], plates = new Loose[14];

    /** Partie détachée du corps, avec sa pose de repos. */
    private record Loose(ModelPart part, PartPose rest) {
        Loose(ModelPart part) { this(part, part.storePose()); }
    }

    private final ModelPart head, jaw, gem, neck, tail, tailTip, body, loin, pelvis, core, coreShell, halo;
    private final Side left, right;

    private record Side(ModelPart wing, ModelPart wingTip, ModelPart front, ModelPart frontTip, ModelPart frontFoot,
                        ModelPart hind, ModelPart hindTip, ModelPart hock, ModelPart hindFoot, ModelPart shoulder, float sign) {
        static Side of(ModelPart root, String s, float sign) {
            ModelPart wing = root.getChild(s + "_wing"), front = root.getChild(s + "_front_leg"), hind = root.getChild(s + "_hind_leg");
            ModelPart frontTip = front.getChild(s + "_front_leg_tip"), hindTip = hind.getChild(s + "_hind_leg_tip"), hock = hindTip.getChild(s + "_hind_hock");
            return new Side(wing, wing.getChild(s + "_wing_tip"), front, frontTip, frontTip.getChild(s + "_front_foot"),
                    hind, hindTip, hock, hock.getChild(s + "_hind_foot"), root.getChild(s + "_shoulder"), sign);
        }
    }

    public GuardianModel(ModelPart root) {
        head = root.getChild("head");
        jaw = head.getChild("jaw");
        gem = head.getChild("gem");
        neck = root.getChild("neck");
        tail = root.getChild("tail");
        tailTip = root.getChild("tail_tip");
        body = root.getChild("body");
        loin = root.getChild("loin");
        pelvis = root.getChild("pelvis");
        core = body.getChild("core");
        coreShell = core.getChild("core_shell");
        halo = root.getChild("halo");
        for (int i = 0; i < rings.length; i++) rings[i] = new Loose(halo.getChild("ring" + i));
        for (int i = 0; i < plates.length; i++) plates[i] = new Loose((body.hasChild("fl" + i) ? body : loin.hasChild("fl" + i) ? loin : pelvis).getChild("fl" + i));
        left = Side.of(root, "left", 1);
        right = Side.of(root, "right", -1);
    }

    public void render(Frame f, PoseStack pose, VertexConsumer out, int light, int overlay, int colour) {
        float beat = f.flap * TURN;
        float heave = Pose.heave(beat, f.pose);
        float bank = Mth.wrapDegrees((float) (f.trail[5][0] - f.trail[10][0]));

        float[] p = f.pose;
        float shake = Math.max(f.roar, p[Pose.SHAKE]) * 0.03F;

        unmoor(f.age);
        pose.pushPose();
        pose.translate(0, -p[Pose.BODY_UP], 0);
        pose.rotateAround(new org.joml.Quaternionf().rotationYXZ(p[Pose.BODY_YAW], p[Pose.BODY_PITCH], p[Pose.BODY_ROLL]), 0, Pose.PIVOT_Y, Pose.PIVOT_Z);
        pose.translate(shake * Mth.sin(f.age * 3.1F), heave - 2 + shake * Mth.sin(f.age * 3.7F), -3);
        pose.mulPose(Axis.XP.rotationDegrees(heave * 2));

        // Cou : chaque vertèbre suit l'orientation qu'avait le dragon quelques ticks plus tôt.
        float lean = -Pose.lean(bank, p) * RAD;
        float[] at = Pose.root(false, lean, p);
        float[][] spine = Pose.neck(f.trail, f.neckLift, beat, f.roar, p);
        for (int i = 0; i < NECK; i++) {
            neck.xScale = neck.yScale = Pose.neckSize(i);
            link(neck, at, spine[i][0], spine[i][1], spine[i][2]);
            draw(f, NECKS, neck, pose, out, light, overlay, colour);
        }
        head.xScale = head.yScale = head.zScale = Pose.SKULL;
        head.setPos(at[0], at[1], at[2]);
        head.setRotation(spine[NECK][0], spine[NECK][1], spine[NECK][2]);
        jaw.xRot = Math.max(p[Pose.JAW], Mth.lerp(f.roar, (Mth.sin(beat) + 1) * 0.2F, 1.05F + 0.06F * Mth.sin(f.age * 2.9F)));
        head.zRot += p[Pose.HEAD_ROLL] + f.roar * 0.05F * Mth.sin(f.age * 2.3F);
        gem.zRot = Mth.PI / 4 + Mth.sin(f.age * 0.05F) * 0.12F;
        draw(f, HEAD, head, pose, out, light, overlay, colour);

        pose.pushPose();
        pose.translate(0, 1, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(-Pose.lean(bank, p)));
        pose.translate(0, -1, 0);
        core.yRot = Mth.PI / 4 + f.age * 0.05F;
        core.y = 32 + Mth.sin(f.age * 0.07F) * 0.8F;
        coreShell.yRot = -f.age * 0.09F;
        body.xScale = 1 + 0.025F * p[Pose.BREATH];
        if (f.pieces == null) body.render(pose, out, light, overlay, colour);
        else { // le coeur arrive avant le tronc
            core.visible = false;
            draw(f, BODY, body, pose, out, light, overlay, colour);
            core.visible = true;
            pose.pushPose();
            body.translateAndRotate(pose);
            draw(f, CORE, core, pose, out, light, overlay, colour);
            pose.popPose();
        }
        for (int part = 1; part <= 2; part++) {
            pose.pushPose();
            pose.mulPose(Pose.spine(p, part));
            draw(f, part == 1 ? LOIN : PELVIS, part == 1 ? loin : pelvis, pose, out, light, overlay, colour);
            pose.popPose();
        }
        limbs(f, left, p, beat, heave, pose, out, light, overlay, colour);
        limbs(f, right, p, beat, heave, pose, out, light, overlay, colour);
        halo.zRot = f.age * 0.012F;
        halo.xScale = halo.yScale = halo.zScale = 1.14F + Mth.clamp(p[Pose.HALO] * 0.2F, -0.12F, 0.12F);
        halo.y = 11 + Mth.sin(f.age * 0.04F) * 1.5F;
        draw(f, WING_RIGHT, halo, pose, out, light, overlay, colour);
        pose.popPose();

        // Queue : épaisse contre les hanches, elle s'affine jusqu'à la lame de cristal.
        at = Pose.root(true, lean, p);
        spine = Pose.tail(f.trail, beat, p);
        for (int i = 0; i < TAIL; i++) {
            tail.xScale = tail.yScale = Pose.tailSize(i);
            link(tail, at, spine[i][0], spine[i][1] + Mth.PI, spine[i][2]);
            draw(f, i < 4 ? TAIL_ROOT : TAIL_END, tail, pose, out, light, overlay, colour);
        }
        tailTip.setPos(at[0], at[1], at[2]);
        tailTip.setRotation(tail.xRot, tail.yRot, tail.zRot);
        draw(f, TAIL_END, tailTip, pose, out, light, overlay, colour);
        pose.popPose();
    }

    /** Anneaux brisés à contresens, plaques arrachées qui dérivent et frissonnent. */
    private void unmoor(float age) {
        for (int i = 0; i < rings.length; i++) {
            ModelPart ring = rings[i].part;
            PartPose rest = rings[i].rest;
            ring.xRot = rest.xRot + 0.18F * Mth.sin(age * 0.03F + i * 2);
            ring.yRot = rest.yRot + 0.18F * Mth.cos(age * 0.025F + i);
            ring.zRot = (i == 0 ? -0.034F : 0.022F) * age;
        }
        for (int i = 0; i < plates.length; i++) {
            ModelPart plate = plates[i].part;
            PartPose rest = plates[i].rest;
            float drift = Mth.sin(age * 0.09F + i * 1.9F);
            float twitch = Math.max(0, Mth.sin(age * 0.045F + i * 1.7F) - 0.85F) * 8 * Mth.sin(age * 0.8F + i * 2.3F); // un frisson bref, sans saut
            plate.x = rest.x * (1 + 0.1F * drift) + twitch;
            plate.y = rest.y - 1.6F * drift - twitch * 0.6F;
            plate.zRot = rest.zRot + 0.14F * Mth.sin(age * 0.07F + i);
        }
    }

    /** Oriente un maillon de 10 unités à la position courante, puis avance celle-ci jusqu'à son extrémité. */
    private static void link(ModelPart part, float[] at, float xRot, float yRot, float zRot) {
        part.setPos(at[0], at[1], at[2]);
        part.setRotation(xRot, yRot, zRot);
        float flat = Mth.cos(xRot) * 10;
        at[0] -= Mth.sin(yRot) * flat;
        at[1] += Mth.sin(xRot) * 10;
        at[2] -= Mth.cos(yRot) * flat;
    }

    private static void limbs(Frame f, Side s, float[] p, float beat, float heave, PoseStack pose, VertexConsumer out, int light, int overlay, int colour) {
        int side = (int) s.sign;
        s.wing.xScale = s.wing.yScale = s.wing.zScale = Pose.WING;
        s.wing.setRotation(Pose.wing(p, Pose.PITCH, WingBeat.pitch(beat), side), -Pose.wing(p, Pose.SWEEP, WingBeat.sweep(beat), side) * s.sign, -Pose.wing(p, Pose.LIFT, WingBeat.lift(beat), side) * s.sign);
        s.wingTip.zRot = Pose.wing(p, Pose.FOLD, WingBeat.fold(beat), side) * s.sign;
        float tuck = heave * 0.1F;
        float claws = p[Pose.CLAWS], hind = p[Pose.HIND];
        int fore = side > 0 ? 0 : 1, rear = fore + 2;
        s.hind.xRot = Pose.leg(p, rear, 0, 0.8F + tuck - hind);
        s.hindTip.xRot = Pose.leg(p, rear, 1, 0.75F + tuck - hind * 0.4F);
        s.hock.xRot = Pose.leg(p, rear, 2, -0.45F - tuck - hind * 0.2F);
        s.hindFoot.xRot = Pose.toes(p, rear, 1.05F + tuck + hind * 0.5F);
        s.hind.zRot = Pose.splay(p, rear);
        s.front.xRot = Pose.leg(p, fore, 0, 1.3F + tuck - claws * 1.35F);
        s.frontTip.xRot = Pose.leg(p, fore, 1, -0.5F - tuck - claws * 0.35F);
        s.frontFoot.xRot = Pose.leg(p, fore, 2, 0.75F + tuck + claws * 0.7F);
        s.frontFoot.yRot = p[Pose.PALM + fore * 2] * p[Pose.CONTACT + fore];
        s.frontFoot.zRot = p[Pose.PALM + fore * 2 + 1] * p[Pose.CONTACT + fore];
        s.front.zRot = Pose.splay(p, fore);
        s.front.z = -2 + Pose.glide(p, fore);
        // L'omoplate accompagne le bras : elle roule sous la peau à chaque pas.
        float ground = Pose.planted(p, fore), blade = p[Pose.SCAPULA + fore];
        s.shoulder.xRot = Mth.lerp(ground, 0.22F * (s.front.xRot - 0.6F), blade);
        s.shoulder.zRot = s.front.zRot * 0.45F;
        s.shoulder.z = -2 + 0.6F * Pose.glide(p, fore);
        s.shoulder.y = 13 - 1.6F * Math.abs(blade) * ground;
        draw(f, FRONT_LEFT + fore, s.shoulder, pose, out, light, overlay, colour);
        draw(f, WING_LEFT + fore, s.wing, pose, out, light, overlay, colour);
        draw(f, FRONT_LEFT + fore, s.front, pose, out, light, overlay, colour);
        pose.pushPose();
        pose.mulPose(Pose.spine(p, 2));
        draw(f, HIND_LEFT + fore, s.hind, pose, out, light, overlay, colour);
        pose.popPose();
    }
}
