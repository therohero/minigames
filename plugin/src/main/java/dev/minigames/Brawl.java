package dev.minigames;

import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.*;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;

/** Small arena fights that differ only in weapon and in what scores. */
final class Brawl extends Versus {
    enum Mode { QUAKE, SNOWBALL, KNOCKOUT, HILL }
    private static final int F = 70, R = 22;
    private final Mode mode;

    Brawl(GameType t, Mode m) {
        super(t);
        mode = m;
        pvp = m == Mode.KNOCKOUT || m == Mode.HILL;
        oldPvp = m == Mode.KNOCKOUT;
        radius = m == Mode.KNOCKOUT ? 18 : R;
        killY = F - 6;
    }
    @Override void build(Build b) {
        if (mode == Mode.KNOCKOUT) {
            Scene s = new Scene(b);
            for (int d = 1; d <= 7; d++) s.disc(0, F - d, 0, 9.4 - d * d * .17, d == 1 ? Material.DEEPSLATE_TILES : d < 4 ? Material.POLISHED_DEEPSLATE : Material.COBBLED_DEEPSLATE, d == 1 ? Material.CRACKED_DEEPSLATE_TILES : Material.DEEPSLATE);
            for (int i = 0; i < 8; i++) s.chain((int) Math.round(7 * Math.cos(Math.PI * i / 4)), F - 3, (int) Math.round(7 * Math.sin(Math.PI * i / 4)), 2 + i % 2 * 2, Material.LANTERN);
            s.chain(0, F - 7, 0, 5, Material.SOUL_LANTERN);
            s.disc(0, F, 0, 9, Material.ORANGE_CONCRETE);
            s.ring(0, F, 0, 7.5, 8.2, Material.BLACK_CONCRETE);
            s.disc(0, F, 0, 7.5, Material.WHITE_CONCRETE);
            s.ring(0, F, 0, 5.5, 6.3, Material.LIGHT_GRAY_CONCRETE);
            for (int i = 1; i < 6; i++) { s.set(-i, F, 0, Material.RED_CONCRETE); s.set(i, F, 0, Material.BLUE_CONCRETE); }
            s.ring(0, F, 0, 1.5, 2.6, Material.ORANGE_CONCRETE);
            s.disc(0, F, 0, 1.5, Material.BLACK_CONCRETE);
            s.islets(Scene.Theme.CHERRY, 9, 25, 31, F - 12, F + 3);
            for (int z : new int[]{-27, 27}) { s.box(-6, F - 1, z - 1, 6, F, z + 2, Material.DEEPSLATE_TILES); s.torii(0, F + 1, z); }
            s.done();
            return;
        }
        Material floor = switch (mode) { case QUAKE -> Material.POLISHED_BLACKSTONE; case SNOWBALL -> Material.SNOW_BLOCK; default -> Material.STONE_BRICKS; };
        Material cover = switch (mode) { case QUAKE -> Material.PURPUR_BLOCK; case SNOWBALL -> Material.PACKED_ICE; default -> Material.MOSSY_COBBLESTONE; };
        Scene s = new Scene(b);
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            int far = Math.max(Math.abs(x), Math.abs(z));
            double d = Math.hypot(x, z);
            s.set(x, F, z, switch (mode) {
                case QUAKE -> far == R || d >= 5.5 && d < 6.5 ? Material.PURPUR_BLOCK : Math.floorMod(x, 11) == 0 && Math.floorMod(z, 11) == 0 ? Material.PEARLESCENT_FROGLIGHT
                        : Math.floorMod(x, 11) == 0 || Math.floorMod(z, 11) == 0 ? Material.CRYING_OBSIDIAN : (x + z & 1) == 0 && far % 4 == 0 ? Material.POLISHED_BLACKSTONE_BRICKS : floor;
                case SNOWBALL -> far == R ? Material.STRIPPED_SPRUCE_WOOD : z == 0 ? Material.BLUE_CONCRETE : d >= 5 && d < 6 ? Material.LIGHT_BLUE_CONCRETE : s.noise(x, z, 4, 20) > .7 ? Material.WHITE_CONCRETE : s.noise(x, z, 4, 20) < .22 ? Material.CALCITE : floor;
                default -> far == R ? Material.CHISELED_STONE_BRICKS : far == 3 ? Material.POLISHED_ANDESITE : Math.min(Math.abs(x), Math.abs(z)) < 2 ? Scene.any(Material.POLISHED_ANDESITE, Material.ANDESITE, Material.STONE_BRICKS)
                        : s.noise(x, z, 4, 20) > .68 ? Scene.any(Material.MOSSY_STONE_BRICKS, Material.MOSS_BLOCK) : Scene.any(floor, floor, floor, Material.CRACKED_STONE_BRICKS, Material.STONE);
            });
        }
        // Every piece of cover has a twin on the other side, so neither player has the better half.
        for (int i = 0; i < 12; i++) {
            int x = U.RND.nextInt(36) - 18, z = 1 + U.RND.nextInt(17), h = 2 + U.RND.nextInt(2);
            int x2 = x + (i % 2 == 0 ? 3 : 0), z2 = z + (i % 2 == 0 ? 0 : 3);
            boolean nearSpawn = false; // keep every respawn point and the middle free
            for (int cx = x; cx <= x2; cx++) for (int cz = z; cz <= z2; cz++) {
                if (Math.hypot(cx, cz) < 6) nearSpawn = true;
                for (int n = 0; n < 8; n++) if (Math.hypot(cx - 17 * Math.cos(Math.PI * n / 4), cz - 17 * Math.sin(Math.PI * n / 4)) < 3) nearSpawn = true;
            }
            if (nearSpawn) continue;
            for (int k = 0; k < 4; k++) { // the same wall twice, turned around the middle
                int a = x == x2 ? x : x + k, c = z == z2 ? z : z + k;
                for (int q = 1; q <= h; q++) {
                    boolean end = k % 3 == 0;
                    Material m = switch (mode) {
                        case QUAKE -> end ? Material.PURPUR_PILLAR : q == h ? Material.CRYING_OBSIDIAN : cover;
                        case SNOWBALL -> end ? Material.SPRUCE_LOG : q == h ? Material.SNOW_BLOCK : cover;
                        default -> end ? (q == h ? Material.CHISELED_STONE_BRICKS : Material.STONE_BRICKS) : Scene.any(cover, Material.MOSSY_STONE_BRICKS, Material.CRACKED_STONE_BRICKS);
                    };
                    s.set(a, F + q, c, m); s.set(-a, F + q, -c, m);
                }
                Material cap = k % 3 != 0 ? null : switch (mode) { case QUAKE -> Material.END_ROD; case SNOWBALL -> Material.LANTERN; default -> Material.MOSSY_COBBLESTONE_WALL; };
                if (cap != null) { s.set(a, F + h + 1, c, cap); s.set(-a, F + h + 1, -c, cap); }
            }
        }
        if (mode == Mode.HILL) {
            s.box(-2, F + 1, -2, 2, F + 1, 2, Material.GOLD_BLOCK);
            s.frame(2, F + 1, Material.GOLD_BLOCK, Material.CUT_COPPER, Material.GOLD_BLOCK);
            s.set(0, F + 1, 0, Material.OCHRE_FROGLIGHT);
        }
        s.surround(switch (mode) { case QUAKE -> Scene.Theme.END; case SNOWBALL -> Scene.Theme.SNOW; default -> Scene.Theme.PINES; }, R, F, false);
        s.done();
    }
    @Override Location spawn(int s) { return ring(s % 2, 2, mode == Mode.KNOCKOUT ? 5 : 17, F + 1); }
    @Override Location home(Player p) {
        Player o = other(p);
        if (time == 0 || o == null || mode == Mode.KNOCKOUT) return super.home(p);
        return java.util.stream.IntStream.range(0, 8).mapToObj(i -> ring(i, 8, 17, F + 1)).max(Comparator.comparingDouble(l -> l.distanceSquared(o.getLocation()))).orElseThrow();
    }
    @Override void equip(Player p) {
        var inv = p.getInventory();
        switch (mode) {
            case QUAKE -> {
                inv.addItem(U.item(Material.IRON_HOE, 1, "<light_purple><bold>Railgun <gray>(right-click)"));
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 1, false, false));
                p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, PotionEffect.INFINITE_DURATION, 1, false, false));
            }
            case SNOWBALL -> inv.setItem(0, new ItemStack(Material.SNOWBALL, 16));
            case KNOCKOUT -> { inv.addItem(U.ench(U.of(Material.STICK), Enchantment.KNOCKBACK, 2)); U.attr(p, org.bukkit.attribute.Attribute.ATTACK_SPEED, 1024); }
            case HILL -> {
                inv.addItem(U.unbreakable(U.of(Material.STONE_SWORD)));
                inv.setChestplate(U.unbreakable(U.of(Material.IRON_CHESTPLATE)));
            }
        }
    }
    @Override boolean damage(Player v, Player a, EntityDamageEvent e) {
        if (mode == Mode.KNOCKOUT) e.setDamage(0);
        return super.damage(v, a, e);
    }
    @Override void died(Player p, Player killer) {
        if (killer != null && killer != p) say(name(killer) + (mode == Mode.KNOCKOUT ? " <gray>knocked out " : " <gray>killed ") + name(p));
        if (mode == Mode.QUAKE) point(killer);
        else if (mode == Mode.KNOCKOUT) point(other(p)); // falling off by yourself counts too
    }

    @Override void interact(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (mode != Mode.QUAKE || e.getMaterial() != Material.IRON_HOE || !e.getAction().isRightClick()) return;
        e.setCancelled(true);
        if (state != State.RUNNING || p.hasCooldown(Material.IRON_HOE)) return;
        p.setCooldown(Material.IRON_HOE, 25);
        Location eye = p.getEyeLocation();
        RayTraceResult hit = w.rayTrace(eye, eye.getDirection(), 70, FluidCollisionMode.NEVER, true, .25, x -> x instanceof Player o && o != p && alive.contains(o));
        double len = hit == null ? 70 : hit.getHitPosition().distance(eye.toVector());
        for (double d = 1; d < len; d += .6) w.spawnParticle(Particle.END_ROD, eye.clone().add(eye.getDirection().multiply(d)), 1, 0, 0, 0, 0);
        w.playSound(eye, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1f, 1.6f);
        if (hit != null && hit.getHitEntity() instanceof Player v && v.getNoDamageTicks() == 0) death(v, p);
    }
    @Override void projectileHit(Player p, ProjectileHitEvent e) {
        if (mode != Mode.SNOWBALL || !(e.getHitEntity() instanceof Player v) || v == p || !alive.contains(v) || v.getNoDamageTicks() > 0) return;
        v.setNoDamageTicks(10);
        Vector push = e.getEntity().getVelocity().setY(0);
        if (push.lengthSquared() > 0) v.setVelocity(push.normalize().multiply(.4).setY(.25));
        U.sound(v, Sound.ENTITY_PLAYER_HURT, 1f);
        point(p);
    }
    private boolean onHill(Player p) {
        Location l = p.getLocation();
        return Math.abs(l.getX() - ox - .5) < 2.8 && Math.abs(l.getZ() - .5) < 2.8 && l.getY() >= F + 1.9;
    }
    @Override void onSecond() {
        if (mode == Mode.SNOWBALL) for (Player p : alive) p.getInventory().setItem(0, new ItemStack(Material.SNOWBALL, 16));
        if (mode != Mode.HILL) return;
        List<Player> on = alive.stream().filter(this::onHill).toList();
        for (Player p : players) p.sendActionBar(U.t(on.isEmpty() ? "<gray>Nobody holds the hill" : on.size() > 1 ? "<red>The hill is contested" : "<gold>" + on.getFirst().getName() + " holds the hill"));
        if (on.size() == 1) point(on.getFirst());
    }
}
