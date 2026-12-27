package dev.minigames;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.type.Bed;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;
import org.bukkit.util.Vector;

import java.util.*;

import static dev.minigames.U.*;
import static org.bukkit.Material.*;

/** BedWars with Hypixel style generators, shop, team upgrades, traps and timed events. */
final class BedWars extends Game {
    static final int TOP = 70;
    static final NamespacedKey GEN = new NamespacedKey("minigames", "gen"), TEAM = new NamespacedKey("minigames", "team");

    enum C {
        RED(NamedTextColor.RED, "RED", Color.RED), BLUE(NamedTextColor.BLUE, "BLUE", Color.BLUE), GREEN(NamedTextColor.GREEN, "LIME", Color.LIME), YELLOW(NamedTextColor.YELLOW, "YELLOW", Color.YELLOW),
        AQUA(NamedTextColor.AQUA, "CYAN", Color.AQUA), WHITE(NamedTextColor.WHITE, "WHITE", Color.WHITE), PINK(NamedTextColor.LIGHT_PURPLE, "PINK", Color.FUCHSIA), GRAY(NamedTextColor.DARK_GRAY, "GRAY", Color.GRAY);
        final NamedTextColor text; final String mat; final Color dye;
        C(NamedTextColor t, String m, Color d) { text = t; mat = m; dye = d; }
        Material of(String suffix) { return Material.valueOf(mat + "_" + suffix); }
        String label() { return "<" + text + ">" + name().charAt(0) + name().substring(1).toLowerCase() + "</" + text + ">"; }
    }

    static final class Team {
        final C c; final int idx; final double dx, dz; // unit vector from the centre to the island
        int x, z; int[] bed = new int[4]; BlockFace bedFace;
        boolean bedAlive = true, sharp, heal; int prot, haste, forge, cushion;
        final List<String> traps = new ArrayList<>(); int trapReady;
        Team(int idx, int n) { this.idx = idx; c = C.values()[idx]; double a = 2 * Math.PI * idx / n; dx = Math.cos(a); dz = Math.sin(a); }
    }
    static final class Gear { int armor, pick, axe; boolean shears; int milkUntil; }

    final List<Team> teams = new ArrayList<>();
    final Map<Player, Gear> gear = new HashMap<>();
    private final Map<Player, Integer> respawn = new HashMap<>();
    private final List<int[]> diamonds = new ArrayList<>(), emeralds = new ArrayList<>();
    private final Map<int[], TextDisplay> holo = new HashMap<>();
    private final Set<Player> hidden = new HashSet<>();
    private final Map<Egg, Player> eggs = new HashMap<>();
    private final Map<Player, Long> fireballAt = new HashMap<>();
    private final BedShop shop = new BedShop(this);
    private final double ringR;
    private int diaTier = 1, emTier = 1, diaIn, emIn, ticks;

    /** Second, name and action of each timed event, in order. */
    private record Event(int at, String name, Runnable run) {}
    private final List<Event> events = List.of(
            new Event(360, "Diamond II", () -> diaTier = 2), new Event(720, "Emerald II", () -> emTier = 2),
            new Event(1080, "Diamond III", () -> diaTier = 3), new Event(1440, "Emerald III", () -> emTier = 3),
            new Event(1800, "Beds gone", () -> { for (Team t : teams) if (t.bedAlive) dropBed(t); }),
            new Event(2400, "Sudden death", () -> say("<red><bold>Sudden death! The border is closing.")),
            new Event(3000, "Game over", () -> win(List.of())));

    BedWars(GameType t) {
        super(t);
        t.opts.put("teams", Math.clamp(t.opt("teams"), 2, 8));
        t.opts.put("teamSize", Math.clamp(t.opt("teamSize"), 1, 4));
        for (int i = 0; i < t.opt("teams"); i++) teams.add(new Team(i, t.opt("teams")));
        ringR = Math.max(44, teams.size() * 8);
        radius = (int) ringR + 20;
        killY = 35; maxY = TOP + 30; oldPvp = true;
        diaIn = t.opt("diamondSeconds"); emIn = t.opt("emeraldSeconds");
    }
    @Override boolean hasTeams() { return true; }
    @Override NamedTextColor color(int t) { return teams.get(t).c.text; }
    Team team(Player p) { return teams.get(team.get(p)); }

