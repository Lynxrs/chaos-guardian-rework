package fr.chaostemple.guardian;

import net.minecraft.util.Mth;

/**
 * La queue a son propre poids : douze maillons qui se tirent l'un l'autre, calculés dans le repère du monde à chaque tick.
 * Le bassin mène, chaque maillon suit celui d'avant avec un peu de retard et le dépasse un peu : l'élan court jusqu'à la lame, qui fouette.
 */
public final class TailMotion {
    private static final int N = Pose.TAIL, STEPS = 3;
    /** Longueur d'un maillon, en blocs. */
    private static final double LINK = 1.25;
    /** Amorti de chaque maillon : sous 1, il dépasse un peu avant de se poser. */
    private static final float DAMP = 0.62F;

    private final double[][] at = new double[N][2], speed = new double[N][2];
    private final float[][] now = new float[N][2], before = new float[N][2];
    private double yaw, last, pitch, x, y, z, vx, vy, vz, ax, ay, az;
    private float loose, looseBefore, free;
    private int age, flick = 90;
    private float whip = 1;
    private boolean started;

    /** Part laissée à la physique : toute quand il se déplace, une partie pendant un geste, presque rien quand la queue frappe. */
    private static float slack(GuardianMotion.Gesture g) {
        return switch (g) {
            case NONE, STALK, RUN -> 1;
            case LASH -> 0.25F;
            case SLUMBER, HATCH, BREACH -> 0.3F;
            case CURL, COIL, AWAKEN, CHAINED -> 0.3F;
            default -> 0.55F;
        };
    }

    /**
     * @param p posture complète de ce tick, sans la queue simulée ; facing : orientation du corps affiché, geste compris
     * @param rx racine de la queue dans le monde ; floor : hauteur du sol
     */
    void tick(GuardianMotion.State s, float[] p, double[][] trail, float beat, double facing, double rx, double ry, double rz, double floor, float run, float gallop) {
        age++;
        float want = slack(s.gesture), ground = s.ground;
        free += ((want == 1 ? 1 : 0) - free) * 0.12F;
        looseBefore = loose;
        loose += (want - loose) * (want < loose ? 0.35F : 0.1F);
        float[][] goal = Pose.tailGoal(trail, beat, p, free);
        muscles(goal, s, beat, ground, run, gallop);

        double turn = Math.IEEEremainder(facing - last, Mth.TWO_PI), old = yaw, tilt = pitch;
        last = facing;
        yaw += turn;
        pitch = p[Pose.BODY_PITCH];
        double nx = rx - x, ny = ry - y, nz = rz - z;
        boolean jump = !started || nx * nx + ny * ny + nz * nz > 16 || Math.abs(turn) > 1.2;
        if (jump) nx = ny = nz = 0;
        // Secousses du bassin, un peu lissées : la queue reste en arrière de tout ce qui accélère.
        ax += ((jump ? 0 : Mth.clamp(nx - vx, -0.5, 0.5)) - ax) * 0.55;
        ay += ((jump ? 0 : Mth.clamp(ny - vy, -0.5, 0.5)) - ay) * 0.55;
        az += ((jump ? 0 : Mth.clamp(nz - vz, -0.5, 0.5)) - az) * 0.55;
        vx = nx; vy = ny; vz = nz;
        x = rx; y = ry; z = rz;
        if (!started) {
            old = yaw;
            tilt = pitch;
            for (int i = 0; i < N; i++) {
                at[i][0] = goal[i][0] - pitch;
                at[i][1] = goal[i][1] + yaw;
            }
            started = true;
        }
        if (free > 0.8F && --flick <= 0) flick = 90 + Math.floorMod(age * 7919, 130);
        if (free > 0.8F && flick < 12) { // de temps en temps, il arme puis lâche un coup de fouet du bout
            float side = (flick < 6 ? 1 : -0.7F) * Mth.sin((flick % 6 + 0.5F) * Mth.PI / 6) * whip;
            for (int i = 5; i < N; i++) speed[i][1] += side * 0.05F * (i - 4) / 7F * (1 - run);
        }
        if (flick > 12) whip = Math.sin(at[N - 1][1] - yaw) > 0 ? -1 : 1; // toujours vers le côté libre
        double h = 1.0 / STEPS;
        for (int step = 1; step <= STEPS; step++) {
            double k0 = step * h, up = -(tilt + (pitch - tilt) * k0), way = old + (yaw - old) * k0;
            for (int i = 0; i < N; i++) {
                float along = (i + 1F) / N, stiff = Mth.lerp(along, 0.62F, 0.27F) * (1 + 1.1F * run + 1.4F * (1 - free)), damp = 2 * DAMP * Mth.sqrt(stiff);
                double gp = goal[i][0] - (i == 0 ? 0 : goal[i - 1][0]), gy = goal[i][1] - (i == 0 ? 0 : goal[i - 1][1]), pull = 0.05 + 0.09 * along;
                speed[i][0] += h * (stiff * (up + gp - at[i][0]) - damp * (speed[i][0]) + pull * ay);
                speed[i][1] += h * (stiff * (way + gy - at[i][1]) - damp * (speed[i][1]) + pull * (ax * Math.cos(at[i][1]) + az * Math.sin(at[i][1])));
                at[i][0] += h * speed[i][0];
                at[i][1] += h * speed[i][1];
                up = at[i][0];
                way = at[i][1];
            }
        }
        if (s.standing || ground > 0.02F || s.over > 0 && s.over < 18) rest(s.standing ? floor : s.under);
        float px = 0, py = 0;
        for (int i = 0; i < N; i++) {
            before[i][0] = now[i][0];
            before[i][1] = now[i][1];
            now[i][0] = px = Pose.follow(px, (float) (at[i][0] + pitch), i == 0 ? 1.2F : Pose.TAIL_BEND);
            now[i][1] = py = Pose.follow(py, (float) (at[i][1] - yaw), i == 0 ? 1.2F : Pose.TAIL_BEND);
            // Ce que l'os ne peut pas plier, il ne le garde pas en réserve.
            at[i][0] += (px - pitch - at[i][0]) * 0.5;
            at[i][1] += (py + yaw - at[i][1]) * 0.5;
        }
        if (jump) for (int i = 0; i < N; i++) before[i] = now[i].clone();
    }

