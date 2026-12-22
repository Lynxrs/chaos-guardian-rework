package com.chaosrework;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.init.DEDamage;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Mort du Gardien : alerte pendant son agonie, puis explosion au centre de l'île. */
final class DeathBlast {
    /** Durée de l'agonie dans DE (DraconicGuardianEntity.tickDeath), une fois le Gardien arrivé au centre. */
    private static final int DEATH_TICKS = 200;
    private static final int WAVE_TICKS = 25;
    private static final int REVEAL_TICKS = 20 * 120;

    private DeathBlast() {}

    private static Vec3 center(DraconicGuardianEntity guardian) {
        return Vec3.atCenterOf(guardian.getArenaOrigin());
    }

    /** Appelé à chaque tick de l'agonie. */
    static void warn(ServerLevel level, DraconicGuardianEntity guardian) {
        if (!Config.DEATH_EXPLOSION.get()) return;
        double radius = Config.DEATH_RADIUS.get();
        Vec3 c = center(guardian);
        double fill = (double) guardian.deathTicks / DEATH_TICKS;
        long time = level.getGameTime();
        if (time % 5 == 0) {
            Effect.zone(level, Effect.slot(guardian, 60), c, radius, 0, Math.PI, fill, Math.min(1, fill + 5.0 / DEATH_TICKS), true, Effect.RED, 8);
            Effect.column(level, Effect.slot(guardian, 61), c, 4 + fill * 14, 4 + fill * 14, 140, Effect.RED, 8);
        }
        // Le temps restant n'est connu qu'une fois le Gardien arrivé au centre ; avant, l'alerte tourne sans compte à rebours.
        boolean counting = guardian.deathTicks > 0;
        if (counting ? guardian.deathTicks % 20 != 1 : time % 20 != 0) return;
        int seconds = (DEATH_TICKS - guardian.deathTicks + 19) / 20;
        for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) {
            boolean danger = Math.hypot(p.getX() - c.x, p.getZ() - c.z) <= radius;
            Component title = danger
                    ? Component.translatableWithFallback("death.chaosrework.flee", "RUN FROM THE CENTER!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                    : Component.translatableWithFallback("death.chaosrework.safe", "Keep your distance").withStyle(ChatFormatting.GREEN);
            Component subtitle = counting
                    ? Component.translatableWithFallback("death.chaosrework.countdown", "Explosion in %s s", seconds).withStyle(ChatFormatting.GOLD)
                    : Component.translatableWithFallback("death.chaosrework.imminent", "The Guardian is about to explode at the island center").withStyle(ChatFormatting.GOLD);
            p.connection.send(new ClientboundSetTitlesAnimationPacket(0, 25, 5));
            p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            Signs.play(level, Config.DEATH_SIGN, p.position(), 1.5f, danger ? 0.6f : 1f);
        }
    }

    /** Dégâts aux joueurs seulement : le butin, l'expérience et les objets au sol ne risquent rien. */
    static void explode(ServerLevel level, DraconicGuardianEntity guardian) {
        if (!Config.DEATH_EXPLOSION.get()) return;
        BlockPos origin = guardian.getArenaOrigin();
        double radius = Config.DEATH_RADIUS.get();
        Vec3 c = center(guardian), top = new Vec3(c.x, FightController.surface(level, c.x, c.z), c.z);
        List<ServerPlayer> players = FightController.arenaPlayers(level, guardian);
        for (ServerPlayer p : players) {
            Vec3 out = p.position().subtract(top).multiply(1, 0, 1);
            double d = out.length();
            if (d > radius) continue;
            double near = 1 - d / radius;
            double damage = Config.DEATH_DAMAGE_EDGE.get() + (Config.DEATH_DAMAGE_CENTER.get() - Config.DEATH_DAMAGE_EDGE.get()) * near;
            p.hurt(DEDamage.guardian(level, guardian), (float) (FightController.fireballDamage() * damage));
            Vec3 dir = d < 0.1 ? new Vec3(1, 0, 0) : out.scale(1 / d);
            Impulse.send(p, dir.scale(1 + 2 * near).add(0, 0.8 + near, 0));
        }
        Effect.sphere(level, top, 2, radius, Effect.ORANGE, WAVE_TICKS);
        Effect.sphere(level, top, 1, radius * 0.6, Effect.WHITE, WAVE_TICKS / 2);
        Effect.ring(level, top, 0, radius * 2, 6, Effect.ORANGE, WAVE_TICKS);
        Effect.column(level, Effect.nextId(), c, 25, 2, 250, Effect.MAGENTA, WAVE_TICKS * 3);
        Signs.burst(level, Config.SHOCKWAVE_SIGN, top, 150, radius / 3, 0);
        for (int i = 0; i < 3; i++) Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, top, 20f, 0.4f + i * 0.15f);
        if (Config.CRATER_RADIUS.get() > 0) {
            Arena.openCrater(level, origin);
            // Le cristal du chaos est sombre : une colonne le signale au fond du cratère.
            Effect.column(level, Effect.nextId(), c.add(0, 3, 0), 1.6, 1.6, 60, Effect.VIOLET, REVEAL_TICKS);
        }
    }
}
