package com.chaosrework;

import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Tous les réglages de l'addon (fichier config/chaosrework-common.toml).
 * Chaque valeur a un commentaire, une valeur par défaut et des bornes.
 * NeoForge remplace automatiquement une valeur hors bornes par la valeur par défaut (avec un avertissement).
 */
public final class Config {
    public enum Selection { random, sequential }

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    // ---------- 4.1 Général ----------
    static { B.push("general"); }
    public static final ModConfigSpec.BooleanValue ENABLED = bool("enabled", true, "Active tout l'addon ; faux = comportement de base de DE");
    public static final ModConfigSpec.BooleanValue LOG_PHASE_DURATIONS = bool("log_phase_durations", true, "Écrit dans les logs la durée de chaque phase");
    public static final ModConfigSpec.IntValue ARENA_RADIUS = integer("arena_radius_blocks", -1, -1, 1000, "Rayon de l'île (-1 = taille de l'île lue dans la config de DE)");
    public static final ModConfigSpec.DoubleValue PARTICIPANT_MIN_DAMAGE = dbl("participant_min_damage_percent", 2, 0, 100, "Part minimale de la vie (bouclier compris) infligée pour être participant");
    public static final ModConfigSpec.BooleanValue PARTICIPANT_BEACON_ANCHOR = bool("participant_counts_beacon_anchor", true, "Charger une balise ou une ancre compte aussi comme participation");
    public static final ModConfigSpec.IntValue COMMAND_PERMISSION = integer("command_permission_level", 2, 0, 4, "Niveau de permission requis pour /chaosrework");
    public static final ModConfigSpec.BooleanValue PARTICLES_LONG_DISTANCE = bool("particles_force_long_distance", true, "Particules visibles de loin");
    public static final ModConfigSpec.BooleanValue CHARGE_BOSSBAR = bool("charge_bossbar_enabled", false, "Barre de boss pendant la charge d'une balise ou d'une ancre");
    public static final ModConfigSpec.BooleanValue FIX_CHARGE_BUG = bool("fix_base_charge_bug", true, "Corrige le bug de DE qui annule toujours la charge au corps à corps");
    public static final ModConfigSpec.BooleanValue BOSSBAR_PHASE = bool("bossbar_phase_indicator", true, "Affiche la phase du combat dans le nom de la barre de boss");
    public static final ModConfigSpec.BooleanValue SEAL_ENABLED = bool("chaos_seal_enabled", true, "Le Sceau du Chaos peut ré-invoquer le Gardien d'une île vaincue (recettes : datapack data/chaosrework/recipe)");
    public static final ModConfigSpec.BooleanValue SEAL_CONSUMED = bool("chaos_seal_consumed", true, "Le Sceau du Chaos est consommé à l'utilisation");
    static { B.pop(); }

    // ---------- 4.2 Phase cristaux ----------
    static { B.push("crystals"); }
    public static final ModConfigSpec.IntValue CRYSTAL_COUNT = integer("crystal_count", -1, -1, 64, "Nombre de cristaux (-1 = lu dans DE : 14)");
    public static final ModConfigSpec.BooleanValue ACTIVE_CRYSTAL_ONLY = bool("active_crystal_only", true, "Seul le cristal actif peut voir son lien coupé (laser et dégâts chaotiques)");
    public static final ModConfigSpec.EnumValue<Selection> ACTIVE_CRYSTAL_SELECTION = B.comment("Choix du cristal actif : random ou sequential").defineEnum("active_crystal_selection", Selection.random);
    public static final ModConfigSpec.IntValue SECOND_HALF_STARTS_AT = integer("second_half_starts_at_crystal", 8, 1, 64, "Numéro du premier cristal dont la balise est en terrain découvert");
    public static final ModConfigSpec.DoubleValue NEXT_CRYSTAL_DELAY = dbl("next_crystal_delay_seconds", 5, 0, 600, "Délai avant le choix du cristal actif suivant");
    public static final ModConfigSpec.DoubleValue SHIELD_WINDOW = dbl("shield_window_seconds", 0, 0, 600, "Durée de la fenêtre de destruction (0 = valeur de DE)");
    public static final ModConfigSpec.DoubleValue SPONTANEOUS_LASER_MULT = dbl("spontaneous_laser_frequency_multiplier", 1.0, 0, 100, "Multiplie la fréquence des lasers spontanés de base");
    public static final ModConfigSpec.DoubleValue LASER_CHARGE_MULT = dbl("laser_charge_time_multiplier", 1.0, 0.1, 20, "Multiplie la charge du laser déclenché par une balise de seconde moitié");
    public static final ModConfigSpec.DoubleValue ACTIVE_PILLAR_HIT_RADIUS = dbl("active_pillar_hit_radius_blocks", 6, 1, 30, "Distance horizontale au pilier actif où un tir de laser bloqué compte comme touché");
    public static final ModConfigSpec.BooleanValue WAVE_DURING_BEACON = bool("wave_during_beacon_charge", true, "Vague de Withers pendant la charge de balise (seconde moitié)");
    public static final ModConfigSpec.IntValue SECOND_HALF_WITHERS = integer("second_half_wither_count", 2, 0, 20, "Guardian Withers invoqués à chaque charge de balise (seconde moitié)");
    public static final ModConfigSpec.IntValue MAX_ALIVE_WITHERS = integer("max_alive_withers", 4, 0, 50, "Maximum de Guardian Withers de l'addon en vie en même temps");
    static { B.pop(); }

