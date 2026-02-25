package ru.shokydo.cuttweaponry;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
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
            // Block reload during other animations (except walk)
            if (pwd.isEquipping() || pwd.isZooming() || pwd.isZoomExiting()) {
               this.plugin.debug("Cannot reload during equip/zoom animation");
               return;
            }

            // Stop walk animation if running
            if (pwd.isWalking()) {
               this.plugin.debug("Stopping walk animation for reload");
               this.plugin.getMovementListener().stopWalkAnimation(player.getUniqueId());
            }

            int currentAmmo = this.plugin.getPlayerDataManager().getCurrentAmmo(player);
            int maxAmmo = this.plugin.getModifierManager().getMaxAmmoWithModifiers(player, weapon);
            if (currentAmmo >= maxAmmo) {
               this.plugin.debug("Already has max ammo (" + maxAmmo + ")");
            } else {
               this.plugin.debug("Reloading weapon: " + weapon.getId());
               pwd.setReloading(true);
               pwd.setReloadTicks(0);

               // Set reload end tick - blocks shooting during reload
               int reloadDuration = weapon.getAnimationConfig().getReloadDuration();
               pwd.setReloadEndTick(System.currentTimeMillis() + (reloadDuration * 50L));
               this.plugin.debug("Reload duration: " + reloadDuration + " ticks, end tick: " + pwd.getReloadEndTick());
               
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

                     // Save original weapon UUID for comparison
                     final String originalWeaponUuid = hand != null && hand.hasItemMeta() ? 
                        this.plugin.getPlayerDataManager().getItemUuid(hand) : null;

                     // Save original state (preserves visual modifiers)
                     final Material originalMaterial = hand != null ? hand.getType() : Material.AIR;
                     final int originalCustomModelData = (hand != null && hand.hasItemMeta() && hand.getItemMeta().hasCustomModelData()) ? hand.getItemMeta().getCustomModelData() : weapon.getCustomModelData();
                     this.plugin.debug("Saved original reload state: material=" + originalMaterial + ", CMD=" + originalCustomModelData);

                     if (hand != null && hand.hasItemMeta()) {
                        final ItemMeta meta = hand.getItemMeta();
                        if (meta != null) {
                           this.plugin.debug("Starting reload animation task");
                           (new BukkitRunnable() {
                              int frameIndex = 0;
                              final int totalFrames = anim.getFrames().size();

                              public void run() {
                                 // Check if player is still reloading
                                 if (!pwd.isReloading()) {
                                    ReloadHandler.this.plugin.debug("Reload animation canceled: not reloading anymore");
                                    this.restoreOriginal();
                                    this.cancel();
                                    return;
                                 }

                                 // Check if player still has item in hand
                                 ItemStack currentHand = player.getInventory().getItemInMainHand();
                                 if (currentHand == null || !currentHand.hasItemMeta()) {
                                    ReloadHandler.this.plugin.debug("Reload animation canceled: no item in hand");
                                    this.restoreOriginal();
                                    this.cancel();
                                    return;
                                 }
                                 
                                 // Check if player switched weapon by UUID
                                 String currentWeaponUuid = ReloadHandler.this.plugin.getPlayerDataManager().getItemUuid(currentHand);
                                 if (originalWeaponUuid != null && !originalWeaponUuid.equals(currentWeaponUuid)) {
                                    ReloadHandler.this.plugin.debug("Reload animation canceled: weapon UUID changed");
                                    this.restoreOriginal();
                                    this.cancel();
                                    return;
                                 }

                                 // Check if player switched to different weapon by ID
                                 String currentWeaponId = ReloadHandler.this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId()).getCurrentWeaponId();
                                 if (!weapon.getId().equals(currentWeaponId)) {
                                    ReloadHandler.this.plugin.debug("Reload animation canceled: weapon changed from " + weapon.getId() + " to " + currentWeaponId);
                                    this.restoreOriginal();
                                    this.cancel();
                                    return;
                                 }

                                 if (this.frameIndex < this.totalFrames) {
                                    try {
                                       AnimationFrame frame = (AnimationFrame)anim.getFrames().get(this.frameIndex);
                                       if (frame.getMaterial() != null) {
                                          currentHand.setType(frame.getMaterial());
                                       }
                                       ItemMeta currentMeta = currentHand.getItemMeta();
                                       if (currentMeta != null) {
                                          currentMeta.setCustomModelData(frame.getCustomModelData());
                                          currentHand.setItemMeta(currentMeta);
                                          player.getInventory().setItemInMainHand(currentHand);
                                       }
                                       ++this.frameIndex;
                                    } catch (Exception var2) {
                                       ReloadHandler.this.plugin.debug("Error updating reload animation: " + var2.getMessage());
                                       this.restoreOriginal();
                                       this.cancel();
                                    }
                                 } else {
                                    // Animation complete - restore original state
                                    this.restoreOriginal();
                                    this.cancel();
                                 }
                              }

                              private void restoreOriginal() {
                                 if (player.isOnline()) {
                                    ItemStack currentHand = player.getInventory().getItemInMainHand();
                                    if (currentHand != null && currentHand.hasItemMeta()) {
                                       ItemMeta currentMeta = currentHand.getItemMeta();
                                       if (currentMeta != null) {
                                          if (!currentHand.getType().equals(originalMaterial)) {
                                             currentHand.setType(originalMaterial);
                                          }
                                          currentMeta.setCustomModelData(originalCustomModelData);
                                          currentHand.setItemMeta(currentMeta);
                                          ReloadHandler.this.plugin.debug("Reload animation complete: restored material=" + originalMaterial + ", CMD=" + originalCustomModelData);
                                       }
                                    }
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

               // Store reload task reference so it can be canceled
               final int[] reloadTaskId = {0};
               
               Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                  // Check if reload was canceled (e.g., player switched slot)
                  if (!pwd.isReloading()) {
                     this.plugin.debug("Reload completion task: canceled (not reloading anymore)");
                     return;
                  }
                  
                  // Double-check weapon hasn't changed
                  String currentWeaponId = pwd.getCurrentWeaponId();
                  if (currentWeaponId == null || !currentWeaponId.equals(weapon.getId())) {
                     this.plugin.debug("Reload completion task: canceled (weapon changed from " + weapon.getId() + " to " + currentWeaponId + ")");
                     return;
                  }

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

               }, (long)weapon.getAnimationConfig().getReloadDuration());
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
