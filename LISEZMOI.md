# Chaos Guardian Rework — addon pour Draconic Evolution

Addon NeoForge 1.21.1 qui refait le combat contre le Chaos Guardian de Draconic Evolution (DE), sans toucher au jar de DE.
Dépendance unique : Draconic Evolution (et donc Brandon's Core et CodeChicken Lib, déjà requis par DE).

## Contenu du dossier

| Dossier | Contenu |
|---|---|
| `jar/` | Le mod compilé, prêt à installer : `chaosrework-0.1.0.jar` |
| `addon/` | Le code source (projet Gradle) |
| `modpack/` | Liste des 407 mods du modpack « tech » (FKMod) |
| `libs/` | Jars de DE, Brandon's Core et CodeChicken Lib copiés du modpack (pour compiler) |
| `decompiled/` | Code de DE décompilé, utilisé pour l'analyse |
| `tools/` | JDK 21 et décompilateur Vineflower |
| `prompt_addon_chaos_guardian.md` | Le cahier des charges |

## Installer et tester en solo

1. Copier `jar/chaosrework-0.1.0.jar` dans le dossier `mods` de l'instance (pour FKMod : `~/.config/FKMod/instances/tech/mods`).
   Attention : le launcher peut resynchroniser le pack et retirer un mod qu'il ne connaît pas. Si le jar disparaît, il faudra l'ajouter au pack côté FKMod.
2. Lancer le jeu, créer ou ouvrir un monde solo (le pack se connecte sinon tout seul au serveur : désactiver « joinServer » dans FKMod si besoin).
3. Dans `logs/latest.log`, vérifier la ligne : `Accroches dans Draconic Evolution en place, addon actif`.
4. Aller sur une île du chaos dans l'End (ou en créer une avec les commandes de DE), en survie, et commencer le combat.
5. Commandes (op) :
   - `/chaosrework status` : état du combat (phase, cristal actif, balise, ancres, cible, chrono)
   - `/chaosrework test <laser|beacon|anchor|multistage|stun|target|shockwave|tail|breath|flight_cut|loot>` : lance une mécanique seule
   - `/chaosrework reset` : arrête les mécaniques de l'addon, le Gardien reprend son comportement de base
   - `/chaosrework reload` : recharge `loot.json` (le TOML est relu automatiquement à chaque enregistrement)

Pour un serveur multijoueur, le jar doit être sur le serveur. Les joueurs n'ont pas besoin de l'installer (mod côté serveur).

## Modifier les réglages

- Fichier : `config/chaosrework-common.toml` (créé au premier lancement), un paramètre par ligne, avec commentaire et bornes.
  Une valeur hors bornes est remplacée par la valeur par défaut avec un avertissement dans les logs.
- En jeu : menu Mods → Chaos Guardian Rework → **Config** (écran de configuration intégré à NeoForge).
  Le mod **Configured** (MrCrayfish) affiche aussi ce fichier automatiquement s'il est installé.
- Butin : `config/chaosrework/loot.json` (chances, objets, quantités, réserves « random_chaotic_gear » et « chaotic_module »).
- Pour distribuer vos réglages avec le modpack : le pack contient **Configured Defaults** ; placez vos fichiers dans
  `configureddefaults/config/chaosrework-common.toml` et `configureddefaults/config/chaosrework/loot.json`.
  Ils seront copiés dans `config/` chez chaque joueur qui ne les a pas encore.

## Dépôt Git

Le code est versionné et poussé sur la forge (dépôt privé `Lynxrs/chaos-guardian-rework`).
Ne sont pas versionnés : `tools/`, `decompiled/`, `libs/` (copie à la racine), `jar/`, et les dossiers `build/` et `run/` de Gradle.

## Obtenir le jar avec GitHub Actions

1. Sur github.com : **New repository** → nom `chaosrework` → **Private** (le dépôt contient les jars de DE dans `addon/libs`, ne pas le rendre public).
2. Sur la page du dépôt vide : **uploading an existing file** → glisser le contenu du dépôt (`.github`, `addon`, etc.) → **Commit changes**.
3. Onglet **Actions** → workflow « Compiler l'addon » → la compilation démarre (2 à 4 min).
4. Cliquer sur l'exécution terminée (coche verte) → en bas, **Artifacts** → `chaosrework-jar` → télécharger le zip, il contient le `.jar`.

Compilation locale (déjà faite) : dans `addon/`, `JAVA_HOME=../tools/jdk-21… ./gradlew build` → `addon/build/libs/`.

## Ce que l'analyse du code de DE 3.1.4.633 a montré

- **14 cristaux**, pas 12 (`GuardianFightManager.getCrystalPositions`) : seuils par défaut adaptés (balises lointaines à partir du 8e, multi-étapes à 5, 10 et 14).
- Fenêtre de destruction 200 ticks (10 s), bouclier des cristaux 512, bouclier du Gardien 16 000, vie 1 000 : confirmés (config de DE).
- Le Gardien se perche à 48 blocs au-dessus du cristal du chaos ; laser : 3 s de charge, tir à mi-charge après 3 s de plus, il suit le joueur ; bloqué par un bloc, il explose à l'impact.
- L'attaque multi-étapes est la phase « GroundEffects » : 8 à 13 Guardian Withers, puis deux tirs en spirale et un tir au hasard, avec le puits de gravité.
- Cible : DE choisit un joueur au hasard à chaque attaque.
- **Bug de DE** : la charge au corps à corps est annulée dès qu'elle commence (test « cible valide » inversé). L'addon le corrige (`fix_base_charge_bug`), sinon l'étourdissement ne pourrait jamais se produire.
- Une boule de feu de base fait au plus 91 dégâts (puissance 15) : c'est la référence des dégâts des attaques ajoutées.
- Le Gardien peut être ré-invoqué (commande de DE), donc les garanties de butin servent.
- Pas de Retro Draconic dans le pack « tech » ; le butin de base (Dragon Heart) n'est pas touché tant que `keep_base_loot` est vrai.

## Limites connues (à vérifier en jeu)

- La position du rabaissement (au-dessus du cristal du chaos central) et celle des ancres dépendent du relief de l'île : à tester avec `/chaosrework test anchor`.
- Pendant le rabaissement, une attaque de base qui fait voler le Gardien (charge, bombardement) l'éloigne ; il revient ensuite à son point bas.
- Les durées visées (section 3 du cahier des charges) restent à valider en jeu, grâce aux durées écrites dans les logs.

## Paramètres (valeurs par défaut)

Voir `config/chaosrework-common.toml`, sections dans cet ordre :
`general`, `crystals`, `beacons`, `multistage`, `anchors`, `stun_target`, `ground_attacks`, `flight`, `multiplayer`, `loot`, `signs`.
