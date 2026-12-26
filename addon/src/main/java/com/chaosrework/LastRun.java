package com.chaosrework;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import fr.chaostemple.arena.Relief;
import fr.chaostemple.guardian.GuardianMotion;
import fr.chaostemple.guardian.GuardianMotion.Gesture;
import fr.chaostemple.guardian.MotionPacket;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Touché à mort, il rejoint le milieu de la cour pour y exploser. Tout le trajet est calculé d'avance : ses gestes savent donc à quel
 * moment il arrivera, et il se met en boule avant, pas après.
 */
final class LastRun {
    /** Au sol : il se cabre, puis il galope sur cette distance, plante ses griffes, et s'envole. */
    private static final int REAR = 20, PLANT = 10, RISE = 38;
    private static final double GALLOP = 52, CIRCLE = 15;
    /** En l'air : il tombe ailes coupées pendant ce temps avant de se rattraper. */
    private static final int DROP = 30;
    /** Il se recroqueville ce nombre de ticks avant d'arriver, au sol puis en l'air ; la boule tient ensuite jusqu'à l'ouverture finale. */
    private static final int CURL_LEAP = 28, CURL_FLY = 34, CURL_HOLD = 76;

    private final List<Vec3> way = new ArrayList<>();
    private final List<Float> course = new ArrayList<>();
    private final boolean ground;
    private int plant, leap;

    private LastRun(boolean ground) {
        this.ground = ground;
    }

    private static Vec3 ahead(double yaw) {
        return new Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
    }

    private static double turn(double from, double to, double most) {
        return from + Mth.clamp(Math.IEEEremainder(to - from, Math.PI * 2), -most, most);
    }

    private void add(Vec3 p, double yaw) {
        way.add(p);
        course.add((float) Mth.wrapDegrees(Math.toDegrees(yaw)));
    }

    /** Au galop autour de l'oeil, de plus en plus vite ; il plante ses griffes, et cette vitesse l'arrache du sol jusqu'au centre. */
    static LastRun fromGround(DraconicGuardianEntity guardian, Vec3 goal) {
        LastRun run = new LastRun(true);
        Vec3 p = guardian.position();
        double yaw = Math.toRadians(guardian.getYRot()), v = 0, done = 0;
        for (int i = 0; i < REAR; i++) run.add(p, yaw);
        for (int k = 0; done < GALLOP && k < 90; k++) {
            v = Math.min(1.32, v + 0.05);
            double x = p.x - goal.x, z = p.z - goal.z, f = Math.atan2(z, x), r = Math.hypot(x, z);
            yaw = turn(yaw, f + Math.PI - Mth.clamp((CIRCLE - r) * 0.09, -0.9, 0.9), k < 10 ? 0.2 : 0.115);
            p = p.add(ahead(yaw).scale(v));
            done += v;
            run.add(p, yaw);
        }
        run.plant = run.way.size() - 1;
        for (int i = 0; i < PLANT; i++) {
            v *= 0.87;
            yaw = turn(yaw, Math.atan2(p.z - goal.z, p.x - goal.x) + Math.PI, 0.05);
            p = p.add(ahead(yaw).scale(v));
            run.add(p, yaw);
        }
        run.leap = run.way.size() - 1;
        Vec3 from = p, push = ahead(yaw).scale(Math.max(0.75, v) * RISE * 1.1);
        for (int i = 1; i <= RISE; i++) {
            double k = (double) i / RISE, k2 = k * k, k3 = k2 * k, a = 2 * k3 - 3 * k2 + 1, b = k3 - 2 * k2 + k;
            Vec3 next = new Vec3(goal.x + (from.x - goal.x) * a + push.x * b, Mth.lerp(1 - Math.pow(1 - k, 2.3), from.y, goal.y) + 46 * k * (1 - k) * (1 - k), goal.z + (from.z - goal.z) * a + push.z * b), d = next.subtract(p);
            if (d.horizontalDistance() > 0.12) yaw = turn(yaw, Math.atan2(d.x, -d.z), 0.09);
            p = next;
            run.add(p, yaw);
        }
        return run;
    }

