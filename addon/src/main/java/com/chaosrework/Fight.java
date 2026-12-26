package com.chaosrework;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

/**
 * État d'un combat contre un Gardien. Les champs sauvegardés sont écrits dans les données persistantes du Gardien,
 * donc ils survivent à un redémarrage. Les états « en cours » (rabaissement, attaque ajoutée) ne sont pas sauvegardés :
 * au redémarrage, le Gardien reprend son comportement de base.
 */
public final class Fight {
    // ---------- Sauvegardé ----------
    public boolean started;
    public long chronoTicks;
    public long crystalPhaseTicks;
    public long finalPhaseTicks;
    public boolean finalPhase;
    public int countedPlayers = 1;
    public UUID activeCrystal;
    public int nextCrystalDelay;
    public int sequentialIndex;
    public double beaconProgress;
    public int beaconCooldown;
    public boolean beaconLaserPending;
    public UUID beaconPlayer;
    public boolean beaconSecondHalf;
    public int multistageMask;
    public boolean multistagePending;
    public int extraFireballPercent;
    public int anchorCooldown;
    /** Phase pour laquelle les ruines sont dressées : 0 aucune, 1 cristaux, 2 vol, 3 enchaîné. Puis ticks avant leur sortie, et depuis. */
    public int ruinsPhase, ruinsDelay, ruinsRising;
    public final Map<UUID, Double> damage = new HashMap<>();
    public final Set<UUID> chargers = new HashSet<>();
    public final Set<UUID> withers = new HashSet<>();
    public UUID target;
    public UUID lastTarget;

    // ---------- Non sauvegardé ----------
    public boolean loaded;
    public Vec3 beaconPos;
    public UUID beaconFor;
    public boolean beaconWaveSpawned;
    public boolean beaconLaserActive;
    public boolean multistageRunning;
    public final List<Vec3> anchors = new ArrayList<>();
    public double[] anchorProgress = new double[0];
    public boolean[] anchorCharged = new boolean[0];
    public boolean forcedAnchor;
    public Hold hold = Hold.NONE;
    public int holdTicks;
    public Vec3 holdPoint;
    /** Le Gardien a atteint holdPoint : la durée ne court qu'à partir de là. */
    public boolean holdArrived;
    public double towSpeed;
    public int towTicks;
    public float holdYaw;
    /** Immobilisation par les chaînes une fois le Gardien arrivé en bas (rabaissement). */
    public int pinTicks;
    public boolean pinDone;
    public int targetTimer;
    public int chargeTicks;
    public boolean chargeHit;
    public int stunCheck;
    /** Charge en vol : ticks écoulés, direction (nulle pendant l'élan), vitesse, et plus courte distance atteinte. */
    public int dashTicks;
    public Vec3 dash;
    public double dashSpeed, dashLow;
    public Vec3 dashFrom;
    /** Fer du Gardien où se referme la chaîne de chaque ancre. */
    public int[] shackles = new int[0];
    /** Orientation dans laquelle il s'étale, sonné. */
    public float fallYaw;
    /** Toutes les tours sont chargées et leurs cristaux comptés ; instant où l'attente a commencé (millisecondes). */
    public boolean counted;
    public long waiting;
    /** Apparition en cours, ticks depuis son début, et vers où il regardait en commençant (radians). */
    public Opening.Scene scene;
    public int awaken;
    public double heading;
    /** Il dort depuis une fuite : l'île est-elle remise à neuf, et l'a-t-on frappé ? */
    public boolean asleep, renewed, roused;
    /** Grand laser : ticks depuis son début, force et surcharge déjà affichées. */
    public int laserTicks;
    public double laserPower, laserOver;
    public GroundAttack attack;
    public int attackGap;
    /** Attaque au sol demandée par une commande : elle part dès qu'il est posé, après quelques ticks. */
    public GroundAttack.Kind queued;
    public int queuedWait;
    /** Dernier vol vers le centre, une fois à bout de vie. */
    public int homeTicks;
    LastRun home;
    /** Fin du tick d'avant : place, orientation, déplacement et rotation de ce tick-là. Vol libre : les mêmes, lissés. */
    public Vec3 seen, velocity = Vec3.ZERO, glide = Vec3.ZERO;
    public float seenYaw, turning;
    /** Vitesse avec laquelle il est tiré vers son point. */
    public Vec3 towVelocity = Vec3.ZERO;
    /** Montée en cours au-dessus de l'arène (blocs par tick) : elle change peu d'un tick à l'autre. */
    public double lift, force;
    /** Charge : ticks depuis qu'il a dépassé sa proie, vitesse de remontée, et place mesurée de sa gueule (plus bas, plus loin devant). */
    public int dashOut, dashSide = 1;
    public double dashPace, dashRise, dashDrop, dashReach;
    /** Le corps joue une attaque de Draconic Evolution, et sa charge est finie. */
    public boolean phaseGesture, charged;
    public final Set<UUID> flightCut = new HashSet<>();
    public final Set<String> failed = new HashSet<>();
    public int saveTimer;
    /** Attaques ajoutées en cours (SpecialAttacks), temps avant la suivante (-1 = à tirer) et dernière lancée. */
    public final List<SpecialAttacks.State> specials = new ArrayList<>();
    public int specialGap = -1;
    public SpecialAttacks.Kind lastSpecial;

