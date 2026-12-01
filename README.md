# Hammerspace

A NeoForge mod for **Minecraft 26.3** (NeoForge `26.3.0.76`, Java 25).

Press a key and a crack splits open in the air beside you. Reach in and it works like a chest. Then
choose what the crack becomes: fold it inward into a vast, tabbed vault, or tear it open into a
starlit pocket dimension that follows you everywhere.

## Getting started

1. Install a **Java 25 JDK**.
2. Open this folder in IntelliJ IDEA (2025.2+) or Eclipse (2025-12+) as a Gradle project, or run
   `./gradlew runClient` from a terminal. The first run downloads Minecraft and NeoForge.
3. `./gradlew build` puts the mod jar in `build/libs/`.

To move to a newer NeoForge 26.3 build, change `neo_version` in `gradle.properties`
(latest builds: https://projects.neoforged.net/neoforged/neoforge).

## How it plays

| Step | What happens |
| --- | --- |
| Craft a **Rift Crystal** (gold, amethyst, ender pearl) and use it | You are attuned. The crystal shatters. |
| Press **H** | A jagged seam of portal light opens beside you and a 27-slot hammerspace appears. Press H again (or Esc) to close it. |
| Craft **Spatial Folds** (obsidian, amethyst, ender pearl → 2) | The upgrade material for both paths. |
| Click **Upgrades** in the hammerspace | Choose one path. This choice is permanent. |

Your hammerspace survives death. It is a fold in space, not a backpack.

### Path 1: Expanse (fold inward)

Everything stays in one GUI that keeps growing.

| Tier | Tabs | Slots | Cost |
| --- | --- | --- | --- |
| 0 | 1 | 27 | (Rift Crystal) |
| 1 | 2 | 108 | 2 Folds, 16 Amethyst Shards |
| 2 | 3 | 162 + search | 4 Folds, 8 Diamonds |
| 3 | 5 | 270 | 6 Folds, 4 Netherite Scrap |
| 4 | 7 | 378 | 8 Folds, 4 Shulker Shells |
| 5 | 9 | 486 | 12 Folds, 1 Nether Star |

Inventory management, on every tier: **Sort Tab**, **Sort All** (merges partial stacks across tabs),
**Deposit All** (main inventory in, hotbar untouched), **Quick Stack** (only items already stored),
and shift-click, which fills the open tab first and then spills into the others. From tier 2 a
**search** box dims everything on the tab that doesn't match and rings what does.

### Path 2: Pocket Dimension (tear open)

You get a private plot in a void dimension with the End's sky. The floor is unbreakable Void Tile,
the walls and ceiling are invisible barriers. Place chests, build, decorate. Press **J** (or the
**Enter Pocket** button) to step in; press it again to return exactly where you left.

| Tier | Plot | Height | Crack slots | Cost |
| --- | --- | --- | --- | --- |
| 1 | 17×17 | 10 | 27 | 4 Folds, 8 Ender Pearls, 4 Crying Obsidian |
| 2 | 33×33 | 16 | 27 | 6 Folds, 4 Diamonds, 16 End Stone |
| 3 | 49×49 | 24 | 54 | 8 Folds, 4 Shulker Shells, 8 Chorus Fruit |
| 4 | 81×81 | 32 | 54 | 10 Folds, 4 Netherite Scrap |
| 5 | 129×129 | 48 | 54 | 14 Folds, 1 Nether Star |

Upgrading tears the old walls down and raises bigger ones; nothing you built moves. Plots are 2048
blocks apart, so players never see each other's pockets. Faint drifting star motes fill the void
around you (client config).

All tier numbers and costs live in `data/HammerspaceTiers.java`.

## Config

`config/hammerspace-common.toml`

- `requireAttunement` (true): set false to let everyone open their hammerspace without a Rift Crystal.
- `crackParticles` (true): the visible crack while the GUI is open.
- `pocketStarfield` (true): star motes inside the pocket dimension.

## Code map

```
dev.q.hammerspace
├── Hammerspace / HammerspaceConfig        mod entry point, config
├── init/                                  blocks, items, menu type, attachments, creative tab
├── data/                                  status (synced), storage (codec), tiers & costs, return point
├── menu/                                  HammerspaceMenu (pages, buttons, crack particles), slots
├── server/HammerspaceActions              attune, open, choose path, upgrade
├── pocket/                                pocket dimension: plots, building, traversal, bounds
├── network/ModPayloads                    open / traverse / upgrade packets
├── event/CommonEvents                     per-player tick
└── client/                                keybinds, star motes, HammerspaceScreen, UpgradeScreen
resources/data/hammerspace/dimension*      the pocket dimension (flat void, End skybox)
```

## Build status

This project was written against the NeoForge 26.3 documentation, porting primers and MDK, but it
has **not been compiled yet**: the environment it was written in could not reach NeoForge's maven.
Minecraft's API moved a lot between 1.21.1 and 26.3, so expect a handful of small compile fixes on
the first build. The spots most likely to need one:

- `HammerspaceScreen` / `UpgradeScreen`: method names on `GuiGraphicsExtractor` (`text`,
  `centeredText`, `textWithWordWrap`, `outline`, `blit` with a tint), and the `KeyEvent` /
  `MouseButtonEvent` accessors (`key()`, `x()`, `y()`).
- `HammerspaceClient`: the 3-argument `KeyMapping` constructor with `InputConstants.KEY_H` (26.3
  moved input to SDL).
- `PocketRegistry`: the `SavedDataType` constructor.
- `PocketDimension`: `TeleportTransition` and `ServerPlayer#teleport`.
- `data/hammerspace/dimension_type/pocket.json`: field names follow the 26.3 format
  (`skybox`, `has_fixed_time`, `has_ender_dragon_fight`, `attributes`).

In IntelliJ, Ctrl+click the vanilla class on any red line to see the current name; the fix is
usually a rename.
