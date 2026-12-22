package com.chaosrework;

import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.GuardianProjectileEntity;
import com.brandon3055.draconicevolution.entity.guardian.GuardianWither;
import com.brandon3055.draconicevolution.entity.guardian.control.PhaseType;
import com.brandon3055.draconicevolution.init.DEDamage;
import com.chaosrework.Fight.GroundAttack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Attaques ajoutées entre celles de DE, avec un tirage pour la phase cristaux et un autre pour la phase finale.
 * Seuls le piqué et le balayage mobilisent le Gardien ; pendant les autres, il continue à voler et à attaquer.
 */
public final class SpecialAttacks {
    public enum Kind { meteors, dive, rift, sweep, withers, lock_laser, arcs, nova, volley }

    private enum Step { RISE, MARK, DIVE, WAVE, TELEGRAPH, ACTIVE, TRACK, LOCK, FIRE }

    /** Le tir verrouillé dépasse le joueur visé de cette distance, et reste affiché ce temps-là. */
    private static final double LOCK_OVERSHOOT = 15;
    private static final int LOCK_FIRE_TICKS = 8;
    /** Demi-épaisseur des murs du réseau. */
    private static final double ARC_HALF_WIDTH = 0.7;
    /** Salve du Gardien rabaissé : durée, intervalle entre deux boules de feu (ticks) et dispersion. */
    private static final int VOLLEY_TICKS = 40, VOLLEY_INTERVAL = 4;
    private static final double VOLLEY_SPREAD = 3;
    /** Accélération et vitesse maximale du plongeon (blocs par tick). */
    private static final double DIVE_ACCELERATION = 0.25, DIVE_MAX_SPEED = 3.5;
    /** Décalage horizontal du point de départ du piqué, pour un plongeon en diagonale. */
    private static final double DIVE_OFFSET = 18;
    /** Hauteur du Gardien au-dessus du cristal du chaos pendant le balayage. */
    private static final double SWEEP_PERCH = 12;
    /** Le rayon commence à cette distance du centre et s'arrête sur une paroi plus haute que cette marche. */
    private static final double SWEEP_START = 3, SWEEP_WALL = 3;
    private static final double SWEEP_HALF_WIDTH = 0.6;
    /** Temps minimal entre deux coups d'un rayon ou d'un mur sur un même joueur. */
    private static final int HIT_COOLDOWN = 15;
    /** Hauteur et durée de la traînée d'un météore. */
    private static final int METEOR_FALL_TICKS = 12;
    private static final double METEOR_FALL_SPEED = 2.5;
    /** Au-dessus de cette hauteur, un joueur est considéré en vol. */
    private static final double AIRBORNE = 3;

    private SpecialAttacks() {}

    /** Attaque en cours. Non sauvegardée : après un redémarrage, le Gardien reprend son comportement de base. */
    public static final class State {
        final Kind kind;
        /** Nombre de joueurs au lancement : les tailles et dégâts annoncés ne changent pas en cours d'attaque. */
        final int players;
        /** Rayon ou faille en plus, lancé avec une autre attaque : ne compte pas dans le maximum simultané. */
        boolean companion;
        boolean done;
        UUID target;
        Step step;
        int shots;
        int effect;
        final List<Vec3[]> walls = new ArrayList<>();
        final List<Wave> waves = new ArrayList<>();
        int ticks;
        Vec3 center = Vec3.ZERO;
        Vec3 from = Vec3.ZERO;
        double speed;
        double angle;
        int direction = 1;
        boolean cuttingFlight;
        final List<Strike> strikes = new ArrayList<>();
        final Set<UUID> hit = new HashSet<>();
        final Map<UUID, Integer> lastHit = new HashMap<>();

        State(Kind kind, UUID target, Step step, int players) {
            this.kind = kind;
            this.players = players;
            this.target = target;
            this.step = step;
        }

        boolean holdsGuardian() {
            return kind == Kind.dive || kind == Kind.sweep;
        }

        @Override
        public String toString() {
            return kind + " (" + step + ")";
        }
    }

    /** Onde au sol partie d'un cristal en surcharge : elle touche une fois chaque joueur qui ne saute pas. */
    private record Wave(Vec3 center, Set<UUID> hit) {}

    /** Un météore annoncé : cercle au sol, et à hauteur du joueur s'il vole (top = plus haut point touché). */
    private static final class Strike {
        final double x, z, ground, top;
        int ticks;

        Strike(double x, double z, double ground, double top, int ticks) {
            this.x = x;
            this.z = z;
            this.ground = ground;
            this.top = top;
            this.ticks = ticks;
        }
    }

    // =====================================================================
    // Déroulement
    // =====================================================================

