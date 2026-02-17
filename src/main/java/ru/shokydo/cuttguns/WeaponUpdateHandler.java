package ru.shokydo.cuttguns;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;

public class WeaponUpdateHandler implements Listener {
    private final CuttGuns plugin;

    public WeaponUpdateHandler(CuttGuns plugin) {
        this.plugin = plugin;
    }

    /**
     * Обновляет информацию о текущем оружии при смене предмета в руке
     * Добавлена задержка для правильной обработки метаданных
     */
    @EventHandler
    public void onItemHeld(PlayerItemHeldEvent e) {
        // Добавляем задержку в 1 тик, чтобы дать системе обновить метаданные
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            updateWeaponForPlayer(e.getPlayer());
        }, 1L);
    }

    /**
     * Обновляет информацию при клике в инвентаре
     */
    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof org.bukkit.entity.Player) {
            org.bukkit.entity.Player player = (org.bukkit.entity.Player) e.getWhoClicked();
            // Обновляем только если клик был по слоту хотбара или руке
            if (e.getSlot() >= 0 && e.getSlot() <= 8) {
                updateWeaponForPlayer(player);
            }
        }
    }

    /**
     * Обновляет информацию при перетаскивании предметов
     */
    @EventHandler
    public void onInventoryDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof org.bukkit.entity.Player) {
            org.bukkit.entity.Player player = (org.bukkit.entity.Player) e.getWhoClicked();
            // Проверяем, что перетаскивание затрагивает хотбар
            for (int slot : e.getRawSlots()) {
                if (slot >= 0 && slot <= 8) {
                    updateWeaponForPlayer(player);
                    break;
                }
            }
        }
    }

    /**
     * Обновляет информацию при свапе предметов между руками
     */
    @EventHandler
    public void onSwapHandItems(PlayerSwapHandItemsEvent e) {
        // Добавляем задержку для правильной обработки метаданных
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            updateWeaponForPlayer(e.getPlayer());
        }, 1L);
    }

    /**
     * Обновляет информацию при закрытии инвентаря
     */
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof org.bukkit.entity.Player) {
            org.bukkit.entity.Player player = (org.bukkit.entity.Player) e.getPlayer();
            updateWeaponForPlayer(player);
        }
    }

    /**
     * Основной метод обновления информации о текущем оружии
     */
    private void updateWeaponForPlayer(org.bukkit.entity.Player player) {
        plugin.debug("Updating weapon for " + player.getName());

        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());

        // Получаем предмет в правой руке (основная рука)
        ItemStack mainHand = player.getInventory().getItemInMainHand();

        // Проверяем, есть ли оружие в руке
        String newWeaponId = detectWeaponId(mainHand);

        plugin.debug("Detected weapon ID: " + newWeaponId);

        // Если оружие изменилось
        if (!newWeaponId.equals(pwd.getCurrentWeaponId())) {
            plugin.debug("Weapon changed from " + pwd.getCurrentWeaponId() + " to " + newWeaponId);

            // Обновляем ID оружия
            pwd.setCurrentWeaponId(newWeaponId);

            // Если новое оружие найдено
            if (!newWeaponId.isEmpty()) {
                Weapon weapon = plugin.getWeaponManager().getWeapon(newWeaponId);
                if (weapon != null) {
                    // Устанавливаем количество патронов по умолчанию
                    // В креативе игрок получает полный магазин, в других режимах - пустой
                    if (player.getGameMode() == GameMode.CREATIVE) {
                        pwd.setCurrentAmmo(weapon.getAmmoConfig().getMaxAmmo());
                        plugin.debug("Set ammo to max (" + weapon.getAmmoConfig().getMaxAmmo() + ") in creative mode");
                    } else {
                        pwd.setCurrentAmmo(0);
                        plugin.debug("Set ammo to 0 in survival mode");
                    }

                    pwd.setReloading(false);

                    // Сбрасываем зум, если он был активен
                    if (pwd.isZoomed()) {
                        new ZoomHandler(plugin).forceCloseZoom(player);
                    }
                }
            } else {
                // Нет оружия в руке
                plugin.debug("No weapon in hand");
                pwd.setCurrentAmmo(0);
                pwd.setReloading(false);
                if (pwd.isZoomed()) {
                    new ZoomHandler(plugin).forceCloseZoom(player);
                }
            }
        }

        // Всегда обновляем информацию о патронах для текущего оружия
        updateAmmoCountForCurrentWeapon(player, pwd);
    }

    /**
     * Обновляет количество патронов для текущего оружия
     */
    private void updateAmmoCountForCurrentWeapon(org.bukkit.entity.Player player, PlayerWeaponData pwd) {
        String currentWeaponId = pwd.getCurrentWeaponId();
        if (currentWeaponId.isEmpty()) return;

        Weapon weapon = plugin.getWeaponManager().getWeapon(currentWeaponId);
        if (weapon == null) return;

        plugin.debug("Updating ammo count for weapon: " + currentWeaponId);

        // Получаем все патроны нужного типа в инвентаре
        int totalAmmo = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && isAmmoItem(item, weapon)) {
                totalAmmo += item.getAmount();
            }
        }

        plugin.debug("Total ammo in inventory: " + totalAmmo);

        // Обновляем общее количество патронов этого типа
        plugin.getPlayerDataManager().updateAmmoData(player);
    }

    /**
     * Проверяет, является ли предмет патроном для данного оружия
     */
    private boolean isAmmoItem(ItemStack item, Weapon weapon) {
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

            // Проверяем, соответствует ли CMD одному из типов патронов оружия
            for (String ammoType : weapon.getAmmoConfig().getAmmoTypes()) {
                AmmoType ammo = plugin.getWeaponManager().getAmmoType(ammoType);
                if (ammo != null && ammo.getCustomModelData() == cmd) {
                    return true;
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Error checking ammo item: " + e.getMessage());
        }

        return false;
    }

    /**
     * Определяет ID оружия по предмету в руке
     */
    private String detectWeaponId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return "";

        try {
            Object itemMeta = item.getItemMeta();
            if (itemMeta == null) return "";

            Class<?> metaClass = itemMeta.getClass();

            // Получаем метод hasCustomModelData и устанавливаем доступ
            java.lang.reflect.Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
            hasCustomModelData.setAccessible(true);

            if (!(boolean) hasCustomModelData.invoke(itemMeta)) return "";

            // Получаем метод getCustomModelData и устанавливаем доступ
            java.lang.reflect.Method getCustomModelData = metaClass.getMethod("getCustomModelData");
            getCustomModelData.setAccessible(true);

            int currentCMD = (int) getCustomModelData.invoke(itemMeta);

            plugin.debug("Item CMD: " + currentCMD);

            // Ищем оружие с соответствующим CMD
            for (Weapon weapon : plugin.getWeaponManager().getWeapons().values()) {
                if (weapon.matchesCustomModelData(currentCMD)) {
                    plugin.debug("Found matching weapon: " + weapon.getId() + " (CMD: " + weapon.getCustomModelData() + ")");
                    return weapon.getId();
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Error detecting weapon: " + e.getMessage());
        }

        return "";
    }
}