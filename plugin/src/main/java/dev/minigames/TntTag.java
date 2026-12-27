package dev.minigames;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.*;

import java.util.*;

/** Hit someone to pass the TNT. Whoever holds it when the fuse ends is out. */
final class TntTag extends Game {
    private static final int F = 70;
    private final Set<Player> it = new HashSet<>();
    private int fuse;
    TntTag(GameType t) { super(t); radius = 26; fallDamage = false; killY = F - 5; }
    @Override void build(Build b) {
        Scene s = new Scene(b);
        for (int x = -26; x <= 26; x++) for (int z = -26; z <= 26; z++) { // a playground: lawns, a round track and paths to its corners
            double d = Math.hypot(x, z), n = s.noise(x, z, 5, 20);
            int far = Math.max(Math.abs(x), Math.abs(z));
            s.set(x, F, z, far == 26 ? Material.STRIPPED_OAK_WOOD : d >= 10.5 && d < 13.5 ? (d >= 11.5 && d < 12.5 && (x + z) % 4 == 0 ? Material.WHITE_CONCRETE : Material.ORANGE_TERRACOTTA) : d < 3 ? Material.RED_CONCRETE : d < 4 ? Material.WHITE_CONCRETE
                    : Math.abs(Math.abs(x) - Math.abs(z)) < 2 ? Material.YELLOW_TERRACOTTA : n > .66 ? Material.GREEN_TERRACOTTA : n < .28 ? Material.LIME_CONCRETE : Material.LIME_TERRACOTTA);
        }
        for (int i = 0; i < 22; i++) {
            int x = U.RND.nextInt(44) - 22, z = U.RND.nextInt(44) - 22, h = 1 + U.RND.nextInt(3);
            if (Math.abs(Math.hypot(x, z) - 12) < 4) continue; // keep the spawn ring free
            if (h == 1) { // a hedge with flowers
                s.box(x, F + 1, z, x + 2, F + 1, z + 2, Material.MOSS_BLOCK, Material.MOSS_BLOCK, Material.AZALEA_LEAVES, Material.FLOWERING_AZALEA_LEAVES);
            } else { // building blocks for giants
                Material a = Material.valueOf(new String[]{"RED", "BLUE", "YELLOW", "ORANGE", "PURPLE", "CYAN"}[i % 6] + "_CONCRETE");
                for (int dx = 0; dx < 3; dx++) for (int dz = 0; dz < 3; dz++) for (int q = 1; q <= h; q++) s.set(x + dx, F + q, z + dz, dx != 1 && dz != 1 ? Material.STRIPPED_OAK_LOG : dx == 1 && dz == 1 || q % 2 == 0 ? Material.WHITE_CONCRETE : a);
                s.set(x + 1, F + h, z + 1, a);
            }
        }
        s.surround(Scene.Theme.MEADOW, 26, F, false);
        s.done();
    }
    @Override Location spawn(int s) { return ring(s, max, 12, F + 1); }
    @Override void onStart() { round(); }
    private void round() {
        it.clear();
        fuse = Math.max(10, type.opt("fuseSeconds") - (players.size() - alive.size()) * 2);
        List<Player> l = new ArrayList<>(alive);
        Collections.shuffle(l);
        for (int i = 0; i < Math.max(1, l.size() / 4); i++) tag(l.get(i), null);
        alive.stream().filter(p -> !it.contains(p)).forEach(this::untag);
    }
    private void tag(Player p, Player from) {
        it.add(p);
        p.getInventory().setHelmet(new ItemStack(Material.TNT));
        p.getInventory().setItem(0, U.item(Material.TNT, 1, "<red><bold>Hit someone!"));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 2, false, false));
        p.setGlowing(true);
        U.title(p, "<red><bold>YOU'RE IT", from == null ? "<gray>Hit someone to pass the TNT" : "<gray>Tagged by " + from.getName(), 1000);
        U.sound(p, Sound.ENTITY_TNT_PRIMED, 1);
        if (from != null) say("<red>" + p.getName() + " <gray>is it!");
    }
    private void untag(Player p) {
        it.remove(p);
        p.getInventory().clear();
        p.setGlowing(false);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 1, false, false));
    }
    @Override boolean damage(Player v, Player a, EntityDamageEvent e) {
        if (a == null) return false;
        e.setDamage(0);
        if (it.contains(a) && !it.contains(v)) { untag(a); tag(v, a); }
        return true;
    }
    @Override void quitAlive(Player p) { p.setGlowing(false); if (it.remove(p) && it.isEmpty() && alive.size() > 1) U.later(1, () -> { if (state == State.RUNNING) round(); }); }
    @Override void onSecond() {
        fuse--;
        for (Player p : alive) p.sendActionBar(U.t((it.contains(p) ? "<red><bold>TNT " : "<yellow>Explosion in ") + "<white>" + fuse + "s"));
        if (fuse > 0) return;
        for (Player p : List.copyOf(it)) {
            w.createExplosion(p.getLocation(), 0f);
            say("<red>" + p.getName() + " <gray>blew up.");
            Main.get().stats.add(p, "deaths", 1);
            eliminate(p);
            if (state != State.RUNNING) return;
        }
        round();
    }
    @Override List<String> lines(Player p) { return List.of("<white>Alive: <green>" + alive.size(), "<white>Fuse: <red>" + fuse + "s", "<white>It: <red>" + it.size()); }
}
