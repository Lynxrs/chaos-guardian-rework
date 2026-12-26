package com.chaosrework;

import fr.chaostemple.guardian.GuardianHitboxes;
import fr.chaostemple.guardian.GuardianMotion;
import fr.chaostemple.guardian.GuardianMotion.Gesture;
import fr.chaostemple.guardian.MotionPacket;
import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.init.DEContent;
import com.brandon3055.draconicevolution.entity.GuardianCrystalEntity;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.GuardianFightManager;
import com.brandon3055.draconicevolution.entity.guardian.GuardianProjectileEntity;
import com.brandon3055.draconicevolution.entity.guardian.GuardianWither;
import com.brandon3055.draconicevolution.entity.guardian.control.ChargeUpPhase;
import com.brandon3055.draconicevolution.entity.guardian.control.IPhase;
import com.brandon3055.draconicevolution.entity.guardian.control.LaserBeamPhase;
import com.brandon3055.draconicevolution.entity.guardian.control.PhaseManager;
import com.brandon3055.draconicevolution.entity.guardian.control.PhaseType;
import com.brandon3055.draconicevolution.init.DEDamage;
import com.chaosrework.Fight.GroundAttack;
import com.chaosrework.mixin.ChargeUpPhaseAccessor;
import com.chaosrework.mixin.LaserBeamPhaseAccessor;
import com.chaosrework.mixin.PhaseAccessor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.util.random.WeightedEntry;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceLocation;

/**
 * Toute la logique du combat, côté serveur. Elle ne remplace pas l'IA de DE : elle observe ses phases
 * (PhaseManager) et ne déclenche ses attaques de base que lorsque le Gardien est libre (phase START).
 */
public final class FightController {
    /** Hauteur du perchage central au-dessus du cristal du chaos : valeur de DE (StartPhase.startNextAttack). */
    public static final int DE_PERCH_HEIGHT = 48;
    /** Distance de la tête au corps du Gardien : valeur de DE (LaserBeamPhase.serverTick). */
    private static final double DE_HEAD_OFFSET = 7.0;
    /** Du milieu de la tête au bout de la gueule. */
    /** Avance du coup de queue sur les dégâts, en ticks. */
    private static final int LASH_LEAD = 8, SLASH_LEAD = 5;
    private static final double MOUTH_AHEAD = 15.8, MOUTH_UP = 2.9;
    /** Durée minimale d'une charge pour qu'un échec compte (évite les charges annulées dès le départ). */
    private static final int MIN_CHARGE_TICKS = 10;
    /** Durée de la coupure de vol lancée par /bcg test flight_cut. */
    private static final int TEST_FLIGHT_CUT_TICKS = 60;
    /** Essais pour placer une balise lointaine. */
    private static final int PLACEMENT_ATTEMPTS = 240;
    // Clés écrites dans les sauvegardes : elles gardent leur ancien nom, pour que les combats et les garanties de butin en cours continuent.
    private static final String NBT_KEY = "chaosrework";
    private static final String PLAYER_KEY = "chaosrework";
    private static final ResourceLocation HEALTH_MODIFIER = ResourceLocation.fromNamespaceAndPath(NBT_KEY, "player_scaling");

    private static final Map<UUID, DraconicGuardianEntity> GUARDIANS = new HashMap<>();
    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private static final Map<IPhase, Integer> BASE_LASER_CHARGE = new WeakHashMap<>();
    static final RandomSource RANDOM = RandomSource.create();
    /** Joueurs qui viennent d'utiliser une commande d'essai : le Gardien les voit même en créatif, jusqu'à ce tick. */
    private static final Map<UUID, Long> TESTERS = new HashMap<>();
    private static final int TESTER_TICKS = 20 * 90;

    private FightController() {}

    // =====================================================================
    // Suivi des Gardiens
    // =====================================================================

    public static void track(DraconicGuardianEntity guardian, boolean fromDisk) {
        GUARDIANS.put(guardian.getUUID(), guardian);
        Fight before = FIGHTS.get(guardian.getUUID());
        if (before != null) { // son coin du monde vient d'être rechargé : ce qu'il était en train de faire est perdu, le reste du combat est gardé
            Fight fight = new Fight();
            fight.read(before.write());
            fight.loaded = true;
            fight.simulatedPlayers = before.simulatedPlayers;
            FIGHTS.put(guardian.getUUID(), fight);
            GuardianMotion.stand(guardian, 0);
            rest(guardian);
        }
        if (guardian.level() instanceof ServerLevel level) Opening.arrive(level, guardian, fromDisk);
    }

    /**
     * Quand un coin de monde se met en pause puis reprend sans être déchargé, le jeu annonce que le Gardien part, mais jamais qu'il revient :
     * il se battrait alors sans nous, comme dans Draconic Evolution. On va le rechercher.
     */
    private static void findLost() {
        for (var entity : com.brandon3055.brandonscore.worldentity.WorldEntityHandler.getWorldEntities()) {
            if (!(entity instanceof GuardianFightManager manager) || entity.isRemoved() || manager.getGuardianUniqueId() == null || GUARDIANS.containsKey(manager.getGuardianUniqueId())) continue;
            if (entity.getLevel() instanceof ServerLevel level && level.getEntity(manager.getGuardianUniqueId()) instanceof DraconicGuardianEntity guardian && !guardian.isRemoved()) track(guardian, true);
        }
    }

    /** Tout le combat est à refaire : nouvelle feuille, vie pleine, sans l'adaptation au nombre de joueurs. */
    static Fight renew(DraconicGuardianEntity guardian) {
        Fight fight = new Fight();
        fight.loaded = true;
        FIGHTS.put(guardian.getUUID(), fight);
        guardian.getPersistentData().remove(NBT_KEY);
        AttributeInstance health = guardian.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.removeModifier(HEALTH_MODIFIER);
        guardian.setHealth(guardian.getMaxHealth());
        return fight;
    }

    public static void untrack(DraconicGuardianEntity guardian) {
        Fight fight = FIGHTS.get(guardian.getUUID());
        if (fight != null) save(guardian, fight);
        GUARDIANS.remove(guardian.getUUID());
        if (!guardian.isAlive()) {
            FIGHTS.remove(guardian.getUUID());
            ServerBossEvent bar = BARS.remove(guardian.getUUID());
            if (bar != null) bar.removeAllPlayers();
        }
    }

    public static void clear() {
        GUARDIANS.clear();
        FIGHTS.clear();
        BARS.values().forEach(ServerBossEvent::removeAllPlayers);
        BARS.clear();
        TESTERS.clear();
        Arena.clear();
        Airspace.clear();
    }

    public static Fight fight(DraconicGuardianEntity guardian) {
        if (guardian == null) return null;
        Fight fight = FIGHTS.computeIfAbsent(guardian.getUUID(), id -> new Fight());
        if (!fight.loaded) {
            fight.loaded = true;
            CompoundTag data = guardian.getPersistentData();
            if (data.contains(NBT_KEY)) fight.read(data.getCompound(NBT_KEY));
        }
        return fight;
    }

    private static void save(DraconicGuardianEntity guardian, Fight fight) {
        guardian.getPersistentData().put(NBT_KEY, fight.write());
    }

    public static List<DraconicGuardianEntity> guardians() {
        return new ArrayList<>(GUARDIANS.values());
    }

    public static DraconicGuardianEntity nearest(ServerLevel level, Vec3 pos) {
        return GUARDIANS.values().stream()
                .filter(g -> g.isAlive() && g.level() == level)
                .min(Comparator.comparingDouble(g -> g.position().distanceToSqr(pos)))
                .orElse(null);
    }

    private static DraconicGuardianEntity guardianOf(GuardianFightManager manager) {
        if (manager == null || manager.getGuardianUniqueId() == null) return null;
        return GUARDIANS.get(manager.getGuardianUniqueId());
    }

    // =====================================================================
    // Boucle principale
    // =====================================================================

    public static void tickAll() {
        Arena.tickJobs();
        if (!Config.on()) return;
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server != null) Islands.tick(server);
        if (server != null && server.getTickCount() % 10 == 0) findLost();
        for (DraconicGuardianEntity guardian : guardians()) {
            if (!(guardian.level() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) continue; // monde figé (/tick freeze) : lui aussi
            if (!level.isPositionEntityTicking(guardian.blockPosition())) continue; // personne autour : le jeu l'a mis en pause, le combat aussi
            if (level.getGameTime() % 20 == 0 && forgotten(level, guardian)) {
                guardian.discard();
                continue;
            }
            if (Config.AVOID_ARENA.get() && guardian.getArenaOrigin() != null) {
                Airspace air = Airspace.of(level, guardian.getArenaOrigin());
                if (GUARDIANS.size() < 4 || level.getGameTime() % 4 == 0) air.tick(level);
            }
            if (phaseType(guardian) == PhaseType.DYING && guardian.getArenaOrigin() != null) {
                if (guardian.isAlive()) DeathBlast.bringHome(level, guardian, fight(guardian));
                DeathBlast.warn(level, guardian);
                if (Config.DEATH_EXPLOSION.get() && Config.BOSSBAR_PHASE.get() && guardian.getFightManager() != null) {
                    namePhase(guardian, guardian.getFightManager(), Component.translatableWithFallback("bossbar.betterchaosguardian.dying", "About to explode!")
                            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                }
            }
            if (!guardian.isAlive() || phaseType(guardian) == PhaseType.DYING) continue;
            GuardianFightManager manager = guardian.getFightManager();
            if (manager == null || manager.respawnState != null || guardian.getArenaOrigin() == null) continue;
            Fight fight = fight(guardian);
            if (Islands.of(level, guardian.getArenaOrigin()).asleep && !fight.asleep) {
                if (level.isPositionEntityTicking(guardian.getArenaOrigin())) Opening.sleep(level, guardian); // jamais vers un coin de monde pas encore chargé
                continue;
            }
            fight.freeTicks = phaseType(guardian) == PhaseType.START ? fight.freeTicks + 1 : 0;
            try {
                tick(level, guardian, manager, fight);
            } catch (Exception e) {
                ChaosRework.LOGGER.error("[Better Chaos Guardian] Erreur dans la boucle du combat : l'addon rend la main au comportement de base", e);
                releaseHold(guardian, fight);
                fight.attack = null;
                fight.specials.clear();
                fight.failed.add("all");
            }
            fight.velocity = fight.seen == null || fight.seen.distanceTo(guardian.position()) > 6 ? Vec3.ZERO : guardian.position().subtract(fight.seen);
            fight.seen = guardian.position();
            fight.seenYaw = guardian.getYRot();
            if (++fight.saveTimer >= 20) {
                fight.saveTimer = 0;
                save(guardian, fight);
            }
        }
    }

    /** Un Gardien d'un combat abandonné, resté dans un coin de monde pas chargé : un autre combat a pris sa place sur l'île. */
    private static boolean forgotten(ServerLevel level, DraconicGuardianEntity guardian) {
        if (!guardian.isAlive() || guardian.getArenaOrigin() == null) return false;
        GuardianFightManager manager = Respawn.managerAt(level, guardian.getArenaOrigin());
        if (manager == null) return false;
        return manager.respawnState != null || manager.getGuardianUniqueId() != null && !manager.getGuardianUniqueId().equals(guardian.getUUID());
    }

    private static void tick(ServerLevel level, DraconicGuardianEntity guardian, GuardianFightManager manager, Fight fight) {
        if (fight.failed.contains("all")) return;
        if (fight.hold == Fight.Hold.AWAKENING) { // rien d'autre pendant une apparition : ni attaque, ni ruines, ni chrono
            Opening.tick(level, guardian, fight);
            run(fight, "bossbar", () -> tickBossBar(level, guardian, manager, fight));
            return;
        }
        // Au retour sur l'île, les tours arrivent une par une : compter trop tôt ferait croire que des cristaux sont cassés, et sauter des étapes du combat.
        if (!fight.counted) {
            long now = net.minecraft.Util.getMillis();
            if (fight.waiting == 0) fight.waiting = now;
            if (!towersLoaded(level, manager) && now - fight.waiting < 60_000) return; // une minute au plus
            fight.counted = true;
            recount(manager);
        }
        List<ServerPlayer> players = countedPlayers(level, guardian);
        fight.livePlayers = fight.simulatedPlayers > 0 ? fight.simulatedPlayers : Math.max(1, players.size());
        Vec3 center = Vec3.atCenterOf(guardian.getArenaOrigin());

        // Début du combat et chrono (pause si aucun joueur n'est sur l'île)
        if (!fight.started) {
            if (players.isEmpty()) return;
            fight.started = true;
            fight.countedPlayers = Math.max(1, players.size());
            applyScaling(guardian, fight);
            Islands.opened(level, guardian.getArenaOrigin());
            log(fight, "Début du combat (" + fight.countedPlayers + " joueur(s))");
        }
        if (!arenaPlayers(level, guardian).isEmpty()) {
            fight.chronoTicks++;
            if (fight.finalPhase) fight.finalPhaseTicks++;
            else fight.crystalPhaseTicks++;
        }

        // Sécurité : si le Gardien est immobilisé sans raison, il reprend son comportement de base.
        PhaseType<?> phase = phaseType(guardian);
        if (phase == PhaseType.DYING) return;
        if (fight.hold == Fight.Hold.NONE && phase == PhaseType.HOVER) {
            guardian.getPhaseManager().setPhase(PhaseType.START);
        }

        run(fight, "target", () -> tickTarget(level, guardian, fight, players));
        run(fight, "charge", () -> tickCharge(level, guardian, fight));
        run(fight, "stun", () -> tickStunCheck(level, guardian, fight));
        run(fight, "hold", () -> tickHold(level, guardian, fight));
        run(fight, "flight", () -> tickFlight(level, guardian, fight));
        run(fight, "bossbar", () -> tickBossBar(level, guardian, manager, fight));
        run(fight, "ruins", () -> tickRuins(level, guardian, fight));
        run(fight, "gesture", () -> tickGesture(level, guardian, fight));

        if (!fight.finalPhase) {
            run(fight, "crystals", () -> tickCrystals(level, guardian, manager, fight));
            run(fight, "multistage", () -> tickMultistage(guardian, manager, fight));
            run(fight, "beacon", () -> tickBeacon(level, guardian, manager, fight, center));
            if (manager.getNumAliveCrystals() <= 0 && !fight.multistagePending && !fight.multistageRunning) {
                startFinalPhase(level, guardian, fight);
            }
        } else {
            run(fight, "anchors", () -> tickAnchors(level, guardian, fight, center));
        }
        run(fight, "final_attacks", () -> SpecialAttacks.tick(level, guardian, fight));
        run(fight, "ground", () -> tickGroundAttacks(level, guardian, fight));
        run(fight, "laser", () -> tickLaserRule(level, guardian, manager, fight));
        run(fight, "bossbar", () -> tickBossBar(level, guardian, fight));
        run(fight, "laser_effect", () -> tickLaser(level, guardian, fight));
        boolean free = fight.hold == Fight.Hold.NONE && phaseType(guardian) != PhaseType.CHARGE_PLAYER;
        if (free) run(fight, "flight_smooth", () -> smoothFlight(guardian, fight));
        else {
            fight.glide = fight.velocity;
            fight.turning = 0;
        }
        if (Config.AVOID_ARENA.get() && fight.hold == Fight.Hold.NONE && fight.dash == null) run(fight, "airspace", () -> Airspace.of(level, guardian.getArenaOrigin()).keepAbove(guardian, fight));
    }

    /** Ce que sa vitesse et sa rotation peuvent changer par tick en vol libre. */
    private static final double GLIDE = 0.13;
    private static final float TURN = 1.3F, TURN_MAX = 7.5F;

    /** Entre deux attaques, le vol de DE démarre, s'arrête et tourne d'un coup : ici, tout s'enchaîne. */
    private static void smoothFlight(DraconicGuardianEntity guardian, Fight fight) {
        if (fight.seen == null) return;
        Vec3 move = guardian.position().subtract(fight.seen);
        if (move.length() > 6) {
            fight.glide = Vec3.ZERO;
            return;
        }
        Vec3 change = move.subtract(fight.glide);
        fight.glide = fight.glide.add(change.length() > GLIDE ? change.normalize().scale(GLIDE) : change);
        Vec3 pos = fight.seen.add(fight.glide);
        guardian.setPos(pos.x, pos.y, pos.z);
        float turn = Mth.clamp(Mth.wrapDegrees(guardian.getYRot() - fight.seenYaw), -TURN_MAX, TURN_MAX);
        fight.turning += Mth.clamp(turn - fight.turning, -TURN, TURN);
        guardian.setYRot(fight.seenYaw + fight.turning);
    }

    /** Vrai quand le Gardien est tenu par une de nos scènes ou attaques : DE ne doit ni le déplacer ni le tourner. */
    public static boolean holds(DraconicGuardianEntity guardian) {
        if (guardian == null || guardian.level().isClientSide || !Config.on()) return false;
        Fight fight = FIGHTS.get(guardian.getUUID());
        return fight != null && fight.hold != Fight.Hold.NONE && !fight.failed.contains("all");
    }

    /** Vrai pendant une apparition ou une dernière course : il traverse tout sans rien casser ni blesser personne. */
    public static boolean harmless(DraconicGuardianEntity guardian) {
        if (guardian == null || guardian.level().isClientSide || !Config.on()) return false;
        Fight fight = FIGHTS.get(guardian.getUUID());
        return fight != null && (fight.hold == Fight.Hold.AWAKENING || fight.homeTicks > 0);
    }

    /** Le temps que les anciennes ruines rentrent dans le sol, puis celui que les nouvelles mettent à sortir. */
    private static final int RUINS_GAP = 50, RUINS_RISE = 70;

    /**
     * Les ruines suivent les phases : cristaux, vol, enchaîné au sol, puis de nouveau vol... À la fin d'une phase elles rentrent dans
     * le sol ; au début de la suivante, d'autres sortent à des places tirées au hasard, jamais sur une ancre.
     */
    private static void tickRuins(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (!Config.COVERS.get()) return;
        BlockPos origin = guardian.getArenaOrigin();
        int phase = fight.hold == Fight.Hold.LOWERED ? 3 : fight.finalPhase ? 2 : 1;
        if (phase != fight.ruinsPhase) {
            fight.ruinsPhase = phase;
            fight.ruinsRising = 0;
            fight.ruinsDelay = Arena.sinkCovers(level, origin, fight.finalPhase) ? RUINS_GAP : 1;
            save(guardian, fight);
        }
        if (fight.ruinsRising > 0) fight.ruinsRising--;
        if (fight.ruinsDelay <= 0 || --fight.ruinsDelay > 0) return;
        fight.ruinsRising = RUINS_RISE;
        Arena.raise(level, origin, RANDOM, Config.COVER_COUNT.get(), fight.finalPhase ? fight.anchors : List.of(), Config.ANCHOR_RADIUS.get() + 1);
    }

    /** Lance une mécanique ; si elle plante, elle s'arrête pour ce combat et le Gardien reprend son comportement de base. */
    private static void run(Fight fight, String name, Runnable mechanic) {
        if (fight.failed.contains(name)) return;
        try {
            mechanic.run();
        } catch (Exception e) {
            fight.failed.add(name);
            ChaosRework.LOGGER.error("[Better Chaos Guardian] La mécanique « {} » a échoué et est désactivée pour ce combat", name, e);
        }
    }

    static PhaseType<?> phaseType(DraconicGuardianEntity guardian) {
        IPhase phase = guardian.getPhaseManager().getCurrentPhase();
        return phase == null ? null : phase.getType();
    }

    /** Le Gardien est « libre » : il tourne autour de l'île sans attaque en cours. */
    /** Laser de DE en charge ou en cours : rien ne s'y ajoute, il faut déjà s'abriter. */
    static boolean usingLaser(DraconicGuardianEntity guardian) {
        return phaseType(guardian) == PhaseType.LASER_BEAM;
    }

    static boolean isFree(DraconicGuardianEntity guardian, Fight fight) {
        return phaseType(guardian) == PhaseType.START && fight.hold == Fight.Hold.NONE;
    }

    private static Vec3 perchPoint(DraconicGuardianEntity guardian) {
        return Vec3.atCenterOf(guardian.getArenaOrigin().above(DE_PERCH_HEIGHT));
    }

    /** Envoie le Gardien au perchage central avec son propre déplacement, puis lance l'attaque demandée (comme DE). */
    private static void approachAndAttack(DraconicGuardianEntity guardian, PhaseType<?> attack) {
        guardian.getPhaseManager().setPhase(PhaseType.APPROACH_POSITION)
                .setTargetLocation(perchPoint(guardian))
                .setNextPhase(attack);
    }

    // =====================================================================
    // Joueurs
    // =====================================================================

    public static double arenaRadius() {
        int r = Config.ARENA_RADIUS.get();
        return r > 0 ? r : DEConfig.chaosIslandSize;
    }

    private static double countRadius() {
        int r = Config.COUNT_RADIUS.get();
        return r > 0 ? r : arenaRadius();
    }

    private static boolean validPlayer(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && (!p.isCreative() || TESTERS.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime());
    }

    private static List<ServerPlayer> playersWithin(ServerLevel level, DraconicGuardianEntity guardian, double radius) {
        BlockPos o = guardian.getArenaOrigin();
        List<ServerPlayer> list = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - (o.getX() + 0.5), dz = p.getZ() - (o.getZ() + 0.5);
            if (validPlayer(p) && dx * dx + dz * dz <= radius * radius) list.add(p);
        }
        return list;
    }

