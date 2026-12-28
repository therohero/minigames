# Minigames

A Minecraft minigame server (Paper 26.3) with its own desktop control panel.

    ./start.sh

Press **Start server**. The first start asks you to accept the Minecraft EULA and downloads Paper. Then join `localhost`.
Needs Java 25. `cloudflared` is only needed for the Cloudflare option.

## Games

BedWars, SkyWars, Cookies (Solo with 8 players, Duo with 16), Pillars of Fortune, Duels (29 kits), The Bridge, Spleef, TNT Run, TNT Tag, Block Party, Death Swap, SpeedUHC (Solo and Duo with 16), Manhunt, One in the Chamber, Gun Game, Survival Games, Soup PvP, Knock FFA.

For exactly two players: Connect Four, Tic Tac Toe, Gomoku, Reversi, Memory, Quick Hit, Quake, Snowball Fight, Knockout, King of the Hill,
Paint Floor, Parkour Race, Mine Race, Target Shoot, MLG Rush, Bed Fight, Fireball Fight.

Arrows, tridents and everything else that is shot or thrown (snowballs, eggs, ender pearls, potions, fireballs, wind charges, crossbow rockets, fishing hooks) register better than in vanilla: they hit at the edge of a hitbox from any distance, hit players who run into them, and make up for the delay with which other players are shown.

Six modes are played with 1.8 combat: no attack cooldown or sweeping, and fishing rods, snowballs and eggs knock players back.
- **Survival Games**: search chests in four landscapes, with the best ones in the middle. PvP is off for 20 seconds, the chests refill once, and after 8 minutes the border closes.
- **Soup PvP**: five kits, health only comes back from mushroom stew, which heals at once. A kill refills your stew.
- **Knock FFA**: nobody takes damage. Jump down from the safe platform and knock the others off. Placed blocks vanish after 5 seconds.
- **MLG Rush**: bridge over and break the enemy bed for a point.
- **Bed Fight**: a broken bed ends the respawns, and the next kill scores.
- **Fireball Fight**: Bed Fight with fireballs, fireball jumps and TNT.

Gun Game is first to 30 kills. Each kill gives a worse weapon until you have a stick, then takes your armor away. The last kill is with a stick and no armor.

SkyWars has seven maps: Overgrown, Peaks, Dubai, Fox, Pirates, Tribes and Lyra. Players start on their island and are held there until the
match begins. PvP is off for the first 40 seconds, the chests refill every 3 minutes, a lootdrop lands in the middle and at the end the border closes in.
To add your own maps, put structure files (`.nbt`) with a structure void at or above every start into `server/plugins/Minigames/skywars/` and
restart the server. A file with the name of a built-in map replaces it.

SpeedUHC is a rebuild of GommeHD's mode as it was in 2023. Farm for 14 minutes without PvP: ores drop smelted and doubled, a whole vein breaks at once, whole trees fall and
drop apples, wooden tools come out as iron, and a diamond sword alone in the crafting grid gets Sharpness I for one level. Then everyone is
teleported together and fights inside a closing border. Health only comes back through golden apples, golden heads and potions. After 15 minutes the rest
meet in a deathmatch arena. Players vote for a scenario while waiting: Fireless, Enchantless, Shieldless, Bowless or none. In Duo, `/bp` opens the team inventory. With few players you may want shorter times, set on the panel's Games page.
Kills, wins and achievements give experience for your level (`/level`), and every kill takes a few ranking points from the victim.

SpeedUHC and Cookies have GommeHD's achievements, 31 and 34 of them: `/achievements`. Four of the Cookies ones are riddles whose solution was never published, so they cannot be earned.

In Manhunt a random runner has one life to beat the Ender Dragon. The hunters get a tracking compass, start 30 seconds later and respawn when they die.
Each match creates its own Overworld, Nether and End and deletes them afterwards.

Turn games on or off and change their settings on the panel's **Games** page. Changes apply from the next match.

Duel kits: all 9 MCTiers modes, all 12 SubTiers modes, and 8 more. The MCTiers kits follow the official testing kits. In Vanilla,
Minecart, Bed and Diamond Vanilla every player can build their own with `/kitroom`, within the kit rules of MCTiers or SubTiers. The SubTiers kits follow the kit pages on
subtiers.net. It has only rules for Bed, so that kit is made up to fit them, and it does not show the enchantments for Minecart and
Diamond Vanilla. To correct a kit, become operator, collect the items
in creative mode, then run `/mg setkit <kit>`. `/mg resetkit <kit>` goes back to the built-in one.

## Playing with friends

Open **Share**, press **Open to friends**, then **Copy address**. Friends add that address as a server in Minecraft; they need
nothing else. The address changes each time you open it. The connection runs through the free [e4mc](https://e4mc.link) relay,
which needs no account. e4mc is made for short sessions, so close it when you are done playing.

If e4mc is down, choose Cloudflare on the same page. Friends then need the join file you send them and join `localhost:25570`.

Everyone who joins through e4mc or Cloudflare appears as 127.0.0.1, so ban by name and never by IP.

## Commands

`/play [game]`, `/duel <player> [kit]`, `/accept`, `/leave`, `/spectate <player>`, `/party invite|accept|leave|list`, `/stats`, `/level [player]`, `/achievements [speeduhc|cookies]`, `/kitroom`, `/savekit`
Admins: `/mg start|stop [id]`, `/mg setkit|resetkit <kit>`

## Code

`plugin/` is the Paper plugin (one class per game, `Game.java` holds the shared lifecycle). `panel/` is the desktop app, which
bundles the plugin and installs it on every start. Server files live in `server/`.

GitHub Actions builds every push and pull request. Pushing a tag such as `v1.0.0` publishes both jars as a release.

## License

[CC0 1.0](LICENSE). Libraries bundled into the panel jar keep their own licenses.

Not affiliated with Mojang or Microsoft.
