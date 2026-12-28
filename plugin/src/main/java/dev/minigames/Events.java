package dev.minigames;

import dev.minigames.Game.State;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.event.world.ChunkUnloadEvent;
import io.papermc.paper.event.entity.EntityPortalReadyEvent;
import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.inventory.ItemStack;

/** Routes server events to the match they belong to, and protects everything else. */
final class Events implements Listener {
    private final Main main;
    Events(Main m) { main = m; }
    private Game of(Player p) { return main.games.of(p); }
    private boolean playing(Game g, Player p) { return g != null && g.state == State.RUNNING && g.alive.contains(p) && p.getGameMode() != GameMode.SPECTATOR; }
    /** Admins in creative mode may edit the lobby. */
    private boolean admin(Player p) { return of(p) == null && p.getGameMode() == GameMode.CREATIVE && p.hasPermission("minigames.admin"); }

    // ---- joining ----
    @EventHandler public void join(PlayerJoinEvent e) {
        e.joinMessage(U.t("<dark_gray>[<green>+<dark_gray>] <gray>" + e.getPlayer().getName()));
        main.lobby.send(e.getPlayer());
        U.title(e.getPlayer(), "<gradient:#ffb347:#ff5e62><bold>MINIGAMES", "<gray>Right-click the compass to play", 2500);
    }
    @EventHandler public void quit(PlayerQuitEvent e) {
        e.quitMessage(U.t("<dark_gray>[<red>-<dark_gray>] <gray>" + e.getPlayer().getName()));
        main.games.detach(e.getPlayer());
        main.parties.quit(e.getPlayer());
        main.lobby.forget(e.getPlayer());
    }
    @EventHandler(ignoreCancelled = true) public void chat(io.papermc.paper.event.player.AsyncChatEvent e) {
        Player p = e.getPlayer();
        String s = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(e.message());
        U.later(1, () -> { if (of(p) instanceof Game g && g.players.contains(p)) g.chat(p, s); });
    }
    @EventHandler public void respawn(PlayerRespawnEvent e) { e.setRespawnLocation(main.lobby.spawn()); }
    @EventHandler public void vanillaDeath(PlayerDeathEvent e) { // only reached by /kill and similar
        e.setCancelled(true);
        Player p = e.getPlayer();
        U.later(1, () -> { Game g = of(p); if (playing(g, p)) g.death(p, g.killer(p)); else if (g == null) main.lobby.send(p); });
    }