    public static List<ServerPlayer> countedPlayers(ServerLevel level, DraconicGuardianEntity guardian) {
        return playersWithin(level, guardian, countRadius());
    }

    static List<ServerPlayer> arenaPlayers(ServerLevel level, DraconicGuardianEntity guardian) {
        return playersWithin(level, guardian, arenaRadius());
    }

    static ServerPlayer player(ServerLevel level, UUID id) {
        if (id == null) return null;
        Player p = level.getPlayerByUUID(id);
        return p instanceof ServerPlayer sp && validPlayer(sp) ? sp : null;
    }

    // =====================================================================
    // Multijoueur
    // =====================================================================

    private static void applyScaling(DraconicGuardianEntity guardian, Fight fight) {
        AttributeInstance health = guardian.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) return;
        float ratio = guardian.getHealth() / Math.max(1, guardian.getMaxHealth());
        health.removeModifier(HEALTH_MODIFIER);
        if (Config.on() && Config.SCALING_ENABLED.get()) {
            double pct = Config.percentByPlayers(Config.HEALTH_BY_PLAYERS, Config.HEALTH_EXTRA, fight.countedPlayers);
            health.addPermanentModifier(new AttributeModifier(HEALTH_MODIFIER, pct / 100.0 - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        guardian.setHealth(ratio * guardian.getMaxHealth());
    }

    private static double shieldMultiplier(Fight fight) {
        if (!Config.SCALING_ENABLED.get()) return 1;
        return Math.max(0.01, Config.percentByPlayers(Config.SHIELD_BY_PLAYERS, Config.SHIELD_EXTRA, fight.countedPlayers) / 100.0);
    }

    static double damageMultiplier(Fight fight) {
        if (!Config.SCALING_ENABLED.get()) return 1;
        return Config.percentByPlayers(Config.DAMAGE_BY_PLAYERS, Config.DAMAGE_EXTRA, fight.countedPlayers) / 100.0;
    }

    /** Dégâts reçus par le Gardien (appelé par le mixin, avant le traitement de DE). */
    public static float modifyIncomingDamage(DraconicGuardianEntity guardian, DamageSource source, float damage) {
        if (!Config.on() || guardian.level().isClientSide) return damage;
        Fight fight = FIGHTS.get(guardian.getUUID());
        GuardianFightManager manager = guardian.getFightManager();
        if (fight != null && fight.hold == Fight.Hold.AWAKENING) { // la scène d'ouverture ne se gâche pas, mais un coup réveille le dormeur
            if (damage > 0 && source.getEntity() instanceof Player) fight.roused = true;
            return 0;
        }
        if (fight == null || manager == null || manager.getNumAliveCrystals() > 0) return damage;
        double d = damage;
        if (fight.hold == Fight.Hold.STUNNED) d *= 1 + Config.STUN_DAMAGE_BONUS.get() / 100.0;
        if (guardian.getShieldPower() > 0) d /= shieldMultiplier(fight);
        if (source.getEntity() instanceof ServerPlayer p) fight.damage.merge(p.getUUID(), d, Double::sum);
        return (float) d;
    }

    /** Dégâts reçus par un joueur (événement NeoForge). */
    public static float modifyOutgoingDamage(Player target, DamageSource source, float amount) {
        if (!Config.on() || !(source.getEntity() instanceof DraconicGuardianEntity guardian)) return amount;
        Fight fight = FIGHTS.get(guardian.getUUID());
        if (fight == null) return amount;
        if (fight.stunCheck > 0 && source.is(DEDamage.GUARDIAN)) fight.chargeHit = true;
        double damage = amount * damageMultiplier(fight);
        if (damage <= 0) return (float) damage;
        damage = Math.max(damage, Config.HIT_MIN.get());
        return (float) (Config.HIT_MAX.get() > 0 ? Math.min(damage, Config.HIT_MAX.get()) : damage);
    }

    /** Attaque de base demandée trop tôt après la précédente (appelé par le mixin) : DE la redemande au tick suivant. */
    public static boolean baseAttackTooSoon(DraconicGuardianEntity guardian) {
        if (guardian == null || !Config.on() || guardian.level().isClientSide) return false;
        Fight fight = FIGHTS.get(guardian.getUUID());
        if (fight == null || !fight.started || fight.failed.contains("all")) return false;
        return fight.freeTicks < seconds(Config.BASE_ATTACK_GAP.at(fight.livePlayers));
    }

    // =====================================================================
    // Phases de DE
    // =====================================================================

    public static void onPhaseChanged(DraconicGuardianEntity guardian, PhaseType<?> previous, PhaseType<?> next) {
        if (!Config.on()) return;
        if (guardian.getArenaOrigin() == null || guardian.getFightManager() == null) return; // il est en train d'être relu depuis la sauvegarde : il ne sait pas encore où il est
        Fight fight = FIGHTS.get(guardian.getUUID());
        if (fight == null) return;
        phaseGesture(guardian, fight, next);
        if (next == PhaseType.CHARGE_PLAYER) {
            fight.chargeTicks = 0;
            fight.chargeHit = false;
        }
        fight.dash = null;
        fight.dashTicks = 0;
        fight.dashSpeed = 0;
        if (previous == PhaseType.CHARGE_PLAYER && fight.chargeTicks >= MIN_CHARGE_TICKS) {
            fight.stunCheck = 2; // on attend la fin du tick : le coup réussi est appliqué juste après le changement de phase
        }
        if (next == PhaseType.GROUND_EFFECTS && fight.multistagePending) {
            fight.multistagePending = false;
            fight.multistageRunning = true;
        }
        if (previous == PhaseType.GROUND_EFFECTS && fight.multistageRunning) {
            fight.multistageRunning = false;
            fight.extraFireballPercent = 0;
        }
        fight.laserTicks = 0;
        if (previous == PhaseType.LASER_BEAM && guardian.level() instanceof ServerLevel level) for (int slot : new int[]{58, 59, 61}) Effect.remove(level, Effect.slot(guardian, slot));
        fight.dashOut = 0;
        if (previous == PhaseType.LASER_BEAM && fight.beaconLaserActive) {
            fight.beaconLaserActive = false;
            fight.beaconCooldown = seconds(Config.BEACON_COOLDOWN.get());
            fight.beaconProgress = 0;
            fight.beaconWaveSpawned = false;
        }
    }

    /** Le corps suit aussi les attaques d'origine de Draconic Evolution. */
    private static void phaseGesture(DraconicGuardianEntity guardian, Fight fight, PhaseType<?> next) {
        if (!(guardian.level() instanceof ServerLevel level)) return;
        ServerPlayer target = player(level, fight.target);
        if (target == null) target = arenaPlayers(level, guardian).stream().findFirst().orElse(null);
        fight.charged = false;
        boolean before = fight.phaseGesture;
        fight.phaseGesture = true;
        if (next == PhaseType.LASER_BEAM || next == PhaseType.ARIAL_BOMBARD || next == PhaseType.GROUND_EFFECTS) ownGesture(guardian, Gesture.CHARGE, 1200, target, null, 0, 0);
        else if (next == PhaseType.BOMBARD_PLAYER) ownGesture(guardian, Gesture.VOLLEY, 1200, target, null, 0, 0);
        else if (next == PhaseType.CHARGE_PLAYER) ownGesture(guardian, Gesture.RAM, 1200, target, null, DASH_WIND, 0);
        else {
            fight.phaseGesture = false;
            if (before && GuardianMotion.altitude(guardian) > 0) stalk(level, guardian, fight);
            else if (before) rest(guardian);
        }
    }

    /** Charge finie : la posture passe de « il se ramasse » à « il tire ». */
    private static void tickGesture(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (fight.charged || !fight.phaseGesture || !(guardian.getPhaseManager().getCurrentPhase() instanceof ChargeUpPhase charge) || !charge.isCharged()) return;
        fight.charged = true;
        ServerPlayer target = player(level, fight.target);
        if (charge instanceof LaserBeamPhase laser) {
            Player aimed = ((LaserBeamPhaseAccessor) laser).chaosrework$getTarget();
            ownGesture(guardian, Gesture.BEAM, 1200, aimed != null ? aimed : target, null, 0, 0);
        } else if (phaseType(guardian) == PhaseType.ARIAL_BOMBARD) ownGesture(guardian, Gesture.VOLLEY, 1200, target, null, 0, 0);
        else ownGesture(guardian, Gesture.RAIN, 60, null, null, 0, 0);
    }

    /** Geste d'une attaque qui s'ajoute à ce qu'il fait : seulement s'il n'est pas déjà occupé de tout son corps. */
    static void gesture(DraconicGuardianEntity guardian, Fight fight, Gesture gesture, float ticks, Entity follow, Vec3 look) {
        if (fight.phaseGesture || fight.hold != Fight.Hold.NONE || fight.attack != null) return;
        ownGesture(guardian, gesture, ticks, follow, look, 0, 0);
    }

    static void ownGesture(DraconicGuardianEntity guardian, Gesture gesture, float ticks, Entity follow, Vec3 look, float value, float rate) {
        MotionPacket.play(guardian, gesture, Math.max(1, ticks), follow, look, value, rate);
    }

    /** Retour au vol normal. */
    static void rest(DraconicGuardianEntity guardian) {
        if (GuardianMotion.gesture(guardian) != Gesture.NONE) ownGesture(guardian, Gesture.NONE, 1, null, null, 0, 0);
    }

    /** Début d'un laser : cible (joueur de la balise, cible marquée ou hasard) et durée de charge. */
    public static void onLaserInit(LaserBeamPhase phase) {
        DraconicGuardianEntity guardian = ((PhaseAccessor) phase).chaosrework$getGuardian();
        if (guardian == null || guardian.level().isClientSide) return;
        ChargeUpPhaseAccessor charge = (ChargeUpPhaseAccessor) phase;
        int base = BASE_LASER_CHARGE.computeIfAbsent(phase, p -> charge.chaosrework$getRequiredChargeTime());
        charge.chaosrework$setRequiredChargeTime(base);
        if (!Config.on() || !(guardian.level() instanceof ServerLevel level)) return;
        Fight fight = fight(guardian);
        Player target = null;
        if (fight.beaconLaserPending) {
            target = player(level, fight.beaconPlayer);
            fight.beaconLaserPending = false;
            fight.beaconLaserActive = true;
            if (fight.beaconSecondHalf) {
                charge.chaosrework$setRequiredChargeTime(Math.max(1, (int) Math.round(base * Config.LASER_CHARGE_MULT.get())));
            }
        } else if (Config.TARGET_SWITCH_ENABLED.get()) {
            target = player(level, fight.target);
        }
        // DE garde l'ancienne cible d'un laser à l'autre ; null = DE choisit au hasard, comme prévu à l'origine.
        ((LaserBeamPhaseAccessor) phase).chaosrework$setTarget(target);
    }

    /** Un mur ne protège du grand laser que s'il est entre le joueur et la gueule qu'on voit, pas entre lui et le milieu du corps. */
    public static ClipContext laserSight(LaserBeamPhase phase, ClipContext original) {
        DraconicGuardianEntity guardian = ((PhaseAccessor) phase).chaosrework$getGuardian();
        if (!Config.on() || guardian == null || guardian.level().isClientSide) return original;
        return new ClipContext(head(guardian), original.getTo(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, guardian);
    }

    /** Dessine le grand laser à ce tick ; faux : c'est à DE de le faire. */
    public static boolean onLaserBeam(LaserBeamPhase phase, Vec3 end) {
        DraconicGuardianEntity guardian = ((PhaseAccessor) phase).chaosrework$getGuardian();
        if (!Config.on() || !Config.BRIGHT_EFFECTS.get() || guardian == null || !(guardian.level() instanceof ServerLevel level)) return false;
        Fight fight = fight(guardian);
        double power = Mth.clamp((phase.getBeamCharge() - 0.5) * 2, 0, 1), over = phase.fireSecondary() ? Mth.clamp(phase.getSecondaryCharge(), 0, 1) : 0;
        if (power <= 0.02) Signs.play(level, Config.LOCK_FIRE_SIGN, head(guardian), 10f, 0.6f);
        if (over > 0 && fight.laserOver <= 0) { // la surcharge : le rayon claque et vire au blanc
            Effect.blast(level, head(guardian), 7, Effect.MAGENTA, 12);
            Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, head(guardian), 10f, 1.4f);
        }
        if (level.getGameTime() % 2 == 0 || fight.laserPower <= 0) {
            Player target = ((LaserBeamPhaseAccessor) phase).chaosrework$getTarget();
            boolean hit = target == null || target.getBoundingBox().getCenter().distanceTo(end) > 0.7;
            Effect.torrent(level, Effect.slot(guardian, 61), guardian, hit ? null : target, end, fight.laserPower, power, Math.max(0, fight.laserOver), over, hit, 5);
            if (hit && level.getGameTime() % 10 == 0) Effect.cracks(level, end, 5, Effect.RED, 50);
            fight.laserPower = power;
            fight.laserOver = over;
        }
        return true;
    }

    /** Avant le tir : l'énergie grossit dans sa gueule, puis une visée te suit pendant que le rayon s'amorce. */
    private static void tickLaser(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (!(guardian.getPhaseManager().getCurrentPhase() instanceof LaserBeamPhase laser)) return;
        if (fight.laserTicks++ == 0) {
            int charge = ((ChargeUpPhaseAccessor) laser).chaosrework$getRequiredChargeTime();
            fight.laserPower = fight.laserOver = 0;
            Effect.orb(level, Effect.slot(guardian, 58), guardian, 0.3, 2.4, Effect.RED, charge + 62);
        }
        if (laser.isCharged() && laser.getBeamCharge() < 0.5 && level.getGameTime() % 4 == 0) {
            Player target = ((LaserBeamPhaseAccessor) laser).chaosrework$getTarget();
            double k = laser.getBeamCharge() * 2;
            if (target != null) Effect.sight(level, Effect.slot(guardian, 59), head(guardian), target.getBoundingBox().getCenter(), guardian, target, 0.15 + 0.6 * k, 0.2 + 0.6 * k, Effect.RED, 7);
        }
    }

    /** Une boule de feu explose. */
    public static void onFireball(GuardianProjectileEntity ball) {
        if (!Config.on() || !(ball.level() instanceof ServerLevel level) || !(ball.getOwner() instanceof DraconicGuardianEntity)) return;
        Vec3 at = ball.position();
        Effect.blast(level, at.add(0, 0.4, 0), 4.6, Effect.ORANGE, 12);
        double ground = floor(level, at.x, at.z, at.y);
        if (Math.abs(at.y - ground) < 2.5) Effect.cracks(level, new Vec3(at.x, ground, at.z), 3.6, Effect.MAGENTA, 36);
    }

    /** Pendant le rabaissement, le Gardien reste vulnérable (anchor_keeps_vulnerable). */
    public static boolean forceVulnerable(DraconicGuardianEntity guardian) {
        if (guardian == null || !Config.on() || !Config.ANCHOR_KEEPS_VULNERABLE.get()) return false;
        Fight fight = FIGHTS.get(guardian.getUUID());
        return fight != null && fight.hold == Fight.Hold.LOWERED;
    }

    /** Cible marquée imposée aux attaques de base. */
    public static Player overrideTarget(DraconicGuardianEntity guardian, Player original) {
        if (guardian == null || !Config.on() || !Config.TARGET_SWITCH_ENABLED.get() || !(guardian.level() instanceof ServerLevel level)) return original;
        Fight fight = FIGHTS.get(guardian.getUUID());
        if (fight == null) return original;
        ServerPlayer marked = player(level, fight.target);
        return marked != null ? marked : original;
    }

    /** Nombre de boules de feu en plus pour une volée de l'attaque multi-étapes. */
    public static int extraFireballs(DraconicGuardianEntity guardian) {
        if (guardian == null || !Config.on()) return 0;
        Fight fight = FIGHTS.get(guardian.getUUID());
        if (fight == null || !fight.multistageRunning || fight.extraFireballPercent <= 0) return 0;
        double extra = fight.extraFireballPercent / 100.0;
        int count = (int) Math.floor(extra);
        if (RANDOM.nextDouble() < extra - count) count++;
        return count;
    }

    // =====================================================================
    // Phase cristaux
    // =====================================================================

    private static int totalCrystals(GuardianFightManager manager) {
        int c = Config.CRYSTAL_COUNT.get();
        return c > 0 ? c : manager.getCrystalPositions().size();
    }

    private static int destroyedCrystals(GuardianFightManager manager) {
        return Math.max(0, totalCrystals(manager) - manager.getNumAliveCrystals());
    }

    private static GuardianCrystalEntity activeCrystal(ServerLevel level, Fight fight) {
        if (fight.activeCrystal == null) return null;
        Entity e = level.getEntity(fight.activeCrystal);
        return e instanceof GuardianCrystalEntity c && c.isAlive() ? c : null;
    }

    /** active_crystal_only : bloque la coupure du lien d'un cristal non actif (appelé par le mixin). */
    public static boolean blockCrystalDestabilize(GuardianFightManager manager, GuardianCrystalEntity crystal, DamageSource source) {
        if (!Config.on() || !Config.ACTIVE_CRYSTAL_ONLY.get()) return false;
        DraconicGuardianEntity guardian = guardianOf(manager);
        if (guardian == null) return false;
        Fight fight = FIGHTS.get(guardian.getUUID());
        if (fight == null || fight.failed.contains("crystals") || fight.failed.contains("all")) return false;
        boolean destabilizing = source.getEntity() instanceof DraconicGuardianEntity
                || (DEConfig.chaoticBypassCrystalShield && DEDamage.getDamageLevel(source) == com.brandon3055.brandonscore.api.TechLevel.CHAOTIC);
        return destabilizing && !crystal.getUUID().equals(fight.activeCrystal);
    }

    public static void onCrystalDestroyed(GuardianFightManager manager, GuardianCrystalEntity crystal) {
        if (!Config.on()) return;
        DraconicGuardianEntity guardian = guardianOf(manager);
        if (guardian == null) return;
        Fight fight = fight(guardian);
        if (crystal.getUUID().equals(fight.activeCrystal)) {
            fight.activeCrystal = null;
            fight.nextCrystalDelay = seconds(Config.NEXT_CRYSTAL_DELAY.get());
            resetBeacon(fight);
        }
    }

    private static void resetBeacon(Fight fight) {
        fight.beaconPos = null;
        fight.beaconFor = null;
        fight.beaconProgress = 0;
        fight.beaconCooldown = 0;
        fight.beaconLaserPending = false;
        fight.beaconWaveSpawned = false;
    }

    private static void tickCrystals(ServerLevel level, DraconicGuardianEntity guardian, GuardianFightManager manager, Fight fight) {
        GuardianCrystalEntity active = activeCrystal(level, fight);
        if (active == null && fight.activeCrystal != null) {
            // Le cristal actif a disparu autrement (commande, autre mod) : on en choisit un autre.
            fight.activeCrystal = null;
            fight.nextCrystalDelay = seconds(Config.NEXT_CRYSTAL_DELAY.get());
            resetBeacon(fight);
        }
        if (active == null) {
            if (fight.nextCrystalDelay > 0) {
                fight.nextCrystalDelay--;
                return;
            }
            List<GuardianCrystalEntity> alive = manager.getCrystals().stream().filter(Entity::isAlive).toList();
            if (alive.isEmpty()) return;
            List<BlockPos> order = manager.getCrystalPositions();
            GuardianCrystalEntity chosen;
            if (Config.ACTIVE_CRYSTAL_SELECTION.get() == Config.Selection.sequential) {
                chosen = alive.stream().min(Comparator.comparingInt(c -> indexOf(order, c))).orElse(alive.get(0));
            } else {
                chosen = alive.get(RANDOM.nextInt(alive.size()));
            }
            fight.activeCrystal = chosen.getUUID();
            resetBeacon(fight);
            active = chosen;
            Arena.raiseBase(level, guardian.getArenaOrigin(), chosen.blockPosition());
        }
        if (level.getGameTime() % 10 == 0) {
            Vec3 p = active.position();
            Signs.burst(level, Config.ACTIVE_CRYSTAL_SIGN, p.add(0, 2.5, 0), 8, 0.4, 0.02);
            Signs.play(level, Config.ACTIVE_CRYSTAL_SIGN, p, 4f, 1f);
            Effect.column(level, Effect.slot(guardian, 0), p.add(0, 2, 0), 2.5, 2.5, 70, Effect.MAGENTA, 25);
        }
    }

    private static int indexOf(List<BlockPos> order, GuardianCrystalEntity crystal) {
        int best = 0;
        double bestDist = Double.MAX_VALUE;
        for (int i = 0; i < order.size(); i++) {
            double d = order.get(i).distToCenterSqr(crystal.position());
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        return best;
    }

    /** Règle du pilier actif : un laser bloqué par le pilier actif coupe le lien du cristal actif. */
    private static void tickLaserRule(ServerLevel level, DraconicGuardianEntity guardian, GuardianFightManager manager, Fight fight) {
        if (!(guardian.getPhaseManager().getCurrentPhase() instanceof LaserBeamPhase laser) || laser.getBeamCharge() < 0.5F) return;
        GuardianCrystalEntity active = activeCrystal(level, fight);
        if (active == null || active.getUnstableTime() > 0) return;
        Player target = ((LaserBeamPhaseAccessor) laser).chaosrework$getTarget();
        if (target == null) return;
        float rotation = (guardian.getYRot() - 90.0F) / 360.0F * (float) Math.PI * 2.0F;
        Vec3 head = guardian.position().add(Mth.cos(rotation) * DE_HEAD_OFFSET, 0, Mth.sin(rotation) * DE_HEAD_OFFSET);
        Vec3 to = target.getBoundingBox().getCenter();
        BlockHitResult hit = level.clip(new ClipContext(head, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, guardian));
        if (hit.getType() == HitResult.Type.MISS) return;
        Vec3 p = hit.getLocation();
        Vec3 c = active.position();
        double dx = p.x - c.x, dz = p.z - c.z;
        double r = Config.ACTIVE_PILLAR_HIT_RADIUS.get();
        if (dx * dx + dz * dz <= r * r && p.y <= c.y + r) {
            active.destabilize();
        }
    }

    // =====================================================================
    // Attaque multi-étapes
    // =====================================================================

    /** Nombre de Withers à tuer au début de l'attaque multi-étapes (base : valeur tirée par DE). */
    public static int multistageWithers(int base) {
        if (!Config.on()) return base;
        int min = Math.min(Config.MULTISTAGE_WITHERS_MIN.get(), Config.MULTISTAGE_WITHERS_MAX.get());
        int max = Math.max(Config.MULTISTAGE_WITHERS_MIN.get(), Config.MULTISTAGE_WITHERS_MAX.get());
        return min + RANDOM.nextInt(max - min + 1);
    }

    private static void tickMultistage(DraconicGuardianEntity guardian, GuardianFightManager manager, Fight fight) {
        if (!Config.MULTISTAGE_ENABLED.get()) return;
        int destroyed = destroyedCrystals(manager);
        List<int[]> pairs = Config.multistagePairs();
        boolean crossed = false;
        int extra = 0;
        for (int i = 0; i < pairs.size() && i < 31; i++) {
            if (destroyed >= pairs.get(i)[0] && (fight.multistageMask & (1 << i)) == 0) {
                fight.multistageMask |= 1 << i;
                crossed = true;
                extra = Math.max(extra, pairs.get(i)[1]);
            }
        }
        if (crossed) {
            fight.multistagePending = true;
            fight.extraFireballPercent = extra;
        }
        if (fight.multistagePending && isFree(guardian, fight)) {
            approachAndAttack(guardian, PhaseType.GROUND_EFFECTS);
        }
    }

    public static void forceMultistage(DraconicGuardianEntity guardian) {
        Fight fight = fight(guardian);
        fight.multistagePending = true;
        fight.extraFireballPercent = 0;
        if (isFree(guardian, fight)) approachAndAttack(guardian, PhaseType.GROUND_EFFECTS);
    }

    /** Fréquence des lasers spontanés et retrait du déclenchement aléatoire de l'attaque multi-étapes. */
    public static void applyPhaseWeights() {
        PhaseType.initPhaseWeights();
        if (!Config.on()) return;
        PhaseType.NORMAL_WEIGHTED = reweight(PhaseType.NORMAL_WEIGHTED);
        PhaseType.AGGRESSIVE_WEIGHTED = reweight(PhaseType.AGGRESSIVE_WEIGHTED);
    }

    private static SimpleWeightedRandomList<PhaseType<?>> reweight(SimpleWeightedRandomList<PhaseType<?>> base) {
        SimpleWeightedRandomList.Builder<PhaseType<?>> builder = SimpleWeightedRandomList.builder();
        int added = 0;
        for (WeightedEntry.Wrapper<PhaseType<?>> entry : base.unwrap()) {
            PhaseType<?> type = entry.data();
            int weight = entry.getWeight().asInt();
            if (type == PhaseType.LASER_BEAM) weight = (int) Math.round(weight * Config.SPONTANEOUS_LASER_MULT.get());
            if (type == PhaseType.GROUND_EFFECTS && Config.MULTISTAGE_ENABLED.get()) weight = 0;
            if (weight > 0) {
                builder.add(type, weight);
                added++;
            }
        }
        return added > 0 ? builder.build() : base;
    }

    // =====================================================================
    // Balises
    // =====================================================================

    private static void tickBeacon(ServerLevel level, DraconicGuardianEntity guardian, GuardianFightManager manager, Fight fight, Vec3 center) {
        if (!Config.BEACONS_ENABLED.get()) return;
        // Laser demandé : le Gardien part au perchage dès qu'il est libre.
        if (fight.beaconLaserPending) {
            if (player(level, fight.beaconPlayer) == null) {
                fight.beaconLaserPending = false;
            } else if (isFree(guardian, fight) && !fight.multistagePending) {
                approachAndAttack(guardian, PhaseType.LASER_BEAM);
            }
            return;
        }
        if (fight.beaconLaserActive || fight.multistagePending || fight.multistageRunning) return;
        GuardianCrystalEntity active = activeCrystal(level, fight);
        if (active == null) return;
        if (fight.beaconCooldown > 0) {
            fight.beaconCooldown--;
            return;
        }
        int crystalNumber = destroyedCrystals(manager) + 1;
        boolean secondHalf = crystalNumber >= Config.SECOND_HALF_STARTS_AT.get();
        if (fight.beaconPos == null || !active.getUUID().equals(fight.beaconFor)) {
            fight.beaconPos = secondHalf ? farBeacon(level, guardian, active, center) : nearBeacon(level, guardian, active, center);
            fight.beaconFor = active.getUUID();
            fight.beaconSecondHalf = secondHalf;
            fight.beaconWaveSpawned = false;
        }
        Vec3 pos = fight.beaconPos;
        double radius = Config.BEACON_RADIUS.get();
        List<ServerPlayer> inside = playersInZone(level, guardian, pos, radius);
        double required = Math.max(Config.BEACON_MIN_CHARGE.get(),
                Config.BEACON_CHARGE.get() - Math.max(0, inside.size() - 1) * Config.BEACON_REDUCTION.get());
        if (!inside.isEmpty()) {
            fight.beaconProgress += 1.0 / 20;
            if (fight.beaconSecondHalf && !fight.beaconWaveSpawned && Config.WAVE_DURING_BEACON.get()) {
                fight.beaconWaveSpawned = true;
                spawnWithers(level, guardian, fight, pos, Config.SECOND_HALF_WITHERS.count(fight.livePlayers));
            }
        } else {
            fight.beaconProgress = Math.max(0, fight.beaconProgress - Config.BEACON_DECAY.get() / 20);
        }
        // Signe : cercle au sol, colonne qui monte avec la charge.
        if (level.getGameTime() % 5 == 0) {
            Signs.ring(level, Config.BEACON_SIGN, pos.add(0, 0.2, 0), radius, Mth.clamp((int) (radius * 8), 8, 48));
            double progress = required <= 0 ? 1 : Math.min(1, fight.beaconProgress / required);
            Effect.zone(level, Effect.slot(guardian, 1), pos, radius, 0, Math.PI, progress, progress, true, Effect.CYAN, 12, Effect.FLAT);
            Effect.column(level, Effect.slot(guardian, 2), pos, 1.2 + progress * 2, 1.2 + progress * 2, 45, Effect.CYAN, 12);
            for (double y = 0; y <= progress * 6; y += 0.5) Signs.burst(level, Config.BEACON_SIGN, pos.add(0, y, 0), 1, 0.05, 0);
        }
        if (fight.beaconProgress >= required) {
            fight.beaconProgress = 0;
            ServerPlayer charger = inside.isEmpty() ? null : inside.get(0);
            if (charger == null) return;
            inside.forEach(p -> fight.chargers.add(p.getUUID()));
            fight.beaconPlayer = charger.getUUID();
            fight.beaconLaserPending = true;
            Signs.play(level, Config.BEACON_SIGN, pos, 4f, 1f);
        }
    }

    private static List<ServerPlayer> playersInZone(ServerLevel level, DraconicGuardianEntity guardian, Vec3 pos, double radius) {
        List<ServerPlayer> list = new ArrayList<>();
        double vertical = Math.max(2, radius);
        for (ServerPlayer p : arenaPlayers(level, guardian)) {
            double dx = p.getX() - pos.x, dz = p.getZ() - pos.z;
            if (dx * dx + dz * dz <= radius * radius && Math.abs(p.getY() - pos.y) <= vertical) list.add(p);
        }
        return list;
    }

    static int surface(ServerLevel level, double x, double z) {
        return fr.chaostemple.arena.Relief.surface(level, x, z, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z)));
    }

    /** Sol qui porte le Gardien : la hauteur la plus courante sous ses pattes et son ventre, pas celle d'un gravat isolé sous son centre. */
    static int stand(ServerLevel level, double x, double z) {
        int[] tops = new int[9];
        tops[8] = surface(level, x, z);
        for (int i = 0; i < 8; i++) {
            double r = i % 2 == 0 ? 4 : 6.5;
            tops[i] = surface(level, x + Math.cos(i * Math.PI / 4) * r, z + Math.sin(i * Math.PI / 4) * r);
        }
        java.util.Arrays.sort(tops);
        return tops[4];
    }

    /** Sol sous les pieds d'un joueur proche de cette hauteur : sous une tour flottante, le vrai sol et non le sommet de la tour. */
    static int floor(ServerLevel level, double x, double z, double nearY) {
        int top = surface(level, x, z);
        if (top <= nearY + 4) return top;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = Mth.floor(nearY) + 2; y > nearY - 16; y--) {
            pos.set(Mth.floor(x), y - 1, Mth.floor(z));
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return y;
        }
        return top;
    }