    /** Joueurs présents en ce moment, dont dépendent les attaques ; simulatedPlayers (0 = aucun) le remplace pour les tests. */
    public int livePlayers = 1;
    public int simulatedPlayers;
    /** Temps depuis lequel le Gardien vole sans attaquer. */
    public int freeTicks;

    public enum Hold { NONE, LOWERED, STUNNED, DIVING, SWEEPING, AWAKENING }

    /** Attaque ajoutée en cours. */
    public static final class GroundAttack {
        public enum Kind { shockwave, tail, breath, flight_cut, rush, pounce }
        public enum Stage { WARN, TELEGRAPH, ACTIVE }

        public final Kind kind;
        public Stage stage;
        public int ticks;
        public double radius;
        public int activeTicks;
        /** Charge au sol : direction, longueur du couloir, chemin fait, vitesse, et tick où commence le dérapage (0 : pas encore). */
        public double heading, length, run, speed, startYaw;
        public int skid;
        /** Charges encore à enchaîner, joueur pris dans la gueule et depuis combien de ticks. */
        public int chain;
        public UUID grabbed;
        public int toss = -1;
        /** Bond : joueur attrapé en plein vol. */
        public UUID caught;
        /** Bond : départ, point visé et point de chute. */
        public Vec3 from, aim, land;
        /** Bond demandé par une commande : il part même si le joueur est au sol ou trop loin. */
        public boolean forced;
        /** Côté d'où part la queue, ou vers lequel il dérape. */
        public int side = 1;
        /** Nombre de joueurs au lancement, dont dépendent les dégâts. */
        public int players = 1;
        /** Durée totale du signal (pour l'anneau qui se resserre). */
        public int total = 1;
        public final Set<UUID> hit = new HashSet<>();
        /** Faux pour l'onde du piqué : personne n'est prévenu à l'avance, donc le vol n'est pas coupé. */
        public boolean cutsFlight = true;
        /** Rayon maximal de l'onde de choc et forme lumineuse affichée. */
        public double maxRadius = Config.SHOCKWAVE_MAX_RADIUS.get();
        public int effect;

        public GroundAttack(Kind kind, Stage stage, int ticks) {
            this.kind = kind;
            this.stage = stage;
            this.ticks = ticks;
        }
    }

