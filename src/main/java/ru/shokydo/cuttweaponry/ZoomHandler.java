package ru.shokydo.cuttweaponry;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

public class ZoomHandler {
   private final CuttWeaponry plugin;

   public ZoomHandler(CuttWeaponry plugin) {
      this.plugin = plugin;
   }

   public void toggleZoom(Player player) {
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
      this.plugin.debug("=== TOGGLE ZOOM ===");
      this.plugin.debug("Player: " + player.getName());
      this.plugin.debug("Current weapon ID: " + pwd.getCurrentWeaponId());
      this.plugin.debug("Is zoomed: " + pwd.isZoomed());
      if (!this.isHoldingValidWeapon(player, pwd)) {
         this.plugin.debug("Not holding valid weapon, resetting state");
         this.resetPlayerState(pwd, player);
      } else {
         Weapon weapon = this.plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
         if (weapon == null) {
            this.plugin.debug("Weapon is null!");
            this.resetPlayerState(pwd, player);
         } else {
            this.plugin.debug("Weapon found: " + weapon.getId());
            this.plugin.debug("Has zoom CMD: " + (weapon.getZoomCustomModelData() != null));
            if (pwd.isZoomed()) {
               this.plugin.debug("Deactivating zoom");
               this.deactivateZoomSync(player, pwd, weapon);
            } else {
               this.plugin.debug("Activating zoom");
               this.activateZoomSync(player, pwd, weapon);
            }

         }
      }
   }

   public void forceCloseZoom(Player player) {
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
      if (pwd.isZoomed()) {
         Weapon weapon = null;
         if (!pwd.getCurrentWeaponId().isEmpty()) {
            weapon = this.plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
         }

         this.deactivateZoomSync(player, pwd, weapon);
      }
   }

