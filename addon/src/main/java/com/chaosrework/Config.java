package com.chaosrework;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;

/**
 * Tous les réglages de l'addon (fichier config/betterchaosguardian-common.toml).
 * Chaque valeur a un commentaire en anglais (noms et explications traduits du menu : assets/betterchaosguardian/lang), une valeur par défaut et des bornes.
 * NeoForge remplace automatiquement une valeur hors bornes par la valeur par défaut (avec un avertissement).
 */
public final class Config {
    public enum Selection implements TranslatableEnum {
        random, sequential;

        @Override
        public Component getTranslatedName() {
            return Component.translatable(key("active_crystal_selection") + "." + name());
        }
    }

    /** Message de l'onde de choc : « auto » = traduit. Les fichiers d'avant la traduction contiennent l'ancien texte par défaut. */
    public static boolean autoShockwaveText(String text) {
        return text.equals("auto") || text.equals("Onde de choc : saute !");
    }

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    // ---------- 4.1 Général ----------
    static { B.translation(key("general")).push("general"); }
    public static final ModConfigSpec.BooleanValue ENABLED = bool("enabled", true, "Enables the whole addon; false = Draconic Evolution's own fight");
    public static final ModConfigSpec.BooleanValue LOG_PHASE_DURATIONS = bool("log_phase_durations", true, "Writes the duration of each phase to the logs");
    public static final ModConfigSpec.IntValue ARENA_RADIUS = integer("arena_radius_blocks", -1, -1, 1000, "Island radius (-1 = island size read from Draconic Evolution's config)");
    public static final ModConfigSpec.DoubleValue PARTICIPANT_MIN_DAMAGE = dbl("participant_min_damage_percent", 2, 0, 100, "Minimum share of the health (shield included) a player must deal to count as a participant, in percent");
    public static final ModConfigSpec.BooleanValue PARTICIPANT_BEACON_ANCHOR = bool("participant_counts_beacon_anchor", true, "Charging a beacon or an anchor also counts as taking part");
    public static final ModConfigSpec.IntValue COMMAND_PERMISSION = integer("command_permission_level", 2, 0, 4, "Permission level required for /bcg");
    public static final ModConfigSpec.BooleanValue PARTICLES_LONG_DISTANCE = bool("particles_force_long_distance", true, "Particles are visible from far away");
    public static final ModConfigSpec.BooleanValue BRIGHT_EFFECTS = bool("bright_effects_enabled", true, "Glowing zones, rings and beams drawn on top of the particles: visible from far away and without shaders");
    public static final ModConfigSpec.BooleanValue BOSS_FOG = bool("boss_fog_enabled", false, "Draconic Evolution's dark fog during the whole fight. Without shaders it hides almost everything beyond a few dozen blocks, like Blindness");
    public static final ModConfigSpec.BooleanValue CHARGE_BOSSBAR = bool("charge_bossbar_enabled", false, "Boss bar while a beacon or an anchor is charging");
    public static final ModConfigSpec.BooleanValue FIX_CHARGE_BUG = bool("fix_base_charge_bug", true, "Fixes the Draconic Evolution bug that always cancels the melee charge");
    public static final ModConfigSpec.BooleanValue AERIAL_CHARGE = bool("aerial_charge_enabled", true, "Its melee charge aims at the player wherever they are, in the air included, and leaves room to dodge");
    public static final ModConfigSpec.BooleanValue AVOID_ARENA = bool("avoid_arena", true, "The Guardian flies over towers, claws, walls and peaks instead of going through them");
    public static final ModConfigSpec.DoubleValue AWAKENING_DAMAGE = dbl("awakening_damage_fireball_multiplier", 0.6, 0, 1000, "Damage of the shockwaves of the opening scenes, as a multiple of a base fireball (a red zone warns first; never kills; 0 = no damage)");
    public static final ModConfigSpec.BooleanValue AWAKENING = bool("awakening_enabled", true, "Opening scenes: the first time, it climbs out of the eye of the court; when it comes back, it is born from the crystals or breaks through the sky; after an escape, it is found asleep");
    public static final ModConfigSpec.BooleanValue FLEE_RESETS = bool("flee_resets_fight", true, "When every player has fled, the Guardian falls asleep and the fight starts over. If everyone died, the fight waits for them instead");
    public static final ModConfigSpec.DoubleValue FLEE_DELAY = dbl("flee_delay_seconds", 120, 5, 3600, "Time players have to come back after leaving the island before it counts as an escape, in seconds");
    public static final ModConfigSpec.DoubleValue FLEE_OFFLINE = dbl("flee_offline_delay_minutes", 10, 0, 1440, "Same thing for a player who logged out during the fight, in minutes");
    public static final ModConfigSpec.BooleanValue BOSSBAR_PHASE = bool("bossbar_phase_indicator", true, "Shows the fight phase in the boss bar name");
    public static final ModConfigSpec.BooleanValue SEAL_ENABLED = bool("chaos_seal_enabled", true, "The Chaos Seal can summon the Guardian of a defeated island again (recipes: datapack data/betterchaosguardian/recipe)");
    public static final ModConfigSpec.BooleanValue SEAL_CONSUMED = bool("chaos_seal_consumed", true, "The Chaos Seal is consumed on use");
    static { B.pop(); }

