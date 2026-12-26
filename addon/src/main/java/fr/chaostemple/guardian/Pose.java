package fr.chaostemple.guardian;

import net.minecraft.util.Mth;

/** Écart entre la posture de vol et un geste, en radians. Les mêmes valeurs servent au dessin et aux zones de collision. */
public final class Pose {
    /** Cou : base et sommet (positif = vers le bas), lacet réparti sur les vertèbres. Tête et gueule. */
    public static final int RISE = 0, ARCH = 1, NECK_YAW = 2, HEAD_PITCH = 3, HEAD_YAW = 4, HEAD_ROLL = 5, JAW = 6;
    /** Ailes : part du geste (0 = battement normal, 1 = geste seul), puis hauteur, flèche, inclinaison, pliure, écart droite-gauche. */
    public static final int WINGS = 7, LIFT = 8, SWEEP = 9, PITCH = 10, FOLD = 11, SKEW = 12;
    /** Queue : courbure totale, puis fouet qui court le long des maillons. */
    public static final int TAIL_PITCH = 13, TAIL_YAW = 14, TAIL_WAVE = 15, TAIL_PHASE = 16;
    /** Corps entier : tangage (positif = nez vers le bas), roulis, lacet, hauteur en blocs, tremblement. */
    public static final int BODY_PITCH = 17, BODY_ROLL = 18, BODY_YAW = 19, BODY_UP = 20, SHAKE = 21;
    /** Griffes avant et pattes arrière tendues, lueur du coeur, ouverture du halo. */
    public static final int CLAWS = 22, HIND = 23, GLOW = 24, HALO = 25;
    /** Au sol : pattes fléchies, pattes calées en avant et écartées, gratte le sol, saut ; et part du sol dans la posture (0 en vol). */
    public static final int CROUCH = 26, BRACE = 27, PAW = 28, HOP = 29, GROUND = 30;
    /** Hanche, genou et cheville de chaque patte au sol : avant gauche, avant droite, arrière gauche, arrière droite. */
    public static final int LEGS = 31;
    /** Écartement de chaque patte au sol. */
    public static final int SPLAY = LEGS + 12;
    /** 1 : le corps reste à l'horizontale même quand il monte ou tombe. */
    public static final int LEVEL = SPLAY + 4;
    /** Colonne : flexion totale entre la cage thoracique et le bassin (tangage positif : croupe levée), puis orteils arrière au sol. */
    public static final int SPINE_PITCH = LEVEL + 1, SPINE_YAW = LEVEL + 2, SPINE_ROLL = LEVEL + 3, TOES = LEVEL + 4;
    /** Avancée des omoplates, gauche puis droite, et gonflement de la cage. */
    public static final int SCAPULA = TOES + 2, BREATH = SCAPULA + 2, TAIL_HEAVE = BREATH + 1, TAIL_BEAT = BREATH + 2;
    public static final int LOOSE = TAIL_BEAT + 1, LINKS = LOOSE + 1;
    /** Part de contact de chaque patte avec le sol alors que le corps est encore en l'air. */
    public static final int CONTACT = LINKS + 24;
    /** Pattes en vol : ce que leur poids ajoute à chaque articulation (hanche, écartement, genou, cheville, orteils). */
    public static final int SWING = CONTACT + 4;
    /** Patte avant accrochée quelque part : lacet et roulis de la paume, gauche puis droite, pour qu'elle soit bien à plat. */
    public static final int PALM = SWING + 4 * LimbMotion.JOINTS;
    public static final int SIZE = PALM + 4;
    /** Taille de la tête par rapport au modèle d'origine. */
    public static final float SKULL = 1.27F, WING = 1.4F;
    public static final float[] REST = new float[SIZE];
    /** Part de l'inclinaison due à la montée ou à la descente : aucune une fois posé. */
    public static float free(float[] p) {
        return 1 - Mth.clamp(Math.max(p[LEVEL], p[GROUND] * 1.6F), 0, 1);
    }

    /** Pivot du corps dans le repère du modèle : l'aplomb de l'entité. */
    public static final float PIVOT_Y = 0.9F, PIVOT_Z = 2;

    private Pose() {}

    public static float[] mix(float[] a, float[] b, float k) {
        float[] out = new float[SIZE];
        for (int i = 0; i < SIZE; i++) out[i] = Mth.lerp(k, a[i], b[i]);
        // Un tour complet ne se rembobine pas : on finit par le plus court chemin.
        out[BODY_YAW] = a[BODY_YAW] + (float) Math.IEEEremainder(b[BODY_YAW] - a[BODY_YAW], Mth.TWO_PI) * k;
        return out;
    }

    /** Presque sans effet en vol normal, mais plafonne en douceur : dans un piqué, le corps ne se retourne plus sur lui-même. */
    public static float soft(double x, double limit) {
        return (float) (limit * Math.tanh(x / limit));
    }

