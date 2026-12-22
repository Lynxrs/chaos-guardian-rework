# Chaos Guardian Rework

An unofficial NeoForge 1.21.1 addon for [Draconic Evolution](https://www.curseforge.com/minecraft/mc-mods/draconic-evolution) that reworks the Chaos Guardian fight. It hooks into DE at runtime and never modifies or ships DE itself.

Draconic Evolution is made by brandon3055; this project is not affiliated with it.

*Version française : [LISEZMOI.md](LISEZMOI.md).*

## What it changes

**Crystal phase**
- One **active crystal** at a time: only that one can be destroyed, and it is marked with a column of light and sound. After one falls, the next beacon takes 12 seconds to appear.
- **Beacons** at the foot of the active pillar: stand in one to charge it, and the Guardian fires its laser at the pillar, which destabilizes the crystal. DE's towers float, so the active one gets a solid obsidian base to hide behind. In the second half of the phase, beacons move out into the open.
- **Multi-stage attack** triggered at crystal thresholds (5, 10 and 14 destroyed by default), with extra fireballs and far fewer Withers than in DE (3 to 4 instead of 8 to 13, with no endless reinforcements).

- **Crystal events** every 14 to 24 seconds solo, more often in a group, so there is always something going on:
  - **Chaos Grid:** energy walls light up between pillars, then start to burn,
  - **Overload:** crystals charge up and each sends out a ring to jump over,
  - plus the locked laser, Chaos Rain and Gravity Rift described below.
- **Covers:** 12 obsidian walls rise from the ground when the fight starts, so the pillars are not the only place to hide from the laser. They are removed when the fight ends.

**Final phase**
- **Anchors** to charge on the island. Once enough are charged, chains pull the Guardian straight down and hold it in place for 5 seconds. It then stays there for 25 seconds, turns to face its target and attacks without flying off.
- **Ground attacks** while it is lowered:
  - a **shockwave** you must jump over,
  - a **tail swipe** with knockback,
  - a **breath cone**,
  - a **fireball volley** and the locked laser.
  
  Flight is cut while a shockwave, tail swipe or breath is coming.
- **Flying attacks** between DE's own, picked at random by weight and never the same twice in a row:
  - **Chaos Rain:** circles appear on players and meteors land on them 1.5 seconds later,
  - **Dive:** the Guardian climbs, marks a spot and slams into it, sending out a shockwave,
  - **Gravity Rift:** a vortex pulls players in, then explodes,
  - **Chaos Sweep:** beams turn around the island like clock hands; jump over them or hide behind a pillar,
  - **Locked laser:** an aiming beam follows you, turns red and stops moving, then fires 0.8 seconds later. Step aside or get behind cover. The Guardian keeps flying while it does this,
  - **Wither squad:** Guardian Withers join the fight, one when solo and more in a group.
- **Final explosion:** the dying Guardian blows up. A red circle, a countdown and a siren tell everyone to leave the center. The blast hurts players only, never items, and its **crater uncovers the chaos crystal**. The crater is filled back in when the Guardian is summoned again.
- **Stun** after a missed melee charge. This also fixes a DE bug where the melee charge always cancelled itself.
- **Target switching** with a visible marker on the current target.

**Around the fight**
- **Bright effects:** danger zones, rings and beams are drawn as solid shapes on top of the particles. They stay visible from far away, with or without shaders.
- **Multiplayer scaling:** the Guardian's health and shield scale with the number of players, and so does its aggression: how often it attacks, how many attacks overlap, their damage and their size.
  - Each of these settings has a `_min_players` value (1 player) and a `_max_players` value (10 players). It keeps growing past 10, so 20 players get a very busy fight.
  - Try it alone with `/chaosrework players 10`.
- **Bonus loot:** a roll per participant, picked by fight duration (short, medium, long) and rarity (common to legendary), with pity.
- **Boss bar:** it shows the current phase (phase 1, multi-stage, anchors, lowered, chained, stunned, about to explode).
- **Chaos Seal:** a craftable item that summons the Guardian again on a defeated island.

Every mechanic can be tuned or disabled in the config.

## Requirements

| | Version |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.x |
| Draconic Evolution | 3.1.4 or newer (with Brandon's Core and CodeChicken Lib) |

Since 0.2.0 the addon adds items, so it must be installed on the **server and every client**.

## Commands (operators)

| Command | Effect |
|---|---|
| `/chaosrework status` | Fight state: phase, active crystal, beacon, anchors, target, timers |
| `/chaosrework test <laser\|beacon\|anchor\|multistage\|stun\|target\|shockwave\|tail\|breath\|flight_cut\|meteors\|dive\|rift\|sweep\|withers\|lock_laser\|arcs\|nova\|volley\|loot>` | Runs one mechanic on its own |
| `/chaosrework players <n>` | Attacks behave as if there were n players, to try the scaling alone (0 = real count) |
| `/chaosrework respawn` | Summons the Guardian again on the nearest defeated island (run it in the End, near the island) |
| `/chaosrework reset` | Stops the addon's mechanics; the Guardian goes back to its base behaviour |
| `/chaosrework reload` | Reloads `loot.json` (the TOML reloads on its own when saved) |

## Chaos Seal

Right-click the Chaos Seal in the End, within 250 blocks of an island whose Guardian has been defeated. The pillars, the crystals and then the Guardian come back.

The seal is crafted from three components. These are the default recipes; you can replace them with a datapack or KubeJS (`data/chaosrework/recipe/`).

| Item | Shaped recipe |
|---|---|
| Cracked Heart | Dragon Heart in the centre, 4 Medium Chaos Fragments on the sides, 4 Awakened Draconium Ingots in the corners |
| Summoning Shard | Chaos Shard in the centre, 4 Large Chaos Fragments on the sides |
| Guardian Eye | Eye of Ender in the centre, 4 Large Chaos Fragments on the sides, 4 Awakened Draconium Nuggets in the corners |
| Chaos Seal | Cracked Heart (top), Summoning Shard (left), Awakened Core (centre), Guardian Eye (right), Awakened Draconium Ingot (bottom) |

## Configuration

- **Settings file:** `config/chaosrework-common.toml`, one commented setting per line, with its valid range. It reloads when you save it.
- **Languages:** items, warnings, commands and the config menu are fully available in English and French; each player sees their own game language. The comments in the settings file are in English.
- **In game:** Mods → Chaos Guardian Rework → **Config**. If the *Configured* mod is installed, it also picks this file up.
- **Loot tables:** `config/chaosrework/loot.json`.
- **For modpacks:** ship your files through *Configured Defaults*, in `configureddefaults/config/`.

## Artwork and assets

**Artists and sound designers wanted!** The current item textures (Chaos Seal, Cracked Heart, Summoning Shard, Guardian Eye) were generated with AI assistance as placeholders. The fight's particles and sounds use vanilla ones, set in the config; the zones and beams are drawn by code.

I would much rather this addon look and sound handmade than keep AI-generated assets. If you would like to contribute textures, particle effects or sound design, I will gladly take all of it and credit you. Here is how:

- **Open an issue** with a few sketches or ideas, or **send a pull request** with the files (16×16 PNG textures in `addon/src/main/resources/assets/chaosrework/textures/item/`).
- **Make it your own work.** Don't copy from Draconic Evolution or vanilla Minecraft, and don't use AI-generated assets.

## Building

```bash
cd addon
./gradlew build
```

You need JDK 21. Draconic Evolution, Brandon's Core and CodeChicken Lib are downloaded at build time from CurseForge through [CurseMaven](https://www.cursemaven.com/); their file ids are in `addon/gradle.properties`. No DE file is stored in this repository.

The jar is written to `addon/build/libs/`. Every push is also built by GitHub Actions: open the **Actions** tab, pick a run, and download the `chaosrework-jar` artifact.

## Licence and credits

Draconic Evolution's licence ("Don't Be a Jerk") allows addons that depend on it, provided their source stays publicly visible and they neither redistribute nor copy DE's code. This repository follows that: it holds only the addon's own code and assets.