    static void tick(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        try {
            // Copie : une attaque peut en terminer une autre en libérant le Gardien.
            for (State s : List.copyOf(fight.specials)) {
                if (!s.done) advance(level, guardian, fight, s);
            }
        } catch (RuntimeException e) {
            stopAll(guardian, fight);
            throw e;
        }
        fight.specials.removeIf(s -> s.done);
        if (!(fight.finalPhase ? Config.FINAL_ATTACKS : Config.CRYSTAL_EVENTS).get()) return;
        int slots = slots(fight);
        if (active(fight) >= slots || fight.hold == Fight.Hold.STUNNED) return;
        // Rabaissé, ses attaques au sol suffisent, sauf si le nombre de joueurs permet d'en superposer.
        if (fight.hold == Fight.Hold.LOWERED && (slots < 2 || !fight.pinDone || fight.pinTicks > 0 || fight.holdTicks <= 0)) return;
        // Phase cristaux : l'attaque multi-étapes et le laser des balises passent avant.
        if (!fight.finalPhase && (fight.multistagePending || fight.multistageRunning || fight.beaconLaserPending || fight.beaconLaserActive)) return;
        if (fight.specialGap < 0) {
            double a = (fight.finalPhase ? Config.FINAL_GAP_MIN : Config.CRYSTAL_GAP_MIN).at(fight.livePlayers);
            double b = (fight.finalPhase ? Config.FINAL_GAP_MAX : Config.CRYSTAL_GAP_MAX).at(fight.livePlayers);
            fight.specialGap = FightController.seconds(Math.min(a, b) + FightController.RANDOM.nextDouble() * Math.abs(b - a));
        }
        if (fight.specialGap > 0) {
            fight.specialGap--;
            return;
        }
        if (FightController.usingLaser(guardian)) return;
        List<ServerPlayer> players = FightController.arenaPlayers(level, guardian);
        if (players.isEmpty()) return;
        Map<Kind, Integer> options = fight.finalPhase ? finalWeights() : crystalWeights();
        // Celles-ci mobilisent le Gardien : pas au milieu d'une attaque de DE. Les autres s'ajoutent à ce qu'il fait.
        if (!FightController.isFree(guardian, fight)) options.keySet().removeAll(List.of(Kind.dive, Kind.sweep));
        Map<Kind, Integer> fresh = new EnumMap<>(Kind.class);
        fresh.putAll(options);
        fight.specials.forEach(s -> fresh.remove(s.kind));
        if (fresh.size() > 1) fresh.remove(fight.lastSpecial);
        if (startOne(level, guardian, fight, fresh, players)) return;
        // Toutes les autres tournent déjà : à très nombreux, celles qui se cumulent bien sont lancées en double.
        if (slots > 1) {
            options.keySet().retainAll(STACKABLE);
            if (startOne(level, guardian, fight, options, players)) return;
        }
        fight.specialGap = 20;
    }

    private static final Set<Kind> STACKABLE = Set.of(Kind.meteors, Kind.lock_laser, Kind.rift, Kind.arcs, Kind.nova);

    private static boolean startOne(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Map<Kind, Integer> options, List<ServerPlayer> players) {
        while (!options.isEmpty()) {
            Kind kind = pick(options);
            if (start(level, guardian, fight, kind, pickTarget(level, fight, players))) return true;
            options.remove(kind);
        }
        return false;
    }

    /** Attaques ajoutées possibles en même temps, selon le nombre de joueurs. */
    static int slots(Fight fight) {
        return Math.max(1, (fight.finalPhase ? Config.FINAL_SIMULTANEOUS : Config.CRYSTAL_SIMULTANEOUS).count(fight.livePlayers));
    }

    /** Attaques ajoutées en cours, attaque au sol comprise. */
    static int active(Fight fight) {
        return (int) fight.specials.stream().filter(s -> !s.done && !s.companion).count() + (fight.attack != null ? 1 : 0);
    }

    /** Le joueur marqué s'il n'est pas déjà visé, sinon un joueur que personne ne vise, sinon n'importe lequel. */
    private static ServerPlayer pickTarget(ServerLevel level, Fight fight, List<ServerPlayer> players) {
        Set<UUID> aimed = new HashSet<>();
        fight.specials.forEach(s -> { if (!s.done) aimed.add(s.target); });
        ServerPlayer marked = FightController.player(level, fight.target);
        if (marked != null && players.contains(marked) && !aimed.contains(marked.getUUID())) return marked;
        List<ServerPlayer> free = players.stream().filter(p -> !aimed.contains(p.getUUID())).toList();
        List<ServerPlayer> from = free.isEmpty() ? players : free;
        return from.get(FightController.RANDOM.nextInt(from.size()));
    }

    private static Map<Kind, Integer> finalWeights() {
        Map<Kind, Integer> map = new EnumMap<>(Kind.class);
        map.put(Kind.meteors, Config.METEOR_WEIGHT.get());
        map.put(Kind.dive, Config.DIVE_WEIGHT.get());
        map.put(Kind.rift, Config.RIFT_WEIGHT.get());
        map.put(Kind.sweep, Config.SWEEP_WEIGHT.get());
        map.put(Kind.withers, Config.SQUAD_WEIGHT.get());
        map.put(Kind.lock_laser, Config.LOCK_WEIGHT.get());
        map.values().removeIf(w -> w <= 0);
        return map;
    }

    private static Map<Kind, Integer> crystalWeights() {
        Map<Kind, Integer> map = new EnumMap<>(Kind.class);
        map.put(Kind.arcs, Config.CRYSTAL_ARCS_WEIGHT.get());
        map.put(Kind.nova, Config.CRYSTAL_NOVA_WEIGHT.get());
        map.put(Kind.lock_laser, Config.CRYSTAL_LOCK_WEIGHT.get());
        map.put(Kind.meteors, Config.CRYSTAL_METEOR_WEIGHT.get());
        map.put(Kind.rift, Config.CRYSTAL_RIFT_WEIGHT.get());
        map.values().removeIf(w -> w <= 0);
        return map;
    }

    /** Lance une attaque depuis le rabaissement, sans tirage. */
    static void startNow(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Kind kind, ServerPlayer target) {
        start(level, guardian, fight, kind, target);
    }

    private static Kind pick(Map<Kind, Integer> options) {
        int roll = FightController.RANDOM.nextInt(options.values().stream().mapToInt(Integer::intValue).sum());
        for (Map.Entry<Kind, Integer> e : options.entrySet()) {
            roll -= e.getValue();
            if (roll < 0) return e.getKey();
        }
        throw new IllegalStateException();
    }

    /** Commande de test : interrompt ce que fait le Gardien. Faux si l'attaque est impossible sur ce joueur. */
    static boolean force(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Kind kind, ServerPlayer target) {
        if (!FightController.arenaPlayers(level, guardian).contains(target)) return false;
        stopAll(guardian, fight);
        if (kind == Kind.dive || kind == Kind.sweep) FightController.releaseHold(guardian, fight);
        return start(level, guardian, fight, kind, target);
    }