    private static final float RAD = Mth.DEG_TO_RAD;
    public static final int NECK = 5, TAIL = 12;
    /** Pliure maximale d'une articulation à l'autre : au-delà, les os s'écarteraient et le corps se détacherait. */
    static final float TAIL_BEND = 0.42F;
    private static final float NECK_BEND = 0.6F, HEAD_BEND = 1.05F;

    /** Se rapproche de goal sans jamais plier de plus de limit par rapport à l'os d'avant. */
    static float follow(float before, float goal, float limit) {
        return before + soft(goal - before, limit);
    }

    private static float turn(double[] a, double[] b) {
        return Mth.wrapDegrees((float) (a[0] - b[0])) * RAD;
    }

    /**
     * Tangage, lacet et roulis de chaque vertèbre du cou, puis de la tête. Chacune suit l'orientation qu'avait le dragon quelques ticks plus tôt ;
     * les écarts s'additionnent d'os en os, si bien qu'un demi-tour rapide enroule le cou au lieu de le faire sauter de l'autre côté.
     */
    public static float[][] neck(double[][] trail, float[] lift, float beat, float roar, float[] p) {
        float[][] out = new float[NECK + 1][3];
        float pitch = 0, yaw = 0, sum = 0, course = turn(trail[6], trail[5]) - turn(trail[5], trail[10]) / 2;
        for (int i = 0; i < NECK; i++) {
            float goal = Mth.cos(i * 0.45F + beat) * 0.15F + soft(lift[i] * 7.5, 45) * RAD * (0.25F + 0.75F * free(p)) - roar * (0.34F - 0.15F * i) + Mth.lerp(i / 4F, p[RISE], p[ARCH]);
            float bend = turn(trail[NECK - i], trail[NECK - i + 1]);
            sum += bend * 1.5F * (1 - 0.85F * p[GROUND]) + p[NECK_YAW] / 5F;
            course += bend;
            out[i][0] = pitch = follow(pitch, goal, NECK_BEND);
            out[i][1] = yaw = follow(yaw, soft(sum, 1.9), NECK_BEND);
            out[i][2] = -soft(course * 1.5, 0.75);
        }
        out[NECK][0] = pitch + soft(Mth.wrapDegrees(lift[5]) * RAD * 7.5F + p[HEAD_PITCH] - roar * 0.38F - pitch, HEAD_BEND);
        out[NECK][2] = -soft(course, 0.75);
        out[NECK][1] = yaw + soft((sum - p[NECK_YAW]) / 1.5F + p[HEAD_YAW] - yaw, HEAD_BEND);
        return out;
    }

    /** Tangage, lacet et roulis de chaque maillon de la queue, par rapport au corps : même principe que le cou. */
    public static float[][] tail(double[][] trail, float beat, float[] p) {
        float[][] out = tailGoal(trail, beat, p, 0);
        for (int i = 0; i < TAIL; i++) for (int k = 0; k < 2; k++) out[i][k] = Mth.lerp(p[LOOSE], out[i][k], p[LINKS + 2 * i + k]);
        return out;
    }

    /** Forme voulue par le geste et la trajectoire, sans le poids de la queue ; free : part que TailMotion anime elle-même. */
    static float[][] tailGoal(double[][] trail, float beat, float[] p, float free) {
        float trace = 1 - free * Mth.lerp(p[GROUND], 0.55F, 1), own = 1 - free;
        float[][] out = new float[TAIL][3];
        float pitch = 0, yaw = 0, sum = 0, sway = 0, hipPitch = -p[SPINE_PITCH], hipYaw = p[SPINE_YAW], course = turn(trail[11], trail[5]) - turn(trail[5], trail[10]) / 2;
        for (int i = 0; i < TAIL; i++) {
            float along = (i + 1) / 12F;
            sway += Mth.sin(i * 0.45F + beat) * 0.05F;
            float bend = turn(trail[12 + i], trail[11 + i]);
            sum += bend * 1.5F * (1 - 0.7F * p[GROUND]) * trace + p[TAIL_YAW] / 12F;
            course += bend;
            out[i][0] = pitch = follow(pitch, sway + soft((trail[12 + i][1] - trail[11][1]) * 7.5, 45) * RAD * (0.35F + 0.65F * free(p)) * trace + p[TAIL_PITCH] * along + own * p[TAIL_HEAVE] * (0.3F + 0.7F * along) * Mth.sin(p[TAIL_BEAT] - i * 0.42F) + hipPitch * 0.55F * (1 - along), i == 0 ? 1.2F : TAIL_BEND);
            out[i][1] = yaw = follow(yaw, soft(sum, 2.2) + own * p[TAIL_WAVE] * along * Mth.sin(p[TAIL_PHASE] - i * 0.5F) + hipYaw * (1 - along), i == 0 ? 1.2F : TAIL_BEND);
            out[i][2] = soft(course * 1.5, 0.75);
        }
        return out;
    }