    // ---------- 4.2 Phase cristaux ----------
    static { B.translation(key("crystals")).push("crystals"); }
    public static final ModConfigSpec.IntValue CRYSTAL_COUNT = integer("crystal_count", -1, -1, 64, "Number of crystals (-1 = read from Draconic Evolution: 14)");
    public static final ModConfigSpec.BooleanValue ACTIVE_CRYSTAL_ONLY = bool("active_crystal_only", true, "Only the active crystal can have its link cut (laser and chaotic damage)");
    public static final ModConfigSpec.EnumValue<Selection> ACTIVE_CRYSTAL_SELECTION = B.comment("How the active crystal is chosen: random or sequential").translation(key("active_crystal_selection")).defineEnum("active_crystal_selection", Selection.random);
    public static final ModConfigSpec.IntValue SECOND_HALF_STARTS_AT = integer("second_half_starts_at_crystal", 8, 1, 64, "Number of the first crystal whose beacon is out in the open");
    public static final ModConfigSpec.DoubleValue NEXT_CRYSTAL_DELAY = dbl("next_crystal_delay_seconds", 12, 0, 600, "Delay before the next active crystal is chosen, in seconds");
    public static final ModConfigSpec.DoubleValue SHIELD_WINDOW = dbl("shield_window_seconds", 0, 0, 600, "Length of the destruction window, in seconds (0 = Draconic Evolution's value)");
    public static final ModConfigSpec.DoubleValue SPONTANEOUS_LASER_MULT = dbl("spontaneous_laser_frequency_multiplier", 1.0, 0, 100, "Multiplies how often the base spontaneous lasers happen");
    public static final ModConfigSpec.DoubleValue LASER_CHARGE_MULT = dbl("laser_charge_time_multiplier", 1.0, 0.1, 20, "Multiplies the charge time of the laser triggered by a second-half beacon");
    public static final ModConfigSpec.DoubleValue ACTIVE_PILLAR_HIT_RADIUS = dbl("active_pillar_hit_radius_blocks", 6, 1, 30, "Horizontal distance to the active pillar within which a blocked laser counts as a hit");
    public static final ModConfigSpec.BooleanValue WAVE_DURING_BEACON = bool("wave_during_beacon_charge", true, "Wither wave while a beacon is charging (second half)");
    public static final Scaled SECOND_HALF_WITHERS = scaled("second_half_wither_count", 1, 3, 0, 50, "Guardian Withers summoned at each beacon charge (second half)");
    public static final Scaled MAX_ALIVE_WITHERS = scaled("max_alive_withers", 4, 10, 0, 100, "Maximum number of the addon's Guardian Withers alive at the same time");
    static { B.pop(); }

    // ---------- 4.3 Balises ----------
    static { B.translation(key("beacons")).push("beacons"); }
    public static final ModConfigSpec.BooleanValue BEACONS_ENABLED = bool("beacons_enabled", true, "Enables the beacons");
    public static final ModConfigSpec.DoubleValue BEACON_RADIUS = dbl("beacon_radius_blocks", 3, 0.5, 20, "Radius of the zone");
    public static final ModConfigSpec.DoubleValue BEACON_CHARGE = dbl("beacon_charge_seconds", 5, 0, 120, "Time to spend inside to charge it, in seconds");
    public static final ModConfigSpec.DoubleValue BEACON_MIN_CHARGE = dbl("beacon_min_charge_seconds", 3, 0, 120, "Minimum time with several players, in seconds");
    public static final ModConfigSpec.DoubleValue BEACON_REDUCTION = dbl("beacon_reduction_per_extra_player_seconds", 1, 0, 60, "Time removed for each extra player inside, in seconds");
    public static final ModConfigSpec.DoubleValue BEACON_DECAY = dbl("beacon_charge_decay_per_second", 1, 0, 60, "How fast the charge drops when nobody is inside");
    public static final ModConfigSpec.DoubleValue BEACON_COOLDOWN = dbl("beacon_cooldown_seconds", 30, 0, 600, "Cooldown if the crystal is not destroyed, in seconds");
    public static final ModConfigSpec.DoubleValue FIRST_HALF_DISTANCE = dbl("first_half_beacon_clearance_blocks", 1, 0, 30, "Free, flat space between the edge of the zone and the foot of the pillar, on the side facing away from the center");
    public static final ModConfigSpec.DoubleValue FAR_MIN = dbl("far_beacon_min_distance_blocks", 15, 1, 100, "Minimum distance to the active pillar (second half)");
    public static final ModConfigSpec.DoubleValue FAR_MAX = dbl("far_beacon_max_distance_blocks", 25, 1, 100, "Maximum distance to the active pillar (second half)");
    static { B.pop(); }

    // ---------- 4.4 Attaque multi-étapes ----------
    static { B.translation(key("multistage")).push("multistage"); }
    public static final ModConfigSpec.BooleanValue MULTISTAGE_ENABLED = bool("multistage_enabled", true, "Triggered by crystal thresholds (false = Draconic Evolution's own trigger)");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> MULTISTAGE_TRIGGERS = intList("multistage_trigger_crystals_destroyed", List.of(5, 10, 14), 0, 64, "Numbers of destroyed crystals that trigger it");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> MULTISTAGE_EXTRA = intList("multistage_extra_fireballs_percent", List.of(0, 20, 40), 0, 1000, "Extra fireballs for each trigger, in percent (same length as the previous list)");
    public static final ModConfigSpec.IntValue MULTISTAGE_WITHERS_MIN = integer("multistage_wither_count_min", 3, 0, 30, "Guardian Withers summoned at the start of the multi-stage attack, minimum (Draconic Evolution: 8). They must be killed to move on");
    public static final ModConfigSpec.IntValue MULTISTAGE_WITHERS_MAX = integer("multistage_wither_count_max", 4, 0, 30, "Guardian Withers summoned at the start of the multi-stage attack, maximum (Draconic Evolution: 13)");
    public static final ModConfigSpec.BooleanValue MULTISTAGE_REINFORCEMENTS = bool("multistage_wither_reinforcements", false, "Draconic Evolution keeps summoning Withers during the shots that follow (true = Draconic Evolution's behavior)");
    static { B.pop(); }

