# Better Chaos Guardian 1.0.0

**Chaos Guardian Rework devient Better Chaos Guardian.** Il a fusionné avec le mod Chaos Temple : le même combat, avec un nouveau dragon et une nouvelle arène.

⚠️ **Tu viens de la 0.2.0 ?** Copie ton monde et enlève l'ancien jar `chaosrework` d'abord. Voir « Mise à jour » en bas.

## 🏛️ Nouvelle arène
- Les îles du chaos sont maintenant un temple en ruine, avec des îles flottantes, des liquides du chaos et des coffres.
- Beaucoup de nouveaux blocs : briques, cristaux, pointes, plantes.
- Set complet de bois de draconium : bûches, planches, escalier, dalle, barrière, portillon, porte, trappe, bouton, plaque de pression et panneaux.
- `/bcg rebuild` transforme une île existante en temple.

## 🐉 Nouveau Gardien
- Nouveau modèle, nouvelles animations, zones de coups, postures et cris.
- Quatre entrées en scène : il sort de l'œil, brise le ciel, naît des cristaux ou dort.
- Les Drakelins, un nouveau mob, remplacent les Guardian Withers.
- Si tous les joueurs fuient, le Gardien s'endort et le combat recommence.

## ⚔️ Combat
- Nouvelles attaques au sol : une **ruée** qui peut t'attraper dans sa gueule, et un **bond** sur les joueurs qui volent.
- Une fois au sol, le Gardien marche vers toi au lieu de rester sur place.
- Le Balayage chaotique devient la **Faux du Chaos** : des rayons coupent le long d'arcs marqués.
- La charge peut maintenant toucher les joueurs en l'air, avec le temps d'esquiver.
- 6 ruines du temple remplacent les 12 abris d'obsidienne.
- Le Gardien peut casser les ruines, les petites décorations et les blocs posés par les joueurs pendant le combat. Ça se coupe avec `guardian_breaks_blocks`.

## 🎁 Butin
- 16 lingots de draconium éveillé garantis à chaque victoire.
- Butin bonus revu, de commun à légendaire.

## 🔧 Changements et corrections
- Une seule commande : `/bcg` remplace `/chaosrework`, avec une aide cliquable.
- Nouvel onglet créatif : tous les blocs et objets sont visibles dans JEI.
- Le brouillard sombre du combat est coupé par défaut (`boss_fog_enabled`).
- Corrigé : l'animation de mort était sautée quand le Gardien mourait enchaîné.

## 📦 Mise à jour
- L'ID du mod est maintenant `betterchaosguardian`. Tes objets et tes réglages principaux sont repris.
- Le butin personnalisé n'est **pas** repris : reporte tes changements de `config/chaosrework/loot.json` vers `config/betterchaosguardian/loot.json`.
- Mets à jour tes datapacks et scripts KubeJS s'ils utilisent des ID `chaosrework:`.
- Les îles existantes gardent leur ancien aspect jusqu'à `/bcg rebuild`. La commande repeint l'île : copie ton monde avant.
- Tout le monde doit avoir la nouvelle version, serveur et joueurs.
