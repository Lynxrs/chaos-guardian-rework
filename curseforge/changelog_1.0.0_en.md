# Better Chaos Guardian 1.0.0

**Chaos Guardian Rework is now Better Chaos Guardian.** It has merged with the Chaos Temple mod: same fight, now with a new dragon and a new arena.

⚠️ **Updating from 0.2.0:** back up your world and remove the old `chaosrework` jar first. See "Updating" at the bottom.

## 🏛️ New arena
- Chaos islands now generate as a ruined temple, with floating islands, chaos liquids and chests.
- Many new blocks: bricks, crystals, spikes, plants.
- Full draconium wood set: logs, planks, stairs, slab, fence, gate, door, trapdoor, button, pressure plate and signs.
- `/bcg rebuild` turns an existing island into a temple.

## 🐉 New Guardian
- New model, animations, hitboxes, body language and roars.
- Four opening scenes: out of the eye, through the sky, born from the crystals, or asleep.
- Drakelins, a new mob, replace the Guardian Withers.
- If every player flees, the Guardian falls asleep and the fight starts over.

## ⚔️ Fight
- New ground attacks: a **rush** that can catch you in its jaws, and a **leap** at flying players.
- Once pulled down, the Guardian walks towards you instead of standing still.
- Chaos Sweep is now **Chaos Scythe**: beams cut along marked arcs.
- The melee charge can now hit players in the air, with time to dodge.
- 6 temple ruins replace the 12 obsidian covers.
- The Guardian can smash ruins, small decorations and blocks placed by players during the fight. Turn it off with `guardian_breaks_blocks`.

## 🎁 Loot
- 16 awakened draconium ingots guaranteed on each win.
- Reworked bonus loot, from common to legendary.

## 🔧 Changes and fixes
- One command for everything: `/bcg` replaces `/chaosrework`, with clickable help.
- New creative tab, so every block and item shows up in JEI.
- The dark fog during the fight is off by default (`boss_fog_enabled`).
- Fixed the death animation being skipped when the Guardian died in chains.

## 📦 Updating
- The mod ID is now `betterchaosguardian`. Your items and main settings are carried over.
- Custom loot is **not** carried over: move your changes from `config/chaosrework/loot.json` to `config/betterchaosguardian/loot.json`.
- Update your datapacks and KubeJS scripts if they use `chaosrework:` IDs.
- Existing islands keep their old look until you run `/bcg rebuild`. It repaints the island, so back up first.
- Everyone needs the new version, server and players.