    // ---------- 4.3 Balises ----------
    static { B.push("beacons"); }
    public static final ModConfigSpec.BooleanValue BEACONS_ENABLED = bool("beacons_enabled", true, "Active les balises");
    public static final ModConfigSpec.DoubleValue BEACON_RADIUS = dbl("beacon_radius_blocks", 3, 0.5, 20, "Rayon de la zone");
    public static final ModConfigSpec.DoubleValue BEACON_CHARGE = dbl("beacon_charge_seconds", 5, 0, 120, "Temps à passer dedans pour la charger");
    public static final ModConfigSpec.DoubleValue BEACON_MIN_CHARGE = dbl("beacon_min_charge_seconds", 3, 0, 120, "Temps minimal avec plusieurs joueurs");
    public static final ModConfigSpec.DoubleValue BEACON_REDUCTION = dbl("beacon_reduction_per_extra_player_seconds", 1, 0, 60, "Temps retiré par joueur supplémentaire dedans");
    public static final ModConfigSpec.DoubleValue BEACON_DECAY = dbl("beacon_charge_decay_per_second", 1, 0, 60, "Vitesse à laquelle la charge redescend si on sort");
    public static final ModConfigSpec.DoubleValue BEACON_COOLDOWN = dbl("beacon_cooldown_seconds", 30, 0, 600, "Recharge si le cristal n'est pas détruit");
    public static final ModConfigSpec.DoubleValue FIRST_HALF_DISTANCE = dbl("first_half_beacon_distance_from_pillar_blocks", 2, 0, 30, "Distance au pied du pilier, côté opposé au centre");
    public static final ModConfigSpec.DoubleValue FAR_MIN = dbl("far_beacon_min_distance_blocks", 15, 1, 100, "Distance minimale au pilier actif (seconde moitié)");
    public static final ModConfigSpec.DoubleValue FAR_MAX = dbl("far_beacon_max_distance_blocks", 25, 1, 100, "Distance maximale au pilier actif (seconde moitié)");
    static { B.pop(); }

    // ---------- 4.4 Attaque multi-étapes ----------
    static { B.push("multistage"); }
    public static final ModConfigSpec.BooleanValue MULTISTAGE_ENABLED = bool("multistage_enabled", true, "Déclenchement par seuils de cristaux (faux = déclenchement de base)");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> MULTISTAGE_TRIGGERS = intList("multistage_trigger_crystals_destroyed", List.of(5, 10, 14), 0, 64, "Nombre de cristaux détruits qui la déclenchent");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> MULTISTAGE_EXTRA = intList("multistage_extra_fireballs_percent", List.of(0, 20, 40), 0, 1000, "Boules de feu en plus pour chaque déclenchement (même longueur que la liste précédente)");
    static { B.pop(); }