    // ---------- 4.5 Ancres ----------
    static { B.translation(key("anchors")).push("anchors"); }
    public static final ModConfigSpec.BooleanValue ANCHORS_ENABLED = bool("anchors_enabled", true, "Enables the anchors");
    public static final ModConfigSpec.IntValue ANCHORS_TOTAL = integer("anchors_total", 6, 1, 32, "Number of anchors on the ground");
    public static final ModConfigSpec.DoubleValue ANCHOR_RING_RADIUS = dbl("anchor_ring_radius_blocks", 35, 5, 200, "Distance between the anchors and the island center");
    public static final ModConfigSpec.DoubleValue ANCHOR_RADIUS = dbl("anchor_radius_blocks", 3, 0.5, 20, "Radius of each anchor");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> ANCHORS_REQUIRED = intList("anchors_required_by_players", List.of(2, 3, 4, 5), 1, 32, "Anchors to charge for 1, 2, 3, 4 or more players");
    public static final ModConfigSpec.DoubleValue ANCHOR_CHARGE = dbl("anchor_charge_seconds", 5, 0, 120, "Time to charge an anchor, in seconds");
    public static final ModConfigSpec.DoubleValue ANCHOR_DECAY = dbl("anchor_charge_decay_per_second", 0.5, 0, 60, "How fast the charge drops when nobody is inside");
    public static final ModConfigSpec.DoubleValue ANCHOR_DURATION = dbl("anchor_duration_seconds", 25, 1, 600, "How long the Guardian stays lowered once it has come down, in seconds");
    public static final ModConfigSpec.DoubleValue ANCHOR_PIN = dbl("anchor_chain_pin_seconds", 5, 0, 60, "Once down, the chains hold it for this many seconds: it neither moves nor attacks (part of the lowered duration)");
    public static final ModConfigSpec.DoubleValue ANCHOR_COOLDOWN = dbl("anchor_cooldown_seconds", 45, 0, 600, "Cooldown of the anchors, in seconds");
    public static final ModConfigSpec.DoubleValue ANCHOR_ALTITUDE = dbl("anchor_perch_altitude_blocks", 3.5, 0, 100, "Distance between the bottom of its hitbox and the ground while lowered");
    public static final ModConfigSpec.DoubleValue ANCHOR_MIN_SAFE = dbl("anchor_min_safe_altitude_blocks", 2, 0, 100, "Minimum distance to the ground or to the chaos crystal");
    public static final ModConfigSpec.BooleanValue ANCHOR_KEEPS_VULNERABLE = bool("anchor_keeps_vulnerable", true, "The Guardian stays vulnerable while lowered");
    public static final ModConfigSpec.BooleanValue ANCHOR_ADVANCED_ATTACKS = bool("anchor_allows_advanced_attacks", true, "It keeps its advanced attacks (laser, aerial bombardment) while lowered");
    public static final ModConfigSpec.DoubleValue ANCHOR_BASE_ATTACK_CHANCE = dbl("anchor_base_attack_chance_percent", 20, 0, 100, "Chance that an attack while lowered is one of Draconic Evolution's advanced attacks, in percent (see anchor_allows_advanced_attacks)");
    static { B.pop(); }

    // ---------- 4.6 Étourdissement et cible ----------
    static { B.translation(key("stun_target")).push("stun_target"); }
    public static final ModConfigSpec.BooleanValue STUN_ENABLED = bool("stun_enabled", true, "Enables the stun");
    public static final ModConfigSpec.DoubleValue STUN_DURATION = dbl("stun_after_missed_charge_seconds", 8, 0, 120, "Duration after a missed melee charge, in seconds");
    public static final ModConfigSpec.DoubleValue STUN_DAMAGE_BONUS = dbl("stun_damage_bonus_percent", 50, 0, 1000, "Extra damage taken during that time, in percent");
    public static final ModConfigSpec.BooleanValue TARGET_SWITCH_ENABLED = bool("target_switch_enabled", true, "Enables target switching");
    public static final ModConfigSpec.DoubleValue TARGET_SWITCH = dbl("target_switch_seconds", 15, 1, 600, "Time between two target switches, in seconds");
    public static final ModConfigSpec.BooleanValue TARGET_NEVER_SAME = bool("target_never_same_twice", true, "Never the same player twice in a row when there are several");
    static { B.pop(); }

    // ---------- 4.7 Attaques ajoutées ----------
    static { B.translation(key("ground_attacks")).push("ground_attacks"); }
    public static final ModConfigSpec.BooleanValue GROUND_ATTACKS = bool("ground_attacks_enabled", true, "Enables the attacks added to the lowered Guardian");
    public static final Scaled GROUND_GAP = scaled("ground_attack_min_gap_seconds", 2.5, 0.5, 0, 120, "Minimum time between two attacks, in seconds").rate();
    public static final ModConfigSpec.BooleanValue SHOCKWAVE = bool("shockwave_enabled", true, "Shockwave");
    public static final ModConfigSpec.DoubleValue SHOCKWAVE_TELEGRAPH = dbl("shockwave_telegraph_seconds", 1.5, 0, 20, "Warning before the wave, in seconds (a ring closes in on the Guardian)");
    public static final ModConfigSpec.ConfigValue<String> SHOCKWAVE_WARNING_TEXT = B.comment("Message shown above the hotbar during the shockwave warning: auto = message in each player's language, empty = none, anything else = that exact text").translation(key("shockwave_warning_text")).define("shockwave_warning_text", "auto");
    public static final ModConfigSpec.DoubleValue SHOCKWAVE_SPEED = dbl("shockwave_ring_speed_blocks_per_second", 14, 0.5, 100, "Speed of the ring, in blocks per second");
    public static final ModConfigSpec.DoubleValue SHOCKWAVE_MAX_RADIUS = dbl("shockwave_max_radius_blocks", 45, 1, 200, "Maximum radius");
    public static final ModConfigSpec.DoubleValue SHOCKWAVE_WIDTH = dbl("shockwave_ring_width_blocks", 1.0, 0.1, 20, "Thickness of the ring (area hit as it passes)");
    public static final Scaled SHOCKWAVE_DAMAGE = scaled("shockwave_damage_fireball_multiplier", 0.8, 1.5, 0, 1000, "Damage, as a multiple of a base fireball");
    public static final ModConfigSpec.BooleanValue GROUND_WALK = bool("ground_walk_enabled", true, "The lowered Guardian walks towards its target instead of standing still");
    public static final ModConfigSpec.BooleanValue RUSH = bool("rush_enabled", true, "Ground rush: the lowered Guardian charges its target, then skids to a stop");
    public static final ModConfigSpec.IntValue RUSH_MIN_CHAIN = integer("rush_chain_min", 3, 1, 10, "Ground rush: minimum number of charges in a row");
    public static final ModConfigSpec.IntValue RUSH_MAX_CHAIN = integer("rush_chain_max", 5, 1, 10, "Ground rush: maximum number of charges in a row");
    public static final ModConfigSpec.BooleanValue GRAB = bool("rush_grab_enabled", true, "A player hit by the ground rush can be caught in its jaws, shaken and thrown (never lethal by itself)");
    public static final ModConfigSpec.BooleanValue POUNCE = bool("pounce_enabled", true, "The lowered Guardian leaps at a target that is flying instead of rushing along the ground below it");
    public static final Scaled POUNCE_DAMAGE = scaled("pounce_damage_fireball_multiplier", 0.8, 1.5, 0, 1000, "Damage of the leap, as a multiple of a base fireball");
    public static final ModConfigSpec.BooleanValue BREAK_BLOCKS = bool("guardian_breaks_blocks", true, "The Guardian smashes ruins, small decorations and blocks placed by players when it charges, dives or blasts. The arena is repaired when it respawns");
    public static final Scaled RUSH_DAMAGE = scaled("rush_damage_fireball_multiplier", 0.8, 1.5, 0, 1000, "Damage of the ground rush, as a multiple of a base fireball");
    public static final ModConfigSpec.BooleanValue TAIL = bool("tail_enabled", true, "Tail swipe");
    public static final ModConfigSpec.DoubleValue TAIL_TELEGRAPH = dbl("tail_telegraph_seconds", 1, 0, 20, "Warning before the hit, in seconds");
    public static final ModConfigSpec.DoubleValue TAIL_RANGE = dbl("tail_range_blocks", 12, 1, 100, "Range");
    public static final ModConfigSpec.DoubleValue TAIL_KNOCKBACK = dbl("tail_knockback_strength", 1.5, 0, 20, "Knockback strength");
    public static final Scaled TAIL_DAMAGE = scaled("tail_damage_fireball_multiplier", 0.6, 1.2, 0, 1000, "Damage, as a multiple of a base fireball");
    public static final ModConfigSpec.BooleanValue BREATH = bool("breath_enabled", true, "Breath");
    public static final ModConfigSpec.DoubleValue BREATH_TELEGRAPH = dbl("breath_telegraph_seconds", 1.5, 0, 20, "Warning before the breath, in seconds");
    public static final ModConfigSpec.DoubleValue BREATH_CONE = dbl("breath_cone_degrees", 90, 1, 360, "Angle of the cone, in degrees");
    public static final ModConfigSpec.DoubleValue BREATH_RANGE = dbl("breath_range_blocks", 30, 1, 100, "Range");
    public static final ModConfigSpec.DoubleValue BREATH_DURATION = dbl("breath_duration_seconds", 2, 0.1, 60, "Duration, in seconds");
    public static final Scaled BREATH_DAMAGE = scaled("breath_damage_fireball_multiplier", 0.8, 1.5, 0, 1000, "Total damage, as a multiple of a base fireball");
    static { B.pop(); }

