package fr.chaostemple.guardian;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import fr.chaostemple.guardian.GuardianMotion.Gesture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Où se trouve le Gardien à chaque instant de ses quatre apparitions. Serveur et client calculent la même place : rien ne tremble,
 * et ses griffes tombent pile sur le bord qu'elles agrippent.
 */
public final class Entrance {
    /** Durée d'une scène : trente secondes, calée sur la musique. */
    public static final int TICKS = 600;
    /** Hauteur du ciel qui se brise au-dessus de la cour, et de combien le gouffre penche par bloc de profondeur. */
    public static final double SKY = 66, LEAN = 0.85;
    /** Il n'est plus là entre ces deux instants : disparu dans le gouffre. */
    private static final float GONE = 434, BACK = 453;
    /** Des cristaux : tick où tout se fige, où il s'ouvre, et durée du trajet d'un morceau. */
    public static final int HUSH = 444, OPEN = 482, PIECE = 46;
    /** Du dormeur : place, tick du bond, ticks d'élan puis de vol. */
    public static final double FOOT = 3.5;
    public static final int LEAP = 548, WIND = 14, FLY = 40;

    private Entrance() {}

    public static boolean is(Gesture g) {
        return g == Gesture.FORGE || g == Gesture.SLUMBER || g == Gesture.HATCH || g == Gesture.BREACH;
    }

    /** Ticks depuis le début de la scène, ou -1 s'il n'en joue pas. */
    public static float time(DraconicGuardianEntity guardian, float partial) {
        GuardianMotion.State s = GuardianMotion.of(guardian);
        if (!is(s.gesture) || s.look == null || s.value > 0) return -1;
        float t = guardian.tickCount + partial - s.start;
        return t > s.length ? -1 : t;
    }

    /** Endormi, en attendant quelqu'un. */
    public static boolean asleep(DraconicGuardianEntity guardian) {
        GuardianMotion.State s = GuardianMotion.of(guardian);
        return s.gesture == Gesture.SLUMBER && s.value > 0;
    }

    /** Milieu de la cour, au niveau du sol : le repère de toutes les scènes. Pour le ciel, look est le milieu du trou. */
    private static Vec3 court(GuardianMotion.State s) {
        return s.gesture == Gesture.BREACH ? s.look.subtract(0, SKY, 0) : s.look;
    }

    /** Place exacte à cet instant ; nulle quand c'est le serveur qui décide. */
    public static Vec3 place(DraconicGuardianEntity guardian, float t) {
        GuardianMotion.State s = GuardianMotion.of(guardian);
        return is(s.gesture) && s.look != null ? place(s.gesture, t, court(s), s.rate) : null;
    }

    /** @param heading vers où il regarde au début de la scène, en radians */
    public static Vec3 place(Gesture g, double t, Vec3 court, double heading) {
        return switch (g) {
            case FORGE -> court.add(0, 24 + 5 * soft(t / HUSH) - 1.5 * soft((t - HUSH) / 34) * (t < OPEN ? 1 : Math.max(0, 1 - (t - OPEN) / 10)), 0);
            case SLUMBER -> court.add(-1, FOOT, 1);
            case HATCH -> {
                double up = -32 + 24.9 * soft((t - 50) / 40) - 1.1 * soft((t - 165) / 75) + 3.6 * soft((t - 226) / 86) + 2.3 * soft((t - 282) / 34) + 0.7 * soft((t - 376) / 10) * (1 - soft((t - 388) / 10)) - 2 * soft((t - 396) / 24);
                if (t > 424) up += 28.3 * (1 - Math.pow(1 - Mth.clamp((t - 424) / 66, 0, 1), 2));
                double out = (6.2 + 0.9 * soft((t - 296) / 30)) * (1 - soft((t - 462) / 36)); // assez près du bord pour que ses bras l'atteignent
                yield court.add(Math.sin(heading) * out, up, -Math.cos(heading) * out);
            }
            case BREACH -> {
                double y, z;
                if (t < 472) { // au-dessus du ciel, il va et vient le long du gouffre
                    double p = soft((t - 364) / 20), h;
                    if (t < 424) h = Mth.lerp(soft((t - 296) / 40), 64, 13.6) - 1.6 * p + 0.25 * Math.sin((t - 384) * 0.24) * p - 0.8 * soft((t - 404) / 8) + 5 * Math.pow(Mth.clamp((t - 416) / 8, 0, 1), 2);
                    else if (t < 452) h = Mth.lerp(1 - Math.pow(1 - Mth.clamp((t - 424) / 11, 0, 1), 2), 16.2, 100);
                    else h = 100 - 92 * Math.pow((t - 452) / 20, 1.2);
                    y = SKY + h;
                    z = t < 440 ? Mth.lerp(soft((34 - h) / 16), -h * LEAN, -9 + 1.4 * p) : -h * LEAN * (1 - 0.5 * soft((t - 456) / 16));
                } else {
                    double k = Mth.clamp((t - 472) / 34, 0, 1);
                    y = Mth.lerp(1 - Math.pow(1 - k, 2), SKY + 8, 17) + 7 * soft((t - 504) / 70);
                    z = Mth.lerp(soft((t - 472) / 60), -3.4, -3);
                }
                yield court.add(Math.sin(heading) * z, y, -Math.cos(heading) * z);
            }
            default -> null;
        };
    }

