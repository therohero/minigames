package dev.minigames;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.*;
import org.bukkit.block.data.type.Bed;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.Event;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.*;

/** The 1.8 duels around two beds. In MLG Rush reaching the bed scores; in the others it only stops the respawns, and the last kill scores. */
final class BedDuel extends Versus {
    enum Mode { MLG, BEDFIGHT, FIREBALL }
    private static final int F = 70;
    private final Mode mode;
    /** Where a base begins and ends, its half width, and the x of the spawn and of the bed's foot. */
    private final int from, to, half, spawnX, bedX;
    private final boolean[] bed = {true, true};
    private int round;
    private long lockedUntil;

    BedDuel(GameType t, Mode m) {
        super(t);
        mode = m;
        boolean mlg = m == Mode.MLG;
        from = mlg ? 12 : m == Mode.BEDFIGHT ? 18 : 16;
        to = from + (mlg ? 8 : 14);
        half = mlg ? 3 : 6;
        spawnX = from + (mlg ? 2 : 3);
        bedX = from + (mlg ? 5 : 9);
        radius = to + 8;
        killY = F - (mlg ? 10 : 16);
        maxY = F + 9;
        pvp = true; oldPvp = true; oldRods = true;
    }

    // ---- arena ----
    @Override void build(Build b) {
        Scene s = new Scene(b);
        for (int i = -1; i <= 1; i += 2) {
            Material c = i < 0 ? Material.RED_CONCRETE : Material.BLUE_CONCRETE, soft = i < 0 ? Material.RED_TERRACOTTA : Material.BLUE_TERRACOTTA, glass = i < 0 ? Material.RED_STAINED_GLASS : Material.BLUE_STAINED_GLASS;
            for (int x = from; x <= to; x++) for (int z = -half; z <= half; z++) {
                boolean edge = x == from || x == to || Math.abs(z) == half;
                s.set(i * x, F, z, edge ? c : x == spawnX && z == 0 ? glass : Math.abs(z) < 2 && x > spawnX ? soft : Scene.any(Material.SMOOTH_STONE, Material.SMOOTH_STONE, Material.POLISHED_ANDESITE));
                int in = Math.min(Math.min(x - from, to - x), half - Math.abs(z)); // a keel below
                for (int q = 1; q <= 1 + in * 2; q++) s.set(i * x, F - q, z, q == 1 ? Material.POLISHED_DEEPSLATE : q < 4 ? soft : Scene.any(Material.STONE, Material.ANDESITE, Material.DEEPSLATE));
            }
            s.set(i * spawnX, F - 1, 0, Material.SEA_LANTERN);
            for (int z : new int[]{-half, half}) s.chain(i * to, F - 1, z, 2, Material.LANTERN);
        }
        if (mode == Mode.BEDFIGHT) {
            for (int d = 0; d <= 4; d++) s.disc(0, F - d, 0, 4.3 - d * .8, d == 0 ? Material.SMOOTH_STONE : Material.DEEPSLATE);
            s.ring(0, F, 0, 3.3, 4.3, Material.YELLOW_CONCRETE);
            s.set(0, F, 0, Material.OCHRE_FROGLIGHT);
        }
        Scene.Theme theme = switch (mode) { case MLG -> Scene.Theme.DESERT; case BEDFIGHT -> Scene.Theme.MEADOW; case FIREBALL -> Scene.Theme.BADLANDS; };
        for (int k = 0; k < 10; k++) { // rocks beyond all four edges of the border
            int along = (int) ((U.RND.nextDouble() * 2 - 1) * radius * .9), out = (k % 2 == 0 ? 1 : -1) * (radius + 7 + U.RND.nextInt(4)), y = F - 12 + U.RND.nextInt(14);
            if (k < 6) along = (k / 2 - 1) * radius * 2 / 3 + U.RND.nextInt(5) - 2;
            s.islet(k < 6 ? along : out, y, k < 6 ? out : along, 3 + U.RND.nextDouble() * 2.5, theme);
        }
        s.done();
    }
    private static int sign(int side) { return side == 0 ? -1 : 1; }
    private Block bedBlock(int side, int part) { return at(sign(side) * (bedX + part), F + 1, 0).getBlock(); }
    /** The side whose bed this is, or -1. */
    private int bedOf(Block b) {
        for (int s = 0; s < 2; s++) if (b.equals(bedBlock(s, 0)) || b.equals(bedBlock(s, 1))) return s;
        return -1;
    }
    /** Removes everything players placed and puts the beds and their cover back. */
    private void restore() {
        for (Block b : placed) b.setType(Material.AIR, false);
        placed.clear();
        w.getNearbyEntities(at(.5, F, .5), radius + 10, 60, radius + 10, e -> !(e instanceof Player)).forEach(Entity::remove);
        for (int side = 0; side < 2; side++) {
            bed[side] = true;
            for (int part = 0; part < 2; part++) {
                Bed d = (Bed) (side == 0 ? Material.RED_BED : Material.BLUE_BED).createBlockData();
                d.setPart(part == 0 ? Bed.Part.FOOT : Bed.Part.HEAD);
                d.setFacing(side == 0 ? BlockFace.WEST : BlockFace.EAST);
                bedBlock(side, part).setBlockData(d, false);
            }
            if (mode == Mode.MLG) continue;
            for (int x = -2; x <= 3; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y <= 2; y++) {
                int far = Math.max(0, x > 0 ? x - 1 : -x) + Math.abs(z) + y;
                if (far == 0 || far > 2) continue;
                Block b = at(sign(side) * (bedX + x), F + 1 + y, z).getBlock();
                b.setType(far == 2 ? wool(side) : mode == Mode.BEDFIGHT ? Material.OAK_PLANKS : Material.END_STONE, false);
                placed.add(b);
            }
        }
    }
    private static Material wool(int side) { return side == 0 ? Material.RED_WOOL : Material.BLUE_WOOL; }

