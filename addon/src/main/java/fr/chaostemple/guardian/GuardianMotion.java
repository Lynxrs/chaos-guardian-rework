package fr.chaostemple.guardian;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import fr.chaostemple.arena.Relief;

import static fr.chaostemple.guardian.Pose.*;

/**
 * Les gestes d'attaque du Gardien. Le serveur annonce un geste et sa durée ; client et serveur en déduisent la même posture à chaque
 * instant, si bien que les zones de collision et la gueule d'où partent les rayons suivent ce que l'on voit.
 */
public final class GuardianMotion {
    /** @see #target pour le mouvement de chacun */
    public enum Gesture {
        NONE(14), RAIN(12), CALL(8), GATHER(14), BURST(3), TEAR(10), AIM(10), LOCK(5), FIRE(1.5F), CHARGE(16), BEAM(4), VOLLEY(6), RAM(10),
        CLIMB(12), STOOP(8), DIVE(5), LAND(2), PERCH(12), SWEEP(4), REAR(12), SLAM(3), COIL(12), LASH(2), INHALE(12), BREATH(4),
        TOWED(8), CHAINED(8), STUNNED(10),
        STALK(12), PAW(8), RUN(6), SKID(3), CURL(18), BLOOM(3), TOSS(5),
        AWAKEN(2), WEAVE(12), FALL(8), POUNCE(6), COMMAND(12), ASCEND(6),
        /** Apparitions : il s'assemble, il dort, il sort de l'oeil, il traverse le ciel. */
        FORGE(2), SLUMBER(2), HATCH(2), BREACH(2);

        /** Ticks pour quitter la posture précédente. */
        final float blend;

        Gesture(float blend) { this.blend = blend; }
    }

    /** Geste en cours d'un Gardien. */
    public static final class State {
        Gesture gesture = Gesture.NONE;
        float start, length;
        /** Entité suivie du regard, sinon un point, sinon rien. */
        int follow;
        Vec3 look;
        /** Réglage propre au geste : angle de départ et vitesse du tour pour le balayage, côté pour la queue. */
        float value, rate;
        float[] from = REST;
        /** Vol sur place : 0 en vol, 1 immobile, sans à-coup entre les deux. */
        float still, stillBefore;
        /** Posé : hauteur de l'entité au-dessus du sol (0 en vol), puis passage doux du vol au sol. */
        float altitude, ground, groundBefore;
        boolean standing;
        /** Pas : phase de la marche en foulées, allure (blocs par tick, rotation comprise) et place des pattes. */
        float stride, strideBefore, pace, paceBefore;
        int breath;
        /** Port de tête fier, quand aucune attaque ne commande le cou. */
        float proud, proudBefore;
        /** Allure sans la rotation (blocs par tick), courbe de la trajectoire (radians par bloc) et rotation par tick, lissées. */
        float going, goingBefore, curl, curlBefore, spin, spinBefore;
        double x, z, yaw, shown;
        /** Hauteur au-dessus du sol pendant le vol (blocs), maintenant et au tick d'avant. */
        float over = 99, overBefore = 99;
        /** Hauteur du sol sous lui, dans le monde. */
        double under = -999;
        boolean moved;
        final Stance stance = new Stance();
        final TailMotion tail = new TailMotion();
    }

    public interface Moving {
        State chaostemple$motion();
    }

    private GuardianMotion() {}

    public static State of(DraconicGuardianEntity guardian) {
        return ((Moving) guardian).chaostemple$motion();
    }

    public static Gesture gesture(DraconicGuardianEntity guardian) {
        return of(guardian).gesture;
    }

    public static void begin(DraconicGuardianEntity guardian, Gesture gesture, float length, int follow, Vec3 look, float value, float rate) {
        State s = of(guardian);
        s.from = raw(guardian, 0).clone();
        // Après un tour complet, il ne se dévisse pas dans l'autre sens.
        s.from[BODY_YAW] = (float) Math.IEEEremainder(s.from[BODY_YAW], Mth.TWO_PI);
        s.from[BODY_ROLL] = (float) Math.IEEEremainder(s.from[BODY_ROLL], Mth.TWO_PI);
        s.gesture = gesture;
        s.start = guardian.tickCount;
        s.length = length;
        s.follow = follow;
        s.look = look;
        s.value = value;
        s.rate = rate;
        if (!Entrance.is(gesture) || look == null || guardian.ringBufferIndex < 0) return;
        // Il change de place d'un coup : son corps ne garde pas la trace d'où il était.
        Vec3 at = Entrance.place(guardian, 0);
        guardian.setYRot((float) Math.toDegrees(rate));
        for (double[] was : guardian.ringBuffer) {
            was[0] = Mth.wrapDegrees(guardian.getYRot());
            was[1] = at.y;
        }
        if (gesture == Gesture.SLUMBER) s.ground = s.groundBefore = 1; // déjà couché quand on le découvre, pas en train de se poser
    }

    /** Reprend un geste déjà entamé au lieu de le rejouer depuis le début. */
    public static void skip(DraconicGuardianEntity guardian, float ticks) {
        of(guardian).start -= ticks;
    }

    /** Point regardé, ou repère de la scène en cours. */
    public static Vec3 look(DraconicGuardianEntity guardian) {
        return of(guardian).look;
    }

    /** Ticks écoulés depuis le début du geste en cours. */
    public static float elapsed(DraconicGuardianEntity guardian) {
        return guardian.tickCount - of(guardian).start;
    }

