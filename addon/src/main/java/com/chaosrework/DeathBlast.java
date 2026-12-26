package com.chaosrework;

import fr.chaostemple.guardian.GuardianMotion;
import fr.chaostemple.guardian.MotionPacket;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.init.DEDamage;
import fr.chaostemple.fx.Fx;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Mort du Gardien : alerte pendant son agonie, puis explosion au centre de l'île. */
final class DeathBlast {
    /** Durée de l'agonie dans DE (DraconicGuardianEntity.tickDeath), une fois le Gardien arrivé au centre. */
    private static final int DEATH_TICKS = 200;
    /** L'agonie commence directement ici (voir GuardianDeathMixin) : six secondes au lieu de dix. */
    public static final int DEATH_START = 80;
    /** Durée de l'ouverture avant l'explosion : même valeur que GuardianRenderer.BLOOM_TICKS. */
    private static final int BLOOM_TICKS = 44;
    /** Durée du dessin de la déferlante (Fx.nova) ; elle atteint le bord en 22 ticks. */
    private static final int NOVA_TICKS = 96;
    private static final int REVEAL_TICKS = 20 * 120;

    private DeathBlast() {}

    private static Vec3 center(DraconicGuardianEntity guardian) {
        return Vec3.atCenterOf(guardian.getArenaOrigin());
    }

    /** Hauteur au-dessus du cristal où il explose. */
    private static final double HOME_HEIGHT = 31, HOME_SPEED = 1.75;

    /** Mourant, il rejoint le point de l'explosion : au galop puis d'un bond s'il est au sol, sinon il tombe, se rattrape et remonte en spirale. */
    static void bringHome(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        Vec3 goal = Vec3.atBottomCenterOf(guardian.getArenaOrigin()).add(0, HOME_HEIGHT, 0), pos = guardian.position();
        guardian.setHealth(1);
        if (fight.home == null) {
            boolean down = GuardianMotion.altitude(guardian) > 0 || GuardianMotion.ground(guardian) > 0.35F && pos.y < FightController.stand(level, pos.x, pos.z) + 8;
            Vec3 speed = fight.velocity.length() > HOME_SPEED ? fight.velocity.normalize().scale(HOME_SPEED) : fight.velocity;
            SpecialAttacks.stopAll(guardian, fight);
            FightController.releaseHold(guardian, fight);
            FightController.rest(guardian);
            // Trop loin de la cour pour galoper autour de l'oeil : il s'arrache du sol comme s'il volait.
            down &= Math.hypot(pos.x - goal.x, pos.z - goal.z) < 40;
            fight.home = down ? LastRun.fromGround(guardian, goal) : LastRun.fromAir(level, guardian, speed, goal);
            fight.homeTicks = 0;
            Islands.of(level, guardian.getArenaOrigin()).dying = true;
        }
        if (fight.home.advance(level, guardian, ++fight.homeTicks)) guardian.setHealth(0);
    }

