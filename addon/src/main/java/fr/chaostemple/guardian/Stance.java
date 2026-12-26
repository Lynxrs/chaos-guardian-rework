package fr.chaostemple.guardian;

import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static fr.chaostemple.guardian.Pose.*;

/**
 * Les quatre pattes au sol. Une patte posée ne bouge plus dans le monde : le corps avance au-dessus d'elle, puis elle se lève, passe
 * devant et se repose là où elle portera le mieux. La jambe est ensuite pliée pour que la plante soit exactement à sa place.
 */
public final class Stance {
    /** Hauteur du sol à cet endroit du monde. */
    public interface Floor {
        double at(double x, double z);
    }

    /** Hanches dans le repère du tronc, en pixels : avant gauche, avant droite, arrière gauche, arrière droite. */
    static final float[][] HIP = {{20, 20, -2}, {-20, 20, -2}, {17, 18, 51}, {-17, 18, 51}};
    /** Os du haut puis du bas (y, z), et épaisseur de la patte, avant puis arrière. */
    private static final float[][] THIGH = {{30, -1}, {31, -2}}, SHIN = {{28, 0}, {29, 1}};
    /** Canon des pattes arrière : du talon, haut perché, jusqu'aux orteils. */
    private static final float HOCK = 20;
    private static final float[] SOLE = {7, 7};
    /** Où se pose chaque patte sous un corps au repos, en blocs : écart latéral, puis distance derrière l'entité. */
    private static final double[] WIDE = {2.85, 2.95}, BEHIND = {-4.8, 2.35};
    /** Foulée au pas et au galop en blocs, et part du temps où une patte porte. */
    private static final double WALK = 7.74, TROT = 14.5, GALLOP = 24.78, CARRY = 0.71;
    /** Demi-longueur d'un appui en courant (blocs) : la jambe ne peut pas porter plus loin. */
    private static final double REACH = 3.15, REACH_HIND = 3.9;
    private static final float[] PACES = {0.75F, 0.25F, 0, 0.5F}, DIAGONALS = {0, 0.5F, 0.5F, 1}, LEAPS = {0, 0.14F, 0.52F, 0.64F};
    /** Du sol au dos, en pixels du modèle : debout, puis ramassé. */
    private static final float TALL = 77.5F, LOW = 53;

    /** État d'une patte dans le monde : maintenant et au tick d'avant, départ du pas, avancée du pas (1 : posée) et sa durée. */
    static final class Foot {
        double x, y, z, xo, yo, zo, fx, fy, fz, tx, ty, tz, step = 1, time = 8, phase;
    }

    final Foot[] feet = {new Foot(), new Foot(), new Foot(), new Foot()};
    private boolean down;
    private int rest;

    /** Place d'une patte sous un corps au repos : brace, calé (écarté, griffes en avant). */
    private static double[] under(int leg, double x, double z, double yaw, float brace) {
        int kind = leg / 2;
        double side = (leg % 2 == 0 ? -1 : 1) * (WIDE[kind] + 0.75 * brace), back = BEHIND[kind] - (kind == 0 ? 0.9 : 0.25) * brace, c = Math.cos(yaw), s = Math.sin(yaw);
        return new double[]{x + side * c - back * s, z + side * s + back * c};
    }

    /** Foulée en blocs : au pas, au trot, puis au galop, où elle s'allonge avec la vitesse. */
    static double strideLength(float run, float gallop, double speed) {
        return Mth.lerp(run, WALK, Mth.lerp(gallop, TROT, GALLOP * Math.sqrt(Math.max(1, speed / 1.18))));
    }

    /** Décalage d'une patte dans la foulée, du trot au galop. */
    static float phase(int leg, float gallop) {
        return Mth.lerp(gallop, DIAGONALS[leg], LEAPS[leg]);
    }

