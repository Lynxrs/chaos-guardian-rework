package com.chaosrework;

import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.entity.GuardianCrystalEntity;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.GuardianFightManager;
import com.brandon3055.draconicevolution.entity.guardian.GuardianProjectileEntity;
import com.brandon3055.draconicevolution.entity.guardian.GuardianWither;
import com.brandon3055.draconicevolution.entity.guardian.control.PhaseType;
import fr.chaostemple.arena.Relief;
import fr.chaostemple.fx.Fx;
import fr.chaostemple.guardian.Entrance;
import fr.chaostemple.guardian.GuardianHitboxes;
import fr.chaostemple.guardian.GuardianMotion;
import fr.chaostemple.guardian.GuardianMotion.Gesture;
import fr.chaostemple.guardian.MotionPacket;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Les quatre apparitions du Gardien. Première rencontre d'une île : il sort de l'oeil de la cour. Quand on le fait revenir : il naît des
 * cristaux, ou il traverse le ciel, au hasard. Après une fuite : on le retrouve endormi. Trente secondes chacune, sans danger pour
 * personne ; le combat commence quand elle finit.
 */
public final class Opening {
    public enum Scene {
        /** Né des cristaux, le dormeur, le ciel se brise, sorti de l'oeil. */
        FORGED(Gesture.FORGE), SLEEPER(Gesture.SLUMBER), SKY(Gesture.BREACH), EYE(Gesture.HATCH);

        final Gesture gesture;

        Scene(Gesture gesture) { this.gesture = gesture; }
    }

    /** Taille de la boule d'énergie une fois tous les cristaux donnés : elle déborde de la poitrine, on la voit briller entre les plaques (blocs). */
    static final double CORE = 4.6;
    /** Portée du choc quand il s'ouvre en hurlant (blocs). */
    private static final double BLAST = 44;
    private static final int CRYSTALS = 14, HUSH = Entrance.HUSH, OPEN = Entrance.OPEN;
    /** Distance à laquelle quelqu'un le réveille. */
    private static final double WAKE = 45;
    /** Durée d'un souffle du dormeur : il s'éveille au bon moment de sa respiration. */
    private static final double BREATH = Math.PI * 2 / 0.085;
    /** Bord du trou de l'oeil : personne ne reste dessus pendant qu'il est ouvert. */
    private static final double EDGE = 12.8;

    private Opening() {}

    // =====================================================================
    // Quelle scène, et quand
    // =====================================================================

    static Scene again() {
        return FightController.RANDOM.nextBoolean() ? Scene.FORGED : Scene.SKY;
    }

    static Vec3 court(DraconicGuardianEntity guardian) {
        BlockPos o = guardian.getArenaOrigin();
        return new Vec3(o.getX() + 0.5, o.getY() + Relief.COURT_HEIGHT, o.getZ() + 0.5);
    }

    /** Il vient d'entrer dans le monde, et personne ne l'a encore vu : c'est maintenant qu'il prend sa place dans la scène. */
    static void arrive(ServerLevel level, DraconicGuardianEntity guardian, boolean fromDisk) {
        if (!Config.on() || guardian.getArenaOrigin() == null || guardian.getFightManager() == null || !guardian.isAlive()) return;
        Fight fight = FightController.fight(guardian);
        Islands.Island island = Islands.of(level, guardian.getArenaOrigin());
        if (fromDisk && fight.started && !island.asleep) { // un combat déjà engagé, peut-être depuis une version précédente
            island.met = true;
            if (!island.open && FightController.phaseType(guardian) != PhaseType.DYING) Islands.opened(level, guardian.getArenaOrigin());
        }
        if (FightController.phaseType(guardian) == PhaseType.DYING) return;
        if (island.asleep) { // chargé depuis la sauvegarde : il se couchera dès que le milieu de l'île le sera aussi
            if (level.isPositionEntityTicking(guardian.getArenaOrigin())) sleep(level, guardian);
        } else if (!Config.AWAKENING.get()) island.scene = island.next = null;
        else if (fromDisk) {
            if (island.scene != null) begin(level, guardian, fight, island.scene);
        } else {
            Scene scene = island.next != null ? island.next : island.met ? again() : Scene.EYE;
            // Un Gardien perdu en plein combat et remplacé par DE : sans cristaux, il ne peut pas en naître.
            if (scene == Scene.FORGED && guardian.getFightManager().getNumAliveCrystals() < CRYSTALS && island.next == null) scene = Scene.SKY;
            begin(level, guardian, fight, scene);
        }
    }