    /** Le coup lui coupe les ailes : il décroche, se rattrape au dernier moment, et remonte en spirale jusqu'au centre. */
    static LastRun fromAir(ServerLevel level, DraconicGuardianEntity guardian, Vec3 velocity, Vec3 goal) {
        LastRun run = new LastRun(false);
        Vec3 p = guardian.position(), w = velocity;
        double yaw = Math.toRadians(guardian.getYRot());
        int side = (goal.x - p.x) * w.z - (goal.z - p.z) * w.x > 0 ? 1 : -1;
        Airspace air = Config.AVOID_ARENA.get() ? Airspace.of(level, guardian.getArenaOrigin()) : null;
        for (int i = 0; i < 320; i++) {
            Vec3 left = goal.subtract(p);
            double flat = left.horizontalDistance(), far = left.length();
            if (far < 1.2 && w.length() < 0.35) break;
            double swirl = 1.15 * Mth.clamp((flat - 9) / 34, 0, 1) * Math.max(0, 1 - Math.max(0, i - DROP) / 230.0);
            Vec3 in = flat < 0.01 ? Vec3.ZERO : new Vec3(left.x / flat, 0, left.z / flat), c = in.add(new Vec3(-in.z * side, 0, in.x * side).scale(swirl));
            double speed = Math.min(i < DROP ? 0.75 : 1.35, 0.05 + far * 0.055);
            c = c.length() < 1.0E-3 ? Vec3.ZERO : c.normalize().scale(Math.min(speed, flat * 0.12 + 0.02));
            double high = goal.y + Mth.clamp((flat - 12) * 0.35, 0, 16), hard = -1.0E9;
            if (air != null && flat > 6) {
                double near = Math.min(1, (flat - 6) / 10);
                high = Math.max(high, Math.max(air.cruise(p.x, p.z), air.cruise(p.x + w.x * 14, p.z + w.z * 14) - 3) * near + goal.y * (1 - near));
                hard = air.tight(p.x + w.x, p.z + w.z);
            } else hard = guardian.getArenaOrigin().getY() + Relief.COURT_HEIGHT + 5;
            double fall = -1.05 * Mth.clamp((p.y - hard - 1) / 12, 0, 1); // il ne s'écrase pas : il se rattrape toujours avant
            c = c.add(0, i < DROP ? fall : Mth.clamp((high - p.y) * 0.07, -1.1, 1.1), 0);
            Vec3 change = c.subtract(w);
            double most = 0.062 + (flat < 14 ? 0.03 : 0);
            w = w.add(change.length() > most ? change.normalize().scale(most) : change);
            Vec3 next = p.add(w);
            if (flat > 10 && next.y < hard) next = new Vec3(next.x, Math.min(hard, Math.max(next.y, p.y + 0.6)), next.z);
            p = next;
            if (w.horizontalDistance() > 0.18) yaw = turn(yaw, Math.atan2(w.x, -w.z), 0.105);
            run.add(p, yaw);
        }
        if (run.way.isEmpty()) run.add(goal, yaw);
        return run;
    }

    int length() {
        return way.size();
    }

    /** @param t ticks depuis le coup mortel, à partir de 1 ; vrai une fois arrivé */
    boolean advance(ServerLevel level, DraconicGuardianEntity guardian, int t) {
        int last = way.size(), at = Math.min(t, last) - 1;
        guardian.setPos(way.get(at));
        guardian.setDeltaMovement(Vec3.ZERO);
        guardian.setYRot(course.get(at));
        if (ground) gallop(level, guardian, at);
        else tumble(level, guardian, at);
        int curl = ground ? CURL_LEAP : Math.max(0, Math.min(CURL_FLY, last - DROP - 4));
        if (Config.DEATH_EXPLOSION.get() && at == last - curl) play(guardian, Gesture.CURL, CURL_HOLD + curl, 0, 0, 0);
        return t >= last;
    }