    /**
     * Un tick de marche.
     *
     * @param yaw orientation du corps tel qu'on le voit ; vx, vz, turn : ce qu'il fait par tick
     * @param held 1 : les pattes suivent le corps (dérapage, saut), rien n'est ancré au sol
     */
    void tick(double x, double z, double yaw, double vx, double vz, double turn, double rate, double stride, float run, float brace, float held, double base, Floor floor) {
        boolean first = !down;
        down = true;
        rest++;
        int lifted = 0;
        for (Foot f : feet) if (f.step < 1) lifted++;
        double speed = Math.hypot(vx, vz);
        for (int leg = 0; leg < 4; leg++) {
            Foot f = feet[leg];
            f.xo = f.x;
            f.yo = f.y;
            f.zo = f.z;
            double[] home = under(leg, x, z, yaw, brace);
            double phase = Mth.frac(stride + PACES[leg]);
            if (first || held > 0.3F) {
                f.x = home[0];
                f.z = home[1];
                f.y = relief(floor, base, f.x, f.z);
                f.step = 1;
                f.phase = phase;
                if (first) {
                    f.xo = f.x;
                    f.yo = f.y;
                    f.zo = f.z;
                }
                continue;
            }
            boolean due = rate > 0.004 && (f.phase < CARRY && phase >= CARRY);
            f.phase = phase;
            double off = Math.hypot(f.x - home[0], f.z - home[1]), slack = rate > 0.004 ? 4.6 : 1.2; // en marche, la cadence décide seule ; ceci ne rattrape qu'une patte vraiment perdue
            if (f.step >= 1 && (due || off > slack && lifted < 2 || rate < 0.004 && off > 0.35 && lifted == 0 && rest > 3)) {
                f.fx = f.x;
                f.fy = f.y;
                f.fz = f.z;
                f.step = 0;
                f.time = due ? Mth.clamp((1 - CARRY) / rate, 4, 13) : off > slack ? 5 : 8;
                lifted++;
                rest = 0;
            }
            if (f.step >= 1) continue;
            if (f.step < 0.75) { // il vise le milieu de son prochain appui
                double ahead = Math.min(16, (1 - f.step) * f.time + (rate > 0.004 ? CARRY / (2 * rate) : 0));
                double reach = speed * ahead > 3 ? 3 / speed : ahead, swing = Mth.clamp(turn * ahead, -0.8, 0.8);
                double way = Mth.clamp(turn * reach / 2, -0.6, 0.6), cw = Math.cos(way), sw = Math.sin(way); // dans une courbe, il vise le long du cercle
                double[] to = under(leg, x + (vx * cw - vz * sw) * reach, z + (vx * sw + vz * cw) * reach, yaw + swing, brace);
                f.tx = to[0];
                f.tz = to[1];
                f.ty = relief(floor, base, f.tx, f.tz);
            }
            f.step = Math.min(1, f.step + 1 / f.time);
            double k = f.step * f.step * (3 - 2 * f.step), up = Math.sin(Math.PI * f.step);
            f.x = Mth.lerp(k, f.fx, f.tx);
            f.z = Mth.lerp(k, f.fz, f.tz);
            f.y = Mth.lerp(k, f.fy, f.ty) + up * (1.15 + 0.7 * Math.min(1, speed * 2)) + up * Math.abs(f.ty - f.fy) * 0.5;
        }
    }

    void lift() {
        down = false;
    }

    /** Relief sous une patte, par rapport au sol sous le corps ; une marche trop haute (mur, abri) ne compte pas. */
    private static double relief(Floor floor, double base, double x, double z) {
        double y = floor == null ? 0 : floor.at(x, z) - base;
        return Math.abs(y) > 1.6 ? 0 : y;
    }