    private static boolean start(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Kind kind, ServerPlayer target) {
        State s = new State(kind, target.getUUID(), Step.ACTIVE, fight.livePlayers);
        switch (kind) {
            case meteors -> {
            }
            case volley -> {
            }
            case lock_laser -> s.step = Step.TRACK;
            case arcs -> {
                s.step = Step.TELEGRAPH;
                List<Vec3> pillars = livePillars(guardian, target);
                if (pillars.size() < 2) return false;
                Vec3 hub = pillars.remove(0);
                int count = Math.min(Config.ARCS_COUNT.count(s.players), pillars.size());
                // Le voisin le plus proche ferme la fuite le long du bord, les autres murs traversent l'île au hasard.
                for (int i = 0; i < count; i++) s.walls.add(new Vec3[]{hub, pillars.remove(i == 0 ? 0 : FightController.RANDOM.nextInt(pillars.size()))});
                showWalls(level, s, 0.35, Effect.VIOLET, FightController.seconds(Config.ARCS_WARNING.get()));
            }
            case nova -> {
                s.step = Step.TELEGRAPH;
                List<Vec3> pillars = livePillars(guardian, target);
                if (pillars.isEmpty()) return false;
                int ticks = Math.max(1, FightController.seconds(Config.NOVA_WARNING.get()));
                for (Vec3 p : pillars.subList(0, Math.min(Config.NOVA_COUNT.count(s.players), pillars.size()))) {
                    s.waves.add(new Wave(p, new HashSet<>()));
                    Effect.column(level, Effect.nextId(), p.subtract(0, 30, 0), 1, 9, 45, Effect.RED, ticks);
                    Effect.ring(level, p, Config.NOVA_RADIUS.get(), 3, 1.2, Effect.RED, ticks);
                    Signs.play(level, Config.RIFT_SIGN, p, 6f, 0.5f);
                }
            }
            case rift -> {
                s.center = riftPoint(level, guardian, target, Config.RIFT_BLAST_RADIUS.at(s.players) * 0.7);
                openRift(level, s);
            }
            case withers -> {
                fight.withers.removeIf(id -> !(level.getEntity(id) instanceof GuardianWither w) || !w.isAlive());
                if (!fight.withers.isEmpty() || Config.MAX_ALIVE_WITHERS.count(s.players) <= 0) return false;
                FightController.spawnWithers(level, guardian, fight, target.position(), Config.SQUAD_COUNT.count(s.players));
            }
            case dive -> {
                if (!overLand(level, guardian, target)) return false;
                s.step = Step.RISE;
                Vec3 away = flat(guardian.position().subtract(target.position()));
                away = away.lengthSqr() < 1 ? new Vec3(1, 0, 0) : away.normalize();
                double ground = FightController.surface(level, target.getX(), target.getZ());
                Vec3 top = new Vec3(target.getX(), ground + Config.DIVE_HEIGHT.get(), target.getZ()).add(away.scale(DIVE_OFFSET));
                FightController.startHold(level, guardian, fight, Fight.Hold.DIVING, top, Integer.MAX_VALUE);
            }
            case sweep -> {
                s.step = Step.RISE;
                s.center = Vec3.atBottomCenterOf(guardian.getArenaOrigin());
                s.angle = FightController.RANDOM.nextDouble() * Math.PI * 2;
                s.direction = FightController.RANDOM.nextBoolean() ? 1 : -1;
                Vec3 low = FightController.lowPoint(level, guardian, s.center.x, s.center.z);
                FightController.startHold(level, guardian, fight, Fight.Hold.SWEEPING, low.add(0, SWEEP_PERCH, 0), Integer.MAX_VALUE);
            }
        }
        fight.specials.add(s);
        fight.lastSpecial = kind;
        fight.specialGap = -1;
        warn(level, guardian, kind);
        if (kind == Kind.rift || kind == Kind.lock_laser) addCompanions(level, guardian, fight, s);
        if (kind == Kind.withers) finish(guardian, fight, s);
        return true;
    }

    /** À plusieurs, le laser verrouillé vise plusieurs joueurs et la faille s'ouvre à plusieurs endroits. */
    private static void addCompanions(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State first) {
        boolean rift = first.kind == Kind.rift;
        int extra = (rift ? Config.RIFT_COUNT : Config.LOCK_TARGETS).count(first.players) - 1;
        List<ServerPlayer> others = new ArrayList<>(FightController.arenaPlayers(level, guardian));
        others.removeIf(p -> p.getUUID().equals(first.target));
        java.util.Collections.shuffle(others, new java.util.Random(FightController.RANDOM.nextLong()));
        double blast = Config.RIFT_BLAST_RADIUS.at(first.players);
        for (int i = 0; i < extra; i++) {
            ServerPlayer target = i < others.size() ? others.get(i) : FightController.player(level, first.target);
            // Deux rayons sur le même joueur se confondraient ; une faille de plus peut s'ouvrir plus loin de lui.
            if (target == null || !rift && i >= others.size()) return;
            State s = new State(first.kind, target.getUUID(), first.step, first.players);
            s.companion = true;
            if (rift) {
                for (int attempt = 0; attempt < 12 && s.center == Vec3.ZERO; attempt++) {
                    Vec3 spot = riftPoint(level, guardian, target, blast * (i < others.size() && attempt == 0 ? 0.7 : 1 + FightController.RANDOM.nextDouble() * 3));
                    // Leurs explosions ne se recouvrent pas : il reste toujours un passage entre deux failles.
                    if (fight.specials.stream().noneMatch(o -> o.kind == Kind.rift && !o.done && o.center.distanceTo(spot) < blast * 2 + 2)) s.center = spot;
                }
                if (s.center == Vec3.ZERO) continue;
                openRift(level, s);
            }
            fight.specials.add(s);
        }
    }