    // ---------- 4.7 bis Attaques de la phase finale (Gardien en vol) ----------
    static { B.translation(key("final_attacks")).push("final_attacks"); }
    public static final ModConfigSpec.BooleanValue FINAL_ATTACKS = bool("final_attacks_enabled", true, "Enables the attacks added to the final phase (rain, dive, rift, sweep, withers)");
    public static final Scaled FINAL_GAP_MIN = scaled("final_attack_shortest_gap_seconds", 12, 2.5, 0, 600, "Shortest wait before the next attack, in seconds (picked at random between the shortest and the longest)").rate();
    public static final Scaled FINAL_GAP_MAX = scaled("final_attack_longest_gap_seconds", 20, 6, 0, 600, "Longest wait before the next attack, in seconds").rate();
    public static final Scaled FINAL_SIMULTANEOUS = scaled("final_simultaneous_attacks", 1, 4, 1, 100, "Maximum number of added attacks running at the same time (dive and sweep: only one at a time)");
    public static final ModConfigSpec.BooleanValue FINAL_WARNING_TEXT = bool("final_attack_warning_text", true, "Shows the attack name and what to do above the hotbar");
    public static final ModConfigSpec.IntValue METEOR_WEIGHT = integer("meteor_weight", 30, 0, 1000, "Chaos Rain: weight in the random pick (0 = disabled)");
    public static final ModConfigSpec.DoubleValue METEOR_DURATION = dbl("meteor_duration_seconds", 8, 0.5, 120, "How long meteors keep being launched, in seconds");
    public static final Scaled METEOR_INTERVAL = scaled("meteor_interval_seconds", 0.9, 0.4, 0.05, 20, "Time between two meteors on the same player, in seconds").rate();
    public static final ModConfigSpec.DoubleValue METEOR_WARNING = dbl("meteor_warning_seconds", 1.5, 0.1, 20, "Time between the circle appearing and the impact, in seconds");
    public static final Scaled METEOR_RADIUS = scaled("meteor_radius_blocks", 2.5, 4.5, 0.5, 30, "Impact radius").limit(8);
    public static final Scaled METEOR_DAMAGE = scaled("meteor_damage_fireball_multiplier", 0.45, 0.9, 0, 1000, "Damage of one meteor, as a multiple of a base fireball");
    public static final ModConfigSpec.IntValue DIVE_WEIGHT = integer("dive_weight", 25, 0, 1000, "Dive: weight in the random pick (0 = disabled)");
    public static final ModConfigSpec.DoubleValue DIVE_HEIGHT = dbl("dive_height_blocks", 30, 8, 150, "Height above the ground it dives from");
    public static final ModConfigSpec.DoubleValue DIVE_WARNING = dbl("dive_warning_seconds", 1, 0, 20, "Time between marking the impact point and diving, in seconds");
    public static final Scaled DIVE_RADIUS = scaled("dive_impact_radius_blocks", 4.5, 8, 0.5, 30, "Impact radius (also hits flying players in its path)").limit(12);
    public static final Scaled DIVE_DAMAGE = scaled("dive_damage_fireball_multiplier", 0.8, 1.5, 0, 1000, "Impact damage, as a multiple of a base fireball");
    public static final ModConfigSpec.DoubleValue DIVE_SHOCKWAVE = dbl("dive_shockwave_radius_blocks", 22, 0, 200, "Radius of the shockwave leaving the impact point (0 = none; other settings: ground_attacks section)");
    public static final ModConfigSpec.IntValue RIFT_WEIGHT = integer("rift_weight", 20, 0, 1000, "Gravity rift: weight in the random pick (0 = disabled)");
    public static final Scaled RIFT_COUNT = scaled("rift_count", 1, 4, 1, 50, "Rifts open at the same time, on different players when possible");
    public static final ModConfigSpec.DoubleValue RIFT_DURATION = dbl("rift_duration_seconds", 5, 0.5, 60, "How long it pulls before exploding, in seconds");
    public static final Scaled RIFT_PULL_RADIUS = scaled("rift_pull_radius_blocks", 14, 28, 1, 100, "Pull range").limit(50);
    public static final Scaled RIFT_PULL = scaled("rift_pull_strength", 0.08, 0.16, 0, 2, "Pull strength (from 0.25 on, running away is no longer possible)").limit(0.22);
    public static final Scaled RIFT_BLAST_RADIUS = scaled("rift_blast_radius_blocks", 5, 11, 0.5, 60, "Radius of the final explosion").limit(18);
    public static final Scaled RIFT_DAMAGE = scaled("rift_damage_fireball_multiplier", 1.0, 2.2, 0, 1000, "Explosion damage, as a multiple of a base fireball");
    public static final ModConfigSpec.IntValue SWEEP_WEIGHT = integer("sweep_weight", 15, 0, 1000, "Chaotic sweep: weight in the random pick (0 = disabled)");
    public static final ModConfigSpec.DoubleValue SWEEP_WARNING = dbl("sweep_warning_seconds", 2, 0, 20, "Time the path of the first cut is shown before it starts, in seconds (half for the next ones)");
    public static final ModConfigSpec.IntValue SWEEP_PASSES = integer("sweep_passes", 3, 1, 10, "Number of cuts, each in the opposite direction");
    public static final ModConfigSpec.DoubleValue SWEEP_PASS = dbl("sweep_pass_seconds", 1.7, 0.4, 20, "Duration of one cut, in seconds");
    public static final ModConfigSpec.DoubleValue SWEEP_ARC = dbl("sweep_arc_degrees", 200, 30, 350, "Angle covered by one cut, in degrees");
    public static final Scaled SWEEP_ARMS = scaled("sweep_arms", 2, 4, 1, 8, "Number of beams, each cutting at its own distance").limit(4);
    public static final ModConfigSpec.DoubleValue SWEEP_LENGTH = dbl("sweep_length_blocks", 60, 5, 200, "Furthest distance from the island center a beam can cut at");
    public static final Scaled SWEEP_DAMAGE = scaled("sweep_damage_fireball_multiplier", 0.6, 1.2, 0, 1000, "Damage, as a multiple of a base fireball");
    public static final ModConfigSpec.IntValue SQUAD_WEIGHT = integer("wither_squad_weight", 10, 0, 1000, "Wither squad: weight in the random pick (0 = disabled)");
    public static final Scaled SQUAD_COUNT = scaled("wither_squad_count", 1, 6, 1, 50, "Guardian Withers in the squad (limited by max_alive_withers; no new squad while some are left)");
    static { B.pop(); }

