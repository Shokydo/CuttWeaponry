package ru.shokydo.cuttguns;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Отслеживает нажатия клавиш движения (WASD) через ProtocolLib.
 * Устанавливает флаг движения для каждого игрока.
 */
public class MovementListener {
    private final CuttGuns plugin;
    
    // Хранит состояние движения для каждого игрока
    private final Map<UUID, Boolean> movingPlayers = new ConcurrentHashMap<>();
    
    // Таймаут для сброса флага движения (в тиках)
    private static final int MOVEMENT_TIMEOUT = 5;
    
    public MovementListener(CuttGuns plugin) {
        this.plugin = plugin;
        registerPacketListener();
        startCleanupTask();
    }
    
    private void registerPacketListener() {
        PacketAdapter packetAdapter = new PacketAdapter(
                plugin,
                ListenerPriority.NORMAL,
                PacketType.Play.Client.POSITION,
                PacketType.Play.Client.POSITION_LOOK,
                PacketType.Play.Client.LOOK,
                PacketType.Play.Client.STEER_VEHICLE
        ) {
            @Override
            public void onPacketReceiving(PacketEvent event) {
                Player player = event.getPlayer();
                if (player == null) return;
                
                // Помечаем игрока как движущегося при получении пакетов движения
                setPlayerMoving(player.getUniqueId(), true);
            }
        };
        
        ProtocolLibrary.getProtocolManager().addPacketListener(packetAdapter);
    }
    
    /**
     * Запускает задачу для периодической очистки флагов движения.
     */
    private void startCleanupTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                // Сбрасываем все флаги — они будут установлены снова, если игрок продолжает движение
                movingPlayers.clear();
            }
        }.runTaskTimer(plugin, MOVEMENT_TIMEOUT * 2L, MOVEMENT_TIMEOUT * 2L);
    }
    
    /**
     * Устанавливает флаг движения для игрока.
     */
    public void setPlayerMoving(UUID playerUuid, boolean moving) {
        if (moving) {
            movingPlayers.put(playerUuid, true);
        }
    }
    
    /**
     * Проверяет, движется ли игрок (нажаты WASD).
     */
    public boolean isPlayerMoving(UUID playerUuid) {
        return movingPlayers.getOrDefault(playerUuid, false);
    }
    
    /**
     * Очищает все флаги движения.
     */
    public void clearAll() {
        movingPlayers.clear();
    }
}