    static void begin(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Scene scene) {
        clear(level, guardian, fight);
        Islands.Island island = Islands.of(level, guardian.getArenaOrigin());
        island.met = true;
        island.asleep = false;
        island.next = null;
        island.scene = scene;
        fight.hold = Fight.Hold.AWAKENING;
        fight.scene = scene;
        fight.awaken = 0;
        fight.asleep = false;
        Vec3 court = court(guardian);
        ServerPlayer prey = prey(level, guardian);
        double heading = scene == Scene.FORGED ? 2.2 : scene == Scene.SLEEPER ? 0.9 : prey == null ? 0 : Math.atan2(prey.getX() - court.x, -(prey.getZ() - court.z));
        // Le bord du trou est fait de blocs : dans ces quatre sens seulement, rien de lui n'en touche un seul en sortant. Sa tête, elle, suit le joueur.
        if (scene == Scene.EYE) heading = Math.round(heading / (Math.PI / 2)) * (Math.PI / 2);
        play(level, guardian, fight, scene, heading, prey, 0);
        guardian.setShieldPower(0);
        fight.holdYaw = (float) Math.toDegrees(heading);
        put(guardian, fight, Entrance.place(scene.gesture, 0, scene == Scene.EYE ? pit(court, heading) : court, heading));
    }

    /** Repère de sa sortie de l'oeil : à un demi-bloc du milieu, là où ses ailes ont le plus de place dans le trou. */
    private static Vec3 pit(Vec3 court, double heading) {
        double c = Math.cos(heading) * 0.5, s = Math.sin(heading) * 0.5;
        return court.add(s - c, 0, -c - s);
    }

    /** Où une griffe s'abat sur le bord de l'oeil : la droite, puis la gauche. */
    static Vec3 claw(Vec3 pit, double heading, int side) {
        double c = Math.cos(heading), s = Math.sin(heading), wide = side == 0 ? GuardianMotion.CLAW_SIDE : -GuardianMotion.CLAW_SIDE, far = GuardianMotion.CLAW_FAR + 0.6;
        return pit.add(c * wide + s * far, 0, s * wide - c * far);
    }

    private static void play(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Scene scene, double heading, ServerPlayer prey, float skip) {
        Vec3 court = court(guardian);
        fight.heading = heading;
        guardian.getPhaseManager().setPhase(PhaseType.HOVER);
        GuardianMotion.stand(guardian, scene == Scene.SLEEPER ? (float) Entrance.FOOT : 0);
        guardian.setYRot((float) Math.toDegrees(heading));
        MotionPacket.play(guardian, scene.gesture, Entrance.TICKS, prey, scene == Scene.SKY ? court.add(0, Entrance.SKY, 0) : scene == Scene.EYE ? pit(court, heading) : court, 0, (float) heading, skip);
    }

    /** Il s'arrête net de faire ce qu'il faisait. */
    private static void clear(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        SpecialAttacks.stopAll(guardian, fight);
        FightController.releaseHold(guardian, fight);
    }

    /** Après une fuite : il dort au milieu de la cour, et le combat est à refaire en entier. */
    static void sleep(ServerLevel level, DraconicGuardianEntity guardian) {
        clear(level, guardian, FightController.fight(guardian));
        Fight fight = FightController.renew(guardian);
        Islands.Island island = Islands.of(level, guardian.getArenaOrigin());
        island.met = island.asleep = true;
        island.scene = island.next = null;
        island.close();
        fight.hold = Fight.Hold.AWAKENING;
        fight.scene = Scene.SLEEPER;
        fight.asleep = true;
        fight.awaken = 0;
        fight.heading = 0.9;
        fight.holdYaw = (float) Math.toDegrees(fight.heading);
        guardian.getPhaseManager().setPhase(PhaseType.HOVER);
        guardian.setShieldPower(0);
        GuardianMotion.stand(guardian, (float) Entrance.FOOT);
        guardian.setYRot(fight.holdYaw);
        MotionPacket.play(guardian, Gesture.SLUMBER, 1.0E6F, null, court(guardian), 1, (float) fight.heading);
        put(guardian, fight, Entrance.place(Gesture.SLUMBER, 0, court(guardian), fight.heading));
    }

    /** Un joueur commence à le voir en cours de scène. */
    static void joined(DraconicGuardianEntity guardian, ServerPlayer player) {
        MotionPacket.resend(guardian, player);
        Fight fight = FightController.fight(guardian);
        if (fight.hold != Fight.Hold.AWAKENING || fight.asleep || guardian.getArenaOrigin() == null) return;
        if (fight.scene == Scene.SKY) Effect.show(player, sky(guardian, fight));
        if (fight.scene == Scene.EYE) Effect.show(player, Effect.abyss(guardian, court(guardian), fight.awaken));
    }

    private static Effect sky(DraconicGuardianEntity guardian, Fight fight) {
        Vec3 court = court(guardian);
        return Effect.sky(guardian, court.add(0, Entrance.SKY, 0), court, -Math.sin(fight.heading) * Entrance.LEAN, Math.cos(fight.heading) * Entrance.LEAN, fight.awaken);
    }