    private static void play(DraconicGuardianEntity guardian, Gesture gesture, float ticks, float value, float rate, float skip) {
        MotionPacket.play(guardian, gesture, Math.max(1, ticks), null, null, value, rate, skip);
    }

    private static Vec3 floor(ServerLevel level, Vec3 p) {
        return new Vec3(p.x, FightController.stand(level, p.x, p.z), p.z);
    }

    private void gallop(ServerLevel level, DraconicGuardianEntity guardian, int t) {
        Vec3 here = way.get(t);
        if (t == 0) {
            GuardianMotion.stand(guardian, FightController.footing(level, guardian));
            play(guardian, Gesture.REAR, 26, 0, 0, 0);
            Effect.blast(level, here.add(0, 3.5, 0), 7, Effect.RED, 12);
            Effect.ring(level, floor(level, here), 1, 20, 1.2, Effect.RED, 20);
            Signs.play(level, Config.DIVE_SIGN, here, 14F, 0.6F);
        }
        if (t == REAR) play(guardian, Gesture.RUN, 400, 0, 0, 0);
        if (t >= REAR + 2 && t < leap) level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, here.x, here.y - 3, here.z, 2, 2, 0.1, 2, 0.02);
        if (t >= REAR + 6 && t < plant && (t - REAR - 6) % 5 == 0) {
            Vec3 floor = floor(level, here);
            Effect.cracks(level, floor, 2.6 + t * 0.03, Effect.ORANGE, 46);
            Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, here, 3F, 1.4F);
            if (Math.hypot(here.x - guardian.getArenaOrigin().getX(), here.z - guardian.getArenaOrigin().getZ()) > 22) Arena.smash(level, guardian, floor, 5, 6);
        }
        if (t == plant) {
            play(guardian, Gesture.ASCEND, PLANT + RISE + 30, PLANT, RISE, 0);
            Effect.cracks(level, floor(level, way.get(leap)), 7, Effect.ORANGE, 70);
        }
        if (t == leap) {
            Vec3 floor = floor(level, here);
            GuardianMotion.stand(guardian, 0);
            play(guardian, Gesture.ASCEND, PLANT + RISE + 30, PLANT, RISE, PLANT);
            Effect.cracks(level, floor, 17, Effect.ORANGE, 120);
            Effect.blast(level, floor.add(0, 0.6, 0), 12, Effect.ORANGE, 15);
            Effect.ring(level, floor, 1, 34, 1.4, Effect.ORANGE, 24);
            Effect.column(level, Effect.nextId(), floor, 7, 1, 46, Effect.RED, 30);
            Arena.smash(level, guardian, floor, 9, 8);
            for (int i = 0; i < 2; i++) Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, here, 14F, 0.5F + 0.35F * i);
        }
    }

    private void tumble(ServerLevel level, DraconicGuardianEntity guardian, int t) {
        Vec3 here = way.get(t);
        if (t == 0) {
            GuardianMotion.stand(guardian, 0);
            play(guardian, Gesture.FALL, DROP + 8, 0, 0, 0);
            Effect.blast(level, here.add(0, 3, 0), 10, Effect.RED, 14);
            Effect.blast(level, here.add(0, 3, 0), 6, Effect.ORANGE, 9);
            Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, here, 12F, 0.7F);
            Signs.play(level, Config.DIVE_SIGN, here, 14F, 0.6F);
        }
        if (t == DROP + 4 && way.size() - CURL_FLY > t) play(guardian, Gesture.CLIMB, way.size() - CURL_FLY - t, 0, 0, 0);
        level.sendParticles(t % 3 == 0 ? ParticleTypes.FLAME : ParticleTypes.LARGE_SMOKE, here.x, here.y + 3, here.z, 5, 2.5, 1.5, 2.5, 0.02);
    }
}