   private void activateZoomSync(final Player player, final PlayerWeaponData pwd, Weapon weapon) {
      // Check if already zoomed or zooming
      if (pwd.isZoomed() || pwd.isZooming()) {
         this.plugin.debug("Already zoomed or zooming");
         return;
      }

      // Block zoom during other animations (except walk)
      if (pwd.isReloading() || pwd.isEquipping() || pwd.isZoomExiting()) {
         this.plugin.debug("Cannot zoom during reload/equip/zoom-exit animation");
         return;
      }

      // Stop walk animation if running
      if (pwd.isWalking()) {
         this.plugin.debug("Stopping walk animation for zoom");
         this.plugin.getMovementListener().stopWalkAnimation(player.getUniqueId());
      }

      // Check zoom animation
      String zoomAnimId = weapon.getAnimationConfig().getZoom();
      final int zoomDuration = weapon.getAnimationConfig().getZoomDuration();
      
      if (zoomAnimId != null && !zoomAnimId.isEmpty() && zoomDuration > 0) {
         // Set zooming flag - blocks shooting during zoom animation
         pwd.setZooming(true);
         pwd.setZoomEndTick((long)this.plugin.getServer().getCurrentTick() + zoomDuration);
         this.plugin.debug("Playing zoom animation: " + zoomAnimId + " (" + zoomDuration + " ticks)");
         
         // Play zoom animation
         this.playZoomAnimation(player, weapon, zoomAnimId, zoomDuration);
         
         // Set zoomed after animation completes
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (player.isOnline()) {
               pwd.setZooming(false);
               pwd.setZoomed(true);
               // Clear walk animation state when entering zoom
               if (pwd.isWalking()) {
                  pwd.clearWalkOriginalState();
                  this.plugin.debug("Cleared walk animation state on zoom enter");
               }
               this.activateZoomEffect(player, pwd, weapon);
               this.plugin.debug("Zoom animation complete, zoom activated");
            }
         }, zoomDuration);
      } else {
         // No zoom animation - instant zoom
         pwd.setZoomed(true);
         this.activateZoomEffect(player, pwd, weapon);
      }
   }
   
   private void playZoomAnimation(final Player player, Weapon weapon, String animId, int duration) {
      final PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
      ZoomAnimation anim = this.plugin.getWeaponManager().getZoomAnimation(animId);
      if (anim == null || anim.getFrames().isEmpty()) {
         this.plugin.debug("Zoom animation not found or empty: " + animId);
         return;
      }

      ItemStack hand = player.getInventory().getItemInMainHand();
      if (hand == null || !hand.hasItemMeta()) {
         return;
      }

      // Save original weapon UUID for comparison
      final String originalWeaponUuid = this.plugin.getPlayerDataManager().getItemUuid(hand);
      final String weaponId = weapon.getId();

      // Get original state from PlayerWeaponData (if walking) or current state
      final Material originalMaterial;
      final int originalCustomModelData;

      Material savedMaterial = pwd.getOriginalMaterial();
      int savedCMD = pwd.getOriginalCMD();

      if (savedMaterial != null && savedCMD >= 0) {
         // Use saved state from walk animation
         originalMaterial = savedMaterial;
         originalCustomModelData = savedCMD;
         this.plugin.debug("Using saved walk state for zoom: material=" + originalMaterial + ", CMD=" + originalCustomModelData);
      } else {
         // Use current state
         originalMaterial = hand.getType();
         originalCustomModelData = hand.getItemMeta().hasCustomModelData() ? hand.getItemMeta().getCustomModelData() : 0;
         this.plugin.debug("Using current state for zoom: material=" + originalMaterial + ", CMD=" + originalCustomModelData);
      }

      final ItemMeta meta = hand.getItemMeta();

      new BukkitRunnable() {
         int frameIndex = 0;
         int tickCounter = 0;
         final int totalFrames = anim.getFrames().size();

         public void run() {
            if (!player.isOnline() || !pwd.isZooming()) {
               this.resetModel();
               this.cancel();
               return;
            }

            // Check if player still has item in hand
            ItemStack checkHand = player.getInventory().getItemInMainHand();
            if (checkHand == null || !checkHand.hasItemMeta()) {
               ZoomHandler.this.plugin.debug("Zoom animation cancelled: no item in hand");
               this.resetModel();
               this.cancel();
               return;
            }
            
            // Check if player still holding same weapon by UUID
            String currentWeaponUuid = ZoomHandler.this.plugin.getPlayerDataManager().getItemUuid(checkHand);
            if (originalWeaponUuid != null && !originalWeaponUuid.equals(currentWeaponUuid)) {
               ZoomHandler.this.plugin.debug("Zoom animation cancelled: weapon UUID changed");
               this.resetModel();
               this.cancel();
               return;
            }
            
            // Check if player still holding same weapon by ID
            String currentWeaponId = ZoomHandler.this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId()).getCurrentWeaponId();
            if (currentWeaponId == null || !currentWeaponId.equals(weaponId)) {
               ZoomHandler.this.plugin.debug("Zoom animation cancelled: weapon changed from " + weaponId + " to " + currentWeaponId);
               this.resetModel();
               this.cancel();
               return;
            }

            if (frameIndex >= totalFrames) {
               this.resetModel();
               this.cancel();
               return;
            }

            AnimationFrame frame = anim.getFrames().get(frameIndex);
            if (frame.getMaterial() != null) {
               checkHand.setType(frame.getMaterial());
            }
            ItemMeta currentMeta = checkHand.getItemMeta();
            currentMeta.setCustomModelData(frame.getCustomModelData());
            checkHand.setItemMeta(currentMeta);
            player.getInventory().setItemInMainHand(checkHand);

            tickCounter++;
            if (tickCounter >= frame.getDuration()) {
               frameIndex++;
               tickCounter = 0;
            }
         }

         private void resetModel() {
            if (player.isOnline() && hand.hasItemMeta()) {
               ItemMeta m = hand.getItemMeta();
               if (m != null) {
                  // Restore original material and CMD (preserves visual modifiers)
                  if (!hand.getType().equals(originalMaterial)) {
                     hand.setType(originalMaterial);
                  }
                  m.setCustomModelData(originalCustomModelData);
                  hand.setItemMeta(m);
                  player.getInventory().setItemInMainHand(hand);
                  ZoomHandler.this.plugin.debug("Zoom animation reset: material=" + originalMaterial + ", CMD=" + originalCustomModelData);
               }
            }
         }
      }.runTaskTimer(this.plugin, 0L, 1L);
   }
   
   private void activateZoomEffect(Player player, PlayerWeaponData pwd, Weapon weapon) {
      this.plugin.debug("Activating zoom effect for weapon: " + weapon.getId());
      if (weapon.getZoomCustomModelData() != null) {
         ItemStack hand = player.getInventory().getItemInMainHand();
         if (hand != null && hand.hasItemMeta()) {
            ItemMeta meta = hand.getItemMeta();
            if (meta != null) {
               int currentCMD = meta.hasCustomModelData() ? meta.getCustomModelData() : 0;
               this.plugin.debug("Current CMD: " + currentCMD + ", Zoom CMD: " + weapon.getZoomCustomModelData());
               if (currentCMD != weapon.getZoomCustomModelData()) {
                  meta.setCustomModelData(weapon.getZoomCustomModelData());
                  hand.setItemMeta(meta);
                  player.getInventory().setItemInMainHand(hand);
                  this.plugin.debug("Zoom activated: CMD changed to " + weapon.getZoomCustomModelData());
               }
            }
         }
      }
      
      this.plugin.debug("Zoom effect value: " + weapon.getZoomConfig().getZoomEffect());
      if (weapon.getZoomConfig().getZoomEffect() > 0) {
         final int amplifier = Math.max(0, weapon.getZoomConfig().getZoomEffect() - 1);
         this.plugin.debug("Applying zoom effect: Slowness " + (amplifier + 1) + " (INFINITE)");
         player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, Integer.MAX_VALUE, amplifier, false, false, false));
         BukkitTask task = (new BukkitRunnable() {
            public void run() {
               if (pwd.isZoomed() && player.isOnline()) {
                  player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, Integer.MAX_VALUE, amplifier, false, false, false));
               } else {
                  this.cancel();
               }
            }
         }).runTaskTimer(this.plugin, 0L, 20L);
         pwd.setZoomEffectTask(task);
      }
   }

   private void deactivateZoomSync(Player player, PlayerWeaponData pwd, Weapon weapon) {
      // Check if already zoom exiting
      if (pwd.isZoomExiting()) {
         this.plugin.debug("Already zoom exiting");
         return;
      }

      // Block zoom-exit during other animations (except walk)
      if (pwd.isReloading() || pwd.isEquipping() || pwd.isZooming()) {
         this.plugin.debug("Cannot zoom-exit during reload/equip/zoom animation");
         return;
      }

      // Stop walk animation if running
      if (pwd.isWalking()) {
         this.plugin.debug("Stopping walk animation for zoom-exit");
         this.plugin.getMovementListener().stopWalkAnimation(player.getUniqueId());
      }

      // Check zoom-exit animation
      String zoomExitAnimId = weapon != null ? weapon.getAnimationConfig().getZoomExit() : null;
      final int zoomExitDuration = weapon != null ? weapon.getAnimationConfig().getZoomExitDuration() : 5;
      
      if (zoomExitAnimId != null && !zoomExitAnimId.isEmpty() && zoomExitDuration > 0) {
         // Set zoom exiting flag - blocks shooting during zoom-exit animation
         pwd.setZoomExiting(true);
         pwd.setZoomExitEndTick((long)this.plugin.getServer().getCurrentTick() + zoomExitDuration);
         this.plugin.debug("Playing zoom-exit animation: " + zoomExitAnimId + " (" + zoomExitDuration + " ticks)");
         
         // Play zoom-exit animation
         this.playZoomExitAnimation(player, weapon, zoomExitAnimId, zoomExitDuration);
         
         // Complete zoom exit after animation
         Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (player.isOnline()) {
               this.completeZoomExit(player, pwd, weapon);
               this.plugin.debug("Zoom-exit animation complete");
            }
         }, zoomExitDuration);
      } else {
         // No zoom-exit animation - instant exit
         this.completeZoomExit(player, pwd, weapon);
      }
   }
   
   private void completeZoomExit(Player player, PlayerWeaponData pwd, Weapon weapon) {
      pwd.setZoomed(false);
      pwd.setZoomExiting(false);
      this.plugin.debug("Zoom deactivated");
      
      // Clear walk animation state when exiting zoom
      if (pwd.isWalking()) {
         pwd.clearWalkOriginalState();
         this.plugin.debug("Cleared walk animation state on zoom exit");
      }

      if (pwd.getZoomEffectTask() != null) {
         pwd.getZoomEffectTask().cancel();
         pwd.setZoomEffectTask(null);
      }
      
      if (weapon != null && weapon.getZoomCustomModelData() != null) {
         ItemStack hand = player.getInventory().getItemInMainHand();
         if (hand != null && hand.hasItemMeta()) {
            ItemMeta meta = hand.getItemMeta();
            if (meta != null) {
               int currentCMD = meta.hasCustomModelData() ? meta.getCustomModelData() : 0;
               if (currentCMD == weapon.getZoomCustomModelData()) {
                  meta.setCustomModelData(weapon.getCustomModelData());
                  hand.setItemMeta(meta);
                  player.getInventory().setItemInMainHand(hand);
                  this.plugin.debug("Zoom deactivated: CMD changed to " + weapon.getCustomModelData());
               }
            }
         }
      }
      
      player.removePotionEffect(PotionEffectType.SLOWNESS);
   }
   
   private void playZoomExitAnimation(final Player player, Weapon weapon, String animId, int duration) {
      final PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
      ZoomAnimation anim = this.plugin.getWeaponManager().getZoomAnimation(animId);
      if (anim == null || anim.getFrames().isEmpty()) {
         this.plugin.debug("Zoom-exit animation not found or empty: " + animId);
         return;
      }

      ItemStack hand = player.getInventory().getItemInMainHand();
      if (hand == null || !hand.hasItemMeta()) {
         return;
      }

      // Save original weapon UUID for comparison
      final String originalWeaponUuid = this.plugin.getPlayerDataManager().getItemUuid(hand);
      final String weaponId = weapon.getId();

      // Get original state from PlayerWeaponData (if walking) or current state
      final Material originalMaterial;
      final int baseWeaponCMD = weapon.getCustomModelData();

      Material savedMaterial = pwd.getOriginalMaterial();
      int savedCMD = pwd.getOriginalCMD();

      if (savedMaterial != null && savedCMD >= 0) {
         // Use saved state from walk animation
         originalMaterial = savedMaterial;
         this.plugin.debug("Zoom-exit: Using saved walk state: material=" + originalMaterial + ", baseCMD=" + baseWeaponCMD);
      } else {
         // Use current state
         originalMaterial = hand.getType();
         this.plugin.debug("Zoom-exit: Using current state: material=" + originalMaterial + ", baseCMD=" + baseWeaponCMD);
      }

      final ItemMeta meta = hand.getItemMeta();

      new BukkitRunnable() {
         int frameIndex = 0;
         int tickCounter = 0;
         final int totalFrames = anim.getFrames().size();

         public void run() {
            if (!player.isOnline() || !pwd.isZoomExiting()) {
               this.resetModel();
               this.cancel();
               return;
            }

            // Check if player still has item in hand
            ItemStack checkHand = player.getInventory().getItemInMainHand();
            if (checkHand == null || !checkHand.hasItemMeta()) {
               ZoomHandler.this.plugin.debug("Zoom-exit animation cancelled: no item in hand");
               this.resetModel();
               this.cancel();
               return;
            }
            
            // Check if player still holding same weapon by UUID
            String currentWeaponUuid = ZoomHandler.this.plugin.getPlayerDataManager().getItemUuid(checkHand);
            if (originalWeaponUuid != null && !originalWeaponUuid.equals(currentWeaponUuid)) {
               ZoomHandler.this.plugin.debug("Zoom-exit animation cancelled: weapon UUID changed");
               this.resetModel();
               this.cancel();
               return;
            }
            
            // Check if player still holding same weapon by ID
            String currentWeaponId = ZoomHandler.this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId()).getCurrentWeaponId();
            if (currentWeaponId == null || !currentWeaponId.equals(weaponId)) {
               ZoomHandler.this.plugin.debug("Zoom-exit animation cancelled: weapon changed from " + weaponId + " to " + currentWeaponId);
               this.resetModel();
               this.cancel();
               return;
            }

            if (frameIndex >= totalFrames) {
               this.resetModel();
               this.cancel();
               return;
            }

            AnimationFrame frame = anim.getFrames().get(frameIndex);
            if (frame.getMaterial() != null) {
               checkHand.setType(frame.getMaterial());
            }
            ItemMeta currentMeta = checkHand.getItemMeta();
            currentMeta.setCustomModelData(frame.getCustomModelData());
            checkHand.setItemMeta(currentMeta);
            player.getInventory().setItemInMainHand(checkHand);

            tickCounter++;
            if (tickCounter >= frame.getDuration()) {
               frameIndex++;
               tickCounter = 0;
            }
         }

         private void resetModel() {
            if (player.isOnline() && hand.hasItemMeta()) {
               ItemMeta m = hand.getItemMeta();
               if (m != null) {
                  // Restore original material and base weapon CMD
                  if (!hand.getType().equals(originalMaterial)) {
                     hand.setType(originalMaterial);
                  }
                  m.setCustomModelData(baseWeaponCMD);
                  hand.setItemMeta(m);
                  player.getInventory().setItemInMainHand(hand);
                  ZoomHandler.this.plugin.debug("Zoom-exit animation reset: material=" + originalMaterial + ", CMD=" + baseWeaponCMD);
               }
            }
         }
      }.runTaskTimer(this.plugin, 0L, 1L);
   }

   private boolean isHoldingValidWeapon(Player player, PlayerWeaponData pwd) {
      if (pwd.getCurrentWeaponId().isEmpty()) {
         this.plugin.debug("isHoldingValidWeapon: weapon ID is empty");
         return false;
      } else {
         ItemStack hand = player.getInventory().getItemInMainHand();
         if (hand != null && hand.hasItemMeta()) {
            ItemMeta meta = hand.getItemMeta();
            if (meta == null) {
               this.plugin.debug("isHoldingValidWeapon: meta is null");
               return false;
            } else {
               int currentCMD = meta.hasCustomModelData() ? meta.getCustomModelData() : 0;
               Weapon weapon = this.plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
               if (weapon == null) {
                  this.plugin.debug("isHoldingValidWeapon: weapon object is null");
                  return false;
               } else {
                  this.plugin.debug("isHoldingValidWeapon: hand CMD=" + currentCMD + ", weapon CMD=" + weapon.getCustomModelData() + ", zoom CMD=" + weapon.getZoomCustomModelData());
                  boolean isValid = weapon.getCustomModelData() == currentCMD || weapon.getZoomCustomModelData() != null && weapon.getZoomCustomModelData() == currentCMD;
                  this.plugin.debug("isHoldingValidWeapon: result=" + isValid);
                  return isValid;
               }
            }
         } else {
            this.plugin.debug("isHoldingValidWeapon: hand item is null or no meta");
            return false;
         }
      }
   }

   private void resetPlayerState(PlayerWeaponData pwd, Player player) {
      pwd.setCurrentWeaponId("");
      pwd.setCurrentAmmo(0);
      pwd.setReloading(false);
      if (pwd.isZoomed()) {
         this.deactivateZoomSync(player, pwd, (Weapon)null);
      }

   }
}
