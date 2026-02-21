package ru.shokydo.cuttguns;

import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Управляет позой зарядки арбалета (от третьего лица)
 * когда игрок держит оружие в руке
 * 
 * ПРИМЕЧАНИЕ: Функциональность отключена из-за конфликта с Oraxen/BetterModel на 1.21.10
 * NOTE: Functionality disabled due to conflict with Oraxen/BetterModel on 1.21.10
 */
public class CrossbowAnimationHandler {
    private final CuttGuns plugin;
    private final Map<UUID, BukkitTask> poseTasks = new HashMap<>();

    public CrossbowAnimationHandler(CuttGuns plugin) {
        this.plugin = plugin;
    }

    /**
     * Запускает позу зарядки арбалета для игрока
     * ОТКЛЮЧЕНО из-за конфликта пакетов
     */
    public void startCrossbowPose(Player player) {
        // Отключено из-за конфликта с Oraxen/BetterModel
        // Disabled due to conflict with Oraxen/BetterModel
    }

    /**
     * Останавливает позу зарядки
     */
    public void stopCrossbowPose(Player player) {
        if (player == null) return;
        UUID uuid = player.getUniqueId();
        BukkitTask task = poseTasks.remove(uuid);
        if (task != null) {
            task.cancel();
        }
    }

    /**
     * Вызывается при выстреле
     */
    public void onShoot(Player player) {
        // Отключено
    }

    /**
     * Вызывается при начале перезарядки
     */
    public void onStartReload(Player player) {
        stopCrossbowPose(player);
    }

    /**
     * Вызывается при выходе игрока
     */
    public void onPlayerQuit(Player player) {
        stopCrossbowPose(player);
    }

    /**
     * Очищает все задачи
     */
    public void cleanup() {
        for (BukkitTask task : poseTasks.values()) {
            task.cancel();
        }
        poseTasks.clear();
    }
}
