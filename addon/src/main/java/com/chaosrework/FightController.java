package com.chaosrework;

import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.init.DEContent;
import com.brandon3055.draconicevolution.entity.GuardianCrystalEntity;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.GuardianFightManager;
import com.brandon3055.draconicevolution.entity.guardian.GuardianWither;
import com.brandon3055.draconicevolution.entity.guardian.control.ChargeUpPhase;
import com.brandon3055.draconicevolution.entity.guardian.control.IPhase;
import com.brandon3055.draconicevolution.entity.guardian.control.LaserBeamPhase;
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
    /** Durée minimale d'une charge pour qu'un échec compte (évite les charges annulées dès le départ). */
    private static final int MIN_CHARGE_TICKS = 10;
    /** Durée de la coupure de vol lancée par /chaosrework test flight_cut. */
    private static final int TEST_FLIGHT_CUT_TICKS = 60;
    /** Essais pour placer une balise lointaine. */
    private static final int PLACEMENT_ATTEMPTS = 48;
    private static final String NBT_KEY = "chaosrework";
    private static final String PLAYER_KEY = "chaosrework";
    private static final ResourceLocation HEALTH_MODIFIER = ResourceLocation.fromNamespaceAndPath(ChaosRework.MODID, "player_scaling");

    private static final Map<UUID, DraconicGuardianEntity> GUARDIANS = new HashMap<>();
    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private static final Map<IPhase, Integer> BASE_LASER_CHARGE = new WeakHashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();

    private FightController() {}

    // =====================================================================
    // Suivi des Gardiens
    // =====================================================================

    public static void track(DraconicGuardianEntity guardian) {
        GUARDIANS.put(guardian.getUUID(), guardian);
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
        if (!Config.on()) return;
        for (DraconicGuardianEntity guardian : guardians()) {
            if (!guardian.isAlive() || !(guardian.level() instanceof ServerLevel level)) continue;
            GuardianFightManager manager = guardian.getFightManager();
            if (manager == null || manager.respawnState != null || guardian.getArenaOrigin() == null) continue;
            Fight fight = fight(guardian);
            try {
                tick(level, guardian, manager, fight);
            } catch (Exception e) {
                ChaosRework.LOGGER.error("[Chaos Guardian Rework] Erreur dans la boucle du combat : l'addon rend la main au comportement de base", e);
                releaseHold(guardian, fight);
                fight.attack = null;
                fight.failed.add("all");
            }
            if (++fight.saveTimer >= 20) {
                fight.saveTimer = 0;
                save(guardian, fight);
            }
        }
    }

    private static void tick(ServerLevel level, DraconicGuardianEntity guardian, GuardianFightManager manager, Fight fight) {
        if (fight.failed.contains("all")) return;
        List<ServerPlayer> players = countedPlayers(level, guardian);
        Vec3 center = Vec3.atCenterOf(guardian.getArenaOrigin());

        // Début du combat et chrono (pause si aucun joueur n'est sur l'île)
        if (!fight.started) {
            if (players.isEmpty()) return;
            fight.started = true;
            fight.countedPlayers = Math.max(1, players.size());
            applyScaling(guardian, fight);
            log(fight, "Début du combat (" + fight.countedPlayers + " joueur(s))");
        }
        if (!arenaPlayers(level, guardian).isEmpty()) {
            fight.chronoTicks++;
            if (fight.finalPhase) fight.finalPhaseTicks++;
            else fight.crystalPhaseTicks++;
        }

        // Sécurité : si le Gardien est immobilisé sans raison, il reprend son comportement de base.
        PhaseType<?> phase = phaseType(guardian);
        if (fight.hold == Fight.Hold.NONE && phase == PhaseType.HOVER) {
            guardian.getPhaseManager().setPhase(PhaseType.START);
        }

        run(fight, "target", () -> tickTarget(level, guardian, fight, players));
        run(fight, "stun", () -> tickStunCheck(level, guardian, fight));
        run(fight, "hold", () -> tickHold(level, guardian, fight));
        run(fight, "flight", () -> tickFlight(level, guardian, fight));
        run(fight, "bossbar", () -> tickBossBar(level, guardian, manager, fight));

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
        run(fight, "ground", () -> tickGroundAttacks(level, guardian, fight));
        run(fight, "laser", () -> tickLaserRule(level, guardian, manager, fight));
        run(fight, "bossbar", () -> tickBossBar(level, guardian, fight));
    }

    /** Lance une mécanique ; si elle plante, elle s'arrête pour ce combat et le Gardien reprend son comportement de base. */
    private static void run(Fight fight, String name, Runnable mechanic) {
        if (fight.failed.contains(name)) return;
        try {
            mechanic.run();
        } catch (Exception e) {
            fight.failed.add(name);
            ChaosRework.LOGGER.error("[Chaos Guardian Rework] La mécanique « {} » a échoué et est désactivée pour ce combat", name, e);
        }
    }

    private static PhaseType<?> phaseType(DraconicGuardianEntity guardian) {
        IPhase phase = guardian.getPhaseManager().getCurrentPhase();
        return phase == null ? null : phase.getType();
    }

    /** Le Gardien est « libre » : il tourne autour de l'île sans attaque en cours. */
    private static boolean isFree(DraconicGuardianEntity guardian, Fight fight) {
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
        return p.isAlive() && !p.isSpectator() && !p.isCreative();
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

    private static List<ServerPlayer> arenaPlayers(ServerLevel level, DraconicGuardianEntity guardian) {
        return playersWithin(level, guardian, arenaRadius());
    }

    private static ServerPlayer player(ServerLevel level, UUID id) {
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

    private static double damageMultiplier(Fight fight) {
        if (!Config.SCALING_ENABLED.get()) return 1;
        return Config.percentByPlayers(Config.DAMAGE_BY_PLAYERS, Config.DAMAGE_EXTRA, fight.countedPlayers) / 100.0;
    }

    /** Dégâts reçus par le Gardien (appelé par le mixin, avant le traitement de DE). */
    public static float modifyIncomingDamage(DraconicGuardianEntity guardian, DamageSource source, float damage) {
        if (!Config.on() || guardian.level().isClientSide) return damage;
        Fight fight = FIGHTS.get(guardian.getUUID());
        GuardianFightManager manager = guardian.getFightManager();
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
        return (float) (amount * damageMultiplier(fight));
    }

    // =====================================================================
    // Phases de DE
    // =====================================================================

    public static void onPhaseChanged(DraconicGuardianEntity guardian, PhaseType<?> previous, PhaseType<?> next) {
        if (!Config.on()) return;
        Fight fight = FIGHTS.get(guardian.getUUID());
        if (fight == null) return;
        if (next == PhaseType.CHARGE_PLAYER) {
            fight.chargeTicks = 0;
            fight.chargeHit = false;
        }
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
        if (previous == PhaseType.LASER_BEAM && fight.beaconLaserActive) {
            fight.beaconLaserActive = false;
            fight.beaconCooldown = seconds(Config.BEACON_COOLDOWN.get());
            fight.beaconProgress = 0;
            fight.beaconWaveSpawned = false;
        }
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
        }
        if (level.getGameTime() % 10 == 0) {
            Vec3 p = active.position();
            Signs.burst(level, Config.ACTIVE_CRYSTAL_SIGN, p.add(0, 2.5, 0), 8, 0.4, 0.02);
            Signs.play(level, Config.ACTIVE_CRYSTAL_SIGN, p, 4f, 1f);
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
            fight.beaconPos = secondHalf ? farBeacon(level, guardian, active, center) : nearBeacon(level, active, center);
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
                spawnWithers(level, guardian, fight, pos, Config.SECOND_HALF_WITHERS.get());
            }
        } else {
            fight.beaconProgress = Math.max(0, fight.beaconProgress - Config.BEACON_DECAY.get() / 20);
        }
        // Signe : cercle au sol, colonne qui monte avec la charge.
        if (level.getGameTime() % 5 == 0) {
            Signs.ring(level, Config.BEACON_SIGN, pos.add(0, 0.2, 0), radius, Mth.clamp((int) (radius * 8), 8, 48));
            double progress = required <= 0 ? 1 : Math.min(1, fight.beaconProgress / required);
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

    private static int surface(ServerLevel level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
    }

    private static boolean solidGround(ServerLevel level, double x, double z, BlockPos origin) {
        int y = surface(level, x, z);
        return y > level.getMinBuildHeight() + 1 && y > origin.getY() - 60;
    }

    /** Première moitié : au pied du pilier actif, côté opposé au centre. */
    private static Vec3 nearBeacon(ServerLevel level, GuardianCrystalEntity crystal, Vec3 center) {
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
            if (y > c.y - 6) continue; // sur un pilier ou trop haut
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
        return nearBeacon(level, crystal, center);
    }

    private static void spawnWithers(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Vec3 near, int count) {
        fight.withers.removeIf(id -> !(level.getEntity(id) instanceof GuardianWither w) || !w.isAlive());
        int room = Config.MAX_ALIVE_WITHERS.get() - fight.withers.size();
        for (int i = 0; i < Math.min(count, room); i++) {
            EntityType<GuardianWither> type = DEContent.ENTITY_GUARDIAN_WITHER.get();
            GuardianWither wither = type.create(level);
            if (wither == null) return;
            double angle = RANDOM.nextDouble() * Math.PI * 2;
            double dist = 8 + RANDOM.nextDouble() * 8;
            wither.setPos(near.x + Math.cos(angle) * dist, near.y + 6, near.z + Math.sin(angle) * dist);
            wither.setCustomName(Component.translatable("entity.draconicevolution.guardian_wither"));
            level.addFreshEntity(wither);
            fight.withers.add(wither.getUUID());
        }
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
                if (solidGround(level, x, z, guardian.getArenaOrigin())) spot = new Vec3(x, surface(level, x, z), z);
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
                        Signs.line(level, Config.ANCHOR_CHAINS_SIGN, fight.anchors.get(i).add(0, 0.5, 0), guardian.position(), pinned ? 0.6 : 2.0);
                    }
                }
            }
            return;
        }
        if (fight.anchorCooldown > 0) {
            fight.anchorCooldown--;
            return;
        }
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
                for (double y = 0; y <= progress * 4; y += 0.5) Signs.burst(level, Config.ANCHOR_ZONE_SIGN, pos.add(0, y, 0), 1, 0.05, 0);
            }
        }
        boolean ready = charged >= required || fight.forcedAnchor;
        if (ready && isFree(guardian, fight)) {
            fight.forcedAnchor = false;
            startHold(level, guardian, fight, Fight.Hold.LOWERED, lowPoint(level, guardian, guardian.getArenaOrigin().getX() + 0.5, guardian.getArenaOrigin().getZ() + 0.5),
                    seconds(Config.ANCHOR_DURATION.get()));
            fight.attackGap = seconds(Config.GROUND_GAP.get());
            for (int i = 0; i < fight.anchors.size(); i++) {
                if (fight.anchorCharged[i]) Signs.play(level, Config.ANCHOR_CHAINS_SIGN, fight.anchors.get(i), 4f, 1f);
            }
            Signs.play(level, Config.ANCHOR_CHAINS_SIGN, guardian.position(), 6f, 0.8f);
        }
    }

    /** Point bas au-dessus du sol (et du cristal du chaos), à anchor_perch_altitude_blocks. */
    private static Vec3 lowPoint(ServerLevel level, DraconicGuardianEntity guardian, double x, double z) {
        BlockPos origin = guardian.getArenaOrigin();
        double ground = surface(level, x, z);
        double crystalTop = origin.getY() + 1;
        double nearCrystal = Math.abs(x - (origin.getX() + 0.5)) < 4 && Math.abs(z - (origin.getZ() + 0.5)) < 4 ? crystalTop : ground;
        double base = Math.max(ground, nearCrystal);
        double altitude = Math.max(Config.ANCHOR_ALTITUDE.get(), Config.ANCHOR_MIN_SAFE.get());
        return new Vec3(x, base + altitude, z);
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

    private static void startHold(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, Fight.Hold hold, Vec3 point, int ticks) {
        fight.hold = hold;
        fight.holdPoint = point;
        fight.holdTicks = ticks;
        fight.pinTicks = 0;
        fight.pinDone = false;
        moveToHold(guardian, fight);
    }

    /** Utilise le propre déplacement du Gardien (APPROACH_POSITION, comme pour son perchage) puis le maintient sur place (HOVER). */
    private static void moveToHold(DraconicGuardianEntity guardian, Fight fight) {
        if (guardian.position().distanceToSqr(fight.holdPoint) > 25) {
            guardian.getPhaseManager().setPhase(PhaseType.APPROACH_POSITION).setTargetLocation(fight.holdPoint).setNextPhase(PhaseType.HOVER);
        } else {
            guardian.getPhaseManager().setPhase(PhaseType.HOVER);
        }
    }

    private static void tickHold(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (fight.hold == Fight.Hold.NONE) return;
        if (--fight.holdTicks <= 0) {
            Fight.Hold ended = fight.hold;
            releaseHold(guardian, fight);
            if (ended == Fight.Hold.LOWERED) fight.anchorCooldown = seconds(Config.ANCHOR_COOLDOWN.get());
            return;
        }
        if (fight.hold == Fight.Hold.LOWERED) tickPin(level, guardian, fight);
        // Une attaque de base vient de finir (retour à START) : il revient à son point bas.
        if (phaseType(guardian) == PhaseType.START) moveToHold(guardian, fight);
        if (fight.hold == Fight.Hold.STUNNED && level.getGameTime() % 10 == 0) {
            Signs.burst(level, Config.FLIGHT_CUT_SIGN, guardian.position().add(0, 3, 0), 6, 1.5, 0.01);
        }
    }

    /** Arrivé à son point bas, le Gardien est bloqué par les chaînes : immobile, sans attaque, pendant anchor_chain_pin_seconds. */
    private static void tickPin(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (fight.pinTicks > 0) {
            if (--fight.pinTicks == 0) {
                Signs.play(level, Config.ANCHOR_CHAINS_SIGN, guardian.position(), 6f, 1.4f);
                fight.attackGap = seconds(Config.GROUND_GAP.get());
            }
            if (phaseType(guardian) != PhaseType.HOVER) guardian.getPhaseManager().setPhase(PhaseType.HOVER);
            guardian.setDeltaMovement(Vec3.ZERO);
            if (level.getGameTime() % 4 == 0) Signs.burst(level, Config.ANCHOR_CHAINS_SIGN, guardian.position().add(0, 2, 0), 12, 2.5, 0.02);
            return;
        }
        // Il n'entre en HOVER qu'une fois arrivé à son point bas (moveToHold).
        if (fight.pinDone || fight.holdPoint == null || phaseType(guardian) != PhaseType.HOVER) return;
        fight.pinDone = true;
        fight.pinTicks = seconds(Config.ANCHOR_PIN.get());
        if (fight.pinTicks > 0) {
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
        if (!fight.finalPhase) {
            phase = fight.multistageRunning
                    ? Component.translatableWithFallback("bossbar.chaosrework.multistage", "Attaque multi-étapes").withStyle(ChatFormatting.GOLD)
                    : Component.translatableWithFallback("bossbar.chaosrework.crystals", "Phase 1 · %s cristaux", manager.getNumAliveCrystals())
                            .withStyle(ChatFormatting.LIGHT_PURPLE);
        } else if (fight.hold == Fight.Hold.LOWERED && fight.pinTicks > 0) {
            phase = Component.translatableWithFallback("bossbar.chaosrework.chained", "Enchaîné !").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        } else if (fight.hold == Fight.Hold.LOWERED) {
            phase = Component.translatableWithFallback("bossbar.chaosrework.lowered", "Rabaissé").withStyle(ChatFormatting.AQUA);
        } else if (fight.hold == Fight.Hold.STUNNED) {
            phase = Component.translatableWithFallback("bossbar.chaosrework.stunned", "Étourdi").withStyle(ChatFormatting.YELLOW);
        } else {
            int charged = 0;
            for (boolean b : fight.anchorCharged) if (b) charged++;
            phase = Component.translatableWithFallback("bossbar.chaosrework.final", "Phase 2 · ancres %s/%s", charged, Config.anchorsRequired(fight.countedPlayers))
                    .withStyle(ChatFormatting.RED);
        }
        Component name = Component.empty().append(guardian.getDisplayName()).append(Component.literal(" — ").withStyle(ChatFormatting.DARK_GRAY)).append(phase);
        var bar = ((com.chaosrework.mixin.GuardianFightManagerAccessor) (Object) manager).chaosrework$getBossInfo();
        if (!name.equals(bar.getName())) bar.setName(name);
    }

    public static void releaseHold(DraconicGuardianEntity guardian, Fight fight) {
        boolean wasHolding = fight.hold != Fight.Hold.NONE;
        boolean wasLowered = fight.hold == Fight.Hold.LOWERED;
        fight.hold = Fight.Hold.NONE;
        fight.holdPoint = null;
        fight.holdTicks = 0;
        fight.pinTicks = 0;
        fight.pinDone = false;
        fight.attack = null;
        if (wasLowered) {
            java.util.Arrays.fill(fight.anchorCharged, false);
            java.util.Arrays.fill(fight.anchorProgress, 0);
        }
        PhaseType<?> phase = phaseType(guardian);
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

    private static void stun(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        startHold(level, guardian, fight, Fight.Hold.STUNNED, lowPoint(level, guardian, guardian.getX(), guardian.getZ()),
                seconds(Config.STUN_DURATION.get()));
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
    private static float fireballDamage() {
        return 6.0F * GuardianFightManager.PROJECTILE_POWER + 1.0F;
    }

    private static Vec3 forward(DraconicGuardianEntity guardian) {
        float yaw = guardian.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(Mth.sin(yaw), 0, -Mth.cos(yaw));
    }

    private static void tickGroundAttacks(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (fight.attack != null) {
            tickAttack(level, guardian, fight);
            return;
        }
        if (fight.hold != Fight.Hold.LOWERED || phaseType(guardian) != PhaseType.HOVER) return;
        if (fight.pinTicks > 0 || !fight.pinDone) return;
        if (fight.attackGap > 0) {
            fight.attackGap--;
            return;
        }
        List<GroundAttack.Kind> added = new ArrayList<>();
        if (Config.GROUND_ATTACKS.get()) {
            if (Config.SHOCKWAVE.get()) added.add(GroundAttack.Kind.shockwave);
            if (Config.TAIL.get()) added.add(GroundAttack.Kind.tail);
            if (Config.BREATH.get()) added.add(GroundAttack.Kind.breath);
        }
        boolean base = added.isEmpty() || RANDOM.nextDouble() * 100 < Config.ANCHOR_BASE_ATTACK_CHANCE.get();
        fight.attackGap = seconds(Config.GROUND_GAP.get());
        if (base) {
            baseAttackWhileLowered(level, guardian, fight);
        } else {
            startAttack(level, guardian, fight, added.get(RANDOM.nextInt(added.size())));
        }
    }

    private static void baseAttackWhileLowered(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        List<PhaseType<?>> options = new ArrayList<>(List.of(PhaseType.BOMBARD_PLAYER, PhaseType.CHARGE_PLAYER));
        if (Config.ANCHOR_ADVANCED_ATTACKS.get()) {
            options.add(PhaseType.LASER_BEAM);
            options.add(PhaseType.ARIAL_BOMBARD);
        }
        ServerPlayer target = player(level, fight.target);
        if (target == null) {
            List<ServerPlayer> players = arenaPlayers(level, guardian);
            if (players.isEmpty()) return;
            target = players.get(RANDOM.nextInt(players.size()));
        }
        PhaseType<?> type = options.get(RANDOM.nextInt(options.size()));
        guardian.getPhaseManager().setPhase(type).targetPlayer(target);
    }

    public static void startAttack(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, GroundAttack.Kind kind) {
        boolean warn = Config.CUT_FLIGHT.get() && Config.CUT_FLIGHT_WARNING.get() > 0;
        fight.attack = warn ? new GroundAttack(kind, GroundAttack.Stage.WARN, seconds(Config.CUT_FLIGHT_WARNING.get()))
                : new GroundAttack(kind, GroundAttack.Stage.TELEGRAPH, telegraphTicks(kind));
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
        Component msg = Component.literal(text).withStyle(net.minecraft.ChatFormatting.RED, net.minecraft.ChatFormatting.BOLD);
        for (ServerPlayer p : arenaPlayers(level, guardian)) p.displayClientMessage(msg, true);
    }

    /** Anneau posé sur le relief (hauteur du sol calculée à chaque point). */
    private static void groundRing(ServerLevel level, Config.Sign sign, Vec3 center, double radius, int points, double lift) {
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
        };
    }

    private static void telegraphSound(ServerLevel level, DraconicGuardianEntity guardian, GroundAttack.Kind kind) {
        Config.Sign sign = signOf(kind);
        if (sign != null) Signs.play(level, sign, guardian.position(), 6f, 1f);
    }

    private static Config.Sign signOf(GroundAttack.Kind kind) {
        return switch (kind) {
            case shockwave -> Config.SHOCKWAVE_SIGN;
            case tail -> Config.TAIL_SIGN;
            case breath -> Config.BREATH_SIGN;
            case flight_cut -> null;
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
                cutFlight(level, guardian, fight);
                telegraph(level, guardian, a);
                if (--a.ticks <= 0) {
                    a.stage = GroundAttack.Stage.ACTIVE;
                    a.activeTicks = 0;
                    a.radius = 0;
                    if (a.kind == GroundAttack.Kind.shockwave) Signs.play(level, Config.SHOCKWAVE_EDGE_SIGN, guardian.position(), 6f, 0.7f);
                }
            }
            case ACTIVE -> {
                boolean done = active(level, guardian, fight, a);
                a.activeTicks++;
                if (done) {
                    fight.attack = null;
                    fight.attackGap = seconds(Config.GROUND_GAP.get());
                }
            }
        }
    }

    private static void telegraph(ServerLevel level, DraconicGuardianEntity guardian, GroundAttack a) {
        if (level.getGameTime() % (a.kind == GroundAttack.Kind.shockwave ? 2 : 3) != 0) return;
        Vec3 pos = guardian.position();
        switch (a.kind) {
            case shockwave -> {
                double max = Config.SHOCKWAVE_MAX_RADIUS.get();
                double r = Math.max(1.5, max * a.ticks / Math.max(1.0, a.total));
                groundRing(level, Config.SHOCKWAVE_EDGE_SIGN, pos, r, Mth.clamp((int) (r * 5), 16, 140), 0.15);
                groundRing(level, Config.SHOCKWAVE_EDGE_SIGN, pos, max, Mth.clamp((int) (max * 3), 16, 120), 0.15);
            }
            case tail -> {
                Vec3 back = forward(guardian).scale(-1);
                Signs.line(level, Config.TAIL_SIGN, pos, pos.add(back.scale(Config.TAIL_RANGE.get())), 1.0);
            }
            case breath -> {
                Vec3 head = guardian.dragonPartHead.position();
                Vec3 f = forward(guardian);
                double half = Math.toRadians(Config.BREATH_CONE.get() / 2);
                for (int i = 0; i < 6; i++) {
                    double angle = (RANDOM.nextDouble() * 2 - 1) * half;
                    Vec3 dir = rotateY(f, angle);
                    Vec3 start = head.add(dir.scale(Config.BREATH_RANGE.get()));
                    Signs.moving(level, Config.BREATH_SIGN, start, head.subtract(start).scale(0.08));
                }
            }
            case flight_cut -> {
            }
        }
    }

    /** Applique l'attaque ; renvoie vrai quand elle est terminée. */
    private static boolean active(ServerLevel level, DraconicGuardianEntity guardian, Fight fight, GroundAttack a) {
        cutFlight(level, guardian, fight);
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
                        p.hurt(source, (float) (fireballDamage() * Config.SHOCKWAVE_DAMAGE.get()));
                    }
                }
                groundRing(level, Config.SHOCKWAVE_EDGE_SIGN, pos, a.radius, Mth.clamp((int) (a.radius * 6), 16, 160), 0.15);
                if (a.activeTicks % 2 == 0) {
                    groundRing(level, Config.SHOCKWAVE_SIGN, pos, a.radius, Mth.clamp((int) (a.radius * 1.5), 8, 48), 0.6);
                }
                return a.radius >= Config.SHOCKWAVE_MAX_RADIUS.get();
            }
            case tail -> {
                Vec3 back = forward(guardian).scale(-1);
                double range = Config.TAIL_RANGE.get();
                for (ServerPlayer p : arenaPlayers(level, guardian)) {
                    Vec3 rel = p.position().subtract(pos);
                    Vec3 flat = new Vec3(rel.x, 0, rel.z);
                    if (flat.length() <= range && Math.abs(rel.y) <= range / 2 && flat.dot(back) > 0) {
                        p.hurt(source, (float) (fireballDamage() * Config.TAIL_DAMAGE.get()));
                        p.knockback(Config.TAIL_KNOCKBACK.get(), pos.x - p.getX(), pos.z - p.getZ());
                        p.hurtMarked = true;
                    }
                }
                Signs.line(level, Config.TAIL_SIGN, pos, pos.add(back.scale(range)), 0.5);
                return true;
            }
            case breath -> {
                int duration = Math.max(1, seconds(Config.BREATH_DURATION.get()));
                int hits = Math.max(1, duration / 10);
                Vec3 head = guardian.dragonPartHead.position();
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
                            p.hurt(source, (float) (fireballDamage() * Config.BREATH_DAMAGE.get() / hits));
                        }
                    }
                }
                return a.activeTicks >= duration;
            }
            case flight_cut -> {
                return a.activeTicks >= TEST_FLIGHT_CUT_TICKS;
            }
        }
        return true;
    }

    private static Vec3 rotateY(Vec3 v, double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        return new Vec3(v.x * cos - v.z * sin, v.y, v.x * sin + v.z * cos);
    }

    // =====================================================================
    // Vol
    // =====================================================================

    private static void cutFlight(ServerLevel level, DraconicGuardianEntity guardian, Fight fight) {
        if (!Config.CUT_FLIGHT.get()) return;
        for (ServerPlayer p : arenaPlayers(level, guardian)) {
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
        boolean cutting = fight.attack != null && fight.attack.stage != GroundAttack.Stage.WARN;
        if (cutting || fight.flightCut.isEmpty()) return;
        long until = level.getGameTime() + seconds(Config.FALL_PROTECTION_AFTER.get());
        for (UUID id : fight.flightCut) {
            Player p = level.getPlayerByUUID(id);
            if (p != null) protectFall(p, until);
        }
        fight.flightCut.clear();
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
            if (p == null) {
                ChaosRework.LOGGER.info("[Chaos Guardian Rework] Participant {} hors ligne : pas de butin bonus", id);
                continue;
            }
            List<ItemStack> items = rollFor(p, duration, true);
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
        List<ItemStack> items = new ArrayList<>();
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
            ChaosRework.LOGGER.info("[Chaos Guardian Rework] Butin pour {} : {} -> {}", player.getName().getString(), rarity, stack);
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
        if (Config.LOG_PHASE_DURATIONS.get()) ChaosRework.LOGGER.info("[Chaos Guardian Rework] {}", message);
    }

    /** Arrête toutes les mécaniques en cours et rend au Gardien son comportement de base. */
    public static void reset(DraconicGuardianEntity guardian) {
        Fight fight = fight(guardian);
        releaseHold(guardian, fight);
        fight.attack = null;
        fight.flightCut.clear();
        fight.failed.clear();
        resetBeacon(fight);
        fight.beaconLaserActive = false;
        fight.multistagePending = false;
        fight.multistageRunning = false;
        fight.forcedAnchor = false;
        fight.stunCheck = 0;
        PhaseType<?> phase = phaseType(guardian);
        if (phase == PhaseType.HOVER || phase == PhaseType.APPROACH_POSITION) guardian.getPhaseManager().setPhase(PhaseType.START);
    }

    public static String status(ServerLevel level, DraconicGuardianEntity guardian) {
        Fight fight = fight(guardian);
        GuardianFightManager manager = guardian.getFightManager();
        StringBuilder sb = new StringBuilder();
        sb.append("Phase DE : ").append(phaseType(guardian)).append('\n');
        sb.append("Phase addon : ").append(fight.finalPhase ? "finale" : "cristaux").append(fight.started ? "" : " (combat pas commencé)").append('\n');
        if (manager != null) {
            sb.append("Cristaux : ").append(manager.getNumAliveCrystals()).append(" en vie / ").append(totalCrystals(manager)).append('\n');
        }
        GuardianCrystalEntity active = activeCrystal(level, fight);
        sb.append("Cristal actif : ").append(active == null ? "aucun" : active.blockPosition().toShortString()).append('\n');
        sb.append("Balise : ").append(fight.beaconPos == null ? "aucune" : BlockPos.containing(fight.beaconPos).toShortString())
                .append(fight.beaconLaserPending ? " (laser demandé)" : "").append(fight.beaconCooldown > 0 ? " (recharge " + fight.beaconCooldown / 20 + " s)" : "").append('\n');
        sb.append("Seuils multi-étapes déclenchés : ").append(Integer.toBinaryString(fight.multistageMask)).append(fight.multistagePending ? " (en attente)" : "").append('\n');
        int charged = 0;
        for (boolean b : fight.anchorCharged) if (b) charged++;
        sb.append("Ancres chargées : ").append(charged).append(" / ").append(Config.anchorsRequired(fight.countedPlayers)).append(" requises")
                .append(fight.anchorCooldown > 0 ? " (recharge " + fight.anchorCooldown / 20 + " s)" : "").append('\n');
        sb.append("Immobilisation : ").append(fight.hold).append('\n');
        sb.append("Joueurs comptés : ").append(fight.countedPlayers).append(" ; participants (dégâts) : ").append(fight.damage.size())
                .append(" ; chargeurs : ").append(fight.chargers.size()).append('\n');
        ServerPlayer target = player(level, fight.target);
        sb.append("Cible : ").append(target == null ? "aucune" : target.getName().getString()).append('\n');
        sb.append("Chrono : ").append(duration(fight.chronoTicks)).append(" (cristaux ").append(duration(fight.crystalPhaseTicks))
                .append(", finale ").append(duration(fight.finalPhaseTicks)).append(")");
        if (!fight.failed.isEmpty()) sb.append("\nMécaniques en échec : ").append(fight.failed);
        return sb.toString();
    }
}
