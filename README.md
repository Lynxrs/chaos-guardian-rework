# Chaos Guardian Rework

An unofficial NeoForge 1.21.1 addon for [Draconic Evolution](https://www.curseforge.com/minecraft/mc-mods/draconic-evolution) that reworks the Chaos Guardian fight. It hooks into DE at runtime and never modifies or ships DE itself.

Draconic Evolution is made by brandon3055; this project is not affiliated with it.

*Version française : [LISEZMOI.md](LISEZMOI.md).*

## What it changes

**Crystal phase**
- One **active crystal** at a time: only that one can be destroyed, and it is marked with particles and sound.
- **Beacons** at the foot of the active pillar: stand in one to charge it, and the Guardian fires its laser at the pillar, which destabilizes the crystal. In the second half of the phase, beacons move out into the open.
- **Multi-stage attack** triggered at crystal thresholds (5, 10 and 14 destroyed by default), with extra fireballs.

**Final phase**
- **Anchors** to charge on the island. Once enough are charged, chains pull the Guardian down, hold it in place for 5 seconds, and then it fights close to the ground.
- **Ground attacks** while it is lowered:
  - a **shockwave** you must jump over,
  - a **tail swipe** with knockback,
  - a **breath cone**.
  
  Flight is cut while one is coming.
- **Stun** after a missed melee charge. This also fixes a DE bug where the melee charge always cancelled itself.
- **Target switching** with a visible marker on the current target.

**Around the fight**
- **Multiplayer scaling:** the Guardian's health and shield scale with the number of players.
- **Bonus loot:** a roll per participant, picked by fight duration (short, medium, long) and rarity (common to legendary), with pity.
- **Boss bar:** it shows the current phase (crystals left, multi-stage, anchors, lowered, chained, stunned).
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
| `/chaosrework test <laser\|beacon\|anchor\|multistage\|stun\|target\|shockwave\|tail\|breath\|flight_cut\|loot>` | Runs one mechanic on its own |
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
- **In game:** Mods → Chaos Guardian Rework → **Config**. If the *Configured* mod is installed, it also picks this file up.
- **Loot tables:** `config/chaosrework/loot.json`.
- **For modpacks:** ship your files through *Configured Defaults*, in `configureddefaults/config/`.

## Artwork and assets

**Artists and sound designers wanted!** The current item textures (Chaos Seal, Cracked Heart, Summoning Shard, Guardian Eye) were generated with AI assistance as placeholders. The fight's particles and sounds use vanilla ones, set in the config.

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
