package ru.shokydo.cuttweaponry;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

public class ReloadHandler {
   private final CuttWeaponry plugin;

   public ReloadHandler(CuttWeaponry plugin) {
      this.plugin = plugin;
   }

   public void startReload(final Player player) {
      this.plugin.debug("Starting reload for " + player.getName());
      final PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
      if (pwd.isReloading()) {
         this.plugin.debug("Already reloading");
      } else if (!this.isHoldingValidWeapon(player, pwd)) {
         this.plugin.debug("Not holding valid weapon");
         this.resetPlayerState(pwd, player);
      } else {
         Weapon weapon = this.plugin.getWeaponManager().getWeapon(pwd.getCurrentWeaponId());
         if (weapon == null) {
            this.plugin.debug("No weapon found");
         } else {
            int currentAmmo = this.plugin.getPlayerDataManager().getCurrentAmmo(player);
            int maxAmmo = this.plugin.getModifierManager().getMaxAmmoWithModifiers(player, weapon);
            if (currentAmmo >= maxAmmo) {
               this.plugin.debug("Already has max ammo (" + maxAmmo + ")");
            } else {
               this.plugin.debug("Reloading weapon: " + weapon.getId());
               pwd.setReloading(true);
               pwd.setReloadTicks(0);
               if (!weapon.getZoomConfig().isZoomReload() && pwd.isZoomed()) {
                  this.plugin.debug("Closing zoom for reload");
                  (new ZoomHandler(this.plugin)).forceCloseZoom(player);
               }

               String reloadSound = weapon.getReloadConfig().getReloadSound();
               if (!reloadSound.isEmpty()) {
                  this.plugin.debug("Playing reload sound: " + reloadSound);
                  player.playSound(player.getLocation(), reloadSound, SoundCategory.PLAYERS, 1.0F, 1.0F);
               }

               String reloadAnimId = weapon.getAnimationConfig().getReload();
               this.plugin.debug("Reload animation ID: " + reloadAnimId);
               if (reloadAnimId != null && !reloadAnimId.isEmpty()) {
                  final ReloadAnimation anim = this.plugin.getWeaponManager().getReloadAnimation(reloadAnimId);
                  this.plugin.debug("Reload animation found: " + (anim != null));
                  if (anim != null && !anim.getFrames().isEmpty()) {
                     this.plugin.debug("Reload animation frames: " + anim.getFrames().size());
                     final ItemStack hand = player.getInventory().getItemInMainHand();
                     this.plugin.debug("Hand item: " + (hand != null));
                     if (hand != null && hand.hasItemMeta()) {
                        final ItemMeta meta = hand.getItemMeta();
                        if (meta != null) {
                           this.plugin.debug("Starting reload animation task");
                           (new BukkitRunnable() {
                              int frameIndex = 0;
                              final int totalFrames = anim.getFrames().size();

                              public void run() {
                                 if (pwd.isReloading() && player.getInventory().getItemInMainHand().equals(hand)) {
                                    if (this.frameIndex < this.totalFrames) {
                                       try {
                                          AnimationFrame frame = (AnimationFrame)anim.getFrames().get(this.frameIndex);
                                          if (frame.getMaterial() != null) {
                                             hand.setType(frame.getMaterial());
                                          }
                                          meta.setCustomModelData(frame.getCustomModelData());
                                          hand.setItemMeta(meta);
                                          player.getInventory().setItemInMainHand(hand);
                                          ++this.frameIndex;
                                       } catch (Exception var2) {
                                          ReloadHandler.this.plugin.debug("Error updating reload animation: " + var2.getMessage());
                                          this.cancel();
                                       }
                                    } else {
                                       this.cancel();
                                    }

                                 } else {
                                    ReloadHandler.this.plugin.debug("Reload animation canceled (not reloading or weapon changed)");
                                    this.cancel();
                                 }
                              }
                           }).runTaskTimer(this.plugin, 0L, (long)anim.getReloadTicks());
                        }
                     }
                  }
               }

               if (player.getGameMode() != GameMode.CREATIVE) {
                  int requiredAmmo = maxAmmo - currentAmmo;
                  
                  // Get selected ammo type count instead of total
                  int selectedAmmoCount = this.plugin.getPlayerDataManager().getTotalAmmoCountForSelectedType(player, weapon);
                  if (selectedAmmoCount < requiredAmmo) {
                     this.plugin.debug("Not enough ammo to reload (required: " + requiredAmmo + ", have selected type: " + selectedAmmoCount + ")");
                     pwd.setReloading(false);
                     player.sendMessage("§cNot enough ammo!");
                     return;
                  }
               }

               Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                  this.plugin.debug("Reload complete");
                  int currentCMD;
                  if (player.getGameMode() == GameMode.CREATIVE) {
                     this.plugin.getPlayerDataManager().setCurrentAmmo(player, maxAmmo);
                  } else {
                     int currentAmmoReload = this.plugin.getPlayerDataManager().getCurrentAmmo(player);
                     int requiredAmmo = maxAmmo - currentAmmoReload;
                     int selectedAmmoCount = this.plugin.getPlayerDataManager().getTotalAmmoCountForSelectedType(player, weapon);
                     if (selectedAmmoCount >= requiredAmmo) {
                        this.plugin.getPlayerDataManager().setCurrentAmmo(player, maxAmmo);
                        this.plugin.getPlayerDataManager().removeAmmo(player, weapon, requiredAmmo);
                     } else {
                        this.plugin.getPlayerDataManager().setCurrentAmmo(player, currentAmmoReload + selectedAmmoCount);
                        this.plugin.getPlayerDataManager().removeAmmo(player, weapon, selectedAmmoCount);
                     }
                  }

                  pwd.setReloading(false);
                  ItemStack hand = player.getInventory().getItemInMainHand();
                  if (hand != null && hand.hasItemMeta()) {
                     ItemMeta meta = hand.getItemMeta();
                     if (meta != null) {
                        currentCMD = meta.hasCustomModelData() ? meta.getCustomModelData() : 0;
                        if (currentCMD != weapon.getCustomModelData()) {
                           meta.setCustomModelData(weapon.getCustomModelData());
                           hand.setItemMeta(meta);
                           player.getInventory().setItemInMainHand(hand);
                        }
                     }
                  }

               }, (long)weapon.getReloadConfig().getReloadDuration());
            }
         }
      }
   }

   private boolean isHoldingValidWeapon(Player player, PlayerWeaponData pwd) {
      if (pwd.getCurrentWeaponId().isEmpty()) {
         return false;
      } else {
         ItemStack hand = player.getInventory().getItemInMainHand();
         if (hand != null && hand.hasItemMeta()) {
            ItemMeta meta = hand.getItemMeta();
            if (meta == null) {
               return false;
            } else {
               NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "gun_id");
               if (!meta.getPersistentDataContainer().has(key, PersistentDataType.STRING)) {
                  return false;
               } else {
                  String gid = (String)meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
                  return gid.equals(pwd.getCurrentWeaponId());
               }
            }
         } else {
            return false;
         }
      }
   }

   private void resetPlayerState(PlayerWeaponData pwd, Player player) {
      pwd.setCurrentWeaponId("");
      this.plugin.getPlayerDataManager().setCurrentAmmo(player, 0);
      pwd.setReloading(false);
      if (pwd.isZoomed()) {
         (new ZoomHandler(this.plugin)).forceCloseZoom(player);
      }

   }
}