    static boolean solidGround(ServerLevel level, double x, double z, BlockPos origin) {
        int y = surface(level, x, z);
        return y > level.getMinBuildHeight() + 1 && y > origin.getY() - 60;
    }

    /** Plus grand écart entre le sol sous un disque et le sol en son centre ; infini s'il dépasse au-dessus du vide. */
    static double roughness(ServerLevel level, BlockPos origin, double x, double z, double radius) {
        if (!solidGround(level, x, z, origin)) return Double.POSITIVE_INFINITY;
        int middle = surface(level, x, z);
        double worst = 0;
        for (int ring = 1; ring <= 2; ring++) {
            for (int i = 0; i < 12; i++) {
                double angle = Math.PI * 2 * i / 12, r = radius * ring / 2;
                double px = x + Math.cos(angle) * r, pz = z + Math.sin(angle) * r;
                if (!solidGround(level, px, pz, origin)) return Double.POSITIVE_INFINITY;
                worst = Math.max(worst, Math.abs(surface(level, px, pz) - middle));
            }
        }
        return worst;
    }

    /**
     * Première moitié : au pied du pilier actif, côté opposé au centre. La zone est posée à l'endroit plat le plus proche
     * d'où le pilier arrête le laser du Gardien perché.
     */
    private static Vec3 nearBeacon(ServerLevel level, DraconicGuardianEntity guardian, GuardianCrystalEntity crystal, Vec3 center) {
        Vec3 c = crystal.position();
        double outward = Math.atan2(c.z - center.z, c.x - center.x);
        double disc = Config.BEACON_RADIUS.get() + Config.FIRST_HALF_DISTANCE.get();
        // Avec un pied, tout ce qui est juste derrière la tour est à l'abri ; sinon, il faut le vérifier.
        boolean base = Config.PILLAR_BASE.get();
        double reach = Config.ACTIVE_PILLAR_HIT_RADIUS.get() * 3 + disc;
        Vec3 best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (double r = disc + Arena.PILLAR_RADIUS; r <= (base ? disc + Arena.PILLAR_RADIUS + 6 : reach); r += 0.5) {
            for (int side = base ? -1 : -4; side <= (base ? 1 : 4); side++) {
                double angle = outward + Math.toRadians(side * 6);
                double x = c.x + Math.cos(angle) * r, z = c.z + Math.sin(angle) * r;
                double y = surface(level, x, z);
                if (y > c.y - 10) continue; // sur le pilier
                double score = roughness(level, guardian.getArenaOrigin(), x, z, disc) * 4 + r * 0.5 + Math.abs(side) * 0.2;
                if (score >= bestScore || !base && !shadowed(level, guardian, c, new Vec3(x, y, z))) continue;
                best = new Vec3(x, y, z);
                bestScore = score;
            }
        }
        return best != null ? best : footOf(level, crystal, center);
    }

    /** Vrai si un laser tiré du perchage vers ce point est arrêté par le pilier de ce cristal (même règle que tickLaserRule). */
    private static boolean shadowed(ServerLevel level, DraconicGuardianEntity guardian, Vec3 crystal, Vec3 spot) {
        Vec3 perch = perchPoint(guardian), eye = spot.add(0, 0.9, 0);
        Vec3 head = perch.add(eye.subtract(perch).multiply(1, 0, 1).normalize().scale(DE_HEAD_OFFSET));
        BlockHitResult hit = level.clip(new ClipContext(head, eye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, guardian));
        return hit.getType() != HitResult.Type.MISS
                && Math.hypot(hit.getLocation().x - crystal.x, hit.getLocation().z - crystal.z) <= Config.ACTIVE_PILLAR_HIT_RADIUS.get();
    }

    /** Emplacement de secours, sans contrôle du relief : juste derrière le pilier. */
    private static Vec3 footOf(ServerLevel level, GuardianCrystalEntity crystal, Vec3 center) {
        Vec3 c = crystal.position();
        Vec3 dir = new Vec3(c.x - center.x, 0, c.z - center.z);
        dir = dir.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : dir.normalize();
        double maxSearch = Config.ACTIVE_PILLAR_HIT_RADIUS.get() * 3;
        double foot = Config.ACTIVE_PILLAR_HIT_RADIUS.get();
        for (double r = 1; r <= maxSearch; r += 1) {
            Vec3 col = c.add(dir.scale(r));
            if (surface(level, col.x, col.z) < c.y - 10) {
                foot = r;
                break;
            }
        }
        Vec3 spot = c.add(dir.scale(foot + Config.FIRST_HALF_DISTANCE.get()));
        return new Vec3(spot.x, surface(level, spot.x, spot.z), spot.z);
    }

    /** Seconde moitié : terrain découvert, entre far_min et far_max du pilier actif, avec vue sur le perchage. */
    private static Vec3 farBeacon(ServerLevel level, DraconicGuardianEntity guardian, GuardianCrystalEntity crystal, Vec3 center) {
        Vec3 c = crystal.position();
        double min = Math.min(Config.FAR_MIN.get(), Config.FAR_MAX.get());
        double max = Math.max(Config.FAR_MIN.get(), Config.FAR_MAX.get());
        Vec3 perch = perchPoint(guardian);
        GuardianFightManager manager = guardian.getFightManager();
        for (int i = 0; i < PLACEMENT_ATTEMPTS; i++) {
            double angle = RANDOM.nextDouble() * Math.PI * 2;
            double dist = min + RANDOM.nextDouble() * (max - min);
            double x = c.x + Math.cos(angle) * dist, z = c.z + Math.sin(angle) * dist;
            if (!solidGround(level, x, z, guardian.getArenaOrigin())) continue;
            int y = surface(level, x, z);
            // D'abord un terrain plat ; faute de mieux, un terrain en pente.
            // Fusion : jamais en haut d'un mur ou au bord d'un vide ; sans place correcte, la balise va au pied de la tour.
            if (roughness(level, guardian.getArenaOrigin(), x, z, Config.BEACON_RADIUS.get()) > (i < PLACEMENT_ATTEMPTS * 2 / 3 ? Effect.FLAT : 3)) continue;
            if (y > c.y - 6 || Arena.isCover(level, guardian.getArenaOrigin(), BlockPos.containing(x, y - 1, z))) continue; // sur un pilier, un abri ou trop haut
            boolean onPillar = false;
            if (manager != null) {
                for (BlockPos p : manager.getCrystalPositions()) {
                    double dx = p.getX() + 0.5 - x, dz = p.getZ() + 0.5 - z;
                    double r = Config.ACTIVE_PILLAR_HIT_RADIUS.get();
                    if (dx * dx + dz * dz <= r * r) onPillar = true;
                }
            }
            if (onPillar) continue;
            Vec3 eye = new Vec3(x, y + 1.6, z);
            if (level.clip(new ClipContext(eye, perch, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, guardian)).getType() != HitResult.Type.MISS) continue;
            return new Vec3(x, y, z);
        }
        Warnings.once("far-beacon", "Aucun emplacement valide pour une balise lointaine : la balise est placée au pied du pilier");
        return nearBeacon(level, guardian, crystal, center);
    }

    static void spawnWithers(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Vec3 near, int count) {
        fight.withers.removeIf(id -> !(level.getEntity(id) instanceof GuardianWither w) || !w.isAlive());
        int room = Config.MAX_ALIVE_WITHERS.count(fight.livePlayers) - fight.withers.size();
        for (int i = 0; i < Math.min(count, room); i++) {
            GuardianWither wither = fr.chaostemple.guardian.Drakelin.TYPE.get().create(level);
            if (wither == null) return;
            double angle = RANDOM.nextDouble() * Math.PI * 2;
            double dist = 8 + RANDOM.nextDouble() * 8;
            wither.setPos(near.x + Math.cos(angle) * dist, near.y + 6, near.z + Math.sin(angle) * dist);
            wither.setCustomName(Component.translatable("entity.betterchaosguardian.drakelin"));
            level.addFreshEntity(wither);
            Vec3 gate = wither.position().add(0, 1.5, 0);
            Effect.rift(level, gate, 1, 6, Effect.VIOLET, 24);
            Effect.blast(level, gate, 4, Effect.VIOLET, 16);
            fight.withers.add(wither.getUUID());
        }
    }

    /** /bcg test : le laser part de là où il est. */
    static void testLaser(DraconicGuardianEntity guardian, ServerPlayer target) {
        Fight fight = fight(guardian);
        fight.target = target.getUUID();
        guardian.getPhaseManager().setPhase(PhaseType.LASER_BEAM).targetPlayer(target);
    }

    static void testMultistage(DraconicGuardianEntity guardian) {
        Fight fight = fight(guardian);
        fight.multistagePending = true;
        fight.extraFireballPercent = 0;
        approachAndAttack(guardian, PhaseType.GROUND_EFFECTS); // comme en vrai : il rejoint d'abord le centre
    }

    /** Une balise n'existe que pendant la phase des cristaux. */
    static boolean canPlaceBeacon(ServerLevel level, DraconicGuardianEntity guardian) {
        Fight fight = fight(guardian);
        if (fight.finalPhase || guardian.getFightManager() == null) return false;
        if (activeCrystal(level, fight) == null) { // entre deux cristaux, ou en pleine apparition : on désigne le suivant tout de suite
            fight.nextCrystalDelay = 0;
            tickCrystals(level, guardian, guardian.getFightManager(), fight);
        }
        return activeCrystal(level, fight) != null;
    }

    public static void forceLaser(DraconicGuardianEntity guardian, ServerPlayer target, boolean secondHalf) {
        Fight fight = fight(guardian);
        fight.beaconPlayer = target.getUUID();
        fight.beaconSecondHalf = secondHalf;
        fight.beaconLaserPending = true;
        if (isFree(guardian, fight)) approachAndAttack(guardian, PhaseType.LASER_BEAM);
    }

    public static void forceBeaconHere(DraconicGuardianEntity guardian, ServerPlayer player) {
        Fight fight = fight(guardian);
        fight.beaconPos = player.position();
        fight.beaconFor = fight.activeCrystal;
        fight.beaconCooldown = 0;
        fight.beaconProgress = 0;
        fight.beaconLaserActive = false;
        fight.beaconLaserPending = false;
    }

    // =====================================================================
    // Phase finale : ancres et rabaissement
    // =====================================================================

    private static void startFinalPhase(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        fight.finalPhase = true;
        log(fight, "Fin de la phase cristaux : " + duration(fight.crystalPhaseTicks));
        fight.countedPlayers = Math.max(1, countedPlayers(level, guardian).size());
        applyScaling(guardian, fight);
        save(guardian, fight);
    }

