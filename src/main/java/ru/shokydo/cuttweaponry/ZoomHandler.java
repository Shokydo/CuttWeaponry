package ru.shokydo.cuttweaponry;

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
      pwd.setZoomed(true);
      this.plugin.debug("Activating zoom for weapon: " + weapon.getId());
      if (weapon.getZoomCustomModelData() != null) {
         ItemStack hand = player.getInventory().getItemInMainHand();
         if (hand != null && hand.hasItemMeta()) {
            ItemMeta meta = hand.getItemMeta();
            if (meta != null) {
               int currentCMD = meta.hasCustomModelData() ? meta.getCustomModelData() : 0;
               this.plugin.debug("Current CMD: " + currentCMD + ", Weapon CMD: " + weapon.getCustomModelData() + ", Zoom CMD: " + weapon.getZoomCustomModelData());
               if (currentCMD != weapon.getZoomCustomModelData()) {
                  meta.setCustomModelData(weapon.getZoomCustomModelData());
                  hand.setItemMeta(meta);
                  player.getInventory().setItemInMainHand(hand);
                  this.plugin.debug("Zoom activated: CMD changed to " + weapon.getZoomCustomModelData());
               } else {
                  this.plugin.debug("Already zoomed (CMD=" + currentCMD + ")");
               }
            }
         }
      }

      String zoomSound = weapon.getZoomConfig().getZoomSound();
      if (!zoomSound.isEmpty()) {
         player.playSound(player.getLocation(), zoomSound, SoundCategory.PLAYERS, 1.0F, 1.0F);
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
                  ZoomHandler.this.plugin.debug("Reapplying zoom effect");
               } else {
                  this.cancel();
               }
            }
         }).runTaskTimer(this.plugin, 0L, 20L);
         pwd.setZoomEffectTask(task);
      } else {
         this.plugin.debug("Zoom effect is disabled (value=" + weapon.getZoomConfig().getZoomEffect() + ")");
      }

   }

   private void deactivateZoomSync(Player player, PlayerWeaponData pwd, Weapon weapon) {
      pwd.setZoomed(false);
      this.plugin.debug("Deactivating zoom");
      if (pwd.getZoomEffectTask() != null) {
         pwd.getZoomEffectTask().cancel();
         pwd.setZoomEffectTask((BukkitTask)null);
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
               } else {
                  this.plugin.debug("Not in zoom mode (CMD=" + currentCMD + ")");
               }
            }
         }
      }

      player.removePotionEffect(PotionEffectType.SLOWNESS);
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