    private static void openRift(ServerLevel level, State s) {
        int ticks = FightController.seconds(Config.RIFT_DURATION.get());
        double blast = Config.RIFT_BLAST_RADIUS.at(s.players);
        Effect.sphere(level, s.center, 0.5, blast * 0.36, Effect.VIOLET, ticks);
        boolean grounded = Math.abs(s.center.y - FightController.floor(level, s.center.x, s.center.z, s.center.y)) < 2;
        Effect.zone(level, Effect.nextId(), s.center.subtract(0, grounded ? 1.5 : 0, 0), blast, 0, Math.PI, 0, 1, grounded, Effect.VIOLET, ticks, Effect.FLAT);
        Signs.play(level, Config.RIFT_SIGN, s.center, 5f, 0.6f);
    }

    private static void advance(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        s.ticks++;
        switch (s.kind) {
            case meteors -> tickMeteors(level, guardian, fight, s);
            case rift -> tickRift(level, guardian, fight, s);
            case lock_laser -> tickLockLaser(level, guardian, fight, s);
            case arcs -> tickArcs(level, guardian, fight, s);
            case nova -> tickNova(level, guardian, fight, s);
            case volley -> tickVolley(level, guardian, fight, s);
            case dive -> {
                if (fight.hold != Fight.Hold.DIVING) finish(guardian, fight, s);
                else tickDive(level, guardian, fight, s);
            }
            case sweep -> {
                if (fight.hold != Fight.Hold.SWEEPING) finish(guardian, fight, s);
                else tickSweep(level, guardian, fight, s);
            }
            case withers -> finish(guardian, fight, s);
        }
    }

    /** Fin d'une attaque : le Gardien est libéré si elle le mobilisait. */
    private static void finish(DraconicGuardianEntity guardian, Fight fight, State s) {
        s.done = true;
        if (s.step == Step.TRACK && guardian.level() instanceof ServerLevel level) Effect.remove(level, s.effect);
        if (s.holdsGuardian() && (fight.hold == Fight.Hold.DIVING || fight.hold == Fight.Hold.SWEEPING)) FightController.releaseHold(guardian, fight);
    }

    static void stopAll(DraconicGuardianEntity guardian, Fight fight) {
        for (State s : List.copyOf(fight.specials)) finish(guardian, fight, s);
        fight.specials.clear();
    }

    static boolean cutsFlight(Fight fight) {
        return fight.specials.stream().anyMatch(s -> !s.done && s.cuttingFlight);
    }

    // =====================================================================
    // Pluie du Chaos
    // =====================================================================