    // ---------- 4.5 Ancres ----------
    static { B.push("anchors"); }
    public static final ModConfigSpec.BooleanValue ANCHORS_ENABLED = bool("anchors_enabled", true, "Active les ancres");
    public static final ModConfigSpec.IntValue ANCHORS_TOTAL = integer("anchors_total", 6, 1, 32, "Nombre d'ancres au sol");
    public static final ModConfigSpec.DoubleValue ANCHOR_RING_RADIUS = dbl("anchor_ring_radius_blocks", 35, 5, 200, "Distance des ancres au centre de l'île");
    public static final ModConfigSpec.DoubleValue ANCHOR_RADIUS = dbl("anchor_radius_blocks", 3, 0.5, 20, "Rayon de chaque ancre");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> ANCHORS_REQUIRED = intList("anchors_required_by_players", List.of(2, 3, 4, 5), 1, 32, "Ancres à charger pour 1, 2, 3, 4 joueurs et plus");
    public static final ModConfigSpec.DoubleValue ANCHOR_CHARGE = dbl("anchor_charge_seconds", 5, 0, 120, "Temps pour charger une ancre");
    public static final ModConfigSpec.DoubleValue ANCHOR_DECAY = dbl("anchor_charge_decay_per_second", 0.5, 0, 60, "Vitesse à laquelle la charge redescend si on sort");
    public static final ModConfigSpec.DoubleValue ANCHOR_DURATION = dbl("anchor_duration_seconds", 20, 1, 600, "Durée du rabaissement");
    public static final ModConfigSpec.DoubleValue ANCHOR_PIN = dbl("anchor_chain_pin_seconds", 5, 0, 60, "Une fois arrivé en bas, les chaînes le bloquent ce temps-là : il ne bouge plus et n'attaque pas (compris dans la durée du rabaissement)");
    public static final ModConfigSpec.DoubleValue ANCHOR_COOLDOWN = dbl("anchor_cooldown_seconds", 45, 0, 600, "Recharge des ancres");
    public static final ModConfigSpec.DoubleValue ANCHOR_ALTITUDE = dbl("anchor_perch_altitude_blocks", 3.5, 0, 100, "Distance entre le bas de sa hitbox et le sol pendant le rabaissement");
    public static final ModConfigSpec.DoubleValue ANCHOR_MIN_SAFE = dbl("anchor_min_safe_altitude_blocks", 2, 0, 100, "Distance minimale au sol ou au cristal du chaos");
    public static final ModConfigSpec.BooleanValue ANCHOR_KEEPS_VULNERABLE = bool("anchor_keeps_vulnerable", true, "Le Gardien reste vulnérable pendant le rabaissement");
    public static final ModConfigSpec.BooleanValue ANCHOR_ADVANCED_ATTACKS = bool("anchor_allows_advanced_attacks", true, "Il garde ses attaques avancées (laser, bombardement aérien) pendant le rabaissement");
    public static final ModConfigSpec.DoubleValue ANCHOR_BASE_ATTACK_CHANCE = dbl("anchor_base_attack_chance_percent", 35, 0, 100, "Chance qu'un créneau d'attaque du rabaissement soit une attaque de base");
    static { B.pop(); }

    // ---------- 4.6 Étourdissement et cible ----------
    static { B.push("stun_target"); }
    public static final ModConfigSpec.BooleanValue STUN_ENABLED = bool("stun_enabled", true, "Active l'étourdissement");
    public static final ModConfigSpec.DoubleValue STUN_DURATION = dbl("stun_after_missed_charge_seconds", 8, 0, 120, "Durée après une charge au corps à corps ratée");
    public static final ModConfigSpec.DoubleValue STUN_DAMAGE_BONUS = dbl("stun_damage_bonus_percent", 50, 0, 1000, "Dégâts supplémentaires subis pendant ce temps");
    public static final ModConfigSpec.BooleanValue TARGET_SWITCH_ENABLED = bool("target_switch_enabled", true, "Active le changement de cible");
    public static final ModConfigSpec.DoubleValue TARGET_SWITCH = dbl("target_switch_seconds", 15, 1, 600, "Intervalle de changement de cible");
    public static final ModConfigSpec.BooleanValue TARGET_NEVER_SAME = bool("target_never_same_twice", true, "Jamais deux fois de suite le même joueur s'il y en a plusieurs");
    static { B.pop(); }