    /** Endroit le plus plat à moins de 5 blocs de ce point (le plus proche à égalité), ou null au-dessus du vide. */
    private static Vec3 flattest(ServerLevel level, BlockPos origin, double x, double z, double radius) {
        Vec3 best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double score = roughness(level, origin, x + dx, z + dz, radius) * 4 + Math.hypot(dx, dz) * 0.5;
                if (score >= bestScore) continue;
                best = new Vec3(x + dx, surface(level, x + dx, z + dz), z + dz);
                bestScore = score;
            }
        }
        return best;
    }

    private static void placeAnchors(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Vec3 center) {
        fight.anchors.clear();
        int total = Config.ANCHORS_TOTAL.get();
        double offset = RANDOM.nextDouble() * Math.PI * 2;
        for (int i = 0; i < total; i++) {
            double angle = offset + Math.PI * 2 * i / total;
            double r = Config.ANCHOR_RING_RADIUS.get();
            Vec3 spot = null;
            while (r >= 5 && spot == null) {
                double x = center.x + Math.cos(angle) * r, z = center.z + Math.sin(angle) * r;
                spot = flattest(level, guardian.getArenaOrigin(), x, z, Config.ANCHOR_RADIUS.get());
                r -= 5;
            }
            if (spot != null) fight.anchors.add(spot);
        }
        fight.anchorProgress = new double[fight.anchors.size()];
        fight.anchorCharged = new boolean[fight.anchors.size()];
    }

    private static void tickAnchors(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Vec3 center) {
        if (!Config.ANCHORS_ENABLED.get() && !fight.forcedAnchor) return;
        if (fight.hold == Fight.Hold.LOWERED) {
            boolean pinned = fight.pinTicks > 0;
            if (level.getGameTime() % (pinned ? 2 : 5) == 0) {
                for (int i = 0; i < fight.anchors.size(); i++) {
                    if (i < fight.anchorCharged.length && fight.anchorCharged[i]) {
                        if (pinned) Signs.burst(level, Config.ANCHOR_CHAINS_SIGN, fight.anchors.get(i).add(0, 2, 0), 3, 0.5, 0.02);
                        int where = i < fight.shackles.length ? fight.shackles[i] : 0;
                        Effect.chain(level, Effect.slot(guardian, 20 + i), fight.anchors.get(i), guardian, where, pinned || !fight.holdArrived, Effect.GOLD, 8);
                    }
                }
            }
            return;
        }
        if (fight.anchorCooldown > 0) {
            fight.anchorCooldown--;
            return;
        }
        if (fight.anchors.isEmpty() && fight.ruinsDelay > 1) return; // les ruines de la phase d'avant rentrent encore dans le sol
        if (fight.anchors.isEmpty() || fight.anchors.size() != fight.anchorProgress.length) placeAnchors(level, guardian, fight, center);
        if (fight.anchors.isEmpty()) {
            Warnings.once("anchors-none", "Aucun emplacement d'ancre valide sur l'île");
            return;
        }
        int required = Config.anchorsRequired(fight.countedPlayers);
        int charged = 0;
        double radius = Config.ANCHOR_RADIUS.get();
        for (int i = 0; i < fight.anchors.size(); i++) {
            Vec3 pos = fight.anchors.get(i);
            if (!fight.anchorCharged[i]) {
                List<ServerPlayer> inside = playersInZone(level, guardian, pos, radius);
                if (!inside.isEmpty()) {
                    fight.anchorProgress[i] += 1.0 / 20;
                    if (fight.anchorProgress[i] >= Config.ANCHOR_CHARGE.get()) {
                        fight.anchorCharged[i] = true;
                        inside.forEach(p -> fight.chargers.add(p.getUUID()));
                        Signs.play(level, Config.ANCHOR_ZONE_SIGN, pos, 4f, 1f);
                    }
                } else {
                    fight.anchorProgress[i] = Math.max(0, fight.anchorProgress[i] - Config.ANCHOR_DECAY.get() / 20);
                }
            }
            if (fight.anchorCharged[i]) charged++;
            if (level.getGameTime() % 10 == 0) {
                Signs.ring(level, Config.ANCHOR_ZONE_SIGN, pos.add(0, 0.2, 0), radius, Mth.clamp((int) (radius * 8), 8, 48));
                double progress = fight.anchorCharged[i] ? 1 : fight.anchorProgress[i] / Math.max(0.05, Config.ANCHOR_CHARGE.get());
                int color = fight.anchorCharged[i] ? Effect.GOLD : Effect.BLUE;
                Effect.zone(level, Effect.slot(guardian, 4 + i * 2 % 16 + 40), pos, radius, 0, Math.PI, progress, progress, true, color, 15, Effect.FLAT);
                Effect.column(level, Effect.slot(guardian, 5 + i * 2 % 16 + 40), pos, 1.5, 1.5, 35, color, 15);
                for (double y = 0; y <= progress * 4; y += 0.5) Signs.burst(level, Config.ANCHOR_ZONE_SIGN, pos.add(0, y, 0), 1, 0.05, 0);
            }
        }
        boolean ready = charged >= required || fight.forcedAnchor;
        if (ready && isFree(guardian, fight)) {
            fight.forcedAnchor = false;
            pull(level, guardian, fight);
        }
    }

    /** Les chaînes des ancres chargées se referment sur lui et le tirent vers la cour. */
    private static void pull(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        startHold(level, guardian, fight, Fight.Hold.LOWERED, lowPoint(level, guardian, guardian.getArenaOrigin().getX() + 0.5, guardian.getArenaOrigin().getZ() + 0.5),
                seconds(Config.ANCHOR_DURATION.get()));
        fight.attackGap = seconds(Config.GROUND_GAP.at(fight.livePlayers));
        fight.shackles = shackles(guardian, fight);
        for (int i = 0; i < fight.anchors.size(); i++) {
            if (!fight.anchorCharged[i]) continue;
            Signs.play(level, Config.ANCHOR_CHAINS_SIGN, fight.anchors.get(i), 4f, 1f);
            Effect.cracks(level, fight.anchors.get(i), 4, Effect.GOLD, 60);
            Effect.blast(level, fight.anchors.get(i).add(0, 1.5, 0), 3, Effect.GOLD, 10);
        }
        Signs.play(level, Config.ANCHOR_CHAINS_SIGN, guardian.position(), 6f, 0.8f);
    }

    /** Un fer pour chaque chaîne : celui qui se trouve du côté de son ancre, les pattes d'abord, puis le cou et la queue. */
    private static int[] shackles(DraconicGuardianEntity guardian, Fight fight) {
        double[] side = {0, -48, 48, -128, 128, 180}, dear = {38, 0, 0, 0, 0, 30};
        double course = betweenChains(guardian, fight);
        int[] out = new int[fight.anchors.size()];
        boolean[] used = new boolean[side.length];
        for (int i = 0; i < out.length; i++) {
            if (i >= fight.anchorCharged.length || !fight.anchorCharged[i]) continue;
            Vec3 to = fight.anchors.get(i).subtract(fight.holdPoint);
            double at = Mth.wrapDegrees(Math.toDegrees(Math.atan2(to.x, -to.z)) - course), best = Double.MAX_VALUE;
            for (int k = 0; k < side.length; k++) {
                double cost = Math.abs(Mth.wrapDegrees(at - side[k])) + dear[k] + (used[k] ? 400 : 0);
                if (cost >= best) continue;
                best = cost;
                out[i] = k;
            }
            used[out[i]] = true;
        }
        return out;
    }

    /** Les chaînes cassent : elles fouettent l'air et retombent. */
    private static void breakChains(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        for (int i = 0; i < fight.anchors.size() && i < fight.anchorCharged.length; i++) {
            if (!fight.anchorCharged[i]) continue;
            Effect.remove(level, Effect.slot(guardian, 20 + i));
            Vec3 end = guardian.position().add(new Vec3(GuardianHitboxes.shackle(guardian, 1, i < fight.shackles.length ? fight.shackles[i] : 0)));
            Effect.snap(level, fight.anchors.get(i), end, Effect.GOLD, 34);
            Signs.play(level, Config.ANCHOR_CHAINS_SIGN, end, 6f, 0.5f);
        }
    }

    /** Point bas au-dessus du sol (et du cristal du chaos), à anchor_perch_altitude_blocks. */
    static Vec3 lowPoint(ServerLevel level, DraconicGuardianEntity guardian, double x, double z) {
        BlockPos origin = guardian.getArenaOrigin();
        double ground = stand(level, x, z);
        double crystalTop = origin.getY() + 1;
        double nearCrystal = Math.abs(x - (origin.getX() + 0.5)) < 4 && Math.abs(z - (origin.getZ() + 0.5)) < 4 ? crystalTop : ground;
        double base = Math.max(ground, nearCrystal);
        double altitude = Math.max(Config.ANCHOR_ALTITUDE.get(), Config.ANCHOR_MIN_SAFE.get());
        return new Vec3(x, base + altitude, z);
    }

    // =====================================================================
    // Commandes d'essai
    // =====================================================================

    /** Pourquoi une commande ne peut pas agir maintenant (fin de clé de traduction), ou null. */
    static String refusal(ServerLevel level, DraconicGuardianEntity guardian, ServerPlayer player) {
        GuardianFightManager manager = guardian.getFightManager();
        if (manager == null || guardian.getArenaOrigin() == null) return "no_fight";
        if (manager.respawnState != null) return "summoning";
        if (!guardian.isAlive()) return "dying";
        if (player == null) return null;
        if (player.isSpectator()) return "spectator";
        double dx = player.getX() - guardian.getArenaOrigin().getX(), dz = player.getZ() - guardian.getArenaOrigin().getZ();
        return player.level() != level || dx * dx + dz * dz > arenaRadius() * arenaRadius() ? "too_far" : null;
    }

    /**
     * Libère le Gardien de ce qu'il fait, quoi que ce soit, pour que la commande agisse tout de suite. Le combat démarre s'il ne l'était pas.
     *
     * @param stayDown vrai : s'il est déjà posé dans la cour, il y reste
     * @return vrai s'il est posé, prêt à attaquer du sol
     */
    static boolean takeOver(ServerLevel level, DraconicGuardianEntity guardian, ServerPlayer player, boolean stayDown) {
        Fight fight = fight(guardian);
        if (player != null) TESTERS.put(player.getUUID(), level.getGameTime() + TESTER_TICKS);
        fight.failed.clear();
        if (!fight.counted && guardian.getFightManager() != null) { // une commande n'attend pas
            fight.counted = true;
            recount(guardian.getFightManager());
        }
        if (!fight.started) {
            fight.started = true;
            fight.countedPlayers = Math.max(1, countedPlayers(level, guardian).size());
            applyScaling(guardian, fight);
            Islands.opened(level, guardian.getArenaOrigin());
            log(fight, "Début du combat (commande)");
        }
        if (phaseType(guardian) == PhaseType.DYING) { // une commande le tire de l'agonie : il revient en pleine forme
            guardian.setHealth(guardian.getMaxHealth());
            Islands.of(level, guardian.getArenaOrigin()).dying = false;
        }
        SpecialAttacks.stopAll(guardian, fight);
        boolean down = stayDown && fight.hold == Fight.Hold.LOWERED && fight.holdArrived && GuardianMotion.altitude(guardian) > 0;
        if (down) {
            if (fight.attack != null) Effect.remove(level, fight.attack.effect);
            fight.attack = null;
            fight.pinDone = true;
            fight.pinTicks = 0;
            fight.holdTicks = Math.max(fight.holdTicks, 200);
            fight.attackGap = 40;
            if (phaseType(guardian) != PhaseType.HOVER) guardian.getPhaseManager().setPhase(PhaseType.HOVER);
            stalk(level, guardian, fight);
        } else {
            releaseHold(guardian, fight);
            if (phaseType(guardian) != PhaseType.START) guardian.getPhaseManager().setPhase(PhaseType.START);
        }
        fight.queued = null;
        fight.homeTicks = 0;
        fight.home = null;
        fight.stunCheck = 0;
        fight.beaconLaserPending = fight.beaconLaserActive = false;
        fight.multistagePending = fight.multistageRunning = false;
        fight.forcedAnchor = false;
        fight.freeTicks = 0;
        if (player != null && !player.isSpectator()) {
            fight.target = player.getUUID();
            fight.targetTimer = 0;
        }
        return down;
    }

    /** Compte les cristaux tout de suite, sans attendre le passage de DE (toutes les cinq secondes). */
    private static void recount(GuardianFightManager manager) {
        ((com.chaosrework.mixin.GuardianFightManagerAccessor) (Object) manager).chaosrework$findAliveCrystals();
    }

    /** Les quatorze tours sont là, avec ce qui se trouve dessus. */
    static boolean towersLoaded(ServerLevel level, GuardianFightManager manager) {
        for (BlockPos p : manager.getCrystalPositions()) if (!level.hasChunkAt(p) || !level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(p))) return false;
        return true;
    }

    /** Toute l'île est là, avec ses créatures : si le Gardien n'y est pas, c'est qu'il n'y est vraiment plus. */
    public static boolean islandLoaded(GuardianFightManager manager) {
        if (!Config.on() || !(manager.getLevel() instanceof ServerLevel level) || manager.getArenaOrigin() == null) return true;
        net.minecraft.world.level.ChunkPos middle = new net.minecraft.world.level.ChunkPos(manager.getArenaOrigin());
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) if (!level.hasChunk(middle.x + x, middle.z + z) || !level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(middle.x + x, middle.z + z))) return false;
        return true;
    }

    /** Remet un cristal sur chaque tour qui n'en a plus. */
    static void restoreCrystals(ServerLevel level, GuardianFightManager manager) {
        List<GuardianCrystalEntity> alive = manager.getCrystals();
        for (BlockPos p : manager.getCrystalPositions()) {
            if (alive.stream().anyMatch(c -> c.isAlive() && Math.hypot(c.getX() - p.getX() - 0.5, c.getZ() - p.getZ() - 0.5) < 4)) continue;
            level.addFreshEntity(new GuardianCrystalEntity(level, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, manager.getUniqueID()));
        }
        manager.resetCrystals();
        recount(manager);
    }

    /** /bcg phase : passe à une partie du combat, depuis n'importe laquelle. */
    static void jumpTo(ServerLevel level, DraconicGuardianEntity guardian, String name, ServerPlayer player) {
        Fight fight = fight(guardian);
        GuardianFightManager manager = guardian.getFightManager();
        takeOver(level, guardian, player, false);
        fight.activeCrystal = null;
        resetBeacon(fight);
        fight.anchors.clear();
        fight.anchorProgress = new double[0];
        fight.anchorCharged = new boolean[0];
        if (name.equals("cristaux")) {
            fight.finalPhase = false;
            fight.multistageMask = 0;
            restoreCrystals(level, manager);
            guardian.setHealth(guardian.getMaxHealth());
            if (Config.AWAKENING.get()) Opening.begin(level, guardian, fight, Opening.again());
            return;
        }
        manager.getCrystals().forEach(Entity::discard);
        recount(manager);
        if (!fight.finalPhase) startFinalPhase(level, guardian, fight);
        if (name.equals("mort")) {
            // Personne ne l'a blessé, mais tous ceux qui sont là ont droit au butin, comme à la fin d'un vrai combat.
            double all = DEConfig.guardianShield + guardian.getMaxHealth();
            BlockPos o = guardian.getArenaOrigin();
            for (ServerPlayer p : level.players()) if (p.isAlive() && !p.isSpectator() && Math.hypot(p.getX() - o.getX(), p.getZ() - o.getZ()) <= arenaRadius()) fight.damage.merge(p.getUUID(), all, Math::max);
            guardian.setHealth(1);
            guardian.getPhaseManager().setPhase(PhaseType.DYING);
        } else if (name.equals("sol")) chainDown(level, guardian, fight);
    }

    /** Les ancres se chargent d'un coup, et ses chaînes le tirent au sol. */
    static void chainDown(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        placeAnchors(level, guardian, fight, Vec3.atCenterOf(guardian.getArenaOrigin()));
        int wanted = Math.max(3, Config.anchorsRequired(fight.countedPlayers)), n = fight.anchors.size();
        for (int k = 0; k < Math.min(wanted, n); k++) {
            int i = k * n / Math.min(wanted, n);
            fight.anchorCharged[i] = true;
            fight.anchorProgress[i] = Config.ANCHOR_CHARGE.get();
        }
        pull(level, guardian, fight);
    }

    /** Une attaque au sol, tout de suite s'il est posé, sinon dès qu'il est redescendu dans la cour. */
    static void testGround(ServerLevel level, DraconicGuardianEntity guardian, GroundAttack.Kind kind, ServerPlayer player) {
        Fight fight = fight(guardian);
        boolean down = takeOver(level, guardian, player, true);
        if (!down) {
            BlockPos o = guardian.getArenaOrigin();
            startHold(level, guardian, fight, Fight.Hold.LOWERED, lowPoint(level, guardian, o.getX() + 0.5, o.getZ() + 0.5), seconds(Config.ANCHOR_DURATION.get()));
        }
        fight.queued = kind;
        fight.queuedWait = down ? 2 : 16;
    }

    public static void forceAnchor(DraconicGuardianEntity guardian) {
        Fight fight = fight(guardian);
        fight.forcedAnchor = true;
        fight.anchorCooldown = 0;
        if (guardian.level() instanceof ServerLevel level && isFree(guardian, fight)) {
            fight.forcedAnchor = false;
            startHold(level, guardian, fight, Fight.Hold.LOWERED, lowPoint(level, guardian, guardian.getArenaOrigin().getX() + 0.5, guardian.getArenaOrigin().getZ() + 0.5),
                    seconds(Config.ANCHOR_DURATION.get()));
        }
    }

    // =====================================================================
    // Immobilisation (rabaissement et étourdissement)
    // =====================================================================

    static void startHold(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Fight.Hold hold, Vec3 point, int ticks) {
        fight.hold = hold;
        fight.holdPoint = point;
        fight.holdTicks = ticks;
        fight.pinTicks = 0;
        fight.pinDone = false;
        fight.holdArrived = false;
        fight.towSpeed = 0.4;
        fight.towVelocity = fight.velocity.length() > 2.2 ? fight.velocity.normalize().scale(2.2) : fight.velocity;
        fight.towTicks = 0;
        fight.holdYaw = guardian.getYRot();
        guardian.getPhaseManager().setPhase(PhaseType.HOVER);
        if (hold == Fight.Hold.LOWERED) ownGesture(guardian, Gesture.TOWED, 400, null, null, 0, 0);
        else if (hold == Fight.Hold.STUNNED) ownGesture(guardian, Gesture.FALL, 400, null, null, 0, 0);
    }

    /** Vitesse maximale à laquelle le Gardien est tiré vers son point (blocs par tick) et temps maximal du trajet. */
    private static final double TOW_MAX_SPEED = 2.2, TOW_ACCELERATION = 0.08;
    private static final int TOW_TIMEOUT = 300;

    /**
     * Amène le Gardien en ligne droite à holdPoint, puis l'y tient. Son propre vol (APPROACH_POSITION) décrit de grands virages
     * et doit passer à moins de 5 blocs : près du sol, il tournait autour du point sans jamais s'y poser.
     */
    private static void tow(DraconicGuardianEntity guardian, Fight fight) {
        Vec3 left = fight.holdPoint.subtract(guardian.position());
        double distance = left.length();
        if (!fight.holdArrived) {
            fight.towSpeed = Math.min(TOW_MAX_SPEED, fight.towSpeed + (fight.hold == Fight.Hold.STUNNED ? 0.13 : TOW_ACCELERATION));
            fight.towTicks++;
        }
        // Sonné, il tombe de tout son poids ; sinon il ralentit en arrivant.
        double step = Math.max(0.1, Math.min(fight.towSpeed, distance * (fight.hold == Fight.Hold.STUNNED ? 1 : 0.2)));
        Vec3 next = distance <= step ? fight.holdPoint : guardian.position().add(left.scale(step / distance));
        if (!fight.holdArrived && Config.AVOID_ARENA.get() && guardian.level() instanceof ServerLevel level) {
            // Loin de son point il reste au-dessus de l'arène, et ne descend qu'une fois à l'aplomb.
            double off = Math.hypot(fight.holdPoint.x - next.x, fight.holdPoint.z - next.z), high = Mth.clamp((off - 1.5) / 12, 0, 1);
            double floor = Mth.lerp(high * high * (3 - 2 * high), fight.holdPoint.y, Airspace.of(level, guardian.getArenaOrigin()).tight(next.x, next.z));
            if (next.y < floor) next = new Vec3(next.x, Math.min(floor, Math.max(next.y, guardian.getY() + fight.towSpeed)), next.z);
        }
        if (!fight.holdArrived) { // il garde son élan et s'incurve vers son point au lieu de repartir de zéro
            double most = fight.hold == Fight.Hold.STUNNED ? 0.3 : distance < 4 ? 0.4 : 0.15;
            Vec3 change = next.subtract(guardian.position()).subtract(fight.towVelocity);
            fight.towVelocity = fight.towVelocity.add(change.length() > most ? change.normalize().scale(most) : change);
            next = guardian.position().add(fight.towVelocity);
            if (fight.hold == Fight.Hold.STUNNED && next.y < fight.holdPoint.y) next = new Vec3(next.x, fight.holdPoint.y, next.z);
        }
        if (distance <= step) {
            fight.holdArrived = true;
            next = fight.holdPoint;
        }
        guardian.setPos(next);
        guardian.setDeltaMovement(Vec3.ZERO);
        guardian.setYRot(fight.holdYaw);
    }

    /** Tourne vers un point, d'un nombre limité de degrés par tick. */
    static void turnTo(DraconicGuardianEntity guardian, Fight fight, Vec3 point, float maxDegrees) {
        double dx = point.x - guardian.getX(), dz = point.z - guardian.getZ();
        if (dx * dx + dz * dz < 4) return;
        fight.holdYaw = Mth.approachDegrees(fight.holdYaw, (float) Math.toDegrees(Math.atan2(dx, -dz)), maxDegrees);
    }

    private static void tickHold(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (fight.hold == Fight.Hold.NONE) return;
        if (fight.holdArrived) fight.holdTicks--;
        // Une attaque commencée va à son terme avant qu'il reparte.
        boolean attacking = fight.hold == Fight.Hold.LOWERED && (fight.attack != null || !fight.specials.isEmpty());
        if ((fight.holdArrived && fight.holdTicks <= 0 && !attacking) || fight.towTicks > TOW_TIMEOUT) {
            Fight.Hold ended = fight.hold;
            releaseHold(guardian, fight);
            if (ended == Fight.Hold.LOWERED) fight.anchorCooldown = seconds(Config.ANCHOR_COOLDOWN.get());
            return;
        }
        PhaseType<?> phase = phaseType(guardian);
        if (phase == PhaseType.START || phase == PhaseType.APPROACH_POSITION) guardian.getPhaseManager().setPhase(PhaseType.HOVER);
        // holdPoint nul : une attaque (piqué) déplace elle-même le Gardien.
        if (fight.holdPoint == null) return;
        if (phaseType(guardian) == PhaseType.HOVER) {
            boolean aiming = fight.attack != null && fight.attack.stage != GroundAttack.Stage.WARN;
            if (!fight.holdArrived && fight.hold == Fight.Hold.LOWERED) fight.holdYaw = Mth.approachDegrees(fight.holdYaw, betweenChains(guardian, fight), 10);
            else if (!fight.holdArrived && fight.hold == Fight.Hold.STUNNED) fight.holdYaw = Mth.approachDegrees(fight.holdYaw, fight.fallYaw, 10);
            else if (!fight.holdArrived) turnTo(guardian, fight, fight.holdPoint, 9);
            else if (fight.hold == Fight.Hold.LOWERED && fight.pinTicks <= 0 && !aiming) {
                ServerPlayer target = player(level, fight.target);
                if (target != null) turnTo(guardian, fight, target.position(), 5);
            }
            tow(guardian, fight);
        }
        if (fight.hold == Fight.Hold.LOWERED) {
            tickPin(level, guardian, fight);
            tickWalk(level, guardian, fight);
        }
        // Sonné : il s'effondre sur ses pattes une fois en bas.
        if (fight.hold == Fight.Hold.STUNNED && fight.holdArrived && GuardianMotion.altitude(guardian) == 0) {
            GuardianMotion.stand(guardian, footing(level, guardian));
            ownGesture(guardian, Gesture.STUNNED, Math.max(1, fight.holdTicks), null, null, 0, 0);
            Vec3 floor = feet(level, guardian);
            Effect.cracks(level, floor, 11, Effect.ORANGE, 90);
            Effect.blast(level, floor.add(0, 0.6, 0), 8, Effect.ORANGE, 14);
            Arena.smash(level, guardian, floor, 8, 8);
            Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, guardian.position(), 7f, 0.6f);
        }
        if (fight.hold == Fight.Hold.STUNNED && level.getGameTime() % 10 == 0) {
            Signs.burst(level, Config.FLIGHT_CUT_SIGN, guardian.position().add(0, 3, 0), 6, 1.5, 0.01);
        }
    }

    /** Orientation où ni la tête ni la queue ne passent dans une chaîne : le plus loin possible de toutes. */
    private static float betweenChains(DraconicGuardianEntity guardian, Fight fight) {
        float best = fight.holdYaw;
        double score = -1;
        for (int i = 0; i < 72; i++) {
            float yaw = i * 5;
            double free = 180;
            for (int k = 0; k < fight.anchors.size() && k < fight.anchorCharged.length; k++) {
                if (!fight.anchorCharged[k]) continue;
                Vec3 to = fight.anchors.get(k).subtract(fight.holdPoint);
                double off = Math.abs(Mth.wrapDegrees(yaw - Math.toDegrees(Math.atan2(to.x, -to.z))));
                free = Math.min(free, Math.min(off, (180 - off) * 1.4));
            }
            free -= Math.abs(Mth.wrapDegrees(yaw - guardian.getYRot())) * 0.02;
            if (free > score) {
                score = free;
                best = yaw;
            }
        }
        return best;
    }

    /** Arrivé à son point bas, le Gardien est bloqué par les chaînes : immobile, sans attaque, pendant anchor_chain_pin_seconds. */
    private static void tickPin(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (fight.pinTicks > 0) {
            if (--fight.pinTicks == 0) {
                Signs.play(level, Config.ANCHOR_CHAINS_SIGN, guardian.position(), 6f, 1.4f);
                fight.attackGap = seconds(Config.GROUND_GAP.at(fight.livePlayers));
                stalk(level, guardian, fight);
            }
            if (phaseType(guardian) != PhaseType.HOVER) guardian.getPhaseManager().setPhase(PhaseType.HOVER);
            guardian.setDeltaMovement(Vec3.ZERO);
            if (level.getGameTime() % 4 == 0) Signs.burst(level, Config.ANCHOR_CHAINS_SIGN, guardian.position().add(0, 2, 0), 12, 2.5, 0.02);
            return;
        }
        if (fight.pinDone || !fight.holdArrived) return;
        fight.pinDone = true;
        fight.pinTicks = fight.queued != null ? 0 : seconds(Config.ANCHOR_PIN.get()); // une commande l'a fait descendre pour attaquer
        GuardianMotion.stand(guardian, footing(level, guardian));
        if (fight.pinTicks <= 0) stalk(level, guardian, fight);
        if (fight.pinTicks > 0) {
            ownGesture(guardian, Gesture.CHAINED, fight.pinTicks + 10, null, null, 0, 0);
            Effect.cracks(level, new Vec3(guardian.getX(), stand(level, guardian.getX(), guardian.getZ()), guardian.getZ()), 11, Effect.GOLD, 80);
            Signs.play(level, Config.ANCHOR_CHAINS_SIGN, guardian.position(), 8f, 0.6f);
            Signs.burst(level, Config.ANCHOR_CHAINS_SIGN, guardian.position().add(0, 2, 0), 60, 3, 0.05);
        }
    }

    // =====================================================================
    // Barre de boss : phase du combat
    // =====================================================================

    private static void tickBossBar(ServerLevel level, DraconicGuardianEntity guardian, GuardianFightManager manager, Fight fight) {
        if (!Config.BOSSBAR_PHASE.get() || level.getGameTime() % 10 != 0) return;
        Component phase;
        if (fight.hold == Fight.Hold.AWAKENING) {
            phase = fight.asleep ? Component.translatableWithFallback("bossbar.betterchaosguardian.asleep", "Asleep").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)
                    : Component.translatableWithFallback("bossbar.betterchaosguardian.awakening", "Awakening").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
        } else if (!fight.finalPhase) {
            phase = fight.multistageRunning
                    ? Component.translatableWithFallback("bossbar.betterchaosguardian.multistage", "Multi-stage attack").withStyle(ChatFormatting.GOLD)
                    : Component.translatableWithFallback("bossbar.betterchaosguardian.crystals", "Phase 1")
                            .withStyle(ChatFormatting.LIGHT_PURPLE);
        } else if (fight.hold == Fight.Hold.LOWERED && fight.pinTicks > 0) {
            phase = Component.translatableWithFallback("bossbar.betterchaosguardian.chained", "Chained!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        } else if (fight.hold == Fight.Hold.LOWERED) {
            phase = Component.translatableWithFallback("bossbar.betterchaosguardian.lowered", "Lowered").withStyle(ChatFormatting.AQUA);
        } else if (fight.hold == Fight.Hold.STUNNED) {
            phase = Component.translatableWithFallback("bossbar.betterchaosguardian.stunned", "Stunned").withStyle(ChatFormatting.YELLOW);
        } else {
            int charged = 0;
            for (boolean b : fight.anchorCharged) if (b) charged++;
            phase = Component.translatableWithFallback("bossbar.betterchaosguardian.final", "Phase 2 · anchors %s/%s", charged, Config.anchorsRequired(fight.countedPlayers))
                    .withStyle(ChatFormatting.RED);
        }
        namePhase(guardian, manager, phase);
    }

    private static void namePhase(DraconicGuardianEntity guardian, GuardianFightManager manager, Component phase) {
        Component name = Component.empty().append(guardian.getDisplayName()).append(Component.literal(" — ").withStyle(ChatFormatting.DARK_GRAY)).append(phase);
        var bar = ((com.chaosrework.mixin.GuardianFightManagerAccessor) (Object) manager).chaosrework$getBossInfo();
        if (!name.equals(bar.getName())) bar.setName(name);
    }

    public static void releaseHold(DraconicGuardianEntity guardian, Fight fight) {
        Fight.Hold hold = fight.hold;
        boolean wasHolding = hold != Fight.Hold.NONE;
        boolean wasLowered = hold == Fight.Hold.LOWERED;
        if (wasLowered && guardian.level() instanceof ServerLevel level) breakChains(level, guardian, fight);
        fight.hold = Fight.Hold.NONE;
        fight.holdPoint = null;
        fight.holdTicks = 0;
        fight.pinTicks = 0;
        fight.pinDone = false;
        fight.holdArrived = false;
        if (fight.attack != null && guardian.level() instanceof ServerLevel level) Effect.remove(level, fight.attack.effect);
        fight.attack = null;
        if (hold == Fight.Hold.DIVING || hold == Fight.Hold.SWEEPING) {
            fight.specials.forEach(s -> s.done |= s.holdsGuardian());
            fight.specials.removeIf(s -> s.done);
        }
        if (wasLowered) {
            java.util.Arrays.fill(fight.anchorCharged, false);
            java.util.Arrays.fill(fight.anchorProgress, 0);
        }
        fight.queued = null;
        if (hold == Fight.Hold.AWAKENING) Opening.end(guardian, fight);
        PhaseType<?> phase = phaseType(guardian);
        boolean standing = GuardianMotion.altitude(guardian) > 0;
        GuardianMotion.stand(guardian, 0);
        switch (GuardianMotion.gesture(guardian)) {
            case CLIMB, STOOP, DIVE, PERCH, SWEEP, TOWED, CHAINED, STUNNED, REAR, COIL, INHALE, BREATH, STALK, PAW, RUN, SKID, SLAM, LASH, TOSS, AWAKEN, FALL, POUNCE, ASCEND, FORGE, SLUMBER, HATCH, BREACH -> rest(guardian);
            default -> {
                if (standing) ownGesture(guardian, Gesture.NONE, 1, null, null, 0, 0); // annonce qu'il quitte le sol
            }
        }
        if (wasHolding && (phase == PhaseType.HOVER || phase == PhaseType.APPROACH_POSITION)) {
            guardian.getPhaseManager().setPhase(PhaseType.START);
        }
    }

    // =====================================================================
    // Étourdissement et cible
    // =====================================================================

    private static void tickStunCheck(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (phaseType(guardian) == PhaseType.CHARGE_PLAYER) fight.chargeTicks++;
        if (fight.stunCheck <= 0) return;
        if (--fight.stunCheck > 0) return;
        if (!fight.chargeHit && fight.finalPhase && Config.STUN_ENABLED.get() && fight.hold == Fight.Hold.NONE) {
            stun(level, guardian, fight);
        }
    }

    /** Distance maximale entre le centre de la cour et l'endroit où il s'étale. */
    private static final double STUN_REACH = 26;

    private static void stun(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        // Il s'étale là où ni sa tête ni sa queue ne tombent sur un mur : au plus près, sinon de plus en plus vers le centre.
        double cx = guardian.getArenaOrigin().getX() + 0.5, cz = guardian.getArenaOrigin().getZ() + 0.5, least = Double.MAX_VALUE;
        Vec3 best = null;
        // Plus loin que ça, sa queue ou sa tête toucherait les ruines du bord.
        double reach = Math.min(1, STUN_REACH / Math.max(1, Math.hypot(guardian.getX() - cx, guardian.getZ() - cz)));
        for (int step = 0; step <= 4 && least >= 10; step++) {
            double k = reach * (1 - step / 4.0);
            Vec3 spot = clearSpot(level, guardian, Mth.lerp(k, cx, guardian.getX()), Mth.lerp(k, cz, guardian.getZ()), 90);
            for (int i = 0; i < 24; i++) {
                float yaw = guardian.getYRot() + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * 15;
                double cost = bodyHits(level, guardian, spot, Math.toRadians(yaw - 90)) * 10 + i * 0.1;
                if (cost >= least) continue;
                least = cost;
                best = spot;
                fight.fallYaw = Mth.wrapDegrees(yaw);
            }
        }
        startHold(level, guardian, fight, Fight.Hold.STUNNED, lowPoint(level, guardian, best.x, best.z), seconds(Config.STUN_DURATION.get()));
    }

    /** Endroit le plus proche où son corps tient sans toucher un mur, une tour ou une griffe ; faute de mieux, le centre de l'île. */
    static Vec3 clearSpot(ServerLevel level, DraconicGuardianEntity guardian, double x, double z, double search) {
        BlockPos o = guardian.getArenaOrigin();
        if (!Config.AVOID_ARENA.get()) return new Vec3(x, 0, z);
        Vec3 spot = Airspace.of(level, o).landing(level, x, z, 8, search);
        return spot != null ? spot : new Vec3(o.getX() + 0.5, 0, o.getZ() + 0.5);
    }

    public static void forceStun(DraconicGuardianEntity guardian) {
        if (guardian.level() instanceof ServerLevel level) {
            Fight fight = fight(guardian);
            releaseHold(guardian, fight);
            stun(level, guardian, fight);
        }
    }

    private static void tickTarget(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, List<ServerPlayer> players) {
        if (!Config.TARGET_SWITCH_ENABLED.get()) return;
        ServerPlayer current = player(level, fight.target);
        boolean attacking = guardian.getPhaseManager().getCurrentPhase() instanceof ChargeUpPhase
                || phaseType(guardian) == PhaseType.CHARGE_PLAYER || phaseType(guardian) == PhaseType.BOMBARD_PLAYER;
        if (current == null || (++fight.targetTimer >= seconds(Config.TARGET_SWITCH.get()) && !attacking)) {
            switchTarget(level, fight, players);
            current = player(level, fight.target);
        }
        if (current != null && level.getGameTime() % 10 == 0) {
            Signs.burst(level, Config.TARGET_SIGN, current.position().add(0, current.getBbHeight() + 0.6, 0), 3, 0.2, 0);
        }
    }

    public static void switchTarget(ServerLevel level, Fight fight, List<ServerPlayer> players) {
        fight.targetTimer = 0;
        if (players.isEmpty()) {
            fight.target = null;
            return;
        }
        List<ServerPlayer> options = new ArrayList<>(players);
        if (Config.TARGET_NEVER_SAME.get() && options.size() > 1) options.removeIf(p -> p.getUUID().equals(fight.target));
        ServerPlayer chosen = options.get(RANDOM.nextInt(options.size()));
        fight.lastTarget = fight.target;
        fight.target = chosen.getUUID();
        Signs.play(level, Config.TARGET_SIGN, chosen.position(), 2f, 1f);
    }

    // =====================================================================
    // Attaques ajoutées (Gardien rabaissé)
    // =====================================================================

    /** Dégâts d'une boule de feu de base de DE, touchée de plein fouet (formule de GuardianProjectileEntity.detonate). */
    static float fireballDamage() {
        return 6.0F * GuardianFightManager.PROJECTILE_POWER + 1.0F;
    }

    static Vec3 forward(DraconicGuardianEntity guardian) {
        float yaw = guardian.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(Mth.sin(yaw), 0, -Mth.cos(yaw));
    }

    private static void tickGroundAttacks(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (fight.attack != null) {
            tickAttack(level, guardian, fight);
            return;
        }
        if (fight.queued != null && fight.hold == Fight.Hold.LOWERED && fight.pinDone && fight.pinTicks <= 0) {
            if (--fight.queuedWait > 0) return;
            GroundAttack.Kind kind = fight.queued;
            fight.queued = null;
            startAttack(level, guardian, fight, kind, true);
            return;
        }
        if (fight.hold != Fight.Hold.LOWERED || phaseType(guardian) != PhaseType.HOVER || SpecialAttacks.active(fight) >= SpecialAttacks.slots(fight)) return;
        if (fight.pinTicks > 0 || !fight.pinDone || fight.holdTicks <= 0) return;
        if (fight.attackGap > 0) {
            fight.attackGap--;
            return;
        }
        fight.attackGap = seconds(Config.GROUND_GAP.at(fight.livePlayers));
        List<ServerPlayer> players = arenaPlayers(level, guardian);
        if (players.isEmpty()) return;
        ServerPlayer target = player(level, fight.target);
        if (target == null || !players.contains(target)) target = players.get(RANDOM.nextInt(players.size()));
        ServerPlayer aimed = target;
        // Une fois en bas il n'en bouge plus : seules les attaques avancées de DE qui se font sur place sont gardées.
        if (Config.ANCHOR_ADVANCED_ATTACKS.get() && RANDOM.nextDouble() * 100 < Config.ANCHOR_BASE_ATTACK_CHANCE.get()) {
            PhaseManager phases = guardian.getPhaseManager();
            if (RANDOM.nextBoolean()) phases.setPhase(PhaseType.LASER_BEAM).targetPlayer(target);
            else phases.setPhase(PhaseType.ARIAL_BOMBARD).targetPlayer(target);
            return;
        }
        // Seulement des attaques qui peuvent toucher quelqu'un là où sont les joueurs.
        List<Runnable> options = new ArrayList<>();
        if (Config.GROUND_ATTACKS.get()) {
            boolean flying = target.getY() > surface(level, target.getX(), target.getZ()) + 4.5;
            if (flying && Config.POUNCE.get() && pounce(level, guardian, new GroundAttack(GroundAttack.Kind.pounce, GroundAttack.Stage.WARN, 0), target)) {
                for (int i = 0; i < 3; i++) options.add(() -> startAttack(level, guardian, fight, GroundAttack.Kind.pounce));
            }
            if (Config.RUSH.get() && !flying && flatDistance(target, guardian.position()) >= 14 && rushRoom(level, guardian, headingTo(guardian, target), flatDistance(target, guardian.position())) >= RUSH_MIN) {
                options.add(() -> startAttack(level, guardian, fight, GroundAttack.Kind.rush));
            }
            Vec3 pos = guardian.position(), front = forward(guardian);
            if (Config.SHOCKWAVE.get() && players.stream().anyMatch(p -> flatDistance(p, pos) <= Config.SHOCKWAVE_MAX_RADIUS.get())) {
                options.add(() -> startAttack(level, guardian, fight, GroundAttack.Kind.shockwave));
            }
            if (Config.TAIL.get() && players.stream().anyMatch(p -> flatDistance(p, pos) <= Config.TAIL_RANGE.get()
                    && p.position().subtract(pos).multiply(1, 0, 1).dot(front) < 0)) {
                options.add(() -> startAttack(level, guardian, fight, GroundAttack.Kind.tail));
            }
            if (Config.BREATH.get() && flatDistance(target, pos) <= Config.BREATH_RANGE.get() + DE_HEAD_OFFSET) {
                options.add(() -> startAttack(level, guardian, fight, GroundAttack.Kind.breath));
            }
        }
        options.add(() -> SpecialAttacks.startNow(level, guardian, fight, SpecialAttacks.Kind.volley, aimed));
        if (Config.LOCK_WEIGHT.get() > 0) options.add(() -> SpecialAttacks.startNow(level, guardian, fight, SpecialAttacks.Kind.lock_laser, aimed));
        options.get(RANDOM.nextInt(options.size())).run();
    }

    private static double flatDistance(Entity e, Vec3 pos) {
        return Math.hypot(e.getX() - pos.x, e.getZ() - pos.z);
    }

    /** Tête du Gardien, comme DE la calcule pour son laser. */
    static Vec3 head(DraconicGuardianEntity guardian) {
        // Fusion : le dragon du temple est plus grand, on part de sa vraie gueule (sa zone de coups « tête »).
        return guardian.position().add(new Vec3(GuardianHitboxes.muzzle(guardian, 1)));
    }

    /** La gueule au repos : le cône du souffle ne bouge pas avec la tête, il reste exactement là où il est annoncé. */
    static Vec3 mouth(DraconicGuardianEntity guardian) {
        return guardian.position().add(forward(guardian).scale(MOUTH_AHEAD)).add(0, MOUTH_UP, 0);
    }

    public static void startAttack(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, GroundAttack.Kind kind) {
        startAttack(level, guardian, fight, kind, false);
    }

    private static void startAttack(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, GroundAttack.Kind kind, boolean forced) {
        // Le bond vise les joueurs en vol : le leur couper n'aurait aucun sens.
        boolean warn = Config.CUT_FLIGHT.get() && Config.CUT_FLIGHT_WARNING.get() > 0 && kind != GroundAttack.Kind.pounce;
        fight.attack = warn ? new GroundAttack(kind, GroundAttack.Stage.WARN, seconds(Config.CUT_FLIGHT_WARNING.get()))
                : new GroundAttack(kind, GroundAttack.Stage.TELEGRAPH, telegraphTicks(kind));
        fight.attack.players = fight.livePlayers;
        fight.attack.forced = forced;
        fight.attack.cutsFlight = kind != GroundAttack.Kind.pounce;
        if (warn) {
            for (ServerPlayer p : arenaPlayers(level, guardian)) Signs.play(level, Config.FLIGHT_CUT_SIGN, p.position(), 1.5f, 1f);
        } else {
            fight.attack.total = fight.attack.ticks;
            telegraphSound(level, guardian, kind);
            if (kind == GroundAttack.Kind.shockwave) shockwaveWarning(level, guardian);
        }
    }

    /** Message bien visible (barre d'action) aux joueurs de l'île : il faut sauter. */
    private static void shockwaveWarning(ServerLevel level, DraconicGuardianEntity guardian) {
        String text = Config.SHOCKWAVE_WARNING_TEXT.get();
        if (text == null || text.isBlank()) return;
        Component msg = (Config.autoShockwaveText(text) ? Component.translatableWithFallback("attack.betterchaosguardian.shockwave", "Shockwave: jump!") : Component.literal(text)).withStyle(net.minecraft.ChatFormatting.RED, net.minecraft.ChatFormatting.BOLD);
        for (ServerPlayer p : arenaPlayers(level, guardian)) p.displayClientMessage(msg, true);
    }

    /** Anneau posé sur le relief (hauteur du sol calculée à chaque point). */
    static void groundRing(ServerLevel level, Config.Sign sign, Vec3 center, double radius, int points, double lift) {
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2 * i / points;
            double x = center.x + Math.cos(angle) * radius, z = center.z + Math.sin(angle) * radius;
            Signs.burst(level, sign, new Vec3(x, surface(level, x, z) + lift, z), 1, 0, 0);
        }
    }

    private static int telegraphTicks(GroundAttack.Kind kind) {
        return switch (kind) {
            case shockwave -> seconds(Config.SHOCKWAVE_TELEGRAPH.get());
            case tail -> seconds(Config.TAIL_TELEGRAPH.get());
            case breath -> seconds(Config.BREATH_TELEGRAPH.get());
            case flight_cut -> 0;
            case rush -> RUSH_WARNING;
            case pounce -> POUNCE_WIND;
        };
    }

    private static void telegraphSound(ServerLevel level, DraconicGuardianEntity guardian, GroundAttack.Kind kind) {
        Config.Sign sign = signOf(kind);
        if (sign != null) Signs.play(level, sign, guardian.position(), 6f, 1f);
        Fight fight = fight(guardian);
        GroundAttack a = fight.attack;
        if (a == null) return;
        Vec3 pos = guardian.position(), front = forward(guardian);
        double ahead = Math.atan2(front.z, front.x);
        int ticks = Math.max(1, telegraphTicks(kind));
        a.side = RANDOM.nextBoolean() ? 1 : -1;
        if (kind == GroundAttack.Kind.shockwave) ownGesture(guardian, Gesture.REAR, ticks, null, null, 0, 0);
        else if (kind == GroundAttack.Kind.tail) ownGesture(guardian, Gesture.COIL, Math.max(1, ticks - LASH_LEAD), null, null, a.side, 0);
        else if (kind == GroundAttack.Kind.rush) {
            a.chain = Mth.nextInt(RANDOM, Math.min(Config.RUSH_MIN_CHAIN.get(), Config.RUSH_MAX_CHAIN.get()), Config.RUSH_MAX_CHAIN.get());
            aimRush(level, guardian, a, player(level, fight.target));
            Component run = Component.translatableWithFallback("attack.betterchaosguardian.rush", "Rush: get out of the lane!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
            for (ServerPlayer p : arenaPlayers(level, guardian)) p.displayClientMessage(run, true);
            ownGesture(guardian, Gesture.PAW, ticks, null, null, 0, 0);
            Effect.lane(level, feet(level, guardian), a.heading, a.length + 6, RUSH_WIDTH * 2, Effect.RED, ticks + 6);
        } else if (kind == GroundAttack.Kind.pounce) {
            ServerPlayer prey = player(level, fight.target);
            if (prey == null) prey = arenaPlayers(level, guardian).stream().findFirst().orElse(null);
            if (prey == null || !pounce(level, guardian, a, prey)) {
                a.ticks = 0;
                return;
            }
            a.grabbed = prey.getUUID();
            Component leap = Component.translatableWithFallback("attack.betterchaosguardian.pounce", "It is about to leap: change direction!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
            for (ServerPlayer p : arenaPlayers(level, guardian)) p.displayClientMessage(leap, true);
            ownGesture(guardian, Gesture.POUNCE, POUNCE_WIND + POUNCE_FLY + 26, prey, null, POUNCE_WIND, POUNCE_FLY);
            a.effect = Effect.sight(level, Effect.nextId(), head(guardian), prey.getBoundingBox().getCenter(), guardian, prey, 0.2, 0.7, Effect.RED, POUNCE_WIND);
        } else if (kind == GroundAttack.Kind.breath) {
            ownGesture(guardian, Gesture.INHALE, ticks, null, null, 0, 0);
            Effect.orb(level, Effect.nextId(), guardian, 0.3, 1.5, Effect.VIOLET, ticks);
        }
        switch (kind) {
            case shockwave -> a.effect = Effect.ring(level, pos, a.maxRadius, 1.5, 1.2, Effect.CYAN, ticks);
            case tail -> a.effect = Effect.zone(level, Effect.nextId(), pos, Config.TAIL_RANGE.get(), ahead + Math.PI, Math.PI / 2, 0, 1, true, Effect.ORANGE, ticks);
            case breath -> a.effect = Effect.zone(level, Effect.nextId(), mouth(guardian), Config.BREATH_RANGE.get(), ahead,
                    Math.toRadians(Config.BREATH_CONE.get() / 2), 0, 1, true, Effect.VIOLET, ticks);
            case flight_cut, rush, pounce -> {
            }
        }
    }

    private static Config.Sign signOf(GroundAttack.Kind kind) {
        return switch (kind) {
            case shockwave -> Config.SHOCKWAVE_SIGN;
            case tail -> Config.TAIL_SIGN;
            case breath -> Config.BREATH_SIGN;
            case flight_cut -> null;
            case rush, pounce -> Config.DIVE_SIGN;
        };
    }

    private static void tickAttack(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        GroundAttack a = fight.attack;
        switch (a.stage) {
            case WARN -> {
                if (level.getGameTime() % 4 == 0) {
                    for (ServerPlayer p : arenaPlayers(level, guardian)) Signs.burst(level, Config.FLIGHT_CUT_SIGN, p.position(), 4, 0.4, 0.01);
                }
                if (--a.ticks <= 0) {
                    a.stage = GroundAttack.Stage.TELEGRAPH;
                    a.ticks = telegraphTicks(a.kind);
                    a.total = a.ticks;
                    telegraphSound(level, guardian, a.kind);
                    if (a.kind == GroundAttack.Kind.shockwave) shockwaveWarning(level, guardian);
                }
            }
            case TELEGRAPH -> {
                if (a.cutsFlight) cutFlight(level, guardian, fight, false);
                telegraph(level, guardian, a);
                if (a.kind == GroundAttack.Kind.rush) fight.holdYaw = Mth.approachDegrees(fight.holdYaw, (float) Math.toDegrees(a.heading) + 90, a.total <= CHAIN_WARNING ? 24 : 9);
                if (a.kind == GroundAttack.Kind.pounce) {
                    ServerPlayer prey = player(level, a.grabbed);
                    if (prey != null) turnTo(guardian, fight, prey.position(), 7);
                    // Il ne corrige plus son bond dans les derniers instants : c'est là qu'on l'esquive.
                    if (prey != null && a.ticks > 4) pounce(level, guardian, a, prey);
                }
                // La queue part un peu avant le coup, pour claquer pile au bon moment.
                if (a.kind == GroundAttack.Kind.tail && a.ticks == Math.min(a.total, LASH_LEAD)) {
                    ownGesture(guardian, Gesture.LASH, 30, null, null, a.side, 0);
                }
                if (a.kind == GroundAttack.Kind.tail && a.ticks == Math.min(a.total, SLASH_LEAD)) {
                    Vec3 back = forward(guardian).scale(-1);
                    Effect.slash(level, new Vec3(guardian.getX(), stand(level, guardian.getX(), guardian.getZ()), guardian.getZ()), Math.atan2(back.z, back.x), Config.TAIL_RANGE.get(), a.side, Effect.ORANGE, 16);
                }
                if (--a.ticks <= 0) {
                    a.stage = GroundAttack.Stage.ACTIVE;
                    a.activeTicks = 0;
                    a.radius = 0;
                    if (a.kind == GroundAttack.Kind.shockwave) {
                        Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, guardian.position(), 6f, 0.7f);
                        showWave(level, guardian.position(), a);
                        ownGesture(guardian, Gesture.SLAM, 36, null, null, 0, 0);
                        Effect.cracks(level, new Vec3(guardian.getX(), stand(level, guardian.getX(), guardian.getZ()), guardian.getZ()), 10, Effect.CYAN, 60);
                    } else if (a.kind == GroundAttack.Kind.pounce) {
                        if (a.aim == null) {
                            fight.attack = null;
                            stalk(level, guardian, fight);
                            return;
                        }
                        a.from = guardian.position();
                        GuardianMotion.stand(guardian, 0);
                        MotionPacket.play(guardian, Gesture.POUNCE, POUNCE_WIND + POUNCE_FLY + 26, player(level, a.grabbed), a.aim, POUNCE_WIND, POUNCE_FLY, POUNCE_WIND);
                        Effect.cracks(level, feet(level, guardian), 8, Effect.ORANGE, 60);
                        Effect.blast(level, feet(level, guardian).add(0, 0.5, 0), 5, Effect.ORANGE, 10);
                        Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, guardian.position(), 6f, 1.3f);
                    } else if (a.kind == GroundAttack.Kind.rush) {
                        ownGesture(guardian, Gesture.RUN, 200, null, null, 0, 0);
                    } else if (a.kind == GroundAttack.Kind.breath) {
                        Vec3 front = forward(guardian);
                        int ticks = Math.max(1, seconds(Config.BREATH_DURATION.get()));
                        double ahead = Math.atan2(front.z, front.x), half = Math.toRadians(Config.BREATH_CONE.get() / 2);
                        a.effect = Effect.zone(level, Effect.nextId(), mouth(guardian), Config.BREATH_RANGE.get(), ahead, half, 1, 1, true, Effect.MAGENTA, ticks);
                        Effect.breath(level, guardian, mouth(guardian), ahead, half, Config.BREATH_RANGE.get(), half * 0.4, Effect.MAGENTA, ticks);
                        ownGesture(guardian, Gesture.BREATH, ticks, null, null, 0, 0);
                    }
                }
            }
            case ACTIVE -> {
                boolean done = active(level, guardian, fight, a);
                a.activeTicks++;
                if (done) {
                    fight.attack = null;
                    stalk(level, guardian, fight);
                    fight.attackGap = seconds(Config.GROUND_GAP.at(fight.livePlayers));
                }
            }
        }
    }

    /** Anneau lumineux qui suit exactement l'onde de choc. */
    static void showWave(ServerLevel level, Vec3 center, GroundAttack a) {
        int ticks = (int) Math.max(1, (a.maxRadius - a.radius) / (Config.SHOCKWAVE_SPEED.get() / 20.0));
        a.effect = Effect.ring(level, center, a.radius, a.maxRadius, 1.4, Effect.CYAN, ticks);
    }

    private static void telegraph(ServerLevel level, DraconicGuardianEntity guardian, GroundAttack a) {
        if (level.getGameTime() % (a.kind == GroundAttack.Kind.shockwave ? 2 : 3) != 0) return;
        Vec3 pos = guardian.position();
        switch (a.kind) {
            case shockwave -> {
                double max = a.maxRadius;
                double r = Math.max(1.5, max * a.ticks / Math.max(1.0, a.total));
                groundRing(level, Config.SHOCKWAVE_EDGE_SIGN, pos, r, Mth.clamp((int) (r * 5), 16, 140), 0.15);
                groundRing(level, Config.SHOCKWAVE_EDGE_SIGN, pos, max, Mth.clamp((int) (max * 3), 16, 120), 0.15);
            }
            case tail -> {
                Vec3 back = forward(guardian).scale(-1);
                Signs.line(level, Config.TAIL_SIGN, pos, pos.add(back.scale(Config.TAIL_RANGE.get())), 1.0);
            }
            case breath -> {
                Vec3 head = mouth(guardian);
                Vec3 f = forward(guardian);
                double half = Math.toRadians(Config.BREATH_CONE.get() / 2);
                for (int i = 0; i < 6; i++) {
                    double angle = (RANDOM.nextDouble() * 2 - 1) * half;
                    Vec3 dir = rotateY(f, angle);
                    Vec3 start = head.add(dir.scale(Config.BREATH_RANGE.get()));
                    Signs.moving(level, Config.BREATH_SIGN, start, head.subtract(start).scale(0.08));
                }
            }
            case flight_cut, rush, pounce -> {
            }
        }
    }

    /** Applique l'attaque ; renvoie vrai quand elle est terminée. */
    private static boolean active(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, GroundAttack a) {
        if (a.cutsFlight) cutFlight(level, guardian, fight, false);
        DamageSource source = DEDamage.guardian(level, guardian);
        Vec3 pos = guardian.position();
        switch (a.kind) {
            case shockwave -> {
                double previous = a.radius;
                a.radius += Config.SHOCKWAVE_SPEED.get() / 20.0;
                double width = Config.SHOCKWAVE_WIDTH.get();
                for (ServerPlayer p : arenaPlayers(level, guardian)) {
                    double dx = p.getX() - pos.x, dz = p.getZ() - pos.z;
                    double d = Math.sqrt(dx * dx + dz * dz);
                    // Au sol (sur le relief, pas sous un toit) et l'anneau passe sur lui ce tick-ci.
                    boolean onSurface = p.onGround() && p.getY() >= surface(level, p.getX(), p.getZ()) - 1.5;
                    if (onSurface && d <= a.radius && d >= previous - width && a.hit.add(p.getUUID())) {
                        p.hurt(source, (float) (fireballDamage() * Config.SHOCKWAVE_DAMAGE.at(a.players)));
                    }
                }
                groundRing(level, Config.SHOCKWAVE_EDGE_SIGN, pos, a.radius, Mth.clamp((int) (a.radius * 6), 16, 160), 0.15);
                if (a.activeTicks % 2 == 0) {
                    groundRing(level, Config.SHOCKWAVE_SIGN, pos, a.radius, Mth.clamp((int) (a.radius * 1.5), 8, 48), 0.6);
                }
                return a.radius >= a.maxRadius;
            }
            case tail -> {
                Vec3 back = forward(guardian).scale(-1);
                double range = Config.TAIL_RANGE.get();
                for (ServerPlayer p : arenaPlayers(level, guardian)) {
                    Vec3 rel = p.position().subtract(pos);
                    Vec3 flat = new Vec3(rel.x, 0, rel.z);
                    if (flat.length() <= range && Math.abs(rel.y) <= range / 2 && flat.dot(back) > 0) {
                        p.hurt(source, (float) (fireballDamage() * Config.TAIL_DAMAGE.at(a.players)));
                        p.knockback(Config.TAIL_KNOCKBACK.get(), pos.x - p.getX(), pos.z - p.getZ());
                        p.hurtMarked = true;
                    }
                }
                Signs.line(level, Config.TAIL_SIGN, pos, pos.add(back.scale(range)), 0.5);
                for (int i = -2; i <= 2; i++) Arena.smash(level, guardian, feet(level, guardian).add(rotateY(back, i * 0.6).scale(range * 0.65)), 4.5, 6);
                return true;
            }
            case breath -> {
                int duration = Math.max(1, seconds(Config.BREATH_DURATION.get()));
                int hits = Math.max(1, duration / 10);
                Vec3 head = mouth(guardian);
                Vec3 f = forward(guardian);
                double half = Math.toRadians(Config.BREATH_CONE.get() / 2);
                double range = Config.BREATH_RANGE.get();
                for (int i = 0; i < 4; i++) {
                    Vec3 dir = rotateY(f, (RANDOM.nextDouble() * 2 - 1) * half).add(0, -0.15, 0);
                    Signs.moving(level, Config.BREATH_SIGN, head, dir.scale(range / 20.0));
                }
                if (a.activeTicks % 10 == 0) {
                    for (ServerPlayer p : arenaPlayers(level, guardian)) {
                        Vec3 rel = p.position().subtract(head);
                        Vec3 flat = new Vec3(rel.x, 0, rel.z);
                        if (rel.length() <= range && flat.lengthSqr() > 1e-4 && Math.acos(Mth.clamp(flat.normalize().dot(f), -1, 1)) <= half) {
                            p.hurt(source, (float) (fireballDamage() * Config.BREATH_DAMAGE.at(a.players) / hits));
                        }
                    }
                }
                return a.activeTicks >= duration;
            }
            case rush -> {
                return rush(level, guardian, fight, a);
            }
            case pounce -> {
                return leap(level, guardian, fight, a);
            }
            case flight_cut -> {
                return a.activeTicks >= TEST_FLIGHT_CUT_TICKS;
            }
        }
        return true;
    }

    // =====================================================================
    // Au sol : marche et charge
    // =====================================================================

    /** Préavis de la charge en ticks, demi-largeur touchée, course minimale, vitesse maximale et freinage pendant le dérapage. */
    private static final int RUSH_WARNING = 26, SKID_TICKS = 26, CHAIN_WARNING = 13, CHAIN_SKID = 17, TOSS_TICKS = 56;
    private static final double RUSH_WIDTH = 4, RUSH_MIN = 9, RUSH_SPEED = 1.9, SKID_DRAG = 0.87, SKID_TURN = Math.toRadians(105);
    /** Il ne s'éloigne pas plus du centre : en marchant, puis en chargeant. */
    private static final double WALK_LEASH = 5, RUSH_LEASH = 27;
    private static final double WALK_SPEED = 0.17;

    static float footing(ServerLevel level, DraconicGuardianEntity guardian) {
        return (float) Math.max(0.5, guardian.getY() - stand(level, guardian.getX(), guardian.getZ()));
    }

    private static Vec3 feet(ServerLevel level, DraconicGuardianEntity guardian) {
        return new Vec3(guardian.getX(), stand(level, guardian.getX(), guardian.getZ()), guardian.getZ());
    }

    /** Entre deux attaques, posé : il suit sa cible des yeux. */
    private static void stalk(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (fight.hold != Fight.Hold.LOWERED || GuardianMotion.altitude(guardian) == 0) return;
        ownGesture(guardian, Gesture.STALK, 1200, player(level, fight.target), null, 0, 0);
    }

    /** Marche lente vers la cible, sans s'éloigner du centre ni entrer dans une ruine. */
    private static void tickWalk(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (!Config.GROUND_WALK.get() || !fight.pinDone || fight.pinTicks > 0 || fight.attack != null || !fight.specials.isEmpty() || phaseType(guardian) != PhaseType.HOVER || fight.holdPoint == null) return;
        ServerPlayer target = player(level, fight.target);
        Vec3 centre = Vec3.atCenterOf(guardian.getArenaOrigin()), at = fight.holdPoint;
        Vec3 goal = centre;
        if (target != null) {
            Vec3 out = target.position().subtract(centre).multiply(1, 0, 1);
            goal = centre.add(out.lengthSqr() < 1 ? Vec3.ZERO : out.normalize().scale(Math.min(WALK_LEASH, Math.max(0, out.length() - 16))));
        }
        Vec3 way = goal.subtract(at).multiply(1, 0, 1);
        if (way.length() < 1) return;
        Vec3 step = way.normalize().scale(Math.min(WALK_SPEED, way.length() * 0.1));
        if (way.normalize().dot(forward(guardian)) > 0 && blocked(level, guardian, at, way.normalize(), 13)) return;
        fight.holdPoint = at.add(step);
        guardian.setPos(fight.holdPoint);
    }

    /** Une ruine se trouve à cette distance devant lui, sur sa largeur. */
    private static boolean blocked(ServerLevel level, DraconicGuardianEntity guardian, Vec3 at, Vec3 dir, double reach) {
        for (double side = -3; side <= 3; side += 1.5) {
            BlockPos p = BlockPos.containing(at.x + dir.x * reach - dir.z * side, 0, at.z + dir.z * reach + dir.x * side);
            int ground = stand(level, at.x, at.z);
            for (int y = 0; y < 4; y++) if (Arena.isCover(level, guardian.getArenaOrigin(), p.atY(ground + y))) return true;
        }
        return false;
    }

    private static double headingTo(DraconicGuardianEntity guardian, Entity target) {
        return Math.atan2(target.getZ() - guardian.getZ(), target.getX() - guardian.getX());
    }

    /** Longueur de course possible dans cette direction : jusqu'à dépasser la cible, sans traverser une ruine ni quitter la cour. */
    private static double rushRoom(ServerLevel level, DraconicGuardianEntity guardian, double heading, double distance) {
        Vec3 dir = new Vec3(Math.cos(heading), 0, Math.sin(heading)), centre = Vec3.atCenterOf(guardian.getArenaOrigin()), at = guardian.position();
        double wanted = distance + 4;
        for (double d = 1; d <= wanted; d++) {
            Vec3 p = at.add(dir.scale(d));
            if (Math.hypot(p.x - centre.x, p.z - centre.z) > RUSH_LEASH && p.subtract(centre).dot(dir) > 0 || !Config.BREAK_BLOCKS.get() && blocked(level, guardian, p, dir, 14) || walled(level, guardian, p, dir)) return d - 1;
        }
        return wanted;
    }

    /** Une griffe, une tour ou un mur, trop haut pour être écrasé, juste devant son museau ou ses épaules. */
    private static boolean walled(ServerLevel level, DraconicGuardianEntity guardian, Vec3 at, Vec3 dir) {
        double floor = guardian.getArenaOrigin().getY() + fr.chaostemple.arena.Relief.COURT_HEIGHT;
        for (double ahead = 6; ahead <= 15; ahead += 3) for (double side = -4; side <= 4; side += 4) {
            if (tall(level, guardian, at.x + dir.x * ahead - dir.z * side, at.z + dir.z * ahead + dir.x * side, floor)) return true;
        }
        return false;
    }

    private static boolean tall(ServerLevel level, DraconicGuardianEntity guardian, double x, double z, double floor) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        return y > floor + 7 && !Arena.isCover(level, guardian.getArenaOrigin(), BlockPos.containing(x, y - 1, z));
    }

    /** Combien de points de son corps, de la gueule au bout de la queue, tomberaient dans un mur à cet endroit, tourné vers heading. */
    static int bodyHits(ServerLevel level, DraconicGuardianEntity guardian, Vec3 at, double heading) {
        double floor = guardian.getArenaOrigin().getY() + fr.chaostemple.arena.Relief.COURT_HEIGHT;
        int hits = 0;
        double cos = Math.cos(heading), sin = Math.sin(heading);
        for (double r = -27; r <= 19; r += 2.5) {
            // La queue et le cou se courbent : plus on s'éloigne du corps, plus il faut de place de chaque côté.
            double wide = 2 + Math.max(0, r < 0 ? -r - 8 : r - 4) * 0.35;
            for (int side = -1; side <= 1; side++) if (tall(level, guardian, at.x + cos * r - sin * side * wide, at.z + sin * r + cos * side * wide, floor - 5)) hits++;
        }
        return hits;
    }

    /** Côté du dérapage où ni la tête ni la queue ne balaient une griffe ; prefer si les deux sont libres. */
    private static int skidSide(ServerLevel level, DraconicGuardianEntity guardian, Vec3 at, double heading, int prefer) {
        double floor = guardian.getArenaOrigin().getY() + fr.chaostemple.arena.Relief.COURT_HEIGHT;
        int[] hits = new int[2];
        for (int k = 0; k < 2; k++) for (double turn = 0.15; turn <= 1; turn += 0.17) {
            double f = heading + SKID_TURN * turn * (k == 0 ? prefer : -prefer);
            for (double r = 6; r <= 24; r += 3) {
                if (tall(level, guardian, at.x - Math.cos(f) * r, at.z - Math.sin(f) * r, floor)) hits[k]++;
                if (r <= 15 && tall(level, guardian, at.x + Math.cos(f) * r, at.z + Math.sin(f) * r, floor)) hits[k] += 2;
            }
        }
        return hits[1] < hits[0] ? -prefer : prefer;
    }

    private static void aimRush(ServerLevel level, DraconicGuardianEntity guardian, GroundAttack a, ServerPlayer target) {
        if (target == null) target = arenaPlayers(level, guardian).stream().findFirst().orElse(null);
        a.heading = target == null ? Math.toRadians(guardian.getYRot() - 90) : headingTo(guardian, target);
        a.length = Math.max(RUSH_MIN, rushRoom(level, guardian, a.heading, target == null ? 20 : flatDistance(target, guardian.position())));
    }

    /** Il galope dans le couloir annoncé, puis se met en travers et dérape. Vrai quand il est arrêté. */
    private static boolean rush(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, GroundAttack a) {
        Vec3 dir = new Vec3(Math.cos(a.heading), 0, Math.sin(a.heading));
        double glide = a.speed * SKID_DRAG / (1 - SKID_DRAG);
        if (a.skid == 0) {
            a.speed = Math.min(RUSH_SPEED, a.speed + 0.22);
            fight.holdYaw = Mth.approachDegrees(fight.holdYaw, (float) Math.toDegrees(a.heading) + 90, 12);
            if (a.activeTicks % 6 == 0) Effect.cracks(level, feet(level, guardian).add(dir.scale(2)), 3, Effect.ORANGE, 30);
            if (a.run + glide >= a.length || a.grabbed != null) {
                a.skid = 1;
                // Il dérape du côté du prochain joueur visé, pour repartir aussitôt.
                ServerPlayer after = a.chain > 1 ? nextPrey(level, guardian, fight, a) : null;
                if (after != null) {
                    fight.target = after.getUUID();
                    double turn = Math.IEEEremainder(headingTo(guardian, after) - a.heading, Math.PI * 2);
                    a.side = turn < 0 ? -1 : 1;
                }
                a.side = skidSide(level, guardian, guardian.position().add(dir.scale(glide)), a.heading, a.side);
                a.startYaw = fight.holdYaw;
                ownGesture(guardian, Gesture.SKID, SKID_TICKS, null, null, a.side, 0);
                Effect.skid(level, feet(level, guardian), a.heading, glide, SKID_TURN * a.side, Effect.ORANGE, 80);
                Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, guardian.position(), 5f, 1.4f);
            }
        }
        if (a.skid > 0) {
            a.speed *= SKID_DRAG;
            double k = Mth.clamp(a.skid / 16.0, 0, 1);
            fight.holdYaw = (float) (a.startYaw + Math.toDegrees(SKID_TURN) * a.side * k * k * (3 - 2 * k));
            a.skid++;
        }
        a.run += a.speed;
        Vec3 nose = guardian.position().add(dir.scale(a.speed + 5));
        Arena.smash(level, guardian, new Vec3(nose.x, stand(level, guardian.getX(), guardian.getZ()), nose.z), a.skid > 0 ? 6 : 4.5, 8);
        fight.holdPoint = guardian.position().add(dir.scale(a.speed));
        guardian.setPos(fight.holdPoint);
        guardian.setDeltaMovement(Vec3.ZERO);
        guardian.setYRot(fight.holdYaw);
        // Touché une seule fois, s'il est dans le corps au passage ; en l'air au-dessus de lui, on ne risque rien.
        if (a.speed > 0.25) for (ServerPlayer p : arenaPlayers(level, guardian)) {
            Vec3 rel = p.position().subtract(guardian.position());
            double along = rel.x * dir.x + rel.z * dir.z, across = Math.abs(rel.x * dir.z - rel.z * dir.x);
            if (along < -7 || along > 12 || across > RUSH_WIDTH || Math.abs(rel.y) > 7 || !a.hit.add(p.getUUID())) continue;
            p.hurt(DEDamage.guardian(level, guardian), (float) (fireballDamage() * Config.RUSH_DAMAGE.at(a.players)));
            if (Config.GRAB.get() && a.grabbed == null && p.isAlive() && a.skid == 0 && RANDOM.nextInt(2) == 0) {
                a.grabbed = p.getUUID();
                fr.chaostemple.guardian.GrabPacket.send(p, guardian, (int) SKID_TICKS + TOSS_TICKS + 20);
                Signs.play(level, Config.TAIL_SIGN, p.position(), 3f, 0.5f);
            } else {
                p.knockback(1.9, -dir.x, -dir.z);
                p.hurtMarked = true;
            }
        }
        if (a.grabbed != null) return a.skid > CHAIN_SKID && toss(level, guardian, a);
        if (a.skid <= (a.chain > 1 ? CHAIN_SKID : SKID_TICKS)) return false;
        if (--a.chain <= 0) return true;
        // Encore une : il repart presque aussitôt, sur le même joueur ou sur un autre.
        a.stage = GroundAttack.Stage.TELEGRAPH;
        a.ticks = a.total = CHAIN_WARNING;
        a.run = a.speed = 0;
        a.skid = 0;
        a.hit.clear();
        aimRush(level, guardian, a, player(level, fight.target));
        ownGesture(guardian, Gesture.PAW, CHAIN_WARNING, null, null, 0, 0);
        Effect.lane(level, feet(level, guardian), a.heading, a.length + 6, RUSH_WIDTH * 2, Effect.RED, CHAIN_WARNING + 6);
        telegraphSoundOnly(level, guardian);
        return false;
    }

    // =====================================================================
    // Bond sur un joueur en vol
    // =====================================================================

    /** Élan, vol jusqu'à la proie, retombée, et temps qu'il met à se redresser avant de secouer celui qu'il a pris (ticks) ; portée et hauteur maximales du bond. */
    private static final int POUNCE_WIND = 18, POUNCE_FLY = 13, POUNCE_FALL = 14, POUNCE_SHAKE = 16;
    private static final double POUNCE_REACH = 44, POUNCE_HEIGHT = 34;

    /** Prépare un bond vers ce joueur : où il sera, et où retomber. Faux si un mur ou une griffe gêne, ou s'il est hors de portée. */
    private static boolean pounce(ServerLevel level, DraconicGuardianEntity guardian, GroundAttack a, ServerPlayer prey) {
        Vec3 from = guardian.position(), at = prey.getBoundingBox().getCenter().add(prey.getKnownMovement().multiply(1, 0.5, 1).scale(6));
        Vec3 way = at.subtract(from);
        double flat = way.horizontalDistance();
        if (a.forced) {
            // Commande d'essai : au sol ou trop loin, il bondit quand même, vers un point à sa portée.
            Vec3 toward = flat < 1 ? forward(guardian) : way.multiply(1, 0, 1).scale(1 / flat);
            at = from.add(toward.scale(Mth.clamp(flat, 6, 30))).add(0, Mth.clamp(way.y, 15, POUNCE_HEIGHT - 4), 0);
            way = at.subtract(from);
            flat = way.horizontalDistance();
        }
        if (flat > POUNCE_REACH || way.y > POUNCE_HEIGHT || way.y < 3) return false;
        Vec3 dir = flat < 1 ? forward(guardian) : way.multiply(1, 0, 1).scale(1 / flat);
        // La gueule est loin devant lui : c'est elle qui doit arriver sur le joueur.
        Vec3 aim = at.subtract(dir.scale(Math.min(flat, 7))).subtract(0, 12.5, 0); // cou tendu, elle est à douze blocs au-dessus de lui
        aim = new Vec3(aim.x, Math.max(aim.y, from.y + 2), aim.z);
        Airspace air = Airspace.of(level, guardian.getArenaOrigin());
        if (Config.AVOID_ARENA.get() && !air.clear(new Vec3(from.x, from.y + 3, from.z), aim, 5, 1)) return false;
        Vec3 centre = Vec3.atCenterOf(guardian.getArenaOrigin()), out = aim.subtract(centre).multiply(1, 0, 1);
        if (out.length() > 14) out = out.normalize().scale(14);
        Vec3 spot = clearSpot(level, guardian, centre.x + out.x, centre.z + out.z, 14);
        a.aim = aim;
        a.land = lowPoint(level, guardian, spot.x, spot.z);
        return true;
    }

    /** Il monte, mord au sommet, puis retombe lourdement dans la cour. */
    private static boolean leap(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, GroundAttack a) {
        int t = a.activeTicks + 1;
        Vec3 pos;
        if (t <= POUNCE_FLY) {
            double k = (double) t / POUNCE_FLY, rise = 1 - (1 - k) * (1 - k);
            pos = new Vec3(Mth.lerp(k, a.from.x, a.aim.x), Mth.lerp(rise, a.from.y, a.aim.y), Mth.lerp(k, a.from.z, a.aim.z));
        } else {
            double k = Math.min(1, (double) (t - POUNCE_FLY) / POUNCE_FALL);
            pos = new Vec3(Mth.lerp(k, a.aim.x, a.land.x), Mth.lerp(k * k, a.aim.y, a.land.y), Mth.lerp(k, a.aim.z, a.land.z));
        }
        fight.holdPoint = pos;
        guardian.setPos(pos);
        guardian.setDeltaMovement(Vec3.ZERO);
        Vec3 course = a.aim.subtract(a.from);
        if (course.horizontalDistance() > 2 && t <= POUNCE_FLY) fight.holdYaw = Mth.approachDegrees(fight.holdYaw, (float) Math.toDegrees(Math.atan2(course.x, -course.z)), 14);
        guardian.setYRot(fight.holdYaw);
        if (t >= 4 && t <= POUNCE_FLY + 3) {
            Vec3 jaws = head(guardian), chest = pos.add(0, 3, 0);
            for (ServerPlayer p : arenaPlayers(level, guardian)) {
                Vec3 c = p.getBoundingBox().getCenter();
                if (c.distanceTo(jaws) > 4.5 && c.distanceTo(chest) > 5 || !a.hit.add(p.getUUID())) continue;
                p.hurt(DEDamage.guardian(level, guardian), (float) (fireballDamage() * Config.POUNCE_DAMAGE.at(a.players)));
                if (Config.GRAB.get() && a.caught == null && p.isAlive() && RANDOM.nextInt(2) == 0) { // attrapé en plein vol : il retombe avec, puis le secoue
                    a.caught = p.getUUID();
                    fr.chaostemple.guardian.GrabPacket.send(p, guardian, POUNCE_FLY - t + POUNCE_FALL + POUNCE_SHAKE + TOSS_TICKS + 20);
                } else Impulse.send(p, forward(guardian).scale(0.9).add(0, -0.7, 0));
                Signs.play(level, Config.TAIL_SIGN, c, 4f, 0.6f);
                Effect.blast(level, c, 4, Effect.RED, 9);
            }
        }
        if (a.caught != null && a.toss < 0) {
            ServerPlayer p = player(level, a.caught);
            if (p != null) {
                Vec3 jaws = head(guardian);
                if (p.position().distanceTo(jaws) > 7) p.teleportTo(jaws.x, jaws.y - 0.9, jaws.z);
                p.resetFallDistance();
            }
        }
        if (t < POUNCE_FLY + POUNCE_FALL) return false;
        if (t == POUNCE_FLY + POUNCE_FALL) {
            Vec3 floor = feet(level, guardian);
            GuardianMotion.stand(guardian, footing(level, guardian));
            ownGesture(guardian, Gesture.SLAM, 30, null, null, 0, 0);
            Effect.cracks(level, floor, 11, Effect.ORANGE, 80);
            Effect.blast(level, floor.add(0, 0.6, 0), 8, Effect.ORANGE, 12);
            Arena.smash(level, guardian, floor, 8, 8);
            Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, guardian.position(), 7f, 0.7f);
            for (ServerPlayer p : arenaPlayers(level, guardian)) {
                if (p.onGround() && flatDistance(p, pos) < 7 && a.hit.add(p.getUUID())) p.hurt(DEDamage.guardian(level, guardian), (float) (fireballDamage() * Config.POUNCE_DAMAGE.at(a.players) * 0.6));
            }
        }
        if (a.caught != null) {
            a.grabbed = a.caught;
            return t >= POUNCE_FLY + POUNCE_FALL + POUNCE_SHAKE && toss(level, guardian, a);
        }
        return t >= POUNCE_FLY + POUNCE_FALL + 22;
    }

    // =====================================================================
    // Charge en vol
    // =====================================================================

    /** Ticks d'élan, durée maximale de la course, vitesse maximale (blocs par tick) et correction de trajectoire par tick (radians) ; à DASH_LOCK blocs, il ne corrige plus du tout. */
    private static final int DASH_WIND = 22, DASH_MAX = 46;
    private static final double DASH_SPEED = 3.1, DASH_ACCELERATION = 0.34, DASH_HOMING = Math.toRadians(0.9), DASH_LOCK = 34;
    /** Où se trouve sa gueule pendant la course : autant devant lui, autant plus bas. */
    private static final double DASH_REACH = 14, DASH_DROP = 6.2;

    /** Vrai pendant la charge de DE quand c'est nous qui conduisons : il vise le joueur là où il est, en l'air comme au sol. */
    public static boolean steersCharge(DraconicGuardianEntity guardian) {
        if (guardian == null || !Config.on() || !Config.AERIAL_CHARGE.get() || guardian.level().isClientSide) return false;
        Fight fight = FIGHTS.get(guardian.getUUID());
        return fight != null && fight.started && fight.hold == Fight.Hold.NONE && !fight.failed.contains("charge") && !fight.failed.contains("all");
    }

    private static void tickCharge(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (phaseType(guardian) != PhaseType.CHARGE_PLAYER || !steersCharge(guardian)) return;
        ServerPlayer prey = player(level, fight.target);
        if (prey == null) prey = arenaPlayers(level, guardian).stream().findFirst().orElse(null);
        if (prey == null) return;
        Vec3 pos = guardian.position(), chest = prey.getBoundingBox().getCenter();
        Airspace air = Airspace.of(level, guardian.getArenaOrigin());
        // Cou tendu, sa gueule est loin devant lui et plus bas : c'est elle qu'il amène sur sa proie.
        Vec3 flatWay = chest.subtract(pos).multiply(1, 0, 1), ahead = flatWay.lengthSqr() < 1 ? forward(guardian) : flatWay.normalize();
        // Où elle est vraiment à cet instant, geste compris, un peu lissé : c'est cet écart qu'il rattrape pour l'amener à hauteur du joueur.
        Vec3 maw = head(guardian).subtract(pos);
        if (fight.dashTicks <= DASH_WIND + 4) {
            fight.dashDrop = DASH_DROP;
            fight.dashReach = DASH_REACH;
        } else {
            fight.dashDrop += (Mth.clamp(-maw.y, 1, 11) - fight.dashDrop) * 0.3;
            fight.dashReach += (Mth.clamp(maw.horizontalDistance(), 9, 18) - fight.dashReach) * 0.3;
        }
        Vec3 goal = chest.subtract(ahead.scale(fight.dashReach)).add(0, fight.dashDrop, 0);
        if (fight.dashOut > 0) {
            climbOut(level, guardian, fight, air);
            return;
        }
        fight.dashTicks++;
        if (fight.dashTicks == 1) {
            Effect.sight(level, Effect.nextId(), head(guardian), chest, guardian, prey, 0.25, 0.9, Effect.RED, DASH_WIND);
            Signs.play(level, Config.DIVE_SIGN, pos, 8f, 1.2f);
        }
        if (fight.dashTicks <= DASH_WIND) {
            // Il freine, se cabre, recule un peu et se tourne vers lui.
            Vec3 drift = guardian.getDeltaMovement().scale(0.94);
            // Trop près, il plongerait à la verticale : il recule d'abord pour arriver à plat.
            Vec3 retreat = ahead.scale(-1.5 * Mth.clamp((54 - flatWay.length()) / 22, 0, 1)).add(0, 0.15, 0).subtract(drift);
            drift = drift.add(retreat.length() > 0.17 ? retreat.normalize().scale(0.17) : retreat);
            guardian.setDeltaMovement(drift);
            Vec3 next = pos.add(drift);
            guardian.setPos(next.x, Math.max(next.y, Math.min(air.cruise(next.x, next.z), next.y + 1.2)), next.z);
            guardian.setYRot(Mth.approachDegrees(guardian.getYRot(), (float) Math.toDegrees(Math.atan2(ahead.x, -ahead.z)), 9));
            if (fight.dashTicks == DASH_WIND) {
                Vec3 lead = goal.add(prey.getKnownMovement().scale(Math.min(10, goal.distanceTo(pos) / DASH_SPEED * 0.6))).subtract(pos).multiply(1, 0, 1);
                fight.dash = lead.lengthSqr() < 1 ? ahead : lead.normalize();
                fight.dashFrom = guardian.position();
                fight.dashLow = dashHeight(air, goal, chest, fight.dashDrop);
                fight.dashSpeed = 0.6;
                fight.dashRise = 0;
                fight.dashPace = drift.dot(fight.dash);
                Effect.blast(level, pos.add(0, 3, 0), 6, Effect.ORANGE, 10);
            }
            return;
        }
        // Le cap ne se corrige que lentement (c'est ce qui permet d'esquiver) ; la hauteur, elle, suit la proie, et il arrive à plat sur elle.
        Vec3 dir = fight.dash == null ? ahead : fight.dash, from = fight.dashFrom == null ? pos : fight.dashFrom, want = goal.subtract(pos).multiply(1, 0, 1);
        double left = want.dot(dir);
        boolean past = left < 0;
        if (left > DASH_LOCK) {
            double off = Math.IEEEremainder(Math.atan2(want.z, want.x) - Math.atan2(dir.z, dir.x), Math.PI * 2), turn = Mth.clamp(off, -DASH_HOMING, DASH_HOMING);
            dir = rotateY(dir, turn);
        }
        fight.dash = dir;
        fight.dashSpeed = Math.min(DASH_SPEED, fight.dashSpeed + DASH_ACCELERATION);
        // De très haut, il avance moins vite pour avoir le temps de descendre.
        double steep = Math.abs(pos.y - fight.dashLow);
        double pace = past || steep < 4 ? fight.dashSpeed : Mth.clamp(left * 2.3 / steep, 1.1, fight.dashSpeed);
        fight.dashPace += Mth.clamp(pace - fight.dashPace, -0.3, 0.36);
        Vec3 next = pos.add(dir.scale(fight.dashPace));
        if (!past) fight.dashLow += Mth.clamp(dashHeight(air, goal, chest, fight.dashDrop) - fight.dashLow, -0.9, 0.9);
        double whole = Math.max(12, left + from.subtract(pos).horizontalDistance() - 12), k = Mth.clamp((left - 12) / whole, 0, 1), y = Mth.lerp(k * k * (3 - 2 * k), fight.dashLow, from.y);
        // Il passe au-dessus d'un mur au lieu de le traverser.
        if (Config.AVOID_ARENA.get()) y = Math.max(y, Math.max(air.highest(next.x, next.z, 6) + 3.6, air.highest(next.x + dir.x * (fight.dashReach + 1), next.z + dir.z * (fight.dashReach + 1), 3) + fight.dashDrop + 0.7));
        double brake = 0.5 + Math.abs(pos.y - fight.dashLow) * 0.3; // il s'aplatit en arrivant à la hauteur de sa proie
        fight.dashRise += Mth.clamp(Mth.clamp(y - pos.y, -Math.min(3.2, brake), 3) - fight.dashRise, -0.55, 0.65);
        next = new Vec3(next.x, pos.y + fight.dashRise, next.z);
        guardian.setPos(next);
        guardian.setDeltaMovement(dir.scale(0.2));
        guardian.setYRot(Mth.approachDegrees(guardian.getYRot(), (float) Math.toDegrees(Math.atan2(dir.x, -dir.z)), 12));
        Vec3 jaws = head(guardian), body = next.add(0, 3, 0);
        for (ServerPlayer p : arenaPlayers(level, guardian)) {
            Vec3 c = p.getBoundingBox().getCenter();
            if (near(c, pos.add(0, 2, 0), body) > 3.4 && near(c, jaws.subtract(dir.scale(fight.dashSpeed)), jaws) > 3.3) continue;
            fight.chargeHit = true;
            startClimb(guardian, fight, next.y - pos.y);
            p.hurt(DEDamage.guardian(level, guardian), GuardianFightManager.CHARGE_DAMAGE);
            Impulse.send(p, dir.scale(1.8).add(0, 0.5, 0));
            Effect.blast(level, c, 5, Effect.RED, 10);
            Signs.play(level, Config.TAIL_SIGN, c, 5f, 0.5f);
            return;
        }
        if (fight.dashTicks > DASH_WIND + DASH_MAX || past && left < -3) {
            // Raté, pendant le dernier acte : il ne se reprend pas, il est sonné.
            if (fight.finalPhase && Config.STUN_ENABLED.get()) {
                if (left > -6 && fight.dashTicks <= DASH_WIND + DASH_MAX) return;
                guardian.setDeltaMovement(dir.scale(1.1));
                guardian.getPhaseManager().setPhase(PhaseType.START);
            } else startClimb(guardian, fight, next.y - pos.y);
        }
    }

    /** Durée de la remontée après une charge (ticks). */
    private static final int CLIMB_TICKS = 46;

    private static void startClimb(DraconicGuardianEntity guardian, Fight fight, double rise) {
        fight.dashOut = 1;
        fight.dashRise = Mth.clamp(rise, -2.5, 2.5);
        ownGesture(guardian, Gesture.NONE, 1, null, null, 0, 0);
    }

    /** De quel côté virer : celui qui le ramène autour de l'île, sauf si une griffe ou une tour s'y dresse. */
    private static int climbSide(Airspace air, Vec3 pos, Vec3 dir, Vec3 centre, double speed, int prefer) {
        double[] cost = new double[2];
        for (int k = 0; k < 2; k++) {
            Vec3 p = pos, d = dir;
            double v = speed, y = pos.y, rise = 0;
            for (int t = 1; t <= 24; t++) {
                Vec3 out = p.subtract(centre).multiply(1, 0, 1);
                double away = out.length() < 1 ? 0 : Mth.clamp(out.normalize().dot(d) + 0.25, 0, 1);
                d = rotateY(d, (k == 0 ? prefer : -prefer) * Math.toRadians(1.5 + 4.6 * away) * Mth.clamp((out.length() - 8) / 30, 0.1, 1) * Math.min(1, t / 10.0));
                v += (1.2 - v) * 0.07;
                y += rise = Math.min(2, rise + 0.17);
                p = p.add(d.scale(v));
                cost[k] += Math.max(0, air.highest(p.x, p.z, 6) + 4 - y);
            }
        }
        return cost[1] < cost[0] - 6 ? -prefer : prefer;
    }

    /** Il ressort de sa charge en une longue courbe : il perd de la vitesse, se redresse peu à peu, monte et s'incline vers l'arène. */
    private static void climbOut(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Airspace air) {
        Vec3 pos = guardian.position(), centre = Vec3.atCenterOf(guardian.getArenaOrigin()), dir = fight.dash == null ? forward(guardian) : fight.dash;
        double k = Math.min(1, fight.dashOut++ / 10.0);
        if (fight.dashOut == 2) fight.dashSpeed = fight.dashPace;
        fight.dashSpeed += (1.2 - fight.dashSpeed) * 0.07;
        // Il tourne du côté qui le garde autour de l'île, de plus en plus.
        Vec3 out = pos.subtract(centre).multiply(1, 0, 1);
        if (fight.dashOut <= 2) fight.dashSide = climbSide(air, pos, dir, centre, fight.dashSpeed, out.x * dir.z - out.z * dir.x > 0 ? 1 : -1);
        double side = fight.dashSide, far = Mth.clamp((out.length() - 8) / 30, 0.1, 1), away = out.length() < 1 ? 0 : Mth.clamp(out.normalize().dot(dir) + 0.25, 0, 1);
        dir = rotateY(dir, side * Math.toRadians(1.5 + 4.6 * away) * far * k); // plus il file vers les murs, plus il vire
        fight.dash = dir;
        Vec3 next = pos.add(dir.scale(fight.dashSpeed));
        double floor = Math.max(air.cruise(next.x, next.z), Math.max(air.cruise(next.x + dir.x * 14, next.z + dir.z * 14) - 3, air.cruise(next.x + dir.x * 28, next.z + dir.z * 28) - 9)), hard = air.tight(next.x, next.z);
        double want = Mth.clamp((floor + 2 - pos.y) * 0.13, 0.25, 2.6) * k;
        fight.dashRise += Mth.clamp(want - fight.dashRise, -0.12, fight.dashRise < 0 ? 0.35 : 0.2);
        double y = pos.y + fight.dashRise;
        if (y < hard) y = pos.y + Math.max(fight.dashRise, Math.min(hard - pos.y, fight.dashRise + 0.9)); // un mur juste devant : il force la montée
        guardian.setPos(next.x, y, next.z);
        guardian.setDeltaMovement(Vec3.ZERO);
        guardian.setYRot(Mth.approachDegrees(guardian.getYRot(), (float) Math.toDegrees(Math.atan2(dir.x, -dir.z)), 8));
        if (fight.dashOut <= CLIMB_TICKS && (fight.dashOut < 22 || y < floor)) return;
        fight.lift = fight.dashRise;
        guardian.setDeltaMovement(dir.scale(fight.dashSpeed));
        guardian.getPhaseManager().setPhase(PhaseType.START);
    }

    /** Hauteur où il croise sa proie : la gueule à sa hauteur, sans que le ventre ne racle le sol. */
    private static double dashHeight(Airspace air, Vec3 goal, Vec3 prey, double drop) {
        return Math.max(goal.y, Math.max(air.highest(goal.x, goal.z, 3) + 3.6, air.highest(prey.x, prey.z, 1) + drop + 0.8));
    }

    public static void forceCharge(DraconicGuardianEntity guardian, ServerPlayer target) {
        Fight fight = fight(guardian);
        releaseHold(guardian, fight);
        fight.target = target.getUUID();
        guardian.getPhaseManager().setPhase(PhaseType.CHARGE_PLAYER).targetPlayer(target);
    }

    /** Distance d'un point à un segment. */
    static double near(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double k = Mth.clamp(p.subtract(a).dot(ab) / Math.max(1e-6, ab.lengthSqr()), 0, 1);
        return p.distanceTo(a.add(ab.scale(k)));
    }

    private static void telegraphSoundOnly(ServerLevel level, DraconicGuardianEntity guardian) {
        Signs.play(level, Config.DIVE_SIGN, guardian.position(), 6f, 1.3f);
    }

    /** Le prochain visé : souvent un autre joueur, parfois le même. */
    private static ServerPlayer nextPrey(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, GroundAttack a) {
        List<ServerPlayer> players = arenaPlayers(level, guardian);
        if (players.isEmpty()) return null;
        List<ServerPlayer> others = players.stream().filter(p -> !p.getUUID().equals(fight.target)).toList();
        if (others.isEmpty() || RANDOM.nextInt(4) == 0) {
            ServerPlayer same = player(level, fight.target);
            if (same != null) return same;
        }
        return others.isEmpty() ? players.get(0) : others.get(RANDOM.nextInt(others.size()));
    }

    /** Il secoue le joueur attrapé, puis le lance. Les coups s'arrêtent toujours avant de tuer. */
    private static boolean toss(ServerLevel level, DraconicGuardianEntity guardian, GroundAttack a) {
        ServerPlayer p = player(level, a.grabbed);
        if (++a.toss == 0) ownGesture(guardian, Gesture.TOSS, TOSS_TICKS, null, null, 0, 0);
        guardian.setDeltaMovement(Vec3.ZERO);
        if (p == null) return a.toss > TOSS_TICKS;
        if (a.toss < TOSS_TICKS - 9) {
            Vec3 mouth = head(guardian);
            // Sans le mod côté joueur, ou s'il a été déplacé, on le ramène dans la gueule.
            if (p.position().distanceTo(mouth) > 7) p.teleportTo(mouth.x, mouth.y - 0.9, mouth.z);
            p.resetFallDistance();
            if (a.toss % 9 == 5) {
                float bite = Math.min(fireballDamage() * 0.45F, p.getHealth() + p.getAbsorptionAmount() - 3);
                p.invulnerableTime = 0;
                if (bite > 0.5F) p.hurt(DEDamage.guardian(level, guardian), bite);
                Signs.play(level, Config.TAIL_SIGN, mouth, 2f, 1.5f);
            }
        } else if (a.toss == TOSS_TICKS - 9) {
            fr.chaostemple.guardian.GrabPacket.send(p, guardian, 0);
            protectFall(p, level.getGameTime() + 100);
            Impulse.send(p, forward(guardian).scale(1.5).add(0, 1.25, 0));
        }
        return a.toss > TOSS_TICKS;
    }

    private static Vec3 rotateY(Vec3 v, double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        return new Vec3(v.x * cos - v.z * sin, v.y, v.x * sin + v.z * cos);
    }

    // =====================================================================
    // Vol
    // =====================================================================

    /** @param overLandOnly vrai : un joueur au-dessus du vide garde son vol (attaque longue, il tomberait hors de l'île). */
    static void cutFlight(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, boolean overLandOnly) {
        if (!Config.CUT_FLIGHT.get()) return;
        for (ServerPlayer p : arenaPlayers(level, guardian)) {
            if (p.isCreative() || overLandOnly && !solidGround(level, p.getX(), p.getZ(), guardian.getArenaOrigin())) continue;
            boolean changed = false;
            if (p.getAbilities().flying) {
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                changed = true;
            }
            if (p.isFallFlying()) {
                p.stopFallFlying();
                changed = true;
            }
            if (changed || fight.flightCut.contains(p.getUUID())) {
                fight.flightCut.add(p.getUUID());
                protectFall(p, Long.MAX_VALUE);
            }
        }
    }

    /** Quand l'attaque est finie, la coupure s'arrête et la protection contre les chutes dure encore un peu. */
    private static void tickFlight(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        boolean cutting = fight.attack != null && fight.attack.cutsFlight && fight.attack.stage != GroundAttack.Stage.WARN
                || SpecialAttacks.cutsFlight(fight);
        if (cutting || fight.flightCut.isEmpty()) return;
        long until = level.getGameTime() + seconds(Config.FALL_PROTECTION_AFTER.get());
        for (UUID id : fight.flightCut) {
            Player p = level.getPlayerByUUID(id);
            if (p != null) protectFall(p, until);
        }
        fight.flightCut.clear();
    }

    /** Pas de dégâts de chute pendant ce nombre de ticks. */
    static void softLanding(Player player, int ticks) {
        protectFall(player, player.level().getGameTime() + ticks);
    }

    private static void protectFall(Player player, long untilGameTime) {
        if (!Config.FALL_PROTECTION.get()) return;
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag data = persisted.getCompound(PLAYER_KEY);
        data.putLong("fallUntil", untilGameTime);
        persisted.put(PLAYER_KEY, data);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    /** Vrai si le joueur est protégé contre les dégâts de chute dus à une coupure de vol. */
    public static boolean fallProtected(Player player) {
        if (!Config.on() || !Config.FALL_PROTECTION.get()) return false;
        CompoundTag data = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(PLAYER_KEY);
        long until = data.getLong("fallUntil");
        if (until == 0) return false;
        if (until == Long.MAX_VALUE) {
            // Coupure interrompue (déconnexion, redémarrage) : la protection reste le temps prévu après le retour.
            protectFall(player, player.level().getGameTime() + seconds(Config.FALL_PROTECTION_AFTER.get()));
            return true;
        }
        return player.level().getGameTime() <= until;
    }

    // =====================================================================
    // Barre de boss de charge (facultative)
    // =====================================================================

    private static void tickBossBar(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        ServerBossEvent bar = BARS.get(guardian.getUUID());
        double progress = 0;
        if (Config.CHARGE_BOSSBAR.get()) {
            if (!fight.finalPhase && fight.beaconPos != null) {
                progress = fight.beaconProgress / Math.max(0.05, Config.BEACON_CHARGE.get());
            } else if (fight.finalPhase) {
                for (int i = 0; i < fight.anchorProgress.length; i++) {
                    progress = Math.max(progress, fight.anchorCharged[i] ? 0 : fight.anchorProgress[i] / Math.max(0.05, Config.ANCHOR_CHARGE.get()));
                }
            }
        }
        if (progress <= 0) {
            if (bar != null) bar.removeAllPlayers();
            return;
        }
        if (bar == null) {
            bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
            BARS.put(guardian.getUUID(), bar);
        }
        bar.setProgress((float) Mth.clamp(progress, 0, 1));
        for (ServerPlayer p : arenaPlayers(level, guardian)) bar.addPlayer(p);
    }

    // =====================================================================
    // Victoire : durées, participants, butin
    // =====================================================================

    public static void onGuardianDefeated(DraconicGuardianEntity guardian) {
        if (!Config.on() || !(guardian.level() instanceof ServerLevel level)) return;
        Fight fight = fight(guardian);
        releaseHold(guardian, fight);
        SpecialAttacks.stopAll(guardian, fight);
        if (guardian.getArenaOrigin() != null) Islands.won(level, guardian.getArenaOrigin());
        log(fight, "Fin de la phase finale : " + duration(fight.finalPhaseTicks));
        log(fight, "Durée totale du combat : " + duration(fight.chronoTicks));
        for (UUID id : fight.withers) {
            Entity e = level.getEntity(id);
            if (e != null) e.discard();
        }
        fight.withers.clear();
        if (!Config.KEEP_BASE_LOOT.get()) {
            BlockPos origin = guardian.getArenaOrigin();
            level.getServer().execute(() -> level.getEntitiesOfClass(ItemEntity.class, new AABB(origin).inflate(64),
                    e -> e.getPersistentData().getBoolean("guardian_heart")).forEach(Entity::discard));
        }
        if (Config.BONUS_LOOT.get()) giveLoot(level, guardian, fight);
        FIGHTS.remove(guardian.getUUID());
        guardian.getPersistentData().remove(NBT_KEY);
        Arena.removeCovers(level, guardian.getArenaOrigin());
        // Mort normale seulement : avec /kill, personne n'a été prévenu.
        if (phaseType(guardian) == PhaseType.DYING) DeathBlast.explode(level, guardian);
    }

    private static void giveLoot(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        double pool = DEConfig.guardianShield + guardian.getMaxHealth();
        double threshold = pool * Config.PARTICIPANT_MIN_DAMAGE.get() / 100.0;
        java.util.Set<UUID> participants = new java.util.HashSet<>();
        fight.damage.forEach((id, dmg) -> {
            if (dmg >= threshold) participants.add(id);
        });
        if (Config.PARTICIPANT_BEACON_ANCHOR.get()) participants.addAll(fight.chargers);
        LootTable.Duration duration = durationCategory(fight);
        for (UUID id : participants) {
            Player p = level.getServer().getPlayerList().getPlayer(id);
            if (p == null) p = level.getPlayerByUUID(id);
            if (p == null) {
                ChaosRework.LOGGER.info("[Better Chaos Guardian] Participant {} hors ligne : pas de butin bonus", id);
                continue;
            }
            List<ItemStack> items = rollFor(p, duration, true);
            if (!items.isEmpty()) p.sendSystemMessage(Component.translatable("commands.betterchaosguardian.loot.received", Commands.list(items)).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE)); // avant de les donner : ranger un objet vide sa pile
            for (ItemStack stack : items) {
                if (!p.getInventory().add(stack)) p.drop(stack, false);
            }
        }
    }

    public static LootTable.Duration durationCategory(Fight fight) {
        double minutes = fight.chronoTicks / 1200.0;
        if (minutes > Config.byPlayers(Config.DURATION_LONG, fight.countedPlayers)) return LootTable.Duration.long_fight;
        if (minutes < Config.byPlayers(Config.DURATION_MEDIUM, fight.countedPlayers)) return LootTable.Duration.short_fight;
        return LootTable.Duration.medium_fight;
    }

    /** Tirages d'un joueur, avec les garanties (pity). updatePity = faux pour une simple simulation. */
    public static List<ItemStack> rollFor(Player player, LootTable.Duration duration, boolean updatePity) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag data = persisted.getCompound(PLAYER_KEY);
        int noEpic = data.getInt("runsWithoutEpic");
        int noLegendary = data.getInt("runsWithoutLegendary");
        List<ItemStack> items = LootTable.rollGuaranteed(RANDOM);
        LootTable.Rarity best = LootTable.Rarity.common;
        int rolls = Config.BONUS_ROLLS.get();
        for (int i = 0; i < rolls; i++) {
            LootTable.Rarity rarity = LootTable.rollRarity(duration, RANDOM);
            if (i == 0) {
                int pityL = Config.PITY_LEGENDARY.get(), pityE = Config.PITY_EPIC.get();
                if (pityL > 0 && noLegendary >= pityL) rarity = LootTable.Rarity.legendary;
                else if (pityE > 0 && noEpic >= pityE && rarity.ordinal() < LootTable.Rarity.epic.ordinal()) rarity = LootTable.Rarity.epic;
            }
            if (rarity.ordinal() > best.ordinal()) best = rarity;
            ItemStack stack = LootTable.rollItem(rarity, RANDOM);
            if (!stack.isEmpty()) items.add(stack);
            ChaosRework.LOGGER.info("[Better Chaos Guardian] Butin pour {} : {} -> {}", player.getName().getString(), rarity, stack);
        }
        if (updatePity && rolls > 0) {
            data.putInt("runsWithoutEpic", best.ordinal() >= LootTable.Rarity.epic.ordinal() ? 0 : noEpic + 1);
            data.putInt("runsWithoutLegendary", best == LootTable.Rarity.legendary ? 0 : noLegendary + 1);
            persisted.put(PLAYER_KEY, data);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        }
        return items;
    }

    // =====================================================================
    // Outils
    // =====================================================================

    public static int seconds(double s) {
        return (int) Math.round(s * 20);
    }

    public static String duration(long ticks) {
        long total = ticks / 20;
        return (total / 60) + " min " + (total % 60) + " s";
    }

    private static void log(Fight fight, String message) {
        if (Config.LOG_PHASE_DURATIONS.get()) ChaosRework.LOGGER.info("[Better Chaos Guardian] {}", message);
    }

    /** Arrête toutes les mécaniques en cours et rend au Gardien son comportement de base. */
    public static void reset(DraconicGuardianEntity guardian) {
        Fight fight = fight(guardian);
        releaseHold(guardian, fight);
        fight.attack = null;
        SpecialAttacks.stopAll(guardian, fight);
        fight.specialGap = -1;
        fight.simulatedPlayers = 0;
        fight.flightCut.clear();
        fight.failed.clear();
        resetBeacon(fight);
        fight.beaconLaserActive = false;
        fight.multistagePending = false;
        fight.multistageRunning = false;
        fight.forcedAnchor = false;
        fight.stunCheck = 0;
        fight.queued = null;
        TESTERS.clear();
        fight.homeTicks = 0;
        fight.home = null;
        if (guardian.level() instanceof ServerLevel level && guardian.getArenaOrigin() != null) Islands.of(level, guardian.getArenaOrigin()).dying = false;
        // Même à l'agonie, tant qu'il n'a pas commencé à exploser, il repart au combat.
        if (phaseType(guardian) == PhaseType.DYING) guardian.setHealth(guardian.getMaxHealth());
        guardian.getPhaseManager().setPhase(PhaseType.START);
    }

    public static Component status(ServerLevel level, DraconicGuardianEntity guardian) {
        Fight fight = fight(guardian);
        GuardianFightManager manager = guardian.getFightManager();
        MutableComponent out = Component.empty();
        statusLine(out, "de_phase", String.valueOf(phaseType(guardian)));
        MutableComponent phase = statusText(fight.finalPhase ? "phase.final" : "phase.crystals");
        statusLine(out, "phase", fight.started ? phase : phase.append(statusText("not_started")));
        if (manager != null) statusLine(out, "crystals", manager.getNumAliveCrystals(), totalCrystals(manager));
        GuardianCrystalEntity active = activeCrystal(level, fight);
        statusLine(out, "active_crystal", active == null ? statusText("none") : active.blockPosition().toShortString());
        MutableComponent beacon = fight.beaconPos == null ? statusText("none_f") : Component.literal(BlockPos.containing(fight.beaconPos).toShortString());
        if (fight.beaconLaserPending) beacon.append(statusText("laser_pending"));
        if (fight.beaconCooldown > 0) beacon.append(statusText("cooldown", fight.beaconCooldown / 20));
        statusLine(out, "beacon", beacon);
        MutableComponent thresholds = Component.literal(Integer.toBinaryString(fight.multistageMask));
        statusLine(out, "multistage", fight.multistagePending ? thresholds.append(statusText("pending")) : thresholds);
        int charged = 0;
        for (boolean b : fight.anchorCharged) if (b) charged++;
        statusLine(out, "anchors", charged, Config.anchorsRequired(fight.countedPlayers));
        if (fight.anchorCooldown > 0) out.append(statusText("cooldown", fight.anchorCooldown / 20));
        statusLine(out, "hold", String.valueOf(fight.hold));
        statusLine(out, "attacks", SpecialAttacks.slots(fight), fight.specials.isEmpty() ? statusText("none_f") : fight.specials.toString());
        if (fight.specialGap >= 0) out.append(statusText("next_in", fight.specialGap / 20));
        statusLine(out, "attack_players", fight.livePlayers);
        if (fight.simulatedPlayers > 0) out.append(statusText("simulated"));
        statusLine(out, "counted_players", fight.countedPlayers, fight.damage.size(), fight.chargers.size());
        ServerPlayer target = player(level, fight.target);
        statusLine(out, "target", target == null ? statusText("none_f") : target.getName());
        statusLine(out, "timer", duration(fight.chronoTicks), duration(fight.crystalPhaseTicks), duration(fight.finalPhaseTicks));
        if (!fight.failed.isEmpty()) statusLine(out, "failed", fight.failed.toString());
        return out;
    }

    private static MutableComponent statusText(String key, Object... args) {
        return Component.translatable("commands.betterchaosguardian.status." + key, args);
    }

    private static void statusLine(MutableComponent out, String key, Object... args) {
        if (!out.getSiblings().isEmpty()) out.append("\n");
        out.append(statusText(key, args));
    }
}
