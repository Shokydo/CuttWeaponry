package ru.shokydo.cuttguns;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class ProtectionHandler implements Listener {
    private final CuttGuns plugin;
    private boolean undropable;
    private boolean unswapable;

    public ProtectionHandler(CuttGuns plugin) {
        this.plugin = plugin;
        reloadConfig();
    }

    public void reloadConfig() {
        this.undropable = plugin.getConfig().getBoolean("undropable", true);
        this.unswapable = plugin.getConfig().getBoolean("unswapable", true);
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        if (!undropable) return;
        if (isWeapon(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
            e.getPlayer().playSound(e.getPlayer().getLocation(), "minecraft:block.note_block.bass", org.bukkit.SoundCategory.PLAYERS, 0.3f, 0.5f);
        }
    }

    @EventHandler
    public void onSwapHands(PlayerSwapHandItemsEvent e) {
        if (!unswapable) return;
        if (isWeapon(e.getMainHandItem()) || isWeapon(e.getOffHandItem())) {
            e.setCancelled(true);
            e.getPlayer().playSound(e.getPlayer().getLocation(), "minecraft:block.note_block.bass", org.bukkit.SoundCategory.PLAYERS, 0.3f, 0.5f);
        }
    }

    @EventHandler
    public void onSlotChange(PlayerItemHeldEvent e) {
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
        if (pwd.isZoomed()) {
            new ZoomHandler(plugin).forceCloseZoom(e.getPlayer());
        }
        if (!unswapable) return;
        if (pwd.isReloading()) {
            Weapon weapon = plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
            if (weapon != null) {
                e.setCancelled(true);
                e.getPlayer().playSound(e.getPlayer().getLocation(), "minecraft:block.note_block.bass", org.bukkit.SoundCategory.PLAYERS, 0.3f, 0.5f);
            }
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player p = (Player) e.getWhoClicked();
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(p.getUniqueId());

        if (pwd.isZoomed() && (e.getInventory().getType() == InventoryType.PLAYER || e.getInventory().getType() == InventoryType.CRAFTING)) {
            if (org.bukkit.Bukkit.isPrimaryThread()) {
                new ZoomHandler(plugin).forceCloseZoom(p);
            } else {
                org.bukkit.Bukkit.getScheduler().runTask(plugin, () ->
                        new ZoomHandler(plugin).forceCloseZoom(p)
                );
            }
        }

        if (!undropable && !unswapable) return;
        if (pwd.isReloading() || pwd.isZoomed()) {
            if ((e.getCursor() != null && isWeapon(e.getCursor())) || (e.getCurrentItem() != null && isWeapon(e.getCurrentItem()))) {
                e.setCancelled(true);
                p.playSound(p.getLocation(), "minecraft:block.note_block.bass", org.bukkit.SoundCategory.PLAYERS, 0.3f, 0.5f);
            }
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(e.getEntity().getUniqueId());
        if (pwd.isZoomed()) {
            new ZoomHandler(plugin).forceCloseZoom(e.getEntity());
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
        if (pwd.isZoomed()) {
            new ZoomHandler(plugin).forceCloseZoom(e.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
        if (pwd.isZoomed()) {
            new ZoomHandler(plugin).forceCloseZoom(e.getPlayer());
        }
    }

    private boolean isWeapon(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_id");
        if (!meta.getPersistentDataContainer().has(key, PersistentDataType.STRING)) return false;
        String gid = meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        return plugin.getWeaponManager().getWeapon(gid) != null;
    }
}