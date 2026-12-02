# Hammerspace

A **Fabric** mod for **Minecraft 26.3** (Fabric Loader 0.20.1, Fabric API 0.167.0+26.3, Java 25).

Press a key and reality cracks open beside you: a jagged tear of pure black hanging in the air, with
cold light bleeding around its edges and hairline fractures splintering out from it. Click the crack and
reach in, and it works like a chest. Then choose what the crack becomes: fold it inward into a vast,
tabbed vault, or tear it wide enough to walk through into a pocket dimension.

## Getting started

1. Install a **Java 25 JDK**.
2. Open this folder in IntelliJ IDEA as a Gradle project, or run `./gradlew runClient` from a terminal.
   The first run downloads Minecraft and Fabric.
3. `./gradlew build` puts the mod jar in `build/libs/`. Install it with Fabric API.

Every push also builds the jar on GitHub Actions (`.github/workflows/build.yml`).

## How it plays

| Step | What happens |
| --- | --- |
| Craft a **Rift Crystal** (gold, amethyst, ender pearl) and use it | You are attuned. The crystal shatters. |
| Press **H** | A crack tears open in the air beside you. |
| **Click the crack** (either button) | You reach in and your hammerspace opens: 27 slots to start. |
| Press **H** again | The crack seals. It also seals by itself once you are 16 blocks away, or after 20 seconds left alone. |
| Craft **Spatial Folds** (obsidian, amethyst, ender pearl → 2) | The upgrade material for both paths. |
| Click **Upgrades** in the hammerspace | Choose one path. This choice is permanent. |

The crack is a real thing in the world: other players can see it, but only its owner can reach into it.
You have to stay within reach while the window is open. Your hammerspace survives death.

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

Choosing this path tears your crack wide enough to walk through. From then on, pressing **H** opens a
doorway-sized crack in front of you. **Click it** to use it as storage, or **walk into it** to step into
your pocket dimension.

Walking through is seamless, like a doorway: you come out of a matching crack on the other side at the
same point in the opening, facing the same way relative to it and still moving. A crack always turns to face
whoever looks at it, so you can walk into one from any side. There is no loading
screen. For a moment the view is the black of the crack you just stepped into, then you are through.
The crack behind you stays open, so you can turn around and walk straight back out to exactly where you
went in. Right after you pass through, both cracks go inert for three seconds (half-sealed and dimmed) so
you can't stumble straight back through by accident; they reopen with a soft chime. Inside the pocket, **H** also opens a crack that leads back out.

Your pocket is a private plot adrift in the astral void, lit by a soft lavender skylight (shade under
your builds, but never pitch dark). Overhead there are no stars: violet nebula banks
and teal wisps drift across a deep indigo sky, a pale astral river of light arcs from horizon to horizon,
two distant astral bodies glow through the haze, and a vast arcane sigil of rings hangs directly overhead.
The whole sky turns very slowly.
Soft teal and lavender motes hang in the air and drift upward. The floor is unbreakable Void Tile:
polished void stone with connected textures, so the whole floor reads as one continuous astral inlay
(rosettes every four blocks, joined by glowing ley lines that slowly breathe) framed by a silver trim
around its outline only. The walls and ceiling are invisible barriers.
Place chests, build, decorate.

### Visitors

Your pocket is private by default. To let friends in, open your hammerspace and click **Visitors**: every
player online is listed (plus anyone you have already let in who is offline right now), each with a tick
box. Nobody starts ticked. Tick a player and they can walk through your doorway crack into your pocket
(you open it with **H** as usual, and only you can use it as storage). Untick them and the change is
instant: if they are inside, they are sent back out to where they came in. Visitors can always tear
their own way out with **H**, attuned or not.

Players with the `hammerspace:bypass_pocket_access` permission can enter any pocket. Operators
(permission level 2 and up) have it by default; permission mods such as LuckPerms can grant or deny it.
Lists are stored with the world, so they apply while you are offline.

