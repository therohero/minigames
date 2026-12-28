package t;

import org.bukkit.Bukkit;

/** A second plugin that starts the test named by MATCHTEST inside the plugin's own class loader, so that it can reach package-private code. */
public class Loader extends org.bukkit.plugin.java.JavaPlugin {
    @Override public void onEnable() {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try {
                var run = Class.forName("dev.minigames." + System.getenv("MATCHTEST"), true, Bukkit.getPluginManager().getPlugin("Minigames").getClass().getClassLoader()).getDeclaredMethod("run");
                run.setAccessible(true);
                run.invoke(null);
            } catch (Throwable e) { e.printStackTrace(); Bukkit.shutdown(); }
        }, 40);
    }
}
