package fr.chaostemple.guardian;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Zones de collision du Gardien, calées sur le squelette que dessine GuardianModel : mêmes chaînes de vertèbres, même battement
 * d'ailes, même échelle. Tourne sur le serveur comme sur le client, à partir de la position que le dragon avait aux ticks passés.
 */
public final class GuardianHitboxes {
    /** Ordre d'origine, puis cinq zones ajoutées. Largeur et hauteur en blocs. */
    public enum Zone {
        HEAD(5.6F, 5), NECK(5, 5), BODY(7.8F, 7.8F), TAIL1(4, 3.8F), TAIL2(3.8F, 3.6F), TAIL3(3.5F, 3.2F), RIGHT_WING(9.8F, 5.6F), LEFT_WING(9.8F, 5.6F),
        HIPS(7.6F, 8), RIGHT_WINGTIP(9.8F, 5.6F), LEFT_WINGTIP(9.8F, 5.6F), TAIL4(3.4F, 3), TAIL5(5, 4.2F);

        public final float width, height;

        Zone(float width, float height) {
            this.width = width;
            this.height = height;
        }
    }

    public static final int ORIGINAL = 8;
    /** Échelle du dragon et centre de l'agrandissement : partagés avec le rendu. */
    public static final float SIZE = 2, CENTRE = 2.7F;
    private static final float RAD = Mth.DEG_TO_RAD;

    private GuardianHitboxes() {}

    /** Centres des zones, relatifs aux pieds du dragon. */
    public static Vector3f[] centres(DraconicGuardianEntity guardian) {
        double[][] trail = new double[24][];
        for (int i = 0; i < trail.length; i++) trail[i] = guardian.getLatencyPos(i, 1);
        return centres(guardian, trail);
    }

    /** Port du cou selon l'altitude passée ; sur place, il se penche un peu pour regarder en bas. Partagé avec le rendu. */
    public static float[] lift(double[][] trail, float still) {
        float[] lift = new float[6];
        for (int i = 0; i < 5; i++) lift[i] = Mth.lerp(still, (float) (trail[5 - i][1] - trail[6][1]), i * 0.35F);
        lift[5] = 6 * 0.35F * still;
        return lift;
    }

    private static Vector3f[] centres(DraconicGuardianEntity guardian, double[][] trail) {
        return centres(trail, lift(trail, GuardianMotion.still(guardian, 1)), WingBeat.of(guardian, 1), GuardianMotion.sample(guardian, 1));
    }

    /** Entre les mâchoires, relatif aux pieds du dragon : c'est de là que partent rayons et souffles. */
    public static Vector3f muzzle(DraconicGuardianEntity guardian, float partial) {
        double[][] trail = new double[24][];
        for (int i = 0; i < trail.length; i++) trail[i] = guardian.getLatencyPos(i, partial);
        return centres(trail, lift(trail, GuardianMotion.still(guardian, partial)), WingBeat.of(guardian, partial), GuardianMotion.sample(guardian, partial))[Zone.values().length];
    }

    /** Son coeur, relatif aux pieds : au creux de la boule quand il est recroquevillé, sinon dans la poitrine. */
    public static Vector3f heart(DraconicGuardianEntity guardian, float partial, boolean curled) {
        double[][] trail = new double[24][];
        for (int i = 0; i < trail.length; i++) trail[i] = guardian.getLatencyPos(i, partial);
        return heart(centres(trail, lift(trail, GuardianMotion.still(guardian, partial)), WingBeat.of(guardian, partial), GuardianMotion.sample(guardian, partial)), curled);
    }

    /** Au beau milieu de la poitrine, relatif aux pieds. */
    public static Vector3f chest(DraconicGuardianEntity guardian, float partial) {
        double[][] trail = new double[24][];
        for (int i = 0; i < trail.length; i++) trail[i] = guardian.getLatencyPos(i, partial);
        return chest(trail, WingBeat.of(guardian, partial), GuardianMotion.sample(guardian, partial));
    }

    static Vector3f chest(double[][] trail, float flap, float[] p) {
        return point(trunk(trail, flap, p), 0, 15, 8);
    }

    public static Vector3f heart(Vector3f[] c, boolean curled) {
        Vector3f chest = new Vector3f(c[Zone.BODY.ordinal()]).add(c[Zone.HIPS.ordinal()]);
        return curled ? chest.add(c[Zone.HEAD.ordinal()]).add(c[Zone.TAIL3.ordinal()]).div(4) : chest.div(2);
    }

    /** Naissance de la queue, relative aux pieds du dragon, en blocs. */
    static Vector3f croup(double[][] trail, float flap, float[] p) {
        float[] at = Pose.root(true, -Pose.lean(bank(trail), p) * RAD, p);
        return point(world(trail, flap * Mth.TWO_PI, p), at[0], at[1], at[2]);
    }

