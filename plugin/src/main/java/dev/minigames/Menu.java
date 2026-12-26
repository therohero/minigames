package dev.minigames;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;

import java.util.*;
import java.util.function.Consumer;

/** Chest menu whose slots run callbacks. */
final class Menu implements InventoryHolder {
    private final Inventory inv;
    private final Map<Integer, Consumer<ClickType>> actions = new HashMap<>();

    Menu(String title, int rows) { inv = Bukkit.createInventory(this, rows * 9, U.t(title)); }
    Menu set(int slot, ItemStack i, Consumer<ClickType> a) {
        inv.setItem(slot, i);
        if (a == null) actions.remove(slot); else actions.put(slot, a);
        return this;
    }
    void open(Player p) { p.openInventory(inv); }
    @Override public Inventory getInventory() { return inv; }

    static final class Clicks implements Listener {
        @EventHandler public void click(InventoryClickEvent e) {
            if (!(e.getView().getTopInventory().getHolder() instanceof Menu m)) return;
            e.setCancelled(true);
            if (e.getClickedInventory() != m.inv) return;
            Consumer<ClickType> a = m.actions.get(e.getSlot());
            if (a != null) a.accept(e.getClick());
        }
        @EventHandler public void drag(InventoryDragEvent e) {
            if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
        }
    }
}
