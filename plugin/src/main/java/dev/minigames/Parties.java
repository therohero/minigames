package dev.minigames;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;

/** Parties are lists whose first member is the leader. */
final class Parties {
    private final Map<Player, List<Player>> of = new HashMap<>();
    private final Map<Player, Player> invites = new HashMap<>();

    /** The player's party, or just the player. */
    List<Player> of(Player p) { return of.getOrDefault(p, List.of(p)); }
    boolean leads(Player p) { return of(p).getFirst() == p; }

    void command(Player p, String[] a) {
        switch (a.length == 0 ? "help" : a[0].toLowerCase()) {
            case "accept" -> {
                Player from = invites.remove(p);
                if (from == null || !from.isOnline()) { U.msg(p, "<red>You have no open party invite."); return; }
                leave(p);
                List<Player> l = of.computeIfAbsent(from, k -> new ArrayList<>(List.of(from)));
                l.add(p);
                of.put(p, l);
                l.forEach(m -> U.msg(m, "<light_purple>" + p.getName() + " joined the party."));
            }
            case "leave" -> { if (of.containsKey(p)) leave(p); else U.msg(p, "<red>You are not in a party."); }
            case "list" -> U.msg(p, "<light_purple>Party: <white>" + String.join(", ", of(p).stream().map(Player::getName).toList()));
            case "invite" -> { if (a.length > 1) invite(p, a[1]); else U.msg(p, "<red>Use /party invite <white>player"); }
            case "help" -> U.msg(p, "<light_purple>/party invite, accept, leave, list");
            default -> invite(p, a[0]);
        }
    }

    private void invite(Player p, String name) {
        Player to = Bukkit.getPlayerExact(name);
        if (to == null || to == p) { U.msg(p, "<red>That player is not online."); return; }
        if (!leads(p)) { U.msg(p, "<red>Only the party leader can invite."); return; }
        invites.put(to, p);
        U.msg(p, "<light_purple>Invited " + to.getName() + ".");
        U.msg(to, "<light_purple>" + p.getName() + " invited you to a party. <click:run_command:/party accept><green><bold>[JOIN]</bold></click>");
    }

    void leave(Player p) {
        List<Player> l = of.remove(p);
        if (l == null) return;
        l.remove(p);
        l.forEach(m -> U.msg(m, "<light_purple>" + p.getName() + " left the party."));
        U.msg(p, "<light_purple>You left the party.");
        if (l.size() == 1) of.remove(l.getFirst());
    }

    void quit(Player p) { leave(p); invites.remove(p); invites.values().remove(p); }
}
