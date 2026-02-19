package ru.shokydo.cuttguns;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PlayerDataManager {
    private final CuttGuns plugin;
    // Храним патроны по UUID предмета (уникальный идентификатор каждого оружия)
    // Ключ: UUID предмета-оружия, Значение: текущий патрон в магазине
    private final Map<String, Integer> weaponAmmoMap = new HashMap<>();
    // Кэш для отслеживания, какой игрок держит какой UUID оружия
    private final Map<UUID, String> playerCurrentWeaponUuid = new HashMap<>();
    
    public PlayerDataManager(CuttGuns plugin) {
        this.plugin = plugin;
    }

    public PlayerWeaponData getPlayerData(UUID uuid) {
        return plugin.playerData.computeIfAbsent(uuid, k -> new PlayerWeaponData(uuid));
    }

    public void saveAll() {
        // Сохранение данных
    }

    /**
     * Получает UUID предмета из ItemStack
     */
    public String getItemUuid(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            plugin.debug("getItemUuid - No item or no meta");
            return null;
        }
        
        NamespacedKey uuidKey = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_uuid");
        String uuid = item.getItemMeta().getPersistentDataContainer().get(uuidKey, PersistentDataType.STRING);
        plugin.debug("getItemUuid - UUID: " + uuid);
        return uuid;
    }

    /**
     * Получает ID оружия из ItemStack
     */
    public String getItemWeaponId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            plugin.debug("getItemWeaponId - No item or no meta");
            return null;
        }
        
        NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_id");
        String id = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        plugin.debug("getItemWeaponId - ID: " + id);
        return id;
    }

    /**
     * Устанавливает количество патронов для конкретного UUID оружия
     */
    public void setAmmoForWeapon(String weaponUuid, int ammo) {
        if (weaponUuid != null) {
            weaponAmmoMap.put(weaponUuid, ammo);
            plugin.debug("Set ammo " + ammo + " for weapon UUID " + weaponUuid);
        }
    }

    /**
     * Получает количество патронов для конкретного UUID оружия
     */
    public int getAmmoForWeapon(String weaponUuid) {
        if (weaponUuid == null) return 0;
        return weaponAmmoMap.getOrDefault(weaponUuid, 0);
    }

    /**
     * Добавляет патроны к конкретному UUID оружия
     */
    public void addAmmoToWeapon(String weaponUuid, int amount) {
        if (weaponUuid == null) return;
        int current = getAmmoForWeapon(weaponUuid);
        setAmmoForWeapon(weaponUuid, current + amount);
    }

    /**
     * Удаляет патроны из конкретного UUID оружия
     */
    public void removeAmmoFromWeapon(String weaponUuid, int amount) {
        if (weaponUuid == null) return;
        int current = getAmmoForWeapon(weaponUuid);
        setAmmoForWeapon(weaponUuid, Math.max(0, current - amount));
    }

    /**
     * Обновляет текущее UUID оружия для игрока
     */
    public void setCurrentWeaponUuid(Player player, String weaponUuid) {
        if (weaponUuid != null && !weaponUuid.isEmpty()) {
            playerCurrentWeaponUuid.put(player.getUniqueId(), weaponUuid);
            plugin.debug("Set current weapon UUID " + weaponUuid + " for player " + player.getName());
        } else {
            playerCurrentWeaponUuid.remove(player.getUniqueId());
            plugin.debug("Cleared current weapon UUID for player " + player.getName());
        }
    }

    /**
     * Получает текущее UUID оружия для игрока
     */
    public String getCurrentWeaponUuid(Player player) {
        String uuid = playerCurrentWeaponUuid.get(player.getUniqueId());
        plugin.debug("getCurrentWeaponUuid for " + player.getName() + ": " + uuid);
        return uuid;
    }

    /**
     * Обновляет информацию о патронах при смене оружия
     */
    public void updateWeaponAmmo(Player player, ItemStack weaponItem) {
        String weaponUuid = getItemUuid(weaponItem);
        String weaponId = getItemWeaponId(weaponItem);
        
        plugin.debug("updateWeaponAmmo - Player: " + player.getName());
        plugin.debug("updateWeaponAmmo - Item UUID: " + weaponUuid);
        plugin.debug("updateWeaponAmmo - Item ID: " + weaponId);
        
        if (weaponUuid == null || weaponId == null) {
            plugin.debug("No weapon UUID or ID found in item");
            return;
        }
        
        Weapon weapon = plugin.getWeaponManager().getWeapon(weaponId);
        if (weapon == null) {
            plugin.debug("Weapon not found: " + weaponId);
            return;
        }
        
        // Если для этого UUID ещё нет патронов, инициализируем
        if (!weaponAmmoMap.containsKey(weaponUuid)) {
            int initialAmmo = player.getGameMode() == org.bukkit.GameMode.CREATIVE 
                ? weapon.getAmmoConfig().getMaxAmmo() : 0;
            setAmmoForWeapon(weaponUuid, initialAmmo);
            plugin.debug("Initialized ammo for new weapon UUID " + weaponUuid + ": " + initialAmmo);
        } else {
            plugin.debug("Existing weapon UUID " + weaponUuid + " has ammo: " + weaponAmmoMap.get(weaponUuid));
        }
        
        // Обновляем текущее UUID оружия для игрока
        setCurrentWeaponUuid(player, weaponUuid);
        
        plugin.debug("Updated weapon ammo for " + player.getName() + ": UUID=" + weaponUuid + ", Ammo=" + getAmmoForWeapon(weaponUuid));
    }

    /**
     * Очищает данные для игрока при выходе
     */
    public void clearPlayerData(Player player) {
        playerCurrentWeaponUuid.remove(player.getUniqueId());
        // Не очищаем weaponAmmoMap - патроны сохраняются за UUID оружия
    }

    /**
     * Проверяет, есть ли патроны у текущего оружия игрока
     */
    public boolean hasAmmo(Player player) {
        String weaponUuid = getCurrentWeaponUuid(player);
        if (weaponUuid == null) {
            return false;
        }
        int ammo = getAmmoForWeapon(weaponUuid);
        return ammo > 0;
    }

    /**
     * Получает количество патронов текущего оружия игрока
     */
    public int getCurrentAmmo(Player player) {
        String weaponUuid = getCurrentWeaponUuid(player);
        if (weaponUuid == null) {
            return 0;
        }
        return getAmmoForWeapon(weaponUuid);
    }

    /**
     * Устанавливает количество патронов текущего оружия игрока
     */
    public void setCurrentAmmo(Player player, int ammo) {
        String weaponUuid = getCurrentWeaponUuid(player);
        if (weaponUuid != null) {
            int oldAmmo = getAmmoForWeapon(weaponUuid);
            setAmmoForWeapon(weaponUuid, ammo);
            // Логируем только при изменении количества патронов
            if (oldAmmo != ammo) {
                plugin.debug("Ammo changed for " + player.getName() + " (UUID: " + weaponUuid + "): " + oldAmmo + " -> " + ammo);
            }
        }
    }

    /**
     * Получает общее количество патронов подходящего типа в инвентаре игрока
     */
    public int getTotalAmmoCount(Player player, Weapon weapon) {
        int total = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && isAmmoItemForWeapon(item, weapon)) {
                total += item.getAmount();
            }
        }
        return total;
    }

    /**
     * Получает название типа патронов текущего оружия
     */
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

    /**
     * Проверяет, является ли предмет патроном данного типа
     */
    private boolean isAmmoItem(ItemStack item, AmmoType ammo) {
        if (item == null || !item.hasItemMeta()) return false;

        try {
            Object itemMeta = item.getItemMeta();
            if (itemMeta == null) return false;

            Class<?> metaClass = itemMeta.getClass();

            java.lang.reflect.Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
            hasCustomModelData.setAccessible(true);

            if (!(boolean) hasCustomModelData.invoke(itemMeta)) return false;

            java.lang.reflect.Method getCustomModelData = metaClass.getMethod("getCustomModelData");
            getCustomModelData.setAccessible(true);

            int cmd = (int) getCustomModelData.invoke(itemMeta);

            if (cmd == ammo.getCustomModelData()) {
                if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
                    String display = ChatColor.stripColor(item.getItemMeta().getDisplayName()).trim();
                    String expected = stripHexTags(ammo.getName());
                    expected = ChatColor.stripColor(expected).trim();
                    if (!expected.isEmpty() && display.equalsIgnoreCase(expected)) {
                        return true;
                    } else {
                        return false;
                    }
                }
                return true;
            }
            return false;
        } catch (Exception e) {
            plugin.getLogger().warning("Error checking ammo item: " + e.getMessage());
            return false;
        }
    }

    /**
     * Удаляет патроны из инвентаря игрока
     */
    public void removeAmmo(Player player, Weapon weapon, int amount) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (amount <= 0) break;
            if (item != null && isAmmoItemForWeapon(item, weapon)) {
                int toRemove = Math.min(amount, item.getAmount());
                if (toRemove == item.getAmount()) {
                    item.setAmount(0);
                } else {
                    item.setAmount(item.getAmount() - toRemove);
                }
                amount -= toRemove;
            }
        }
    }

    /**
     * Проверяет, является ли предмет патроном для данного оружия
     */
    private boolean isAmmoItemForWeapon(ItemStack item, Weapon weapon) {
        if (item == null || !item.hasItemMeta()) return false;

        try {
            Object itemMeta = item.getItemMeta();
            if (itemMeta == null) return false;

            Class<?> metaClass = itemMeta.getClass();

            java.lang.reflect.Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
            hasCustomModelData.setAccessible(true);

            if (!(boolean) hasCustomModelData.invoke(itemMeta)) return false;

            java.lang.reflect.Method getCustomModelData = metaClass.getMethod("getCustomModelData");
            getCustomModelData.setAccessible(true);

            int cmd = (int) getCustomModelData.invoke(itemMeta);

            for (String ammoType : weapon.getAmmoConfig().getAmmoTypes()) {
                AmmoType ammo = plugin.getWeaponManager().getAmmoType(ammoType);
                if (ammo != null && ammo.getCustomModelData() == cmd) {
                    if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
                        String display = ChatColor.stripColor(item.getItemMeta().getDisplayName()).trim();
                        String expected = stripHexTags(ammo.getName());
                        expected = ChatColor.stripColor(expected).trim();
                        if (!expected.isEmpty() && display.equalsIgnoreCase(expected)) {
                            return true;
                        } else {
                            continue;
                        }
                    }
                    return true;
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Error checking ammo item: " + e.getMessage());
        }

        return false;
    }

    private String stripHexTags(String input) {
        if (input == null) return "";
        return input.replaceAll("<#([A-Fa-f0-9]{6})>", "");
    }
}
