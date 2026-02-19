package ru.shokydo.cuttguns;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.EnumWrappers;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Управляет анимацией заряженного арбалета (от третьего лица)
 * когда игрок держит оружие в руке
 */
public class CrossbowAnimationHandler {
    private final CuttGuns plugin;
    private final Map<UUID, BukkitTask> animationTasks = new HashMap<>();
    
    public CrossbowAnimationHandler(CuttGuns plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Запускает анимацию заряженного арбалета для игрока
     */
    public void startCrossbowAnimation(Player player) {
        if (player == null) return;
        
        UUID uuid = player.getUniqueId();
        
        // Отменяем предыдущую задачу если есть
        stopCrossbowAnimation(player);
        
        // Отправляем пакет начала зарядки (START)
        sendCrossbowPacket(player, 0);
        
        // Запускаем задачу для постоянного обновления (чтобы арбалет оставался заряженным)
        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline()) {
                    stopCrossbowAnimation(player);
                    return;
                }
                
                // Проверяем, что игрок всё ещё держит оружие
                ItemStack hand = player.getInventory().getItemInMainHand();
                String weaponId = plugin.getPlayerDataManager().getItemWeaponId(hand);
                if (weaponId == null) {
                    stopCrossbowAnimation(player);
                    return;
                }
                
                // Периодически отправляем START чтобы арбалет оставался заряженным
                sendCrossbowPacket(player, 0);
            }
        }.runTaskTimer(plugin, 20L, 20L); // Обновляем раз в секунду
        
        animationTasks.put(uuid, task);
        plugin.debug("Started crossbow animation for " + player.getName());
    }
    
    /**
     * Останавливает анимацию арбалета (выстрел/отмена)
     */
    public void stopCrossbowAnimation(Player player) {
        if (player == null) return;
        
        UUID uuid = player.getUniqueId();
        BukkitTask task = animationTasks.remove(uuid);
        if (task != null) {
            task.cancel();
        }
        
        // Отправляем пакет выстрела (END)
        sendCrossbowPacket(player, 1);
        plugin.debug("Stopped crossbow animation for " + player.getName());
    }
    
    /**
     * Отправляет пакет состояния арбалета
     * @param player игрок
     * @param state 0 = START (зарядка), 1 = END (выстрел/отмена)
     */
    private void sendCrossbowPacket(Player player, int state) {
        try {
            PacketContainer packet = ProtocolLibrary.getProtocolManager()
                    .createPacket(PacketType.Play.Server.NAMED_ENTITY_SPAWN);
            
            // Альтернативный подход: используем ENTITY_EQUIPMENT для отображения арбалета
            // и ANIMATION для зарядки
            PacketContainer animPacket = ProtocolLibrary.getProtocolManager()
                    .createPacket(PacketType.Play.Server.ANIMATION);
            
            animPacket.getIntegers().write(0, player.getEntityId());
            animPacket.getIntegers().write(1, state); // 0 = START, 1 = END
            
            ProtocolLibrary.getProtocolManager().sendServerPacket(player, animPacket);
        } catch (Exception e) {
            plugin.debug("Error sending crossbow packet: " + e.getMessage());
        }
    }
    
    /**
     * Обновляет состояние анимации при стрельбе
     */
    public void onShoot(Player player) {
        // Кратковременно останавливаем и перезапускаем анимацию
        stopCrossbowAnimation(player);
        
        // Перезапускаем через небольшую задержку
        new BukkitRunnable() {
            @Override
            public void run() {
                if (player.isOnline()) {
                    startCrossbowAnimation(player);
                }
            }
        }.runTaskLater(plugin, 5L);
    }
    
    /**
     * Очищает все задачи при выходе игрока
     */
    public void onPlayerQuit(Player player) {
        stopCrossbowAnimation(player);
    }
    
    /**
     * Очищает все задачи при отключении плагина
     */
    public void cleanup() {
        for (BukkitTask task : animationTasks.values()) {
            if (task != null) {
                task.cancel();
            }
        }
        animationTasks.clear();
    }
}