    /**
     * Pose le corps à bonne hauteur, puis plie chaque jambe vers sa place.
     *
     * @param x,z entité ; yaw : orientation du corps affiché, geste compris
     */
    void apply(float[] p, double[][] trail, float flap, double x, double z, double yaw, float altitude, float partial, float stride, float run, float gallop, float going, float curl, float held, float hop, int beat) {
        float crouch = Mth.clamp(p[CROUCH], 0, 1.15F), brace = p[BRACE] * (p[GROUND] > 0.5F ? 1 : 0), up = p[BODY_UP], aim = (Mth.lerp(crouch, TALL, LOW) / 8 - 4.302F - altitude) / 2 + p[HOP];
        float[][] ankle = new float[4][];
        float[] drop = new float[4];
        float[] bears = new float[4];
        double c = Math.cos(yaw), s = Math.sin(yaw);
        for (int leg = 0; leg < 4; leg++) {
            Foot f = feet[leg];
            double[] home = under(leg, x, z, yaw, brace);
            double wx = Mth.lerp(partial, f.xo, f.x), wy = Mth.lerp(partial, f.yo, f.y), wz = Mth.lerp(partial, f.zo, f.z);
            double lift = 0;
            bears[leg] = load(f.step >= 1 ? 1 : Mth.clamp(Mth.lerp(partial, f.step - 1 / f.time, f.step), 0, 1));
            if (run > 0) { // en courant, plus de pas comptés : la patte qui porte recule exactement à la vitesse du sol, le long du cercle
                double span = leg < 2 ? REACH : REACH_HIND, length = Mth.lerp(gallop, TROT, GALLOP * Math.sqrt(Math.max(1, going / 1.18))), carry = 2 * span / length, phase = Mth.frac(stride + phase(leg, gallop)), along;
                double centre = leg < 2 ? 0.1 : -0.1 + 0.35 * gallop;
                if (phase < carry) along = span * (1 - 2 * phase / carry);
                else {
                    // Elle finit sa poussée, se plie, passe devant, puis revient déjà vers l'arrière quand elle touche : aucun choc.
                    double k = (phase - carry) / (1 - carry), k2 = k * k, k3 = k2 * k, slope = -2 * span / carry * (1 - carry) * 0.42;
                    along = -span * (2 * k3 - 3 * k2 + 1) + slope * (k3 - 2 * k2 + k) + span * (3 * k2 - 2 * k3) + slope * (k3 - k2);
                    lift = (leg < 2 ? Mth.lerp(gallop, 2, 3.1) : Mth.lerp(gallop, 1.6, 2.4)) * Math.pow(Math.sin(Math.PI * Math.pow(k, 0.86)), 1.25);
                }
                along += centre;
                double psi = curl * along, narrow = 1 - 0.3 * gallop;
                double[] put = under(leg, x + Math.sin(yaw + psi / 2) * along, z - Math.cos(yaw + psi / 2) * along, yaw + psi, brace), mid = {x + Math.sin(yaw + psi / 2) * along, z - Math.cos(yaw + psi / 2) * along};
                // Au galop, les pattes se rapprochent de l'axe du corps.
                double cy = Math.cos(yaw + psi), sy = Math.sin(yaw + psi), side = (put[0] - mid[0]) * cy + (put[1] - mid[1]) * sy;
                put[0] -= cy * side * (1 - narrow);
                put[1] -= sy * side * (1 - narrow);
                wx = Mth.lerp(run, wx, put[0]);
                wz = Mth.lerp(run, wz, put[1]);
                wy = wy * (1 - run) + lift * run;
                bears[leg] = Mth.lerp(run, bears[leg], phase < carry ? 1 : load((phase - carry) / (1 - carry)));
            }
            wx = Mth.lerp(held, wx, home[0]);
            wz = Mth.lerp(held, wz, home[1]);
            if (leg == 0 && p[PAW] > 0) { // la patte gauche racle le sol, d'avant en arrière
                double turn = p[TAIL_PHASE], fore = 1.5 * Math.cos(turn), raise = 1.5 * Math.max(0, Math.sin(-turn));
                wx = Mth.lerp(p[PAW], wx, home[0] + s * fore);
                wz = Mth.lerp(p[PAW], wz, home[1] - c * fore);
                wy = Mth.lerp(p[PAW], wy, raise);
                lift = Math.max(lift, raise * p[PAW]);
            }
            wy += Math.max(0, hop) * (leg < 2 ? 2.1 : 1.5);
            drop[leg] = (float) Math.min(1.1, Math.max(lift, f.step < 1 ? Math.sin(Math.PI * Mth.clamp(f.step, 0, 1)) : 0) * 0.55 * (1 - held) + Math.max(0, hop) * 0.5);
            // Les orteils ne pendent que de ce que leur hauteur permet : au décollage, leur pointe touche encore le sol.
            double high = Math.max(0, wy - (1 - held) * Mth.lerp(partial, f.step < 1 ? Math.min(f.fy, f.ty) : f.y, f.step < 1 ? Math.min(f.fy, f.ty) : f.y));
            drop[leg] = Math.min(drop[leg], (float) Math.asin(Math.min(0.85, high / (leg < 2 ? 3.4 : 3.9))));
            ankle[leg] = new float[]{(float) (wx - x), (float) (wy - altitude) + SOLE[leg / 2] / 8, (float) (wz - z)};
        }
        // Le corps s'affaisse en douceur quand une patte qui porte manque d'allonge, et remonte dès qu'une autre serait écrasée dans le sol.
        float sag = 0;
        for (int pass = -1; pass < 5; pass++) {
            p[BODY_UP] = Mth.lerp(p[GROUND], up, aim);
            Matrix4f back = GuardianHitboxes.trunk(trail, flap, p).invert(new Matrix4f());
            Vector3f sky = back.transformDirection(new Vector3f(0, -1, 0)).normalize();
            Matrix4f rump = Pose.spine(p, 2).invert().mul(back);
            Vector3f low = rump.transformDirection(new Vector3f(0, -1, 0)).normalize();
            float under = 0;
            for (int leg = 0; leg < 4; leg++) {
                float miss = bend(p, leg, (leg < 2 ? back : rump).transformPosition(new Vector3f(ankle[leg][0], ankle[leg][1], ankle[leg][2])).mul(16), leg < 2 ? sky : low, drop[leg]) * planted(p, leg);
                sag = Math.max(sag, miss * bears[leg]);
                under = Math.min(under, miss);
            }
            if (pass < 0) aim -= give(soft(sag, Mth.lerp(run, 3.5F, 6)), beat, partial) / 16;
            else if (under < -0.05F) aim -= Math.max(under, -10) / 16;
            else break;
        }
    }

