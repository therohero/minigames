package dev.minigames;

import dev.minigames.Kits.*;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Bed;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.*;

/** Kit fight between two teams, optionally over several rounds. */
final class Duel extends Game {
    private static final int FLOOR = 72;
    final Kit kit;
    private final List<Player> all = new ArrayList<>();
    private final int[] score = new int[2];
    private final Map<Player, Integer> hits = new HashMap<>();
    private boolean switching;

    Duel(GameType t, Kit k, List<Player> a, List<Player> b) {
        super(t);
        kit = k;
        frozenStart = true;
        oldPvp = k.has(Flag.OLD_PVP);
        hunger = k.has(Flag.HUNGER);
        regen = !k.has(Flag.NO_REGEN);
        fallDamage = !k.has(Flag.SUMO);
        radius = k.has(Flag.SUMO) ? 16 : k.has(Flag.BIG) ? 90 : 45;
        maxY = k.has(Flag.BIG) ? 250 : 130;
        all.addAll(a);
        all.addAll(b);
        for (Player p : a) team.put(p, 0);
        for (Player p : b) team.put(p, 1);
        for (Player p : all) { players.add(p); alive.add(p); seat.put(p, all.indexOf(p)); U.msg(p, "<green>Match found: <white>" + label()); }
    }

    @Override String label() { return kit.name(); }
    @Override boolean open() { return false; }
    @Override boolean hasTeams() { return true; }
    @Override NamedTextColor color(int t) { return t == 0 ? NamedTextColor.RED : NamedTextColor.BLUE; }