    private static void tickMeteors(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        int duration = FightController.seconds(Config.METEOR_DURATION.get());
        int interval = Math.max(1, FightController.seconds(Config.METEOR_INTERVAL.at(s.players)));
        double radius = Config.METEOR_RADIUS.at(s.players);
        if (s.ticks <= duration && (s.ticks - 1) % interval == 0) {
            int warning = Math.max(1, FightController.seconds(Config.METEOR_WARNING.get()));
            for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) {
                // Le premier vise le joueur lui-même, les suivants tombent autour de lui.
                double spread = s.ticks == 1 ? 0 : FightController.RANDOM.nextDouble() * (radius + 1);
                double angle = FightController.RANDOM.nextDouble() * Math.PI * 2;
                double x = p.getX() + Math.cos(angle) * spread, z = p.getZ() + Math.sin(angle) * spread;
                boolean land = FightController.solidGround(level, x, z, guardian.getArenaOrigin());
                double ground = land ? FightController.floor(level, x, z, p.getY()) : p.getY();
                Strike strike = new Strike(x, z, ground, Math.max(ground, p.getY()), warning);
                s.strikes.add(strike);
                Effect.circle(level, new Vec3(x, ground, z), radius, land, Effect.RED, warning);
                if (strike.top > ground + AIRBORNE) Effect.circle(level, new Vec3(x, strike.top, z), radius, false, Effect.RED, warning);
            }
        }
        for (Strike strike : s.strikes) {
            Vec3 ground = new Vec3(strike.x, strike.ground, strike.z);
            if (--strike.ticks > 0) {
                if (strike.ticks == METEOR_FALL_TICKS) {
                    Effect.beam(level, Effect.nextId(), ground.add(0, 60, 0), ground, null, null, 0.4, 1.6, Effect.ORANGE, METEOR_FALL_TICKS);
                }
                if (strike.ticks <= METEOR_FALL_TICKS) {
                    Signs.burst(level, Config.METEOR_SIGN, ground.add(0, strike.ticks * METEOR_FALL_SPEED, 0), 14, 0.4, 0.02);
                }
                continue;
            }
            Signs.burst(level, Config.SHOCKWAVE_SIGN, ground.add(0, 0.5, 0), 4, radius / 3, 0);
            Signs.burst(level, Config.METEOR_SIGN, ground.add(0, 0.5, 0), 25, radius / 3, 0.15);
            Effect.sphere(level, ground, 0.5, radius, Effect.ORANGE, 7);
            Signs.play(level, Config.METEOR_SIGN, ground, 2f, 1.2f);
            for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) {
                double dx = p.getX() - strike.x, dz = p.getZ() - strike.z;
                if (dx * dx + dz * dz <= radius * radius && p.getY() >= strike.ground - 1.5 && p.getY() <= strike.top + radius) {
                    hurt(level, guardian, p, Config.METEOR_DAMAGE.at(s.players));
                }
            }
        }
        s.strikes.removeIf(strike -> strike.ticks <= 0);
        if (s.ticks > duration && s.strikes.isEmpty()) finish(guardian, fight, s);
    }

    // =====================================================================
    // Piqué
    // =====================================================================

    private static void tickDive(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        switch (s.step) {
            case RISE -> {
                if (!fight.holdArrived) return;
                ServerPlayer target = FightController.player(level, s.target);
                if (target == null || !overLand(level, guardian, target)) {
                    finish(guardian, fight, s);
                    return;
                }
                s.center = FightController.lowPoint(level, guardian, target.getX(), target.getZ());
                s.from = guardian.position();
                fight.holdPoint = null; // à partir d'ici, c'est le piqué qui déplace le Gardien
                step(s, Step.MARK);
                int ticks = Math.max(1, FightController.seconds(Config.DIVE_WARNING.get())) + diveTicks(s.from.distanceTo(s.center));
                Effect.circle(level, s.center, Config.DIVE_RADIUS.at(s.players), true, Effect.RED, ticks);
                Effect.beam(level, Effect.nextId(), s.from, s.center, guardian, null, 0.5, 1.5, Effect.RED, ticks);
                Signs.play(level, Config.DIVE_SIGN, s.from, 8f, 1.3f);
                Signs.play(level, Config.DIVE_SIGN, s.center, 3f, 1.3f);
            }
            case MARK -> {
                pin(guardian, s.from, s.center);
                if (s.ticks % 4 == 0) {
                    double r = Config.DIVE_RADIUS.at(s.players);
                    FightController.groundRing(level, Config.DIVE_SIGN, s.center, r, Mth.clamp((int) (r * 8), 16, 80), 0.15);
                    Signs.line(level, Config.DIVE_SIGN, s.from, s.center, 1.5);
                }
                if (s.ticks >= FightController.seconds(Config.DIVE_WARNING.get())) step(s, Step.DIVE);
            }
            case DIVE -> {
                s.speed = Math.min(DIVE_MAX_SPEED, s.speed + DIVE_ACCELERATION);
                Vec3 left = s.center.subtract(guardian.position());
                boolean landed = left.length() <= s.speed;
                Vec3 pos = landed ? s.center : guardian.position().add(left.normalize().scale(s.speed));
                pin(guardian, pos, s.center);
                Signs.burst(level, Config.DIVE_SIGN, pos, 6, 1.5, 0.02);
                double r = Config.DIVE_RADIUS.at(s.players);
                for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) {
                    // Sur son passage, puis à l'impact jusqu'au sol.
                    double bottom = landed ? pos.y - Config.ANCHOR_ALTITUDE.get() - 2 : pos.y - r;
                    boolean near = flat(p.position().subtract(pos)).length() <= r && p.getY() >= bottom && p.getY() <= pos.y + r;
                    if (near && s.hit.add(p.getUUID())) hurt(level, guardian, p, Config.DIVE_DAMAGE.at(s.players));
                }
                if (!landed) return;
                Signs.burst(level, Config.SHOCKWAVE_SIGN, pos.subtract(0, 2, 0), 12, r / 2, 0);
                Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, pos, 8f, 0.5f);
                Effect.sphere(level, pos.subtract(0, 2, 0), 1, r * 1.3, Effect.ORANGE, 8);
                if (Config.DIVE_SHOCKWAVE.get() > r) {
                    GroundAttack wave = new GroundAttack(GroundAttack.Kind.shockwave, GroundAttack.Stage.ACTIVE, 0);
                    wave.cutsFlight = false;
                    wave.players = s.players;
                    wave.radius = r; // l'onde part du bord de l'impact
                    wave.maxRadius = Config.DIVE_SHOCKWAVE.get();
                    wave.hit.addAll(s.hit);
                    FightController.showWave(level, s.center, wave);
                    fight.attack = wave;
                }
                step(s, Step.WAVE);
            }
            default -> {
                pin(guardian, s.center, null);
                if (fight.attack == null && s.ticks >= 20) finish(guardian, fight, s);
            }
        }
    }

    /** Durée du plongeon sur cette distance (même calcul que l'étape DIVE). */
    private static int diveTicks(double distance) {
        int ticks = 0;
        for (double speed = 0; distance > 0; ticks++) {
            speed = Math.min(DIVE_MAX_SPEED, speed + DIVE_ACCELERATION);
            distance -= speed;
        }
        return ticks;
    }

    // =====================================================================
    // Laser verrouillé
    // =====================================================================

    /** Comme le laser des Gardiens des océans : il suit, se verrouille, puis tire en ligne droite là où était le joueur. */
    private static void tickLockLaser(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        Vec3 head = FightController.head(guardian);
        switch (s.step) {
            case TRACK -> {
                ServerPlayer target = FightController.player(level, s.target);
                if (target == null) {
                    finish(guardian, fight, s);
                    return;
                }
                int track = Math.max(1, FightController.seconds(Config.LOCK_TRACK.get()));
                Vec3 to = target.getBoundingBox().getCenter();
                if (s.ticks == 1) {
                    s.effect = Effect.beam(level, Effect.nextId(), head, to, guardian, target, 0.12, 0.35, Effect.GOLD, track + 2);
                    Signs.play(level, Config.LOCK_SIGN, target.position(), 1.5f, 1.6f);
                }
                if (s.ticks < track) return;
                s.center = to;
                step(s, Step.LOCK);
                int delay = Math.max(1, FightController.seconds(Config.LOCK_DELAY.get()));
                Effect.beam(level, s.effect, head, lockEnd(level, guardian, head, to), guardian, null, 0.5, 0.9, Effect.RED, delay);
                Effect.zone(level, Effect.nextId(), to.subtract(0, to.y - target.getY(), 0), Math.max(1.5, Config.LOCK_WIDTH.get()), 0, Math.PI, 0, 1, false, Effect.RED, delay);
                Signs.play(level, Config.BEACON_SIGN, target.position(), 2f, 2f);
            }
            case LOCK -> {
                if (s.ticks < FightController.seconds(Config.LOCK_DELAY.get())) return;
                step(s, Step.FIRE);
                Vec3 end = lockEnd(level, guardian, head, s.center);
                double width = Config.LOCK_WIDTH.get();
                Effect.beam(level, s.effect, head, end, null, null, width * 1.6, 0.1, Effect.MAGENTA, LOCK_FIRE_TICKS);
                Effect.sphere(level, end, 0.5, 2.5, Effect.MAGENTA, LOCK_FIRE_TICKS);
                Signs.burst(level, Config.SHOCKWAVE_SIGN, end, 4, 1, 0);
                Signs.burst(level, Config.LOCK_FIRE_SIGN, end, 1, 0, 0);
                Signs.play(level, Config.LOCK_FIRE_SIGN, s.center, 3f, 1.4f);
                Signs.play(level, Config.LOCK_FIRE_SIGN, head, 6f, 1.4f);
                for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) {
                    var box = p.getBoundingBox().inflate(width / 2);
                    if (box.contains(head) || box.clip(head, end).isPresent()) hurt(level, guardian, p, Config.LOCK_DAMAGE.at(s.players));
                }
            }
            default -> {
                if (s.ticks < LOCK_FIRE_TICKS) return;
                List<ServerPlayer> players = FightController.arenaPlayers(level, guardian);
                if (++s.shots >= Config.LOCK_SHOTS.count(s.players) || players.isEmpty()) {
                    finish(guardian, fight, s);
                    return;
                }
                s.target = pickTarget(level, fight, players).getUUID();
                step(s, Step.TRACK);
            }
        }
    }

    /** Fin du tir : au-delà du point verrouillé, ou sur le premier bloc rencontré (un abri protège). */
    private static Vec3 lockEnd(ServerLevel level, DraconicGuardianEntity guardian, Vec3 head, Vec3 to) {
        Vec3 dir = to.subtract(head);
        if (dir.lengthSqr() < 1e-4) return to;
        Vec3 end = to.add(dir.normalize().scale(LOCK_OVERSHOOT));
        var hit = level.clip(new ClipContext(head, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, guardian));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    // =====================================================================
    // Phase cristaux : réseau et surcharge
    // =====================================================================

    /** Sommet des piliers dont le cristal est en vie, du plus proche au plus éloigné du joueur. */
    private static List<Vec3> livePillars(DraconicGuardianEntity guardian, ServerPlayer target) {
        List<Vec3> list = new ArrayList<>();
        if (guardian.getFightManager() == null) return list;
        guardian.getFightManager().getCrystals().stream().filter(c -> c.isAlive()).forEach(c -> list.add(c.position()));
        list.sort(Comparator.comparingDouble(p -> flat(p.subtract(target.position())).lengthSqr()));
        return list;
    }

    private static void showWalls(ServerLevel level, State s, double alpha, int color, int ticks) {
        for (Vec3[] wall : s.walls) {
            Effect.curtain(level, wall[0], wall[1], Config.ARCS_HEIGHT.get(), alpha, color, Math.max(1, ticks));
            Effect.beam(level, Effect.nextId(), wall[0], wall[1], null, null, 0.4, 0.4, color, Math.max(1, ticks));
        }
    }

    private static void tickArcs(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        if (s.step == Step.TELEGRAPH) {
            if (s.ticks < FightController.seconds(Config.ARCS_WARNING.get())) return;
            step(s, Step.ACTIVE);
            showWalls(level, s, 1, Effect.MAGENTA, FightController.seconds(Config.ARCS_DURATION.get()));
            for (Vec3[] wall : s.walls) Signs.play(level, Config.ARCS_SIGN, wall[0].add(wall[1]).scale(0.5), 6f, 0.8f);
            return;
        }
        for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) {
            Integer last = s.lastHit.get(p.getUUID());
            if (last != null && s.ticks - last < HIT_COOLDOWN) continue;
            double height = p.getY() - FightController.surface(level, p.getX(), p.getZ());
            if (height < -2 || height > Config.ARCS_HEIGHT.get()) continue;
            for (Vec3[] wall : s.walls) {
                Vec3 along = flat(wall[1].subtract(wall[0])), rel = flat(p.position().subtract(wall[0]));
                double t = Mth.clamp(rel.dot(along) / Math.max(1e-6, along.lengthSqr()), 0, 1);
                if (rel.subtract(along.scale(t)).length() > ARC_HALF_WIDTH) continue;
                s.lastHit.put(p.getUUID(), s.ticks);
                hurt(level, guardian, p, Config.ARCS_DAMAGE.at(s.players));
                Signs.burst(level, Config.ARCS_SIGN, p.position().add(0, 1, 0), 30, 0.5, 0.3);
                Signs.play(level, Config.ARCS_SIGN, p.position(), 1.5f, 1.5f);
                break;
            }
        }
        if (s.ticks >= FightController.seconds(Config.ARCS_DURATION.get())) finish(guardian, fight, s);
    }

    private static void tickNova(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        double radius = Config.NOVA_RADIUS.get(), speed = Config.NOVA_SPEED.get() / 20;
        if (s.step == Step.TELEGRAPH) {
            if (s.ticks < FightController.seconds(Config.NOVA_WARNING.get())) return;
            step(s, Step.ACTIVE);
            for (Wave w : s.waves) {
                Effect.ring(level, w.center, 0, radius, 1.4, Effect.RED, (int) Math.ceil(radius / speed));
                Effect.sphere(level, w.center, 1, 8, Effect.RED, 8);
                Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, w.center, 8f, 0.6f);
            }
            return;
        }
        double r = s.ticks * speed;
        for (Wave w : s.waves) {
            for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) {
                double d = flat(p.position().subtract(w.center)).length();
                boolean onSurface = p.onGround() && p.getY() >= FightController.surface(level, p.getX(), p.getZ()) - 1.5;
                if (onSurface && d <= r && d >= r - speed - Config.SHOCKWAVE_WIDTH.get() && w.hit.add(p.getUUID())) hurt(level, guardian, p, Config.NOVA_DAMAGE.at(s.players));
            }
        }
        if (r >= radius) finish(guardian, fight, s);
    }

    // =====================================================================
    // Salve (Gardien rabaissé)
    // =====================================================================

    private static void tickVolley(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        ServerPlayer target = FightController.player(level, s.target);
        if (target == null || s.ticks > VOLLEY_TICKS) {
            finish(guardian, fight, s);
            return;
        }
        if (s.ticks % VOLLEY_INTERVAL != 0) return;
        var random = FightController.RANDOM;
        Vec3 head = FightController.head(guardian).add(0, 1, 0);
        Vec3 aim = target.position().add((random.nextDouble() - 0.5) * 2 * VOLLEY_SPREAD, 0.5, (random.nextDouble() - 0.5) * 2 * VOLLEY_SPREAD);
        Vec3 dir = aim.subtract(head);
        // Mêmes portée et puissance que les boules de feu de DE (BombardPlayerPhase).
        GuardianProjectileEntity ball = new GuardianProjectileEntity(level, guardian, dir.x, dir.y, dir.z, aim, 25, 15);
        ball.moveTo(head.x, head.y, head.z, 0, 0);
        level.addFreshEntity(ball);
        Signs.play(level, Config.BREATH_SIGN, head, 6f, 1.2f);
    }

    // =====================================================================
    // Faille gravitationnelle
    // =====================================================================

    private static Vec3 riftPoint(ServerLevel level, DraconicGuardianEntity guardian, ServerPlayer target, double distance) {
        double angle = FightController.RANDOM.nextDouble() * Math.PI * 2;
        double x = target.getX() + Math.cos(angle) * distance, z = target.getZ() + Math.sin(angle) * distance;
        double y = target.getY() + 1;
        if (FightController.solidGround(level, x, z, guardian.getArenaOrigin())) {
            double ground = FightController.floor(level, x, z, target.getY());
            // Joueur au sol ou presque : la faille se pose sur le relief, sinon elle s'ouvre à sa hauteur.
            if (Math.abs(target.getY() - ground) <= AIRBORNE * 2) y = ground + 1.5;
        }
        return new Vec3(x, y, z);
    }

    private static void tickRift(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        int duration = FightController.seconds(Config.RIFT_DURATION.get());
        double reach = Config.RIFT_PULL_RADIUS.at(s.players), blast = Config.RIFT_BLAST_RADIUS.at(s.players);
        if (s.ticks < duration) {
            for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) {
                Vec3 to = s.center.subtract(p.getBoundingBox().getCenter());
                double d = to.length();
                if (d > reach || d < 1) continue;
                // Une seule faille attire à la fois, la plus proche : cumulées, personne ne pourrait s'en sortir.
                if (fight.specials.stream().anyMatch(o -> o != s && o.kind == Kind.rift && !o.done && o.center.distanceTo(p.getBoundingBox().getCenter()) < d)) continue;
                double strength = Config.RIFT_PULL.at(s.players) * (1 - 0.6 * d / reach);
                // En l'air le frottement est bien plus faible : sans cette réduction, on ne pourrait pas s'échapper en volant.
                Vec3 push = p.onGround() ? flat(to).normalize().scale(strength) : to.scale(strength * 0.35 / d);
                Impulse.send(p, push);
            }
            double progress = (double) s.ticks / duration;
            if (s.ticks % 2 == 0) {
                for (int i = 0; i < 10; i++) {
                    double angle = s.ticks * 0.15 + Math.PI * 2 * i / 10;
                    double r = blast + (reach - blast) * FightController.RANDOM.nextDouble();
                    Vec3 offset = new Vec3(Math.cos(angle) * r, (FightController.RANDOM.nextDouble() - 0.3) * 4, Math.sin(angle) * r);
                    Signs.moving(level, Config.RIFT_SIGN, s.center.add(offset), offset.scale(-1 / 30.0));
                }
                Signs.burst(level, Config.RIFT_SIGN, s.center, 6 + (int) (progress * 20), 0.3 + progress, 0.01);
            }
            if (s.ticks % 5 == 0) Signs.ring(level, Config.RIFT_SIGN, s.center.subtract(0, 1, 0), blast, Mth.clamp((int) (blast * 8), 16, 100));
            if (s.ticks % 20 == 0) Signs.play(level, Config.RIFT_SIGN, s.center, 5f, (float) (0.6 + progress));
            return;
        }
        Signs.burst(level, Config.SHOCKWAVE_SIGN, s.center, 20, blast / 2.5, 0);
        Effect.sphere(level, s.center, 1, blast, Effect.VIOLET, 8);
        Signs.burst(level, Config.RIFT_SIGN, s.center, 120, blast / 3, 0.3);
        Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, s.center, 8f, 0.6f);
        for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) {
            if (p.getBoundingBox().getCenter().distanceTo(s.center) <= blast) hurt(level, guardian, p, Config.RIFT_DAMAGE.at(s.players));
        }
        finish(guardian, fight, s);
    }

    // =====================================================================
    // Balayage chaotique
    // =====================================================================

    private static void tickSweep(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        if (s.step == Step.RISE) {
            if (fight.holdArrived) {
                s.from = guardian.position();
                step(s, Step.TELEGRAPH);
                Signs.play(level, Config.SWEEP_SIGN, s.center, 8f, 0.7f);
                showArms(level, s, false);
            }
            return;
        }
        pin(guardian, s.from, null);
        boolean active = s.step == Step.ACTIVE;
        int warning = FightController.seconds(Config.SWEEP_WARNING.get());
        // Comme pour les attaques au sol, le vol n'est coupé qu'après le temps d'avertissement.
        if (active || s.ticks >= Math.min(warning, FightController.seconds(Config.CUT_FLIGHT_WARNING.get()))) {
            s.cuttingFlight = true;
            FightController.cutFlight(level, guardian, fight, true);
        } else if (s.ticks % 4 == 0) {
            for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) Signs.burst(level, Config.FLIGHT_CUT_SIGN, p.position(), 4, 0.4, 0.01);
        }
        double turn = active ? Math.PI * 2 / Math.max(1, FightController.seconds(Config.SWEEP_TURN.get())) : 0;
        double before = s.angle;
        s.angle += turn * s.direction;
        int arms = Config.SWEEP_ARMS.count(s.players);
        List<ServerPlayer> players = FightController.arenaPlayers(level, guardian);
        for (int i = 0; i < arms; i++) {
            double offset = Math.PI * 2 * i / arms;
            double end = drawArm(level, s.center, s.angle + offset);
            if (!active) continue;
            for (ServerPlayer p : players) {
                double dx = p.getX() - s.center.x, dz = p.getZ() - s.center.z;
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r < SWEEP_START || r > end) continue;
                double feet = p.getY() - FightController.surface(level, p.getX(), p.getZ());
                if (feet < -1.5 || feet >= Config.SWEEP_HEIGHT.get()) continue;
                // Écart d'angle avec le rayon, positif si le joueur est devant lui : touché si le rayon l'a franchi ou le frôle.
                double ahead = wrap(Math.atan2(dz, dx) - before - offset) * s.direction;
                double now = ahead - turn;
                boolean crossed = ahead >= 0 && now <= 0;
                boolean close = Math.abs(now) < Math.PI / 2 && r * Math.abs(Math.sin(now)) <= SWEEP_HALF_WIDTH;
                if (!crossed && !close) continue;
                Integer last = s.lastHit.get(p.getUUID());
                if (last != null && s.ticks - last < HIT_COOLDOWN) continue;
                s.lastHit.put(p.getUUID(), s.ticks);
                hurt(level, guardian, p, Config.SWEEP_DAMAGE.at(s.players));
            }
        }
        if (s.ticks % 3 == 0) Signs.line(level, Config.SWEEP_SIGN, s.from, s.center.add(0, 1.5, 0), 1);
        if (!active && s.ticks >= warning) {
            step(s, Step.ACTIVE);
            showArms(level, s, true);
            Signs.play(level, Config.SWEEP_SIGN, s.center, 8f, 1.4f);
        } else if (active && s.ticks >= FightController.seconds(Config.SWEEP_DURATION.get())) {
            finish(guardian, fight, s);
        }
    }

    private static void showArms(ServerLevel level, State s, boolean active) {
        double turn = active ? Math.PI * 2 / Math.max(1, FightController.seconds(Config.SWEEP_TURN.get())) * s.direction : 0;
        int ticks = Math.max(1, FightController.seconds((active ? Config.SWEEP_DURATION : Config.SWEEP_WARNING).get()));
        for (int i = 0; i < Config.SWEEP_ARMS.count(s.players); i++) {
            Effect.arm(level, s.center, s.angle + Math.PI * 2 * i / Config.SWEEP_ARMS.count(s.players), turn, SWEEP_START, Config.SWEEP_LENGTH.get(),
                    Config.SWEEP_HEIGHT.get(), SWEEP_WALL, active ? Effect.RED : Effect.GOLD, ticks);
        }
        Effect.column(level, Effect.nextId(), s.center, 3, 3, Math.max(5, s.from.y - s.center.y), active ? Effect.RED : Effect.GOLD, ticks);
    }

    /** Dessine un rayon qui suit le relief ; renvoie la distance où une paroi (pilier) l'arrête. */
    private static double drawArm(ServerLevel level, Vec3 center, double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        double length = Config.SWEEP_LENGTH.get();
        double lift = Math.min(0.6, Config.SWEEP_HEIGHT.get() / 2);
        double previous = Double.NaN;
        for (double r = SWEEP_START; r <= length; r += 1) {
            double x = center.x + cos * r, z = center.z + sin * r;
            double y = FightController.surface(level, x, z);
            if (y <= level.getMinBuildHeight() + 1) continue; // vide
            if (y > previous + SWEEP_WALL) return r;
            previous = y;
            Signs.burst(level, Config.SWEEP_SIGN, new Vec3(x, y + lift, z), 1, 0, 0);
        }
        return length;
    }

    private static double wrap(double angle) {
        double a = angle % (Math.PI * 2);
        if (a > Math.PI) a -= Math.PI * 2;
        if (a < -Math.PI) a += Math.PI * 2;
        return a;
    }

    // =====================================================================
    // Outils
    // =====================================================================

    private static void step(State s, Step next) {
        s.step = next;
        s.ticks = 0;
    }

    /** Tient le Gardien à une position précise, tourné vers un point s'il est donné. */
    private static void pin(DraconicGuardianEntity guardian, Vec3 pos, Vec3 lookAt) {
        if (FightController.phaseType(guardian) != PhaseType.HOVER) guardian.getPhaseManager().setPhase(PhaseType.HOVER);
        guardian.setPos(pos);
        guardian.setDeltaMovement(Vec3.ZERO);
        if (lookAt == null) return;
        double dx = lookAt.x - pos.x, dz = lookAt.z - pos.z;
        // Orientation de DE : l'avant du Gardien est (sin yaw, -cos yaw).
        if (dx * dx + dz * dz > 1) guardian.setYRot((float) Math.toDegrees(Math.atan2(dx, -dz)));
    }

    private static boolean overLand(ServerLevel level, DraconicGuardianEntity guardian, ServerPlayer p) {
        return FightController.solidGround(level, p.getX(), p.getZ(), guardian.getArenaOrigin());
    }

    private static Vec3 flat(Vec3 v) {
        return new Vec3(v.x, 0, v.z);
    }

    private static void hurt(ServerLevel level, DraconicGuardianEntity guardian, ServerPlayer p, double multiplier) {
        p.hurt(DEDamage.guardian(level, guardian), (float) (FightController.fireballDamage() * multiplier));
    }

    private static void warn(ServerLevel level, DraconicGuardianEntity guardian, Kind kind) {
        if (!Config.FINAL_WARNING_TEXT.get() || kind == Kind.volley) return;
        String text = switch (kind) {
            case meteors -> "Chaos Rain: keep moving!";
            case dive -> "Dive: get clear, then jump!";
            case rift -> "Rift: get away!";
            case sweep -> "Sweep: jump over the beam!";
            case withers -> "Withers incoming!";
            case lock_laser -> "Locked laser: dodge when it turns red!";
            case arcs -> "Chaos Grid: do not touch the walls!";
            case nova -> "Crystal overload: jump over the wave!";
            case volley -> "";
        };
        Component message = Component.translatableWithFallback("attack.chaosrework." + kind, text).withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) p.displayClientMessage(message, true);
    }
}
