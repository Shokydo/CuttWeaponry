package ru.shokydo.cuttguns;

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
   private final CuttGuns plugin;
   private final Map<UUID, Boolean> movingPlayers = new ConcurrentHashMap();
   private static final int MOVEMENT_TIMEOUT = 5;

   public MovementListener(CuttGuns plugin) {
      this.plugin = plugin;
      this.registerPacketListener();
      this.startCleanupTask();
   }

   private void registerPacketListener() {
      PacketAdapter packetAdapter = new PacketAdapter(this.plugin, ListenerPriority.NORMAL, new PacketType[]{Client.POSITION, Client.POSITION_LOOK, Client.LOOK, Client.STEER_VEHICLE}) {
         public void onPacketReceiving(PacketEvent event) {
            Player player = event.getPlayer();
            if (player != null) {
               MovementListener.this.setPlayerMoving(player.getUniqueId(), true);
            }
         }
      };
      ProtocolLibrary.getProtocolManager().addPacketListener(packetAdapter);
   }

   private void startCleanupTask() {
      (new BukkitRunnable() {
         public void run() {
            MovementListener.this.movingPlayers.clear();
         }
      }).runTaskTimer(this.plugin, 10L, 10L);
   }

   public void setPlayerMoving(UUID playerUuid, boolean moving) {
      if (moving) {
         this.movingPlayers.put(playerUuid, true);
      }

   }

   public boolean isPlayerMoving(UUID playerUuid) {
      return (Boolean)this.movingPlayers.getOrDefault(playerUuid, false);
   }

   public void clearAll() {
      this.movingPlayers.clear();
   }
}
