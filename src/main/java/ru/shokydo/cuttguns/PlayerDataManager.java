package ru.shokydo.cuttguns;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PlayerDataManager {
    private final CuttGuns plugin;
    private final Map<UUID, PlayerWeaponData> playerData = new HashMap<>();
    private final Map<UUID, Map<String, Integer>> ammoCounts = new HashMap<>();
    private final Map<UUID, Map<String, Boolean>> reloadingStates = new HashMap<>();
    private final Map<UUID, Map<String, Boolean>> zoomStates = new HashMap<>();

    public PlayerDataManager(CuttGuns plugin) {
        this.plugin = plugin;
    }

    public PlayerWeaponData getPlayerData(UUID uuid) {
        return playerData.computeIfAbsent(uuid, k -> new PlayerWeaponData(uuid));
    }

    public void saveAll() {
        // Сохранение данных
    }

    public boolean hasAmmoData(UUID uuid, String ammoType) {
        return ammoCounts.containsKey(uuid) && ammoCounts.get(uuid).containsKey(ammoType);
    }

    public int getAmmoCount(UUID uuid, String ammoType) {
        if (!hasAmmoData(uuid, ammoType)) {
            return 0;
        }
        return ammoCounts.get(uuid).get(ammoType);
    }

    public boolean isReloading(UUID uuid, String ammoType) {
        return reloadingStates.containsKey(uuid) &&
                reloadingStates.get(uuid).containsKey(ammoType) &&
                reloadingStates.get(uuid).get(ammoType);
    }

    public boolean isZoomed(UUID uuid, String ammoType) {
        return zoomStates.containsKey(uuid) &&
                zoomStates.get(uuid).containsKey(ammoType) &&
                zoomStates.get(uuid).get(ammoType);
    }

    public void updateAmmoData(Player player) {
        plugin.debug("Updating ammo data for " + player.getName());

        UUID uuid = player.getUniqueId();
        ammoCounts.putIfAbsent(uuid, new HashMap<>());
        reloadingStates.putIfAbsent(uuid, new HashMap<>());
        zoomStates.putIfAbsent(uuid, new HashMap<>());

        // Получаем все типы оружия
        for (Weapon weapon : plugin.getWeaponManager().getWeapons().values()) {
            // Получаем ID всех типов патронов для этого оружия
            List<String> ammoTypeIds = weapon.getAmmoConfig().getAmmoTypes();

            for (String ammoTypeId : ammoTypeIds) {
                int count = 0;
                AmmoType ammo = plugin.getWeaponManager().getAmmoType(ammoTypeId);

                if (ammo == null) continue;

                for (ItemStack item : player.getInventory().getContents()) {
                    if (item != null && isAmmoItem(item, ammo)) {
                        count += item.getAmount();
                    }
                }

                ammoCounts.get(uuid).put(ammoTypeId, count);
                plugin.debug("Ammo count for " + ammoTypeId + ": " + count);
            }
        }
    }

    public String getCurrentAmmoName(Player player, Weapon weapon) {
        for (String ammoTypeId : weapon.getAmmoConfig().getAmmoTypes()) {
            AmmoType ammo = plugin.getWeaponManager().getAmmoType(ammoTypeId);
            if (ammo != null) {
                for (ItemStack item : player.getInventory().getContents()) {
                    if (item != null && isAmmoItem(item, ammo)) {
                        return ammo.getName();
                    }
                }
            }
        }
        return "";
    }

    public int getTotalAmmoCount(Player player, Weapon weapon) {
        int total = 0;
        List<String> ammoTypeIds = weapon.getAmmoConfig().getAmmoTypes();

        for (String ammoTypeId : ammoTypeIds) {
            AmmoType ammo = plugin.getWeaponManager().getAmmoType(ammoTypeId);
            if (ammo != null) {
                for (ItemStack item : player.getInventory().getContents()) {
                    if (item != null && isAmmoItem(item, ammo)) {
                        total += item.getAmount();
                    }
                }
            }
        }

        plugin.debug("Total ammo count for weapon: " + total);
        return total;
    }

    public void removeAmmo(Player player, Weapon weapon, int amount) {
        plugin.debug("Removing " + amount + " ammo from " + player.getName());

        List<String> ammoTypeIds = weapon.getAmmoConfig().getAmmoTypes();

        for (ItemStack item : player.getInventory().getContents()) {
            if (amount <= 0) break;

            if (item != null) {
                for (String ammoTypeId : ammoTypeIds) {
                    AmmoType ammo = plugin.getWeaponManager().getAmmoType(ammoTypeId);
                    if (ammo != null && isAmmoItem(item, ammo)) {
                        int toRemove = Math.min(amount, item.getAmount());
                        if (toRemove == item.getAmount()) {
                            item.setAmount(0);
                        } else {
                            item.setAmount(item.getAmount() - toRemove);
                        }
                        amount -= toRemove;
                        break;
                    }
                }
            }
        }

        // Обновляем данные об амуниции
        updateAmmoData(player);
    }

    private boolean isAmmoItem(ItemStack item, AmmoType ammo) {
        if (item == null || !item.hasItemMeta()) return false;

        try {
            Object itemMeta = item.getItemMeta();
            if (itemMeta == null) return false;

            Class<?> metaClass = itemMeta.getClass();

            // Получаем метод hasCustomModelData и устанавливаем доступ
            java.lang.reflect.Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
            hasCustomModelData.setAccessible(true);

            if (!(boolean) hasCustomModelData.invoke(itemMeta)) return false;

            // Получаем метод getCustomModelData и устанавливаем доступ
            java.lang.reflect.Method getCustomModelData = metaClass.getMethod("getCustomModelData");
            getCustomModelData.setAccessible(true);

            int cmd = (int) getCustomModelData.invoke(itemMeta);

            return cmd == ammo.getCustomModelData();
        } catch (Exception e) {
            plugin.getLogger().warning("Error checking ammo item: " + e.getMessage());
            return false;
        }
    }

    private AmmoType detectAmmoType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;

        try {
            Object itemMeta = item.getItemMeta();
            if (itemMeta == null) return null;

            Class<?> metaClass = itemMeta.getClass();

            // Получаем метод hasCustomModelData и устанавливаем доступ
            java.lang.reflect.Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
            hasCustomModelData.setAccessible(true);

            if (!(boolean) hasCustomModelData.invoke(itemMeta)) return null;

            // Получаем метод getCustomModelData и устанавливаем доступ
            java.lang.reflect.Method getCustomModelData = metaClass.getMethod("getCustomModelData");
            getCustomModelData.setAccessible(true);

            int cmd = (int) getCustomModelData.invoke(itemMeta);

            for (AmmoType ammo : plugin.getWeaponManager().getAmmoTypes().values()) {
                if (ammo.getCustomModelData() == cmd) {
                    return ammo;
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Error detecting ammo: " + e.getMessage());
        }

        return null;
    }
}