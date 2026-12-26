# Minigames

A Minecraft minigame server (Paper 26.3) with its own desktop control panel.

    ./start.sh

Press **Start server**. The first start asks you to accept the Minecraft EULA and downloads Paper. Then join `localhost`.
Needs Java 25. `cloudflared` is only needed for the Cloudflare option.

## Games

BedWars, SkyWars, Pillars of Fortune, Duels (28 kits), The Bridge, Spleef, TNT Run, TNT Tag, Block Party, Death Swap, Manhunt, One in the Chamber, Gun Game.

For exactly two players: Connect Four, Tic Tac Toe, Gomoku, Reversi, Memory, Quick Hit, Quake, Snowball Fight, Knockout, King of the Hill,
Paint Floor, Parkour Race, Mine Race, Target Shoot.

Gun Game is first to 30 kills. Each kill gives a worse weapon until you have a stick, then takes your armor away. The last kill is with a stick and no armor.

In Manhunt a random runner has one life to beat the Ender Dragon. The hunters get a tracking compass, start 30 seconds later and respawn when they die.
Each match creates its own Overworld, Nether and End and deletes them afterwards.

Turn games on or off and change their settings on the panel's **Games** page. Changes apply from the next match.

Duel kits: all 8 MCTiers modes, all 12 SubTiers modes, and 8 more. To correct a kit, become operator, collect the items
in creative mode, then run `/mg setkit <kit>`. `/mg resetkit <kit>` goes back to the built-in one.

## Playing with friends

Open **Share**, press **Open to friends**, then **Copy address**. Friends add that address as a server in Minecraft; they need
nothing else. The address changes each time you open it. The connection runs through the free [e4mc](https://e4mc.link) relay,
which needs no account. e4mc is made for short sessions, so close it when you are done playing.

If e4mc is down, choose Cloudflare on the same page. Friends then need the join file you send them and join `localhost:25570`.

Everyone who joins through e4mc or Cloudflare appears as 127.0.0.1, so ban by name and never by IP.

## Commands

`/play [game]`, `/duel <player> [kit]`, `/accept`, `/leave`, `/spectate <player>`, `/party invite|accept|leave|list`, `/stats`
Admins: `/mg start|stop [id]`, `/mg setkit|resetkit <kit>`

## Code

`plugin/` is the Paper plugin (one class per game, `Game.java` holds the shared lifecycle). `panel/` is the desktop app, which
bundles the plugin and installs it on every start. Server files live in `server/`.

GitHub Actions builds every push and pull request. Pushing a tag such as `v1.0.0` publishes both jars as a release.

## License

[CC0 1.0](LICENSE). Libraries bundled into the panel jar keep their own licenses.

Not affiliated with Mojang or Microsoft.