    /** Elle ne traverse pas le sol : elle glisse dessus. */
    private void rest(double floor) {
        double height = y;
        for (int i = 0; i < N; i++) {
            double low = floor + 0.55 + 0.5 * Pose.tailSize(i) + (i > N - 3 ? 1.9 : i > N - 6 ? 0.5 : 0), most = Math.asin(Mth.clamp((height - low) / LINK, -0.6, 1));
            if (at[i][0] > most) {
                at[i][0] += (most - at[i][0]) * 0.6;
                speed[i][0] = Math.min(speed[i][0], 0);
            }
            height -= Math.sin(at[i][0]) * LINK;
        }
    }

    /** Ce que la queue fait d'elle-même : ondulation lente au repos, balancier au pas, vague de haut en bas au galop. */
    private void muscles(float[][] goal, GuardianMotion.State s, float beat, float ground, float run, float gallop) {
        float turn = s.stride * Mth.TWO_PI, walk = Mth.clamp(s.pace / 0.12F, 0, 1) * (1 - run) * ground, fast = run * ground, air = 1 - ground, calm = 1 - 0.75F * Math.max(walk, fast);
        float slow = age * 0.082F, mood = 0.86F + 0.24F * Mth.sin(age * 0.019F) + 0.1F * Mth.sin(age * 0.031F + 2);
        for (int i = 0; i < N; i++) {
            float a = (i + 1F) / N, wide = (float) Math.pow(a, 0.8);
            float side = mood * wide * Mth.sin(slow - i * 0.46F) * calm * (1 - 0.55F * air) + 0.24F * a * a * Mth.sin(slow * 2.3F - i * 0.55F) * calm;
            side += 0.84F * wide * Mth.sin(turn - 0.6F - i * 0.22F) * walk + 0.26F * a * Mth.sin(turn * 0.5F - i * 0.2F) * fast;
            // Elle tombe des hanches, puis son bout se relève.
            float rise = (0.2F * Mth.sin(Mth.PI * a) - 0.42F * Math.max(0, a - 0.5F)) * ground * (1 - 0.5F * fast) + 0.25F * a * Mth.sin(slow * 0.73F + 1 - i * 0.4F) * calm;
            rise += 0.09F * a * Mth.sin(turn * 2 - i * 0.2F) * walk + (0.23F * gallop + 0.07F) * (0.35F + 0.65F * a) * Mth.sin(turn - 0.3F - i * 0.1F) * fast;
            rise += 0.19F * a * Mth.sin(beat - 0.8F - i * 0.25F) * air;
            goal[i][0] += rise * free;
            goal[i][1] += side * free;
        }
    }

    /** Inscrit la queue de cet instant dans la posture, pour le rendu comme pour les zones de coups. */
    void put(float[] p, float partial) {
        p[Pose.LOOSE] = started ? Mth.lerp(partial, looseBefore, loose) : 0;
        for (int i = 0; i < N; i++) for (int k = 0; k < 2; k++) p[Pose.LINKS + 2 * i + k] = Mth.lerp(partial, before[i][k], now[i][k]);
    }
}