    /**
     * Une patte qui descend vers le sol sans encore porter : la plante se met à plat à l'approche, puis la jambe se plie au lieu de s'enfoncer.
     *
     * @param height hauteur de l'entité au-dessus du sol, en blocs ; eager : 1 quand il descend et cherche le sol, 0 quand il s'envole et laisse traîner ses pattes
     */
    static void touch(float[] p, double[][] trail, float flap, float height, float eager) {
        for (int leg = 0; leg < 4; leg++) {
            float held = Pose.bearing(p, leg);
            if (held > 0.995F) continue;
            Vector3f at = GuardianHitboxes.ankle(trail, flap, p, leg);
            float sole = SOLE[leg / 2] / 8, over = at.y + height - sole, near = Mth.clamp((Mth.lerp(eager, 1.4F, 4.8F) - over) / Mth.lerp(eager, 2, 3.6F), 0, 1), w = near * near * (3 - 2 * near);
            if (w < 0.002F) continue;
            Matrix4f back = GuardianHitboxes.trunk(trail, flap, p).invert(new Matrix4f());
            if (leg > 1) back = Pose.spine(p, 2).invert().mul(back);
            Vector3f sky = back.transformDirection(new Vector3f(0, -1, 0)).normalize(), to = back.transformPosition(new Vector3f(at.x, Math.max(at.y, sole - height), at.z)).mul(16);
            float[] q = p.clone();
            bend(q, leg, to, sky, 0);
            float full = 1 - (1 - held) * (1 - w), old = (1 - w) * held / full, now = w / full;
            p[Pose.CONTACT + leg] = w;
            for (int j = 0; j < 3; j++) p[LEGS + leg * 3 + j] = p[LEGS + leg * 3 + j] * old + q[LEGS + leg * 3 + j] * now;
            p[SPLAY + leg] = p[SPLAY + leg] * old + q[SPLAY + leg] * now;
            if (leg > 1) p[TOES + leg - 2] = p[TOES + leg - 2] * old + q[TOES + leg - 2] * now;
        }
    }

