package ru.shokydo.cuttguns;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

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

        if (detectedWeaponId != null) {
            if (!pwd.getCurrentWeaponId().equals(detectedWeaponId)) {
                pwd.setCurrentWeaponId(detectedWeaponId);
                Weapon weapon = plugin.getWeaponManager().getWeapon(detectedWeaponId);
                if (weapon != null) {
                    pwd.setCurrentAmmo(weapon.getAmmoConfig().getMaxAmmo());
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
        if (meta == null || !meta.hasCustomModelData()) return null;

        int cmd = meta.getCustomModelData();
        for (Weapon weapon : plugin.getWeaponManager().getWeapons().values()) {
            if (weapon.getCustomModelData() == cmd ||
                    (weapon.getZoomCustomModelData() != null && weapon.getZoomCustomModelData() == cmd)) {
                return weapon.getId();
            }
        }
        return null;
    }
}