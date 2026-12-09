# Alex's Caves Legacy (Unofficial 1.12.2 port) — PREVIEW

**[Alex's Caves](https://github.com/AlexModGuy/AlexsCaves)** by **Alexthe668**, art by **Noonyeyz** — six huge,
strange cave biomes full of creatures — ported to **Minecraft 1.12.2** (Forge / Cleanroom) with the **original
models, textures, animations, sounds and music**.

> **PREVIEW / beta.** All six biomes are in and were play-tested, but there will be bugs. Please
> **[report them here](../../issues/new?template=bug_report.md)** — not to Alex.

![Primordial Caves dinosaurs](docs/images/primordial_lineup.png)

## Features (v0.4.0 — all six biomes, tech, all 51 enchantments)
- **Primordial Caves** — sunlit lost-world caverns with pewen trees, ambersol, volcanos and cave paintings.
  Trilocaris, Grottoceratops, Vallumraptor (ambushes, opens doors), Subterranodon (tame + fly), Tremorsaurus
  (tame + ride, R roars), Relicheirus, Atlatitan (ridable) and the **Luxtructosaurus** boss (Ominous Catalyst on a
  Volcanic Core). Caveman houses.
- **Magnetic Caves** — galena caverns with scarlet / azure veins, neodymium pillars and tesla bulbs. Teletor,
  Magnetron (builds a body from cave blocks), Boundroid + winch, Ferrouslime, Notor. Galena Gauntlet, magnets,
  ceiling walking with iron boots, resistor shield, seeking arrows.
- **Toxic Caves** — acid lakes, radrock, uranium, sulfur vents and ruins. Tremorzilla (beam, tameable), Nucleeper,
  Raycat, Gammaroach, Radgill, Brainiac. **Nuclear furnace**, raygun, hazmat suit — and the **nuke**: white flash,
  shockwave rings, mushroom cloud, ash, darkened sky and a crater carved over time.
- **Abyssal Chasm** — a sealed, flooded trench with tube worms, whalefalls and Deep One ruins. **Submarine** (drive,
  rise, lights, repair), diving suit, Hullbreaker, Deep One / Knight / Mage (reputation + altar trades), Mine Guardian,
  Gossamer Worm, Tripodfish, Lanternfish, Sea Pig.
- **Forlorn Hollows** — terraced canyon, guanostone, thornwood, huts and idols. Gloomoth, Underzealot (ritual summons
  the **Forsaken** boss), Watcher (possession), Corrodent, Vesper; Beholder, dreadbow.
- **Candy Cavity** — ~80 candy blocks, a soda sea, gingerbread towns and the licowitch tower. Candicorn (ride),
  Gum Worm (ride with a candy cane hook), Gummy Bear, Caramel Cube, Gingerbread Man, Gumbeeper, Caniac, Licowitch,
  Sweetish Fish; sugar rush.
- Cave tablets → spelunkery table → codex → cave book and cave maps; biome fog, ambient light, the original music and
  ambience, particles, screen shake.

Find a biome: `/alexscaves locate <biome> tp` (op), e.g. `/alexscaves locate primordial_caves tp`. Cave biomes generate
only in **new chunks**, below y=58, at least 400 blocks from spawn.

## Screenshots
| | |
|---|---|
| ![Primordial Caves](docs/images/primordial_wide_1.png) | ![Magnetic Caves robots](docs/images/magnetic_lineup.png) |
| ![Candy Cavity](docs/images/candy_cavity_wide.png) | ![Candicorn](docs/images/candy_mob_candicorn.png) |
| ![Submarine](docs/images/abyssal_submarine_lights.png) | ![Watcher in the Forlorn Hollows](docs/images/forlorn_mob_watcher.png) |
| ![Nuke sequence](docs/images/nuke_sequence.png) | |

## How to play (short)
- Stun a Tremorsaurus with a Primitive Club, then feed it Serene Salad to tame; right-click to ride, R roars.
- Feed Subterranodons trilocaris tails to tame, right-click to fly (look where you want to go).
- Raptors that eat dropped meat relax; give a relaxed raptor a Serene Salad to tame.
- Galena Gauntlet + an iron sword in the other hand: hold use, the sword flies at what you look at.
- The nuclear furnace assembles from a 2x2x2 and smelts with uranium rods.

## Requirements
- Minecraft **1.12.2** with **Forge 14.23.5.2860+** or **[Cleanroom](https://github.com/CleanroomMC/Cleanroom)**
- Nothing else: the animation code (ported from Citadel) is built in; it does not need or touch the 1.12 Citadel jar.

## Known issues
- A size-3 nuke drops FPS to ~10 for about 4 seconds.
- Deep Ones don't show held items; gum worm leap control is rough; no copper (abyssal lab / valves); no thornwood
  signs / boats; dinosaur spirit and sepia book rendering not done.
- Not tested together with other cave-worldgen mods (it wraps the cave MapGen at low priority) or on a dedicated server.
- Original shaders are not ported (1.12 has none), so some biomes look darker / flatter than in 1.20.

## Please report bugs!
Found something broken? **[Open an issue](../../issues/new?template=bug_report.md)** with your log
(`logs/latest.log`) and mod list. Every report helps.

## Credits & license
- **[Alex's Caves](https://github.com/AlexModGuy/AlexsCaves)** by **Alexthe668** (AlexModGuy), art by **Noonyeyz**, with
  credits to LudoCrypt, _Ninni, PrismaticPinky, RenRen, Gatetoh, arby698, PlummetStudios and HolidayRaptor — LGPL-3.0.
  All textures, sounds, music, models and animations are theirs.
- Animation / model helpers ported from **[Citadel](https://github.com/AlexModGuy/Citadel)** (Alexthe666, gegy1000,
  iLexiconn, paul101) — LGPL-3.0.
- This port is **LGPL-3.0** (see `LICENSE`, `LICENSE-GPL-3.0`, `NOTICE.md`). The original authors are not affiliated with it.
- Made with AI (Claude Opus 5.5), directed by Josie. Built with Claude Code and Blockbench.