    // ---------- 4.7 ter Laser verrouillé (toutes les phases) ----------
    static { B.translation(key("lock_laser")).push("lock_laser"); }
    public static final ModConfigSpec.IntValue LOCK_WEIGHT = integer("lock_laser_weight", 30, 0, 1000, "Locked laser in the final phase: weight in the random pick (0 = disabled)");
    public static final Scaled LOCK_SHOTS = scaled("lock_laser_shots", 2, 5, 1, 50, "Shots in a row");
    public static final Scaled LOCK_TARGETS = scaled("lock_laser_targets", 1, 4, 1, 100, "Players targeted at the same time, each by their own beam");
    public static final ModConfigSpec.DoubleValue LOCK_TRACK = dbl("lock_laser_track_seconds", 1.8, 0.1, 20, "Time the aiming beam follows the player, in seconds");
    public static final ModConfigSpec.DoubleValue LOCK_DELAY = dbl("lock_laser_lock_seconds", 0.8, 0.05, 20, "Time between the lock (the beam stops moving) and the shot, in seconds: this is when to dodge");
    public static final ModConfigSpec.DoubleValue LOCK_WIDTH = dbl("lock_laser_width_blocks", 1.5, 0.1, 20, "Width hit by the shot");
    public static final Scaled LOCK_DAMAGE = scaled("lock_laser_damage_fireball_multiplier", 0.9, 1.7, 0, 1000, "Damage of one shot, as a multiple of a base fireball");
    static { B.pop(); }

