package ru.shokydo.cuttweaponry;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.PacketType.Play.Client;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

public class MovementListener {
   private final CuttWeaponry plugin;
   private final Map<UUID, Boolean> movingForwardPlayers = new ConcurrentHashMap();
   private static final int MOVEMENT_TIMEOUT = 5;

   public MovementListener(CuttWeaponry plugin) {
      this.plugin = plugin;
      this.registerPacketListener();
      this.startCleanupTask();
   }

   private void registerPacketListener() {
      PacketAdapter packetAdapter = new PacketAdapter(this.plugin, ListenerPriority.NORMAL, new PacketType[]{Client.POSITION, Client.POSITION_LOOK, Client.LOOK, Client.STEER_VEHICLE}) {
         public void onPacketReceiving(PacketEvent event) {
            Player player = event.getPlayer();
            if (player != null) {
               // Check if player is moving forward
               boolean isMovingForward = MovementListener.this.isPlayerMovingForward(player);
               MovementListener.this.setPlayerMoving(player.getUniqueId(), isMovingForward);
            }
         }
      };
      ProtocolLibrary.getProtocolManager().addPacketListener(packetAdapter);
   }

   private boolean isPlayerMovingForward(Player player) {
      // Check if player is pressing W (forward)
      return player.isSprinting() || 
             (player.getVelocity().length() > 0.1 && 
              player.getLocation().getDirection().dot(player.getVelocity()) > 0);
   }

   private void startCleanupTask() {
      (new BukkitRunnable() {
         public void run() {
            MovementListener.this.movingForwardPlayers.clear();
         }
      }).runTaskTimer(this.plugin, 10L, 10L);
   }

   public void setPlayerMoving(UUID playerUuid, boolean movingForward) {
      if (movingForward) {
         this.movingForwardPlayers.put(playerUuid, true);
      }

   }

   public boolean isPlayerMoving(UUID playerUuid) {
      return (Boolean)this.movingForwardPlayers.getOrDefault(playerUuid, false);
   }

   public void clearAll() {
      this.movingForwardPlayers.clear();
   }
}
