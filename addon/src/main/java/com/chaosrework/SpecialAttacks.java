package com.chaosrework;

import net.minecraft.core.BlockPos;
import fr.chaostemple.guardian.GuardianMotion.Gesture;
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
    private static final double DIVE_ACCELERATION = 0.42, DIVE_MAX_SPEED = 4.6;
    /** Décalage horizontal du point de départ du piqué, pour un plongeon en diagonale. */
    private static final double DIVE_OFFSET = 18;
    /** Hauteur du Gardien au-dessus de son point bas pendant le balayage. */
    private static final double SWEEP_PERCH = 11;
    /** Largeur touchée de part et d'autre de la coupe, hauteur touchée au sol, et temps avant que le sol n'éclate derrière le rayon. */
    private static final double SWEEP_HALF_WIDTH = 2.2, SWEEP_LOW = 3.4;
    private static final int SWEEP_ECHO = 14;
    /** Plus proche et plus loin où passe une coupe, et écart entre deux rayons. */
    private static final double SWEEP_NEAR = 9, SWEEP_GAP = 11;
    /** Temps minimal entre deux coups d'un rayon ou d'un mur sur un même joueur. */
    private static final int HIT_COOLDOWN = 15;
    /** Durée de la chute d'un météore ; nuée au-dessus de la cour : hauteur, rayon. */
    private static final int METEOR_FALL_TICKS = 15;
    private static final double STORM_HEIGHT = 58, STORM_RADIUS = 36;
    /** Boules crachées vers le ciel pour ouvrir la tempête, et ticks entre deux. */
    private static final int STORM_SEEDS = 5, SEED_INTERVAL = 9;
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
        double angle, facing;
        int direction = 1;
        /** Piqué : durée de la visée, tirée au hasard, et feintes restantes. */
        int aim, feints;
        boolean feinted;
        /** Piqué : de combien il peut reculer pour prendre son élan sans toucher un mur. */
        double room = 9;
        boolean cuttingFlight;
        /** Balayage : distance de chaque rayon au centre. Pluie : la grande comète de la fin est tombée. */
        double[] radii = {};
        boolean comet;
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
        final double x, z, ground, top, radius;
        int ticks;

        Strike(double x, double z, double ground, double top, double radius, int ticks) {
            this.radius = radius;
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
        if (active(fight) >= slots || fight.hold == Fight.Hold.STUNNED || fight.hold == Fight.Hold.AWAKENING) return;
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
        if (kind == Kind.withers) {
            for (java.util.UUID id : fight.withers) if (level.getEntity(id) instanceof GuardianWither w) w.discard();
            fight.withers.clear();
        }
        forced = true;
        try {
            return start(level, guardian, fight, kind, target);
        } finally {
            forced = false;
        }
    }

    /** Une commande lance l'attaque : sans cristal en vie, la toile et la surcharge partent de la place des cristaux. */
    private static boolean forced;

    private static boolean start(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Kind kind, ServerPlayer target) {
        State s = new State(kind, target.getUUID(), Step.ACTIVE, fight.livePlayers);
        switch (kind) {
            case meteors -> rain(level, guardian, fight, s, target);
            case volley -> FightController.ownGesture(guardian, Gesture.VOLLEY, VOLLEY_TICKS, target, null, 0, 0);
            case lock_laser -> s.step = Step.TRACK;
            case arcs -> {
                s.step = Step.TELEGRAPH;
                List<Vec3> pillars = livePillars(guardian, target);
                if (pillars.size() < 2) return false;
                Vec3 hub = pillars.remove(0);
                int count = Math.min(Config.ARCS_COUNT.count(s.players), pillars.size());
                // Le voisin le plus proche ferme la fuite le long du bord, les autres murs traversent l'île au hasard.
                List<Vec3> all = livePillars(guardian, target);
                for (int i = 0; i < count; i++) {
                    Vec3 end = pillars.remove(i == 0 ? 0 : FightController.RANDOM.nextInt(pillars.size()));
                    // Son bout glisse vers un pilier voisin : la toile se déplace lentement, il faut bouger avec elle.
                    Vec3 next = all.stream().filter(p -> p != hub && p.distanceTo(end) > 4 && p.distanceTo(end) < 62).skip(FightController.RANDOM.nextInt(2)).findFirst().orElse(end);
                    s.walls.add(new Vec3[]{hub, end, flat(next.subtract(end)).scale(0.6)});
                }
                int warning = Math.max(1, FightController.seconds(Config.ARCS_WARNING.get()));
                showWalls(level, s, 0.35, Effect.VIOLET, warning);
                Signs.play(level, Config.ARCS_SIGN, hub, 6f, 1.6f);
                FightController.gesture(guardian, fight, Gesture.WEAVE, warning, target, null);
            }
            case nova -> {
                s.step = Step.TELEGRAPH;
                List<Vec3> pillars = livePillars(guardian, target);
                if (pillars.isEmpty()) return false;
                int ticks = Math.max(1, FightController.seconds(Config.NOVA_WARNING.get()));
                FightController.gesture(guardian, fight, Gesture.GATHER, ticks, null, null);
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
                FightController.gesture(guardian, fight, Gesture.TEAR, 40, null, s.center);
            }
            case withers -> {
                fight.withers.removeIf(id -> !(level.getEntity(id) instanceof GuardianWither w) || !w.isAlive());
                if (!fight.withers.isEmpty() || Config.MAX_ALIVE_WITHERS.count(s.players) <= 0) return false;
                FightController.spawnWithers(level, guardian, fight, target.position(), Config.SQUAD_COUNT.count(s.players));
                FightController.gesture(guardian, fight, Gesture.CALL, 40, target, null);
            }
            case dive -> {
                if (!overLand(level, guardian, target)) return false;
                s.step = Step.RISE;
                Vec3 away = flat(guardian.position().subtract(target.position()));
                away = away.lengthSqr() < 1 ? new Vec3(1, 0, 0) : away.normalize();
                double ground = FightController.surface(level, target.getX(), target.getZ());
                Vec3 top = diveFrom(level, guardian, new Vec3(target.getX(), ground, target.getZ()), away);
                if (top == null) return false;
                FightController.startHold(level, guardian, fight, Fight.Hold.DIVING, top, Integer.MAX_VALUE);
                FightController.ownGesture(guardian, Gesture.CLIMB, 300, null, null, 0, 0);
            }
            case sweep -> {
                s.step = Step.RISE;
                s.center = Vec3.atBottomCenterOf(guardian.getArenaOrigin()).add(0, fr.chaostemple.arena.Relief.COURT_HEIGHT, 0);
                s.direction = FightController.RANDOM.nextBoolean() ? 1 : -1;
                Vec3 low = FightController.lowPoint(level, guardian, s.center.x, s.center.z);
                FightController.startHold(level, guardian, fight, Fight.Hold.SWEEPING, low.add(0, SWEEP_PERCH, 0), Integer.MAX_VALUE);
                FightController.ownGesture(guardian, Gesture.CLIMB, 300, null, null, 0, 0);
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
        Effect.rift(level, s.center, blast * 0.3, blast * 2.2, Effect.VIOLET, ticks);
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

    /** Où se forme la nuée. */
    private static Vec3 storm(ServerLevel level, DraconicGuardianEntity guardian) {
        BlockPos o = guardian.getArenaOrigin();
        return new Vec3(o.getX() + 0.5, o.getY() + fr.chaostemple.arena.Relief.COURT_HEIGHT + STORM_HEIGHT, o.getZ() + 0.5);
    }

    /** Il crache vers le ciel pour ouvrir la tempête, puis la mène d'un geste d'aile, tourné vers quelqu'un. */
    private static void rain(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s, ServerPlayer target) {
        int seeds = STORM_SEEDS * SEED_INTERVAL + 6, left = FightController.seconds(Config.METEOR_DURATION.get()) + FightController.seconds(Config.METEOR_WARNING.get()) * 2 + seeds - s.ticks;
        if (left < 20 || fight.phaseGesture || fight.hold != Fight.Hold.NONE || fight.attack != null) return;
        if (s.ticks < seeds) FightController.ownGesture(guardian, Gesture.RAIN, seeds, null, null, SEED_INTERVAL, 0);
        else FightController.ownGesture(guardian, Gesture.COMMAND, left, target, null, 0, 0);
    }

    private static void strike(ServerLevel level, DraconicGuardianEntity guardian, State s, double x, double z, double near, double radius, int warning) {
        boolean land = FightController.solidGround(level, x, z, guardian.getArenaOrigin());
        double ground = land ? FightController.floor(level, x, z, near) : near;
        Strike strike = new Strike(x, z, ground, Math.max(ground, near), radius, warning);
        s.strikes.add(strike);
        Effect.circle(level, new Vec3(x, ground, z), radius, land, Effect.RED, warning);
        if (strike.top > ground + AIRBORNE) Effect.circle(level, new Vec3(x, strike.top, z), radius, false, Effect.RED, warning);
    }

    private static void tickMeteors(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        int seeds = STORM_SEEDS * SEED_INTERVAL + 6, duration = FightController.seconds(Config.METEOR_DURATION.get()), warning = Math.max(1, FightController.seconds(Config.METEOR_WARNING.get()));
        int interval = Math.max(1, FightController.seconds(Config.METEOR_INTERVAL.at(s.players))), t = s.ticks - seeds;
        double radius = Config.METEOR_RADIUS.at(s.players);
        Vec3 cloud = storm(level, guardian);
        if (s.ticks == 1) Effect.storm(level, Effect.nextId(), cloud, STORM_RADIUS, Effect.ORANGE, seeds + duration + warning * 2 + 30);
        if (t <= 0) { // les semences montent dans la nuée
            if (s.ticks % SEED_INTERVAL == 4 && s.ticks / SEED_INTERVAL < STORM_SEEDS) {
                Vec3 head = FightController.head(guardian);
                double f = FightController.RANDOM.nextDouble() * Math.PI * 2;
                Vec3 up = cloud.add(Math.cos(f) * 9, 0, Math.sin(f) * 9);
                Effect.meteor(level, head, up, 1.7, Effect.ORANGE, 12);
                Effect.blast(level, head, 3, Effect.ORANGE, 7);
                Signs.play(level, Config.BREATH_SIGN, head, 8f, 0.8f + 0.08f * s.shots++);
            }
            return;
        }
        if (t <= duration && (t - 1) % interval == 0) {
            int shot = (t - 1) / interval;
            List<ServerPlayer> all = FightController.arenaPlayers(level, guardian);
            // Toutes les trois salves, il se tourne vers quelqu'un d'autre.
            if (shot % 3 == 0 && !all.isEmpty()) rain(level, guardian, fight, s, all.get(shot / 3 % all.size()));
            for (ServerPlayer p : all) {
                if (shot % 4 == 3) {
                    // Couronne : un cercle se referme autour de lui, avec une seule porte.
                    int n = 7, gate = FightController.RANDOM.nextInt(n);
                    double turn = FightController.RANDOM.nextDouble() * Math.PI, far = radius * 2.1 + 1.5;
                    for (int i = 0; i < n; i++) {
                        double f = turn + Math.PI * 2 * i / n;
                        if (i != gate) strike(level, guardian, s, p.getX() + Math.cos(f) * far, p.getZ() + Math.sin(f) * far, p.getY(), radius, warning + i);
                    }
                    strike(level, guardian, s, p.getX(), p.getZ(), p.getY(), radius, warning + 12);
                    continue;
                }
                // Le premier vise le joueur lui-même, les suivants tombent là où il va, puis autour de lui.
                Vec3 lead = shot % 4 == 1 ? flat(p.getKnownMovement()).scale(warning * 0.7) : Vec3.ZERO;
                if (lead.length() > 9) lead = lead.normalize().scale(9);
                double spread = shot == 0 || shot % 4 == 1 ? 0 : FightController.RANDOM.nextDouble() * (radius + 1), angle = FightController.RANDOM.nextDouble() * Math.PI * 2;
                strike(level, guardian, s, p.getX() + lead.x + Math.cos(angle) * spread, p.getZ() + lead.z + Math.sin(angle) * spread, p.getY(), radius, warning);
            }
        }
        if (t > duration && !s.comet) {
            // La nuée se vide d'un coup : une comète énorme, longtemps annoncée.
            s.comet = true;
            ServerPlayer target = FightController.player(level, s.target);
            if (target == null) target = FightController.arenaPlayers(level, guardian).stream().findFirst().orElse(null);
            if (target != null) {
                strike(level, guardian, s, target.getX(), target.getZ(), target.getY(), Math.min(10, radius * 2.8), warning * 2);
                Signs.play(level, Config.DIVE_SIGN, target.position(), 8f, 0.5f);
            }
        }
        for (Strike strike : s.strikes) {
            Vec3 ground = new Vec3(strike.x, strike.ground, strike.z);
            boolean big = strike.radius > radius + 0.1;
            int fall = big ? METEOR_FALL_TICKS + 9 : METEOR_FALL_TICKS;
            if (--strike.ticks > 0) {
                if (strike.ticks == Math.min(fall, warning - 1)) {
                    // Il tombe de la nuée, un peu de biais, en venant de son oeil.
                    Vec3 lean = flat(cloud.subtract(ground));
                    lean = lean.length() < 1 ? new Vec3(8, 0, 5) : lean.normalize().scale(Math.min(16, lean.length()));
                    Effect.meteor(level, new Vec3(ground.x + lean.x, Math.max(cloud.y, ground.y + 40), ground.z + lean.z), ground, strike.radius * (big ? 0.72 : 0.62), Effect.ORANGE, strike.ticks);
                }
                continue;
            }
            Signs.burst(level, Config.SHOCKWAVE_SIGN, ground.add(0, 0.5, 0), 4, strike.radius / 3, 0);
            Signs.burst(level, Config.METEOR_SIGN, ground.add(0, 0.5, 0), 25, strike.radius / 3, 0.15);
            Effect.blast(level, ground.add(0, 0.4, 0), strike.radius * 1.25, Effect.ORANGE, big ? 18 : 12);
            if (strike.top <= strike.ground + AIRBORNE) Effect.cracks(level, ground, strike.radius * (big ? 1.5 : 1), Effect.ORANGE, big ? 90 : 45);
            if (big) {
                Effect.ring(level, ground, 1, strike.radius * 2.2, 1, Effect.ORANGE, 14);
                Arena.smash(level, guardian, ground, strike.radius * 0.8, 9);
            }
            Signs.play(level, big ? Config.SHOCKWAVE_EDGE_SIGN : Config.METEOR_SIGN, ground, big ? 10f : 2f, big ? 0.5f : 1.2f);
            for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) {
                double dx = p.getX() - strike.x, dz = p.getZ() - strike.z;
                if (dx * dx + dz * dz <= strike.radius * strike.radius && p.getY() >= strike.ground - 1.5 && p.getY() <= strike.top + strike.radius) {
                    hurt(level, guardian, p, Config.METEOR_DAMAGE.at(s.players) * (big ? 1.8 : 1));
                }
            }
        }
        s.strikes.removeIf(strike -> strike.ticks <= 0);
        if (t > duration && s.comet && s.strikes.isEmpty()) finish(guardian, fight, s);
    }

    // =====================================================================
    // Piqué
    // =====================================================================

    private static void tickDive(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        switch (s.step) {
            case RISE -> {
                ServerPlayer mark = FightController.player(level, s.target);
                // Dès qu'il approche de son point, il se tourne vers sa proie : il est en face avant de viser.
                if (mark != null && fight.holdPoint != null && guardian.position().distanceTo(fight.holdPoint) < 22) FightController.turnTo(guardian, fight, mark.position(), 8);
                if (!fight.holdArrived) return;
                ServerPlayer target = FightController.player(level, s.target);
                if (target == null || !overLand(level, guardian, target)) {
                    finish(guardian, fight, s);
                    return;
                }
                s.center = impact(level, guardian, target.getX(), target.getZ());
                s.from = guardian.position();
                fight.holdPoint = null; // à partir d'ici, c'est le piqué qui déplace le Gardien
                step(s, Step.MARK);
                s.room = room(level, guardian, s.from, flat(s.from.subtract(s.center)));
                // Jamais la même durée, et parfois une feinte : on ne peut plus esquiver au rythme.
                s.aim = Math.max(8, (int) (FightController.seconds(Config.DIVE_WARNING.get()) * (0.75 + FightController.RANDOM.nextDouble() * 0.85)));
                s.feints = FightController.RANDOM.nextInt(3) == 0 ? 1 : 0;
                s.cuttingFlight = true;
                FightController.ownGesture(guardian, Gesture.STOOP, s.aim, target, null, 0, 0);
                Signs.play(level, Config.DIVE_SIGN, s.from, 8f, 1.3f);
                Signs.play(level, Config.DIVE_SIGN, s.center, 3f, 1.3f);
            }
            case MARK -> {
                FightController.cutFlight(level, guardian, fight, true);
                ServerPlayer target = FightController.player(level, s.target);
                double wind = Mth.clamp((double) s.ticks / s.aim, 0, 1), r = Config.DIVE_RADIUS.at(s.players);
                // La cible suit le joueur presque jusqu'au bout, en visant un peu devant lui.
                if (target != null && s.ticks < s.aim - 3 && overLand(level, guardian, target)) {
                    Vec3 lead = flat(target.getKnownMovement()).scale(6);
                    if (lead.length() > 5) lead = lead.normalize().scale(5);
                    Vec3 goal = impact(level, guardian, target.getX() + lead.x, target.getZ() + lead.z);
                    if (Config.AVOID_ARENA.get() && !Airspace.of(level, guardian.getArenaOrigin()).clear(s.from, goal, 5, 1)) goal = s.center;
                    s.center = s.center.add(goal.subtract(s.center).scale(0.3));
                }
                // Il prend son élan : il recule et remonte avant de tomber.
                Vec3 back = flat(s.from.subtract(s.center));
                back = back.lengthSqr() < 1 ? Vec3.ZERO : back.normalize();
                double pull = wind * wind * (3 - 2 * wind);
                double dip = s.feinted ? 5 * Math.pow(Math.sin(Math.PI * Math.min(1, s.ticks / 13.0)), 2) : 0; // la feinte : il plonge un peu, puis se reprend
                pin(guardian, s.from.add(back.scale(s.room * pull)).add(0, 7 * pull - dip, 0), null);
                double fx = s.center.x - guardian.getX(), fz = s.center.z - guardian.getZ();
                float facing = (float) Math.toDegrees(Math.atan2(fx, -fz)), off = Math.abs(Mth.wrapDegrees(facing - guardian.getYRot()));
                if (fx * fx + fz * fz > 9) guardian.setYRot(Mth.approachDegrees(guardian.getYRot(), facing, Math.max(4, off / Math.max(2, s.aim - s.ticks - 3))));
                Vec3 ground = new Vec3(s.center.x, FightController.surface(level, s.center.x, s.center.z), s.center.z);
                if (s.ticks % 2 == 0) {
                    Effect.zone(level, Effect.slot(guardian, 62), ground, r, 0, Math.PI, wind, Math.min(1, wind + 2.0 / s.aim), true, Effect.RED, 6, Effect.FLAT);
                    Effect.sight(level, Effect.slot(guardian, 63), guardian.position(), s.center, guardian, null, 0.3 + 0.7 * wind, 0.3 + 0.7 * wind, Effect.RED, 6);
                }
                if (s.ticks % 4 == 0) FightController.groundRing(level, Config.DIVE_SIGN, s.center, r, Mth.clamp((int) (r * 8), 16, 80), 0.15);
                if (s.ticks >= s.aim && s.feints > 0) {
                    // Feinte : un sursaut, puis il vise de nouveau.
                    s.feints--;
                    s.from = guardian.position();
                    s.feinted = true;
                    s.aim = 12 + FightController.RANDOM.nextInt(10);
                    s.ticks = 0;
                    Signs.play(level, Config.DIVE_SIGN, guardian.position(), 8f, 0.8f);
                    FightController.ownGesture(guardian, Gesture.STOOP, s.aim, target, null, 0, 0);
                } else if (s.ticks >= s.aim) {
                    step(s, Step.DIVE);
                    Effect.circle(level, ground, r, true, Effect.RED, diveTicks(guardian.position().distanceTo(s.center)) + 2);
                    Signs.play(level, Config.DIVE_SIGN, guardian.position(), 10f, 1.6f);
                    FightController.ownGesture(guardian, Gesture.DIVE, 80, null, null, diveTicks(guardian.position().distanceTo(s.center)), 0);
                }
            }
            case DIVE -> {
                s.speed = Math.min(DIVE_MAX_SPEED, s.speed + DIVE_ACCELERATION);
                Vec3 left = s.center.subtract(guardian.position());
                boolean landed = left.length() <= s.speed;
                Vec3 pos = landed ? s.center : guardian.position().add(left.normalize().scale(s.speed));
                pin(guardian, pos, null); // cap verrouillé au départ : il tombe droit, sans jamais tourner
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
                Vec3 floor = new Vec3(pos.x, FightController.surface(level, pos.x, pos.z), pos.z);
                Effect.blast(level, floor.add(0, 0.6, 0), r * 1.6, Effect.ORANGE, 14);
                Effect.cracks(level, floor, r * 2.1, Effect.ORANGE, 90);
                Effect.blast(level, floor.add(0, 1.2, 0), r * 1.1, Effect.RED, 9);
                Arena.smash(level, guardian, floor, r + 3.5, 9);
                fr.chaostemple.guardian.GuardianMotion.stand(guardian, FightController.footing(level, guardian));
                FightController.ownGesture(guardian, Gesture.LAND, 50, null, null, 0, 0);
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
                if (fight.attack == null && s.ticks >= 42) finish(guardian, fight, s);
            }
        }
    }

    /** Place derrière lui pour l'élan, son bassin et sa queue compris. */
    private static double room(ServerLevel level, DraconicGuardianEntity guardian, Vec3 from, Vec3 away) {
        if (!Config.AVOID_ARENA.get() || away.lengthSqr() < 1) return 9;
        Airspace air = Airspace.of(level, guardian.getArenaOrigin());
        Vec3 back = away.normalize();
        for (double d = 9; d > 0; d -= 1.5) {
            boolean clear = true;
            for (double r = 4; r <= 18 && clear; r += 3.5) {
                Vec3 p = from.add(back.scale(d + r));
                clear = air.highest(p.x, p.z, 3) + 2 < from.y;
            }
            if (clear) return d;
        }
        return 0;
    }

    /** Point de chute : au plus près de là, où son corps tient sans traverser un mur. */
    private static Vec3 impact(ServerLevel level, DraconicGuardianEntity guardian, double x, double z) {
        Vec3 spot = FightController.clearSpot(level, guardian, x, z, 20);
        return FightController.lowPoint(level, guardian, spot.x, spot.z);
    }

    /** D'où plonger : du côté où il se trouve si rien ne gêne, sinon du premier côté dégagé ; null si tout est bouché. */
    private static Vec3 diveFrom(ServerLevel level, DraconicGuardianEntity guardian, Vec3 ground, Vec3 away) {
        Vec3 goal = impact(level, guardian, ground.x, ground.z), first = null, open = null;
        double base = Math.atan2(away.z, away.x);
        Airspace air = Airspace.of(level, guardian.getArenaOrigin());
        for (int i = 0; i < 12; i++) {
            double f = base + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 6;
            Vec3 top = new Vec3(goal.x + Math.cos(f) * DIVE_OFFSET, ground.y + Config.DIVE_HEIGHT.get(), goal.z + Math.sin(f) * DIVE_OFFSET);
            if (first == null) first = top;
            if (!Config.AVOID_ARENA.get()) return first;
            if (air.tight(top.x, top.z) > top.y || !air.clear(top, goal, 6, 1) || room(level, guardian, top, top.subtract(goal).multiply(1, 0, 1)) < 3) continue;
            // Une fois au sol, sa queue s'étend du côté d'où il vient.
            if (FightController.bodyHits(level, guardian, goal, f + Math.PI) == 0) return top;
            if (open == null) open = top;
        }
        return open;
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
                    s.effect = Effect.sight(level, Effect.nextId(), head, to, guardian, target, 0.12, 0.35, Effect.GOLD, track + 2);
                    Effect.orb(level, Effect.nextId(), guardian, 0.15, 0.5, Effect.GOLD, track);
                    FightController.gesture(guardian, fight, Gesture.AIM, track + 10, target, null);
                    Signs.play(level, Config.LOCK_SIGN, target.position(), 1.5f, 1.6f);
                }
                if (s.ticks < track) return;
                s.center = to;
                step(s, Step.LOCK);
                int delay = Math.max(1, FightController.seconds(Config.LOCK_DELAY.get()));
                Effect.sight(level, s.effect, head, lockEnd(level, guardian, head, to), guardian, null, 0.5, 0.9, Effect.RED, delay);
                Effect.orb(level, Effect.nextId(), guardian, 0.5, 1.2, Effect.RED, delay);
                FightController.gesture(guardian, fight, Gesture.LOCK, delay + 4, null, to);
                Effect.zone(level, Effect.nextId(), to.subtract(0, to.y - target.getY(), 0), Math.max(1.5, Config.LOCK_WIDTH.get()), 0, Math.PI, 0, 1, false, Effect.RED, delay);
                Signs.play(level, Config.BEACON_SIGN, target.position(), 2f, 2f);
            }
            case LOCK -> {
                if (s.ticks < FightController.seconds(Config.LOCK_DELAY.get())) return;
                step(s, Step.FIRE);
                Vec3 end = lockEnd(level, guardian, head, s.center);
                double width = Config.LOCK_WIDTH.get();
                Effect.beam(level, s.effect, head, end, null, width * 1.6, 0.1, Effect.MAGENTA, LOCK_FIRE_TICKS);
                Effect.blast(level, end, 3.2, Effect.MAGENTA, 12);
                FightController.gesture(guardian, fight, Gesture.FIRE, 14, null, s.center);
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
        if (forced && list.size() < 2) {
            list.clear();
            guardian.getFightManager().getCrystalPositions().forEach(p -> list.add(Vec3.atBottomCenterOf(p.above())));
        }
        list.sort(Comparator.comparingDouble(p -> flat(p.subtract(target.position())).lengthSqr()));
        return list;
    }

    private static void showWalls(ServerLevel level, State s, double alpha, int color, int ticks) {
        for (Vec3[] wall : s.walls) {
            Effect.curtain(level, wall[0], wall[1], alpha < 0.6 ? Vec3.ZERO : wall[2], Config.ARCS_HEIGHT.get(), alpha, color, Math.max(1, ticks));
            if (alpha < 0.6) Effect.sight(level, Effect.nextId(), wall[0], wall[1], null, null, 0.35, 0.35, color, Math.max(1, ticks));
        }
    }

    private static void tickArcs(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        if (s.step == Step.TELEGRAPH) {
            if (s.ticks < FightController.seconds(Config.ARCS_WARNING.get())) return;
            step(s, Step.ACTIVE);
            showWalls(level, s, 1, Effect.MAGENTA, FightController.seconds(Config.ARCS_DURATION.get()));
            FightController.gesture(guardian, fight, Gesture.BURST, 36, null, null);
            for (Vec3[] wall : s.walls) Signs.play(level, Config.ARCS_SIGN, wall[0].add(wall[1]).scale(0.5), 6f, 0.8f);
            return;
        }
        double slide = (double) s.ticks / Math.max(1, FightController.seconds(Config.ARCS_DURATION.get()));
        double court = guardian.getArenaOrigin().getY() + fr.chaostemple.arena.Relief.COURT_HEIGHT;
        for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) {
            Integer last = s.lastHit.get(p.getUUID());
            if (last != null && s.ticks - last < HIT_COOLDOWN) continue;
            // Le mur va du sol jusqu'au-dessus des tours : on ne saute pas par-dessus, on ne passe pas non plus en volant.
            if (p.getY() < court - 15 || p.getY() > s.walls.get(0)[0].y + Config.ARCS_HEIGHT.get()) continue;
            for (Vec3[] wall : s.walls) {
                Vec3 along = flat(wall[1].add(wall[2].scale(slide)).subtract(wall[0])), rel = flat(p.position().subtract(wall[0]));
                double t = Mth.clamp(rel.dot(along) / Math.max(1e-6, along.lengthSqr()), 0, 1);
                if (rel.subtract(along.scale(t)).length() > ARC_HALF_WIDTH) continue;
                double end = along.length() * Math.min(t, 1 - t);
                if (end < 6 && p.getY() > wall[0].y - 4) continue; // debout sur une des deux tours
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
            FightController.gesture(guardian, fight, Gesture.BURST, 36, null, null);
            for (Wave w : s.waves) {
                Effect.ring(level, w.center, 0, radius, 1.4, Effect.RED, (int) Math.ceil(radius / speed));
                Effect.blast(level, w.center, 9, Effect.RED, 14);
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

    /** Durée du vol d'une boule de feu sur cette distance : elle part doucement et accélère jusqu'à deux blocs par tick. */
    private static int flight(double distance) {
        int t = 0;
        for (double speed = 0.1; distance > 0 && t < 80; t++, speed = (speed + 0.1) * 0.95) distance -= speed;
        return t;
    }

    private static void tickVolley(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        ServerPlayer target = FightController.player(level, s.target);
        if (target == null || s.ticks > VOLLEY_TICKS) {
            finish(guardian, fight, s);
            return;
        }
        if (s.ticks % VOLLEY_INTERVAL != 0) return;
        var random = FightController.RANDOM;
        Vec3 head = FightController.head(guardian);
        Vec3 aim = target.position().add((random.nextDouble() - 0.5) * 2 * VOLLEY_SPREAD, 0.5, (random.nextDouble() - 0.5) * 2 * VOLLEY_SPREAD);
        Vec3 dir = aim.subtract(head);
        // Mêmes portée et puissance que les boules de feu de DE (BombardPlayerPhase).
        GuardianProjectileEntity ball = new GuardianProjectileEntity(level, guardian, dir.x, dir.y, dir.z, aim, 25, 15);
        ball.moveTo(head.x, head.y, head.z, 0, 0);
        level.addFreshEntity(ball);
        Effect.blast(level, head, 2.6, s.shots++ % 2 == 0 ? Effect.ORANGE : Effect.MAGENTA, 7);
        // Où elle va tomber : le temps du vol, on peut encore s'écarter.
        double ground = FightController.floor(level, aim.x, aim.z, aim.y);
        if (Math.abs(ground - aim.y) < 3) Effect.circle(level, new Vec3(aim.x, ground, aim.z), 3.2, true, Effect.ORANGE, flight(dir.length()));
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

    /** La faille attire de plus loin qu'avant ; la force au bord reste faible. */
    private static final double RIFT_REACH = 1.7;

    private static boolean walled(ServerLevel level, ServerPlayer p, Vec3 dir) {
        BlockPos ahead = BlockPos.containing(p.getX() + dir.x * 0.9, p.getY() + 0.1, p.getZ() + dir.z * 0.9);
        return !level.getBlockState(ahead).getCollisionShape(level, ahead).isEmpty() || !level.getBlockState(ahead.above()).getCollisionShape(level, ahead.above()).isEmpty();
    }

    private static void tickRift(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        int duration = FightController.seconds(Config.RIFT_DURATION.get());
        double reach = Config.RIFT_PULL_RADIUS.at(s.players) * RIFT_REACH, blast = Config.RIFT_BLAST_RADIUS.at(s.players);
        // Elle arrache les murs autour d'elle, de plus en plus loin : on ne reste pas coincé derrière.
        if (s.ticks % 10 == 0 && s.ticks <= duration) Arena.smash(level, guardian, new Vec3(s.center.x, FightController.floor(level, s.center.x, s.center.z, s.center.y), s.center.z), 3 + (blast + 5) * s.ticks / duration, 9);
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
                // Un mur entre lui et la faille : il est soulevé par-dessus.
                if (p.onGround() && s.ticks % 5 == 0 && walled(level, p, flat(to).normalize())) push = push.add(0, 0.62, 0);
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
        Effect.blast(level, s.center, blast * 1.1, Effect.VIOLET, 14);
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

    /**
     * La Faux du Chaos : suspendu au-dessus de l'oeil, il fauche la cour d'un grand coup de tête, dans un sens puis dans l'autre. Le rayon
     * suit des arcs annoncés au sol, chacun à sa distance ; derrière lui, la cicatrice éclate un instant plus tard. Une ruine en protège.
     */
    private static void tickSweep(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, State s) {
        if (s.step == Step.RISE) {
            if (!fight.holdArrived) return;
            s.from = guardian.position();
            fight.holdPoint = null;
            nextCut(level, guardian, s, FightController.seconds(Config.SWEEP_WARNING.get()));
            return;
        }
        int warning = s.aim, pass = Math.max(4, FightController.seconds(Config.SWEEP_PASS.get()));
        double arc = Math.toRadians(Config.SWEEP_ARC.get()), turn = arc / pass * s.direction;
        // Comme pour les attaques au sol, le vol n'est coupé qu'après le temps d'avertissement.
        if (s.shots > 1 || s.step == Step.ACTIVE || s.ticks >= Math.min(warning, FightController.seconds(Config.CUT_FLIGHT_WARNING.get()))) {
            s.cuttingFlight = true;
            FightController.cutFlight(level, guardian, fight, true);
        } else if (s.ticks % 4 == 0) {
            for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) Signs.burst(level, Config.FLIGHT_CUT_SIGN, p.position(), 4, 0.4, 0.01);
        }
        boolean active = s.step == Step.ACTIVE;
        // Le corps qu'on voit a quelques ticks de retard sur son orientation : elle prend un peu d'avance sur le rayon.
        double lead = active ? s.angle + turn * Math.min(pass, s.ticks + 6) : s.angle;
        guardian.setYRot(Mth.approachDegrees(guardian.getYRot(), (float) Math.toDegrees(lead) + 90, active ? 14 : 9));
        pin(guardian, s.from, null);
        if (!active) {
            if (s.ticks < warning) return;
            step(s, Step.ACTIVE);
            for (double r : s.radii) Effect.scythe(level, guardian, s.center, r, s.angle, turn, pass, SWEEP_ECHO, Effect.RED);
            FightController.ownGesture(guardian, Gesture.SWEEP, pass, null, new Vec3(s.angle, turn, 0), (float) s.facing, s.direction);
            Signs.play(level, Config.SWEEP_SIGN, s.from, 9f, 1.4f);
            Signs.play(level, Config.BREATH_SIGN, s.from, 7f, 0.6f);
            return;
        }
        Vec3 mouth = FightController.head(guardian);
        for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) {
            Integer last = s.lastHit.get(p.getUUID());
            if (last != null && s.ticks - last < HIT_COOLDOWN) continue;
            double dx = p.getX() - s.center.x, dz = p.getZ() - s.center.z, r = Math.hypot(dx, dz), at = wrap(Math.atan2(dz, dx) - s.angle) * s.direction;
            if (at < -0.2) at += Math.PI * 2;
            double feet = p.getY() - FightController.floor(level, p.getX(), p.getZ(), p.getY());
            Vec3 body = p.getBoundingBox().getCenter();
            for (double cut : s.radii) {
                double step = arc / pass, now = step * s.ticks, echo = step * (s.ticks - SWEEP_ECHO), wide = SWEEP_HALF_WIDTH / Math.max(4, cut);
                boolean near = Math.abs(r - cut) <= SWEEP_HALF_WIDTH && feet > -1.5 && at <= arc + wide;
                boolean beam = s.ticks <= pass && near && feet < SWEEP_LOW && at >= now - step - wide && at <= now + wide;
                boolean burst = near && Math.abs(r - cut) <= SWEEP_HALF_WIDTH - 0.6 && feet < SWEEP_LOW + 1 && echo > 0 && at >= echo - step && at <= echo;
                if (!beam && !burst && s.ticks <= pass) {
                    double f = s.angle + turn * s.ticks;
                    Vec3 end = new Vec3(s.center.x + Math.cos(f) * cut, FightController.floor(level, s.center.x + Math.cos(f) * cut, s.center.z + Math.sin(f) * cut, s.center.y), s.center.z + Math.sin(f) * cut);
                    beam = FightController.near(body, mouth, end) < 1.5;
                }
                if (!beam && !burst) continue;
                // Une ruine entre la gueule et lui arrête le rayon, mais pas le sol qui éclate.
                if (beam && level.clip(new ClipContext(mouth, body, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, guardian)).getType() != HitResult.Type.MISS) continue;
                s.lastHit.put(p.getUUID(), s.ticks);
                hurt(level, guardian, p, Config.SWEEP_DAMAGE.at(s.players) * (beam ? 1 : 0.6));
                break;
            }
        }
        if (s.ticks == pass) FightController.ownGesture(guardian, Gesture.PERCH, SWEEP_ECHO + 30, null, new Vec3(s.angle + arc * s.direction, 0, 0), (float) s.facing, -s.direction);
        if (s.ticks < pass + SWEEP_ECHO) return;
        s.lastHit.clear();
        if (s.shots >= Config.SWEEP_PASSES.get()) finish(guardian, fight, s);
        else nextCut(level, guardian, s, FightController.seconds(Config.SWEEP_WARNING.get()) / 2);
    }

    /** Choisit la coupe suivante : de l'autre côté, et à la distance où se trouve maintenant le joueur visé. */
    private static void nextCut(ServerLevel level, DraconicGuardianEntity guardian, State s, int warning) {
        List<ServerPlayer> players = FightController.arenaPlayers(level, guardian);
        ServerPlayer target = s.shots % 2 == 0 || players.isEmpty() ? FightController.player(level, s.target) : players.get(FightController.RANDOM.nextInt(players.size()));
        Vec3 to = target == null ? new Vec3(20, 0, 0) : flat(target.position().subtract(s.center));
        double most = Math.max(SWEEP_NEAR + 1, Math.min(Config.SWEEP_LENGTH.get(), 48)), arc = Math.toRadians(Config.SWEEP_ARC.get());
        s.direction = -s.direction;
        s.shots++;
        s.radii = new double[Config.SWEEP_ARMS.count(s.players)];
        double first = Mth.clamp(to.length(), SWEEP_NEAR, most), mean = 0;
        // Les autres rayons passent en deçà et au-delà : il reste toujours un couloir entre deux.
        for (int i = 0, out = 0; i < s.radii.length; i++) {
            double r = first;
            for (; i > 0; ) {
                int k = ++out;
                r = first + (k % 2 == 1 ? 1 : -1) * SWEEP_GAP * ((k + 1) / 2);
                if (r >= SWEEP_NEAR - 1 && r <= most + 8 || k > 12) break;
            }
            s.radii[i] = r;
            mean += r / s.radii.length;
        }
        s.angle = Math.atan2(to.z, to.x) - s.direction * arc / 2;
        s.facing = Math.atan2(s.from.y + 4 - s.center.y, Math.max(4, mean - 12));
        s.aim = Math.max(10, warning);
        step(s, Step.TELEGRAPH);
        for (double r : s.radii) Effect.track(level, s.center, r, s.angle, arc * s.direction, Effect.GOLD, s.aim + 2);
        FightController.ownGesture(guardian, Gesture.PERCH, s.aim, null, new Vec3(s.angle, 0, 0), (float) s.facing, s.direction);
        Signs.play(level, Config.SWEEP_SIGN, s.center, 8f, 0.7f);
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
            case sweep -> "Chaos Scythe: get out of the marked arcs!";
            case withers -> "Drakelins incoming!";
            case lock_laser -> "Locked laser: dodge when it turns red!";
            case arcs -> "Chaos Grid: do not touch the walls!";
            case nova -> "Crystal overload: jump over the wave!";
            case volley -> "";
        };
        Component message = Component.translatableWithFallback("attack.betterchaosguardian." + kind, text).withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        for (ServerPlayer p : FightController.arenaPlayers(level, guardian)) p.displayClientMessage(message, true);
    }
}