    // ---------- 4.7 quater Événements de la phase cristaux ----------
    static { B.translation(key("crystal_events")).push("crystal_events"); }
    public static final ModConfigSpec.BooleanValue CRYSTAL_EVENTS = bool("crystal_events_enabled", true, "Enables the crystal phase events (grid, overload, locked laser, rain, rift)");
    public static final Scaled CRYSTAL_GAP_MIN = scaled("crystal_event_shortest_gap_seconds", 14, 4, 0, 600, "Shortest wait before the next event, in seconds (picked at random between the shortest and the longest)").rate();
    public static final Scaled CRYSTAL_GAP_MAX = scaled("crystal_event_longest_gap_seconds", 24, 8, 0, 600, "Longest wait before the next event, in seconds").rate();
    public static final Scaled CRYSTAL_SIMULTANEOUS = scaled("crystal_simultaneous_events", 1, 3, 1, 100, "Maximum number of events running at the same time");
    public static final ModConfigSpec.IntValue CRYSTAL_ARCS_WEIGHT = integer("crystal_arcs_weight", 30, 0, 1000, "Chaos Grid (energy walls between crystals): weight (0 = disabled)");
    public static final ModConfigSpec.IntValue CRYSTAL_NOVA_WEIGHT = integer("crystal_nova_weight", 30, 0, 1000, "Overload (crystals send out a shockwave): weight (0 = disabled)");
    public static final ModConfigSpec.IntValue CRYSTAL_LOCK_WEIGHT = integer("crystal_lock_laser_weight", 25, 0, 1000, "Locked laser: weight (0 = disabled)");
    public static final ModConfigSpec.IntValue CRYSTAL_METEOR_WEIGHT = integer("crystal_meteor_weight", 10, 0, 1000, "Chaos Rain: weight (0 = disabled)");
    public static final ModConfigSpec.IntValue CRYSTAL_RIFT_WEIGHT = integer("crystal_rift_weight", 10, 0, 1000, "Gravity rift: weight (0 = disabled)");
    public static final Scaled ARCS_COUNT = scaled("arcs_count", 2, 7, 1, 14, "Grid: number of walls, all linked to the crystal closest to the targeted player");
    public static final ModConfigSpec.DoubleValue ARCS_WARNING = dbl("arcs_warning_seconds", 2, 0, 20, "Grid: time the walls are visible without hurting, in seconds");
    public static final ModConfigSpec.DoubleValue ARCS_DURATION = dbl("arcs_duration_seconds", 8, 0.5, 120, "Grid: duration, in seconds");
    public static final ModConfigSpec.DoubleValue ARCS_HEIGHT = dbl("arcs_above_towers_blocks", 20, 0, 100, "Grid: how far the walls rise above the crystal towers");
    public static final Scaled ARCS_DAMAGE = scaled("arcs_damage_fireball_multiplier", 0.45, 0.9, 0, 1000, "Grid: damage when touching a wall, as a multiple of a base fireball");
    public static final Scaled NOVA_COUNT = scaled("nova_crystals", 2, 7, 1, 14, "Overload: number of crystals, starting with those closest to the targeted player");
    public static final ModConfigSpec.DoubleValue NOVA_WARNING = dbl("nova_warning_seconds", 2.5, 0, 20, "Overload: charge time before the wave, in seconds");
    public static final ModConfigSpec.DoubleValue NOVA_RADIUS = dbl("nova_radius_blocks", 35, 1, 200, "Overload: range of the wave (jump to dodge it)");
    public static final ModConfigSpec.DoubleValue NOVA_SPEED = dbl("nova_speed_blocks_per_second", 12, 0.5, 100, "Overload: speed of the wave, in blocks per second");
    public static final Scaled NOVA_DAMAGE = scaled("nova_damage_fireball_multiplier", 0.6, 1.2, 0, 1000, "Overload: damage, as a multiple of a base fireball");
    static { B.pop(); }

    // ---------- 4.7 quinquies Terrain ----------
    static { B.translation(key("terrain")).push("terrain"); }
    public static final ModConfigSpec.BooleanValue COVERS = bool("covers_enabled", true, "Obsidian walls rise from the ground at the start of the fight, to hide from the laser (removed at the end)");
    public static final ModConfigSpec.IntValue COVER_COUNT = integer("ruins_count", 6, 0, 12, "Number of ruins to hide behind (Chaos Temple)");
    public static final ModConfigSpec.IntValue COVER_HEIGHT = integer("covers_height_blocks", 7, 2, 20, "Height of the covers");
    public static final ModConfigSpec.BooleanValue PILLAR_BASE = bool("active_pillar_base_enabled", true, "The active crystal's tower gets an obsidian base (Draconic Evolution's towers float), which can be used to hide from the laser. Removed at the end of the fight");
    public static final ModConfigSpec.BooleanValue DEATH_EXPLOSION = bool("death_explosion_enabled", true, "The Guardian explodes at the end of its death throes: leave the island center. Loot is never destroyed");
    public static final ModConfigSpec.DoubleValue DEATH_RADIUS = dbl("death_wave_radius_blocks", 55, 1, 200, "Deadly radius of the explosion (shown on the ground beforehand)");
    public static final ModConfigSpec.DoubleValue DEATH_DAMAGE_CENTER = dbl("death_explosion_center_damage_fireball_multiplier", 10, 0, 1000, "Damage at the center, as a multiple of a base fireball");
    public static final ModConfigSpec.DoubleValue DEATH_DAMAGE_EDGE = dbl("death_explosion_edge_damage_fireball_multiplier", 2, 0, 1000, "Damage at the edge of the radius, as a multiple of a base fireball");
    static { B.pop(); }

    // ---------- 4.8 Vol ----------
    static { B.translation(key("flight")).push("flight"); }
    public static final ModConfigSpec.BooleanValue CUT_FLIGHT = bool("cut_flight_during_added_attacks", true, "Disables flight during the added attacks");
    public static final ModConfigSpec.DoubleValue CUT_FLIGHT_WARNING = dbl("cut_flight_warning_seconds", 1, 0, 20, "Visual and sound warning before flight is cut, in seconds");
    public static final ModConfigSpec.BooleanValue FALL_PROTECTION = bool("fall_damage_protection", true, "No fall damage caused by the flight cut");
    public static final ModConfigSpec.DoubleValue FALL_PROTECTION_AFTER = dbl("fall_damage_protection_seconds_after_restore", 5, 0, 120, "Protection after flight comes back, in seconds");
    static { B.pop(); }

    // ---------- 4.9 Multijoueur ----------
    static { B.translation(key("multiplayer")).push("multiplayer"); }
    public static final ModConfigSpec.IntValue SCALE_MIN_PLAYERS = integer("scaling_min_players", 1, 1, 1000, "Number of players (or fewer) for which the \"..._min_players\" settings of this whole file apply");
    public static final ModConfigSpec.IntValue SCALE_MAX_PLAYERS = integer("scaling_max_players", 10, 2, 1000, "Number of players for which the \"..._max_players\" settings apply; in between, the value changes steadily");
    public static final ModConfigSpec.BooleanValue SCALE_BEYOND = bool("scaling_continues_beyond_max", true, "Beyond scaling_max_players, values keep changing at the same pace (false = they stop)");
    public static final Scaled BASE_ATTACK_GAP = scaled("base_attack_min_gap_seconds", 8, 1.5, 0, 600, "Minimum pause between two of Draconic Evolution's own attacks, in seconds. It attacks faster when hit hard: without a pause, a very well equipped player gets no rest (0 = Draconic Evolution's behavior)").rate();
    public static final ModConfigSpec.DoubleValue HIT_MIN = dbl("guardian_hit_min_damage", 0, 0, 1000000, "Minimum damage of a Guardian hit, base attacks included, before armor and shield (0 = no minimum)");
    public static final ModConfigSpec.DoubleValue HIT_MAX = dbl("guardian_hit_max_damage", 0, 0, 1000000, "Maximum damage of a Guardian hit, base attacks included, before armor and shield (0 = no maximum). Draconic Evolution's laser stays deadly if it hits all the way through");
    public static final ModConfigSpec.BooleanValue SCALING_ENABLED = bool("multiplayer_scaling_enabled", true, "Enables scaling with the number of players");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> HEALTH_BY_PLAYERS = intList("health_percent_by_players", List.of(100, 150, 200, 250), 1, 100000, "Guardian health for 1, 2, 3, 4 players, in percent");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> SHIELD_BY_PLAYERS = intList("shield_percent_by_players", List.of(100, 150, 200, 250), 1, 100000, "Guardian shield for 1, 2, 3, 4 players, in percent");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> DAMAGE_BY_PLAYERS = intList("damage_percent_by_players", List.of(100, 100, 100, 100), 0, 100000, "Guardian damage for 1, 2, 3, 4 players, in percent");
    public static final ModConfigSpec.DoubleValue HEALTH_EXTRA = dbl("health_percent_per_extra_player", 50, 0, 10000, "Health added per player beyond 4, in percent");
    public static final ModConfigSpec.DoubleValue SHIELD_EXTRA = dbl("shield_percent_per_extra_player", 50, 0, 10000, "Shield added per player beyond 4, in percent");
    public static final ModConfigSpec.DoubleValue DAMAGE_EXTRA = dbl("damage_percent_per_extra_player", 0, 0, 10000, "Damage added per player beyond 4, in percent");
    public static final ModConfigSpec.IntValue COUNT_RADIUS = integer("count_players_radius_blocks", -1, -1, 1000, "Radius in which players are counted (-1 = arena_radius_blocks)");
    static { B.pop(); }

