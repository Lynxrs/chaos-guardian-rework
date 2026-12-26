package com.chaosrework;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.init.DEDamage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Onde de choc de ses apparitions : une zone rouge prévient, puis tous ceux qui y sont encore prennent le coup. Il montre sa force, mais ne tue pas. */
final class Surge {
    /** Blocs parcourus par tick : la vitesse des anneaux dessinés au même moment. */
    private static final double SPEED = 1.9;
    /** Vie qu'il laisse toujours (demi-coeurs). */
    private static final float MERCY = 4;
    private static final List<Surge> LIVE = new ArrayList<>();
    private static LivingEntity spared;

    private final ServerLevel level;
    private final DraconicGuardianEntity guardian;
    private final Vec3 from;
    private final double radius, power, high;
    private final Set<UUID> hit = new HashSet<>();
    private int ticks;

    private Surge(ServerLevel level, DraconicGuardianEntity guardian, Vec3 from, double radius, double power, double high) {
        this.level = level;
        this.guardian = guardian;
        this.from = from;
        this.radius = radius;
        this.power = power;
        this.high = high;
    }

    /** La zone rouge se remplit pendant ce temps, comme pour ses autres attaques. */
    static void warn(ServerLevel level, Vec3 from, double radius, int ticks) {
        if (Config.AWAKENING_DAMAGE.get() > 0) Effect.zone(level, Effect.nextId(), from, radius, 0, Math.PI, 0, 1, true, Effect.RED, ticks);
    }

    /** @param power part des dégâts réglés ; high : jusqu'à quelle hauteur le coup porte */
    static void strike(ServerLevel level, DraconicGuardianEntity guardian, Vec3 from, double radius, double power, double high) {
        if (Config.AWAKENING_DAMAGE.get() > 0) LIVE.add(new Surge(level, guardian, from, radius, power, high));
    }

    static void tick() {
        if (!LIVE.isEmpty()) LIVE.removeIf(s -> s.level.tickRateManager().runsNormally() && s.spread());
    }

    static void clear() {
        LIVE.clear();
    }

    private boolean spread() {
        double reach = Math.min(radius, ++ticks * SPEED);
        for (ServerPlayer p : List.copyOf(level.players())) {
            if (!p.isAlive() || p.isSpectator() || hit.contains(p.getUUID())) continue;
            Vec3 out = p.position().subtract(from).multiply(1, 0, 1);
            double d = out.length();
            if (d > reach || p.getY() - from.y > high || p.getY() - from.y < -12) continue;
            hit.add(p.getUUID());
            double near = 1 - d / radius;
            spared = p;
            try {
                p.hurt(DEDamage.guardian(level, guardian), (float) (FightController.fireballDamage() * Config.AWAKENING_DAMAGE.get() * power * (0.45 + 0.55 * near)));
            } finally {
                spared = null;
            }
            Impulse.send(p, (d < 0.1 ? new Vec3(1, 0, 0) : out.scale(1 / d)).scale(0.5 + 0.7 * near).add(0, 0.4, 0));
            FightController.softLanding(p, 80);
        }
        return reach >= radius;
    }

    /** Dernière étape avant de retirer la vie : le coup s'arrête là où il tuerait. */
    static void spare(LivingDamageEvent.Pre event) {
        if (event.getEntity() == spared) event.setNewDamage(Math.min(event.getNewDamage(), Math.max(0, spared.getHealth() - MERCY)));
    }
}
