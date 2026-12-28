package dev.minigames;

import dev.minigames.Kits.Kit;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.*;

final class Commands implements TabExecutor {
    private record Challenge(Player from, String kit, long at) {}
    private static final Map<UUID, Challenge> CHALLENGES = new HashMap<>();
    private final Main main;
    Commands(Main m) { main = m; }

    static void challenge(Player p, Player to, Kit k) {
        if (!to.isOnline()) { U.msg(p, "<red>That player left."); return; }
        CHALLENGES.put(to.getUniqueId(), new Challenge(p, k.id(), System.currentTimeMillis()));
        U.msg(p, "<green>Challenged " + to.getName() + " to <white>" + k.name());
        U.msg(to, "<gold>" + p.getName() + " challenges you to <white>" + k.name() + "</white>. <click:run_command:/accept><green><bold>[ACCEPT]</bold></click>");
    }

    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (c.getName().equals("mg")) return admin(s, a);
        if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
        switch (c.getName()) {
            case "play" -> { if (a.length > 0) main.games.play(p, a[0].toLowerCase()); else if (main.games.of(p) == null) main.lobby.gameMenu(p); else U.msg(p, "<red>Use /leave first."); }
            case "duel" -> {
                if (a.length == 0) { main.lobby.duelMenu(p); return true; }
                Player to = Bukkit.getPlayerExact(a[0]);
                if (to == null || to == p) { U.msg(p, "<red>That player is not online."); return true; }
                Kit k = a.length > 1 ? main.kits.get(a[1].toLowerCase()) : null;
                if (k == null) main.lobby.challengeMenu(p, to); else challenge(p, to, k);
            }
            case "accept" -> {
                Challenge ch = CHALLENGES.remove(p.getUniqueId());
                if (ch == null || !ch.from.isOnline() || System.currentTimeMillis() - ch.at > 60_000) U.msg(p, "<red>No open challenge.");
                else if (main.games.of(ch.from) != null) U.msg(p, "<red>" + ch.from.getName() + " is in a game right now.");
                else main.games.duel(ch.kit, List.of(ch.from), List.of(p));
            }
            case "leave" -> main.games.toLobby(p);
            case "spectate" -> {
                Player to = a.length == 0 ? null : Bukkit.getPlayerExact(a[0]);
                Game g = to == null ? null : main.games.of(to);
                if (g == null || g.state != Game.State.RUNNING) U.msg(p, "<red>That player is not in a running game."); else if (g.players.contains(p)) U.msg(p, "<red>You are already in that game."); else main.games.spectate(p, g);
            }
            case "bp" -> { if (main.games.of(p) instanceof SpeedUhc g) g.backpack(p); else U.msg(p, "<red>There is a team inventory only in SpeedUHC Duo."); }
            case "level" -> {
                org.bukkit.OfflinePlayer of = a.length == 0 ? p : Bukkit.getOfflinePlayerIfCached(a[0]);
                if (of == null) U.msg(p, "<red>That player has never been here."); else Feats.show(p, of);
            }
            case "achievements" -> Feats.menu(p, a.length > 0 && a[0].equalsIgnoreCase("cookies") || a.length == 0 && main.games.of(p) instanceof Cookies ? Feats.Mode.COOKIES : Feats.Mode.SPEEDUHC);
            case "party" -> main.parties.command(p, a);
            case "stats" -> main.lobby.stats(p);
            case "kitroom" -> main.lobby.kitRoom(p, a.length > 0 ? a[0].toLowerCase() : null);
            case "savekit" -> main.lobby.saveEdit(p);
            default -> { return false; }
        }
        return true;
    }

    private boolean admin(CommandSender s, String[] a) {
        String sub = a.length == 0 ? "" : a[0].toLowerCase();
        Player p = s instanceof Player x ? x : null;
        switch (sub) {
            case "start", "stop" -> {
                Game g = a.length > 1 && a[1].matches("\\d{1,8}") ? main.games.byId(Integer.parseInt(a[1])) : p == null ? null : main.games.of(p);
                if (g == null) s.sendMessage(U.t("<red>No such game.")); else if (sub.equals("start")) g.start(); else g.close();
            }
            case "setkit" -> {
                if (p == null || a.length < 2 || main.kits.get(a[1]) == null) { s.sendMessage(U.t("<red>In game: /mg setkit <white>kit</white>, uses your current inventory.")); return true; }
                main.kits.override(a[1], p);
                U.msg(p, "<green>Kit " + a[1] + " now matches your inventory.");
            }
            case "resetkit" -> { if (a.length > 1 && main.kits.get(a[1]) != null) { main.kits.override(a[1], null); s.sendMessage(U.t("<green>Kit reset.")); } }
            default -> s.sendMessage(U.t("<yellow>/mg start [id], stop [id], setkit KIT, resetkit KIT"));
        }
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        Collection<String> l = switch (c.getName() + a.length) {
            case "play1" -> main.games.types.keySet();
            case "duel2" -> main.kits.all().stream().map(Kit::id).toList();
            case "achievements1" -> List.of("speeduhc", "cookies");
            case "duel1", "spectate1", "party2", "level1" -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
            case "party1" -> List.of("invite", "accept", "leave", "list");
            case "kitroom1" -> Arrays.stream(KitRules.values()).map(r -> r.kit).toList();
            case "mg1" -> List.of("start", "stop", "setkit", "resetkit");
            case "mg2" -> a[0].endsWith("kit") ? main.kits.all().stream().map(Kit::id).toList() : List.of();
            default -> List.of();
        };
        return l.stream().filter(x -> x.toLowerCase().startsWith(a[a.length - 1].toLowerCase())).toList();
    }
}
