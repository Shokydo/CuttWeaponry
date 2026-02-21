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
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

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
        plugin.debug("=== updateWeaponForPlayer: " + player.getName() + " ===");

        PlayerWeaponData pwd = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());

        // Получаем предмет в правой руке (основная рука)
        ItemStack mainHand = player.getInventory().getItemInMainHand();

        // Проверяем, есть ли оружие в руке
        String newWeaponId = detectWeaponId(mainHand);
        String newWeaponUuid = plugin.getPlayerDataManager().getItemUuid(mainHand);

        // Если оружие изменилось (по ID или UUID)
        if (!newWeaponId.equals(pwd.getCurrentWeaponId()) ||
            (newWeaponUuid != null && !newWeaponUuid.equals(plugin.getPlayerDataManager().getCurrentWeaponUuid(player)))) {
            plugin.debug("Weapon changed from " + pwd.getCurrentWeaponId() + " to " + newWeaponId);

            // Обновляем ID оружия
            pwd.setCurrentWeaponId(newWeaponId);

            // Обновляем данные о патронах для нового оружия
            if (!newWeaponId.isEmpty() && newWeaponUuid != null) {
                Weapon weapon = plugin.getWeaponManager().getWeapon(newWeaponId);
                if (weapon != null) {
                    // Обновляем патроны для этого UUID оружия
                    plugin.getPlayerDataManager().updateWeaponAmmo(player, mainHand);
                    pwd.setCurrentAmmo(plugin.getPlayerDataManager().getAmmoForWeapon(newWeaponUuid));
                    plugin.debug("Loaded ammo: " + pwd.getCurrentAmmo() + " for weapon UUID " + newWeaponUuid);

                    pwd.setReloading(false);

                    // Сбрасываем зум, если он был активен
                    if (pwd.isZoomed()) {
                        new ZoomHandler(plugin).forceCloseZoom(player);
                    }
                    
                    // Сбрасываем заряд при смене оружия
                    pwd.setChargeLevel(0);
                    pwd.setCharging(false);
                    if (pwd.getChargeTask() != null) {
                        pwd.getChargeTask().cancel();
                        pwd.setChargeTask(null);
                    }

                    // Запускаем позу зарядки арбалета
                    plugin.getCrossbowAnimationHandler().startCrossbowPose(player);
                }
            } else {
                // Нет оружия в руке
                plugin.debug("No weapon in hand");
                pwd.setCurrentAmmo(0);
                pwd.setReloading(false);
                if (pwd.isZoomed()) {
                    new ZoomHandler(plugin).forceCloseZoom(player);
                }
                // Останавливаем позу зарядки арбалета
                plugin.getCrossbowAnimationHandler().stopCrossbowPose(player);
            }
        }
    }

    /**
     * Определяет ID оружия по предмету в руке
     */
    private String detectWeaponId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return "";
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return "";
        NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttGuns.class), "gun_id");
        if (meta.getPersistentDataContainer().has(key, PersistentDataType.STRING)) {
            String gid = meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
            return gid != null ? gid : "";
        }
        return "";
    }
}