    /** Son coeur dans le monde, au milieu de la poitrine. */
    public static Vec3 heart(DraconicGuardianEntity guardian, float partial) {
        return guardian.getPosition(partial).add(new Vec3(GuardianHitboxes.chest(guardian, partial)));
    }

    /** Où les cristaux envoient leur force : son coeur, ou juste au-dessus du trou tant qu'il est encore dedans. */
    public static Vec3 aim(DraconicGuardianEntity guardian, float partial) {
        GuardianMotion.State s = GuardianMotion.of(guardian);
        Vec3 at = heart(guardian, partial);
        return s.gesture == Gesture.HATCH && s.look != null && at.y < s.look.y + 3 ? new Vec3(at.x, s.look.y + 3, at.z) : at;
    }

    /** Parti au fond du gouffre : on ne le voit plus. */
    public static boolean gone(DraconicGuardianEntity guardian, float partial) {
        if (GuardianMotion.of(guardian).gesture != Gesture.BREACH) return false;
        float t = time(guardian, partial);
        return t > GONE && t < BACK;
    }

    /** Force de ses lueurs, 1 d'ordinaire. */
    public static float light(DraconicGuardianEntity guardian, float partial) {
        Gesture g = GuardianMotion.of(guardian).gesture;
        if (g == Gesture.SLUMBER) return asleep(guardian) ? 0.35F : Mth.lerp((float) soft((time(guardian, partial) - 262) / 200), 0.35F, 1);
        if (g != Gesture.BREACH) return 1;
        double t = time(guardian, partial);
        if (t < 0) return 1;
        return (float) (1 + 0.5 * soft((t - 366) / 14) * (1 - soft((t - 418) / 8)) + 0.7 * soft((t - 404) / 8) * (1 - soft((t - 420) / 6)) + (0.9 + 0.35 * Math.sin(t * 0.9)) * soft((t - 456) / 8) * (1 - soft((t - 580) / 16)));
    }

    /** Avancée d'un morceau dans la scène des cristaux : 0 il n'est pas parti, 1 il est accroché. */
    public static float piece(int i, float t) {
        return Mth.clamp((t - Mth.floor(GuardianMotion.gift(i, TICKS)) + PIECE) / PIECE, 0, 1);
    }

    /** Instants où ses ailes battent vraiment l'air : le bruit de vol ordinaire se tait pendant les scènes. */
    public static int[] flaps(Gesture g) {
        return switch (g) {
            case FORGE -> new int[]{OPEN};
            case HATCH -> new int[]{378, 425, 440, 455, 470, 485, 522};
            case BREACH -> new int[]{496, 517, 538, 559, 580};
            default -> new int[0];
        };
    }

    public static double soft(double x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }
}