    /** Fin de la scène, ou coupée par une commande : il ne reste ni sous terre, ni derrière le ciel. */
    static void end(DraconicGuardianEntity guardian, Fight fight) {
        Scene scene = fight.scene;
        fight.scene = null;
        fight.asleep = false;
        if (!(guardian.level() instanceof ServerLevel level) || guardian.getArenaOrigin() == null) return;
        Islands.Island island = Islands.of(level, guardian.getArenaOrigin());
        island.scene = null;
        island.asleep = false;
        if (fight.awaken < Entrance.TICKS && (scene == Scene.SKY || scene == Scene.EYE)) Effect.remove(level, Effect.scene(guardian));
        Vec3 court = court(guardian);
        double up = guardian.getY() - court.y;
        if (up < 2 || up > Entrance.SKY - 10) guardian.setPos(court.x, court.y + 26, court.z);
    }

    // =====================================================================
    // Déroulement
    // =====================================================================

    private static void put(DraconicGuardianEntity guardian, Fight fight, Vec3 at) {
        guardian.setPos(at);
        guardian.setDeltaMovement(Vec3.ZERO);
        guardian.setYRot(fight.holdYaw);
    }

    /** Celui qu'il regarde : le plus proche, même en créatif. */
    private static ServerPlayer prey(ServerLevel level, DraconicGuardianEntity guardian) {
        Vec3 court = court(guardian);
        ServerPlayer best = null;
        double least = 200 * 200;
        for (ServerPlayer p : level.players()) {
            double d = p.position().distanceToSqr(court);
            if (!p.isAlive() || p.isSpectator() || d >= least) continue;
            least = d;
            best = p;
        }
        return best;
    }

    private static void face(Fight fight, Vec3 from, ServerPlayer prey, double radians) {
        if (prey == null) return;
        fight.holdYaw = Mth.approachDegrees(fight.holdYaw, (float) Math.toDegrees(Math.atan2(prey.getX() - from.x, -(prey.getZ() - from.z))), (float) Math.toDegrees(radians));
    }

    /** Sommet de la tour i, là où luit son cristal. */
    private static Vec3 tower(Vec3 court, int i) {
        double turn = (i % CRYSTALS) * 0.45;
        return court.add((int) (Math.sin(turn) * 90), 27.2, (int) (Math.cos(turn) * 90));
    }

    static void tick(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (FightController.phaseType(guardian) != PhaseType.HOVER) guardian.getPhaseManager().setPhase(PhaseType.HOVER);
        Vec3 court = court(guardian);
        if (fight.asleep) {
            asleep(level, guardian, fight, court);
            return;
        }
        int t = ++fight.awaken, last = fight.scene == Scene.SLEEPER ? Entrance.LEAP + Entrance.WIND + Entrance.FLY + 2 : Entrance.TICKS;
        if (t > last) {
            FightController.releaseHold(guardian, fight);
            return;
        }
        ServerPlayer prey = prey(level, guardian);
        switch (fight.scene) {
            case FORGED -> forged(level, guardian, fight, court, prey, t);
            case SLEEPER -> sleeper(level, guardian, fight, court, prey, t);
            case SKY -> sky(level, guardian, fight, court, prey, t);
            case EYE -> eye(level, guardian, fight, court, prey, t);
        }
    }