    // ---- map ----
    @Override void build(Build b) {
        Scene s = new Scene(b);
        for (Team t : teams) {
            t.x = (int) Math.round(ringR * t.dx);
            t.z = (int) Math.round(ringR * t.dz);
            b.island(t.x, TOP, t.z, 11, 6, t.c.of("TERRACOTTA"), DIRT, STONE);
            b.disc(t.x, TOP, t.z, 9.5, GRASS_BLOCK);
            home(s, t);
            int[] g = off(t, 8, 0);
            b.disc(g[0], TOP, g[1], 1.5, SMOOTH_STONE);
            // bed, on the side facing the centre
            int[] f = off(t, -7, 0);
            t.bedFace = Math.abs(t.dx) > Math.abs(t.dz) ? (t.dx > 0 ? BlockFace.WEST : BlockFace.EAST) : (t.dz > 0 ? BlockFace.NORTH : BlockFace.SOUTH);
            t.bed = new int[]{f[0], f[1], f[0] + t.bedFace.getModX(), f[1] + t.bedFace.getModZ()};
            for (int part = 0; part < 2; part++) {
                Bed d = (Bed) t.c.of("BED").createBlockData();
                d.setPart(part == 0 ? Bed.Part.FOOT : Bed.Part.HEAD);
                d.setFacing(t.bedFace);
                b.set(t.bed[part * 2], TOP + 1, t.bed[part * 2 + 1], d);
            }
            int[] ch = off(t, 5, 3), en = off(t, 5, -3);
            b.set(ch[0], TOP + 1, ch[1], CHEST);
            b.set(en[0], TOP + 1, en[1], ENDER_CHEST);
        }
        int n = Math.max(2, teams.size() / 2);
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * (i + .5) / n + (teams.size() % 2 == 0 ? 0 : .2);
            int x = (int) Math.round(ringR * .55 * Math.cos(a)), z = (int) Math.round(ringR * .55 * Math.sin(a));
            b.island(x, TOP, z, 5, 4, STONE, ANDESITE, STONE);
            b.set(x, TOP, z, DIAMOND_BLOCK);
            shrine(s, x, z, LIGHT_BLUE_STAINED_GLASS);
            diamonds.add(new int[]{x, z});
        }
        b.island(0, TOP, 0, 14, 7, STONE_BRICKS, STONE, STONE);
        middle(s);
        for (int i = -1; i <= 1; i += 2) {
            b.set(i * 8, TOP, i * 8, EMERALD_BLOCK);
            emeralds.add(new int[]{i * 8, i * 8});
            shrine(s, i * 8, i * 8, LIME_STAINED_GLASS);
        }
        s.done();
        for (Team t : teams) for (int part = 0; part < 2; part++) b.set(t.bed[part * 2], TOP, t.bed[part * 2 + 1], t.c.of("CONCRETE"));
    }
    /** What makes an island a home: paths, a framed generator, hedges, two trees behind the shops and roots below. Beds, chests, shops and the way out stay clear. */
    private void home(Scene s, Team t) {
        Material wool = t.c.of("WOOL"), glass = t.c.of("STAINED_GLASS");
        for (int o = -6; o <= 6; o++) { int[] p = off(t, o, 0); s.set(p[0], TOP, p[1], Scene.any(PACKED_MUD, PACKED_MUD, COARSE_DIRT)); }
        for (int i = -5; i <= 5; i++) { int[] p = off(t, 3, i); s.set(p[0], TOP, p[1], Scene.any(PACKED_MUD, COARSE_DIRT)); }
        for (int side = -1; side <= 1; side += 2) {
            int[] p = off(t, 3, side * 6); // the ground of each shop
            s.disc(p[0], TOP, p[1], 1.5, STRIPPED_OAK_WOOD, OAK_PLANKS);
            int[] tr = off(t, -1, side * 8);
            s.tree(tr[0], TOP + 1, tr[1], Scene.Theme.MEADOW);
            int[] gate = off(t, -9, side * 4); // lamps in the team colour where the bridges start
            s.set(gate[0], TOP + 1, gate[1], STONE_BRICK_WALL); s.set(gate[0], TOP + 2, gate[1], OAK_FENCE); s.set(gate[0], TOP + 3, gate[1], glass); s.set(gate[0], TOP + 4, gate[1], SEA_LANTERN); s.set(gate[0], TOP + 5, gate[1], wool);
            int[] post = off(t, 10, side * 3); // posts behind the generator
            s.box(post[0], TOP + 1, post[1], post[0], TOP + 3, post[1], STONE_BRICKS); s.set(post[0], TOP + 4, post[1], LANTERN); s.set(post[0], TOP + 2, post[1], CHISELED_STONE_BRICKS);
        }
        int[] g = off(t, 8, 0);
        s.ring(g[0], TOP, g[1], 1.5, 2.3, CHISELED_STONE_BRICKS, POLISHED_ANDESITE);
        for (int i = 0; i < 26; i++) { // plants along the edge
            double a = 2 * Math.PI * i / 26;
            int x = t.x + (int) Math.round(8.6 * Math.cos(a)), z = t.z + (int) Math.round(8.6 * Math.sin(a));
            double out = (x - t.x) * t.dx + (z - t.z) * t.dz, side = Math.abs(-(x - t.x) * t.dz + (z - t.z) * t.dx);
            if (side < 5 || out > 1) continue;
            s.free(x, TOP + 1, z, Scene.any(SHORT_GRASS, FERN, AZURE_BLUET, POPPY, SHORT_GRASS));
        }
        for (int i = 0; i < 7; i++) { int x = t.x + Scene.r(9) - 4, z = t.z + Scene.r(9) - 4; s.box(x, TOP - 9 - Scene.r(3), z, x, TOP - 7, z, STONE, ANDESITE); }
        for (int i = 0; i < 3; i++) s.chain(t.x + (i - 1) * 5, TOP - 5, t.z + (i % 2) * 5 - 2, 2 + i, LANTERN);
    }
    /** A ring of stone, corner posts (none on the waiting circle) and coloured glass around a generator; items still fall in the middle. */
    private static void shrine(Scene s, int x, int z, Material glass) {
        for (int a = -2; a <= 2; a++) for (int c = -2; c <= 2; c++) if (Math.max(Math.abs(a), Math.abs(c)) == 2) s.set(x + a, TOP, z + c, (a + c & 1) == 0 ? CHISELED_STONE_BRICKS : POLISHED_ANDESITE); else if (a != 0 || c != 0) s.set(x + a, TOP, z + c, SMOOTH_STONE);
        for (int a = -2; a <= 2; a += 4) for (int c = -2; c <= 2; c += 4) if (Math.hypot(x + a, z + c) > 9.5) { s.box(x + a, TOP + 1, z + c, x + a, TOP + 2, z + c, STONE_BRICK_WALL); s.set(x + a, TOP + 3, z + c, glass); s.slab(x + a, TOP + 4, z + c, STONE_BRICK_SLAB, false); }
        s.chain(x, TOP - 4, z, 2, LANTERN);
    }
    /** The ruin in the middle: a worn floor, two broken halls and overgrown edges. */
    private static void middle(Scene s) {
        for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) {
            double d = Math.hypot(x, z), n = s.noise(x, z, 4, 20);
            if (d > 14) continue;
            s.set(x, TOP, z, d < 2.5 ? CHISELED_STONE_BRICKS : d >= 5 && d < 6 || d > 13 ? POLISHED_ANDESITE : n > .68 ? Scene.any(MOSS_BLOCK, MOSSY_STONE_BRICKS) : Scene.any(STONE_BRICKS, STONE_BRICKS, STONE_BRICKS, CRACKED_STONE_BRICKS, ANDESITE));
        }
        for (int i = -1; i <= 1; i += 2) {
            int x = i * 4, z = -i * 4;
            s.box(x - 1, TOP + 1, z - 1, x + 1, TOP + 3, z + 1, MOSSY_STONE_BRICKS, MOSSY_COBBLESTONE, STONE_BRICKS);
            for (int a = -1; a <= 1; a += 2) for (int c = -1; c <= 1; c += 2) { s.set(x + a, TOP + 2, z + c, CHISELED_STONE_BRICKS); if (a == i) { s.set(x + a, TOP + 4, z + c, STONE_BRICK_WALL); if (c == i) s.set(x + a, TOP + 5, z + c, LANTERN); } }
            s.set(x, TOP + 4, z, MOSS_BLOCK); s.set(x, TOP + 5, z, FLOWERING_AZALEA); s.slab(x - i, TOP + 4, z, MOSSY_STONE_BRICK_SLAB, false);
        }
        for (int i = 0; i < 9; i++) { double a = 2 * Math.PI * i / 9; int x = (int) Math.round(8 * Math.cos(a)), z = (int) Math.round(8 * Math.sin(a)); int n = 3 + Scene.r(5); s.box(x, TOP - 7 - n, z, x, TOP - 5, z, STONE, ANDESITE, MOSSY_COBBLESTONE); if (i % 2 == 0) s.chain((int) Math.round(12 * Math.cos(a)), TOP - 3, (int) Math.round(12 * Math.sin(a)), 3, LANTERN); }
    }
    /** Island position: 'out' blocks away from the map centre and 'side' blocks sideways. */
    private int[] off(Team t, double out, double side) { return new int[]{(int) Math.round(t.x + t.dx * out - t.dz * side), (int) Math.round(t.z + t.dz * out + t.dx * side)}; }

    @Override Location spawn(int s) {
        if (state.ordinal() < State.RUNNING.ordinal()) return ring(s, Math.max(8, max), 9, TOP + 1); // wait together in the middle
        return home(teams.get(s % teams.size()));
    }
    private Location home(Team t) { int[] o = off(t, 4, 0); return facing(o[0] + .5, TOP + 1, o[1] + .5); }

    @Override void onStart() {
        // parties stay together, everyone else fills the emptiest team
        int size = max / teams.size();
        int[] count = new int[teams.size()];
        Set<Player> done = new HashSet<>();
        for (Player p : players) {
            if (done.contains(p)) continue;
            List<Player> group = Main.get().parties.of(p).stream().filter(players::contains).filter(o -> !done.contains(o)).toList();
            for (Player m : group) {
                int best = done.contains(p) && count[team.get(p)] < size ? team.get(p) : -1;
                if (best < 0) for (int i = 0; i < count.length; i++) if (count[i] < size && (best < 0 || count[i] < count[best])) best = i;
                team.put(m, best);
                count[best]++;
                done.add(m);
            }
        }
        for (Team t : teams) {
            villager(off(t, 3, 6), t, "<yellow><bold>ITEM SHOP", "shop");
            villager(off(t, 3, -6), t, "<aqua><bold>UPGRADES", "upgrades");
            if (count[t.idx] == 0) { t.bedAlive = false; bedBlocks(t).forEach(b -> b.setType(AIR, false)); }
        }
        for (int[] d : diamonds) holo.put(d, hologram(d, "<aqua><bold>Diamond"));
        for (int[] d : emeralds) holo.put(d, hologram(d, "<green><bold>Emerald"));
        for (Player p : players) {
            gear.put(p, new Gear());
            p.getEnderChest().clear();
            equip(p);
            p.teleport(home(team(p)));
        }
        say("<yellow>Protect your bed and destroy the others!");
    }
    private void villager(int[] o, Team t, String name, String tag) {
        w.spawn(facing(o[0] + .5, TOP + 1, o[1] + .5), Villager.class, v -> {
            v.setAI(false); v.setInvulnerable(true); v.setSilent(true); v.setPersistent(true); v.setRemoveWhenFarAway(false);
            v.customName(t(name)); v.setCustomNameVisible(true); v.addScoreboardTag(tag);
        });
    }
    private TextDisplay hologram(int[] d, String s) {
        return w.spawn(at(d[0] + .5, TOP + 3.5, d[1] + .5), TextDisplay.class, x -> { x.text(t(s)); x.setBillboard(Display.Billboard.CENTER); });
    }
    private List<Block> bedBlocks(Team t) { return List.of(at(t.bed[0], TOP + 1, t.bed[1]).getBlock(), at(t.bed[2], TOP + 1, t.bed[3]).getBlock()); }

    // ---- equipment ----
    static final Material[] PICKS = {WOODEN_PICKAXE, IRON_PICKAXE, GOLDEN_PICKAXE, DIAMOND_PICKAXE}, AXES = {WOODEN_AXE, STONE_AXE, IRON_AXE, DIAMOND_AXE};
    static final int[] PICK_EFF = {1, 2, 3, 3}, AXE_EFF = {1, 1, 2, 3};
    static final String[] ARMOR = {"LEATHER", "CHAINMAIL", "IRON", "DIAMOND"};

    private void equip(Player p) {
        p.getInventory().addItem(unbreakable(of(WOODEN_SWORD)));
        tools(p);
        armor(p);
        p.updateInventory();
    }
    void tools(Player p) {
        Gear g = gear.get(p);
        for (ItemStack i : p.getInventory().getContents())
            if (i != null && (i.getType().name().endsWith("_PICKAXE") || i.getType().name().endsWith("_AXE") || i.getType() == SHEARS)) p.getInventory().remove(i.getType());
        if (g.pick > 0) p.getInventory().addItem(unbreakable(ench(of(PICKS[g.pick - 1]), Enchantment.EFFICIENCY, PICK_EFF[g.pick - 1])));
        if (g.axe > 0) p.getInventory().addItem(unbreakable(ench(of(AXES[g.axe - 1]), Enchantment.EFFICIENCY, AXE_EFF[g.axe - 1])));
        if (g.shears) p.getInventory().addItem(unbreakable(of(SHEARS)));
        enchant(p);
    }
    void armor(Player p) {
        Team t = team(p);
        var inv = p.getInventory();
        String tier = ARMOR[gear.get(p).armor];
        ItemStack[] a = {of(Material.valueOf(tier + "_BOOTS")), of(Material.valueOf(tier + "_LEGGINGS")), of(LEATHER_CHESTPLATE), of(LEATHER_HELMET)};
        for (ItemStack i : a) {
            unbreakable(i);
            if (i.getItemMeta() instanceof LeatherArmorMeta) i.editMeta(LeatherArmorMeta.class, m -> m.setColor(t.c.dye));
            if (t.prot > 0) ench(i, Enchantment.PROTECTION, t.prot);
        }
        if (t.cushion > 0) ench(a[0], Enchantment.FEATHER_FALLING, t.cushion);
        inv.setArmorContents(a);
    }
    /** Applies sharpness and haste upgrades to what the player holds. */
    void enchant(Player p) {
        Team t = team(p);
        if (t.sharp) for (ItemStack i : p.getInventory().getContents())
            if (i != null && (i.getType().name().endsWith("_SWORD") || i.getType().name().endsWith("_AXE"))) ench(i, Enchantment.SHARPNESS, 1);
        if (t.haste > 0) p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, PotionEffect.INFINITE_DURATION, t.haste - 1, false, false));
    }

    // ---- time ----
    @Override void onTick() {
        ticks++;
        for (Team t : teams) {
            if (players.stream().noneMatch(p -> team.get(p) == t.idx)) continue;
            double speed = new double[]{1, 1.5, 2, 2, 3}[t.forge];
            int[] g = off(t, 8, 0);
            if (ticks % Math.max(2, (int) (type.opt("ironTicks") / speed)) == 0) drop(g, IRON_INGOT, 48);
            if (ticks % Math.max(2, (int) (type.opt("goldTicks") / speed)) == 0) drop(g, GOLD_INGOT, 12);
            if (t.forge >= 3 && ticks % 1200 == 0) drop(g, EMERALD, 2);
        }
        eggs.entrySet().removeIf(e -> {
            Egg egg = e.getKey();
            if (egg.isDead() || egg.getTicksLived() > 35 || !alive.contains(e.getValue())) { egg.remove(); return true; }
            Location l = egg.getLocation().subtract(0, 2, 0);
            if (egg.getTicksLived() > 2) for (int[] d : new int[][]{{0, 0}, {1, 0}, {0, 1}}) {
                Block b = l.clone().add(d[0], 0, d[1]).getBlock();
                if (b.getType().isAir() && !outside(b.getLocation(), 0) && placeOk(e.getValue(), b)) { b.setType(team(e.getValue()).c.of("WOOL")); placed.add(b); }
            }
            return false;
        });
        if (ticks % 10 == 0) for (IronGolem g : golems()) {
            if (g.getTicksLived() > 240 * 20) { g.remove(); continue; }
            Player near = nearestEnemy(g, 14);
            if (near != g.getTarget()) g.setTarget(near);
        }
    }
    private Collection<IronGolem> golems() { return w.getNearbyEntitiesByType(IronGolem.class, at(0, TOP, 0), radius); }
    private Player nearestEnemy(Mob g, double r) {
        Integer own = g.getPersistentDataContainer().get(TEAM, PersistentDataType.INTEGER);
        return alive.stream().filter(p -> p.getGameMode() == GameMode.SURVIVAL && !team.get(p).equals(own) && p.getLocation().distanceSquared(g.getLocation()) < r * r)
                .min(java.util.Comparator.comparingDouble(p -> p.getLocation().distanceSquared(g.getLocation()))).orElse(null);
    }
    boolean ownMob(Entity mob, Player p) { return Objects.equals(mob.getPersistentDataContainer().get(TEAM, PersistentDataType.INTEGER), team.get(p)); }

    private void drop(int[] g, Material m, int cap) {
        Location l = at(g[0] + .5, TOP + 1.2, g[1] + .5);
        int have = 0;
        for (Item i : w.getNearbyEntitiesByType(Item.class, l, 2.5)) if (i.getItemStack().getType() == m) have += i.getItemStack().getAmount();
        if (have >= cap) return;
        Item i = w.dropItem(l, of(m));
        i.setVelocity(new Vector());
        i.getPersistentDataContainer().set(GEN, PersistentDataType.BOOLEAN, true);
    }
    /** Team mates standing in the generator all get what it produces. */
    void pickup(Player p, Item item) {
        if (!item.getPersistentDataContainer().has(GEN)) return;
        for (Player o : alive) if (o != p && sameTeam(o, p) && o.getGameMode() == GameMode.SURVIVAL && o.getLocation().distanceSquared(item.getLocation()) < 6) o.getInventory().addItem(item.getItemStack().clone());
    }

    @Override void onSecond() {
        for (Event e : events) if (time == e.at) { say("<yellow><bold>" + e.name + "!"); e.run.run(); if (state != State.RUNNING) return; }
        if (time > 2400) shrink(15, .4);
        if (--diaIn <= 0) { diaIn = (int) (type.opt("diamondSeconds") / new double[]{1, 1.3, 2.5}[diaTier - 1]); diamonds.forEach(d -> drop(d, DIAMOND, 4)); }
        if (--emIn <= 0) { emIn = (int) (type.opt("emeraldSeconds") / new double[]{1, 1.3, 2}[emTier - 1]); emeralds.forEach(d -> drop(d, EMERALD, 2)); }
        for (int[] d : diamonds) holo.get(d).text(t("<aqua><bold>Diamond " + "I".repeat(diaTier) + "\n<yellow>" + diaIn + "s"));
        for (int[] d : emeralds) holo.get(d).text(t("<green><bold>Emerald " + "I".repeat(emTier) + "\n<yellow>" + emIn + "s"));

        for (Player p : List.copyOf(respawn.keySet())) {
            int left = respawn.merge(p, -1, Integer::sum);
            if (left > 0) { title(p, "<red><bold>YOU DIED", "<yellow>Respawning in " + left, 1100); continue; }
            respawn.remove(p);
            reset(p, GameMode.SURVIVAL);
            attr(p, org.bukkit.attribute.Attribute.ATTACK_SPEED, 1024);
            p.teleport(home(team(p)));
            p.setNoDamageTicks(60);
            equip(p);
        }
        for (Team t : teams) base(t);
        for (Player p : alive) {
            boolean inv = p.hasPotionEffect(PotionEffectType.INVISIBILITY);
            if (inv || hidden.contains(p)) hideArmor(p, inv);
            if (inv) hidden.add(p); else hidden.remove(p);
        }
    }
    private void hideArmor(Player p, boolean hide) {
        for (Player o : players) if (!sameTeam(o, p))
            for (EquipmentSlot s : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) o.sendEquipmentChange(p, s, hide ? of(AIR) : p.getInventory().getItem(s));
    }
    /** Heal pool and traps around a team's island. */
    private void base(Team t) {
        Location c = at(t.x + .5, TOP + 1, t.z + .5);
        for (Player p : alive) {
            if (p.getGameMode() != GameMode.SURVIVAL || p.getLocation().distanceSquared(c) > 14 * 14) continue;
            if (team.get(p) == t.idx) {
                if (t.heal) p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 60, 0, false, false));
            } else if (!t.traps.isEmpty() && time >= t.trapReady && time >= gear.get(p).milkUntil) {
                String trap = t.traps.removeFirst();
                t.trapReady = time + 15;
                List<Player> own = alive.stream().filter(o -> team.get(o) == t.idx).toList();
                for (Player o : own) { title(o, "<red><bold>TRAP TRIGGERED", "<gray>" + trap, 1500); sound(o, Sound.ENTITY_ENDERMAN_TELEPORT, .6f); }
                switch (trap) {
                    case "It's a trap!" -> { p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 160, 0)); p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 160, 0)); }
                    case "Counter-Offensive" -> { for (Player o : own) { o.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 200, 1)); o.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 200, 1)); } }
                    case "Alarm" -> { p.removePotionEffect(PotionEffectType.INVISIBILITY); for (Player o : own) msg(o, "<red>" + p.getName() + " (" + team(p).c.label() + "<red>) is at your base!"); }
                    default -> p.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 200, 0));
                }
            }
        }
    }

    // ---- fighting ----
    @Override boolean damage(Player v, Player a, EntityDamageEvent e) {
        if (respawn.containsKey(v)) return false;
        if (e.getCause() == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION || e.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) e.setDamage(e.getDamage() * (a == v ? .15 : .4));
        if (a != null) { v.removePotionEffect(PotionEffectType.INVISIBILITY); if (hidden.remove(v)) hideArmor(v, false); }
        return true;
    }
    @Override void death(Player p, Player killer) {
        if (respawn.containsKey(p)) return;
        Team t = team(p);
        creditKill(p, killer);
        say(name(p) + " <gray>" + (killer == null ? "died." : "was killed by " + name(killer) + "<gray>.") + (t.bedAlive ? "" : " <aqua><bold>FINAL KILL!"));
        for (Material m : List.of(IRON_INGOT, GOLD_INGOT, DIAMOND, EMERALD)) {
            int n = 0;
            for (ItemStack i : p.getInventory().getContents()) if (i != null && i.getType() == m) n += i.getAmount();
            if (n == 0) continue;
            if (killer != null && killer != p) { killer.getInventory().addItem(of(m, n)); msg(killer, "<gray>+" + n + " " + m.name().toLowerCase().replace('_', ' ')); }
            else if (p.getY() > killY + 5) w.dropItem(p.getLocation(), of(m, n));
        }
        if (!t.bedAlive) {
            if (killer != null) Main.get().stats.add(killer, "finalkills", 1);
            eliminate(p);
            return;
        }
        Gear g = gear.get(p);
        if (g.pick > 1) g.pick--;
        if (g.axe > 1) g.axe--;
        toSpectator(p);
        respawn.put(p, Math.max(1, type.opt("respawnSeconds")));
    }
    @Override void quitAlive(Player p) { respawn.remove(p); teamGone(team(p), p); }
    @Override void eliminate(Player p) { Team t = team(p); super.eliminate(p); if (state == State.RUNNING) teamGone(t, p); }
    private void teamGone(Team t, Player last) {
        if (alive.stream().anyMatch(o -> o != last && team.get(o) == t.idx)) return;
        if (t.bedAlive) { t.bedAlive = false; bedBlocks(t).forEach(b -> b.setType(AIR, false)); }
        say("<white><bold>TEAM ELIMINATED</bold> " + t.c.label() + " <red>is out!");
    }

    // ---- blocks ----
    @Override boolean breakOk(Player p, Block b) {
        if (b.getBlockData() instanceof Bed) {
            for (Team t : teams) if (bedBlocks(t).contains(b)) {
                if (t.idx == team.get(p)) { msg(p, "<red>You can't destroy your own bed."); return false; }
                dropBed(t);
                Main.get().stats.add(p, "beds", 1);
                Main.get().stats.add(p, "coins", 15);
                say("<white><bold>BED DESTROYED</bold> " + t.c.label() + " <gray>bed was broken by " + name(p));
                return false; // already removed, without a drop
            }
        }
        if (placed.contains(b)) return true;
        p.sendActionBar(t("<red>You can only break blocks placed by players."));
        return false;
    }
    private void dropBed(Team t) {
        t.bedAlive = false;
        bedBlocks(t).forEach(b -> b.setType(AIR, false));
        for (Player o : players) {
            if (Objects.equals(team.get(o), t.idx)) title(o, "<red><bold>BED DESTROYED", "<gray>You will no longer respawn", 2500);
            sound(o, Sound.ENTITY_ENDER_DRAGON_GROWL, 1);
        }
    }
    @Override boolean placeOk(Player p, Block b) {
        int x = b.getX() - ox, z = b.getZ();
        for (Team t : teams) { int[] g = off(t, 8, 0), h = off(t, 4, 0); if (near(x, z, g, 2) || near(x, z, h, 1)) return false; }
        for (int[] d : diamonds) if (near(x, z, d, 2)) return false;
        for (int[] d : emeralds) if (near(x, z, d, 2)) return false;
        return true;
    }
    private static boolean near(int x, int z, int[] g, int r) { return Math.abs(x - g[0]) <= r && Math.abs(z - g[1]) <= r; }
    @Override void placedBlock(Player p, Block b) {
        if (b.getType() == TNT) {
            U.later(1, () -> b.setType(AIR));
            w.spawn(b.getLocation().add(.5, 0, .5), TNTPrimed.class, x -> { x.setSource(p); x.setFuseTicks(52); });
        } else placed.add(b);
    }
    @Override void explode(List<Block> blocks) { blocks.removeIf(b -> !placed.contains(b) || b.getType().name().endsWith("GLASS")); blocks.forEach(placed::remove); }
    @Override void brokeBlock(Player p, Block b, BlockBreak e) { placed.remove(b); }

    // ---- items ----
    @Override void interactEntity(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Villager v)) return;
        e.setCancelled(true);
        if (!alive.contains(e.getPlayer()) || e.getPlayer().getGameMode() != GameMode.SURVIVAL) return;
        if (v.getScoreboardTags().contains("shop")) shop.open(e.getPlayer(), "Quick Buy"); else shop.upgrades(e.getPlayer());
    }
    @Override void interact(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (state != State.RUNNING) return;
        if (!e.getAction().isRightClick()) return;
        Block clicked = e.getAction() == Action.RIGHT_CLICK_BLOCK ? e.getClickedBlock() : null;
        if (clicked != null && clicked.getBlockData() instanceof Bed && !p.isSneaking()) { e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY); return; }
        ItemStack i = e.getItem();
        if (i == null) return;
        switch (i.getType()) {
            case FIRE_CHARGE -> {
                e.setCancelled(true);
                if (System.currentTimeMillis() - fireballAt.getOrDefault(p, 0L) < 500) return;
                fireballAt.put(p, System.currentTimeMillis());
                i.subtract();
                p.launchProjectile(Fireball.class, p.getLocation().getDirection().multiply(1.2), f -> { f.setYield(2.4f); f.setIsIncendiary(false); });
            }
            case EGG -> {
                e.setCancelled(true);
                i.subtract();
                eggs.put(p.launchProjectile(Egg.class), p);
            }
            case IRON_GOLEM_SPAWN_EGG -> {
                e.setCancelled(true);
                if (clicked == null) return;
                i.subtract();
                mob(IronGolem.class, clicked.getRelative(e.getBlockFace()).getLocation().add(.5, 0, .5), p, "Dream Defender");
            }
            case CHEST -> { // Compact pop-up tower
                if (clicked == null) return;
                e.setCancelled(true);
                i.subtract();
                tower(p, clicked.getRelative(e.getBlockFace()));
            }
            default -> {}
        }
    }
    private <T extends Mob> void mob(Class<T> type, Location l, Player owner, String name) {
        w.spawn(l, type, m -> {
            m.getPersistentDataContainer().set(TEAM, PersistentDataType.INTEGER, team.get(owner));
            m.customName(t("<" + team(owner).c.text + ">" + name));
            m.setCustomNameVisible(true);
        });
    }
    void snowball(Player p, Location l) { mob(Silverfish.class, l, p, "Bedbug"); }
    void milk(Player p) { gear.get(p).milkUntil = time + 30; msg(p, "<green>Traps ignore you for 30 seconds."); }
    private void tower(Player p, Block base) {
        BlockFace f = p.getFacing();
        Material wool = team(p).c.of("WOOL");
        BlockFace side = f == BlockFace.NORTH || f == BlockFace.SOUTH ? BlockFace.EAST : BlockFace.NORTH;
        for (int y = 0; y < 6; y++) {
            int yy = y;
            U.later(y * 2, () -> {
                if (state != State.RUNNING) return;
                for (int s = -1; s <= 1; s++) for (int d = 0; d <= 2; d++) {
                    boolean shaft = s == 0 && d == 1, door = s == 0 && d == 0 && yy < 2;
                    Block b = base.getRelative(0, yy, 0).getRelative(side, s).getRelative(f, d);
                    if (door || !b.getType().isAir() || b.getY() > maxY || !placeOk(p, b) || outside(b.getLocation(), 0)) continue;
                    if (shaft) {
                        org.bukkit.block.data.type.Ladder l = (org.bukkit.block.data.type.Ladder) LADDER.createBlockData();
                        l.setFacing(f.getOppositeFace());
                        b.setBlockData(l, false);
                    } else b.setType(wool, false);
                    placed.add(b);
                }
            });
        }
    }

    @Override List<String> lines(Player p) {
        List<String> l = new ArrayList<>();
        events.stream().filter(e -> e.at > time).findFirst().ifPresent(e -> l.add("<white>" + e.name + " in <green>" + clock(e.at - time)));
        l.add(" ");
        for (Team t : teams) {
            long n = alive.stream().filter(o -> team.get(o) == t.idx).count();
            l.add(t.c.label() + ": " + (n == 0 ? "<red>✘" : t.bedAlive ? "<green>✔" : "<yellow>" + n) + (Objects.equals(team.get(p), t.idx) ? " <gray>YOU" : ""));
        }
        l.add("  ");
        l.add("<white>Kills: <green>" + kills.getOrDefault(p, 0));
        return l;
    }
}
