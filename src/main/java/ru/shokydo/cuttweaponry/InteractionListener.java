package ru.shokydo.cuttweaponry;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class InteractionListener implements Listener {
   private final CuttWeaponry plugin;

   public InteractionListener(CuttWeaponry plugin) {
      this.plugin = plugin;
   }

   @EventHandler
   public void onInventoryClick(InventoryClickEvent e) {
      if (e.getWhoClicked() instanceof Player) {
         Player player = (Player)e.getWhoClicked();
         GameMode gameMode = player.getGameMode();
         if (gameMode != GameMode.CREATIVE && gameMode != GameMode.SPECTATOR) {
            String openModifiersKey = this.plugin.getConfig().getString("open-modifiers-key", "RIGHT_CLICK_INVENTORY");
            boolean isLeftClick = e.getClick().name().contains("LEFT");
            boolean isRightClick = e.getClick().name().contains("RIGHT");
            
            boolean shouldOpen = false;
            if ("LEFT_CLICK_INVENTORY".equalsIgnoreCase(openModifiersKey) && isLeftClick) {
               shouldOpen = true;
            } else if ("RIGHT_CLICK_INVENTORY".equalsIgnoreCase(openModifiersKey) && isRightClick) {
               shouldOpen = true;
            }

            if (shouldOpen) {
               // Check only the item in the clicked slot, not the cursor
               ItemStack current = e.getCurrentItem();
               if (current != null && current.hasItemMeta()) {
                  NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "gun_id");
                  String gunId = (String)current.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
                  if (gunId != null) {
                     if (!this.plugin.getConfig().getBoolean("modifiers-enabled", true)) {
                        player.sendMessage("§cModifiers are disabled!");
                        e.setCancelled(true);
                        return;
                     }

                     this.plugin.debug("Opening modifier menu for gun: " + gunId + " (click=" + e.getClick() + ")");
                     
                     // Clear cursor BEFORE opening menu to prevent phantom item
                     ItemStack cursor = player.getItemOnCursor();
                     if (cursor != null && !cursor.getType().isAir()) {
                        player.setItemOnCursor(null);
                        this.plugin.debug("Cleared cursor item: " + cursor.getType());
                     }
                     
                     ModifierMenu menu = new ModifierMenu(this.plugin, player, gunId, current);
                     menu.open();
                     e.setCancelled(true);
                  }
               }
            }

         }
      }
   }

   @EventHandler
   public void onItemHold(PlayerItemHeldEvent e) {
      ItemStack newItem = e.getPlayer().getInventory().getItem(e.getNewSlot());
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(e.getPlayer().getUniqueId());
      
      // Cancel reload if player switches slot during reload
      if (pwd.isReloading()) {
         pwd.setReloading(false);
         plugin.debug("Reload canceled: player switched slot");
      }
      
      // Cancel zoom/zoom-exit if player switches slot
      if (pwd.isZooming() || pwd.isZoomExiting()) {
         plugin.debug("Zoom canceled: player switched slot");
      }
      
      String detectedWeaponId = this.detectWeaponId(newItem);
      String detectedWeaponUuid = this.plugin.getPlayerDataManager().getItemUuid(newItem);
      if (detectedWeaponId != null) {
         if (!pwd.getCurrentWeaponId().equals(detectedWeaponId) || detectedWeaponUuid != null && !detectedWeaponUuid.equals(this.plugin.getPlayerDataManager().getCurrentWeaponUuid(e.getPlayer()))) {
            // Restore original material if walking animation was active
            if (pwd.isWalking() && pwd.getOriginalMaterial() != null) {
               ItemStack hand = e.getPlayer().getInventory().getItemInMainHand();
               if (hand != null && hand.hasItemMeta()) {
                  ItemMeta meta = hand.getItemMeta();
                  if (!hand.getType().equals(pwd.getOriginalMaterial())) {
                     hand.setType(pwd.getOriginalMaterial());
                  }
                  meta.setCustomModelData(pwd.getOriginalCMD());
                  hand.setItemMeta(meta);
                  e.getPlayer().getInventory().setItemInMainHand(hand);
                  this.plugin.debug("InteractionListener: Restored original material on weapon swap: " + pwd.getOriginalMaterial() + ", CMD=" + pwd.getOriginalCMD());
               }
               pwd.clearWalkOriginalState();
            }

            pwd.setCurrentWeaponId(detectedWeaponId);
            if ("dual_pistol".equals(detectedWeaponId)) {
               this.handleDualPistol(e.getPlayer(), newItem);
            } else {
               Weapon weapon = this.plugin.getWeaponManager().getWeapon(detectedWeaponId);
               if (weapon != null && weapon.hasOffHand()) {
                  this.handleOffHandWeapon(e.getPlayer(), weapon, newItem);
               } else {
                  this.clearOffHand(e.getPlayer());
               }
            }

            if (detectedWeaponUuid != null) {
               this.plugin.getPlayerDataManager().updateWeaponAmmo(e.getPlayer(), newItem);
               pwd.setCurrentAmmo(this.plugin.getPlayerDataManager().getAmmoForWeapon(detectedWeaponUuid));
            } else {
               Weapon weapon = this.plugin.getWeaponManager().getWeapon(detectedWeaponId);
               if (weapon != null) {
                  int maxAmmo = this.plugin.getModifierManager().getMaxAmmoWithModifiers(e.getPlayer(), weapon);
                  pwd.setCurrentAmmo(maxAmmo);
                  this.plugin.debug("InteractionListener: Set max-ammo=" + maxAmmo + " for weapon " + detectedWeaponId);
               }
            }

            pwd.setReloading(false);
            if (pwd.isZoomed()) {
               (new ZoomHandler(this.plugin)).forceCloseZoom(e.getPlayer());
            }

            // Play equip animation (delayed by 1 tick to ensure item is in hand)
            Weapon weapon = this.plugin.getWeaponManager().getWeapon(detectedWeaponId);
            if (weapon != null) {
               Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                  this.plugin.getEquipAnimationHandler().playEquip(e.getPlayer(), weapon);
               }, 1L);
            }
         }
      } else if (!pwd.getCurrentWeaponId().isEmpty()) {
         pwd.setCurrentWeaponId("");
         pwd.setCurrentAmmo(0);
         pwd.setReloading(false);
         if (pwd.isZoomed()) {
            (new ZoomHandler(this.plugin)).forceCloseZoom(e.getPlayer());
         }
         this.clearOffHand(e.getPlayer());
      }

   }

   private void handleDualPistol(Player player, ItemStack mainHandPistol) {
      if (mainHandPistol != null && mainHandPistol.hasItemMeta()) {
         ItemStack offHand = player.getInventory().getItemInOffHand();
         String offHandWeaponId = this.detectWeaponId(offHand);
         if (!"dual_pistol".equals(offHandWeaponId)) {
            Weapon weapon = this.plugin.getWeaponManager().getWeapon("dual_pistol");
            if (weapon != null && weapon.hasOffHand()) {
               ItemStack offHandPistol = weapon.toItemStack(true, true);
               player.getInventory().setItemInOffHand(offHandPistol);
               this.plugin.debug("Dual Pistol: Added second pistol to off-hand");
            }

         }
      }
   }

   private void handleOffHandWeapon(Player player, Weapon weapon, ItemStack mainHandItem) {
      if (mainHandItem != null && mainHandItem.hasItemMeta()) {
         ItemStack offHand = player.getInventory().getItemInOffHand();
         String offHandWeaponId = this.detectWeaponId(offHand);
         if (!weapon.getId().equals(offHandWeaponId)) {
            if (weapon.hasOffHand()) {
               ItemStack offHandItem = weapon.toItemStack(true, true);
               player.getInventory().setItemInOffHand(offHandItem);
               this.plugin.debug("Off-hand: Added " + weapon.getId() + " to off-hand");
            }
         }
      }
   }

   private void clearOffHand(Player player) {
      ItemStack offHand = player.getInventory().getItemInOffHand();
      String offHandWeaponId = this.detectWeaponId(offHand);
      if (offHandWeaponId != null) {
         player.getInventory().setItemInOffHand((ItemStack)null);
         this.plugin.debug("Off-hand: Cleared off-hand (switched to non-off-hand weapon or empty slot)");
      }

   }

   private String detectWeaponId(ItemStack item) {
      if (item != null && item.hasItemMeta()) {
         ItemMeta meta = item.getItemMeta();
         if (meta == null) {
            return null;
         } else {
            NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "gun_id");
            return meta.getPersistentDataContainer().has(key, PersistentDataType.STRING) ? (String)meta.getPersistentDataContainer().get(key, PersistentDataType.STRING) : null;
         }
      } else {
         return null;
      }
   }
}
