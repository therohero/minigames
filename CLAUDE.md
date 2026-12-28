# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

Needs Java 25. There is no linter; the only tests are the match tests below.

- `./gradlew build` builds both jars; this is all CI runs.
- `./gradlew :plugin:build` builds only `plugin/build/libs/Minigames.jar`.
- `./start.sh` rebuilds the panel jar if any source is newer, then opens the desktop panel. Its **Start server** button installs the bundled plugin into `server/plugins/`, overwriting the one there.

Pushing a tag such as `v1.0.0` publishes both jars as a GitHub release.

`tools/matchtest/run.sh [cookies] [solo] [duo] [maps] [old_duels] [old_ffa] [arrows] [thrown] [shot]` plays Cookies, SpeedUHC and 1.8 mode matches with simulated players and loads the SkyWars maps and shoots every kind of projectile on throwaway Paper servers (its head says what it needs) and ends with `RESULT good N bad 0` for each. It takes a few minutes because it runs two servers at a time; run it after changes to those modes, the maps, `Game`, `Events` or `Projectiles`.

To check other plugin behaviour, run it on a real Paper server. Use a copy outside the repo on another port: `server/` is the user's live server (git-ignored), with their stats and settings.

## Git

The project is on GitHub at `therohero/minigames`, which is public. Commit straight to `main` and push on your own whenever it is a good time, without waiting to be asked: for example when a feature or fix is finished, builds and has been checked. Do not push broken or half-finished work.

## Architecture

Two Gradle modules:

- `plugin/`: the Paper 26.3 plugin with all games. One flat package, `dev.minigames`.
- `panel/`: a Swing (FlatLaf) app that downloads Paper, runs it as a child process and shares it through e4mc or cloudflared (`Link` implementations). Its fat jar contains the plugin jar under `bundled/`.

**Panel and plugin** talk over loopback HTTP. `Server` (panel) picks a free port and a random token and passes them as `MINIGAMES_PORT` and `MINIGAMES_TOKEN`; `Control` (plugin) serves `/state` and `/action`, running each request on the main thread. Without those variables the plugin runs with no control API. A new panel feature usually needs changes in both `Control` and `Window`.

**Matches.** `Game` owns the lifecycle (BUILDING, WAITING, STARTING, RUNNING, ENDING), joining, spectating, borders, kills and wins. Subclasses supply `build`, `spawn`, `onStart`, optional hooks, and rule fields such as `hunger`, `regen` and `oldPvp`. Two-player games extend `Versus` (points, instant respawn, time limit); `Wall` adds a clickable grid and `Turns` adds turns on top of it.

**Registering games.** Every game is a `GameType` in the `Manager` constructor, with its settings as name/default pairs. Those settings are saved in the config and appear in the panel's Games page automatically; allowed ranges are checked in `Control.act`. Duels are the exception: they start from the queue in `Manager` with explicit teams, not through the factory.

**Arenas.** Matches share worlds. Each claims a slot centred on `x = slot * 1024` (`ox`), and slots are never reused while the server runs, so arenas are not cleaned up. Use `Game.at(...)` for coordinates relative to the arena centre. `build` only records blocks in a `Build`, which places them over several ticks. Manhunt creates its own worlds per match, Death Swap uses the normal terrain of `mg_swap` and SpeedUHC that of `mg_uhc`.

**Scenery.** `Scene` is the decorating kit on top of `Build` (trees, huts, islets, themed land with `surround`); call `done()` once at the end, which also joins fences, walls and panes. Scenery belongs outside the border, at most `Scene.REACH` blocks beyond `radius`, because only that area is loaded while building. Inside the border keep spawns, sizes and sight lines free. The lobby is only built in a world that has none, so changes there do not reach existing servers.

**SkyWars maps.** `SkyMap` loads the built-in structure files (`plugin/src/main/resources/skywars/*.nbt`) and those in `plugins/Minigames/skywars/`, where a file with the same name wins; each match picks one at random and only then loads it, because loading blocks the server for up to a second or two. If none has enough starts, `SkyWars.build` generates islands. The structure's centre is the arena centre and a structure void marks each start; the player stands on the ground below it. Chest tiers and ore spots follow from the distance to those. Ores are only hidden in the rock for kinds the map does not already have. Loot weights in `SkyWars.LOOT` are counts from 27 opened GommeHD chests. The built-in maps are our own: `python3 tools/skywars_maps.py plugin/src/main/resources/skywars [map...]` builds and checks them, with the building kit in `tools/mapkit.py`. Never edit the `.nbt` files by hand, and never commit maps made by others (GommeHD's, for example) to this public repo.