    /** Appelé à chaque tick de l'agonie. */
    static void warn(ServerLevel level, DraconicGuardianEntity guardian) {
        if (!Config.DEATH_EXPLOSION.get()) return;
        double radius = Config.DEATH_RADIUS.get();
        Vec3 c = center(guardian);
        double fill = Math.max(0, (double) (guardian.deathTicks - DEATH_START) / (DEATH_TICKS - DEATH_START));
        // Il se referme sur son coeur, qui s'allume jusqu'à l'explosion.
        int bloom = DEATH_TICKS - BLOOM_TICKS;
        if (guardian.deathTicks == DEATH_START + 1) {
            GuardianMotion.stand(guardian, 0);
            // D'ordinaire, il s'est déjà recroquevillé en arrivant.
            if (GuardianMotion.gesture(guardian) != GuardianMotion.Gesture.CURL) MotionPacket.play(guardian, GuardianMotion.Gesture.CURL, bloom - DEATH_START, null, null, 0, 0);
            Effect.ball(level, guardian, 1.5, 16, false, Effect.RED, Effect.ORANGE, DEATH_TICKS - DEATH_START);
            Effect.siphon(level, guardian, new Vec3(c.x, FightController.surface(level, c.x, c.z), c.z), radius, false, Effect.MAGENTA, DEATH_TICKS - DEATH_START);
        } else if (guardian.deathTicks == bloom) {
            // Puis il s'ouvre d'un coup, et la boule finit de grossir au milieu de lui.
            MotionPacket.play(guardian, GuardianMotion.Gesture.BLOOM, BLOOM_TICKS, null, null, 0, 0);
            for (int i = 0; i < 2; i++) Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, guardian.position(), 16f, 0.5f + i * 0.3f);
        }
        long time = level.getGameTime();
        if (time % 5 == 0) {
            Effect.zone(level, Effect.slot(guardian, 60), c, radius, 0, Math.PI, fill, Math.min(1, fill + 5.0 / (DEATH_TICKS - DEATH_START)), true, Effect.RED, 8);
        }
        // Le temps restant n'est connu qu'une fois le Gardien arrivé au centre ; avant, l'alerte tourne sans compte à rebours.
        boolean counting = guardian.deathTicks > 0;
        if (counting ? guardian.deathTicks % 20 != 1 : time % 20 != 0) return;
        int seconds = (DEATH_TICKS - guardian.deathTicks + 19) / 20;
        for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) {
            boolean danger = Math.hypot(p.getX() - c.x, p.getZ() - c.z) <= radius;
            Component title = danger
                    ? Component.translatableWithFallback("death.betterchaosguardian.flee", "RUN FROM THE CENTER!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                    : Component.translatableWithFallback("death.betterchaosguardian.safe", "Keep your distance").withStyle(ChatFormatting.GREEN);
            Component subtitle = counting
                    ? Component.translatableWithFallback("death.betterchaosguardian.countdown", "Explosion in %s s", seconds).withStyle(ChatFormatting.GOLD)
                    : Component.translatableWithFallback("death.betterchaosguardian.imminent", "The Guardian is about to explode at the island center").withStyle(ChatFormatting.GOLD);
            p.connection.send(new ClientboundSetTitlesAnimationPacket(0, 25, 5));
            p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            Signs.play(level, Config.DEATH_SIGN, p.position(), 1.5f, danger ? 0.6f : 1f);
        }
    }

    /** Une déferlante en route : elle ne touche chaque joueur qu'une fois, au moment où elle l'atteint. */
    private static final class Wave {
        final ServerLevel level;
        final DraconicGuardianEntity guardian;
        final Vec3 top;
        final double radius;
        final Set<UUID> hit = new HashSet<>();
        int ticks;

        Wave(ServerLevel level, DraconicGuardianEntity guardian, Vec3 top, double radius) {
            this.level = level;
            this.guardian = guardian;
            this.top = top;
            this.radius = radius;
        }
    }

    private static final List<Wave> WAVES = new ArrayList<>();

    static void tick(ServerTickEvent.Post event) {
        if (!BEAMS.isEmpty()) BEAMS.removeIf(DeathBlast::fade);
        if (!WAVES.isEmpty()) WAVES.removeIf(w -> w.level.tickRateManager().runsNormally() && spread(w));
    }

    /** Le faisceau qui montre le cristal du chaos au fond du puits. */
    private record Beam(ServerLevel level, BlockPos crystal, Vec3 base, int id, long end) {}

    private static final List<Beam> BEAMS = new ArrayList<>();
    private static final double BEAM = 1.6;

    /** Les éclats du chaos sont récupérés, ou un nouveau combat commence : il n'y a plus rien à montrer, le faisceau se referme. */
    private static boolean fade(Beam b) {
        long now = b.level.getGameTime();
        if (now >= b.end) return true;
        if (!b.level.isLoaded(b.crystal) || b.level.getBlockEntity(b.crystal) instanceof com.brandon3055.draconicevolution.blocks.tileentity.TileChaosCrystal tile && tile.guardianDefeated.get()) return false;
        Effect.column(b.level, b.id, b.base, BEAM, 0, 60, Effect.VIOLET, 14);
        return true;
    }

    static void stopped(ServerStoppedEvent event) {
        WAVES.clear();
        BEAMS.clear();
    }

    /** Dégâts aux joueurs seulement : le butin, l'expérience et les objets au sol ne risquent rien. */
    private static boolean spread(Wave w) {
        double reach = w.radius * Fx.front(++w.ticks);
        for (ServerPlayer p : List.copyOf(w.level.players())) {
            if (!p.isAlive() || p.isSpectator() || w.hit.contains(p.getUUID())) continue;
            Vec3 out = p.position().subtract(w.top).multiply(1, 0, 1);
            double d = out.length();
            if (d > reach || Math.abs(p.getY() - w.top.y) > 100) continue;
            w.hit.add(p.getUUID());
            double near = 1 - d / w.radius;
            double damage = Config.DEATH_DAMAGE_EDGE.get() + (Config.DEATH_DAMAGE_CENTER.get() - Config.DEATH_DAMAGE_EDGE.get()) * near;
            p.hurt(DEDamage.guardian(w.level, w.guardian), (float) (FightController.fireballDamage() * damage));
            Vec3 dir = d < 0.1 ? new Vec3(1, 0, 0) : out.scale(1 / d);
            Impulse.send(p, dir.scale(1 + 2 * near).add(0, 0.8 + near, 0));
            FightController.softLanding(p, 200); // le sol se dérobe sous lui
        }
        if (w.ticks % 5 == 0 && w.ticks <= 20) {
            for (int i = 0; i < 4; i++) {
                double f = Math.PI / 2 * i + w.ticks;
                Signs.play(w.level, Config.SHOCKWAVE_EDGE_SIGN, w.top.add(Math.cos(f) * reach, 1, Math.sin(f) * reach), 6f, 0.5f + 0.02f * w.ticks);
            }
        }
        return w.ticks >= 22;
    }

    static void explode(ServerLevel level, DraconicGuardianEntity guardian) {
        if (!Config.DEATH_EXPLOSION.get()) return;
        BlockPos origin = guardian.getArenaOrigin();
        double radius = Config.DEATH_RADIUS.get();
        Vec3 c = center(guardian), top = new Vec3(c.x, FightController.surface(level, c.x, c.z), c.z);
        Vec3 heart = guardian.position().add(new Vec3(fr.chaostemple.guardian.GuardianHitboxes.heart(guardian, 1, false)));
        WAVES.add(new Wave(level, guardian, top, radius));
        Effect.nova(level, new Vec3(c.x, heart.y, c.z), top, radius, Effect.ORANGE, NOVA_TICKS);
        Effect.column(level, Effect.nextId(), c, 25, 2, 250, Effect.MAGENTA, 75);
        Signs.burst(level, Config.SHOCKWAVE_SIGN, top, 40, radius / 3, 0);
        for (int i = 0; i < 3; i++) Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, top, 20f, 0.4f + i * 0.15f);
        // L'oeil s'ouvre sous l'explosion (EyeOpening) : une colonne signale le cristal du chaos au fond du puits.
        fr.chaostemple.arena.EyeOpening.start(level, origin);
        int id = Effect.nextId();
        Effect.column(level, id, c.add(0, 3, 0), BEAM, BEAM, 60, Effect.VIOLET, REVEAL_TICKS);
        BEAMS.add(new Beam(level, origin.immutable(), c.add(0, 3, 0), id, level.getGameTime() + REVEAL_TICKS));
    }
}