    @Override void build(Build b) {
        if (kit.has(Flag.SUMO)) {
            killY = FLOOR - 4;
            Scene s = new Scene(b);
            for (int d = 1; d <= 6; d++) s.disc(0, FLOOR - d, 0, 7.4 - d * d * .17, d == 1 ? Material.SMOOTH_QUARTZ : d < 4 ? Material.PRISMARINE_BRICKS : Material.DARK_PRISMARINE);
            s.disc(0, FLOOR, 0, 7.4, Material.LIGHT_BLUE_CONCRETE);
            s.disc(0, FLOOR, 0, 5.9, Material.WHITE_CONCRETE);
            s.ring(0, FLOOR, 0, 3.4, 4.2, Material.CYAN_CONCRETE);
            s.box(0, FLOOR, -1, 0, FLOOR, 1, Material.LIGHT_BLUE_CONCRETE); s.box(-1, FLOOR, 0, 1, FLOOR, 0, Material.LIGHT_BLUE_CONCRETE);
            for (int i = 0; i < 6; i++) s.chain((int) Math.round(5 * Math.cos(Math.PI * i / 3)), FLOOR - 3, (int) Math.round(5 * Math.sin(Math.PI * i / 3)), 2 + i % 2 * 2, Material.LANTERN);
            s.islets(Scene.Theme.CHERRY, 8, 23, 29, FLOOR - 9, FLOOR + 3);
            for (int z : new int[]{-24, 24}) { s.box(-6, FLOOR - 1, z - 1, 6, FLOOR, z + 2, Material.PRISMARINE_BRICKS); s.torii(0, FLOOR + 1, z); }
            s.done();
            return;
        }
        int depth = kit.has(Flag.BIG) ? 2 : 9, r = radius;
        killY = FLOOR - depth - 3;
        b.box(-r, FLOOR - depth, -r, r, FLOOR - depth, r, Material.BEDROCK);
        if (depth > 4) b.box(-r, FLOOR - depth + 1, -r, r, FLOOR - 3, r, Material.STONE);
        b.box(-r, FLOOR - (depth > 4 ? 2 : 1), -r, r, FLOOR - 1, r, Material.DIRT);
        Scene s = new Scene(b);
        Scene.Theme theme = new Scene.Theme[]{Scene.Theme.MEADOW, Scene.Theme.BIRCH, Scene.Theme.CHERRY, Scene.Theme.PINES}[U.RND.nextInt(4)];
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) { // flat ground in natural patches; nothing stands on it
            double n = s.noise(x, z, 7, 20);
            b.set(x, FLOOR, z, n > .74 ? Scene.any(Material.COARSE_DIRT, Material.PODZOL, Material.GRASS_BLOCK) : n < .16 ? Scene.any(Material.PODZOL, Material.GRASS_BLOCK) : Material.GRASS_BLOCK);
        }
        s.surround(theme, r, FLOOR, false);
        if (kit.has(Flag.BIG)) for (int i = 0; i < 8; i++) { // towers to take off from
            Location l = ring(i, 8, 60, 0);
            b.box((int) l.getX() - ox - 1, FLOOR + 1, l.getBlockZ() - 1, (int) l.getX() - ox + 1, FLOOR + 25, l.getBlockZ() + 1, Material.STONE_BRICKS);
            int x = (int) l.getX() - ox, z = l.getBlockZ();
            for (int y = 1; y <= 25; y++) for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) if (a != 0 && c != 0) b.set(x + a, FLOOR + y, z + c, y % 6 == 0 ? Material.CHISELED_STONE_BRICKS : Material.POLISHED_ANDESITE); else if (Scene.chance(.25)) b.set(x + a, FLOOR + y, z + c, Scene.any(Material.MOSSY_STONE_BRICKS, Material.CRACKED_STONE_BRICKS));
            for (int e = -1; e <= 1; e++) for (int q : new int[]{1, 24}) { // a foot and a collar
                s.stairs(x + e, FLOOR + q, z - 2, Material.STONE_BRICK_STAIRS, org.bukkit.block.BlockFace.SOUTH, q > 1); s.stairs(x + e, FLOOR + q, z + 2, Material.STONE_BRICK_STAIRS, org.bukkit.block.BlockFace.NORTH, q > 1);
                s.stairs(x - 2, FLOOR + q, z + e, Material.STONE_BRICK_STAIRS, org.bukkit.block.BlockFace.EAST, q > 1); s.stairs(x + 2, FLOOR + q, z + e, Material.STONE_BRICK_STAIRS, org.bukkit.block.BlockFace.WEST, q > 1);
            }
        }
        s.done();
    }

    @Override Location spawn(int s) {
        int t = s < all.size() ? team.getOrDefault(all.get(s), s % 2) : 0;
        double x = (kit.has(Flag.SUMO) ? 4 : 18) * (t == 0 ? -1 : 1) + .5;
        return facing(x, FLOOR + 1, .5 + (s % 2 == 0 ? 0 : 2) * (all.size() > 2 ? 1 : 0));
    }

    @Override void onBuilt() { state = State.STARTING; countdown = 5; }
    @Override void onWait(Player p) {
        p.getInventory().clear();
        Main.get().kits.apply(p, kit);
    }

    @Override void second() {
        if (state == State.STARTING && countdown > 0 && alive.stream().map(team::get).distinct().count() < 2) { // someone left early
            state = State.RUNNING;
            checkEnd();
            return;
        }
        super.second();
    }

    @Override void start() {
        // Unlike other games the kit is already on, so only switch the state.
        if (state != State.STARTING) return;
        state = State.RUNNING;
        for (Player p : players) {
            p.setGameMode(GameMode.SURVIVAL);
            p.setLevel(0);
            if (oldPvp) U.attr(p, Attribute.ATTACK_SPEED, 1024);
            if (kit.has(Flag.COMBO)) p.setMaximumNoDamageTicks(3);
            U.title(p, "<green><bold>FIGHT!", "", 600);
            U.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.4f);
        }
        onStart();
        refreshColors();
    }
    @Override void onStart() {}

    @Override void onSecond() { if (time >= type.opt("maxMinutes") * 60) win(List.of()); }

    @Override boolean breakOk(Player p, Block b) { return kit.has(Flag.BUILD) && b.getType() != Material.BEDROCK; }
    @Override boolean placeOk(Player p, Block b) { return kit.has(Flag.BUILD); }
    @Override void explode(List<Block> blocks) { if (!kit.has(Flag.BUILD)) blocks.clear(); else blocks.removeIf(b -> outside(b.getLocation().add(.5, 0, .5), 0)); }

    @Override void interact(PlayerInteractEvent e) {
        // Ender chests keep their items between matches, which would get around the kit rules.
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock().getType() == Material.ENDER_CHEST) e.setUseInteractedBlock(Event.Result.DENY);
        // Beds only explode in the Nether, so this kit does it by hand.
        if (kit.has(Flag.BEDS) && e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock().getBlockData() instanceof Bed bed && !e.getPlayer().isSneaking()) {
            e.setUseInteractedBlock(Event.Result.DENY);
            e.setUseItemInHand(Event.Result.DENY);
            Block b = e.getClickedBlock();
            Block other = b.getRelative(bed.getPart() == Bed.Part.HEAD ? bed.getFacing().getOppositeFace() : bed.getFacing());
            Location head = (bed.getPart() == Bed.Part.HEAD ? b : other).getLocation().add(.5, .5, .5);
            b.setType(Material.AIR, false);
            other.setType(Material.AIR, false);
            w.createExplosion(head, 5f, true, true, e.getPlayer());
        }
    }

    @Override boolean damage(Player v, Player a, EntityDamageEvent e) {
        if (kit.has(Flag.SUMO)) { e.setDamage(0); return true; }
        if (kit.has(Flag.BOXING)) {
            e.setDamage(0);
            if (a != null && a != v && hits.merge(a, 1, Integer::sum) >= 100) U.later(1, () -> { if (state == State.RUNNING && alive.contains(v)) death(v, a); });
            return a != null;
        }
        return true;
    }

    @Override void death(Player p, Player killer) {
        if (killer == null && all.size() == 2) killer = players.stream().filter(o -> o != p).findFirst().orElse(null);
        if (killer != null && killer != p) say("<gray>" + killer.getName() + " had <red>" + Math.round(killer.getHealth() * 5) / 10.0 + "❤</red> left.");
        super.death(p, killer);
    }

    @Override void checkEnd() {
        if (state != State.RUNNING || switching || alive.stream().map(team::get).distinct().count() > 1) return;
        if (alive.isEmpty()) { win(List.of()); return; }
        int t = team.get(alive.iterator().next());
        score[t]++;
        List<Player> won = players.stream().filter(p -> team.get(p) == t).toList();
        boolean opponentsLeft = players.size() > won.size();
        if (score[t] >= type.opt("firstTo") || !opponentsLeft) { win(won); return; }
        say("<yellow>Round to " + name(won.getFirst()) + "<yellow>. Score <red>" + score[0] + " <gray>- <blue>" + score[1]);
        switching = true;
        U.later(40, this::nextRound);
    }

    /** Fresh arena for every round, so broken terrain never carries over. */
    private void nextRound() {
        if (state != State.RUNNING) return;
        int old = slot;
        create(() -> {
            switching = false;
            state = State.STARTING;
            countdown = 3;
            hits.clear();
            alive.clear();
            alive.addAll(players);
            for (Player p : players) toWait(p);
            for (Player p : specs) { p.teleport(at(.5, FLOOR + 12, .5)); showBorder(p); }
            freeSlot(old);
        });
    }

    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>();
        for (Player o : players) l.add(name(o) + " " + (alive.contains(o) ? "<red>" + Math.round(o.getHealth() / 2 * 10) / 10.0 + "❤ <dark_gray>" + o.getPing() + "ms" : "<dark_gray>dead"));
        if (kit.has(Flag.BOXING)) for (Player o : players) l.add("<white>Hits " + o.getName() + ": <green>" + hits.getOrDefault(o, 0) + "/100");
        if (type.opt("firstTo") > 1) l.add("<white>Score: <red>" + score[0] + " <gray>- <blue>" + score[1]);
        return l;
    }
}