    // ---------- 4.10 Butin (paramètres généraux ; le contenu est dans loot.json) ----------
    static { B.translation(key("loot")).push("loot"); }
    public static final ModConfigSpec.BooleanValue BONUS_LOOT = bool("bonus_loot_enabled", true, "Enables the bonus loot");
    public static final ModConfigSpec.BooleanValue KEEP_BASE_LOOT = bool("keep_base_loot", true, "Keeps the base drops");
    public static final ModConfigSpec.IntValue BONUS_ROLLS = integer("bonus_rolls_per_player", 1, 0, 64, "Rolls per participating player");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> DURATION_MEDIUM = intList("duration_medium_minutes_by_players", List.of(31, 27, 23, 20), 0, 100000, "Medium fight threshold for 1, 2, 3, 4 or more players, in minutes");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> DURATION_LONG = intList("duration_long_minutes_by_players", List.of(45, 40, 35, 30), 0, 100000, "Long fight threshold for 1, 2, 3, 4 or more players, in minutes");
    public static final ModConfigSpec.IntValue PITY_EPIC = integer("pity_epic_after_runs", 2, 0, 1000, "After this many wins in a row without Epic or better, the next one gives at least Epic (0 = never)");
    public static final ModConfigSpec.IntValue PITY_LEGENDARY = integer("pity_legendary_after_runs", 5, 0, 1000, "After this many wins in a row without Legendary, the next one gives Legendary (0 = never)");
    static { B.pop(); }

    // ---------- 4.11 Signes ----------
    static { B.translation(key("signs")).push("signs"); }
    public static final Sign BEACON_SIGN = sign("beacon", "minecraft:end_rod", "minecraft:block.beacon.activate");
    public static final Sign ACTIVE_CRYSTAL_SIGN = sign("active_crystal_marker", "minecraft:soul_fire_flame", "");
    public static final Sign ANCHOR_ZONE_SIGN = sign("anchor_zone", "minecraft:glow", "minecraft:block.beacon.power_select");
    public static final Sign ANCHOR_CHAINS_SIGN = sign("anchor_chains", "minecraft:electric_spark", "minecraft:block.chain.hit");
    public static final Sign TARGET_SIGN = sign("target_marker", "minecraft:angry_villager", "minecraft:block.note_block.bell");
    public static final Sign SHOCKWAVE_SIGN = sign("shockwave", "minecraft:explosion", "minecraft:entity.ender_dragon.growl");
    public static final Sign SHOCKWAVE_EDGE_SIGN = sign("shockwave_edge", "minecraft:soul_fire_flame", "minecraft:entity.generic.explode");
    public static final Sign TAIL_SIGN = sign("tail", "minecraft:smoke", "minecraft:entity.wither.shoot");
    public static final Sign BREATH_SIGN = sign("breath", "minecraft:dragon_breath", "minecraft:entity.ender_dragon.shoot");
    public static final Sign FLIGHT_CUT_SIGN = sign("flight_cut", "minecraft:cloud", "minecraft:block.respawn_anchor.deplete");
    public static final Sign METEOR_SIGN = sign("meteor", "minecraft:flame", "minecraft:entity.generic.explode");
    public static final Sign DIVE_SIGN = sign("dive", "minecraft:dragon_breath", "minecraft:entity.ender_dragon.growl");
    public static final Sign RIFT_SIGN = sign("rift", "minecraft:reverse_portal", "minecraft:block.respawn_anchor.charge");
    public static final Sign SWEEP_SIGN = sign("sweep", "minecraft:electric_spark", "minecraft:block.beacon.activate");
    public static final Sign LOCK_SIGN = sign("lock_laser", "minecraft:end_rod", "minecraft:entity.elder_guardian.curse");
    public static final Sign LOCK_FIRE_SIGN = sign("lock_laser_fire", "minecraft:flash", "minecraft:entity.warden.sonic_boom");
    public static final Sign ARCS_SIGN = sign("arcs", "minecraft:electric_spark", "minecraft:entity.lightning_bolt.impact");
    public static final Sign DEATH_SIGN = sign("death_warning", "minecraft:soul_fire_flame", "minecraft:block.bell.use");
    static { B.pop(); }

    public static final ModConfigSpec SPEC = B.build();

    /** Particule + son d'une mécanique. Son vide = aucun son. */
    public record Sign(String name, ModConfigSpec.ConfigValue<String> particle, ModConfigSpec.ConfigValue<String> sound,
                       String defaultParticle, String defaultSound) {}

    private Config() {}

    // ---------- Réglages qui dépendent du nombre de joueurs ----------