    @Override Location spawn(int s) { return facing(sign(s % 2) * spawnX + .5, F + 1, .5); }
    @Override Location home(Player p) { return spawn(side(p)); } // seats can be swapped when somebody left while waiting
    @Override void onBuilt() { restore(); }
    @Override void onStart() { nextRound(); }

    // ---- rounds ----
    private void nextRound() {
        round++;
        restore();
        lockedUntil = System.currentTimeMillis() + (mode == Mode.MLG ? 1000 : 3000);
        for (Player p : players) {
            respawn(p);
            if (mode != Mode.MLG) U.title(p, "", "<yellow>Go in 3 seconds", 2000);
        }
    }
    private void score(Player p) {
        if (p != null) say(name(p) + " <yellow>scored! <gray>" + String.join(" <dark_gray>- <gray>", players.stream().map(o -> o.getName() + " <white>" + (points(o) + (o == p ? 1 : 0))).toList()));
        point(p);
        if (state == State.RUNNING) nextRound();
    }
    @Override void death(Player p, Player killer) {
        creditKill(p, killer);
        if (mode == Mode.MLG) { respawn(p); return; }
        int side = side(p);
        say(name(p) + (killer == null || killer == p ? " <gray>died." : " <gray>was killed by " + name(killer) + "<gray>.") + (bed[side] ? "" : " <aqua><bold>FINAL KILL!"));
        if (!bed[side]) { score(other(p)); return; }
        int now = round;
        U.reset(p, GameMode.SPECTATOR);
        p.teleport(home(p).add(0, 7, 0));
        U.title(p, "<red><bold>YOU DIED", "<yellow>Back in 3 seconds", 2000);
        U.later(60, () -> { if (state == State.RUNNING && round == now && players.contains(p)) respawn(p); });
    }

    // ---- kit ----
    @Override void equip(Player p) {
        int side = side(p);
        var inv = p.getInventory();
        U.attr(p, Attribute.ATTACK_SPEED, 1024);
        ItemStack pick = tool(Material.STONE_PICKAXE), axe = tool(Material.STONE_AXE), shears = U.unbreakable(U.of(Material.SHEARS)), sword = U.unbreakable(U.of(Material.STONE_SWORD)), wool = U.of(wool(side), 64);
        switch (mode) {
            case MLG -> inv.addItem(U.ench(U.of(Material.STICK), Enchantment.KNOCKBACK, 1), tool(Material.IRON_PICKAXE), U.of(Material.SANDSTONE, 64));
            case BEDFIGHT -> inv.addItem(sword, wool, pick, axe, shears, wool.clone(), U.of(Material.GOLDEN_APPLE));
            case FIREBALL -> inv.addItem(sword, wool, U.item(Material.FIRE_CHARGE, 6, "<gold>Fireball <gray>(right-click)"), U.of(Material.TNT, 2), pick, axe, shears, U.of(Material.END_STONE, 16), U.of(Material.LADDER, 8));
        }
        if (mode == Mode.MLG) return;
        inv.setHelmet(Bridge.dyed(Material.LEATHER_HELMET, side == 0));
        inv.setChestplate(Bridge.dyed(Material.LEATHER_CHESTPLATE, side == 0));
        inv.setLeggings(Bridge.dyed(Material.LEATHER_LEGGINGS, side == 0));
        inv.setBoots(Bridge.dyed(Material.LEATHER_BOOTS, side == 0));
    }
    private static ItemStack tool(Material m) { return U.unbreakable(U.ench(U.of(m), Enchantment.EFFICIENCY, 1)); }
    @Override void onSecond() {
        if (mode == Mode.MLG) for (Player p : alive) { // never runs out of blocks
            int n = p.getInventory().all(Material.SANDSTONE).values().stream().mapToInt(ItemStack::getAmount).sum();
            if (n < 64) p.getInventory().addItem(U.of(Material.SANDSTONE, 64 - n));
        }
    }

