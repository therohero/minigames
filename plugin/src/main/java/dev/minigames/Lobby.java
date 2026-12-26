package dev.minigames;

import dev.minigames.Kits.Kit;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;

import static org.bukkit.Material.*;

/** Spawn area, hotbar menus, sidebar and the kit layout editor. */
final class Lobby {
    static final int Y = 80;
    private static final String TAG = "mg_lobby_text";
    private final World w;
    /** Players rearranging a kit right now. */
    final Map<Player, String> editing = new HashMap<>();

    Lobby(World w) {
        this.w = w;
        w.setSpawnLocation(0, Y + 1, 0);
        Build b = new Build();
        // Only build once, so admins can redecorate in creative mode.
        if (w.getBlockAt(0, Y, 0).getType().isAir()) {
            b.island(0, Y, 0, 26, 12, GRASS_BLOCK, DIRT, STONE);
            b.disc(0, Y, 0, 13, SMOOTH_QUARTZ);
            b.disc(0, Y, 0, 11.5, POLISHED_DEEPSLATE);
            b.disc(0, Y, 0, 10, SMOOTH_QUARTZ);
            b.disc(0, Y, 0, 3, ORANGE_CONCRETE);
            b.disc(0, Y, 0, 1.5, SEA_LANTERN);
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * 2 * (i + .5) / 8;
                int x = (int) Math.round(12 * Math.cos(a)), z = (int) Math.round(12 * Math.sin(a));
                b.box(x, Y + 1, z, x, Y + 4, z, QUARTZ_PILLAR);
                b.set(x, Y + 5, z, SHROOMLIGHT);
                b.tree((int) Math.round(20 * Math.cos(a)), Y + 1, (int) Math.round(20 * Math.sin(a)), CHERRY_LOG, CHERRY_LEAVES);
            }
        }
        b.run(w, 0, 48, () -> {
            for (TextDisplay d : w.getEntitiesByClass(TextDisplay.class)) if (d.getScoreboardTags().contains(TAG)) d.remove();
            w.spawn(new Location(w, .5, Y + 5, 9.5), TextDisplay.class, d -> {
                d.text(U.t("<gradient:#ffb347:#ff5e62><bold>MINIGAMES</bold></gradient>\n<gray>Compass: all games   Sword: duels"));
                d.setBillboard(Display.Billboard.CENTER);
                d.addScoreboardTag(TAG);
                d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(), new org.joml.Vector3f(2, 2, 2), new org.joml.Quaternionf()));
            });
        });
    }

    Location spawn() { return new Location(w, .5, Y + 1, .5, 0, 0); }

    void send(Player p) {
        editing.remove(p);
        U.reset(p, GameMode.ADVENTURE);
        p.setWorldBorder(null);
        p.setScoreboard(Bukkit.getScoreboardManager().getNewScoreboard());
        p.teleport(spawn());
        items(p);
        board(p);
    }
    void forget(Player p) { editing.remove(p); }

    void items(Player p) {
        var inv = p.getInventory();
        inv.clear();
        if (Main.get().games.queued(p)) { inv.setItem(4, U.item(BARRIER, 1, "<red>Leave queue")); return; }
        inv.setItem(0, U.item(COMPASS, 1, "<gold><bold>Games <gray>(right-click)"));
        inv.setItem(1, U.item(DIAMOND_SWORD, 1, "<aqua><bold>Duels <gray>(right-click)"));
        inv.setItem(4, U.item(ENDER_EYE, 1, "<light_purple><bold>Spectate <gray>(right-click)"));
        inv.setItem(7, U.item(BOOK, 1, "<green><bold>Kit layouts <gray>(right-click)"));
        inv.setItem(8, U.item(PLAYER_HEAD, 1, "<yellow><bold>Stats <gray>(right-click)"));
    }

    void interact(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.CREATIVE) return;
        e.setCancelled(true);
        if (!e.getAction().isRightClick() || editing.containsKey(p)) return;
        switch (e.getMaterial()) {
            case COMPASS -> gameMenu(p);
            case DIAMOND_SWORD -> duelMenu(p);
            case ENDER_EYE -> spectateMenu(p);
            case BOOK -> layoutMenu(p);
            case PLAYER_HEAD -> stats(p);
            case BARRIER -> { Main.get().games.toLobby(p); U.msg(p, "<gray>You left the queue."); }
            default -> {}
        }
    }

    void gameMenu(Player p) {
        Menu m = new Menu("Choose a game", 6);
        int slot = 10;
        for (GameType t : Main.get().games.types.values()) {
            int n = Main.get().games.games.stream().filter(g -> g.type == t).mapToInt(g -> g.players.size()).sum();
            m.set(slot, U.item(t.icon, 1, (t.enabled ? "<gold><bold>" : "<red><strikethrough>") + t.name, t.desc, "", "Playing: <white>" + n, t.enabled ? "<yellow>Click to play" : "<red>Turned off"),
                    c -> { p.closeInventory(); Main.get().games.play(p, t.id); });
            if (++slot % 9 == 8) slot += 2;
        }
        m.open(p);
    }

    /** Lists every kit, grouped, and calls back with the click. */
    private void kitGrid(Player p, String title, String hint, java.util.function.BiConsumer<Kit, Boolean> pick) {
        Menu m = new Menu(title, 6);
        int row = 0;
        for (String group : List.of(Kits.MAIN, Kits.SUB, Kits.MORE)) {
            List<Kit> l = Main.get().kits.all().stream().filter(k -> k.group().equals(group)).toList();
            for (int i = 0; i < l.size(); i++) {
                Kit k = l.get(i);
                int waiting = Main.get().games.queues.entrySet().stream().filter(q -> q.getKey().kit().equals(k.id())).mapToInt(q -> q.getValue().stream().mapToInt(List::size).sum()).sum();
                m.set(row * 9 + i % 9 + (i / 9) * 9, U.item(k.icon(), 1, "<aqua><bold>" + k.name(), "<dark_gray>" + group, "In queue: <white>" + waiting, hint), c -> { p.closeInventory(); pick.accept(k, c.isRightClick()); });
            }
            row += (l.size() + 8) / 9;
        }
        m.open(p);
    }
    void duelMenu(Player p) { kitGrid(p, "Duels", "<yellow>Left-click 1v1, right-click 2v2", (k, right) -> Main.get().games.queue(p, k.id(), right ? 2 : 1)); }
    void challengeMenu(Player p, Player to) { kitGrid(p, "Duel " + to.getName(), "<yellow>Click to challenge", (k, r) -> Commands.challenge(p, to, k)); }
    private void layoutMenu(Player p) { kitGrid(p, "Edit a kit layout", "<yellow>Click to edit", (k, r) -> edit(p, k)); }

    private void edit(Player p, Kit k) {
        Main.get().games.detach(p);
        p.getInventory().clear();
        Main.get().kits.apply(p, k);
        editing.put(p, k.id());
        U.msg(p, "<green>Arrange your inventory, then <click:run_command:/savekit><gold><bold>[SAVE]</bold></click> <gray>or</gray> <click:run_command:/leave><red>[cancel]</click>");
    }
    void saveEdit(Player p) {
        String id = editing.get(p);
        if (id == null) { U.msg(p, "<red>You are not editing a kit."); return; }
        p.closeInventory();
        ItemStack[] now = Kits.snapshot(p);
        if (!Kits.same(now, Main.get().kits.items(Main.get().kits.get(id)))) { U.msg(p, "<red>The items no longer match the kit, so nothing was saved."); send(p); return; }
        Main.get().stats.raw(p.getUniqueId(), "layout." + id, Arrays.asList(now));
        send(p);
        U.msg(p, "<green>Layout saved.");
    }

    private void spectateMenu(Player p) {
        List<Game> l = Main.get().games.games.stream().filter(g -> g.state == Game.State.RUNNING || g instanceof Duel).limit(54).toList();
        if (l.isEmpty()) { U.msg(p, "<gray>No matches are running."); return; }
        Menu m = new Menu("Spectate", 6);
        for (int i = 0; i < l.size(); i++) {
            Game g = l.get(i);
            m.set(i, U.item(g instanceof Duel d ? d.kit.icon() : g.type.icon, 1, "<light_purple>" + g.label() + " #" + g.id, String.join(", ", g.players.stream().limit(6).map(Player::getName).toList())), c -> { p.closeInventory(); if (Main.get().games.games.contains(g)) Main.get().games.spectate(p, g); });
        }
        m.open(p);
    }

    void stats(Player p) {
        Stats s = Main.get().stats;
        UUID id = p.getUniqueId();
        U.msg(p, "<gold><bold>Your stats</bold> <gray>Wins <white>" + s.get(id, "wins.total") + "</white>  Losses <white>" + s.get(id, "losses") + "</white>  Kills <white>" + s.get(id, "kills") + "</white>  Deaths <white>" + s.get(id, "deaths")
                + "</white>  Beds <white>" + s.get(id, "beds") + "</white>  Coins <white>" + s.get(id, "coins"));
        int i = 1;
        for (var e : s.top("wins.total", 5)) U.msg(p, "<yellow>#" + i++ + " <white>" + e.getKey() + " <gray>" + e.getValue() + " wins");
    }

    void board(Player p) {
        Stats s = Main.get().stats;
        UUID id = p.getUniqueId();
        Board.update(p, "<gradient:#ffb347:#ff5e62><bold>MINIGAMES", List.of("", "<white>Online: <green>" + Bukkit.getOnlinePlayers().size(), "<white>In games: <green>" + Main.get().games.games.stream().mapToInt(g -> g.players.size()).sum(), " ",
                "<white>Wins: <yellow>" + s.get(id, "wins.total"), "<white>Kills: <yellow>" + s.get(id, "kills"), "<white>Coins: <gold>" + s.get(id, "coins")));
    }
}