    /** Il s'assemble au milieu du vide, un morceau par cristal ; avec le dernier, tout s'arrête... et il s'ouvre en hurlant. */
    private static void forged(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Vec3 court, ServerPlayer prey, int t) {
        if (t < HUSH) fight.holdYaw = Mth.wrapDegrees(fight.holdYaw + (float) Math.toDegrees(0.0075 * Math.min(1, (HUSH - t) / 40.0)));
        else face(fight, court, prey, 0.045);
        put(guardian, fight, Entrance.place(Gesture.FORGE, t, court, 0));
        Vec3 here = guardian.position();
        if (t == 4) {
            Effect.ring(level, court, 0, 40, 1, Effect.VIOLET, 30);
            sound(level, court.add(0, 24, 0), SoundEvents.BEACON_AMBIENT, 10, 0.5F);
        }
        if (t == 10) Effect.column(level, Effect.nextId(), court, 1.5, 4, 120, Effect.VIOLET, 60);
        if (t == 20) Effect.ball(level, guardian, 0.8, CORE, true, Effect.VIOLET, Effect.MAGENTA, OPEN - 20);
        if (t == 28) Effect.blast(level, here.add(0, 1, 0), 4, Effect.MAGENTA, 12);
        Vec3[] place = null;
        for (int i = 0; i < CRYSTALS; i++) {
            int on = Mth.floor(GuardianMotion.gift(i, Entrance.TICKS)), go = on - Entrance.PIECE, color = i % 2 == 1 ? Effect.MAGENTA : Effect.VIOLET;
            Vec3 a = tower(court, i);
            if (t == go - 14) {
                Effect.column(level, Effect.nextId(), a, 2.4, 0.6, 40, color, 60);
                Signs.play(level, Config.BEACON_SIGN, a, 8F, 0.5F + 0.9F * i / 13);
            }
            if (t == go) {
                Effect.blast(level, a, 6, Effect.MAGENTA, 12);
                Effect.sight(level, Effect.nextId(), a, here.add(0, 2, 0), null, guardian, 0.12, 0.12, Effect.VIOLET, OPEN - 8 - go);
                Signs.play(level, Config.RIFT_SIGN, a, 8F, 0.7F + 0.6F * i / 13);
            }
            if (t == on) {
                if (place == null) {
                    org.joml.Vector3f[] p = GuardianHitboxes.pieces(guardian, 1);
                    place = new Vec3[p.length];
                    for (int k = 0; k < p.length; k++) place[k] = here.add(new Vec3(p[k]));
                }
                Effect.blast(level, place[i], 4 + 0.25 * i, color, 11);
                if (i % 3 == 2) Effect.ring(level, court, 0, 26 + 2 * i, 1, Effect.VIOLET, 20);
                sound(level, place[i], SoundEvents.ANVIL_LAND, 5, 0.5F);
                Signs.play(level, Config.BEACON_SIGN, here, 7F, 0.5F + 1.1F * i / 13);
            }
        }
        guardian.setShieldPower((float) DEConfig.guardianShield * (t >= OPEN ? 1 : Math.min(0.99F, GuardianMotion.given(t, Entrance.TICKS))));
        if (t == HUSH - 6) Effect.siphon(level, guardian, court, 58, true, Effect.VIOLET, OPEN - HUSH + 6);
        if (t == HUSH) Effect.ring(level, court, 60, 2, 1.2, Effect.VIOLET, OPEN - HUSH);
        if (t >= HUSH && t < OPEN && (t - HUSH) % 11 == 0) Signs.play(level, Config.RIFT_SIGN, here, 12F, 0.5F + 0.02F * (t - HUSH));
        if (t == HUSH) Surge.warn(level, court, BLAST, OPEN - HUSH);
        if (t == OPEN) burst(level, guardian, court, Entrance.heart(guardian, 1));
        if (t == 506 || t == 528) Effect.ring(level, court, 4, 62, 1.4, Effect.MAGENTA, 30);
    }

