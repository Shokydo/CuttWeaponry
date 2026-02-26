package ru.shokydo.cuttweaponry;

import java.util.Iterator;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public class WeaponUpdateHandler implements Listener {
   private final CuttWeaponry plugin;

   public WeaponUpdateHandler(CuttWeaponry plugin) {
      this.plugin = plugin;
   }

   @EventHandler
   public void onItemHeld(PlayerItemHeldEvent e) {
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         this.updateWeaponForPlayer(e.getPlayer());
      }, 1L);
   }

   @EventHandler
   public void onInventoryClick(InventoryClickEvent e) {
      if (e.getWhoClicked() instanceof Player) {
         Player player = (Player)e.getWhoClicked();
         if (e.getSlot() >= 0 && e.getSlot() <= 8) {
            this.updateWeaponForPlayer(player);
         }
      }

   }

   @EventHandler
   public void onInventoryDrag(InventoryDragEvent e) {
      if (e.getWhoClicked() instanceof Player) {
         Player player = (Player)e.getWhoClicked();
         Iterator var3 = e.getRawSlots().iterator();

         while(var3.hasNext()) {
            int slot = (Integer)var3.next();
            if (slot >= 0 && slot <= 8) {
               this.updateWeaponForPlayer(player);
               break;
            }
         }
      }

   }

   @EventHandler
   public void onSwapHandItems(PlayerSwapHandItemsEvent e) {
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         this.updateWeaponForPlayer(e.getPlayer());
      }, 1L);
   }

   @EventHandler
   public void onInventoryClose(InventoryCloseEvent e) {
      if (e.getPlayer() instanceof Player) {
         Player player = (Player)e.getPlayer();
         this.updateWeaponForPlayer(player);
      }

   }

   private void updateWeaponForPlayer(Player player) {
      this.plugin.debug("=== updateWeaponForPlayer: " + player.getName() + " ===");
      PlayerWeaponData pwd = this.plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
      ItemStack mainHand = player.getInventory().getItemInMainHand();
      String newWeaponId = this.detectWeaponId(mainHand);
      String newWeaponUuid = this.plugin.getPlayerDataManager().getItemUuid(mainHand);
      if (!newWeaponId.equals(pwd.getCurrentWeaponId()) || newWeaponUuid != null && !newWeaponUuid.equals(this.plugin.getPlayerDataManager().getCurrentWeaponUuid(player))) {
         CuttWeaponry var10000 = this.plugin;
         String var10001 = pwd.getCurrentWeaponId();
         var10000.debug("Weapon changed from " + var10001 + " to " + newWeaponId);
         pwd.setCurrentWeaponId(newWeaponId);
         if (!newWeaponId.isEmpty() && newWeaponUuid != null) {
            Weapon weapon = this.plugin.getWeaponManager().getWeapon(newWeaponId);
            if (weapon != null) {
               this.plugin.getPlayerDataManager().updateWeaponAmmo(player, mainHand);
               pwd.setCurrentAmmo(this.plugin.getPlayerDataManager().getAmmoForWeapon(newWeaponUuid));
               var10000 = this.plugin;
               int var7 = pwd.getCurrentAmmo();
               var10000.debug("Loaded ammo: " + var7 + " for weapon UUID " + newWeaponUuid);
               pwd.setReloading(false);
               if (pwd.isZoomed()) {
                  (new ZoomHandler(this.plugin)).forceCloseZoom(player);
               }

               pwd.setChargeLevel(0);
               pwd.setCharging(false);
               if (pwd.getChargeTask() != null) {
                  pwd.getChargeTask().cancel();
                  pwd.setChargeTask((BukkitTask)null);
               }

               this.plugin.getCrossbowAnimationHandler().startCrossbowPose(player);
               
               // Apply visual preset from NBT
               this.applyVisualPresetFromNBT(player, mainHand, newWeaponId);
            }
         } else {
            this.plugin.debug("No weapon in hand");
            pwd.setCurrentAmmo(0);
            pwd.setReloading(false);
            if (pwd.isZoomed()) {
               (new ZoomHandler(this.plugin)).forceCloseZoom(player);
            }

            this.plugin.getCrossbowAnimationHandler().stopCrossbowPose(player);
         }
      }

   }
   
   private void applyVisualPresetFromNBT(Player player, ItemStack item, String gunId) {
      if (item != null && item.hasItemMeta()) {
         ItemMeta meta = item.getItemMeta();
         NamespacedKey presetKey = new NamespacedKey(this.plugin, "visual_preset");
         if (meta.getPersistentDataContainer().has(presetKey, PersistentDataType.STRING)) {
            String presetId = meta.getPersistentDataContainer().get(presetKey, PersistentDataType.STRING);
            this.plugin.debug("Found saved visual preset: " + presetId);
            
            // Get the preset config
            ModifierManager.GunModifierConfig preset = this.plugin.getModifierManager().getGunModifierConfigs().get(gunId + "_" + presetId);
            if (preset != null) {
               // Apply preset appearance
               if (preset.getMaterial() != null && !preset.getMaterial().isEmpty()) {
                  Material material = Material.getMaterial(preset.getMaterial().toUpperCase());
                  if (material != null) {
                     item.setType(material);
                  }
               }
               if (preset.getCustomModelData() > 0) {
                  meta.setCustomModelData(preset.getCustomModelData());
                  item.setItemMeta(meta);
               }
               this.plugin.debug("Applied saved visual preset: " + presetId);
            }
         }
      }
   }

   private String detectWeaponId(ItemStack item) {
      if (item != null && item.hasItemMeta()) {
         ItemMeta meta = item.getItemMeta();
         if (meta == null) {
            return "";
         } else {
            NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "gun_id");
            if (meta.getPersistentDataContainer().has(key, PersistentDataType.STRING)) {
               String gid = (String)meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
               return gid != null ? gid : "";
            } else {
               return "";
            }
         }
      } else {
         return "";
      }
   }
}