    /** Un tick, des deux côtés. */
    public static void tick(DraconicGuardianEntity guardian, State s) {
        s.stillBefore = s.still;
        s.still += ((guardian.getPhaseManager().getCurrentPhase().getIsStationary() ? 1 : 0) - s.still) * 0.12F;
        Level level = guardian.level();
        double[][] trail = new double[24][];
        for (int i = 0; i < trail.length; i++) trail[i] = guardian.getLatencyPos(i, 1);
        s.overBefore = s.over;
        s.over = (float) Math.min(99, guardian.getY() - level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(guardian.getX()), Mth.floor(guardian.getZ())));
        s.under = guardian.getY() - s.over;
        walk(s, guardian.getX(), guardian.getZ(), Math.toRadians(trail[7][0]), lead(trail), raw(guardian, 1), guardian.getY() - s.altitude,
                (x, z) -> Relief.surface(level, x, z, level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z))));
        swish(s, still(guardian, 1), trail, WingBeat.of(guardian, 1), pose(guardian, 1), guardian.getX(), guardian.getY(), guardian.getZ());
    }

    /** Fait avancer la queue d'un tick, une fois le reste du corps en place. */
    public static void swish(State s, float still, double[][] trail, float flap, float[] p, double x, double y, double z) {
        org.joml.Vector3f hips = GuardianHitboxes.croup(trail, flap, p);
        s.tail.tick(s, p, trail, flap * Mth.TWO_PI, Math.toRadians(trail[7][0]) + p[BODY_YAW], x + hips.x, y + hips.y, z + hips.z, y - s.altitude, run(s.going), bound(s.going));
    }

    public static float[] swung(State s, float[] pose, float partial) {
        float[] p = pose.clone();
        s.tail.put(p, partial);
        return p;
    }

    /**
     * Avance les pas du chemin parcouru ; tourner sur place fait aussi marcher.
     *
     * @param yaw orientation du corps affiché, sans le geste ; base : hauteur du sol sous lui
     */
    public static void walk(State s, double x, double z, double yaw, double lead, float[] pose, double base, Stance.Floor floor) {
        lead *= s.ground;
        s.breath++;
        s.proudBefore = s.proud;
        s.proud += ((s.gesture == Gesture.STALK || s.gesture == Gesture.NONE ? 1 : s.gesture == Gesture.RUN ? 0.55F : 0) - s.proud) * 0.12F;
        s.groundBefore = s.ground;
        s.strideBefore = s.stride;
        s.paceBefore = s.pace;
        s.ground += ((s.standing ? 1 : 0) - s.ground) * 0.2F;
        if (!s.standing && s.ground < 0.05F) s.ground = 0; // envolé pour de bon : il peut se mettre en boule
        double spin = Math.IEEEremainder(yaw - s.yaw, Mth.TWO_PI);
        if (Math.abs(spin) > 0.5 || !s.moved) spin = 0;
        s.moved = true;
        s.spinBefore = s.spin;
        s.curlBefore = s.curl;
        s.goingBefore = s.going;
        s.spin += ((float) spin - s.spin) * 0.2F;
        double shown = yaw + pose[BODY_YAW] + lead, turn = Math.IEEEremainder(shown - s.shown, Mth.TWO_PI), vx = x - s.x, vz = z - s.z, speed = Math.hypot(vx, vz);
        if (speed > 3) vx = vz = speed = 0; // téléporté
        double moved = speed + Math.min(0.5, Math.abs(turn) * 5.2) * Math.max(0, 1 - speed / 0.5);
        s.pace += ((float) moved - s.pace) * 0.35F;
        s.going += ((float) speed - s.going) * 0.35F;
        // Rayon du cercle qu'il décrit ; sur place, il se courbe au plus serré.
        s.curl += (Mth.clamp((float) (spin / Math.max(speed, 0.2)), -0.09F, 0.09F) - s.curl) * 0.25F;
        float run = run(s.going);
        double rate = moved / Stance.strideLength(run, bound(s.going), s.going);
        s.stride += (float) rate;
        if (s.stride > 64) {
            s.stride -= 64;
            s.strideBefore -= 64;
        }
        if (Math.max(s.ground, s.groundBefore) < 0.002F) s.stance.lift();
        else s.stance.tick(x, z, shown, vx, vz, turn, rate, s.stride, run, pose[BRACE], held(pose), base, floor);
        s.x = x;
        s.z = z;
        s.yaw = yaw;
        s.shown = shown;
    }

    /** Le corps affiché a sept ticks de retard ; au sol, il en rattrape une partie pour rester dans l'axe de sa trajectoire, sans jamais la dépasser. */
    public static double lead(double[][] trail) {
        double sum = 0;
        for (int i = 0; i < 5; i++) sum += Mth.wrapDegrees(trail[i][0] - trail[7][0]);
        return Math.toRadians(sum / 5);
    }

    /** 0 au pas, 1 dès le trot. */
    private static float run(float pace) {
        return ramp(pace, 0.34F, 0.6F);
    }

    /** 0 au trot, 1 au galop. */
    private static float bound(float pace) {
        return ramp(pace, 0.7F, 1.02F);
    }

    /** Pattes qui suivent le corps au lieu d'être ancrées : calé pour freiner, ou en l'air pendant un bond. */
    private static float held(float[] pose) {
        return Math.max(Mth.clamp(pose[BRACE] * 1.4F, 0, 1), ramp(pose[HOP], 0.12F, 0.45F));
    }

    public static void stand(DraconicGuardianEntity guardian, float altitude) {
        stand(of(guardian), altitude);
    }

    /** @param altitude 0 pour redécoller ; la dernière hauteur sert encore le temps de quitter le sol */
    public static void stand(State s, float altitude) {
        s.standing = altitude > 0;
        if (s.standing) s.altitude = altitude;
    }

    public static float altitude(DraconicGuardianEntity guardian) {
        return of(guardian).standing ? of(guardian).altitude : 0;
    }

    /** 0 en vol, 1 posé. */
    public static float ground(DraconicGuardianEntity guardian) {
        return of(guardian).ground;
    }

    public static float still(DraconicGuardianEntity guardian, float partial) {
        State s = of(guardian);
        return Mth.lerp(partial, s.stillBefore, s.still);
    }

    /** Posture à cet instant. */
    public static float[] sample(DraconicGuardianEntity guardian, float partial) {
        return swung(of(guardian), pose(guardian, partial), partial);
    }

    /** Tout le corps, sauf l'élan de la queue. */
    private static float[] pose(DraconicGuardianEntity guardian, float partial) {
        State s = of(guardian);
        double[][] trail = new double[24][];
        for (int i = 0; i < trail.length; i++) trail[i] = guardian.getLatencyPos(i, partial);
        return body(s, raw(guardian, partial), trail, still(guardian, partial), WingBeat.of(guardian, partial), guardian.tickCount + partial - s.start, guardian.getPosition(partial), partial);
    }

    /**
     * Du geste au corps entier, là où il est : griffes accrochées, effleurant le sol ou posées dessus.
     * Tout ce qui montre le Gardien passe par ici, le jeu comme les essais : aucun ne peut oublier une étape.
     *
     * @param t ticks depuis le début du geste
     */
    public static float[] body(State s, float[] raw, double[][] trail, float still, float flap, float t, Vec3 at, float partial) {
        float[] pose = soar(s, raw, partial, flap);
        if ((s.gesture == Gesture.HATCH || s.gesture == Gesture.BREACH) && s.look != null && t <= s.length) return hold(s, pose, trail, flap, t, at.x, at.y, at.z);
        if (Math.max(s.ground, s.groundBefore) >= 0.002F) return settle(s, pose, partial, trail, GuardianHitboxes.lift(trail, still), flap, at.x, at.z);
        float over = Mth.lerp(partial, s.overBefore, s.over);
        return over > REACH ? pose : brush(pose, trail, flap, over, eager(s));
    }

    /** Où il se tient au bord de l'oeil : écart sur les côtés, et distance devant lui (blocs). */
    public static final float CLAW_SIDE = 5.3F, CLAW_FAR = 8.4F;

    /** Il sort de l'oeil : ses deux griffes avant restent plantées sur le bord pendant qu'il se hisse ; look : centre de l'oeil. t : ticks depuis le début du geste. */
    private static float[] hold(State s, float[] pose, double[][] trail, float flap, float t, double x, double y, double z) {
        if (s.gesture == Gesture.BREACH) return pierce(s, pose, trail, flap, t, x, y, z);
        float u = t * 600 / Math.max(1, s.length), off = 1 - ramp(u, 424, 434);
        float[] p = pose.clone();
        double facing = Math.toRadians(trail[7][0]), c = Math.cos(facing), q = Math.sin(facing);
        for (int leg = 0; leg < 2; leg++) {
            float at = leg == 0 ? 128 : 84, w = ramp(u, at, at + 9) * off, slam = Math.max(0, 1 - Mth.clamp((u - at) / 14, 0, 1)), side = leg == 0 ? -CLAW_SIDE : CLAW_SIDE, far = CLAW_FAR - 3 * slam;
            if (w > 0) p[SCAPULA + leg] = -0.4F * (1 - ramp(u, 280, 330)); // l'épaule accompagne le bras tendu
            float high = 0.03F + 4.5F * Mth.sin(Mth.PI * Mth.clamp((u - at) / 14, 0, 1));
            Stance.grip(p, trail, flap, leg, new org.joml.Vector3f((float) (s.look.x + side * c + far * q - x), (float) (s.look.y + high - y), (float) (s.look.z + side * q - far * c - z)), facing + (leg == 0 ? -0.22 : 0.22), w, false);
        }
        return p;
    }

    /** Il se penche par le trou du ciel : ses bras sortent, ses griffes crochent le dessous du bord, d'un côté puis de l'autre, et raclent quand il est tiré en arrière ; look : centre du trou. */
    private static float[] pierce(State s, float[] pose, double[][] trail, float flap, float t, double x, double y, double z) {
        float u = t * 600 / Math.max(1, s.length), off = 1 - ramp(u, 422, 427), slip = ramp(u, 416, 424);
        float[] p = pose.clone();
        double facing = Math.toRadians(trail[7][0]);
        for (int leg = 0; leg < 2; leg++) {
            float at = leg == 0 ? 354 : 340, w = ramp(u, at - 6, at) * off, in = 1 - Mth.clamp((u - at) / 8, 0, 1), out = Mth.sin(Mth.PI * in);
            // Le vrai bord du trou dans cette direction : la griffe passe dessous, puis se referme dessus.
            double a = facing - Math.PI / 2 + (leg == 0 ? -2.52 : 2.52), r = (fr.chaostemple.fx.Fx.skyRim(a) + 0.4 - 2 * slip) * (1 - 0.45 * in);
            Stance.grip(p, trail, flap, leg, new org.joml.Vector3f((float) (s.look.x + Math.cos(a) * r - x), (float) (s.look.y - 0.75 - 3.4 * out + 5 * in * in - y), (float) (s.look.z + Math.sin(a) * r - z)), facing, w, true);
        }
        return p;
    }

    /** Le geste seul, avant que le corps ne soit posé sur ses pattes. */
    private static float[] raw(DraconicGuardianEntity guardian, float partial) {
        State s = of(guardian);
        if (s.gesture == Gesture.NONE && (s.from == REST || guardian.tickCount - s.start > 40)) return REST;
        float yaw = 0, pitch = 0;
        Entity entity = s.follow == 0 ? null : guardian.level().getEntity(s.follow);
        Vec3 at = entity != null ? entity.getPosition(partial).add(0, entity.getBbHeight() / 2, 0) : s.look;
        if (scythes(s.gesture)) {
            yaw = scytheYaw(s, guardian.tickCount + partial - s.start, Math.toRadians(guardian.getLatencyPos(7, partial)[0]));
        } else if (at != null) {
            double facing = Math.toRadians(guardian.getLatencyPos(5, partial)[0]);
            double x = at.x - guardian.getX() - Math.sin(facing) * 6, y = at.y - guardian.getY() - 5, z = at.z - guardian.getZ() + Math.cos(facing) * 6;
            yaw = (float) Math.IEEEremainder(Math.atan2(x, -z) - facing, Mth.TWO_PI);
            pitch = (float) Math.atan2(-y, Math.hypot(x, z));
        }
        return sample(s, guardian.tickCount + partial - s.start, yaw, pitch, guardian.tickCount + partial);
    }

    public static boolean scythes(Gesture g) {
        return g == Gesture.PERCH || g == Gesture.SWEEP;
    }

    /**
     * Faux du Chaos : de combien la tête doit être tournée, par rapport au corps, pour regarder pile là où tombe le rayon.
     * look.x : angle du rayon au départ (autour du centre), look.y : ce qu'il avance à chaque tick. facing : orientation du corps affiché.
     */
    public static float scytheYaw(State s, float t, double facing) {
        if (s.look == null) return 0;
        double at = s.look.x + s.look.y * (s.gesture == Gesture.SWEEP ? Mth.clamp(t, 0, s.length) : 0);
        return (float) Math.IEEEremainder(at + Math.PI / 2 - facing, Mth.TWO_PI);
    }

    /** Le cou, la queue et les ailes se relèvent juste assez pour ne pas s'enfoncer dans les dalles ; height : hauteur de l'entité au-dessus du sol. */
    private static void clear(float[] p, double[][] trail, float[] port, float flap, float height, float ground) {
        for (int pass = 0; pass < 9; pass++) {
            org.joml.Vector3f[] c = GuardianHitboxes.centres(trail, port, flap, p), w = GuardianHitboxes.tips(trail, flap, p);
            float head = Math.min(c[c.length - 1].y - 1.15F - Math.max(0, p[JAW]) * 1.9F, c[GuardianHitboxes.Zone.HEAD.ordinal()].y - 2.3F);
            float tail = Math.min(c[GuardianHitboxes.Zone.TAIL5.ordinal()].y - 1.6F, Math.min(c[GuardianHitboxes.Zone.TAIL4.ordinal()].y, c[GuardianHitboxes.Zone.TAIL3.ordinal()].y) - 1);
            float dip = Math.max(0, -height - head) * ground, drag = Math.max(0, -height - tail) * ground;
            float left = Math.max(0, -height + 0.5F - Math.min(w[0].y, w[2].y)), right = Math.max(0, -height + 0.5F - Math.min(w[1].y, w[3].y)), most = Math.max(left, right);
            if (dip < 0.05F && drag < 0.05F && most < 0.05F) break;
            p[RISE] -= 0.07F * dip;
            p[ARCH] -= 0.09F * dip;
            p[HEAD_PITCH] -= 0.08F * dip;
            p[TAIL_PITCH] -= 0.3F * drag;
            if (p[WINGS] > 0.1F && most > 0) {
                p[LIFT] += 0.028F * (left + right);
                p[SKEW] += 0.028F * (left - right);
                p[FOLD] -= 0.012F * most;
            }
        }
    }

    /** Hauteur sous laquelle une patte qui pend peut toucher le sol (blocs). */
    private static final float REACH = 18;

    /** 1 quand il descend, 0 quand il monte. */
    public static float eager(State s) {
        return Math.max(s.gesture == Gesture.ASCEND || s.gesture == Gesture.POUNCE ? 0.55F : 0, Mth.clamp((s.overBefore - s.over) / 0.6F, 0, 1)); // en bondissant, ses pattes gardent le contact au lieu de s'enfoncer
    }

    /** Au ras du sol sans être posé : les pattes l'effleurent et se plient. */
    public static float[] brush(float[] pose, double[][] trail, float flap, float over, float eager) {
        if (over > REACH || over < 0) return pose;
        float[] p = pose.clone();
        clear(p, trail, new float[6], flap, over, 0);
        Stance.touch(p, trail, flap, over, eager);
        return p;
    }

    /** Pose le corps sur ses pattes, puis laisse le poids, la tête et la queue répondre à la marche. */
    public static float[] settle(State s, float[] pose, float partial, double[][] trail, float[] port, float flap, double x, double z) {
        float[] p = pose.clone();
        float ground = Mth.lerp(partial, s.groundBefore, s.ground), pace = Mth.lerp(partial, s.paceBefore, s.pace), stride = Mth.lerp(partial, s.strideBefore, s.stride);
        float going = Mth.lerp(partial, s.goingBefore, s.going), run = run(going), gallop = bound(going), held = held(pose), hop = Math.max(0, pose[HOP]), swing = Mth.clamp(pace / 0.12F, 0, 1) * Mth.lerp(run, 0.52F, 0.8F) * (1 - held);
        p[GROUND] = ground;
        // Posé, il ne lève les griffes avant que s'il se cabre ; sinon elles portent le poids.
        p[CLAWS] *= Mth.lerp(ground, 1, ramp(-p[BODY_PITCH], 0.3F, 0.5F));
        // Ailes à demi repliées sur les côtés quand aucun geste ne s'en sert.
        float own = p[WINGS], idle = (1 - own) * ground, all = own + idle;
        if (all > 0.001F) {
            float bob = Mth.sin(stride * Mth.TWO_PI * 2) * swing;
            p[LIFT] = (p[LIFT] * own + (Mth.lerp(run, 0.62F, 0.5F) + 0.1F * bob * (1 - 0.4F * run)) * idle) / all;
            p[SWEEP] = (p[SWEEP] * own + Mth.lerp(run, 0.55F, 1.12F) * idle) / all;
            p[PITCH] = (p[PITCH] * own + 0.05F * idle) / all;
            p[FOLD] = (p[FOLD] * own + (Mth.lerp(run, 1.05F, 0.5F) - 0.1F * bob) * idle) / all;
            p[WINGS] = all;
        }
        // Au pas, l'épaule plonge du côté qui porte, le bassin roule à contretemps et la colonne ondule de l'un à l'autre.
        float turn = stride * Mth.TWO_PI, walk = swing * ground * (1 - run), firm = run * ground * (1 - held), trot = firm * (1 - gallop), bound = firm * gallop;
        float sway = Mth.sin(turn + 0.5F) * walk, late = Mth.sin(turn - 1.05F) * walk, step = Mth.cos(turn * 2 - 0.4F) * walk;
        p[BODY_ROLL] += 0.1F * sway;
        p[BODY_YAW] += 0.085F * sway;
        p[SPINE_YAW] += -0.24F * late;
        p[SPINE_ROLL] += -0.17F * late;
        p[SPINE_PITCH] += 0.045F * step;
        p[NECK_YAW] -= 0.24F * sway;
        p[HEAD_YAW] -= 0.12F * sway;
        p[HEAD_ROLL] -= 0.06F * sway;
        p[RISE] -= 0.1F * Mth.cos(turn * 2 + 0.5F) * walk + 0.13F * walk;
        p[ARCH] += 0.13F * Mth.cos(turn * 2 - 0.3F) * walk + 0.1F * walk;
        p[HOP] += 0.07F * step - 0.05F * walk;
        // Le bras pousse, l'omoplate recule : les deux épaules roulent l'une après l'autre.
        for (int fore = 0; fore < 2; fore++) p[SCAPULA + fore] += 0.24F * Mth.cos(turn + (fore == 0 ? 0 : Mth.PI) + 0.35F) * walk - 0.42F * Mth.cos(turn + Mth.TWO_PI * (Stance.phase(fore, gallop) - 0.02F)) * firm;
        // Dans une courbe, tout le corps épouse le cercle : la tête regarde où il va, le tronc plie, la queue suit la trace.
        float curl = Mth.lerp(partial, s.curlBefore, s.curl) * ground * (1 - held), spin = Mth.lerp(partial, s.spinBefore, s.spin) * ground;
        p[BODY_YAW] += (float) lead(trail) * ground;
        p[SPINE_YAW] -= 5.2F * curl;
        p[TAIL_YAW] -= 13 * curl;
        p[NECK_YAW] += 7.5F * curl;
        p[HEAD_YAW] += 2.2F * curl;
        // Il se couche vers l'intérieur, d'autant plus qu'il va vite.
        float bank = Pose.soft(going * spin * 5.5, 0.24);
        p[BODY_ROLL] -= bank;
        p[HEAD_ROLL] += 0.7F * bank;
        // Au trot, les diagonales portent à tour de rôle : le corps rebondit deux fois par foulée, presque à plat.
        float two = Mth.cos(turn * 2 - 0.25F);
        p[HOP] += (0.1F * two - 0.1F) * trot;
        p[SPINE_YAW] += 0.09F * Mth.cos(turn) * trot;
        p[BODY_YAW] -= 0.04F * Mth.cos(turn) * trot;
        p[SPINE_ROLL] += 0.07F * Mth.sin(turn) * trot;
        p[RISE] -= (0.05F * two - 0.02F) * trot;
        // Au galop, il bascule : la croupe descend quand l'arrière porte, puis il tombe sur ses épaules et l'avant le relance.
        float tip = Mth.cos(turn - Mth.TWO_PI * 0.2F), pitch = 0.088F * tip * bound, stretch = Mth.cos(turn - Mth.TWO_PI * 0.97F);
        p[BODY_PITCH] += pitch - 0.02F * bound;
        p[SPINE_PITCH] += (0.28F * stretch - 0.01F) * bound;
        p[HOP] += (0.135F * Mth.cos(turn * 2 - Mth.TWO_PI * 1.91F) - 0.07F) * bound;
        p[BODY_ROLL] += 0.035F * Mth.cos(turn - 0.9F) * bound;
        p[SPINE_ROLL] -= 0.06F * Mth.cos(turn - 0.9F) * bound;
        // Le cou amortit : la tête reste presque immobile pendant que le corps bascule dessous.
        float calm = 0.17F * Mth.cos(turn - Mth.TWO_PI * 0.23F) * bound;
        p[RISE] -= 1.15F * calm;
        p[ARCH] -= 0.9F * calm;
        p[HEAD_PITCH] -= 0.8F * calm;
        p[NECK_YAW] -= 0.05F * Mth.cos(turn) * firm;
        // La queue ondule de haut en bas, lancée par la croupe.
        p[TAIL_PITCH] += 0.1F * firm;
        p[TAIL_HEAVE] += 0.2F * bound + 0.06F * trot;
        p[TAIL_BEAT] = turn - 1.2F;
        p[TAIL_WAVE] += 0.1F * firm;
        // Entre deux attaques, il porte la tête haute : le cou monte du poitrail puis se recourbe.
        float proud = Mth.lerp(partial, s.proudBefore, s.proud) * ground;
        p[RISE] -= 0.62F * proud;
        p[BODY_PITCH] -= 0.055F * proud * (1 - run);
        p[ARCH] += 0.4F * proud;
        p[HEAD_PITCH] += 0.2F * proud;
        p[BREATH] = Mth.sin((s.breath + partial) * 0.075F) * (1 + run);
        s.stance.apply(p, trail, flap, x, z, Math.toRadians(trail[7][0]) + p[BODY_YAW], s.altitude, partial, stride, run, gallop, going, Mth.lerp(partial, s.curlBefore, s.curl), held, hop, s.breath);
        // Dès qu'il s'envole, le sol reste en bas : ses pattes ne se plient plus contre un sol qui monterait avec lui.
        float high = s.standing ? s.altitude : Math.max(s.altitude, Mth.lerp(partial, s.overBefore, s.over));
        Stance.touch(p, trail, flap, high, s.standing ? 1 : eager(s));
        clear(p, trail, port, flap, high, ground);
        return p;
    }

    /** Retard de la queue sur le corps, en ticks. */
    private static final float DRAG = 6;

    public static float[] sample(State s, float t, float lookYaw, float lookPitch, float age) {
        float[] pose = shape(s, t, lookYaw, lookPitch, age);
        // La queue est lourde : quand le corps pivote ou bascule, elle reste d'abord en arrière, puis suit.
        float[] past = shape(s, Math.max(0, t - DRAG), lookYaw, lookPitch, age - DRAG);
        pose[TAIL_YAW] += soft((float) Math.IEEEremainder(past[BODY_YAW] - pose[BODY_YAW], Mth.TWO_PI) * 0.9, 1.5);
        pose[TAIL_PITCH] += soft((pose[BODY_PITCH] - past[BODY_PITCH]) * 1.2, 0.8);
        return pose;
    }

    private static float[] shape(State s, float t, float lookYaw, float lookPitch, float age) {
        float[] pose = target(s, Math.min(t, s.length), lookYaw, lookPitch, age);
        pose = mix(s.from, pose, ease(t / s.gesture.blend));
        return t > s.length ? mix(pose, REST, ease((t - s.length) / 16)) : pose;
    }

    /** Éveil : tick où le cristal i donne sa force, pour une scène de n ticks. Les premiers prennent leur temps, les derniers se bousculent. */
    public static float gift(int i, float n) {
        return n * (0.2F + 0.52F * (1 - (float) Math.pow(1 - i / 13.0, 1.45)));
    }

    /** Part de la force déjà reçue. */
    public static float given(float t, float n) {
        float sum = 0;
        for (int i = 0; i < 14; i++) sum += ramp(t, gift(i, n), gift(i, n) + 12);
        return sum / 14;
    }

    /** Sursaut au dernier cristal reçu. */
    private static float jolt(float t, float n) {
        float last = 99;
        for (int i = 0; i < 14; i++) if (t >= gift(i, n)) last = t - gift(i, n);
        return (float) Math.exp(-last * 0.26F) * ramp(last, 0, 1.5F);
    }

    private static float ease(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** 0 avant a, 1 après b, doux entre les deux. */
    private static float ramp(float t, float a, float b) {
        return ease((t - a) / (b - a));
    }

    private static void wings(float[] p, float weight, float lift, float sweep, float pitch, float fold) {
        p[WINGS] = weight;
        p[LIFT] = lift;
        p[SWEEP] = sweep;
        p[PITCH] = pitch;
        p[FOLD] = fold;
    }

    /** Déploiement au bord du trou : levée, recul, inclinaison de la voilure, pli de la main. Ce chemin passe entre le bord et le corps sans jamais les toucher. */
    private static final float[][] UNFOLD = {{1.5F, 1, -0.5F, 2.9F}, {1.75F, 0.9F, -0.28F, 3.05F}, {1.6F, 0.62F, -0.13F, 2.75F}, {1.61F, -0.03F, -0.14F, 2.95F}, {1.73F, 0.06F, 0.37F, 1.83F}, {1.42F, -0.24F, 0.36F, 1.14F}, {1.05F, -0.2F, 0.4F, 0.4F}, {0.85F, -0.2F, 0.4F, 0.2F}};

    private static float unfold(float u, int joint) {
        float at = Mth.clamp((u - 300) / 7.4F, 0, UNFOLD.length - 1.001F);
        int i = (int) at;
        return Mth.catmullrom(at - i, UNFOLD[Math.max(0, i - 1)][joint], UNFOLD[i][joint], UNFOLD[i + 1][joint], UNFOLD[Math.min(UNFOLD.length - 1, i + 2)][joint]);
    }

    private static void neck(float[] p, float rise, float arch, float head, float jaw) {
        p[RISE] = rise;
        p[ARCH] = arch;
        p[HEAD_PITCH] = head;
        p[JAW] = jaw;
    }

    /** Tourne le cou puis la tête vers la cible, sans se dévisser. */
    private static void look(float[] p, float yaw, float pitch, float share) {
        yaw = Mth.clamp(yaw, -2.1F, 2.1F) * share;
        p[NECK_YAW] += yaw * 0.7F;
        p[HEAD_YAW] += yaw;
        p[RISE] -= 0.25F * share;
        p[ARCH] += Mth.clamp(pitch, -0.7F, 0.9F) * 0.6F * share;
        p[HEAD_PITCH] += Mth.clamp(pitch, -0.9F, 1.3F) * share;
        p[HEAD_ROLL] -= yaw * 0.15F;
    }

    /** Corps tourné de twist par rapport à la coupe, la tête reste sur le rayon : la même visée pour armer et pour faucher. */
    private static void scythe(float[] p, State s, float aim, float twist, float share) {
        p[BODY_YAW] = twist;
        float turn = Mth.clamp((float) Math.IEEEremainder(aim - twist, Mth.TWO_PI), -2.1F, 2.1F) * share;
        p[NECK_YAW] = 0.75F * turn;
        p[HEAD_YAW] = turn;
        p[HEAD_PITCH] = 0.9F * s.value;
        p[ARCH] = 0.25F * s.value;
    }

    private static float[] target(State s, float t, float yaw, float pitch, float age) {
        float[] p = new float[Pose.SIZE];
        float n = Math.max(1, s.length), k = t / n;
        switch (s.gesture) {
            case NONE -> {}
            case RAIN -> { // dressé, la gueule vers le ciel, il crache ses boules dans la tempête ; value : ticks entre deux tirs
                float up = ramp(t, 0, 14) * (1 - ramp(t, n - 14, n)), every = Math.max(4, s.value), beat = t % every, spit = (float) Math.exp(-beat * 0.35F), load = ramp(beat, every - 5, every);
                neck(p, (-0.62F + 0.3F * spit - 0.2F * load) * up, (-0.5F + 0.22F * spit) * up, (-0.55F + 0.3F * spit - 0.25F * load) * up, (0.4F + 0.95F * spit) * up);
                p[HEAD_ROLL] = 0.12F * Mth.sin(t * 0.21F) * up;
                wings(p, 0.95F * up, 0.45F + 0.34F * Mth.sin(t * 0.33F), -0.18F, -0.1F, -0.1F + 0.25F * Mth.cos(t * 0.33F));
                p[BODY_PITCH] = (-0.85F - 0.08F * spit) * up;
                p[BODY_UP] = (0.5F - 0.25F * spit) * up;
                p[TAIL_PITCH] = 0.7F * up;
                p[TAIL_WAVE] = 0.35F * up;
                p[TAIL_PHASE] = t * 0.2F;
                p[CLAWS] = 0.9F * up;
                p[HIND] = 0.35F * up;
                p[SHAKE] = 0.8F * spit * up;
                p[GLOW] = Math.max(spit, load) * up;
            }
            case COMMAND -> { // la tempête est là-haut : il la mène d'un grand geste d'aile, une fois à droite, une fois à gauche
                float up = ramp(t, 0, 14) * (1 - ramp(t, n - 14, n)), side = Mth.sin(t * 0.17F), cast = (float) Math.pow(Math.abs(side), 3);
                look(p, yaw, pitch, 0.8F * up);
                p[JAW] = (0.25F + 0.75F * cast) * up;
                wings(p, 0.95F * up, 0.75F - 0.35F * cast, -0.1F - 0.15F * cast, -0.1F, 0.12F - 0.2F * cast);
                p[SKEW] = 0.55F * side * up;
                p[BODY_PITCH] = -0.62F * up;
                p[BODY_ROLL] = 0.16F * side * up;
                p[TAIL_PITCH] = 0.45F * up;
                p[TAIL_WAVE] = 0.4F * up;
                p[TAIL_PHASE] = t * 0.24F;
                p[CLAWS] = (0.7F + 0.4F * cast) * up;
                p[HIND] = 0.3F * up;
                p[GLOW] = (0.35F + 0.65F * cast) * up;
                p[HALO] = 0.35F * cast * up;
            }
            case CALL -> { // rejette la tête, puis la jette vers le joueur : l'ordre d'attaquer
                float back = ramp(t, 0, 9) * (1 - ramp(t, 11, 15)), cast = ramp(t, 11, 15) * (1 - ramp(t, n - 12, n));
                neck(p, -0.75F * back - 0.1F * cast, -0.7F * back + 0.25F * cast, -0.5F * back + 0.1F * cast, 1.1F * cast);
                look(p, yaw, pitch, cast);
                wings(p, Math.max(back, cast) * 0.85F, 0.95F * back + 0.1F * cast, 0.2F - 0.35F * cast, 0, 0.35F * back - 0.2F * cast);
                p[CLAWS] = cast;
                p[GLOW] = cast;
                p[SHAKE] = 0.7F * cast;
                p[HALO] = 0.4F * cast;
            }
            case GATHER -> { // se referme sur son coeur, qui s'allume de plus en plus fort
                float in = ramp(t, 0, n * 0.6F), tremble = Mth.sin(age * 2.1F) * 0.03F * k;
                neck(p, 0.35F * in, 0.85F * in, 0.75F * in, 0);
                wings(p, in, -0.55F + tremble, -0.55F, 0.35F, 1.25F);
                p[BODY_PITCH] = 0.2F * in;
                p[TAIL_PITCH] = 0.9F * in;
                p[CLAWS] = 0.7F * in;
                p[HIND] = -0.3F * in;
                p[GLOW] = k;
                p[SHAKE] = 0.5F * k;
                p[HALO] = -0.35F * in;
            }
            case WEAVE -> { // il tisse : les griffes et les ailes tirent des fils invisibles, l'une après l'autre
                float in = ramp(t, 0, 14) * (1 - ramp(t, n - 6, n)), pull = Mth.sin(t * 0.42F), tense = 0.4F + 0.6F * k;
                neck(p, -0.4F * in, -0.25F * in, (0.35F + 0.12F * pull) * in, 0.3F * k);
                p[NECK_YAW] = 0.3F * pull * in;
                p[HEAD_YAW] = 0.35F * Mth.sin(t * 0.42F - 0.6F) * in;
                wings(p, 0.9F * in, 0.75F, -0.05F, -0.1F, 0.35F - 0.3F * Math.abs(pull));
                p[SKEW] = 0.5F * pull * tense * in;
                p[BODY_PITCH] = -0.5F * in;
                p[BODY_ROLL] = 0.14F * pull * in;
                p[CLAWS] = (0.9F + 0.35F * pull) * in;
                p[HIND] = 0.4F * in;
                p[TAIL_PITCH] = 0.4F * in;
                p[TAIL_WAVE] = 0.45F * in;
                p[TAIL_PHASE] = t * 0.3F;
                p[GLOW] = k;
                p[SHAKE] = 0.3F * k;
                p[HALO] = 0.25F * tense * in;
            }
            case BURST -> { // s'ouvre d'un coup
                float open = 1 - ramp(t, n - 16, n), kick = (float) Math.exp(-t * 0.22F);
                neck(p, -0.45F * open, -0.5F * open, -0.45F * open, 1.15F * open);
                wings(p, 0.95F * open, 0.45F + 0.35F * kick, -0.3F, -0.15F, -0.3F * kick);
                p[BODY_PITCH] = -0.35F * open;
                p[BODY_UP] = 0.35F * kick;
                p[TAIL_PITCH] = -0.35F * open;
                p[CLAWS] = open;
                p[GLOW] = open;
                p[SHAKE] = kick;
                p[HALO] = 0.35F * open + 0.6F * kick;
            }
            case TEAR -> { // griffes plantées dans l'air, il déchire l'espace vers la faille
                float reach = ramp(t, 0, 12), rip = ramp(t, 14, 24) * (1 - ramp(t, n - 12, n));
                look(p, yaw, pitch, 0.9F * reach);
                p[JAW] = 0.3F + 0.6F * rip;
                wings(p, 0.8F * reach, 0.65F - 0.5F * rip, 0.45F - 0.5F * rip, 0.1F, 0.55F - 0.6F * rip);
                p[BODY_PITCH] = 0.22F * reach - 0.4F * rip;
                p[BODY_ROLL] = 0.14F * Mth.sin(t * 0.45F) * rip;
                p[CLAWS] = 1.1F * reach - 0.5F * rip;
                p[TAIL_WAVE] = 0.5F * rip;
                p[TAIL_PHASE] = t * 0.4F;
                p[GLOW] = rip;
            }
            case AIM -> { // la tête te suit, un sifflement sort de la gueule
                look(p, yaw, pitch, 1);
                p[ARCH] -= 0.15F;
                p[HEAD_ROLL] += 0.05F * Mth.sin(t * 0.3F);
                p[JAW] = 0.18F + 0.14F * k;
                p[GLOW] = 0.35F * k;
                p[HALO] = 0.15F * k;
            }
            case LOCK -> { // se fige, recule la tête comme un serpent
                look(p, yaw, pitch, 1);
                float coil = ramp(t, 0, n);
                p[RISE] -= 0.55F * coil;
                p[ARCH] += 0.4F * coil;
                p[JAW] = 0.35F + 0.6F * coil;
                wings(p, 0.75F * coil, 0.6F, 0.25F, 0, 0.2F);
                p[GLOW] = 0.4F + 0.6F * coil;
                p[SHAKE] = 0.6F * coil;
                p[HALO] = 0.15F + 0.3F * coil;
            }
            case FIRE -> { // crache le tir, le recul remonte le cou
                float kick = (float) Math.exp(-t * 0.28F);
                look(p, yaw, pitch, 1);
                p[RISE] += 0.3F * kick;
                p[ARCH] -= 0.35F * kick;
                p[HEAD_PITCH] -= 0.35F * (1 - kick) * kick * 4;
                p[JAW] = 0.5F + 0.75F * kick;
                p[BODY_PITCH] = -0.14F * kick;
                wings(p, 0.8F * kick, 0.25F, -0.3F, 0, -0.1F);
                p[GLOW] = kick;
                p[SHAKE] = kick;
            }
            case CHARGE -> { // grand laser et salves : ramasse toute son énergie
                float in = ramp(t, 0, 30);
                look(p, yaw, pitch, 0.6F * in);
                p[RISE] -= 0.7F * in;
                p[ARCH] += 0.3F * in;
                p[JAW] = 0.25F + 0.45F * in;
                wings(p, 0.7F * in, 0.55F + 0.12F * Mth.sin(t * 0.16F), 0.1F, 0, 0.25F);
                p[BODY_PITCH] = -0.18F * in;
                p[CLAWS] = 0.5F * in;
                p[GLOW] = in * (0.65F + 0.35F * Mth.sin(t * 0.5F));
                p[SHAKE] = 0.4F * in;
                p[HALO] = 0.35F * in;
            }
            case BEAM -> { // arc-bouté derrière son rayon
                look(p, yaw, pitch, 1);
                p[RISE] += 0.35F;
                p[JAW] = 1.2F + 0.05F * Mth.sin(age * 2.7F);
                wings(p, 0.85F, 0.3F + 0.06F * Mth.sin(age * 1.1F), -0.35F, -0.1F, -0.05F);
                p[BODY_PITCH] = 0.12F;
                p[CLAWS] = 0.9F;
                p[TAIL_PITCH] = -0.25F;
                p[GLOW] = 1;
                p[SHAKE] = 1;
                p[HALO] = 0.5F;
            }
            case VOLLEY -> { // un coup de tête par boule de feu, une fois à droite, une fois à gauche
                float beat = t / 4, spit = 1 - (beat - Mth.floor(beat)), turn = (Mth.floor(beat) & 1) == 0 ? 1 : -1;
                look(p, yaw, pitch, 0.95F);
                p[RISE] += 0.4F * spit - 0.25F;
                p[HEAD_PITCH] += 0.3F * spit - 0.1F;
                p[NECK_YAW] += 0.13F * turn * spit;
                p[HEAD_ROLL] += 0.18F * turn * spit;
                p[JAW] = 0.45F + 0.75F * spit;
                p[GLOW] = 0.45F + 0.55F * spit;
                p[BODY_PITCH] = -0.05F * spit;
            }
            case RAM -> { // il se ramasse en l'air, ailes dressées, puis fond droit sur sa proie ; value : ticks d'élan
                float wind = Math.max(1, s.value), back = ramp(t, 0, wind * 0.7F) * (1 - ramp(t, wind - 2, wind + 4)), go = ramp(t, wind - 2, wind + 6), flap = (float) Math.exp(-Math.max(0, t - wind) * 0.16F) * go;
                look(p, yaw, pitch, 0.85F * back + 0.4F * go);
                p[RISE] += -0.6F * back + 0.35F * go;
                p[ARCH] += 0.45F * back + 0.05F * go;
                p[HEAD_PITCH] += 0.15F * go;
                p[JAW] = 0.35F * back + (0.55F + 0.45F * ramp(t, wind + 10, wind + 24)) * go;
                wings(p, Math.max(back, 0.9F * go), 1.1F * back + (0.15F - 0.5F * flap + 0.06F * Mth.sin(age * 1.7F)) * go, 0.15F * back + 0.85F * go, 0.1F, 0.1F * back + 0.3F * go);
                p[BODY_PITCH] = -0.42F * back + 0.1F * go;
                p[BODY_UP] = 0.5F * back;
                p[CLAWS] = 0.7F * back + 1.1F * go;
                p[HIND] = 0.4F * back - 0.6F * go;
                p[TAIL_PITCH] = 0.5F * back - 0.1F * go;
                p[TAIL_WAVE] = 0.35F * back;
                p[TAIL_PHASE] = t * 0.5F;
                p[GLOW] = Math.max(t / wind * back, 0.8F * go);
                p[SHAKE] = 0.4F * Math.max(back, go);
                p[HALO] = 0.25F * back - 0.2F * go;
                p[LEVEL] = Math.max(0.6F * back, 0.7F * go);
            }
            case POUNCE -> { // au sol : ramassé comme un fauve, il bondit sur un joueur en vol et referme la gueule ; value : ticks d'élan, rate : ticks de vol
                float wind = Math.max(1, s.value), fly = Math.max(1, s.rate), low = ramp(t, 0, wind * 0.6F) * (1 - ramp(t, wind - 1, wind + 2)), air = ramp(t, wind - 1, wind + 2), snap = ramp(t, wind + fly - 3, wind + fly), fall = ramp(t, wind + fly + 2, wind + fly + 12);
                look(p, yaw, pitch, 0.9F * low + 0.55F * air * (1 - fall));
                p[RISE] += 0.3F * low - 0.25F * air * (1 - snap) + 0.35F * snap * (1 - fall);
                p[JAW] = 0.35F * low + 1.25F * air * (1 - snap) + 0.08F * snap;
                p[HEAD_ROLL] += 0.5F * snap * (1 - fall) * Mth.sin((t - wind - fly) * 0.9F);
                float beat = (float) Math.exp(-Math.max(0, t - wind) * 0.2F);
                wings(p, Math.max(low, air), 0.95F * low + (0.5F - 0.85F * beat) * air + 0.65F * fall, 0.25F * low + 0.1F * air - 0.25F * fall, 0, 0.45F * low - 0.1F * air);
                p[CROUCH] = 0.95F * low;
                p[HOP] = -0.25F * low;
                p[BODY_PITCH] = 0.16F * low - 0.6F * air * (1 - 0.7F * fall);
                p[CLAWS] = 1.2F * air * (1 - 0.4F * fall);
                p[HIND] = -0.75F * air * (1 - fall) + 0.55F * fall;
                p[TAIL_PITCH] = -0.5F * low + 0.35F * air;
                p[TAIL_YAW] = 0.7F * Mth.sin(t * 0.55F) * low;
                p[TAIL_WAVE] = 0.35F * low;
                p[TAIL_PHASE] = t * 0.7F;
                p[GLOW] = Math.max(t / wind * low, air * (1 - fall));
                p[SHAKE] = 0.4F * low + snap * (1 - fall);
                p[LEVEL] = Math.max(low, 0.5F * air + 0.5F * fall);
            }
            case CLIMB -> { // monte, le nez déjà vers le ciel
                float up = ramp(t, 0, 14);
                neck(p, -0.45F * up, -0.6F * up, -0.35F * up, 0);
                p[BODY_PITCH] = -0.4F * up;
                p[TAIL_PITCH] = -0.45F * up;
                p[CLAWS] = -0.3F * up;
                p[HIND] = -0.4F * up;
            }
            case STOOP -> { // suspendu, ailes dressées : il te fixe avant de tomber
                float hang = ramp(t, 0, 10);
                look(p, yaw, pitch, hang);
                p[JAW] = 0.25F + 0.75F * ramp(t, n - 10, n);
                wings(p, hang, 1.15F, 0.1F, -0.1F, -0.15F + 0.05F * Mth.sin(age * 0.8F));
                p[BODY_PITCH] = 0.25F * hang;
                p[CLAWS] = hang;
                p[HIND] = 0.4F * hang;
                p[TAIL_PITCH] = -0.6F * hang;
                p[GLOW] = k;
                p[HALO] = 0.3F * k;
            }
            case DIVE -> { // value : ticks avant l'impact ; il se redresse juste avant de toucher. Une flèche : ailes plaquées, cou droit, queue tendue, sans jamais tourner sur lui-même
                float dart = ramp(t, 0, 5);
                neck(p, 0.25F * dart, 0.1F * dart, 0.05F * dart, 0.7F * dart);
                wings(p, dart, 0.12F + 0.03F * Mth.sin(age * 2.6F), 1.25F, 0.15F, 0.35F);
                p[CLAWS] = 1.2F * dart;
                p[HIND] = -0.7F * dart;
                float flare = s.value <= 0 ? 0 : ramp(t, s.value - 5, s.value - 1);
                p[LEVEL] = flare;
                p[BODY_PITCH] = -0.2F * flare;
                p[SWEEP] -= 0.9F * flare;
                p[LIFT] += 0.6F * flare;
                p[HIND] += 1.1F * flare;
                p[GLOW] = 1;
                p[SHAKE] = 0.5F * dart;
            }
            case LAND -> { // il s'écrase et s'enfonce dans les dalles, glisse sur le ventre, puis s'arrache du sol en hurlant
                float crash = 1 - ramp(t, 13, 24), bounce = (float) Math.exp(-t * 0.2F) * Mth.sin(t * 0.9F), up = ramp(t, 22, 32) * (1 - ramp(t, n - 10, n));
                neck(p, 0.45F * crash - 0.55F * up, 0.4F * crash - 0.45F * up, -0.15F * crash - 0.4F * up, 0.35F * crash + 1.15F * up);
                p[HEAD_ROLL] = 0.35F * bounce;
                wings(p, 1 - ramp(t, n - 10, n), -0.28F * crash + 0.8F * up + 0.25F * bounce, 0.05F * crash - 0.2F * up, 0.1F, -0.15F * up);
                p[BODY_PITCH] = 0.16F * crash + 0.12F * bounce - 0.32F * up;
                p[BODY_ROLL] = 0.1F * bounce;
                p[CLAWS] = 0.45F * up;
                p[TAIL_PITCH] = -1.1F * (float) Math.exp(-t * 0.16F) - 0.3F * up;
                p[TAIL_WAVE] = 0.5F * up;
                p[TAIL_PHASE] = t * 0.5F;
                p[GLOW] = Math.max(crash * 0.6F, up);
                p[SHAKE] = Math.max((float) Math.exp(-t * 0.15F), 0.9F * up);
                p[CROUCH] = 0.92F * crash;
                p[HOP] = -0.03F * crash;
                p[BRACE] = 0.7F * crash;
                p[LEVEL] = 1;
            }
            case PERCH -> { // suspendu au-dessus de l'oeil, il se tord en arrière comme un faucheur qui arme son geste ; value : angle vers le sol où le rayon tombera, rate : sens de la coupe
                float in = ramp(t, 0, 14), wound = ramp(t, 0, Math.max(12, n * 0.8F)), last = ramp(t, n - 7, n), breathe = Mth.sin(t * 0.16F);
                scythe(p, s, yaw, -0.72F * s.rate * wound, 0.86F * in);
                p[RISE] += -0.62F * wound - 0.16F * last;
                p[ARCH] += 0.42F * wound;
                p[JAW] = 0.2F + 0.3F * k + 0.5F * last;
                p[HEAD_ROLL] = 0.22F * s.rate * wound;
                wings(p, in, 0.7F + 0.12F * breathe, -0.12F - 0.1F * last, -0.1F, 0.14F - 0.1F * breathe);
                p[SKEW] = 0.42F * s.rate * wound;
                p[BODY_PITCH] = -0.4F * in - 0.12F * last;
                p[BODY_ROLL] = -0.24F * s.rate * wound;
                p[BODY_UP] = 0.35F * wound + 0.12F * breathe * in;
                p[TAIL_PITCH] = 0.35F * in;
                p[TAIL_YAW] = 1.15F * s.rate * wound;
                p[CLAWS] = 0.75F * in;
                p[HIND] = 0.3F * in;
                p[GLOW] = 0.3F + 0.7F * k;
                p[SHAKE] = 0.35F * last;
                p[HALO] = 0.35F * k;
                p[LEVEL] = 0.6F * in;
            }
            case SWEEP -> { // il fauche : la tête tient le rayon, le corps se détord derrière elle, traverse, et finit armé pour la coupe d'après
                float cut = ramp(t, 0, n), rush = Mth.sin(Mth.PI * k), out = 1 - ramp(t, n - 5, n), pulse = Mth.sin(age * 2.6F);
                scythe(p, s, yaw, Mth.lerp(cut, -0.72F, 0.62F) * s.rate, Mth.lerp(ramp(k, 0, 0.3F), 0.86F, 1));
                p[RISE] += Mth.lerp(cut, -0.78F, -0.34F) + 0.95F * rush;
                p[ARCH] += 0.42F * (1 - cut) - 0.12F * rush + 0.3F * ramp(k, 0.7F, 1);
                p[JAW] = (1.15F + 0.06F * pulse) * out + 0.3F * (1 - out);
                p[HEAD_ROLL] = Mth.lerp(cut, 0.22F, -0.2F) * s.rate - 0.12F * s.rate * rush;
                float beat = Mth.sin(k * Mth.PI * 1.5F);
                wings(p, 1, 0.62F - 0.42F * rush + 0.16F * beat, -0.22F, -0.1F, 0.06F + 0.1F * rush);
                p[SKEW] = Mth.lerp(cut, 0.42F, -0.38F) * s.rate;
                p[BODY_PITCH] = Mth.lerp(cut, -0.52F, -0.4F) + 0.34F * rush;
                p[BODY_ROLL] = (Mth.lerp(cut, -0.24F, 0.2F) + 0.26F * rush) * s.rate;
                p[BODY_UP] = 0.35F - 0.75F * rush;
                p[TAIL_PITCH] = 0.35F - 0.2F * rush;
                p[TAIL_YAW] = Mth.lerp(ramp(k, 0.12F, 1), 1.15F, -1.05F) * s.rate;
                p[CLAWS] = 0.75F + 0.35F * rush;
                p[HIND] = 0.3F - 0.25F * rush;
                p[GLOW] = 1;
                p[SHAKE] = 0.5F * rush;
                p[HALO] = 0.45F;
                p[LEVEL] = 0.6F;
            }
            case REAR -> { // se cabre, ailes et griffes levées : l'onde de choc arrive
                float up = ramp(t, 0, n * 0.55F), hold = Mth.sin(age * 1.9F) * 0.03F * k;
                neck(p, -0.75F * up, -0.55F * up, 0.35F * up, 0.25F + 0.5F * k);
                wings(p, up, 1.2F + hold, 0.1F, -0.15F, -0.2F);
                p[BODY_PITCH] = -0.55F * up;
                p[BODY_UP] = 0.75F * up;
                p[CLAWS] = 1.3F * up;
                p[HIND] = 0.6F * up;
                p[TAIL_PITCH] = -0.75F * up;
                p[GLOW] = k;
                p[HALO] = 0.35F * up;
            }
            case SLAM -> { // retombe de tout son poids, ailes plaquées au sol
                float hit = (float) Math.exp(-Math.max(0, t - 3) * 0.13F) * (1 - ramp(t, n - 10, n));
                neck(p, 0.7F * hit, 0.55F * hit, 0.2F * hit, 1.15F * hit);
                wings(p, hit, -0.2F, -0.25F, 0.2F, 0.1F);
                p[BODY_PITCH] = 0.2F * hit;
                p[BODY_UP] = -0.5F * hit;
                p[CLAWS] = 1.1F * hit;
                p[HIND] = 0.8F * hit;
                p[TAIL_PITCH] = -0.35F * hit;
                p[GLOW] = hit;
                p[SHAKE] = hit;
                p[HALO] = 0.8F * hit;
                p[CROUCH] = 0.8F * hit;
                p[CLAWS] = 0;
                p[BRACE] = 0.7F * hit;
                p[LEVEL] = 1;
            }
            case COIL -> { // il s'enroule sur lui-même : la croupe part d'un côté, la queue se lève derrière, et il te regarde par-dessus l'épaule
                float in = ramp(t, 0, n * 0.75F), last = ramp(t, n - 6, n), quiver = Mth.sin(age * 1.7F) * 0.05F * k;
                p[TAIL_YAW] = (2.05F + 0.35F * last) * s.value * in;
                p[TAIL_PITCH] = -0.42F * in + 0.2F * last;
                p[TAIL_WAVE] = (0.18F + quiver) * in * s.value;
                p[TAIL_PHASE] = t * 0.5F;
                p[NECK_YAW] = -1.15F * s.value * in;
                p[HEAD_YAW] = -1.6F * s.value * in;
                p[HEAD_ROLL] = -0.18F * s.value * in;
                p[RISE] = -0.42F * in;
                p[ARCH] = 0.22F * in;
                p[HEAD_PITCH] = 0.25F * in;
                p[JAW] = 0.18F * in + 0.35F * last;
                p[BODY_YAW] = (0.42F + 0.14F * last) * s.value * in;
                p[BODY_ROLL] = 0.12F * s.value * in;
                p[BODY_PITCH] = 0.1F * in;
                p[CROUCH] = 0.5F * in + 0.24F * last;
                wings(p, 0.85F * in, 0.55F, 0.2F, 0, 0.42F);
                p[SKEW] = 0.25F * s.value * in;
                p[GLOW] = 0.7F * k;
            }
            case LASH -> { // le ressort lâche : les épaules, puis la croupe, puis la queue, maillon après maillon, jusqu'à la lame qui claque
                float hips = ramp(t, 0, 9), whip = ramp(t, 1, 11), speed = Mth.sin(Mth.PI * Mth.clamp((t - 1) / 10, 0, 1)), crack = ramp(t, 9, 12) * (1 - ramp(t, 13, 20)), back = 1 - ramp(t, 14, n), settle = (float) Math.exp(-Math.max(0, t - 11) * 0.16F) * Mth.sin(Math.max(0, t - 11) * 0.42F);
                p[BODY_YAW] = (Mth.lerp(hips, 0.56F, -0.78F) * back - 0.1F * settle) * s.value;
                p[TAIL_YAW] = (Mth.lerp(whip, 2.4F, -1.9F) * back + 0.5F * settle) * s.value;
                // Le bout traîne d'abord loin derrière, puis dépasse d'un coup.
                p[TAIL_WAVE] = (1.25F * speed - 1.1F * crack) * s.value;
                p[TAIL_PHASE] = 5.5F;
                p[TAIL_PITCH] = -0.22F * (1 - whip) + 0.14F * speed - 0.5F * crack - 0.15F * back * whip;
                p[NECK_YAW] = (Mth.lerp(hips, -1.15F, 0.5F) * back) * s.value;
                p[HEAD_YAW] = (Mth.lerp(ramp(t, 0, 7), -1.6F, 0.75F) * back) * s.value;
                p[HEAD_ROLL] = (-0.18F + 0.4F * hips) * back * s.value;
                p[RISE] = (-0.42F + 0.55F * hips) * back - 0.25F * crack;
                p[ARCH] = 0.22F * (1 - hips);
                p[HEAD_PITCH] = 0.25F * (1 - hips) + 0.15F * speed;
                p[JAW] = (0.53F + 0.6F * speed) * back;
                p[BODY_ROLL] = (0.12F * (1 - hips) - 0.26F * speed) * s.value;
                p[BODY_PITCH] = 0.1F * (1 - hips) + 0.16F * speed;
                p[HOP] = 0.3F * speed;
                p[CROUCH] = 0.74F * (1 - hips) + 0.42F * ramp(t, 8, 13) * back;
                p[BRACE] = 0.3F * ramp(t, 8, 13) * back;
                wings(p, 0.9F * back, 0.55F + 0.2F * speed, 0.2F - 0.35F * speed, 0, 0.42F - 0.4F * speed);
                p[SKEW] = Mth.lerp(hips, 0.25F, -0.35F) * back * s.value;
                p[GLOW] = back;
                p[SHAKE] = 0.7F * crack;
            }
            case INHALE -> { // aspire : le cou recule en S, la poitrine se gonfle de lumière
                float in = ramp(t, 0, n * 0.8F);
                neck(p, -0.85F * in, 0.35F * in, 0.45F * in, 0.35F + 0.3F * in);
                wings(p, 0.8F * in, 0.6F, 0.3F, 0, 0.35F);
                p[BODY_PITCH] = -0.25F * in;
                p[CLAWS] = 0.5F * in;
                p[TAIL_PITCH] = -0.15F * in;
                p[GLOW] = in * (0.7F + 0.3F * Mth.sin(t * 0.8F));
                p[SHAKE] = 0.3F * k;
                p[HALO] = -0.3F * in;
            }
            case BREATH -> { // projette la tête et balaie le cône
                float side = Mth.sin(t * 0.16F), out = 1 - ramp(t, n - 8, n);
                neck(p, 0.6F * out, 0.2F * out, 0.1F * out, 1.25F * out);
                p[NECK_YAW] = 0.42F * side * out;
                p[HEAD_YAW] = 0.6F * side * out;
                p[HEAD_ROLL] = -0.2F * side * out;
                wings(p, 0.75F * out, 0.35F + 0.08F * Mth.sin(age * 0.9F), -0.2F, 0, 0);
                p[BODY_PITCH] = 0.15F * out;
                p[CLAWS] = 0.8F * out;
                p[TAIL_YAW] = -0.5F * side * out;
                p[GLOW] = out;
                p[SHAKE] = out;
                p[HALO] = 0.3F * out;
            }
            case TOWED -> { // tiré vers le bas, il se débat de toutes ses forces
                float fight = Mth.sin(t * 0.55F);
                neck(p, -0.55F, -0.5F, -0.3F + 0.25F * fight, 0.75F + 0.3F * fight);
                p[NECK_YAW] = 0.6F * Mth.sin(t * 0.31F);
                p[HEAD_YAW] = 0.8F * Mth.sin(t * 0.31F + 0.5F);
                wings(p, 0.8F, 0.65F + 0.45F * Mth.sin(t * 0.75F), 0.1F, 0, 0.1F + 0.35F * Mth.cos(t * 0.75F));
                p[BODY_PITCH] = -0.25F;
                p[BODY_ROLL] = 0.32F * Mth.sin(t * 0.37F);
                p[CLAWS] = 0.8F + 0.4F * fight;
                p[HIND] = 0.5F;
                p[TAIL_WAVE] = 0.8F;
                p[TAIL_PHASE] = t * 0.6F;
                p[LEVEL] = 0.6F;
            }
            case FALL -> { // sonné en plein vol : il tombe comme une masse, les ailes tirées vers le haut par la chute
                float in = ramp(t, 0, 8);
                neck(p, -0.4F * in, -0.55F * in, (-0.3F + 0.2F * Mth.sin(t * 0.5F)) * in, 0.7F * in);
                p[NECK_YAW] = 0.4F * Mth.sin(t * 0.33F) * in;
                p[HEAD_YAW] = 0.5F * Mth.sin(t * 0.33F - 0.7F) * in;
                p[HEAD_ROLL] = 0.5F * Mth.sin(t * 0.33F - 1.2F) * in;
                wings(p, in, 1.05F + 0.14F * Mth.sin(t * 1.3F), 0.1F, 0.1F, -0.25F + 0.2F * Mth.sin(t * 1.3F + 1));
                p[SKEW] = 0.3F * Mth.sin(t * 0.4F) * in;
                p[BODY_ROLL] = 0.42F * Mth.sin(t * 0.21F) * in;
                p[BODY_PITCH] = 0.2F * in;
                p[TAIL_PITCH] = -0.9F * in;
                p[TAIL_WAVE] = 0.5F * in;
                p[TAIL_PHASE] = t * 0.5F;
                p[CLAWS] = 0.7F * in;
                p[HIND] = 0.7F * in;
                p[SHAKE] = 0.6F * in;
                p[HALO] = -0.4F * in;
                p[LEVEL] = 1;
            }
            case CHAINED -> { // plaqué au sol : il se cabre d'un côté puis de l'autre, la chaîne se tend, et le ramène d'un coup sec
                float turn = (t + 6) / 34, side = (Mth.floor(turn) & 1) == 0 ? 1 : -1, beat = (turn - Mth.floor(turn)) * 34, pull = ramp(beat, 4, 14) * (1 - ramp(beat, 20, 25)), snap = ramp(beat, 21, 25) * (float) Math.exp(-Math.max(0, beat - 25) * 0.35F), strain = Mth.sin(age * 2.3F) * 0.05F * pull;
                neck(p, 0.55F - 0.95F * pull + 0.3F * snap, 0.5F - 0.75F * pull, 0.35F - 0.65F * pull + 0.35F * snap, 0.2F + 1.05F * pull);
                p[NECK_YAW] = (0.55F * side + strain) * pull;
                p[HEAD_YAW] = 0.6F * side * pull;
                p[HEAD_ROLL] = 0.3F * side * pull;
                wings(p, 0.95F, -0.12F + (0.75F + 2 * strain) * pull, 0.15F - 0.25F * pull, 0.15F, 0.35F - 0.45F * pull);
                p[SKEW] = 0.25F * side * pull;
                p[BODY_ROLL] = 0.12F * side * pull;
                p[BODY_YAW] = 0.2F * side * pull;
                p[BODY_PITCH] = 0.08F - 0.22F * pull + 0.08F * snap;
                p[TAIL_PITCH] = -0.25F * pull;
                p[TAIL_YAW] = -0.9F * side * pull;
                p[TAIL_WAVE] = 0.35F * pull + 0.3F * snap;
                p[TAIL_PHASE] = t * 0.5F;
                p[SHAKE] = Math.max(0.6F * pull, 1.3F * snap);
                p[GLOW] = 0.7F * pull;
                p[CROUCH] = 0.94F - 0.76F * pull;
                p[HOP] = -0.2F * snap;
                p[HALO] = -0.45F + 0.35F * pull;
                p[LEVEL] = 1;
            }
            case STUNNED -> { // il s'écrase, rebondit, halète ; il essaie de se relever, retombe, et finit par s'ébrouer
                float crash = (float) Math.exp(-t * 0.16F), bounce = crash * Mth.sin(t * 0.8F), left = n - t, wake = ramp(t, n - 34, n - 10), turn = (t + 30) / 56, beat = (turn - Mth.floor(turn)) * 56;
                float effort = left + beat < 76 || turn < 1 ? 0 : ramp(beat, 16, 32) * (1 - ramp(beat, 36, 42)), slump = left + beat < 76 || turn < 1 ? 0 : ramp(beat, 38, 42) * (float) Math.exp(-Math.max(0, beat - 42) * 0.3F), breath = Mth.sin(t * 0.16F), limp = 1 - wake, shake = ramp(t, n - 30, n - 24) * (1 - ramp(t, n - 8, n));
                neck(p, (0.62F + 0.05F * breath) * limp - 0.6F * effort - 0.3F * bounce - 0.2F * shake, 0.7F * limp - 0.5F * effort, 0.45F * limp - 0.35F * effort + 0.4F * slump, (0.35F + 0.12F * breath) * limp + 0.5F * effort + 0.4F * shake);
                p[NECK_YAW] = 0.3F * Mth.sin(t * 0.075F) * limp + 0.55F * Mth.sin(t * 1.05F) * shake;
                p[HEAD_YAW] = 0.4F * Mth.sin(t * 0.075F + 0.7F) * limp + 0.7F * Mth.sin(t * 1.05F - 0.8F) * shake;
                p[HEAD_ROLL] = 0.4F * Mth.cos(t * 0.075F) * limp + 0.3F * bounce + 0.5F * Mth.sin(t * 1.05F - 1.4F) * shake;
                wings(p, 0.95F * Math.max(limp, shake), -0.12F + 0.05F * breath + 0.35F * effort + 0.3F * bounce + 0.5F * shake, 0.3F, 0.12F, 0.35F + 0.1F * breath - 0.2F * effort);
                p[SKEW] = 0.12F * limp * Mth.sin(t * 0.05F);
                p[BODY_ROLL] = 0.08F * limp + 0.14F * bounce + 0.06F * Mth.sin(t * 0.9F) * effort + 0.12F * Mth.sin(t * 1.05F - 0.5F) * shake;
                p[BODY_PITCH] = 0.08F * limp - 0.14F * effort + 0.06F * bounce;
                p[TAIL_PITCH] = 0.12F * limp - 0.5F * crash;
                p[TAIL_YAW] = 0.45F * limp + 0.6F * Mth.sin(t * 1.05F - 1.8F) * shake;
                p[TAIL_WAVE] = 0.12F * effort + 0.3F * shake;
                p[TAIL_PHASE] = t * 0.4F;
                p[CROUCH] = (1.05F - 0.02F * breath) * limp - 0.45F * effort;
                p[HOP] = -0.2F * crash - 0.05F * slump;
                p[SHAKE] = Math.max(1.2F * crash, Math.max(0.5F * effort, slump));
                p[HALO] = -0.5F * limp;
                p[GLOW] = 0.4F * effort + 0.8F * shake;
                p[LEVEL] = 1;
            }
            case STALK -> { // au sol : la tête basse, il te suit des yeux et avance
                look(p, yaw, pitch, 0.8F);
                p[RISE] += 0.12F + 0.04F * Mth.sin(t * 0.12F);
                p[CROUCH] = 0.08F + 0.05F * Mth.sin(t * 0.12F);
                p[JAW] = 0.22F + 0.1F * Mth.sin(t * 0.12F);
                p[TAIL_WAVE] = 0.35F;
                p[TAIL_PHASE] = t * 0.13F;
            }
            case PAW -> { // il baisse les cornes et gratte le sol avant de foncer
                float low = ramp(t, 0, 10);
                neck(p, 0.55F * low, 0.15F * low, 0.35F * low, 0.35F * low);
                p[HEAD_ROLL] = 0.08F * Mth.sin(t * 0.8F) * low;
                wings(p, 0.8F * low, 0.8F, 0.45F, 0, 0.75F);
                p[PAW] = low;
                p[TAIL_PHASE] = t * 0.75F;
                p[TAIL_PITCH] = -0.45F * low;
                p[BODY_PITCH] = 0.1F * low;
                p[CROUCH] = 0.35F * low;
                p[GLOW] = k;
                p[SHAKE] = 0.4F * k;
                p[HALO] = 0.2F * k;
            }
            case RUN -> { // au galop, cornes en avant
                neck(p, 0.4F, 0.1F, 0.25F, 0.85F + 0.15F * Mth.sin(age * 0.9F));
                p[TAIL_PITCH] = -0.3F;
                p[GLOW] = 0.8F;
                p[SHAKE] = 0.4F;
                p[HALO] = -0.15F;
            }
            case SKID -> { // il se met en travers : griffes plantées, ailes ouvertes pour freiner, queue qui balaie
                float slide = 1 - ramp(t, n * 0.55F, n), bite = ramp(t, 0, 4) * slide;
                p[BRACE] = bite;
                p[CROUCH] = 0.45F * bite;
                neck(p, -0.15F * bite, -0.1F * bite, 0.1F * bite, 0.9F * bite);
                p[NECK_YAW] = -0.8F * s.value * bite;
                p[HEAD_YAW] = -1.1F * s.value * bite;
                wings(p, 0.95F * bite, 0.75F, -0.15F, -0.2F, -0.1F);
                p[SKEW] = 0.4F * s.value * bite;
                p[BODY_ROLL] = -0.3F * s.value * bite;
                p[TAIL_YAW] = 1.3F * s.value * bite;
                p[TAIL_WAVE] = 0.5F * s.value * bite;
                p[TAIL_PHASE] = t * 0.5F;
                p[GLOW] = bite;
                p[SHAKE] = 0.7F * bite;
            }
            case CURL -> { // la fin : il se recroqueville en boule autour de son coeur, de plus en plus serré
                float in = ramp(t, 0, 34), tight = in * (0.85F + 0.15F * k), throb = (float) Math.pow(Math.max(0, Mth.sin(t * (0.12F + 0.1F * k))), 4), tremble = Mth.sin(age * 2.3F) * 0.035F * k;
                neck(p, 0.55F * tight, 1.5F * tight, 1.95F * tight, 0.1F);
                p[NECK_YAW] = 0.35F * tight;
                p[HEAD_YAW] = 0.7F * tight;
                wings(p, in, -0.72F * tight + tremble + 0.12F * throb, -0.75F, 0.4F, 1.95F * tight - 0.25F * throb);
                p[BODY_PITCH] = 0.45F * tight;
                p[TAIL_PITCH] = 4.2F * tight;
                p[TAIL_YAW] = -0.55F * tight;
                p[CLAWS] = 0.95F * tight;
                p[GROUND] = tight; // cuisses remontées contre le ventre, genoux pliés
                for (int side = 0; side < 2; side++) {
                    p[LEGS + 6 + side * 3] = -0.95F;
                    p[LEGS + 7 + side * 3] = 2.05F;
                    p[LEGS + 8 + side * 3] = 0.9F;
                }
                p[GLOW] = in * Mth.clamp(0.25F + 0.55F * k + 0.5F * throb, 0, 1);
                p[SHAKE] = k * 0.9F;
                p[HALO] = -0.55F * tight + 0.12F * throb;
            }
            case TOSS -> { // un joueur dans la gueule : il le secoue comme un jouet, puis le lance
                float hold = 1 - ramp(t, n - 10, n - 4), fling = ramp(t, n - 14, n - 8) * (1 - ramp(t, n - 4, n)), beat = Mth.sin(t * 0.62F), hard = 0.65F + 0.35F * Mth.sin(t * 0.13F);
                neck(p, -0.45F * hold - 0.75F * fling, -0.25F * hold - 0.4F * fling, 0.25F * hold - 0.6F * fling, 0.28F * hold + 1.1F * fling);
                p[NECK_YAW] = 0.75F * beat * hard * hold;
                p[HEAD_YAW] = 0.8F * Mth.sin(t * 0.62F - 0.6F) * hard * hold;
                p[HEAD_ROLL] = 0.55F * Mth.sin(t * 0.62F - 1.1F) * hard * hold;
                p[BODY_YAW] = -0.2F * beat * hard * hold;
                p[BODY_ROLL] = 0.12F * beat * hold;
                p[TAIL_YAW] = -0.8F * Mth.sin(t * 0.62F - 0.9F) * hold; // la queue remue
                p[TAIL_PITCH] = -0.35F;
                p[BODY_PITCH] = -0.12F * hold - 0.2F * fling;
                p[CROUCH] = 0.45F * hold;
                p[BRACE] = 0.6F * hold;
                wings(p, 0.6F, 0.55F + 0.12F * beat, 0.35F, 0, 0.6F);
                p[GLOW] = 0.4F + 0.6F * fling;
                p[SHAKE] = 0.5F * hold;
            }
            case BLOOM -> { // puis il s'ouvre d'un coup, tout entier, et hurle jusqu'à l'explosion
                float kick = (float) Math.exp(-t * 0.18F), strain = Mth.sin(age * 2.6F) * 0.04F;
                neck(p, -0.75F, -0.75F, -0.7F, 1.3F);
                wings(p, 1, 0.62F + 0.3F * kick + strain, -0.42F, -0.2F, -0.42F - 0.2F * kick);
                p[BODY_PITCH] = -0.5F;
                p[BODY_UP] = 0.6F * kick;
                p[TAIL_PITCH] = -0.5F;
                p[TAIL_WAVE] = 0.6F;
                p[TAIL_PHASE] = t * 0.6F;
                p[CLAWS] = 1.35F;
                p[HIND] = 0.8F;
                p[GLOW] = 1;
                p[SHAKE] = 1.4F;
                p[HALO] = 0.5F + 0.9F * k + 0.5F * kick;
            }
            case AWAKEN -> { // le début : replié sur lui-même, il descend du ciel, reçoit la force des quatorze cristaux de plus en plus vite, retient tout, puis se déplie et hurle
                float in = ramp(t, 0, 12), open = ramp(k, 0.8F, 0.835F) * (1 - ramp(k, 0.965F, 1)), wrap = in * (1 - ramp(k, 0.795F, 0.83F)), hush = ramp(k, 0.73F, 0.79F) * (1 - ramp(k, 0.795F, 0.81F));
                float full = given(t, n), jolt = jolt(t, n) * (1 - hush), tremble = Mth.sin(age * 2.2F) * (0.02F + 0.05F * full * full + 0.05F * hush);
                float roar = ramp(k, 0.835F, 0.85F) * (1 - ramp(k, 0.955F, 0.985F)), burst = (float) Math.exp(-Math.max(0, t - 0.805F * n) * 0.09F) * open, wave = Mth.sin((t - 0.85F * n) * 0.16F) * roar;
                neck(p, (0.4F + 0.12F * hush) * wrap - 0.62F * open - 0.25F * jolt - 0.12F * wave, (1.1F + 0.15F * hush) * wrap - 0.55F * open - 0.3F * roar, 1.2F * wrap - 0.5F * roar - 0.2F * jolt, 0.1F * wrap + 1.25F * roar + 0.3F * jolt);
                p[HEAD_YAW] = 0.4F * Mth.sin((t - 0.85F * n) * 0.075F) * roar;
                p[NECK_YAW] = 0.7F * p[HEAD_YAW];
                wings(p, Math.max(wrap, open), (-0.6F + 0.3F * jolt + tremble) * wrap + (0.62F + 0.35F * burst + 0.12F * wave + tremble) * open, (-0.6F - 0.1F * hush) * wrap - 0.3F * open, 0.3F * wrap - 0.15F * open, (1.5F - 0.3F * jolt + 0.1F * hush) * wrap - (0.3F + 0.15F * burst) * open);
                p[BODY_PITCH] = (0.25F + 0.12F * hush) * wrap - 0.55F * open - 0.08F * jolt;
                p[BODY_ROLL] = 0.06F * Mth.sin(t * 0.045F) * wrap;
                p[BODY_UP] = 0.25F * Mth.sin(t * 0.07F) * in * (1 - hush) - 0.35F * hush + 0.5F * open + 0.5F * burst;
                p[TAIL_PITCH] = 1.9F * wrap + 0.3F * open;
                p[TAIL_YAW] = -0.4F * wrap;
                p[TAIL_WAVE] = 0.55F * open;
                p[TAIL_PHASE] = t * 0.4F;
                p[CLAWS] = 0.85F * wrap + 1.25F * open;
                p[HIND] = -0.35F * wrap + 0.7F * open;
                p[GLOW] = in * Mth.clamp(0.15F + 0.6F * full + 0.6F * jolt + open, 0, 1);
                p[SHAKE] = Math.max(Math.max(jolt * 0.8F, 0.6F * hush), Math.max(1.2F * roar, 1.6F * burst));
                p[HALO] = -0.5F * wrap + 0.4F * jolt + 0.7F * open + 0.5F * burst;
                p[LEVEL] = in;
            }
            case FORGE -> { // ses morceaux arrivent des cristaux et s'assemblent : pantin d'abord, il prend vie avec le dernier ; mêmes repères que AWAKEN
                float full = given(t, n), jolt = jolt(t, n), hush = ramp(k, 0.74F, 0.79F) * (1 - ramp(k, 0.795F, 0.81F)), open = ramp(k, 0.8F, 0.835F) * (1 - ramp(k, 0.965F, 1)), hang = 1 - ramp(k, 0.75F, 0.8F), alive = ramp(full, 0.75F, 1) * hang;
                float roar = ramp(k, 0.835F, 0.85F) * (1 - ramp(k, 0.955F, 0.985F)), burst = (float) Math.exp(-Math.max(0, t - 0.805F * n) * 0.09F) * open, wave = Mth.sin((t - 0.85F * n) * 0.16F) * roar, sway = Mth.sin(t * 0.045F);
                neck(p, (0.55F - 0.5F * alive - 0.35F * jolt) * hang + 0.7F * hush - 0.62F * open - 0.12F * wave, (0.75F - 0.55F * alive - 0.3F * jolt) * hang + 0.8F * hush - 0.55F * open - 0.3F * roar, (0.4F - 0.3F * jolt) * hang + 0.7F * hush - 0.5F * roar, 0.25F * hang + 0.4F * jolt + 1.25F * roar);
                p[NECK_YAW] = 0.18F * sway * hang + 0.28F * Mth.sin((t - 0.85F * n) * 0.075F) * roar;
                p[HEAD_YAW] = 0.25F * Mth.sin(t * 0.045F - 0.8F) * hang + 0.4F * Mth.sin((t - 0.85F * n) * 0.075F) * roar;
                p[HEAD_ROLL] = 0.2F * Mth.sin(t * 0.045F - 1.4F) * hang;
                wings(p, 1, (-0.55F + 0.45F * alive + 0.35F * jolt) * hang - 0.6F * hush + (0.62F + 0.35F * burst + 0.12F * wave) * open, 0.15F * hang - 0.6F * hush - 0.3F * open, 0.1F * hang - 0.15F * open, (0.95F - 0.3F * alive - 0.2F * jolt) * hang + 1.5F * hush - (0.3F + 0.15F * burst) * open);
                p[SKEW] = 0.1F * sway * hang;
                p[BODY_PITCH] = -0.62F * hang + 0.3F * hush - 0.55F * open - 0.1F * jolt;
                p[BODY_ROLL] = 0.07F * sway * hang;
                p[BODY_UP] = 0.35F * jolt - 0.35F * hush + 0.5F * open + 0.5F * burst;
                p[TAIL_PITCH] = -0.45F * hang + 1.6F * hush + 0.3F * open;
                p[TAIL_YAW] = 0.3F * Mth.sin(t * 0.045F - 1) * hang;
                p[TAIL_WAVE] = 0.3F * alive + 0.55F * open;
                p[TAIL_PHASE] = t * 0.3F;
                p[CLAWS] = (0.75F + 0.3F * jolt) * hang + 0.85F * hush + 1.25F * open;
                p[HIND] = (0.55F + 0.2F * jolt) * hang - 0.35F * hush + 0.7F * open;
                p[GLOW] = Mth.clamp(0.1F + 0.55F * full + 0.6F * jolt + open, 0, 1);
                p[SHAKE] = Math.max(Math.max(jolt * 0.7F, 0.7F * hush), Math.max(1.2F * roar, 1.6F * burst));
                p[HALO] = -0.4F * hang + 0.4F * jolt + 0.7F * open + 0.5F * burst;
                p[LEVEL] = 1;
            }
            case SLUMBER -> { // roulé en boule sur l'oeil comme un chat, il s'éveille, se lève, s'étire, s'ébroue et hurle
                float u = s.value > 0 ? t : t * 600 / n, w = s.value > 0 ? 0 : u, peek = ramp(w, 128, 150) * (1 - ramp(w, 196, 224)), wake = ramp(w, 262, 318), up = ramp(w, 318, 372), sleep = 1 - wake, low = 1 - up;
                float stretch = ramp(w, 374, 400) * (1 - ramp(w, 424, 444)), shake = ramp(w, 442, 450) * (1 - ramp(w, 474, 486)), roar = ramp(w, 490, 502) * (1 - ramp(w, 538, 552)), breath = Mth.sin(u * 0.085F), proud = up * (1 - stretch) * (1 - roar);
                neck(p, (0.3F + 0.03F * breath) * sleep - 0.42F * peek * sleep - 0.1F * wake * low - 0.62F * stretch - 0.45F * proud - 0.7F * roar, 0.42F * sleep - 0.3F * peek * sleep + 0.15F * wake * low - 0.5F * stretch + 0.3F * proud - 0.5F * roar, 0.3F * sleep - 0.2F * peek * sleep - 0.55F * stretch + 0.15F * proud - 0.5F * roar, 0.03F * (1 + breath) * sleep + 0.15F * peek + 1.15F * stretch + 0.12F * proud + 1.3F * roar);
                p[NECK_YAW] = 2.5F * sleep * (1 - 0.35F * peek);
                p[HEAD_YAW] = 1.9F * sleep;
                p[HEAD_ROLL] = 0.32F * sleep * (1 - peek) + 0.5F * Mth.sin(u * 1.05F - 1.4F) * shake;
                look(p, yaw, pitch, 0.55F * peek * sleep + 0.85F * wake * (1 - stretch) * (1 - shake));
                p[NECK_YAW] += 0.55F * Mth.sin(u * 1.05F) * shake + 0.25F * Mth.sin(u * 0.1F) * roar;
                p[HEAD_YAW] += 0.7F * Mth.sin(u * 1.05F - 0.8F) * shake;
                float spread = Math.max(0.35F * stretch, roar), tight = 1 - spread;
                wings(p, 1, (0.25F + 0.03F * breath) * low + 0.5F * up * tight + 0.75F * roar + 0.6F * stretch + 0.45F * shake, (1.28F * low + 0.6F * up) * tight - 0.2F * roar + 0.2F * stretch, 0.1F * low - 0.1F * roar, (0.62F * low + 1.1F * up) * tight - 0.2F * roar + 0.2F * stretch + 0.3F * Mth.sin(u * 1.05F) * shake);
                p[BODY_YAW] = -0.12F * sleep;
                p[BODY_ROLL] = 0.13F * sleep + 0.1F * Mth.sin(u * 1.05F - 0.5F) * shake;
                p[BODY_PITCH] = 0.04F * low + 0.26F * stretch - 0.24F * roar;
                p[TAIL_YAW] = -4.6F * sleep - 0.8F * wake * low + 0.6F * Mth.sin(u * 1.05F - 1.8F) * shake;
                p[TAIL_PITCH] = 0.1F * sleep - 0.65F * stretch - 0.45F * roar;
                p[TAIL_WAVE] = 0.07F * sleep + 0.3F * wake;
                p[TAIL_PHASE] = u * 0.11F;
                p[CROUCH] = 0.79F * low + 0.22F * stretch + 0.35F * roar;
                p[HOP] = (0.17F + 0.02F * breath) * low;
                p[BRACE] = 0.75F * stretch + 0.55F * roar;
                p[GLOW] = Mth.clamp(0.07F * (1 + breath) * sleep + 0.3F * peek + 0.45F * wake + roar, 0, 1);
                p[SHAKE] = 0.25F * stretch + roar;
                p[HALO] = -0.5F * sleep + 0.5F * roar;
                p[LEVEL] = 1;
            }
            case HATCH -> { // la pupille s'est ouverte : une griffe, puis l'autre, puis la tête ; il se hisse hors du puits et s'envole
                float u = t * 600 / n, right = ramp(u, 84, 100), left = ramp(u, 128, 144), haul = ramp(u, 170, 236), chest = ramp(u, 290, 372), leap = ramp(u, 424, 440), hover = ramp(u, 462, 494), roar1 = ramp(u, 238, 248) * (1 - ramp(u, 276, 290)), hold = 1 - leap;
                float hush = ramp(u, 494, 510) * (1 - ramp(u, 518, 526)), open = ramp(u, 516, 532) * (1 - ramp(u, 584, 600)), roar = ramp(u, 530, 540) * (1 - ramp(u, 574, 590)), pull = Mth.sin(u * 0.13F) * ramp(u, 170, 190) * (1 - ramp(u, 292, 310)) * hold, beat = Mth.sin((u - 424) * 0.42F + 1.2F), go = leap * (1 - hover), clear = ramp(u, 457, 469);
                float deep = (1 - haul) * hold;
                neck(p, 0.85F * deep + 0.12F * haul * hold - 0.3F * roar1 - 0.5F * go + 0.4F * hush - 0.62F * open, 1.9F * deep + 0.75F * haul * hold - 0.5F * roar1 - 0.3F * go + 0.7F * hush - 0.55F * open, 2.6F * deep + 0.75F * haul * hold - 0.4F * roar1 + 0.6F * hush - 0.5F * roar, 0.15F * haul + 1.2F * roar1 + 0.8F * go + 1.25F * roar);
                float dodge = ramp(u, 174, 188) * (1 - ramp(u, 200, 216)); // le museau passe par-dessus le bord, pas au travers
                p[RISE] -= 0.4F * dodge;
                p[ARCH] -= 0.4F * dodge;
                look(p, yaw, 0, 0.6F * haul * hold * (1 - roar1));
                p[HEAD_ROLL] += 0.12F * pull;
                // Dans le trou, ses ailes sont repliées pour de bon : coudes en arrière, mains rabattues, voilures à plat le long des flancs.
                // Une fois la poitrine dehors, il les déploie au-dessus du bord, bat une fois pour prendre l'air, les arme tout en haut, puis décolle sur le grand coup d'ailes.
                float still = 1 - ramp(u, 232, 262), arm = ramp(u, 396, 419), air = ramp(u, 421, 425) * (1 - hover), stay = 1 - ramp(u, 421, 425), phase = (u - 424) * 0.42F + 1.2F, big = 1 - 0.12F * ramp(u, 448, 470);
                float gust = Mth.sin(Mth.PI * Mth.clamp((u - 362) / 14, 0, 1)) * 0.3F - Mth.sin(Mth.PI * Mth.clamp((u - 376) / 18, 0, 1)) * 0.75F, shiver = Mth.sin(u * 1.7F) * (0.05F * ramp(u, 346, 352) * (1 - ramp(u, 358, 364)) + 0.04F * arm);
                float beaten = (0.5F + 0.85F * Mth.sin(phase) * big) * air, tuck = 1 - ramp(u, 308, 340);
                wings(p, 1, (unfold(u, 0) - 0.1F * still + 0.02F * pull * tuck + gust + 0.44F * arm + shiver) * stay + beaten + 0.6F * hover * (1 - hush) * (1 - open) - 0.6F * hush + 0.75F * open,
                        (unfold(u, 1) + 0.24F * still) * stay - 0.2F * air - 0.6F * hush - 0.3F * open,
                        unfold(u, 2) * stay + 0.4F * (1 - ramp(u, 446, 470)) * air,
                        (unfold(u, 3) - 0.03F * pull * tuck + 0.3F * gust + 0.05F * arm) * stay + (0.15F + 0.45F * Mth.cos(phase)) * air + 1.4F * hush - 0.3F * open);
                p[BODY_PITCH] = (-1.12F + 0.22F * haul + 0.1F * arm) * hold - (1.45F - 0.45F * clear) * go - 0.35F * hover + 0.25F * hush - 0.4F * open;
                p[BODY_ROLL] = 0.13F * pull;
                p[TAIL_PITCH] = (0.55F * (1 - clear) + 0.4F * clear) * go + 1.4F * hush + 0.2F * open;
                p[TAIL_WAVE] = 0.4F * leap * clear;
                p[TAIL_PHASE] = u * 0.4F;
                p[HIND] = (-0.75F + 0.5F * (1 - ramp(u, 442, 456))) * go + 0.35F * hover * (1 - hush) + 0.7F * open;
                p[CLAWS] = 0.7F * hover + 0.5F * open;
                // Bras au-dessus de la tête, puis croches sur le bord ; chacun tire à son tour.
                for (int leg = 0; leg < 2; leg++) {
                    float out = (leg == 0 ? left : right) * hold, mine = (leg == 0 ? 1 : -1) * pull;
                    int at = SWING + leg * LimbMotion.JOINTS;
                    p[at] += (-2.75F + 0.75F * haul + 0.35F * chest + 0.16F * mine) * out - 0.9F * (1 - out) * hold;
                    p[at + 1] += (leg == 0 ? -1 : 1) * 0.22F * out;
                    p[at + 2] += (0.25F - 0.75F * haul - 0.25F * chest - 0.2F * mine) * out - 1.2F * (1 - out) * hold;
                    p[at + 3] += (-0.2F + 0.55F * haul) * out;
                }
                p[GLOW] = Mth.clamp(0.25F * haul + 0.4F * chest + open, 0, 1);
                p[SHAKE] = Math.max(Math.max(roar1, 0.4F * Math.abs(pull)), Math.max(0.6F * hush, 1.2F * roar));
                p[HALO] = -0.5F * hold - 0.4F * hush + 0.6F * open;
                p[LEVEL] = 1;
            }
            case BREACH -> { // deux griffes crochent le bord du ciel, la tête passe et te cherche ; il disparaît d'un coup, puis revient en furie à travers tout
                float u = t * 600 / n, right = ramp(u, 330, 340), left = ramp(u, 344, 354), head = ramp(u, 364, 384), gone = ramp(u, 418, 426), rush = ramp(u, 446, 456), burst = ramp(u, 466, 471), flare = ramp(u, 493, 508), hover = ramp(u, 510, 528);
                float peek = 1 - gone, dart = rush * (1 - flare), breath = Mth.sin(u * 0.24F) * head * peek, seek = Mth.sin((u - 384) * 0.2F) * ramp(u, 382, 388) * (1 - ramp(u, 398, 404)), hiss = ramp(u, 404, 412) * peek, roar = ramp(u, 512, 522) * (1 - ramp(u, 576, 592)), open = flare * (1 - ramp(u, 586, 600)), beat = Mth.sin((u - 496) * 0.3F + 1.4F), rage = Mth.sin((u - 512) * 0.17F) * roar;
                // Tant qu'il s'accroche, le cou est ramené en arrière, tête cachée dans le trou ; puis il s'allonge par-dessus le bord, et la tête se relève vers toi.
                neck(p, (-1.05F * (1 - head) + 0.85F * head - 0.15F * hiss + 0.04F * breath) * peek + 0.1F * dart - 0.55F * open + 0.3F * roar, (1.35F * (1 - head) + 0.2F * head - 0.15F * hiss) * peek + 0.05F * dart - 0.5F * open + 0.2F * roar, (0.75F * (1 - head) - 1.0F * head - 0.1F * hiss) * peek - 0.35F * dart + 0.1F * roar, (0.12F + 0.05F * breath) * head * peek + 0.75F * hiss + 1.3F * burst * dart + 1.3F * roar);
                p[NECK_YAW] = 0.38F * seek + 0.38F * rage;
                p[HEAD_YAW] = 0.6F * seek + 0.55F * rage;
                p[HEAD_ROLL] = 0.22F * seek + 0.18F * Mth.sin((u - 512) * 0.34F) * roar;
                wings(p, 1, 1.5F * (1 - flare) + (0.78F + 0.42F * beat * (1 - hover) + 0.1F * beat * hover) * flare, (1 - flare) - 0.3F * flare, -0.5F * (1 - flare) - 0.12F * flare, (2.9F + 0.02F * Mth.sin(age * 2.6F) * dart) * (1 - flare) - 0.3F * flare);
                p[BODY_PITCH] = (1.0F + 0.06F * hiss) * peek + (0.9F + 0.45F * burst) * gone * (1 - flare) - (1.0F * (1 - hover) + 0.45F * hover) * flare;
                p[BODY_ROLL] = 0.05F * seek + 0.06F * rage;
                p[BODY_UP] = 0.5F * open * hover;
                p[TAIL_PITCH] = -0.75F * peek - 0.15F * dart - 0.35F * flare * (1 - hover) + 0.3F * hover;
                p[TAIL_WAVE] = 0.2F * peek + 0.25F * dart + 0.6F * hover;
                p[TAIL_PHASE] = u * 0.4F;
                p[CLAWS] = 1.2F * dart + 1.2F * flare;
                p[HIND] = -0.7F * (1 - flare) + 0.85F * flare;
                for (int leg = 0; leg < 2; leg++) { // avant de sortir, les bras sont tendus devant lui ; à la charge, les griffes partent en avant
                    float out = (leg == 0 ? left : right) * peek;
                    int at = SWING + leg * LimbMotion.JOINTS;
                    p[at] += ((-0.6F - 1.1F * peek) * (1 - out) - 0.9F * out) * (1 - flare) - 0.7F * dart;
                    p[at + 2] += -0.9F * (1 - out) * (1 - rush);
                }
                p[GLOW] = Mth.clamp(0.35F * head * peek + 0.4F * hiss + rush, 0, 1);
                p[SHAKE] = Math.max(Math.max(0.25F * Math.abs(breath) + 0.7F * hiss, 0.7F * dart), Math.max(1.4F * roar, 0.8F * flare * (1 - hover)));
                p[HALO] = -0.4F * (1 - flare) + 0.7F * open;
                p[LEVEL] = 1;
            }
            case ASCEND -> { // la fin, depuis le sol : il se ramasse de tout son poids, puis s'arrache d'un bond et monte à grands coups d'aile ; value : ticks d'élan, rate : ticks de vol
                float wind = Math.max(1, s.value), fly = Math.max(1, s.rate), low = ramp(t, 0, wind * 0.75F) * (1 - ramp(t, wind - 1, wind + 2)), air = ramp(t, wind - 1, wind + 3), up = Mth.clamp((t - wind) / fly, 0, 1), top = ramp(up, 0.6F, 1), go = air * (1 - top);
                float beat = Mth.sin((float) Math.pow(up, 0.85) * Mth.TWO_PI * 2.5F + 1.2F), tense = ramp(t, wind * 0.5F, wind) * (1 - air);
                look(p, yaw, 0, 0.35F * low);
                p[RISE] += 0.42F * low - 0.75F * go - 0.25F * top * air;
                p[ARCH] += 0.3F * low - 0.55F * go;
                p[HEAD_PITCH] += 0.2F * low - 0.5F * go;
                p[JAW] = 0.3F * low + 1.2F * go;
                wings(p, Math.max(low, air), 1.05F * low + (0.35F + 0.75F * beat) * go + 0.55F * top * air, 0.35F * low - 0.15F * go, 0.1F * low, 0.5F * low + (0.1F - 0.25F * Mth.cos((float) Math.pow(up, 0.85) * Mth.TWO_PI * 2.5F + 1.2F)) * go + 0.1F * top * air);
                p[CROUCH] = 0.78F * low;
                p[HOP] = 0.04F * low;
                p[BODY_PITCH] = 0.18F * low - 0.95F * go - 0.15F * top * air;
                p[CLAWS] = -0.15F * go + 0.6F * top * air;
                p[HIND] = -0.8F * go;
                p[TAIL_PITCH] = -0.45F * low + 0.5F * go;
                p[TAIL_YAW] = 0.5F * Mth.sin(t * 0.5F) * low;
                p[TAIL_WAVE] = 0.3F * low + 0.3F * go;
                p[TAIL_PHASE] = t * 0.55F;
                p[GLOW] = Math.max(low * 0.8F, air);
                p[SHAKE] = 0.7F * tense + 0.8F * (float) Math.exp(-Math.max(0, t - wind) * 0.25F) * air;
                p[HALO] = 0.35F * go;
                p[LEVEL] = Math.max(low, air);
            }
        }
        flex(s, p, t, n, k, age);
        return p;
    }

    /**
     * La colonne dans chaque geste : le tronc se plie en deux endroits au lieu de basculer d'un bloc.
     * SPINE_PITCH positif cambre les reins, négatif ramène le bassin sous le ventre ; SPINE_YAW et SPINE_ROLL tordent le bassin par rapport aux épaules.
     */
    private static void flex(State s, float[] p, float t, float n, float k, float age) {
        switch (s.gesture) {
            case RAIN -> { // dressé : le bassin ramené dessous, chaque boule part des reins
                float up = ramp(t, 0, 12) * (1 - ramp(t, n - 10, n)), every = Math.max(1, s.value), spit = (float) Math.exp(-(t % every) * 0.45F);
                spine(p, (-0.34F + 0.2F * spit) * up, 0.05F * Mth.sin(t * 0.3F) * up, 0);
            }
            case COMMAND -> { // le bras se lève d'un côté, la hanche part de l'autre
                float up = ramp(t, 0, 14) * (1 - ramp(t, n - 14, n)), side = Mth.sin(t * 0.17F), late = Mth.sin(t * 0.17F - 0.6F);
                spine(p, (-0.26F + 0.12F * Math.abs(side)) * up, 0.3F * late * up, -0.26F * late * up);
            }
            case CALL -> {
                float back = ramp(t, 0, 9) * (1 - ramp(t, 11, 15)), cast = ramp(t, 11, 15) * (1 - ramp(t, n - 12, n));
                spine(p, 0.3F * back - 0.3F * cast, 0, 0);
            }
            case GATHER -> spine(p, -0.75F * ramp(t, 0, n * 0.6F), 0, 0.03F * Mth.sin(age * 2.1F) * k);
            case WEAVE -> {
                float in = ramp(t, 0, 14) * (1 - ramp(t, n - 6, n)), late = Mth.sin(t * 0.42F - 0.7F);
                spine(p, -0.2F * in, 0.3F * late * in, -0.24F * late * in);
            }
            case BURST -> spine(p, 0.42F * (1 - ramp(t, n - 16, n)) * (1 - 0.35F * (float) Math.exp(-t * 0.5F)), 0, 0);
            case TEAR -> {
                float reach = ramp(t, 0, 12), rip = ramp(t, 14, 24) * (1 - ramp(t, n - 12, n));
                spine(p, -0.25F * reach + 0.62F * rip, 0.12F * Mth.sin(t * 0.45F - 0.8F) * rip, -0.2F * Mth.sin(t * 0.45F - 0.6F) * rip);
            }
            case LOCK -> spine(p, 0.2F * ramp(t, 0, n), 0, 0);
            case FIRE -> spine(p, -0.32F * (float) Math.exp(-t * 0.28F) * ramp(t, 0, 2), 0, 0);
            case CHARGE -> spine(p, (0.24F + 0.03F * Mth.sin(t * 0.5F)) * ramp(t, 0, 30), 0, 0);
            case BEAM -> spine(p, -0.2F + 0.015F * Mth.sin(age * 2.7F), 0.05F * Mth.sin(t * 0.13F), 0);
            case VOLLEY -> {
                float beat = t / 4, spit = 1 - (beat - Mth.floor(beat)), turn = (Mth.floor(beat) & 1) == 0 ? 1 : -1;
                spine(p, -0.09F * spit, -0.06F * turn * spit, 0);
            }
            case RAM -> { // ramassé comme un ressort, puis tendu de tout son long
                float wind = Math.max(1, s.value), back = ramp(t, 0, wind * 0.7F) * (1 - ramp(t, wind - 3, wind + 2)), go = ramp(t, wind - 3, wind + 4), hit = (float) Math.exp(-Math.max(0, t - wind) * 0.12F) * go;
                spine(p, -0.55F * back + 0.1F * go + 0.28F * hit, 0, 0.05F * Mth.sin(age * 0.5F) * go);
            }
            case POUNCE -> { // la détente vient des reins
                float wind = Math.max(1, s.value), fly = Math.max(1, s.rate), low = ramp(t, 0, wind * 0.6F) * (1 - ramp(t, wind - 3, wind + 1)), kick = ramp(t, wind - 3, wind + 1) * (1 - ramp(t, wind + 4, wind + fly)), snap = ramp(t, wind + fly - 3, wind + fly) * (1 - ramp(t, wind + fly + 6, wind + fly + 14));
                spine(p, -0.42F * low + 0.5F * kick - 0.45F * snap, 0.1F * Mth.sin(t * 0.55F) * low, 0.12F * Mth.sin((t - wind - fly) * 0.9F) * snap);
            }
            case CLIMB -> spine(p, 0.16F * ramp(t, 0, 14), 0, 0);
            case STOOP -> spine(p, -0.42F * ramp(t, 0, 10) - 0.12F * k, 0, 0);
            case DIVE -> { // une flèche, puis le bassin passe devant pour freiner
                float dart = ramp(t, 0, 5), flare = s.value <= 0 ? 0 : ramp(t, s.value - 5, s.value - 1);
                spine(p, 0.1F * dart * (1 - flare) - 0.45F * flare, 0, 0);
            }
            case LAND -> {
                float crash = 1 - ramp(t, 13, 24), bounce = (float) Math.exp(-t * 0.2F) * Mth.sin(t * 0.9F - 0.5F), up = ramp(t, 22, 32) * (1 - ramp(t, n - 10, n));
                spine(p, -0.12F * crash + 0.2F * bounce + 0.24F * up, 0, 0.1F * bounce);
            }
            case PERCH -> { // les épaules tournent d'abord, le bassin reste : il se tord
                float in = ramp(t, 0, 14), wound = ramp(t, 4, Math.max(14, n * 0.9F));
                spine(p, -0.26F * in, 0.42F * s.rate * wound, 0.2F * s.rate * wound);
            }
            case SWEEP -> { // le bassin suit avec retard, puis dépasse
                float late = ramp(k, 0.15F, 0.95F), rush = Mth.sin(Mth.PI * k);
                spine(p, -0.26F + 0.24F * rush, Mth.lerp(late, 0.42F, -0.4F) * s.rate, (Mth.lerp(late, 0.2F, -0.18F) - 0.12F * rush) * s.rate);
            }
            case REAR -> { // assis sur ses cuisses, le dos rond, la poitrine offerte
                float up = ramp(t, 0, n * 0.55F);
                spine(p, -0.46F * up + 0.14F * up * k, 0, 0);
            }
            case SLAM -> {
                float hit = (float) Math.exp(-Math.max(0, t - 3) * 0.13F) * (1 - ramp(t, n - 10, n)), wave = (float) Math.exp(-t * 0.16F) * Mth.sin(t * 0.7F);
                spine(p, 0.16F * hit - 0.22F * wave, 0, 0);
            }
            case COIL -> {
                float in = ramp(t, 2, n * 0.85F);
                spine(p, -0.1F * in, 0.6F * s.value * in, 0.14F * s.value * in);
            }
            case LASH -> { // le ressort se détend : les épaules, le bassin, puis la queue
                float hips = ramp(t, 1, 11), back = 1 - ramp(t, 15, n), speed = Mth.sin(Mth.PI * Mth.clamp(t / 11, 0, 1));
                spine(p, -0.1F * (1 - hips) + 0.24F * speed, Mth.lerp(hips, 0.6F, -0.5F) * back * s.value, (Mth.lerp(hips, 0.14F, -0.12F) * back - 0.16F * speed) * s.value);
            }
            case INHALE -> spine(p, 0.26F * ramp(t, 0, n * 0.8F) + 0.02F * Mth.sin(t * 0.8F) * k, 0, 0);
            case BREATH -> {
                float late = Mth.sin(t * 0.16F - 0.5F), out = 1 - ramp(t, n - 8, n);
                spine(p, (-0.18F + 0.02F * Mth.sin(age * 2.4F)) * out, -0.24F * late * out, 0.08F * late * out);
            }
            case TOWED -> spine(p, 0.26F * Mth.sin(t * 0.55F - 0.8F), 0.36F * Mth.sin(t * 0.31F - 1), -0.24F * Mth.sin(t * 0.37F - 0.8F));
            case FALL -> {
                float in = ramp(t, 0, 8);
                spine(p, (-0.3F + 0.14F * Mth.sin(t * 0.5F - 1)) * in, 0.3F * Mth.sin(t * 0.33F - 1.6F) * in, -0.22F * Mth.sin(t * 0.21F - 0.7F) * in);
            }
            case CHAINED -> {
                float turn = (t + 6) / 34, side = (Mth.floor(turn) & 1) == 0 ? 1 : -1, beat = (turn - Mth.floor(turn)) * 34, pull = ramp(beat, 6, 16) * (1 - ramp(beat, 20, 25)), snap = (float) Math.exp(-Math.max(0, beat - 24) * 0.35F) * ramp(beat, 21, 25);
                spine(p, 0.26F * pull - 0.2F * snap, -0.36F * side * pull, 0.18F * side * pull);
            }
            case STUNNED -> {
                float left = n - t, wake = ramp(t, n - 34, n - 10), turn = (t + 30) / 56, beat = (turn - Mth.floor(turn)) * 56, bounce = (float) Math.exp(-t * 0.16F) * Mth.sin(t * 0.8F - 0.7F);
                float effort = left + beat < 76 || turn < 1 ? 0 : ramp(beat, 19, 34) * (1 - ramp(beat, 36, 42)), shake = ramp(t, n - 30, n - 24) * (1 - ramp(t, n - 8, n)), limp = 1 - wake;
                spine(p, -0.1F * limp + 0.26F * effort + 0.2F * bounce, 0.2F * limp + 0.2F * Mth.sin(t * 1.05F - 1.3F) * shake, 0.1F * limp + 0.3F * Mth.sin(t * 1.05F - 1.2F) * shake);
            }
            case PAW -> spine(p, 0.2F * ramp(t, 0, 10), 0.08F * Mth.sin(t * 0.4F) * ramp(t, 0, 10), 0);
            case SKID -> { // l'avant accroche, l'arrière dérape encore
                float bite = ramp(t, 0, 4) * (1 - ramp(t, n * 0.55F, n));
                spine(p, -0.14F * bite, 0.5F * s.value * bite, 0.16F * s.value * bite);
            }
            case TOSS -> {
                float hold = 1 - ramp(t, n - 10, n - 4), fling = ramp(t, n - 14, n - 8) * (1 - ramp(t, n - 4, n)), late = Mth.sin(t * 0.62F - 0.9F);
                spine(p, 0.28F * fling, -0.2F * late * hold, 0.14F * late * hold);
            }
            case CURL -> {
                float tight = ramp(t, 0, 34) * (0.85F + 0.15F * k), throb = (float) Math.pow(Math.max(0, Mth.sin(t * (0.12F + 0.1F * k))), 4);
                spine(p, (-1.15F + 0.12F * throb) * tight, 0.12F * tight, 0);
            }
            case BLOOM -> spine(p, 0.5F + 0.2F * (float) Math.exp(-t * 0.18F) + 0.02F * Mth.sin(age * 2.6F), 0, 0);
            case AWAKEN -> {
                float in = ramp(t, 0, 12), wrap = in * (1 - ramp(k, 0.795F, 0.83F)), jolt = jolt(t, n), open = ramp(k, 0.8F, 0.835F) * (1 - ramp(k, 0.965F, 1)), roar = ramp(k, 0.835F, 0.85F) * (1 - ramp(k, 0.955F, 0.985F));
                spine(p, (-0.8F + 0.28F * jolt) * wrap + 0.4F * open, 0.05F * Mth.sin(t * 0.09F) * wrap + 0.1F * Mth.sin((t - 0.85F * n) * 0.075F - 0.6F) * roar, 0);
            }
            case ASCEND -> { // toute la poussée vient des reins
                float wind = Math.max(1, s.value), low = ramp(t, 0, wind * 0.75F) * (1 - ramp(t, wind - 3, wind + 1)), kick = ramp(t, wind - 3, wind + 1) * (1 - ramp(t, wind + 4, wind + 16));
                spine(p, -0.5F * low + 0.55F * kick, 0.08F * Mth.sin(t * 0.5F) * low, 0);
            }
            case FORGE -> { // pantin suspendu, puis tendu
                float open = ramp(k, 0.8F, 0.835F) * (1 - ramp(k, 0.965F, 1)), hush = ramp(k, 0.74F, 0.79F) * (1 - ramp(k, 0.795F, 0.81F)), hang = 1 - ramp(k, 0.75F, 0.8F);
                spine(p, (-0.18F + 0.3F * jolt(t, n)) * hang - 0.7F * hush + 0.4F * open, 0.1F * Mth.sin(t * 0.045F - 0.7F) * hang, 0);
            }
            case SLUMBER -> {
                float u = s.value > 0 ? 0 : t * 600 / n, sleep = 1 - ramp(u, 262, 330), stretch = ramp(u, 374, 400) * (1 - ramp(u, 424, 444)), shake = ramp(u, 442, 450) * (1 - ramp(u, 474, 486)), roar = ramp(u, 490, 502) * (1 - ramp(u, 538, 552));
                spine(p, -0.08F * sleep + 0.5F * stretch - 0.25F * roar, -1.05F * sleep + 0.2F * Mth.sin(u * 1.05F - 1.3F) * shake, 0.1F * sleep + 0.3F * Mth.sin(u * 1.05F - 1.2F) * shake);
            }
            case HATCH -> {
                float u = t * 600 / n, haul = ramp(u, 170, 236), leap = ramp(u, 418, 436), hush = ramp(u, 494, 510) * (1 - ramp(u, 518, 526)), open = ramp(u, 516, 532) * (1 - ramp(u, 584, 600));
                spine(p, 0.12F * Mth.sin(u * 0.13F - 0.8F) * haul * (1 - leap) + 0.3F * ramp(u, 444, 456) * (1 - ramp(u, 458, 478)) - 0.7F * hush + 0.4F * open, 0.2F * Mth.sin(u * 0.065F) * haul * (1 - leap), 0);
            }
            case BREACH -> {
                float u = t * 600 / n, head = ramp(u, 364, 384), gone = ramp(u, 418, 426), flare = ramp(u, 491, 506), hover = ramp(u, 510, 528), roar = ramp(u, 512, 522) * (1 - ramp(u, 576, 592));
                spine(p, 0.12F * Mth.sin(u * 0.24F - 0.7F) * head * (1 - gone) - 0.35F * gone * (1 - ramp(u, 440, 452)) + 0.1F * ramp(u, 452, 460) * (1 - flare) - 0.55F * flare * (1 - hover) + 0.32F * hover, 0.12F * Mth.sin((u - 384) * 0.2F - 0.6F) * head * (1 - gone) + 0.16F * Mth.sin((u - 512) * 0.17F - 0.7F) * roar, 0);
            }
            default -> {}
        }
    }

    private static void spine(float[] p, float pitch, float yaw, float roll) {
        p[SPINE_PITCH] = pitch;
        p[SPINE_YAW] = yaw;
        p[SPINE_ROLL] = roll;
    }

    /** En vol : le dos accompagne chaque coup d'aile, et tout le corps se plie dans les virages. */
    public static float[] soar(State s, float[] pose, float partial, float flap) {
        float air = 1 - Mth.lerp(partial, s.groundBefore, s.ground);
        if (air < 0.002F) return pose;
        float[] p = pose.clone();
        float beat = flap * Mth.TWO_PI, curl = Mth.lerp(partial, s.curlBefore, s.curl) * air * (1 - 0.7F * p[LEVEL]), row = air * (1 - 0.75F * p[WINGS]);
        p[SPINE_PITCH] += 0.075F * Mth.sin(beat - 0.9F) * row;
        p[SPINE_YAW] -= 4.2F * curl;
        p[SPINE_ROLL] -= 1.6F * curl;
        p[NECK_YAW] += 2.6F * curl;
        p[HEAD_YAW] += 1.2F * curl;
        p[HIND] += 0.07F * Mth.sin(beat - 1.7F) * row;
        return p;
    }
}