    // ---- damage ----
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true) public void damage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) {
            if (e.getEntity().getWorld() == main.lobbyWorld) { if (!(e.getDamageSource().getCausingEntity() instanceof Player a && admin(a))) e.setCancelled(true); return; }
            Game g = main.games.at(e.getEntity().getLocation());
            if (g instanceof BedWars b && e.getDamageSource().getCausingEntity() instanceof Player a && a.getWorld() == main.arenaWorld && b.team.containsKey(a) && b.ownMob(e.getEntity(), a)) e.setCancelled(true);
            return;
        }
        Game g = of(p);
        if (!playing(g, p)) {
            e.setCancelled(true);
            if (e.getCause() == EntityDamageEvent.DamageCause.VOID && g == null) main.lobby.send(p);
            return;
        }
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && !g.fallDamage) { e.setCancelled(true); return; }
        Player attacker = e.getDamageSource().getCausingEntity() instanceof Player a ? a : null;
        if (attacker != null && attacker != p && (!g.alive.contains(attacker) || g.sameTeam(attacker, p))) { e.setCancelled(true); return; }
        if (g.oldPvp && e.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) { e.setCancelled(true); return; }
        if (!g.damage(p, attacker, e)) { e.setCancelled(true); return; }
        if (attacker != null && attacker != p) g.hit(p, attacker);
        boolean voidDeath = e.getCause() == EntityDamageEvent.DamageCause.VOID;
        if (!voidDeath && e.getFinalDamage() < p.getHealth()) return;
        if (!voidDeath && e.getCause() != EntityDamageEvent.DamageCause.KILL && (totem(p.getInventory().getItemInMainHand()) || totem(p.getInventory().getItemInOffHand()))) return; // vanilla pops it
        e.setCancelled(true);
        g.fatal = e;
        g.death(p, g.killer(p));
        g.fatal = null;
    }
    private static boolean totem(ItemStack i) { return i.getType() == Material.TOTEM_OF_UNDYING; }

    @EventHandler(ignoreCancelled = true) public void regen(EntityRegainHealthEvent e) {
        if (e.getEntity() instanceof Player p && e.getRegainReason() == EntityRegainHealthEvent.RegainReason.SATIATED && of(p) instanceof Game g && !g.regen) e.setCancelled(true);
    }
    @EventHandler public void food(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && !(playing(of(p), p) && of(p).hunger) && e.getFoodLevel() < p.getFoodLevel()) e.setCancelled(true);
    }
    @EventHandler public void target(EntityTargetEvent e) {
        if (e.getTarget() instanceof Player p && main.games.at(p.getLocation()) instanceof BedWars b && b.team.containsKey(p) && b.ownMob(e.getEntity(), p)) e.setCancelled(true);
    }

    /** SkyWars, SpeedUHC and Survival Games before PvP is on: no pushing, pulling or splashing others off their island either. */
    private boolean spared(Entity victim, Object by) {
        if (by instanceof Projectile s) by = s.getShooter();
        return victim instanceof Player p && by != p && (of(p) instanceof SkyWars || of(p) instanceof SpeedUhc || of(p) instanceof SurvivalGames) && playing(of(p), p) && !of(p).pvp;
    }
    @EventHandler(ignoreCancelled = true) public void push(EntityPushedByEntityAttackEvent e) { if (spared(e.getEntity(), e.getPushedBy())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void pull(PlayerFishEvent e) { if (e.getState() == PlayerFishEvent.State.CAUGHT_ENTITY && spared(e.getCaught(), e.getPlayer())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void splash(PotionSplashEvent e) { for (LivingEntity v : e.getAffectedEntities()) if (spared(v, e.getEntity())) e.setIntensity(v, 0); }

    // ---- movement ----
    @EventHandler(ignoreCancelled = true) public void move(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        Game g = of(p);
        if (g == null) { if (e.getTo().getY() < Lobby.Y - 25) main.lobby.send(p); return; }
        if (g.players.contains(p) && g.state.ordinal() < State.RUNNING.ordinal() && g.state != State.BUILDING) {
            if (g.frozenStart && (e.getTo().getX() != e.getFrom().getX() || e.getTo().getZ() != e.getFrom().getZ())) { Location l = e.getFrom().clone(); l.setDirection(e.getTo().getDirection()); e.setTo(l); }
            else if (e.getTo().getY() < g.spawn(g.seat.get(p)).getY() - 6) e.setTo(g.spawn(g.seat.get(p)));
            return;
        }
        if (g.state == State.ENDING && e.getTo().getY() < g.killY && g.players.contains(p)) { g.toSpectator(p); return; }
        if (!playing(g, p)) return;
        if (e.getTo().getY() < g.killY) { g.death(p, g.killer(p)); return; }
        g.move(p, e);
    }
    @EventHandler(ignoreCancelled = true) public void teleport(PlayerTeleportEvent e) {
        Game g = of(e.getPlayer());
        if (g == null || e.getTo().getWorld() != g.w) return;
        switch (e.getCause()) {
            case ENDER_PEARL, CONSUMABLE_EFFECT -> { if (g.state != State.RUNNING || g.outside(e.getTo(), 0)) e.setCancelled(true); }
            case SPECTATE -> { if (main.games.at(e.getTo()) != g) e.setCancelled(true); }
            default -> {}
        }
    }
    @EventHandler public void portal(PlayerPortalEvent e) { if (!(of(e.getPlayer()) instanceof Manhunt h && playing(h, e.getPlayer()) && h.owns(e.getTo().getWorld()))) e.setCancelled(true); }
    /** Manhunt matches have their own Nether and End. */
    @EventHandler public void portalReady(EntityPortalReadyEvent e) {
        if (!(main.games.at(e.getEntity().getLocation()) instanceof Manhunt h)) return;
        if (e.getPortalType() == PortalType.NETHER && e.getEntity() instanceof Player p && of(p) == h && playing(h, p)) e.setTargetWorld(h.throughNether(p.getWorld()));
        else e.setCancelled(true);
    }
    @EventHandler public void portalEnter(EntityPortalEnterEvent e) {
        if (e.getPortalType() == PortalType.ENDER && e.getEntity() instanceof Player p && of(p) instanceof Manhunt h && playing(h, p)) h.enterEnd(p);
    }
    @EventHandler public void mobDeath(EntityDeathEvent e) {
        if (e.getEntity() instanceof Player || !(main.games.at(e.getEntity().getLocation()) instanceof Game g)) return;
        if (e.getEntity() instanceof EnderDragon && g instanceof Manhunt h) h.dragonDied();
        if (g.state == State.RUNNING) g.mobDeath(e);
    }

    // ---- blocks ----
    private boolean mayBuild(Player p, Block b, boolean breaking) {
        if (admin(p)) return true;
        Game g = of(p);
        if (!playing(g, p) || g.outside(b.getLocation().add(.5, 0, .5), 0)) return false;
        if (b.getY() > g.maxY) { p.sendActionBar(U.t("<red>Height limit reached.")); return false; }
        return breaking ? g.breakOk(p, b) : g.placeOk(p, b);
    }
    @EventHandler(ignoreCancelled = true) public void breakBlock(BlockBreakEvent e) {
        if (!mayBuild(e.getPlayer(), e.getBlock(), true)) { e.setCancelled(true); return; }
        Game g = of(e.getPlayer());
        if (g != null) g.brokeBlock(e.getPlayer(), e.getBlock(), () -> e.setDropItems(false));
    }
    @EventHandler(ignoreCancelled = true) public void place(BlockPlaceEvent e) {
        if (!mayBuild(e.getPlayer(), e.getBlock(), false)) { e.setCancelled(true); return; }
        Game g = of(e.getPlayer());
        if (g != null) g.placedBlock(e.getPlayer(), e.getBlock());
    }
    @EventHandler(ignoreCancelled = true) public void bucket(PlayerBucketEmptyEvent e) { if (!mayBuild(e.getPlayer(), e.getBlock(), false)) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void bucketFill(PlayerBucketFillEvent e) { if (!playing(of(e.getPlayer()), e.getPlayer()) && !admin(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void explode(EntityExplodeEvent e) { Game g = main.games.at(e.getLocation()); if (g == null) e.blockList().clear(); else g.explode(e.blockList()); }
    @EventHandler public void explode(BlockExplodeEvent e) { Game g = main.games.at(e.getBlock().getLocation()); if (g == null) e.blockList().clear(); else g.explode(e.blockList()); }
    @EventHandler(ignoreCancelled = true) public void fluid(BlockFromToEvent e) {
        Game g = main.games.at(e.getToBlock().getLocation());
        if (g == null || g.outside(e.getToBlock().getLocation().add(.5, 0, .5), 0)) e.setCancelled(true);
        else if (g instanceof Cookies) e.setCancelled(true); // the wells stay in their basin
        else if (g instanceof BedWars && !e.getToBlock().getType().isAir() && !e.getToBlock().isLiquid()) e.setCancelled(true);
    }
    /** Coral is a building block in SkyWars, so it must not die out of water; covered grass on its maps stays grass. */
    @EventHandler public void fade(BlockFadeEvent e) { if ((e.getBlock().getType() == Material.BRAIN_CORAL_BLOCK || e.getBlock().getType() == Material.GRASS_BLOCK) && main.games.at(e.getBlock().getLocation()) instanceof SkyWars) e.setCancelled(true); }
    @EventHandler public void unload(ChunkUnloadEvent e) { if (e.getWorld() == main.arenaWorld || e.getWorld() == main.swapWorld) e.setSaveChunk(false); }

    // ---- items ----
    @EventHandler public void interact(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        Game g = of(p);
        if (g == null) { main.lobby.interact(e); return; }
        if (!g.players.contains(p) || g.state != State.RUNNING) {
            if (e.getAction().isRightClick() && e.getMaterial() == Material.RED_BED && g.state.ordinal() < State.RUNNING.ordinal() && !(g instanceof Duel)) { e.setCancelled(true); main.games.toLobby(p); return; }
            if (g.players.contains(p)) g.interact(e);
            e.setCancelled(true);
            return;
        }
        g.interact(e);
    }
    @EventHandler public void interactEntity(PlayerInteractEntityEvent e) {
        Game g = of(e.getPlayer());
        if (g == null) { if (!admin(e.getPlayer())) e.setCancelled(true); } else g.interactEntity(e);
    }
    @EventHandler public void attack(PrePlayerAttackEntityEvent e) { if (!(e.getAttacked() instanceof Player) && of(e.getPlayer()) instanceof Game g && playing(g, e.getPlayer())) g.attackEntity(e.getPlayer(), e.getAttacked()); }
    @EventHandler public void launch(ProjectileLaunchEvent e) {
        if (e.getEntity().getShooter() instanceof Player p && !playing(of(p), p) && !admin(p)) e.setCancelled(true);
    }
    @EventHandler public void projectile(ProjectileHitEvent e) {
        if (!(e.getEntity().getShooter() instanceof Player p)) return;
        Game g = of(p);
        if (playing(g, p)) g.projectileHit(p, e);
        if (playing(g, p) && g.oldRods && e.getHitEntity() instanceof Player v && v != p && playing(g, v) && !e.isCancelled() && (e.getEntity() instanceof FishHook || e.getEntity() instanceof Snowball || e.getEntity() instanceof Egg)) v.damage(.01, p);
        if (g instanceof Spleef && e.getHitBlock() != null && Spleef.floor(e.getHitBlock()) && !g.outside(e.getHitBlock().getLocation().add(.5, 0, .5), 0)) e.getHitBlock().setType(Material.AIR);
        if (g instanceof BedWars b && e.getEntity() instanceof Snowball && playing(g, p)) b.snowball(p, e.getEntity().getLocation());
    }
    @EventHandler public void egg(PlayerEggThrowEvent e) { if (of(e.getPlayer()) instanceof Game g && (g instanceof BedWars || g.oldRods)) e.setHatching(false); }
    @EventHandler public void drink(PlayerItemConsumeEvent e) {
        if (playing(of(e.getPlayer()), e.getPlayer())) of(e.getPlayer()).consume(e);
        if (of(e.getPlayer()) instanceof Cookies && e.getItem().getType() == Material.POTION) e.setReplacement(new ItemStack(Material.AIR));
        if (!(of(e.getPlayer()) instanceof BedWars b) || !playing(b, e.getPlayer())) return;
        if (e.getItem().getType() == Material.MILK_BUCKET) { e.setCancelled(true); e.getPlayer().getInventory().getItem(e.getHand()).subtract(); b.milk(e.getPlayer()); }
        else if (e.getItem().getType() == Material.POTION) e.setReplacement(new ItemStack(Material.AIR));
    }
    @EventHandler public void drop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        Game g = of(p);
        if (main.lobby.building(p)) { e.getItemDrop().remove(); return; } // throws it away
        if (!playing(g, p) || !g.itemDrops) { if (!admin(p)) e.setCancelled(true); }
        else if (g instanceof Manhunt && Manhunt.isTracker(e.getItemDrop().getItemStack())) e.setCancelled(true);
        else if (g instanceof BedWars && (e.getItemDrop().getItemStack().getType() == Material.WOODEN_SWORD || e.getItemDrop().getItemStack().getType().name().endsWith("AXE"))) e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled = true) public void pickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Game g = of(p);
        if (!playing(g, p)) { if (!admin(p)) e.setCancelled(true); }
        else if (g instanceof BedWars b) b.pickup(p, e.getItem());
    }
    @EventHandler public void inventory(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || e.getView().getTopInventory().getHolder() instanceof Menu) return;
        Game g = of(p);
        if (g == null) { if (!admin(p) && !main.lobby.editing.containsKey(p)) e.setCancelled(true); }
        else if (g.state.ordinal() < State.RUNNING.ordinal() && !(g instanceof Duel)) e.setCancelled(true);
        else if (g instanceof BedWars && e.getSlotType() == InventoryType.SlotType.ARMOR) e.setCancelled(true);
        else if (g instanceof TntTag) e.setCancelled(true);
        else if (playing(g, p)) g.clickInventory(p, e, java.util.Set.of(e.getRawSlot()));
    }
    @EventHandler(ignoreCancelled = true) public void drag(InventoryDragEvent e) { if (e.getWhoClicked() instanceof Player p && of(p) instanceof Game g && playing(g, p)) g.clickInventory(p, e, e.getRawSlots()); }
    @EventHandler(ignoreCancelled = true) public void openInventory(InventoryOpenEvent e) { if (e.getPlayer() instanceof Player p && of(p) instanceof Game g && playing(g, p)) g.openInventory(p, e.getInventory()); }
    @EventHandler public void closeInventory(InventoryCloseEvent e) { if (e.getPlayer() instanceof Player p && of(p) instanceof Game g) g.closeInventory(p, e.getInventory()); }
    @EventHandler public void craft(CraftItemEvent e) { if (e.getWhoClicked() instanceof Player p && !(of(p) instanceof SkyWars || of(p) instanceof Pillars || of(p) instanceof DeathSwap || of(p) instanceof Manhunt || of(p) instanceof SpeedUhc || of(p) instanceof SurvivalGames || of(p) instanceof Duel || admin(p))) e.setCancelled(true); else if (e.getWhoClicked() instanceof Player p && playing(of(p), p)) of(p).crafted(p, e); }
    @EventHandler public void prepareCraft(PrepareItemCraftEvent e) {
        if (!(e.getView().getPlayer() instanceof Player p)) return;
        Game g = of(p);
        if (UhcDrops.isOwn(e.getRecipe()) && !(g instanceof SpeedUhc)) e.getInventory().setResult(null);
        if (playing(g, p)) g.prepareCraft(p, e);
    }
    @EventHandler public void crafter(CrafterCraftEvent e) { if (UhcDrops.isOwn(e.getRecipe())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void enchant(org.bukkit.event.enchantment.EnchantItemEvent e) {
        if (of(e.getEnchanter()) instanceof SpeedUhc g && !g.enchantOk()) { e.setCancelled(true); SpeedUhc.noEnchanting(e.getEnchanter()); }
    }
    @EventHandler public void anvil(PrepareAnvilEvent e) {
        ItemStack from = e.getInventory().getFirstItem(), to = e.getResult();
        if (e.getView().getPlayer() instanceof Player p && of(p) instanceof SpeedUhc g && !g.enchantOk() && from != null && to != null && !to.getEnchantments().equals(from.getEnchantments())) e.setResult(null);
    }
    @EventHandler(ignoreCancelled = true) public void brew(BrewEvent e) { if (main.games.at(e.getBlock().getLocation()) instanceof Game g && !g.brewOk(e)) e.setCancelled(true); }
    @EventHandler public void swap(PlayerSwapHandItemsEvent e) { if (of(e.getPlayer()) == null && !main.lobby.editing.containsKey(e.getPlayer()) && !admin(e.getPlayer())) e.setCancelled(true); }
    @EventHandler public void bedEnter(PlayerBedEnterEvent e) { if (!(of(e.getPlayer()) instanceof Manhunt h && playing(h, e.getPlayer()))) e.setCancelled(true); }
}
