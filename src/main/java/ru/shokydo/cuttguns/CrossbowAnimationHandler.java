package ru.shokydo.cuttguns;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.WrappedDataWatcher;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Управляет позой зарядки арбалета (от третьего лица)
 * когда игрок держит оружие в руке
 * Использует метаданные сущности для установки позы
 */
public class CrossbowAnimationHandler {
    private final CuttGuns plugin;
    private final Map<UUID, BukkitTask> poseTasks = new HashMap<>();
    
    public CrossbowAnimationHandler(CuttGuns plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Запускает позу зарядки арбалета для игрока
     */
    public void startCrossbowPose(Player player) {
        if (player == null) return;
        
        UUID uuid = player.getUniqueId();
        
        // Отменяем предыдущую задачу если есть
        stopCrossbowPose(player);
        
        // Устанавливаем позу зарядки
        setChargingPose(player, true);
        
        // Запускаем задачу для постоянного обновления позы
        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline()) {
                    stopCrossbowPose(player);
                    return;
                }
                
                // Проверяем, что игрок всё ещё держит оружие
                ItemStack hand = player.getInventory().getItemInMainHand();
                String weaponId = plugin.getPlayerDataManager().getItemWeaponId(hand);
                if (weaponId == null) {
                    stopCrossbowPose(player);
                    return;
                }
                
                // Обновляем позу
                setChargingPose(player, true);
            }
        }.runTaskTimer(plugin, 20L, 20L); // Обновляем раз в секунду
        
        poseTasks.put(uuid, task);
        plugin.debug("Started crossbow pose for " + player.getName());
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
        
        // Сбрасываем позу
        setChargingPose(player, false);
        plugin.debug("Stopped crossbow pose for " + player.getName());
    }
    
    /**
     * Устанавливает позу зарядки арбалета
     * @param player игрок
     * @param charging true = поза зарядки, false = обычная поза
     */
    private void setChargingPose(Player player, boolean charging) {
        try {
            // Используем пакет ENTITY_METADATA для обновления метаданных
            PacketContainer packet = ProtocolLibrary.getProtocolManager()
                    .createPacket(PacketType.Play.Server.ENTITY_METADATA);
            
            packet.getIntegers().write(0, player.getEntityId());
            
            // Создаём DataWatcher для обновления
            WrappedDataWatcher watcher = new WrappedDataWatcher();
            
            // Byte 0 - Flags (битовое поле)
            // Бит 0x10 (16) - это флаг "charging crossbow"
            byte flags = charging ? (byte) 0x10 : (byte) 0x00;
            
            // Для совместимости с разными версиями используем Optional
            watcher.setObject(
                new WrappedDataWatcher.WrappedDataWatcherObject(
                    0, // Index 0 - Flags
                    WrappedDataWatcher.Registry.get(Byte.class)
                ),
                Optional.of(flags)
            );
            
            packet.getWatchableCollectionModifier().write(0, watcher.getWatchableObjects());
            
            // Отправляем пакет всем игрокам кроме самого себя
            for (Player p : player.getWorld().getPlayers()) {
                if (!p.equals(player)) {
                    ProtocolLibrary.getProtocolManager().sendServerPacket(p, packet);
                }
            }
            
            plugin.debug("Set charging pose for " + player.getName() + ": " + charging);
        } catch (Exception e) {
            plugin.debug("Error setting charging pose: " + e.getMessage());
        }
    }
    
    /**
     * Обновляет состояние при выстреле
     */
    public void onShoot(Player player) {
        // Кратковременно сбрасываем и перезапускаем позу
        stopCrossbowPose(player);
        
        // Перезапускаем через небольшую задержку
        new BukkitRunnable() {
            @Override
            public void run() {
                if (player.isOnline()) {
                    startCrossbowPose(player);
                }
            }
        }.runTaskLater(plugin, 5L);
    }
    
    /**
     * Очищает все задачи при выходе игрока
     */
    public void onPlayerQuit(Player player) {
        stopCrossbowPose(player);
    }
    
    /**
     * Очищает все задачи при отключении плагина
     */
    public void cleanup() {
        for (BukkitTask task : poseTasks.values()) {
            if (task != null) {
                task.cancel();
            }
        }
        poseTasks.clear();
    }
}
