package fr.chaostemple.guardian;

import net.minecraft.util.Mth;

/**
 * Le battement d'ailes, partagé par le dessin, le son et les zones de collision. Tout est périodique et sans cassure : la descente est
 * rapide, la remontée plus lente, l'aile à demi repliée et tirée vers l'arrière.
 */
public final class WingBeat {
    /** Part de tour où l'aile commence à descendre. */
    public static final float DOWNSTROKE = 0.296F;

    private WingBeat() {}

    /** Phase étirée : elle avance de 1,3 en descente et de 0,7 en remontée. */
    private static float phase(float beat) {
        return beat - 0.3F * Mth.sin(beat);
    }

    /** Hauteur de l'épaule. */
    public static float lift(float beat) {
        return (float) (Math.sin(phase(beat)) + 0.125) * 0.8F;
    }

    /** Inclinaison du bord d'attaque. */
    public static float pitch(float beat) {
        return (float) (0.125 - Math.cos(phase(beat)) * 0.2);
    }

    /** Flèche : l'aile recule en remontant. */
    public static float sweep(float beat) {
        return (float) (0.25 + 0.11 * Math.cos(phase(beat)));
    }

    /** Pliure du coude, en retard sur l'épaule. */
    public static float fold(float beat) {
        return (float) (0.32 + 0.62 * Math.sin(phase(beat) + 1.9) + 0.1 * (1 + Math.cos(beat)));
    }

    /** Vitesse du battement (tours par tick) : suit celle du jeu, sans jamais changer d'un coup. */
    public static float pace(float pace, float wanted) {
        return pace + (Mth.clamp(wanted * 0.7F, 0.026F, 0.054F) - pace) * 0.06F;
    }

    /** Un Gardien dont le battement avance de façon continue. En tours. */
    public interface Flapping {
        float chaostemple$beat(float partial);
    }

    public static float of(Object guardian, float partial) {
        return ((Flapping) guardian).chaostemple$beat(partial);
    }
}