    // ---- rules ----
    private boolean locked() { return System.currentTimeMillis() < lockedUntil; }
    @Override void move(Player p, PlayerMoveEvent e) { if (locked() && e.hasChangedBlock()) e.setTo(e.getFrom().setDirection(e.getTo().getDirection())); }
    @Override boolean placeOk(Player p, Block b) {
        if (locked()) return false;
        for (int s = -1; s <= 1; s += 2) if (Math.abs(b.getX() - ox - s * spawnX) <= 1 && Math.abs(b.getZ()) <= 1 && b.getY() <= F + 4) { p.sendActionBar(U.t("<red>The spawn has to stay free.")); return false; }
        return true;
    }
    @Override void placedBlock(Player p, Block b) {
        if (b.getType() == Material.TNT) {
            U.later(1, () -> b.setType(Material.AIR));
            w.spawn(b.getLocation().add(.5, 0, .5), TNTPrimed.class, x -> { x.setSource(p); x.setFuseTicks(50); });
        } else placed.add(b);
    }
    @Override boolean breakOk(Player p, Block b) {
        if (locked()) return false;
        int side = bedOf(b);
        if (side == side(p)) { U.msg(p, "<red>You can't destroy your own bed."); return false; }
        return side >= 0 || placed.contains(b);
    }
    @Override void brokeBlock(Player p, Block b, BlockBreak e) {
        placed.remove(b);
        int side = bedOf(b);
        if (side < 0) { if (mode == Mode.MLG) e.noDrops(); return; }
        e.noDrops();
        for (int part = 0; part < 2; part++) if (!bedBlock(side, part).equals(b)) bedBlock(side, part).setType(Material.AIR, false); // or it would drop the bed
        bed[side] = false;
        int now = round;
        if (mode == Mode.MLG) { U.later(1, () -> { if (state == State.RUNNING && round == now && players.contains(p)) score(p); }); return; }
        say("<white><bold>BED DESTROYED</bold> " + (side == 0 ? "<red>Red" : "<blue>Blue") + " <gray>bed was broken by " + name(p));
        for (Player o : players) {
            if (o != p) U.title(o, "<red><bold>BED DESTROYED", "<gray>You will no longer respawn", 2000);
            U.sound(o, Sound.ENTITY_ENDER_DRAGON_GROWL, 1);
        }
    }
    @Override void explode(List<Block> blocks) { blocks.removeIf(b -> !placed.contains(b)); blocks.forEach(placed::remove); }
    @Override boolean damage(Player v, Player a, EntityDamageEvent e) {
        if (locked()) return false;
        if (mode == Mode.MLG) { if (a != null) e.setDamage(0); return true; }
        if (e.getCause() == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION || e.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) e.setDamage(e.getDamage() * (a == v ? .12 : .3));
        else if (e.getDamageSource().getDirectEntity() instanceof Fireball) e.setDamage(2);
        return true;
    }
    @Override void interact(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (state != State.RUNNING || !e.getAction().isRightClick()) return;
        if (e.getClickedBlock() != null && e.getClickedBlock().getBlockData() instanceof Bed && !p.isSneaking()) e.setUseInteractedBlock(Event.Result.DENY);
        if (e.getMaterial() != Material.FIRE_CHARGE) return;
        e.setCancelled(true);
        if (locked() || p.getGameMode() != GameMode.SURVIVAL || p.hasCooldown(Material.FIRE_CHARGE)) return;
        p.setCooldown(Material.FIRE_CHARGE, 10);
        e.getItem().subtract();
        p.launchProjectile(Fireball.class, p.getLocation().getDirection().multiply(1.2), f -> { f.setYield(2.2f); f.setIsIncendiary(false); });
    }
    /** Fireballs throw everyone near them much further than an explosion does today, which is what fireball jumps need. */
    @Override void projectileHit(Player shooter, ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Fireball f)) return;
        Vector from = f.getLocation().toVector();
        for (Player p : List.copyOf(alive)) {
            if (p.getGameMode() != GameMode.SURVIVAL) continue;
            Vector away = p.getLocation().toVector().add(new Vector(0, .9, 0)).subtract(from);
            double d = away.length();
            if (d > 4.5) continue;
            away.setY(0);
            if (away.lengthSquared() > .01) away.normalize();
            Vector push = away.multiply(1.5 * (1 - d / 7)).setY(1.15 * (1 - d / 9));
            int now = round;
            U.later(1, () -> { if (state == State.RUNNING && round == now && alive.contains(p) && p.getGameMode() == GameMode.SURVIVAL) p.setVelocity(push); }); // after the explosion's own push
        }
    }
    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>(super.lines(p));
        if (mode != Mode.MLG) for (int s = 0; s < 2; s++) l.add((s == 0 ? "<red>Red bed " : "<blue>Blue bed ") + (bed[s] ? "<green>✔" : "<red>✘"));
        return l;
    }
}