    /** Les zones dans l'ordre, puis la gueule. */
    public static Vector3f[] centres(double[][] trail, float[] lift, float flap, float[] p) {
        Vector3f[] out = new Vector3f[Zone.values().length + 1];
        float beat = flap * Mth.TWO_PI, bank = bank(trail);
        Matrix4f world = world(trail, beat, p);

        float lean = -Pose.lean(bank, p) * RAD;
        float[] at = Pose.root(false, lean, p);
        float[][] neck = Pose.neck(trail, lift, beat, 0, p);
        for (int i = 0; i < Pose.NECK; i++) {
            if (i == 3) out[Zone.NECK.ordinal()] = point(world, at[0], at[1], at[2]);
            link(at, neck[i][0], neck[i][1]);
        }
        Matrix4f head = new Matrix4f(world).translate(at[0] / 16, at[1] / 16, at[2] / 16)
                .rotateZYX(neck[Pose.NECK][2] + p[Pose.HEAD_ROLL], neck[Pose.NECK][1], neck[Pose.NECK][0]);
        out[Zone.HEAD.ordinal()] = point(head, 0, -3 * Pose.SKULL, -8 * Pose.SKULL);
        out[Zone.values().length] = point(head, 0, 5 * Pose.SKULL, -22 * Pose.SKULL);

        Matrix4f trunk = trunk(world, bank, p);
        out[Zone.BODY.ordinal()] = point(trunk, 0, 15, 6);
        out[Zone.HIPS.ordinal()] = point(new Matrix4f(trunk).mul(Pose.spine(p, 2)), 0, 18, 51);
        for (int side = -1; side <= 1; side += 2) { // l'épaule, puis le coude
            Matrix4f wing = new Matrix4f(trunk).translate(side * 18 / 16F, 0, 3 / 16F).scale(Pose.WING)
                    .rotateZYX(-Pose.wing(p, Pose.LIFT, WingBeat.lift(beat), side) * side, -Pose.wing(p, Pose.SWEEP, WingBeat.sweep(beat), side) * side, Pose.wing(p, Pose.PITCH, WingBeat.pitch(beat), side));
            Matrix4f tip = new Matrix4f(wing).translate(side * 56 / 16F, 0, 0).rotateZ(Pose.wing(p, Pose.FOLD, WingBeat.fold(beat), side) * side);
            out[(side > 0 ? Zone.LEFT_WING : Zone.RIGHT_WING).ordinal()] = point(wing, side * 30, 0, 22);
            out[(side > 0 ? Zone.LEFT_WINGTIP : Zone.RIGHT_WINGTIP).ordinal()] = point(tip, side * 26, 0, 20);
        }

        at = Pose.root(true, lean, p);
        float[][] links = Pose.tail(trail, beat, p);
        Zone[] tail = {Zone.TAIL1, Zone.TAIL2, Zone.TAIL3, Zone.TAIL4, Zone.TAIL5};
        int next = 0;
        for (int i = 0; i <= Pose.TAIL; i++) {
            if (i == 1 || i == 4 || i == 6 || i == 9 || i == 12) out[tail[next++].ordinal()] = point(world, at[0], at[1], at[2]);
            if (i < Pose.TAIL) link(at, links[i][0], links[i][1] + Mth.PI);
        }
        return out;
    }

    /** Pointes des ailes, gauche puis droite, dans le repère de l'entité. */
    static Vector3f[] tips(double[][] trail, float flap, float[] p) {
        float beat = flap * Mth.TWO_PI;
        Matrix4f trunk = trunk(trail, flap, p);
        Vector3f[] out = new Vector3f[4];
        for (int k = 0; k < 2; k++) {
            int side = k == 0 ? 1 : -1;
            Matrix4f wing = new Matrix4f(trunk).translate(side * 18 / 16F, 0, 3 / 16F).scale(Pose.WING)
                    .rotateZYX(-Pose.wing(p, Pose.LIFT, WingBeat.lift(beat), side) * side, -Pose.wing(p, Pose.SWEEP, WingBeat.sweep(beat), side) * side, Pose.wing(p, Pose.PITCH, WingBeat.pitch(beat), side));
            out[k + 2] = point(wing, side * 56, 0, 0);
            out[k] = point(wing.translate(side * 56 / 16F, 0, 0).rotateZ(Pose.wing(p, Pose.FOLD, WingBeat.fold(beat), side) * side), side * 62, 0, 4);
        }
        return out;
    }

    private static float bank(double[][] trail) {
        return Mth.wrapDegrees((float) (trail[5][0] - trail[10][0]));
    }

    /** Repère du modèle entier, puis du tronc penché dans les virages : mêmes étapes que GuardianRenderer.place et GuardianModel.render. */
    private static Matrix4f world(double[][] trail, float beat, float[] p) {
        float heave = Pose.heave(beat, p);
        return new Matrix4f().rotateY((float) -trail[7][0] * RAD).rotateX(tilt(trail) * Pose.free(p))
                .translate(0, CENTRE, 0).scale(SIZE).translate(0, -CENTRE, 0).translate(0, 0, 1).scale(-1, -1, 1).translate(0, -1.501F, 0)
                .translate(0, -p[Pose.BODY_UP], 0).rotateAround(new org.joml.Quaternionf().rotationYXZ(p[Pose.BODY_YAW], p[Pose.BODY_PITCH], p[Pose.BODY_ROLL]), 0, Pose.PIVOT_Y, Pose.PIVOT_Z)
                .translate(0, heave - 2, -3).rotateX(heave * 2 * RAD);
    }