    /** Grosseur des os : larges contre le corps, ils s'affinent ensuite. */
    public static float neckSize(int i) {
        return 1.42F + 1.08F * (float) Math.pow(1 - i / 4F, 1.25);
    }

    public static float tailSize(int i) {
        float root = Math.max(0, 1 - i / 6F);
        return 1.32F - i * 0.066F + 1.3F * root * root;
    }

    /** Articulations de la colonne, en pixels du modèle : cage-reins, puis reins-bassin. */
    public static final float JOINT_Y = 14, LOIN_Z = 26, PELVIS_Z = 44;

    /** Du repère des reins (part 1) ou du bassin (part 2) à celui de la cage thoracique, en blocs du modèle. */
    public static org.joml.Matrix4f spine(float[] p, int part) {
        float x = p[SPINE_PITCH] / 2, y = p[SPINE_YAW] / 2, z = p[SPINE_ROLL] / 2;
        org.joml.Matrix4f m = new org.joml.Matrix4f().translate(0, JOINT_Y / 16, LOIN_Z / 16).rotateYXZ(y, x, z).translate(0, -JOINT_Y / 16, -LOIN_Z / 16);
        return part < 2 ? m : m.translate(0, JOINT_Y / 16, PELVIS_Z / 16).rotateYXZ(y, x, z).translate(0, -JOINT_Y / 16, -PELVIS_Z / 16);
    }

    /** Attache du cou devant le poitrail ou de la queue sur le bassin, le tronc penché dans les virages ; angle en radians. */
    public static float[] root(boolean tail, float lean, float[] p) {
        org.joml.Vector3f v = tail ? spine(p, 2).transformPosition(new org.joml.Vector3f(0, 10 / 16F, 66 / 16F)).mul(16) : new org.joml.Vector3f(0, 12, -19);
        float down = v.y - 16, c = Mth.cos(lean), s = Mth.sin(lean);
        return new float[]{v.x * c - s * down, 16 + v.x * s + c * down, v.z};
    }

    /** De combien l'épaule glisse vers l'arrière avec l'omoplate, en pixels : c'est ce qui donne de l'allonge à la patte avant. */
    public static float glide(float[] p, int leg) {
        return leg < 2 ? 14 * p[SCAPULA + leg] * planted(p, leg) : 0;
    }

    /** Orteils d'une patte arrière. */
    public static float toes(float[] p, int leg, float air) {
        return Mth.lerp(planted(p, leg), air + p[SWING + leg * LimbMotion.JOINTS + 4], p[TOES + leg - 2]);
    }

    /** Part du poids du corps que porte une patte : une griffe levée pour frapper n'en porte plus. */
    public static float bearing(float[] p, int leg) {
        return p[GROUND] * (leg < 2 ? 1 - Mth.clamp(p[CLAWS], 0, 1) : 1);
    }

    /** Part du sol dans une patte, qu'elle porte le corps ou qu'elle le touche seulement. */
    public static float planted(float[] p, int leg) {
        return 1 - (1 - bearing(p, leg)) * (1 - p[CONTACT + leg]);
    }

    /** Angle d'une articulation de patte : air, l'angle en vol. */
    public static float leg(float[] p, int leg, int joint, float air) {
        return Mth.lerp(planted(p, leg), air + p[SWING + leg * LimbMotion.JOINTS + (joint == 0 ? 0 : joint + 1)], p[LEGS + leg * 3 + joint]);
    }

    /** Écartement d'une patte (0 : avant gauche, 1 : avant droite, 2 et 3 : arrière). */
    public static float splay(float[] p, int leg) {
        float air = leg < 2 ? (leg == 0 ? -1 : 1) * p[CLAWS] * 0.22F : 0;
        air += p[SWING + leg * LimbMotion.JOINTS + 1];
        return Mth.lerp(planted(p, leg), air, p[SPLAY + leg]);
    }

    /** Inclinaison dans les virages, en degrés : bien plus faible sur ses pattes. */
    public static float lean(float bank, float[] p) {
        return soft(bank * 1.5, 38) * (1 - 0.8F * p[GROUND]);
    }

    /** Respiration du corps due au battement d'ailes, presque nulle une fois posé. */
    public static float heave(float beat, float[] p) {
        float h = Mth.sin(beat - 1) + 1;
        return (h * h + h * 2) * 0.05F * (1 - 0.85F * p[GROUND]);
    }

    /** Valeur d'une articulation d'aile, entre le battement et le geste. */
    public static float wing(float[] p, int joint, float beat, int side) {
        return Mth.lerp(p[WINGS], beat, p[joint] + (joint == LIFT ? p[SKEW] * side : 0));
    }
}
