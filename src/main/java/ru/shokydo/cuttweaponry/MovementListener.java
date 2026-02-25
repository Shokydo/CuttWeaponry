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
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

public class MovementListener {
   private final CuttWeaponry plugin;
   private final Map<UUID, Boolean> movingForwardPlayers = new ConcurrentHashMap();
   private final Map<UUID, BukkitRunnable> walkAnimationTasks = new ConcurrentHashMap();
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
               boolean isMovingForward = MovementListener.this.isPlayerMovingForward(player);
               Boolean wasMoving = MovementListener.this.movingForwardPlayers.put(player.getUniqueId(), isMovingForward);
               
               if (isMovingForward && (wasMoving == null || !wasMoving)) {
                  MovementListener.this.plugin.debug("Player " + player.getName() + " started moving forward");
                  MovementListener.this.startWalkAnimation(player);
               } else if (!isMovingForward && wasMoving != null && wasMoving) {
                  MovementListener.this.plugin.debug("Player " + player.getName() + " stopped moving forward");
                  MovementListener.this.stopWalkAnimation(player.getUniqueId());
               }
            }
         }
      };
      ProtocolLibrary.getProtocolManager().addPacketListener(packetAdapter);
   }

   private boolean isPlayerMovingForward(Player player) {
      boolean isMoving = player.isSprinting() ||
             (player.getVelocity().length() > 0.1 &&
              player.getLocation().getDirection().dot(player.getVelocity()) > 0);
      if (isMoving) {
         this.plugin.debug("Player " + player.getName() + " is moving (sprinting=" + player.isSprinting() + ", velocity=" + player.getVelocity().length() + ")");
      }
      return isMoving;
   }

   private void startCleanupTask() {
      (new BukkitRunnable() {
         public void run() {
            MovementListener.this.movingForwardPlayers.clear();
         }
      }).runTaskTimer(this.plugin, 10L, 10L);
   }

   private void startWalkAnimation(Player player) {
      UUID uuid = player.getUniqueId();
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(uuid);
      
      // Block walk animation while zoomed (in zoom mode)
      if (pwd.isZoomed()) {
         this.plugin.debug("Cannot start walk animation while zoomed");
         return;
      }
      
      // Block walk animation during ANY other animation (reload, equip, zoom, zoom-exit)
      if (pwd.isReloading()) {
         this.plugin.debug("Cannot start walk animation during reload");
         return;
      }
      if (pwd.isEquipping()) {
         this.plugin.debug("Cannot start walk animation during equip");
         return;
      }
      if (pwd.isZooming()) {
         this.plugin.debug("Cannot start walk animation during zoom-in");
         return;
      }
      if (pwd.isZoomExiting()) {
         this.plugin.debug("Cannot start walk animation during zoom-exit");
         return;
      }
      
      // Block walk if already walking
      if (pwd.isWalking()) {
         this.plugin.debug("Walk animation already running");
         return;
      }
      
      String weaponId = pwd.getCurrentWeaponId();
      
      if (weaponId == null || weaponId.isEmpty()) {
         return;
      }
      
      Weapon weapon = this.plugin.getWeaponManager().getWeapon(weaponId);
      if (weapon == null) {
         return;
      }
      
      // Check if hand item matches weapon material (don't start walk during other animations)
      ItemStack hand = player.getInventory().getItemInMainHand();
      if (hand == null || !hand.hasItemMeta()) {
         return;
      }
      
      int handCMD = hand.getItemMeta().hasCustomModelData() ? hand.getItemMeta().getCustomModelData() : 0;
      if (handCMD != weapon.getCustomModelData()) {
         this.plugin.debug("Cannot start walk animation: hand CMD (" + handCMD + ") != weapon CMD (" + weapon.getCustomModelData() + ")");
         return;
      }
      
      String walkAnimId = weapon.getAnimationConfig().getWalk();
      if (walkAnimId == null || walkAnimId.isEmpty()) {
         this.plugin.debug("No walk animation for weapon: " + weaponId);
         return;
      }
      
      WalkAnimation walkAnim = this.plugin.getWeaponManager().getWalkAnimation(walkAnimId);
      if (walkAnim == null || walkAnim.getFrames().isEmpty()) {
         this.plugin.debug("Walk animation not found or empty: " + walkAnimId);
         return;
      }
      
      // Save original hand state in PlayerWeaponData (only if not already saved)
      if (hand == null || !hand.hasItemMeta()) {
         return;
      }

      // Save original weapon UUID for comparison
      final String originalWeaponUuid = this.plugin.getPlayerDataManager().getItemUuid(hand);

      // Only save if not already walking (preserve original state)
      if (!pwd.isWalking()) {
         final Material originalMaterial = hand.getType();
         final int originalCMD = hand.getItemMeta().hasCustomModelData() ? hand.getItemMeta().getCustomModelData() : 0;
         pwd.saveWalkOriginalState(originalMaterial, originalCMD);
         this.plugin.debug("Walk animation: saved original state: material=" + originalMaterial + ", CMD=" + originalCMD);
      } else {
         this.plugin.debug("Walk animation: already walking, keeping saved state: material=" + pwd.getOriginalMaterial() + ", CMD=" + pwd.getOriginalCMD());
      }

      this.plugin.debug("Starting walk animation: " + walkAnimId + " for " + player.getName());
      this.plugin.debug("Player zoomed: " + pwd.isZoomed() + ", walking: " + pwd.isWalking());

      // Get original state for restoration
      final Material originalMaterial = pwd.getOriginalMaterial();
      final int originalCMD = pwd.getOriginalCMD();

      // Start new animation
      BukkitRunnable task = new BukkitRunnable() {
         int frameIndex = 0;
         int tickCounter = 0;
         final int totalFrames = walkAnim.getFrames().size();
         final String weaponId = pwd.getCurrentWeaponId();

         public void run() {
            if (!player.isOnline() || !MovementListener.this.isPlayerMoving(uuid)) {
               this.restoreOriginal();
               this.cancel();
               return;
            }

            // Stop walk animation if player entered zoom
            if (pwd.isZoomed()) {
               this.restoreOriginal();
               this.cancel();
               MovementListener.this.plugin.debug("Walk animation stopped: player entered zoom");
               return;
            }
            
            // Check if player still has item in hand
            ItemStack currentHand = player.getInventory().getItemInMainHand();
            if (currentHand == null || !currentHand.hasItemMeta()) {
               MovementListener.this.plugin.debug("Walk animation canceled: no item in hand");
               this.restoreOriginal();
               this.cancel();
               return;
            }
            
            // Check if player still holding same weapon by UUID
            String currentWeaponUuid = MovementListener.this.plugin.getPlayerDataManager().getItemUuid(currentHand);
            if (originalWeaponUuid != null && !originalWeaponUuid.equals(currentWeaponUuid)) {
               MovementListener.this.plugin.debug("Walk animation canceled: weapon UUID changed");
               this.restoreOriginal();
               this.cancel();
               return;
            }
            
            // Check if player still holding same weapon by ID
            String currentWeaponId = pwd.getCurrentWeaponId();
            if (currentWeaponId == null || !currentWeaponId.equals(weaponId)) {
               MovementListener.this.plugin.debug("Walk animation canceled: weapon changed from " + weaponId + " to " + currentWeaponId);
               this.restoreOriginal();
               this.cancel();
               return;
            }

            // Loop animation
            if (frameIndex >= totalFrames) {
               frameIndex = 0;
            }
            
            AnimationFrame frame = walkAnim.getFrames().get(frameIndex);

            if (frame.getMaterial() != null) {
               currentHand.setType(frame.getMaterial());
            }
            if (currentHand.hasItemMeta()) {
               ItemMeta meta = currentHand.getItemMeta();
               meta.setCustomModelData(frame.getCustomModelData());
               currentHand.setItemMeta(meta);
            }

            tickCounter++;
            if (tickCounter >= frame.getDuration()) {
               frameIndex++;
               tickCounter = 0;
            }
         }

         private void restoreOriginal() {
            if (player.isOnline()) {
               ItemStack currentHand = player.getInventory().getItemInMainHand();
               if (currentHand.hasItemMeta()) {
                  ItemMeta meta = currentHand.getItemMeta();
                  if (!currentHand.getType().equals(originalMaterial)) {
                     currentHand.setType(originalMaterial);
                  }
                  meta.setCustomModelData(originalCMD);
                  currentHand.setItemMeta(meta);
                  MovementListener.this.plugin.debug("Walk animation restored: material=" + originalMaterial + ", CMD=" + originalCMD);
               }
            }
            // Clear saved state
            pwd.clearWalkOriginalState();
            MovementListener.this.plugin.debug("Walk animation state cleared for: " + player.getName());
         }
         
         public void stop() {
            this.restoreOriginal();
            this.cancel();
            MovementListener.this.walkAnimationTasks.remove(uuid);
            MovementListener.this.plugin.debug("Walk animation stopped for: " + player.getName());
         }
      };
      
      task.runTaskTimer(this.plugin, 0L, 1L);
      this.walkAnimationTasks.put(uuid, task);
   }

   public void stopWalkAnimation(UUID playerUuid) {
      BukkitRunnable task = this.walkAnimationTasks.remove(playerUuid);
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(playerUuid);
      
      if (task != null) {
         task.cancel();
         this.plugin.debug("Walk animation task cancelled for: " + playerUuid);
      }
      
      // Restore original material if saved
      if (pwd != null && pwd.isWalking() && pwd.getOriginalMaterial() != null) {
         Player player = this.plugin.getServer().getPlayer(playerUuid);
         if (player != null && player.isOnline()) {
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand != null && hand.hasItemMeta()) {
               ItemMeta meta = hand.getItemMeta();
               if (!hand.getType().equals(pwd.getOriginalMaterial())) {
                  hand.setType(pwd.getOriginalMaterial());
               }
               meta.setCustomModelData(pwd.getOriginalCMD());
               hand.setItemMeta(meta);
               this.plugin.debug("Walk animation stopped: restored material=" + pwd.getOriginalMaterial() + ", CMD=" + pwd.getOriginalCMD());
            }
         }
         pwd.clearWalkOriginalState();
      }
   }

   public boolean isPlayerMoving(UUID playerUuid) {
      return (Boolean)this.movingForwardPlayers.getOrDefault(playerUuid, false);
   }

   public void clearAll() {
      this.movingForwardPlayers.clear();
      for (BukkitRunnable task : this.walkAnimationTasks.values()) {
         if (task != null) {
            task.cancel();
         }
      }
      this.walkAnimationTasks.clear();
   }
}