    private static Matrix4f trunk(Matrix4f world, float bank, float[] p) {
        return new Matrix4f(world).translate(0, 1, 0).rotateZ(-Pose.lean(bank, p) * RAD).translate(0, -1, 0);
    }

    /** Du repère du tronc (en blocs du modèle) à celui de l'entité. */
    static Matrix4f trunk(double[][] trail, float flap, float[] p) {
        return trunk(world(trail, flap * Mth.TWO_PI, p), bank(trail), p);
    }

    /** Cheville d'une patte, relative aux pieds du dragon : c'est là que se referment les fers. */
    public static Vector3f ankle(double[][] trail, float flap, float[] p, int leg) {
        float tuck = Pose.heave(flap * Mth.TWO_PI, p) * 0.1F, claws = p[Pose.CLAWS], hind = p[Pose.HIND];
        boolean front = leg < 2;
        Matrix4f m = trunk(trail, flap, p);
        if (!front) m.mul(Pose.spine(p, 2));
        m.translate(Stance.HIP[leg][0] / 16, Stance.HIP[leg][1] / 16, (Stance.HIP[leg][2] + Pose.glide(p, leg)) / 16)
                .rotateZ(Pose.splay(p, leg)).rotateX(Pose.leg(p, leg, 0, front ? 1.3F + tuck - claws * 1.35F : 0.8F + tuck - hind))
                .translate(0, (front ? 30 : 31) / 16F, (front ? -1 : -2) / 16F).rotateX(Pose.leg(p, leg, 1, front ? -0.5F - tuck - claws * 0.35F : 0.75F + tuck - hind * 0.4F));
        return point(m, 0, front ? 25 : 27, front ? 0 : 1);
    }

    /** Milieu de chaque morceau du corps, dans l'ordre de GuardianModel.PIECES, relatif aux pieds. */
    public static Vector3f[] pieces(DraconicGuardianEntity guardian, float partial) {
        double[][] trail = new double[24][];
        for (int i = 0; i < trail.length; i++) trail[i] = guardian.getLatencyPos(i, partial);
        return pieces(trail, GuardianMotion.still(guardian, partial), WingBeat.of(guardian, partial), GuardianMotion.sample(guardian, partial));
    }

    static Vector3f[] pieces(double[][] trail, float still, float flap, float[] p) {
        Vector3f[] c = centres(trail, lift(trail, still), flap, p);
        Vector3f body = c[Zone.BODY.ordinal()], hips = c[Zone.HIPS.ordinal()];
        return new Vector3f[]{new Vector3f(body), new Vector3f(body), new Vector3f(body).lerp(hips, 0.5F), new Vector3f(hips), c[Zone.TAIL1.ordinal()], c[Zone.NECK.ordinal()],
                ankle(trail, flap, p, 2).lerp(hips, 0.5F), ankle(trail, flap, p, 3).lerp(hips, 0.5F), ankle(trail, flap, p, 0).lerp(body, 0.5F), ankle(trail, flap, p, 1).lerp(body, 0.5F),
                c[Zone.TAIL4.ordinal()], c[Zone.HEAD.ordinal()], c[Zone.LEFT_WING.ordinal()], c[Zone.RIGHT_WING.ordinal()]};
    }

    /** Où une chaîne se referme : 0 au cou, 1 à 4 aux chevilles, 5 à la queue. */
    public static Vector3f shackle(DraconicGuardianEntity guardian, float partial, int where) {
        double[][] trail = new double[24][];
        for (int i = 0; i < trail.length; i++) trail[i] = guardian.getLatencyPos(i, partial);
        float flap = WingBeat.of(guardian, partial);
        float[] p = GuardianMotion.sample(guardian, partial);
        if (where >= 1 && where <= 4) return ankle(trail, flap, p, where - 1);
        return centres(trail, lift(trail, GuardianMotion.still(guardian, partial)), flap, p)[(where == 0 ? Zone.NECK : Zone.TAIL2).ordinal()];
    }

    /** Inclinaison du corps selon la montée ou la descente. */
    public static float tilt(double[][] trail) {
        return Pose.soft((trail[5][1] - trail[10][1]) * 10, 62) * RAD;
    }

    private static Vector3f point(Matrix4f m, float x, float y, float z) {
        return m.transformPosition(new Vector3f(x / 16, y / 16, z / 16));
    }

    /** Avance d'un maillon de dix unités, comme GuardianModel.link. */
    private static void link(float[] at, float xRot, float yRot) {
        float flat = Mth.cos(xRot) * 10;
        at[0] -= Mth.sin(yRot) * flat;
        at[1] += Mth.sin(xRot) * 10;
        at[2] -= Mth.cos(yRot) * flat;
    }
}