    /** Une griffe posée à un endroit précis du monde ; at : ce point par rapport à l'entité ; toes : vers où pointent ses doigts ; ceiling : accrochée sous un plafond ; weight : 0 libre, 1 tenue. */
    static void grip(float[] p, double[][] trail, float flap, int leg, Vector3f at, double toes, float weight, boolean ceiling) {
        if (weight < 0.002F) return;
        Matrix4f back = GuardianHitboxes.trunk(trail, flap, p).invert(new Matrix4f());
        if (leg > 1) back = Pose.spine(p, 2).invert().mul(back);
        float up = ceiling ? -1 : 1; // plante contre un sol, ou contre un plafond
        Vector3f sky = back.transformDirection(new Vector3f(0, -up, 0)).normalize(), to = back.transformPosition(new Vector3f(at.x, at.y + up * SOLE[leg / 2] / 8, at.z)).mul(16);
        p[Pose.CONTACT + leg] = 1; // l'épaule est déjà là où elle sera dessinée
        bend(p, leg, to, sky, 0, false);
        if (ceiling) p[LEGS + leg * 3 + 2] = -1.05F; // doigts repliés vers le haut : ils crochent le bord
        else if (leg < 2) { // la paume bien à plat, même quand le bras arrive de travers
            Vector3f y = new Vector3f(0, -1, 0), z = new Vector3f((float) -Math.sin(toes), 0, (float) Math.cos(toes)), x = new Vector3f(y).cross(z);
            org.joml.Matrix3f arm = new Matrix4f().rotateZ(p[SPLAY + leg]).rotateX(p[LEGS + leg * 3] + p[LEGS + leg * 3 + 1]).get3x3(new org.joml.Matrix3f());
            org.joml.Matrix3f palm = arm.transpose().mul(back.normalize3x3(new org.joml.Matrix3f())).mul(new org.joml.Matrix3f(x, y, z));
            Vector3f turn = palm.getEulerAnglesZYX(new Vector3f());
            p[LEGS + leg * 3 + 2] = turn.x;
            p[PALM + leg * 2] = turn.y;
            p[PALM + leg * 2 + 1] = turn.z;
        }
        p[Pose.CONTACT + leg] = weight;
    }

    private float sag, sagBefore;
    private int sagBeat;

    /** L'affaissement suit avec l'inertie d'un corps lourd ; beat : numéro du tick, pour avancer pareil quel que soit le nombre d'images. */
    private float give(float wanted, int beat, float partial) {
        if (beat != sagBeat) {
            sagBefore = Math.abs(beat - sagBeat) > 5 ? wanted : sag;
            sagBeat = beat;
        }
        return sag = sagBefore + (wanted - sagBefore) * (1 - (float) Math.pow(0.68, partial));
    }

    /** Part du poids sur une patte pendant qu'elle avance (0 : décolle, 1 : posée) : elle se décharge et se recharge sans à-coup. */
    private static float load(double step) {
        double k = Mth.clamp(Math.max(1 - step / 0.45, (step - 0.55) / 0.45), 0, 1);
        return (float) (k * k * (3 - 2 * k));
    }

    /** Plie une jambe vers sa cheville. @return de combien elle est trop courte (positif) ou trop pliée (négatif), en pixels */
    private static float bend(float[] p, int leg, Vector3f to, Vector3f down, float drop) {
        return bend(p, leg, to, down, drop, true);
    }