    /** Deux valeurs dans le fichier : à scaling_min_players et à scaling_max_players. */
    public static final class Scaled {
        private final ModConfigSpec.DoubleValue low, high;
        private final double min, max;
        private double limit = Double.POSITIVE_INFINITY;
        private boolean rate;

        private Scaled(ModConfigSpec.DoubleValue low, ModConfigSpec.DoubleValue high, double min, double max) {
            this.low = low;
            this.high = high;
            this.min = min;
            this.max = max;
        }

        /** Durée entre deux choses : c'est la fréquence qui évolue régulièrement, donc la durée ne tombe jamais à zéro. */
        private Scaled rate() {
            rate = true;
            return this;
        }

        /** Au-delà de scaling_max_players, ne dépasse pas cette valeur (sauf si le fichier demande déjà plus). */
        private Scaled limit(double value) {
            limit = value;
            return this;
        }

        public double at(int players) {
            int from = SCALE_MIN_PLAYERS.get(), to = Math.max(from + 1, SCALE_MAX_PLAYERS.get());
            double t = SCALING_ENABLED.get() ? Math.max(0, (players - from) / (double) (to - from)) : 0;
            if (!SCALE_BEYOND.get()) t = Math.min(1, t);
            double a = low.get(), b = high.get(), value;
            if (rate && a > 0 && b > 0) {
                double frequency = 1 / a + (1 / b - 1 / a) * t;
                value = frequency <= 0 ? max : 1 / frequency;
            } else {
                value = a + (b - a) * t;
            }
            if (t > 1 && b > a) value = Math.min(value, Math.max(b, limit));
            return Math.min(max, Math.max(min, value));
        }

        public int count(int players) {
            return (int) Math.round(at(players));
        }
    }

    private static Scaled scaled(String name, double atMin, double atMax, double min, double max, String comment) {
        return new Scaled(dbl(name + "_min_players", atMin, min, max, comment + "; at scaling_min_players players"),
                dbl(name + "_max_players", atMax, min, max, comment + "; at scaling_max_players players"), min, max);
    }

    /** Clé du nom affiché dans le menu de config ; l'explication est à la même clé avec « .tooltip ». */
    private static String key(String name) {
        return "betterchaosguardian.configuration." + name;
    }

    // ---------- Fabriques ----------
    private static ModConfigSpec.BooleanValue bool(String name, boolean def, String comment) {
        return B.comment(comment).translation(key(name)).define(name, def);
    }

    private static ModConfigSpec.IntValue integer(String name, int def, int min, int max, String comment) {
        return B.comment(comment).translation(key(name)).defineInRange(name, def, min, max);
    }

    private static ModConfigSpec.DoubleValue dbl(String name, double def, double min, double max, String comment) {
        return B.comment(comment).translation(key(name)).defineInRange(name, def, min, max);
    }

    private static ModConfigSpec.ConfigValue<List<? extends Integer>> intList(String name, List<Integer> def, int min, int max, String comment) {
        return B.comment(comment + " (whole numbers from " + min + " to " + max + ")").translation(key(name))
                .defineListAllowEmpty(name, def, () -> min, o -> o instanceof Integer i && i >= min && i <= max);
    }

    private static Sign sign(String name, String particle, String sound) {
        B.translation(key(name)).push(name);
        ModConfigSpec.ConfigValue<String> p = B.comment("Particle for \"" + name + "\" (vanilla identifier)").translation(key("particle")).define("particle", particle);
        ModConfigSpec.ConfigValue<String> s = B.comment("Sound for \"" + name + "\" (vanilla identifier, empty = none)").translation(key("sound")).define("sound", sound);
        B.pop();
        return new Sign(name, p, s, particle, sound);
    }

    // ---------- Lecture des listes avec contrôle de longueur ----------

    /** Valeur pour un nombre de joueurs (1, 2, 3, 4+) ; liste invalide = valeur par défaut. */
    public static int byPlayers(ModConfigSpec.ConfigValue<List<? extends Integer>> list, int players) {
        List<? extends Integer> values = checkedList(list, 4);
        int index = Math.max(1, players);
        return values.get(Math.min(index, values.size()) - 1);
    }

    /** Pourcentage pour un nombre de joueurs, avec ajout par joueur au-delà de 4. */
    public static double percentByPlayers(ModConfigSpec.ConfigValue<List<? extends Integer>> list, ModConfigSpec.DoubleValue extra, int players) {
        double base = byPlayers(list, players);
        if (players > 4) base += extra.get() * (players - 4);
        return base;
    }

    public static List<? extends Integer> checkedList(ModConfigSpec.ConfigValue<List<? extends Integer>> list, int expectedSize) {
        List<? extends Integer> values = list.get();
        if (values == null || values.isEmpty() || (expectedSize > 0 && values.size() != expectedSize)) {
            Warnings.once("list:" + list.getPath(), "Liste « " + String.join(".", list.getPath()) + " » invalide (taille attendue " + expectedSize + ") : valeur par défaut utilisée");
            return list.getDefault();
        }
        return values;
    }

    /** Seuils et pourcentages multi-étapes, toujours de même longueur. */
    public static List<int[]> multistagePairs() {
        List<? extends Integer> triggers = MULTISTAGE_TRIGGERS.get();
        List<? extends Integer> extra = MULTISTAGE_EXTRA.get();
        if (triggers.size() != extra.size()) {
            Warnings.once("multistage", "multistage_trigger_crystals_destroyed et multistage_extra_fireballs_percent n'ont pas la même longueur : valeurs par défaut utilisées");
            triggers = MULTISTAGE_TRIGGERS.getDefault();
            extra = MULTISTAGE_EXTRA.getDefault();
        }
        List<int[]> pairs = new ArrayList<>();
        for (int i = 0; i < triggers.size(); i++) pairs.add(new int[]{triggers.get(i), extra.get(i)});
        return pairs;
    }

    public static int anchorsRequired(int players) {
        int required = byPlayers(ANCHORS_REQUIRED, players);
        if (required > ANCHORS_TOTAL.get()) {
            Warnings.once("anchors", "anchors_required_by_players dépasse anchors_total : limité à anchors_total");
            required = ANCHORS_TOTAL.get();
        }
        return required;
    }

    public static boolean on() {
        return ENABLED.get() && ChaosRework.hooksOk;
    }
}