    public void read(CompoundTag tag) {
        started = tag.getBoolean("started");
        chronoTicks = tag.getLong("chrono");
        crystalPhaseTicks = tag.getLong("crystalPhase");
        finalPhaseTicks = tag.getLong("finalPhaseTicks");
        finalPhase = tag.getBoolean("finalPhase");
        countedPlayers = Math.max(1, tag.getInt("players"));
        activeCrystal = tag.hasUUID("activeCrystal") ? tag.getUUID("activeCrystal") : null;
        nextCrystalDelay = tag.getInt("nextCrystalDelay");
        sequentialIndex = tag.getInt("sequentialIndex");
        beaconProgress = tag.getDouble("beaconProgress");
        beaconCooldown = tag.getInt("beaconCooldown");
        beaconLaserPending = tag.getBoolean("beaconLaserPending");
        beaconPlayer = tag.hasUUID("beaconPlayer") ? tag.getUUID("beaconPlayer") : null;
        beaconSecondHalf = tag.getBoolean("beaconSecondHalf");
        multistageMask = tag.getInt("multistageMask");
        multistagePending = tag.getBoolean("multistagePending");
        extraFireballPercent = tag.getInt("extraFireballs");
        anchorCooldown = tag.getInt("anchorCooldown");
        ruinsPhase = tag.getInt("ruinsPhase");
        ruinsDelay = tag.getInt("ruinsDelay");
        target = tag.hasUUID("target") ? tag.getUUID("target") : null;
        lastTarget = tag.hasUUID("lastTarget") ? tag.getUUID("lastTarget") : null;
        damage.clear();
        CompoundTag dmg = tag.getCompound("damage");
        for (String key : dmg.getAllKeys()) {
            try {
                damage.put(UUID.fromString(key), dmg.getDouble(key));
            } catch (IllegalArgumentException ignored) {
            }
        }
        readUuids(tag, "chargers", chargers);
        readUuids(tag, "withers", withers);
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("started", started);
        tag.putLong("chrono", chronoTicks);
        tag.putLong("crystalPhase", crystalPhaseTicks);
        tag.putLong("finalPhaseTicks", finalPhaseTicks);
        tag.putBoolean("finalPhase", finalPhase);
        tag.putInt("players", countedPlayers);
        if (activeCrystal != null) tag.putUUID("activeCrystal", activeCrystal);
        tag.putInt("nextCrystalDelay", nextCrystalDelay);
        tag.putInt("sequentialIndex", sequentialIndex);
        tag.putDouble("beaconProgress", beaconProgress);
        tag.putInt("beaconCooldown", beaconCooldown);
        tag.putBoolean("beaconLaserPending", beaconLaserPending);
        if (beaconPlayer != null) tag.putUUID("beaconPlayer", beaconPlayer);
        tag.putBoolean("beaconSecondHalf", beaconSecondHalf);
        tag.putInt("multistageMask", multistageMask);
        tag.putBoolean("multistagePending", multistagePending || multistageRunning);
        tag.putInt("extraFireballs", extraFireballPercent);
        tag.putInt("anchorCooldown", anchorCooldown);
        tag.putInt("ruinsPhase", ruinsPhase);
        // Coupé pendant la sortie du sol : on recommence un tirage au retour plutôt que de laisser des ruines à moitié sorties.
        tag.putInt("ruinsDelay", ruinsRising > 0 ? 20 : ruinsDelay);
        if (target != null) tag.putUUID("target", target);
        if (lastTarget != null) tag.putUUID("lastTarget", lastTarget);
        CompoundTag dmg = new CompoundTag();
        damage.forEach((k, v) -> dmg.putDouble(k.toString(), v));
        tag.put("damage", dmg);
        writeUuids(tag, "chargers", chargers);
        writeUuids(tag, "withers", withers);
        return tag;
    }

    private static void readUuids(CompoundTag tag, String key, Set<UUID> into) {
        into.clear();
        ListTag list = tag.getList(key, Tag.TAG_INT_ARRAY);
        for (Tag t : list) into.add(NbtUtils.loadUUID(t));
    }

    private static void writeUuids(CompoundTag tag, String key, Set<UUID> from) {
        ListTag list = new ListTag();
        for (UUID id : from) list.add(NbtUtils.createUUID(id));
        tag.put(key, list);
    }
}