    // ---------- 4.7 Attaques ajoutées ----------
    static { B.push("ground_attacks"); }
    public static final ModConfigSpec.BooleanValue GROUND_ATTACKS = bool("ground_attacks_enabled", true, "Active les attaques ajoutées du Gardien rabaissé");
    public static final ModConfigSpec.DoubleValue GROUND_GAP = dbl("ground_attack_min_gap_seconds", 3, 0, 120, "Écart minimal entre deux attaques");
    public static final ModConfigSpec.BooleanValue SHOCKWAVE = bool("shockwave_enabled", true, "Onde de choc");
    public static final ModConfigSpec.DoubleValue SHOCKWAVE_TELEGRAPH = dbl("shockwave_telegraph_seconds", 1.5, 0, 20, "Signal avant l'onde (un anneau se resserre vers le Gardien)");
    public static final ModConfigSpec.ConfigValue<String> SHOCKWAVE_WARNING_TEXT = B.comment("Message affiché au-dessus de la barre d'action pendant le signal de l'onde (vide = aucun)").define("shockwave_warning_text", "Onde de choc : saute !");
    public static final ModConfigSpec.DoubleValue SHOCKWAVE_SPEED = dbl("shockwave_ring_speed_blocks_per_second", 8, 0.5, 100, "Vitesse de l'anneau");
    public static final ModConfigSpec.DoubleValue SHOCKWAVE_MAX_RADIUS = dbl("shockwave_max_radius_blocks", 20, 1, 200, "Rayon maximal");
    public static final ModConfigSpec.DoubleValue SHOCKWAVE_WIDTH = dbl("shockwave_ring_width_blocks", 1.0, 0.1, 20, "Épaisseur de l'anneau (zone touchée au passage)");
    public static final ModConfigSpec.DoubleValue SHOCKWAVE_DAMAGE = dbl("shockwave_damage_fireball_multiplier", 1.0, 0, 100, "Dégâts, en multiple d'une boule de feu de base");
    public static final ModConfigSpec.BooleanValue TAIL = bool("tail_enabled", true, "Balayage de queue");
    public static final ModConfigSpec.DoubleValue TAIL_TELEGRAPH = dbl("tail_telegraph_seconds", 1, 0, 20, "Signal avant le coup");
    public static final ModConfigSpec.DoubleValue TAIL_RANGE = dbl("tail_range_blocks", 8, 1, 100, "Portée");
    public static final ModConfigSpec.DoubleValue TAIL_KNOCKBACK = dbl("tail_knockback_strength", 1.5, 0, 20, "Force de répulsion");
    public static final ModConfigSpec.DoubleValue TAIL_DAMAGE = dbl("tail_damage_fireball_multiplier", 0.8, 0, 100, "Dégâts, en multiple d'une boule de feu de base");
    public static final ModConfigSpec.BooleanValue BREATH = bool("breath_enabled", true, "Souffle");
    public static final ModConfigSpec.DoubleValue BREATH_TELEGRAPH = dbl("breath_telegraph_seconds", 1.5, 0, 20, "Signal avant le souffle");
    public static final ModConfigSpec.DoubleValue BREATH_CONE = dbl("breath_cone_degrees", 90, 1, 360, "Angle du cône");
    public static final ModConfigSpec.DoubleValue BREATH_RANGE = dbl("breath_range_blocks", 16, 1, 100, "Portée");
    public static final ModConfigSpec.DoubleValue BREATH_DURATION = dbl("breath_duration_seconds", 2, 0.1, 60, "Durée");
    public static final ModConfigSpec.DoubleValue BREATH_DAMAGE = dbl("breath_damage_fireball_multiplier", 1.0, 0, 100, "Dégâts totaux, en multiple d'une boule de feu de base");
    static { B.pop(); }

    // ---------- 4.8 Vol ----------
    static { B.push("flight"); }
    public static final ModConfigSpec.BooleanValue CUT_FLIGHT = bool("cut_flight_during_added_attacks", true, "Coupe le vol pendant les attaques ajoutées");
    public static final ModConfigSpec.DoubleValue CUT_FLIGHT_WARNING = dbl("cut_flight_warning_seconds", 1, 0, 20, "Signal visuel et sonore avant la coupure");
    public static final ModConfigSpec.BooleanValue FALL_PROTECTION = bool("fall_damage_protection", true, "Pas de dégâts de chute dus à la coupure");
    public static final ModConfigSpec.DoubleValue FALL_PROTECTION_AFTER = dbl("fall_damage_protection_seconds_after_restore", 5, 0, 120, "Protection après le retour du vol");
    static { B.pop(); }