    /** Il s'ouvre d'un coup, l'énergie balaie la cour, et il hurle. */
    private static void burst(ServerLevel level, DraconicGuardianEntity guardian, Vec3 court, Vec3 heart) {
        Effect.flare(level, guardian, 34, Effect.VIOLET, 46);
        Effect.blast(level, heart, 17, Effect.MAGENTA, 18);
        Effect.ring(level, court, 0, 62, 2, Effect.VIOLET, 34);
        Effect.column(level, Effect.nextId(), court, 18, 2, 170, Effect.MAGENTA, 60);
        Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, heart, 14F, 0.5F);
        Signs.play(level, Config.DIVE_SIGN, heart, 16F, 0.6F);
        Surge.strike(level, guardian, court, BLAST, 1, 60);
    }

    private static void asleep(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Vec3 court) {
        fight.awaken++;
        put(guardian, fight, Entrance.place(Gesture.SLUMBER, 0, court, fight.heading));
        guardian.setShieldPower(0);
        snore(level, guardian, GuardianMotion.elapsed(guardian));
        if (!fight.renewed) {
            fight.renewed = renew(level, guardian);
            return;
        }
        boolean near = fight.roused;
        for (ServerPlayer p : level.players()) near |= p.isAlive() && !p.isSpectator() && Math.hypot(p.getX() - court.x, p.getZ() - court.z) < WAKE && Math.abs(p.getY() - court.y) < 70;
        if (!near) return;
        float skip = (float) (GuardianMotion.elapsed(guardian) % BREATH);
        Islands.Island island = Islands.of(level, guardian.getArenaOrigin());
        island.asleep = false;
        island.scene = Scene.SLEEPER;
        fight.asleep = false;
        // Un coup le réveille d'un bond ; sinon, il se croit encore tranquille un moment.
        if (fight.roused) skip += (float) (Math.ceil((226 - skip) / BREATH) * BREATH);
        fight.awaken = Math.round(skip);
        play(level, guardian, fight, Scene.SLEEPER, fight.heading, prey(level, guardian), skip);
    }

    /** Tout ce que le combat d'avant avait changé est remis à neuf, une fois que toute l'île est là. */
    private static boolean renew(ServerLevel level, DraconicGuardianEntity guardian) {
        GuardianFightManager manager = guardian.getFightManager();
        if (!FightController.towersLoaded(level, manager)) return false;
        BlockPos origin = guardian.getArenaOrigin();
        Arena.restore(level, origin);
        FightController.restoreCrystals(level, manager);
        AABB all = new AABB(origin).inflate(Respawn.MAX_DISTANCE);
        level.getEntitiesOfClass(GuardianWither.class, all).forEach(Entity::discard);
        level.getEntitiesOfClass(GuardianProjectileEntity.class, all).forEach(Entity::discard);
        return true;
    }

    /** Son souffle, à chaque expiration. */
    private static void snore(ServerLevel level, DraconicGuardianEntity guardian, float t) {
        if (Math.sin(t * 0.085) < 0.2 || (int) t % 3 != 0) return;
        Vec3 mouth = guardian.position().add(new Vec3(GuardianHitboxes.muzzle(guardian, 1)));
        dust(level, ParticleTypes.REVERSE_PORTAL, mouth, 2, 0.4, 0.03);
        if ((int) (t / BREATH) != (int) ((t - 3) / BREATH)) sound(level, mouth, SoundEvents.FOX_SLEEP, 2, 0.5F);
    }

    /** Il entrouvre un oeil, se rendort ; les cristaux s'allument, il se lève, s'étire, s'ébroue, hurle et bondit. */
    private static void sleeper(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Vec3 court, ServerPlayer prey, int t) {
        Vec3 bed = Entrance.place(Gesture.SLUMBER, 0, court, 0), floor = new Vec3(bed.x, court.y, bed.z);
        int leap = Entrance.LEAP, wind = Entrance.WIND;
        if (t > 320 && t < leap + wind + 20) face(fight, bed, prey, 0.02);
        double k = Mth.clamp((double) (t - leap - wind) / Entrance.FLY, 0, 1), e = Entrance.soft(k);
        put(guardian, fight, k <= 0 ? bed : new Vec3(Mth.lerp(e, bed.x, court.x), court.y + Mth.lerp(1 - Math.pow(1 - k, 2.2), Entrance.FOOT, 26) + 30 * k * (1 - k) * (1 - k), Mth.lerp(e, bed.z, court.z)));
        if (t < 250) snore(level, guardian, GuardianMotion.elapsed(guardian));
        int lit = 0;
        for (int i = 0; i < CRYSTALS; i++) {
            int on = (int) (236 + 230 * (1 - Math.pow(1 - i / 13.0, 1.35)));
            if (t >= on) lit++;
            if (t == on) crystal(level, guardian, tower(court, i), i, leap - on);
        }
        guardian.setShieldPower((float) DEConfig.guardianShield * lit / CRYSTALS);
        if (t == 128) sound(level, bed, SoundEvents.WARDEN_AGITATED, 4, 0.5F);
        if (t == 332 || t == 398) {
            Effect.cracks(level, floor, t == 332 ? 9 : 10, Effect.VIOLET, t == 332 ? 90 : 70);
            sound(level, floor, SoundEvents.RAVAGER_STEP, 8, 0.5F);
        }
        if (t == 334) Effect.ring(level, floor, 2, 24, 1, Effect.VIOLET, 22);
        if (t == 376) sound(level, bed, SoundEvents.RAVAGER_AMBIENT, 6, 0.5F);
        if (t >= 442 && t < 486) {
            dust(level, ParticleTypes.LARGE_SMOKE, bed.add(0, 1, 0), 6, 4, 0.08);
            if (t % 6 == 0) sound(level, bed, SoundEvents.WOLF_SHAKE, 5, 0.5F);
        }
        if (t == 492) {
            Effect.blast(level, bed.add(0, 9, 0), 12, Effect.MAGENTA, 16);
            Effect.flare(level, guardian, 30, Effect.VIOLET, 40);
            Signs.play(level, Config.DIVE_SIGN, bed, 16F, 0.6F);
            shove(level, bed, 11, 1.1);
            Surge.strike(level, guardian, floor, 26, 0.6, 14);
        }
        if (t == 456) Surge.warn(level, floor, 26, 36);
        if (t == leap + wind - 26) Surge.warn(level, floor, 24, 26);
        if (t == 492 || t == 508 || t == 524) Effect.ring(level, court, 4, 62, 1.4, t == 492 ? Effect.MAGENTA : Effect.VIOLET, 30);
        if (t == leap) MotionPacket.play(guardian, Gesture.ASCEND, wind + Entrance.FLY + 30, null, null, wind, Entrance.FLY);
        if (t == leap + wind) {
            GuardianMotion.stand(guardian, 0);
            MotionPacket.play(guardian, Gesture.ASCEND, wind + Entrance.FLY + 30, null, null, wind, Entrance.FLY, wind);
            Effect.cracks(level, floor, 14, Effect.VIOLET, 110);
            Effect.blast(level, floor.add(0, 0.6, 0), 10, Effect.MAGENTA, 14);
            Effect.ring(level, floor, 1, 34, 1.4, Effect.VIOLET, 24);
            Effect.column(level, Effect.nextId(), floor, 8, 1, 110, Effect.VIOLET, 40);
            Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, floor, 12F, 0.6F);
            shove(level, bed, 9, 0.8);
            Surge.strike(level, guardian, floor, 24, 1, 14);
        }
    }

    /** Un cristal s'allume et tend un fil d'énergie jusqu'à lui. */
    private static void crystal(ServerLevel level, DraconicGuardianEntity guardian, Vec3 at, int i, int ticks) {
        Effect.column(level, Effect.nextId(), at, 2, 0.7, 40, Effect.VIOLET, 90);
        Effect.blast(level, at, 6, Effect.MAGENTA, 11);
        if (ticks > 0) Effect.sight(level, Effect.nextId(), at, guardian.position().add(0, 3, 0), null, guardian, 0.14, 0.14, Effect.VIOLET, ticks);
        Signs.play(level, Config.BEACON_SIGN, at, 8F, 0.5F + 1.1F * i / 13);
    }

    /** Les cristaux fendent le ciel, on cogne derrière, un oeil géant cherche ; puis il passe la tête, disparaît, et revient en furie à travers tout. */
    private static void sky(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Vec3 court, ServerPlayer prey, int t) {
        Vec3 top = court.add(0, Entrance.SKY, 0);
        if (t == 1) Effect.show(level, sky(guardian, fight));
        if (t > 520) face(fight, court, prey, 0.02);
        put(guardian, fight, Entrance.place(Gesture.BREACH, t, court, fight.heading));
        for (int k = 0; k < CRYSTALS; k++) {
            int hit = (int) Math.round(Fx.skyHit(k));
            Vec3 a = tower(court, k * 5);
            if (t == hit - 16) Effect.column(level, Effect.nextId(), a, 2.4, 0.8, 16, Effect.VIOLET, 46);
            if (t == hit - 12) {
                Effect.blast(level, a, 6, Effect.MAGENTA, 12);
                Signs.play(level, Config.BEACON_SIGN, a, 8F, 0.6F + 0.8F * k / 13);
            }
            if (t == hit) {
                double r = Fx.skyHitR(k), f = k * 2.39996;
                Vec3 p = top.add(Math.cos(f) * r, -r * r / 220, Math.sin(f) * r);
                Effect.blast(level, p, 5, Effect.MAGENTA, 12);
                sound(level, p, SoundEvents.GLASS_BREAK, 9, 0.5F + 0.03F * k);
            }
            if (t == 532 + k) {
                Effect.blast(level, a, 5, Effect.MAGENTA, 10);
                if (k % 2 == 0) sound(level, top, SoundEvents.AMETHYST_BLOCK_CHIME, 9, 0.6F + 0.06F * k);
            }
        }
        for (int i = 0; i < 3; i++) {
            int knock = (int) (i == 0 ? Fx.KNOCK1 : i == 1 ? Fx.KNOCK2 : Fx.KNOCK3);
            if (t == knock) {
                Effect.blast(level, top.subtract(0, 1, 0), 5 + 2 * i, Effect.MAGENTA, 10);
                Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, top, 14F + i, 0.45F);
                sound(level, top, SoundEvents.GLASS_BREAK, 12, 0.5F);
            }
            if (t == knock + 4) Effect.ring(level, court, 1, 24 + 7 * i, 0.9 + 0.25 * i, Effect.VIOLET, 20 + 3 * i);
        }
        if (t == (int) Fx.PEEP + 4) sound(level, top, SoundEvents.END_PORTAL_SPAWN, 6, 0.5F);
        for (int side = 0; side < 2; side++) { // chaque griffe qui se referme fait sauter le verre
            int grab = side == 0 ? 340 : 354;
            double g = fight.heading - Math.PI / 2 + (side == 0 ? 2.52 : -2.52), r = Fx.skyRim(g) + 0.4;
            Vec3 q = top.add(Math.cos(g) * r, -1, Math.sin(g) * r);
            if (t == grab) {
                Effect.blast(level, q, 4, Effect.MAGENTA, 10);
                sound(level, q, SoundEvents.GLASS_BREAK, 10, 0.7F);
            }
            if (t >= grab && t < grab + 4) dust(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PURPLE_STAINED_GLASS.defaultBlockState()), q.subtract(0, 0.4, 0), 16, 0.5, 0.2);
            if (t == grab + 3) Effect.ring(level, court, 1, 14, 0.7, Effect.VIOLET, 16);
            if (t >= 418 && t < 426) dust(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MAGENTA_STAINED_GLASS.defaultBlockState()), q.subtract(0, 0.4, 0), 6, 0.6, 0.15);
        }
        if (t == 368) sound(level, top, SoundEvents.WARDEN_SNIFF, 8, 0.5F);
        if (t == 404) sound(level, top, SoundEvents.WARDEN_ANGRY, 9, 0.6F);
        if (t == 420) sound(level, top, SoundEvents.GRINDSTONE_USE, 9, 0.5F);
        guardian.setShieldPower((float) (DEConfig.guardianShield * Mth.clamp((t - 480) / 100.0, 0, 1)));
        if (t == 470) {
            Effect.flare(level, guardian, 22, Effect.MAGENTA, 20);
            for (int i = 0; i < 3; i++) sound(level, top, SoundEvents.GLASS_BREAK, 16, 0.5F + 0.15F * i);
            Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, top, 16F, 0.5F);
        }
        if (t == 471) Effect.blast(level, top.subtract(0, 2, 0), 13, Effect.MAGENTA, 12);
        if (t == 472) Effect.column(level, Effect.nextId(), court, 9, 2, Entrance.SKY, Effect.MAGENTA, 40);
        if (t == 476) Effect.ring(level, court, 2, 58, 1.6, Effect.VIOLET, 30);
        if (t == 500) {
            Effect.ring(level, court, 2, 62, 2.2, Effect.MAGENTA, 28);
            Effect.cracks(level, court, 18, Effect.VIOLET, 96);
            Effect.blast(level, court.add(0, 0.8, 0), 13, Effect.MAGENTA, 14);
            dust(level, ParticleTypes.LARGE_SMOKE, court.add(0, 1.2, 0), 60, 6, 0.3);
            Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, court, 14F, 0.6F);
            shove(level, court, 14, 0.9);
            Surge.strike(level, guardian, court, 36, 1, 24);
        }
        if (t == 464) Surge.warn(level, court, 36, 36);
        if (t == 506) Effect.ring(level, court, 2, 50, 1.2, Effect.VIOLET, 28);
        if (t == 512) Signs.play(level, Config.DIVE_SIGN, guardian.position(), 16F, 0.6F);
        for (int i = 0; i < 5; i++) if (t == 516 + 11 * i) Effect.ring(level, court, 4, 62, 1.6 - 0.12 * i, i % 2 == 1 ? Effect.VIOLET : Effect.MAGENTA, 26);
        if (t == 594) {
            Effect.blast(level, top.subtract(0, 1, 0), 10, Effect.VIOLET, 14);
            sound(level, top, SoundEvents.AMETHYST_BLOCK_RESONATE, 9, 0.6F);
        }
        if (t == 596) Effect.ring(level, court, 40, 1, 1, Effect.VIOLET, 14);
    }

    /** L'oeil s'ouvre sur un portail ; une griffe, l'autre, la tête ; il se hisse, déploie ses ailes et décolle, et l'oeil se referme. */
    private static void eye(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Vec3 court, ServerPlayer prey, int t) {
        if (t == 1) {
            Effect.show(level, Effect.abyss(guardian, court, 1));
            Effect.ring(level, court, 30, 3, 1, Effect.VIOLET, 40);
            sound(level, court, SoundEvents.WARDEN_HEARTBEAT, 8, 0.5F);
        }
        if (t < 500) keepOff(level, court, t);
        if (t > 470) face(fight, court, prey, 0.03);
        put(guardian, fight, Entrance.place(Gesture.HATCH, t, pit(court, fight.heading), fight.heading));
        if (t == 2) Effect.cracks(level, court, 12, Effect.VIOLET, 20);
        if ((t >= 10 && t < 84 || t >= 458 && t < 502) && t % 5 == 0) sound(level, court, SoundEvents.GRINDSTONE_USE, 7, 0.5F + 0.002F * (t % 100));
        if (t == 80) sound(level, court, SoundEvents.END_PORTAL_SPAWN, 6, 0.6F);
        if (t >= 30 && t < 430 && t % 4 == 0) dust(level, ParticleTypes.REVERSE_PORTAL, court.add(0, 0.2, 0), 10, 4.6, 0.05);
        for (int side = 0; side < 2; side++) {
            int slam = side == 0 ? 98 : 142;
            if (t != slam && t != slam - 14) continue;
            Vec3 q = claw(pit(court, fight.heading), fight.heading, side);
            if (t == slam - 14) {
                Surge.warn(level, q, 6, 14);
                continue;
            }
            Surge.strike(level, guardian, q, 6, 0.6, 5);
            Effect.cracks(level, q, 3.4, Effect.MAGENTA, 150);
            Effect.blast(level, q.add(0, 0.6, 0), 6, Effect.MAGENTA, 12);
            Effect.ring(level, q, 1, 18, 1, Effect.MAGENTA, 20);
            dust(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OBSIDIAN.defaultBlockState()), q.add(0, 0.5, 0), 40, 1.5, 0.3);
            Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, q, 10F, 0.75F);
        }
        int lit = 0;
        for (int i = 0; i < CRYSTALS; i++) {
            int on = (int) (250 + 250 * (1 - Math.pow(1 - i / 13.0, 1.35)));
            if (t >= on) lit++;
            if (t == on) crystal(level, guardian, tower(court, i), i, 526 - on);
        }
        guardian.setShieldPower((float) DEConfig.guardianShield * lit / CRYSTALS);
        if (t == 238) Signs.play(level, Config.DIVE_SIGN, court.add(0, 3, 0), 14F, 0.6F);
        if (t == 238 || t == 256) Effect.ring(level, court, 4, 52, 1.2, Effect.VIOLET, 30);
        if (t == 330) Effect.ring(level, court, 6, 34, 0.8, Effect.VIOLET, 22);
        if (t == 380) Effect.ring(level, court, 6, 46, 1.2, Effect.VIOLET, 24);
        if (t == 426) {
            Effect.blast(level, court.add(0, 1, 0), 14, Effect.MAGENTA, 16);
            Effect.ring(level, court, 2, 58, 1.8, Effect.MAGENTA, 24);
            Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, court, 13F, 0.6F);
            shove(level, court, 22, 0.9);
            Surge.strike(level, guardian, court, 26, 0.7, 24);
        }
        if (t == 392) Surge.warn(level, court, 26, 34);
        if (t == 494) Surge.warn(level, court, BLAST, 28);
        if (t == 432) Effect.ring(level, court, 4, 60, 1.2, Effect.VIOLET, 26);
        if (t == 447) Effect.ring(level, court, 4, 50, 1, Effect.VIOLET, 26);
        if (t == 462) Effect.ring(level, court, 4, 44, 0.8, Effect.VIOLET, 26);
        if (t == 494) Effect.ring(level, court, 60, 2, 1.2, Effect.VIOLET, 28);
        if (t >= 494 && t < 522 && (t - 494) % 9 == 0) Signs.play(level, Config.RIFT_SIGN, guardian.position(), 12F, 0.5F + 0.02F * (t - 494));
        if (t == 522) burst(level, guardian, court, Entrance.heart(guardian, 1));
        if (t == 544) Effect.ring(level, court, 4, 62, 1.4, Effect.MAGENTA, 30);
    }

    // =====================================================================
    // Joueurs, sons, poussière
    // =====================================================================

    /** Les dalles s'en vont : ceux qui sont dessus sont poussés dehors, doucement d'abord, puis pour de bon. */
    private static void keepOff(ServerLevel level, Vec3 court, int t) {
        for (ServerPlayer p : level.players()) {
            Vec3 out = p.position().subtract(court).multiply(1, 0, 1);
            double d = out.length(), up = p.getY() - court.y;
            if (d >= EDGE || up < -4 || up > 6 || p.isSpectator() || !p.isAlive()) continue;
            Vec3 way = d < 0.2 ? new Vec3(0, 0, 1) : out.scale(1 / d);
            if (t < 12 || t > 80 && d > EDGE - 2) {
                if (t % 3 == 0) Impulse.send(p, way.scale(0.4).add(0, p.onGround() ? 0.12 : 0, 0));
            } else if (d < EDGE - 1.5 || up < -0.5) { // il ne bouge pas, ou il s'est jeté dedans
                Vec3 to = court.add(way.scale(EDGE + 0.5));
                p.teleportTo(to.x, FightController.floor(level, to.x, to.z, court.y) + 0.05, to.z);
                Impulse.send(p, way.scale(0.5));
            }
        }
    }

    /** Le souffle repousse ceux qui sont tout près ; les dégâts, eux, viennent de Surge. */
    private static void shove(ServerLevel level, Vec3 from, double radius, double force) {
        for (ServerPlayer p : level.players()) {
            Vec3 out = p.position().subtract(from).multiply(1, 0, 1);
            double d = out.length();
            if (d > radius || Math.abs(p.getY() - from.y) > 14 || p.isSpectator() || !p.isAlive()) continue;
            Impulse.send(p, (d < 0.2 ? new Vec3(1, 0, 0) : out.scale(1 / d)).scale(force * (1.2 - d / radius)).add(0, 0.35, 0));
            FightController.softLanding(p, 60);
        }
    }

    private static void sound(ServerLevel level, Vec3 at, Object sound, float volume, float pitch) {
        SoundEvent s = sound instanceof net.minecraft.core.Holder<?> h ? (SoundEvent) h.value() : (SoundEvent) sound;
        level.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch);
    }

    private static void dust(ServerLevel level, ParticleOptions what, Vec3 at, int count, double spread, double speed) {
        for (ServerPlayer p : List.copyOf(level.players())) if (p.position().distanceToSqr(at) < 160 * 160) level.sendParticles(p, what, true, at.x, at.y, at.z, count, spread, spread * 0.4, spread, speed);
    }
}