    /** @param lying faux quand il s'accroche : rien n'oblige alors le genou à rester au-dessus des dalles */
    private static float bend(float[] p, int leg, Vector3f to, Vector3f down, float drop, boolean lying) {
        int kind = leg / 2;
        float dx = to.x - HIP[leg][0], dy = to.y - HIP[leg][1], dz = to.z - HIP[leg][2] - Pose.glide(p, leg);
        float wide = lying ? 0.75F : 1.35F, lean = (float) Math.atan2(-dx, Math.max(lying ? 4 : 2, dy)), splay = Mth.clamp(lean, -wide, wide); // accroché, il ouvre les bras bien plus grand
        float h = splay == lean ? Mth.cos(splay) * dy - Mth.sin(splay) * dx : dy / Mth.cos(splay); // trop écartée : au moins à la bonne hauteur
        // Verticale du monde, vue dans le plan de la patte.
        float level = (float) Math.atan2(down.z, Mth.cos(splay) * down.y - Mth.sin(splay) * down.x), shank = 0;
        if (kind == 1) {
            // Le canon part des orteils vers l'arrière ; il se redresse quand le corps passe au-dessus, se couche quand il se tasse.
            float tilt = Mth.clamp(0.62F - dz * 0.026F, -0.15F, 1.05F) + 0.75F * Mth.clamp((50 - h) / 27, -0.3F, 1);
            shank = level - Mth.clamp(tilt, -0.2F, 1.45F) + drop * 0.85F;
            h -= Mth.cos(shank) * HOCK;
            dz -= Mth.sin(shank) * HOCK;
        }
        float a = Mth.sqrt(THIGH[kind][0] * THIGH[kind][0] + THIGH[kind][1] * THIGH[kind][1]), b = Mth.sqrt(SHIN[kind][0] * SHIN[kind][0] + SHIN[kind][1] * SHIN[kind][1]);
        float least = Math.abs(a - b) + (kind == 0 ? 13 : 13), most = (a + b) * 0.985F, far = h < 2 ? h : Mth.sqrt(h * h + dz * dz), d = Mth.clamp(far, least, most);
        float aim = (float) Math.atan2(dz, h), open = (float) Math.acos(Mth.clamp((a * a + d * d - b * b) / (2 * a * d), -1, 1));
        float first = kind == 0 ? aim + open : aim - open;
        float ky = Mth.cos(first) * a, kz = Mth.sin(first) * a, ey = Mth.cos(aim) * d, ez = Mth.sin(aim) * d;
        // Couché bas, le genou reste au-dessus des dalles : la cuisse se relève et la jambe s'allonge à plat.
        float room = Math.max(4, h + (kind == 1 ? Mth.cos(shank) * HOCK : 0) - 1);
        if (lying && ky > room) {
            ky = room;
            kz = (kind == 0 ? 1 : -1) * Mth.sqrt(a * a - ky * ky); // le genou reste du même côté, même tassé au maximum
            first = (float) Math.atan2(kz, ky);
            ez = kz + (kind == 0 ? -1 : 1) * Mth.sqrt(Math.max(0, b * b - (ey - ky) * (ey - ky)));
        }
        float hip = first - (float) Math.atan2(THIGH[kind][1], THIGH[kind][0]), second = (float) Math.atan2(ez - kz, ey - ky), knee = second - (float) Math.atan2(SHIN[kind][1], SHIN[kind][0]) - hip;
        // La plante reste à plat, quelle que soit l'inclinaison du corps ; levée, les griffes pendent.
        p[LEGS + leg * 3] = hip;
        p[LEGS + leg * 3 + 1] = (float) Math.IEEEremainder(knee, Mth.TWO_PI);
        float sole = (float) Math.IEEEremainder(level - hip - knee, Mth.TWO_PI);
        if (kind == 0) p[LEGS + leg * 3 + 2] = sole + drop;
        else {
            p[LEGS + leg * 3 + 2] = (float) Math.IEEEremainder(shank - hip - knee, Mth.TWO_PI);
            p[TOES + leg - 2] = (float) Math.IEEEremainder(level - shank, Mth.TWO_PI) + drop;
        }
        p[SPLAY + leg] = splay;
        return far > most ? (far - most) * far / Math.max(h, 12) : Math.min(0, far - least);
    }
}
