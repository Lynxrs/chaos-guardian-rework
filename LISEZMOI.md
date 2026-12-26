# Better Chaos Guardian — addon pour Draconic Evolution

Addon NeoForge 1.21.1 qui refait le combat contre le Chaos Guardian de Draconic Evolution (DE), sans toucher au jar de DE.
Addon non officiel : Draconic Evolution est l'œuvre de brandon3055, ce projet n'y est pas affilié.

*English version: [README.md](README.md).*
Dépendance unique : Draconic Evolution (et donc Brandon's Core et CodeChicken Lib, déjà requis par DE).

## Contenu du dépôt

| Élément | Contenu |
|---|---|
| `addon/` | Le code source (projet Gradle) |
| `.github/workflows/` | La compilation automatique par GitHub Actions |
| `README.md`, `LISEZMOI.md` | La documentation, en anglais et en français |

## Installer et tester en solo

1. Copier `better-chaos-guardian-1.0.0.jar` (voir « Obtenir le jar avec GitHub Actions ») dans le dossier `mods` de l'instance, à côté de Draconic Evolution.
2. Lancer le jeu, créer ou ouvrir un monde solo.
3. Dans `logs/latest.log`, vérifier la ligne : `Accroches dans Draconic Evolution en place, addon actif`.
4. Aller sur une île du chaos dans l'End (ou en créer une avec les commandes de DE), en survie, et commencer le combat.
5. Commandes (op) :
   - `/bcg status` : état du combat (phase, cristal actif, balise, ancres, cible, chrono)
   - `/bcg test <laser|beacon|anchor|multistage|stun|target|shockwave|tail|breath|flight_cut|meteors|dive|rift|sweep|withers|lock_laser|arcs|nova|volley|loot>` : lance une mécanique seule
   - `/bcg players <n>` : règle les attaques comme pour n joueurs, pour essayer seul (0 = vrai nombre)
   - `/bcg respawn` : fait réapparaître le Gardien de l'île la plus proche s'il a été vaincu (piliers, cristaux puis Gardien ; à lancer depuis l'End, près de l'île)
   - `/bcg reset` : arrête les mécaniques de l'addon, le Gardien reprend son comportement de base
   - `/bcg reload` : recharge `loot.json` (le TOML est relu automatiquement à chaque enregistrement)

Depuis la 0.2.0, l'addon ajoute des objets : il doit être installé sur le serveur **et** chez chaque joueur (même version).

## Sceau du Chaos (ré-invoquer le Gardien en survie)

Clic droit avec le Sceau du Chaos dans l'End, à moins de 250 blocs d'une île dont le Gardien a été vaincu : piliers, cristaux puis Gardien réapparaissent.
Le Sceau se fabrique avec ses trois composants. Recettes par défaut (modifiables par datapack ou KubeJS : `data/betterchaosguardian/recipe/`) :

| Objet | Recette (table de craft) |
|---|---|
| Cœur fêlé | Dragon Heart au centre, 4 Medium Chaos Fragments en croix, 4 lingots de draconium éveillé dans les coins |
| Éclat d'invocation | Chaos Shard au centre, 4 Large Chaos Fragments en croix |
| Œil du Gardien | Œil de l'Ender au centre, 4 Large Chaos Fragments en croix, 4 pépites de draconium éveillé dans les coins |
| Sceau du Chaos | Cœur fêlé en haut, Éclat à gauche, Awakened Core au centre, Œil à droite, lingot de draconium éveillé en bas |

Réglages : `chaos_seal_enabled`, `chaos_seal_consumed`. La barre de boss affiche aussi la phase du combat (`bossbar_phase_indicator`).

## Temple du Chaos

Tout est dans le même mod (ID unique : `betterchaosguardian`, code dans `addon/src/main/java/fr/chaostemple/`). Enlever tout ancien jar `chaosrework` ou `chaostemple` du dossier `mods`.

- **Apparence** : Gardien remodelé et animé, avec ses propres zones de coups, ses postures et ses cris. Les Guardian Withers sont remplacés par un mob à part, les **Drakelins**.
- **Bois de draconium** : set complet tiré des arbres de l'île (bûches, planches, escalier, dalle, barrière, portillon, porte, trappe, bouton, plaque, panneaux). Comme les bois du Nether, il ne brûle pas et n'a pas de bateau.
- **Arène** : les îles du chaos sont générées en temple en ruine (blocs, liquides du chaos, îlots, coffres). Sur une île déjà générée : `/bcg rebuild`. La commande repeint l'île : copier le monde avant.
- **Apparitions** (`awakening_enabled`) : il sort de l'œil de la cour, naît des cristaux, brise le ciel, ou dort après une fuite.
- **Ruée et bond** (`rush_*`, `pounce_*`) : au sol, il marche vers sa cible, charge plusieurs fois de suite, peut attraper un joueur, et bondit sur ceux qui volent.
- **Charge en vol** (`aerial_charge_enabled`) : elle vise aussi les joueurs en l'air, avec le temps d'esquiver.
- **Fuite** (`flee_*`) : si tous les joueurs partent, le Gardien s'endort et le combat recommence.

Commandes : `/bcg help` (liste à cliquer), `/bcg phase <cristaux|vol|sol|mort>`, `/bcg abris [nombre|enlever]`.

## Phase des cristaux

Entre deux attaques de DE, un événement se produit régulièrement (toutes les 14 à 24 s en solo, de plus en plus souvent à plusieurs ; section `crystal_events`, mêmes règles de tirage que ci-dessous) :

| Événement | Déroulement | Réglages |
|---|---|---|
| Réseau du Chaos | Des murs d'énergie s'allument entre des piliers, puis brûlent ceux qui les touchent pendant 8 s | `arcs_*` |
| Surcharge | Des cristaux se chargent, puis envoient chacun une onde à sauter | `nova_*` |
| Laser verrouillé | Le rayon de visée suit un joueur, devient rouge et se fige, puis tire 0,8 s après : faire un pas de côté ou s'abriter. Le Gardien continue à voler | `lock_laser_*` |
| Pluie, faille | Voir la phase finale | `crystal_meteor_weight`, `crystal_rift_weight` |

Une fois un cristal détruit, la balise suivante apparaît après 12 s (`next_crystal_delay_seconds`).

Les tours de DE flottent et leur bas est plein de trous. Quand un cristal devient actif, sa tour reçoit donc un pied en obsidienne qui arrête le laser (`active_pillar_base_enabled`, retiré à la fin du combat), et la balise se pose à plat juste derrière.

## Terrain (section `terrain`)

- **Abris** : 6 ruines du temple sortent du sol au début du combat et disparaissent à la fin (`ruins_count`).
- **Explosion finale** : pendant l'agonie du Gardien, un cercle rouge, un titre et un compte à rebours disent de quitter le centre. L'explosion ne blesse que les joueurs, jamais les objets (`death_explosion_*`).
- **Arène abîmée** : le Gardien casse ruines, petits décors et blocs posés par les joueurs (`guardian_breaks_blocks`). L'arène est réparée quand il réapparaît.

## Rabaissement

Le Gardien est tiré en ligne droite à son point bas, y reste enchaîné 5 s, puis se bat sur place pendant le reste des 25 s : onde de choc, queue, souffle, salve de boules de feu, laser verrouillé, et parfois le laser ou le bombardement de DE.

## Effets visibles

Les zones, anneaux et faisceaux sont dessinés par l'addon en plus des particules : ils se voient de loin, avec ou sans shaders (`bright_effects_enabled`).

## Attaques de la phase finale

Quand le Gardien vole librement, l'addon ajoute ses attaques entre celles de DE (tirage au poids, jamais deux fois de suite la même) :

| Attaque | Déroulement | Réglages |
|---|---|---|
| Pluie du Chaos | Des cercles apparaissent sur les joueurs, des météores y tombent 1,5 s après | `meteor_*` |
| Piqué | Il monte, marque un point, s'y écrase et une onde de choc en part | `dive_*` |
| Faille gravitationnelle | Un vortex attire les joueurs pendant 5 s puis explose | `rift_*` |
| Faux du Chaos (balayage) | Des rayons tranchent des arcs marqués, dans un sens puis dans l'autre : sortir des arcs | `sweep_*` |
| Laser verrouillé | Voir la phase des cristaux | `lock_laser_*` |
| Escouade de Drakelins | Un Drakelin en solo, davantage à plusieurs | `wither_squad_*` |

Section `final_attacks` de la config. Un poids à 0 désactive l'attaque ; `final_attack_shortest_gap_seconds_*` et `final_attack_longest_gap_seconds_*` règlent la fréquence.

L'attaque multi-étapes invoque 3 à 4 Withers au lieu de 8 à 13 (`multistage_wither_count_min` / `max`), sans renforts pendant les tirs (`multistage_wither_reinforcements`).
Les balises de seconde moitié en invoquent 1 (`second_half_wither_count`).
Un fichier de config créé avant une mise à jour garde ses anciennes valeurs : pour profiter des nouveaux réglages par défaut, supprimer la ligne concernée (ou le fichier) et relancer.

## Réglages selon le nombre de joueurs

Chaque réglage qui finit par `_min_players` a un jumeau `_max_players` : le premier s'applique à 1 joueur, le second à 10, et la valeur évolue régulièrement entre les deux.
Ces deux nombres se changent dans la section `multiplayer` (`scaling_min_players`, `scaling_max_players`).
Au-delà de 10 joueurs, tout continue d'augmenter au même rythme, sans limite de nombre d'attaques (`scaling_continues_beyond_max = false` pour s'arrêter là).
Le nombre de joueurs est recompté en permanence ; créatif et spectateur ne comptent pas.

| Réglage | 1 joueur | 10 joueurs |
|---|---|---|
| Attente entre deux attaques de la phase finale | 12 à 20 s | 2,5 à 6 s |
| Attaques ajoutées en même temps (`final_simultaneous_attacks`) | 1 | 4 |
| Pause entre deux attaques de base de DE (`base_attack_min_gap_seconds`) | 8 s | 1,5 s |
| Failles ouvertes en même temps (`rift_count`) | 1 | 4 |
| Rayon et force de la faille (`rift_blast_radius_blocks`, `rift_pull_strength`) | 5 blocs, 0,08 | 11 blocs, 0,16 |
| Joueurs visés par le laser verrouillé (`lock_laser_targets`) | 1 | 4 |

Fonctionnent de la même façon : tous les dégâts des attaques ajoutées, les tailles des météores et du piqué, les rayons du balayage, les murs, les surcharges et les Withers.
`guardian_hit_min_damage` et `guardian_hit_max_damage` bornent en plus chaque coup du Gardien, attaques de DE comprises (0 = pas de limite).

DE attaque plus vite quand on le frappe fort : la pause minimale évite qu'un joueur très équipé n'ait aucun répit.

Pour essayer seul les réglages à plusieurs : `/bcg players 10`, puis `/bcg players 0` pour revenir au vrai nombre.

## Modifier les réglages

- Fichier : `config/betterchaosguardian-common.toml` (créé au premier lancement), un paramètre par ligne, avec commentaire et bornes.
  Une valeur hors bornes est remplacée par la valeur par défaut avec un avertissement dans les logs.
- Langues : objets, alertes, commandes et menu de config sont en français et en anglais, selon la langue du jeu de chaque joueur.
  Les commentaires du fichier sont en anglais. `shockwave_warning_text = "auto"` affiche l'alerte de l'onde dans la langue du joueur ; un autre texte est affiché tel quel.
- En jeu : menu Mods → Better Chaos Guardian → **Config** (écran de configuration intégré à NeoForge).
  Le mod **Configured** (MrCrayfish) affiche aussi ce fichier automatiquement s'il est installé.
- Butin : `config/betterchaosguardian/loot.json` (objets garantis à chaque participant, chances, objets, quantités, réserves « random_chaotic_gear » et « chaotic_module »).
- Pour distribuer vos réglages avec un modpack : si le pack contient **Configured Defaults**, placez vos fichiers dans
  `configureddefaults/config/betterchaosguardian-common.toml` et `configureddefaults/config/betterchaosguardian/loot.json`.
  Ils seront copiés dans `config/` chez chaque joueur qui ne les a pas encore.

## Dépôt Git

Code public : https://github.com/Lynxrs/chaos-guardian-rework (copie de travail aussi sur la forge privée ; `git push` envoie aux deux).
Le dépôt ne contient aucun fichier de DE :
les jars de DE, Brandon's Core et CodeChicken Lib sont téléchargés à la compilation depuis CurseForge via CurseMaven
(identifiants de fichiers dans `addon/gradle.properties`).
Ne sont pas versionnés : `tools/`, `decompiled/` (code de DE décompilé, à ne jamais publier), `libs/`, `jar/`, `server/`, et les dossiers `build/` et `run/` de Gradle.

Licence de DE (« Don't Be a Jerk ») : les addons qui en dépendent sont autorisés, à condition de garder leur code visible publiquement
et de ne pas redistribuer ni recopier le code de DE. Les textures de l'addon ne reprennent rien de DE ni de Minecraft.

## Obtenir le jar avec GitHub Actions

Chaque push sur https://github.com/Lynxrs/chaos-guardian-rework est compilé automatiquement :
onglet **Actions** → l'exécution terminée (coche verte) → en bas, **Artifacts** → `better-chaos-guardian-jar` → le zip contient le `.jar`.

Compilation locale (déjà faite) : dans `addon/`, `JAVA_HOME=../tools/jdk-21… ./gradlew build` → `addon/build/libs/`.

## Graphismes et sons

Les textures actuelles des objets (Sceau du Chaos, Cœur fêlé, Éclat d'invocation, Œil du Gardien) ont été générées avec l'aide d'une IA,
en attendant mieux ; les particules et sons du combat sont ceux de Minecraft (réglables dans la config).
Toute contribution de graphismes ou de sound design est la bienvenue, pour rendre l'addon plus original et plus humain :
ouvrez un ticket ou une pull request sur GitHub (voir la section « Artwork and assets » du [README](README.md)).

## Ce que l'analyse du code de DE 3.1.4.633 a montré

- **14 cristaux**, pas 12 (`GuardianFightManager.getCrystalPositions`) : seuils par défaut adaptés (balises lointaines à partir du 8e, multi-étapes à 5, 10 et 14).
- Fenêtre de destruction 200 ticks (10 s), bouclier des cristaux 512, bouclier du Gardien 16 000, vie 1 000 : confirmés (config de DE).
- Le Gardien se perche à 48 blocs au-dessus du cristal du chaos ; laser : 3 s de charge, tir à mi-charge après 3 s de plus, il suit le joueur ; bloqué par un bloc, il explose à l'impact.
- L'attaque multi-étapes est la phase « GroundEffects » : 8 à 13 Guardian Withers, puis deux tirs en spirale et un tir au hasard, avec le puits de gravité.
- Cible : DE choisit un joueur au hasard à chaque attaque.
- **Bug de DE** : la charge au corps à corps est annulée dès qu'elle commence (test « cible valide » inversé). L'addon le corrige (`fix_base_charge_bug`), sinon l'étourdissement ne pourrait jamais se produire.
- Une boule de feu de base fait au plus 91 dégâts (puissance 15) : c'est la référence des dégâts des attaques ajoutées.
- DE n'a pas de commande pour ré-invoquer le Gardien : l'addon l'ajoute (`/bcg respawn`, Sceau du Chaos), et les garanties de butin servent alors.
- Le butin de base (Dragon Heart) n'est pas touché tant que `keep_base_loot` est vrai.

## Limites connues (à vérifier en jeu)

- La position du rabaissement (au-dessus du cristal du chaos central) et celle des ancres dépendent du relief de l'île : à tester avec `/bcg test anchor`.
- Les durées visées pour le combat restent à valider en jeu, grâce aux durées écrites dans les logs.

## Paramètres (valeurs par défaut)

Voir `config/betterchaosguardian-common.toml`, sections dans cet ordre :
`general`, `crystals`, `beacons`, `multistage`, `anchors`, `stun_target`, `ground_attacks`, `final_attacks`, `lock_laser`, `crystal_events`, `terrain`, `flight`, `multiplayer`, `loot`, `signs`.
