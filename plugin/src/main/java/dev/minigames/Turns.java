package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.Player;

import java.util.*;

/** Wall game in which the players take turns. */
abstract class Turns extends Wall {
    /** Side to move, 0 or 1. */
    int turn;
    /** True while the board is being shown and clicks do nothing. */
    boolean busy;
    private int timer, starter;

    Turns(GameType t, int cols, int rows, int size, Material frame, Material empty) { super(t, cols, rows, size, frame, empty); }

    /** A click by the player whose turn it is. */
    abstract void play(int c, int r);
    /** Empties the board for a new round. */
    abstract void reset();

    Player current() { return players.get(Math.min(turn, players.size() - 1)); }

    @Override void onStart() {
        super.onStart();
        reset();
        turn = starter = U.RND.nextInt(2);
        announce();
    }
    @Override final void click(Player p, int c, int r) {
        if (busy) return;
        if (p != current()) { p.sendActionBar(U.t("<red>It is not your turn.")); return; }
        play(c, r);
    }
    void announce() {
        timer = Math.max(5, type.opt("turnSeconds"));
        U.title(current(), "", "<green><bold>Your turn", 900);
        U.sound(current(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.5f);
    }
    void next() { turn = 1 - turn; announce(); }

    /** Scores the round (null for a draw) and starts another one unless that decided the match. */
    void roundOver(Player winner) {
        busy = true;
        say(winner == null ? "<yellow>This round is a draw." : name(winner) + " <yellow>wins the round!");
        point(winner);
        U.later(70, () -> {
            if (state != State.RUNNING) return;
            clear();
            reset();
            turn = starter = 1 - starter;
            busy = false;
            announce();
        });
    }
    @Override void onSecond() {
        if (busy) return;
        for (Player p : players) p.sendActionBar(U.t((p == current() ? "<green>Your turn " : "<gray>" + current().getName() + "'s turn ") + "<white>" + timer + "s"));
        if (timer-- <= 0) { say(name(current()) + " <gray>ran out of time."); next(); }
    }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>(super.lines(p));
        l.add("");
        l.add("<white>Turn: <yellow>" + current().getName());
        return l;
    }
}