    // ---------- 4.9 Multijoueur ----------
    static { B.push("multiplayer"); }
    public static final ModConfigSpec.BooleanValue SCALING_ENABLED = bool("multiplayer_scaling_enabled", true, "Active l'adaptation au nombre de joueurs");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> HEALTH_BY_PLAYERS = intList("health_percent_by_players", List.of(100, 150, 200, 250), 1, 100000, "Vie du Gardien pour 1, 2, 3, 4 joueurs");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> SHIELD_BY_PLAYERS = intList("shield_percent_by_players", List.of(100, 150, 200, 250), 1, 100000, "Bouclier du Gardien pour 1, 2, 3, 4 joueurs");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> DAMAGE_BY_PLAYERS = intList("damage_percent_by_players", List.of(100, 100, 100, 100), 0, 100000, "Dégâts du Gardien pour 1, 2, 3, 4 joueurs");
    public static final ModConfigSpec.DoubleValue HEALTH_EXTRA = dbl("health_percent_per_extra_player", 50, 0, 10000, "Vie ajoutée par joueur au-delà de 4");
    public static final ModConfigSpec.DoubleValue SHIELD_EXTRA = dbl("shield_percent_per_extra_player", 50, 0, 10000, "Bouclier ajouté par joueur au-delà de 4");
    public static final ModConfigSpec.DoubleValue DAMAGE_EXTRA = dbl("damage_percent_per_extra_player", 0, 0, 10000, "Dégâts ajoutés par joueur au-delà de 4");
    public static final ModConfigSpec.IntValue COUNT_RADIUS = integer("count_players_radius_blocks", -1, -1, 1000, "Rayon de comptage des joueurs (-1 = arena_radius_blocks)");
    static { B.pop(); }

    // ---------- 4.10 Butin (paramètres généraux ; le contenu est dans loot.json) ----------
    static { B.push("loot"); }
    public static final ModConfigSpec.BooleanValue BONUS_LOOT = bool("bonus_loot_enabled", true, "Active le butin bonus");
    public static final ModConfigSpec.BooleanValue KEEP_BASE_LOOT = bool("keep_base_loot", true, "Garde les drops de base");
    public static final ModConfigSpec.IntValue BONUS_ROLLS = integer("bonus_rolls_per_player", 1, 0, 64, "Tirages par joueur participant");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> DURATION_MEDIUM = intList("duration_medium_minutes_by_players", List.of(31, 27, 23, 20), 0, 100000, "Seuil combat moyen (min) pour 1, 2, 3, 4 joueurs et plus");
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> DURATION_LONG = intList("duration_long_minutes_by_players", List.of(45, 40, 35, 30), 0, 100000, "Seuil combat long (min) pour 1, 2, 3, 4 joueurs et plus");
    public static final ModConfigSpec.IntValue PITY_EPIC = integer("pity_epic_after_runs", 2, 0, 1000, "Après ce nombre de victoires d'affilée sans Epic ou mieux, la suivante donne au moins Epic (0 = jamais)");
    public static final ModConfigSpec.IntValue PITY_LEGENDARY = integer("pity_legendary_after_runs", 5, 0, 1000, "Après ce nombre de victoires d'affilée sans Legendary, la suivante donne Legendary (0 = jamais)");
    static { B.pop(); }

    // ---------- 4.11 Signes ----------
    static { B.push("signs"); }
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
    static { B.pop(); }

    public static final ModConfigSpec SPEC = B.build();

    /** Particule + son d'une mécanique. Son vide = aucun son. */
    public record Sign(String name, ModConfigSpec.ConfigValue<String> particle, ModConfigSpec.ConfigValue<String> sound,
                       String defaultParticle, String defaultSound) {}

    private Config() {}

    // ---------- Fabriques ----------
    private static ModConfigSpec.BooleanValue bool(String name, boolean def, String comment) {
        return B.comment(comment).define(name, def);
    }

    private static ModConfigSpec.IntValue integer(String name, int def, int min, int max, String comment) {
        return B.comment(comment).defineInRange(name, def, min, max);
    }

    private static ModConfigSpec.DoubleValue dbl(String name, double def, double min, double max, String comment) {
        return B.comment(comment).defineInRange(name, def, min, max);
    }

    private static ModConfigSpec.ConfigValue<List<? extends Integer>> intList(String name, List<Integer> def, int min, int max, String comment) {
        return B.comment(comment + " (entiers entre " + min + " et " + max + ")")
                .defineListAllowEmpty(name, def, () -> min, o -> o instanceof Integer i && i >= min && i <= max);
    }

    private static Sign sign(String name, String particle, String sound) {
        B.push(name);
        ModConfigSpec.ConfigValue<String> p = B.comment("Particule de « " + name + " » (identifiant vanilla)").define("particle", particle);
        ModConfigSpec.ConfigValue<String> s = B.comment("Son de « " + name + " » (identifiant vanilla, vide = aucun)").define("sound", sound);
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
