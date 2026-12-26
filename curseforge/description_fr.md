![Better Chaos Guardian](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/banner.jpg)

# Better Chaos Guardian

**Un addon non officiel pour [Draconic Evolution](https://www.curseforge.com/minecraft/mc-mods/draconic-evolution) qui fait du Chaos Guardian un vrai combat de boss.**

On adore Draconic Evolution, et on voulait que son boss final soit plus fun à battre. Alors on a tout refait : un nouveau dragon, une nouvelle arène, des attaques à esquiver, des choses à faire ensemble, des chaînes dorées, des météores et une très grosse explosion à la fin.

---

## 🏛️ Une nouvelle arène : le Temple du Chaos

![Le Temple du Chaos](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/temple.jpg)

- Les îles du chaos sont maintenant un **temple en ruine**, avec des îles flottantes, des liquides du chaos et des coffres cachés.
- **De nouveaux blocs** pour construire : briques, cristaux, pointes, plantes, et un set complet de **bois de draconium**.
- Tu as déjà un monde ? `/bcg rebuild` transforme une île existante en temple. Copie ton monde avant, la commande repeint l'île.

![Bois de draconium](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/draconium_wood.jpg)

## 🐉 Un nouveau Gardien

![Le Gardien sort de l'œil](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/awakening_eye.jpg)

Le Gardien a un nouveau modèle, ses propres animations, ses postures et ses cris. Et il sait soigner son entrée. Il peut :

- sortir de **l'œil** au milieu de la cour,
- **briser le ciel**,
- **naître des cristaux**,
- ou simplement **dormir**, jusqu'à ce que tu t'approches trop.

![Il brise le ciel](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/awakening_sky.jpg)

Ses Withers ont disparu. Il appelle maintenant des **Drakelins**, de petits dragons créés pour ce combat.

![Drakelins](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/drakelins.jpg)

## 💎 Phase 1 : les cristaux

![Une balise](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/beacon.jpg)

- **Un seul cristal actif à la fois**, signalé par une colonne de lumière. C'est le seul qu'on peut détruire.
- **Balises :** reste dedans pour en charger une, et le Gardien tire son laser sur le pilier. Sers-toi de sa propre attaque pour casser son cristal.
- **Des ruines** sortent du sol, pour toujours avoir où se cacher du laser.
- **Réseau du Chaos :** des murs d'énergie s'allument entre les piliers. N'y touche pas.
- **Surcharge :** des cristaux se chargent et envoient une onde. Saute.

![Réseau du Chaos](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/chaos_grid.jpg)

## ⛓️ Phase 2 : fais-le descendre

![Le Gardien enchaîné](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/anchors.jpg)

- **Ancres :** charges-en assez et des chaînes dorées tirent le Gardien jusqu'au sol.
- Une fois en bas, il marche vers toi et se défend : une **onde de choc** à sauter, un **coup de queue**, un **souffle**, une **ruée** qui peut t'attraper dans sa gueule, et un **bond** sur ceux qui volent.
- S'il rate sa charge, il est **étourdi** et subit plus de dégâts.

Quand il reprend son vol, il choisit parmi :

| Attaque | Quoi faire |
|---|---|
| ☄️ **Pluie du Chaos** | Sors des cercles avant l'impact des météores |
| 🔴 **Laser verrouillé** | Il te suit, devient rouge, puis tire. Esquive quand il devient rouge |
| 🌀 **Faille gravitationnelle** | Elle t'attire puis explose. Cours |
| ⚡ **Faux du Chaos** | Des rayons coupent le long des arcs marqués. Sors des arcs |
| 🐉 **Piqué** | Il s'écrase sur le point marqué. Écarte-toi, puis saute |
| 💀 **Escouade de Drakelins** | De la compagnie en plus |

![Pluie du Chaos](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/chaos_rain.jpg)

![Faux du Chaos](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/chaos_sweep.jpg)

![Piqué](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/dive_shockwave.jpg)

![Faille gravitationnelle](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/gravity_rift.jpg)

## 💥 La fin

![Le Gardien va exploser](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/explosion_warning.jpg)

En mourant, le Gardien **explose**. Un compte à rebours, une sirène et un grand cercle rouge te préviennent : quitte le centre. L'explosion ne détruit jamais le butin.

---

## 👥 En solo ou entre amis

- La vie et le bouclier du Gardien, ainsi que le nombre et la force de ses attaques, **augmentent avec le nombre de joueurs**. En solo ça reste juste. À vingt, c'est le chaos total.
- **Meilleur butin :** 16 lingots de draconium éveillé garantis, plus un tirage bonus pour tous les participants, de commun à légendaire.
- **Sceau du Chaos :** un objet à fabriquer pour ré-invoquer le Gardien sur une île déjà vaincue.

![Les quatre objets](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/items.jpg)

*Le sceau demande aussi un noyau éveillé et un lingot de draconium éveillé.*

![Les attaques réglées pour vingt joueurs](https://raw.githubusercontent.com/Lynxrs/chaos-guardian-rework/main/curseforge/images/twenty_players.jpg)

## ⚙️ Pour les modpacks

- **Plus de 250 réglages :** dégâts, durées, fréquence des attaques. Chaque mécanique peut être coupée. Le butin a son propre fichier.
- Ils se changent dans le menu de config en jeu ou dans le fichier de config.
- Une seule commande pour tout, avec une aide cliquable : `/bcg help`.
- Les recettes se changent par datapack ou KubeJS.
- Entièrement traduit en **français et en anglais**.

## 📦 Ce qu'il faut

- Minecraft **1.21.1** et **NeoForge 21.1.x**
- **Draconic Evolution 3.1.4 ou plus récent**, avec Brandon's Core et CodeChicken Lib
- À installer sur le **serveur et chez chaque joueur**
- **Tu viens de Chaos Guardian Rework ?** Enlève l'ancien jar `chaosrework` et copie ton monde avant.

---

## 🤖 À propos de l'IA

Autant être clair : **ce mod a été fait avec l'aide de l'IA**, pour le code comme pour les textures des objets. Les idées et les tests du combat viennent de nous.

Si les mods faits avec l'IA ne te plaisent pas, aucun souci : ignore simplement celui-ci.

**On aimerait remplacer les images faites par IA par du travail humain.** Si tu fais des textures, des particules ou du sound design et que tu veux donner à ce combat son propre style, on utilisera ton travail avec plaisir et tu seras crédité·e. Viens en parler sur [GitHub](https://github.com/Lynxrs/chaos-guardian-rework/issues).

## 🔗 Crédits

- **Draconic Evolution** est l'œuvre de **brandon3055**. Cet addon est non officiel, n'y est pas affilié et ne contient aucun de ses fichiers.
- Le code source est public sur [GitHub](https://github.com/Lynxrs/chaos-guardian-rework). Les bugs et les idées y sont les bienvenus.

*Captures prises avec les shaders Complementary Unbound, certaines avec les attaques réglées pour de plus grands groupes. Le mod fonctionne aussi sans shaders.*