**Cookies.** A rebuild of GommeHD's removed team mode in its last state (Minecraft 1.20, 2023): `Cookies` is the match, `CookieShop` the villagers' menus, prices and texts, `CookieMachine` the machines. It is registered twice, as `cookies_solo` (8 x 1) and `cookies_duo` (8 x 2). Its texts are the German originals, unlike the rest of the plugin. Follow the original instead of rebalancing; comments with "assumed" mark what no source states. Cookies are balances (own and team account), and dropped cookie items are collected by `Cookies.onTick`, not by vanilla pickup.

**SpeedUHC.** A rebuild of GommeHD's mode in its last state (Minecraft 1.20, 2023), registered as `speeduhc_solo` (16 x 1) and `speeduhc_duo` (8 x 2): `SpeedUhc` is the match and its phases, `UhcDrops` the drops and recipes, `UhcWorld` the extra ores and the Nether structures. Its texts are German, and as with Cookies, "assumed" marks what no source states. It plays in `mg_uhc`, which is deleted and created anew at every start; unlike in the other worlds its chunks are saved when they unload, so that a match keeps its changes. For the deathmatch the match moves to a second slot in the arena world (`w`, `slot` and `ox` change). Never load its terrain synchronously: ask for the chunks early and wait, as `fightPlacesLoaded` does.

**1.8 modes.** `BedDuel` is MLG Rush, Bed Fight and Fireball Fight; `OldFfa` is the base of `KnockFfa` and `SoupFfa`; `SurvivalGames` stands alone. `oldPvp` removes the attack cooldown and sweeping, `oldRods` brings back the knockback of rods, snowballs and eggs. `U.reset` puts the cooldown back, so set `ATTACK_SPEED` again after every respawn.

**Achievements.** `Feats` holds GommeHD's achievements for SpeedUHC and Cookies, and SpeedUHC's levels and ranking points, all in `stats.yml`. The matches report what happens with `reach`, `add` (counts over all rounds) and `addNew`. Four Cookies achievements are riddles nobody has solved: they are listed but cannot be earned, so do not invent a solution. In `Game.death`, `fatal` is the hit that kills; `getLastDamageCause` is the one before it, because deaths are cancelled.

**Events.** `Events` is the main listener: it finds the match for a player or location through `Manager` and calls the hooks on `Game`. Put game rules in those hooks rather than in new listeners. Deaths are intercepted before they happen and become `Game.death`, so vanilla death logic does not run.

**Projectiles.** `Projectiles` corrects everything shot or thrown in all games (only rockets not shot from a crossbow are left out): full hitbox margin from the first tick, hits when a player runs into a projectile between ticks, and a rewind of 2 to 4 ticks (by the shooter's ping) for targets the shooter's client draws late. It relies on the tick order packets, scheduler, projectiles. A hit it causes itself first moves the projectile there (`strike`), because explosions, splashes and pearls work from its position.

**Text** is MiniMessage, through `U.t` and `U.msg`. `U.reset` returns a player to a clean state between phases.

## Duel kits

- `Kits` defines every kit as a 41-slot array: 0-8 hotbar, 9-35 inventory from the top row, 36-39 boots to helmet, 40 offhand. `Flag`s set the match rules, for example `BUILD` for placing and breaking blocks.
- `/mg setkit` overrides a built-in kit in `kits.yml`. Player layouts are saved in `stats.yml` and are used only if they still hold exactly the kit's items.
- Kits with `Flag.CUSTOM` (Vanilla, Minecart, Bed, Diamond Vanilla) can be built by players in `KitRoom`. Each needs an entry in `KitRules`, which is checked when an item is taken, on save, and again when the kit is given.
- MCTiers and SubTiers kits must match the official ones, not be approximated. SubTiers publishes them at `subtiers.net/rankings/<mode>/info` (the text is in the page's JavaScript, not the HTML). Comments in `Kits` mark what the source does not specify.
- `plugin/src/main/resources/items-1.15.txt` lists the items allowed by Diamond Vanilla's "before 1.16" rule. Every line must be a current `Material` name, or `KitRules` fails to load.