| Tier | Plot | Height | Crack slots | Cost |
| --- | --- | --- | --- | --- |
| 1 | 17×17 | 10 | 27 | 4 Folds, 8 Ender Pearls, 4 Crying Obsidian |
| 2 | 33×33 | 16 | 27 | 6 Folds, 4 Diamonds, 16 End Stone |
| 3 | 49×49 | 24 | 54 | 8 Folds, 4 Shulker Shells, 8 Chorus Fruit |
| 4 | 81×81 | 32 | 54 | 10 Folds, 4 Netherite Scrap |
| 5 | 129×129 | 48 | 54 | 14 Folds, 1 Nether Star |

Upgrading tears the old walls down and raises bigger ones; nothing you built moves. Plots are 2048
blocks apart, so players never see each other's pockets.

All tier numbers and costs live in `data/HammerspaceTiers.java`.

## Look

Everything wears one Astral-Void palette: near-black indigo void, deep violet, lavender, ethereal teal and
silver line work.

- **Items and block** are 32×32. The Rift Crystal is animated (nebula drifting inside its facets, a sheen
  sweeping across, an orbital ring of light), the Spatial Fold is a sheet of the void folded like a fan, and
  Void Tile is a connected texture: each block shows its slice of a four-block inlay (picked
  from its position) and gets a trim only on sides with no neighbouring tile.
- **GUI**: the vault is a silver-framed panel of drifting void with recessed slots. Panels, buttons, tabs,
  the search field and the upgrade cards are nine-slice sprites, and unopened space shows as sealed slots.
- **The pocket sky** is a 6×1024px cube map, smoothly filtered, drawn unlit around the camera.
- **The crack** looks like reality breaking like glass: a torn hole of pure void with violet light
  bleeding in from its broken edges, a white-hot rim and teal halo, hairline fractures that race out
  first (branching, joined by web cracks, running past both tips) and loose shards catching the light.

All textures, the sky included, come from `tools/astral_textures.py` (Pillow + NumPy). Edit it and run
`python3 tools/astral_textures.py` to regenerate them (the sky takes about a minute).

## Config

`config/hammerspace.properties`, created on first launch:

- `requireAttunement` (true): set false to let everyone tear cracks without a Rift Crystal.
- `riftIdleSeconds` (20): how long a crack stays open once nobody is using it.
- `pocketAmbience` (true): drifting astral motes inside the pocket dimension (client).

## Code map

```
src/main/java/dev/q/hammerspace
├── Hammerspace / HammerspaceConfig     mod entry point, config file
├── entity/RiftEntity                   the crack: kinds, geometry, opening/closing, clicking
├── block/VoidTileBlock                  connected-texture floor tile
├── init/                               blocks, items, entity, menu type, attachments, creative tab
├── data/                               status (synced), storage, tiers & costs, return crack
├── menu/                               HammerspaceMenu (pages, buttons), slots
├── server/HammerspaceActions           attune, tear/seal cracks, reach in, choose path, upgrade
├── pocket/                             pocket dimension: plots, building, walking through, bounds,
│                                       visitor lists and access (PocketAccess)
├── network/ModPayloads                 key / walk-through / reopen / upgrade packets
└── event/CommonEvents                  server tick
src/client/java/dev/q/hammerspace
├── client/HammerspaceClient            key, renderer, screen, HUD registration
├── client/ClientEvents                 key handling, walk-through detection, star motes
├── client/RiftTransit                  the black between two cracks; hides the loading screen
├── client/render/RiftRenderer          draws the tear
├── client/render/AstralSky             the pocket dimension's sky
├── client/screen/AstralButton          astral-styled buttons and tabs (AstralCheckbox too)
├── client/screen/VisitorsScreen        the tick-box Visitors list
├── client/screen/                      HammerspaceScreen, UpgradeScreen
└── mixin/client/ScreenMixin            blanks the loading screen during a walk-through
resources/data/hammerspace/dimension*   the pocket dimension (flat void, End skybox)
```

## About the walk-through

Mods like Immersive Portals render the world on the far side of a portal live, through the opening. This
mod doesn't: the crack's inside is plain black, so there is nothing on the other side to draw. What it does
share with them is the seamless part. Crossing is detected on your own client the instant you pass the
crack's plane, your position, heading and momentum carry across, and the dimension change happens with no
loading screen.
