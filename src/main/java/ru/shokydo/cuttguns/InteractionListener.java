package ru.shokydo.cuttguns;

import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class InteractionListener implements Listener {
    private final CuttGuns plugin;

    public InteractionListener(CuttGuns plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onItemHold(PlayerItemHeldEvent e) {
        ItemStack newItem = e.getPlayer().getInventory().getItem(e.getNewSlot());
        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
        String detectedWeaponId = detectWeaponId(newItem);
        String detectedWeaponUuid = plugin.getPlayerDataManager().getItemUuid(newItem);

        if (detectedWeaponId != null) {
            if (!pwd.getCurrentWeaponId().equals(detectedWeaponId) || 
                (detectedWeaponUuid != null && !detectedWeaponUuid.equals(plugin.getPlayerDataManager().getCurrentWeaponUuid(e.getPlayer())))) {
                pwd.setCurrentWeaponId(detectedWeaponId);
                
                if (detectedWeaponUuid != null) {
                    // Обновляем патроны для этого UUID оружия
                    plugin.getPlayerDataManager().updateWeaponAmmo(e.getPlayer(), newItem);
                    pwd.setCurrentAmmo(plugin.getPlayerDataManager().getAmmoForWeapon(detectedWeaponUuid));
                } else {
                    // Нет UUID - используем старую логику
                    Weapon weapon = plugin.getWeaponManager().getWeapon(detectedWeaponId);
                    if (weapon != null) {
                        pwd.setCurrentAmmo(weapon.getAmmoConfig().getMaxAmmo());
                    }
                }
                
                pwd.setReloading(false);
                if (pwd.isZoomed()) {
                    new ZoomHandler(plugin).forceCloseZoom(e.getPlayer());
                }
            }
        } else if (!pwd.getCurrentWeaponId().isEmpty()) {
            pwd.setCurrentWeaponId("");
            pwd.setCurrentAmmo(0);
            pwd.setReloading(false);
            if (pwd.isZoomed()) {
                new ZoomHandler(plugin).forceCloseZoom(e.getPlayer());
            }
        }
    }

    private String detectWeaponId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return null;
        NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_id");
        if (meta.getPersistentDataContainer().has(key, PersistentDataType.STRING)) {
            return meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        }
        return null;
    }
}
