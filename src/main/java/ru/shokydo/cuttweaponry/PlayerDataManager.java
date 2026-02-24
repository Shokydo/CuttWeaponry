package ru.shokydo.cuttweaponry;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class PlayerDataManager {
   private final CuttWeaponry plugin;
   private final Map<String, Integer> weaponAmmoMap = new HashMap();
   private final Map<UUID, String> playerCurrentWeaponUuid = new HashMap();
   private final Map<UUID, Map<String, String>> playerSelectedAmmoTypes = new HashMap();

   public PlayerDataManager(CuttWeaponry plugin) {
      this.plugin = plugin;
   }

   public PlayerWeaponData getPlayerData(UUID uuid) {
      return (PlayerWeaponData)this.plugin.playerData.computeIfAbsent(uuid, (k) -> {
         return new PlayerWeaponData(uuid);
      });
   }

   public void saveAll() {
   }

   public String getItemUuid(ItemStack item) {
      if (item != null && item.hasItemMeta()) {
         NamespacedKey uuidKey = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "gun_uuid");
         String uuid = (String)item.getItemMeta().getPersistentDataContainer().get(uuidKey, PersistentDataType.STRING);
         return uuid;
      } else {
         return null;
      }
   }

   public String getItemWeaponId(ItemStack item) {
      if (item != null && item.hasItemMeta()) {
         NamespacedKey key = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "gun_id");
         String id = (String)item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
         this.plugin.debug("getItemWeaponId - ID: " + id);
         return id;
      } else {
         this.plugin.debug("getItemWeaponId - No item or no meta");
         return null;
      }
   }

   public void setAmmoForWeapon(String weaponUuid, int ammo) {
      if (weaponUuid != null) {
         this.weaponAmmoMap.put(weaponUuid, ammo);
         this.plugin.debug("Set ammo " + ammo + " for weapon UUID " + weaponUuid);
      }

   }

   public int getAmmoForWeapon(String weaponUuid) {
      return weaponUuid == null ? 0 : (Integer)this.weaponAmmoMap.getOrDefault(weaponUuid, 0);
   }

   public void addAmmoToWeapon(String weaponUuid, int amount) {
      if (weaponUuid != null) {
         int current = this.getAmmoForWeapon(weaponUuid);
         this.setAmmoForWeapon(weaponUuid, current + amount);
      }
   }

   public void removeAmmoFromWeapon(String weaponUuid, int amount) {
      if (weaponUuid != null) {
         int current = this.getAmmoForWeapon(weaponUuid);
         this.setAmmoForWeapon(weaponUuid, Math.max(0, current - amount));
      }
   }

   public void setCurrentWeaponUuid(Player player, String weaponUuid) {
      if (weaponUuid != null && !weaponUuid.isEmpty()) {
         this.playerCurrentWeaponUuid.put(player.getUniqueId(), weaponUuid);
         this.plugin.debug("Set current weapon UUID " + weaponUuid + " for player " + player.getName());
      } else {
         this.playerCurrentWeaponUuid.remove(player.getUniqueId());
         this.plugin.debug("Cleared current weapon UUID for player " + player.getName());
      }

   }

   public String getCurrentWeaponUuid(Player player) {
      String uuid = (String)this.playerCurrentWeaponUuid.get(player.getUniqueId());
      return uuid;
   }

   public void updateWeaponAmmo(Player player, ItemStack weaponItem) {
      String weaponUuid = this.getItemUuid(weaponItem);
      String weaponId = this.getItemWeaponId(weaponItem);
      this.plugin.debug("updateWeaponAmmo - Player: " + player.getName());
      this.plugin.debug("updateWeaponAmmo - Item UUID: " + weaponUuid);
      this.plugin.debug("updateWeaponAmmo - Item ID: " + weaponId);
      if (weaponUuid != null && weaponId != null) {
         Weapon weapon = this.plugin.getWeaponManager().getWeapon(weaponId);
         if (weapon == null) {
            this.plugin.debug("Weapon not found: " + weaponId);
         } else {
            if (!this.weaponAmmoMap.containsKey(weaponUuid)) {
               int maxAmmo = this.plugin.getModifierManager().getMaxAmmoWithModifiers(player, weapon);
               int initialAmmo = player.getGameMode() == GameMode.CREATIVE ? maxAmmo : 0;
               this.setAmmoForWeapon(weaponUuid, initialAmmo);
               this.plugin.debug("Initialized ammo for new weapon UUID " + weaponUuid + ": " + initialAmmo + " (max=" + maxAmmo + ")");
            } else {
               this.plugin.debug("Existing weapon UUID " + weaponUuid + " has ammo: " + String.valueOf(this.weaponAmmoMap.get(weaponUuid)));
            }

            this.setCurrentWeaponUuid(player, weaponUuid);
            CuttWeaponry var10000 = this.plugin;
            String var10001 = player.getName();
            var10000.debug("Updated weapon ammo for " + var10001 + ": UUID=" + weaponUuid + ", Ammo=" + this.getAmmoForWeapon(weaponUuid));
         }
      } else {
         this.plugin.debug("No weapon UUID or ID found in item");
      }
   }

   public void clearPlayerData(Player player) {
      this.playerCurrentWeaponUuid.remove(player.getUniqueId());
   }

   public boolean hasAmmo(Player player) {
      String weaponUuid = this.getCurrentWeaponUuid(player);
      if (weaponUuid == null) {
         return false;
      } else {
         int ammo = this.getAmmoForWeapon(weaponUuid);
         return ammo > 0;
      }
   }

   public int getCurrentAmmo(Player player) {
      String weaponUuid = this.getCurrentWeaponUuid(player);
      return weaponUuid == null ? 0 : this.getAmmoForWeapon(weaponUuid);
   }

   public void setCurrentAmmo(Player player, int ammo) {
      String weaponUuid = this.getCurrentWeaponUuid(player);
      this.plugin.debug("setCurrentAmmo: player=" + player.getName() + ", ammo=" + ammo + ", weaponUuid=" + weaponUuid);
      if (weaponUuid != null) {
         int oldAmmo = this.getAmmoForWeapon(weaponUuid);
         this.setAmmoForWeapon(weaponUuid, ammo);
         this.plugin.debug("setCurrentAmmo: ammo changed for " + player.getName() + " (UUID: " + weaponUuid + "): " + oldAmmo + " -> " + ammo);
         if (oldAmmo != ammo) {
            this.plugin.debug("Ammo changed for " + player.getName() + " (UUID: " + weaponUuid + "): " + oldAmmo + " -> " + ammo);
         }
      } else {
         this.plugin.debug("setCurrentAmmo: weaponUuid is NULL for " + player.getName());
      }

   }

   public int getTotalAmmoCount(Player player, Weapon weapon) {
      int total = 0;
      ItemStack[] var4 = player.getInventory().getContents();
      int var5 = var4.length;

      for(int var6 = 0; var6 < var5; ++var6) {
         ItemStack item = var4[var6];
         if (item != null && this.isAmmoItemForWeapon(item, weapon)) {
            total += item.getAmount();
         }
      }

      return total;
   }
   
   public int getTotalAmmoCountForSelectedType(Player player, Weapon weapon) {
      // Get selected ammo type for this weapon instance
      ItemStack weaponItem = player.getInventory().getItemInMainHand();
      String weaponUuid = null;
      if (weaponItem != null && weaponItem.hasItemMeta()) {
         NamespacedKey uuidKey = new NamespacedKey(this.plugin, "gun_uuid");
         weaponUuid = weaponItem.getItemMeta().getPersistentDataContainer().get(uuidKey, PersistentDataType.STRING);
      }
      
      String selectedAmmoType = weaponUuid != null ? 
         this.getSelectedAmmoTypeForWeapon(player, weaponUuid) :
         this.getSelectedAmmoType(player, weapon.getId());
      
      // If no selected type, use default
      if (selectedAmmoType == null) {
         selectedAmmoType = weapon.getAmmoConfig().getDefaultType();
      }
      
      // Get the AmmoType to match material and customModelData
      AmmoType selectedAmmo = this.plugin.getWeaponManager().getAmmoType(selectedAmmoType);
      if (selectedAmmo == null) {
         // Fallback to total count if ammo type not found
         return this.getTotalAmmoCount(player, weapon);
      }
      
      // Count only ammo of the selected type
      int total = 0;
      ItemStack[] contents = player.getInventory().getContents();
      for(ItemStack item : contents) {
         if (item != null && this.isAmmoItemOfType(item, selectedAmmo)) {
            total += item.getAmount();
         }
      }
      
      return total;
   }

   public String getCurrentAmmoName(Player player, Weapon weapon) {
      // First check if player has selected a specific ammo type for this weapon
      String selectedAmmoId = getSelectedAmmoType(player, weapon.getId());
      if (selectedAmmoId != null && !selectedAmmoId.isEmpty()) {
         AmmoType selectedAmmo = this.plugin.getWeaponManager().getAmmoType(selectedAmmoId);
         if (selectedAmmo != null) {
            return selectedAmmo.getName();
         }
      }
      
      // Fallback: find any compatible ammo type in inventory
      Iterator var3 = weapon.getAmmoConfig().getAmmoTypes().iterator();

      while(true) {
         AmmoType ammo;
         do {
            if (!var3.hasNext()) {
               return "";
            }

            String ammoTypeId = (String)var3.next();
            ammo = this.plugin.getWeaponManager().getAmmoType(ammoTypeId);
         } while(ammo == null);

         ItemStack[] var6 = player.getInventory().getContents();
         int var7 = var6.length;

         for(int var8 = 0; var8 < var7; ++var8) {
            ItemStack item = var6[var8];
            if (item != null && this.isAmmoItem(item, ammo)) {
               return ammo.getName();
            }
         }
      }
   }

   private boolean isAmmoItem(ItemStack item, AmmoType ammo) {
      if (item != null && item.hasItemMeta()) {
         try {
            Object itemMeta = item.getItemMeta();
            if (itemMeta == null) {
               return false;
            } else {
               Class<?> metaClass = itemMeta.getClass();
               Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
               hasCustomModelData.setAccessible(true);
               if (!(Boolean)hasCustomModelData.invoke(itemMeta)) {
                  return false;
               } else {
                  Method getCustomModelData = metaClass.getMethod("getCustomModelData");
                  getCustomModelData.setAccessible(true);
                  int cmd = (Integer)getCustomModelData.invoke(itemMeta);
                  if (cmd == ammo.getCustomModelData()) {
                     if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
                        String display = ChatColor.stripColor(item.getItemMeta().getDisplayName()).trim();
                        String expected = this.stripHexTags(ammo.getName());
                        expected = ChatColor.stripColor(expected).trim();
                        return !expected.isEmpty() && display.equalsIgnoreCase(expected);
                     } else {
                        return true;
                     }
                  } else {
                     return false;
                  }
               }
            }
         } catch (Exception var10) {
            this.plugin.getLogger().warning("Error checking ammo item: " + var10.getMessage());
            return false;
         }
      } else {
         return false;
      }
   }

   public void removeAmmo(Player player, Weapon weapon, int amount) {
      // Get selected ammo type for this weapon instance
      ItemStack weaponItem = player.getInventory().getItemInMainHand();
      String weaponUuid = null;
      if (weaponItem != null && weaponItem.hasItemMeta()) {
         NamespacedKey uuidKey = new NamespacedKey(this.plugin, "gun_uuid");
         weaponUuid = weaponItem.getItemMeta().getPersistentDataContainer().get(uuidKey, PersistentDataType.STRING);
      }
      
      String selectedAmmoType = weaponUuid != null ? 
         this.getSelectedAmmoTypeForWeapon(player, weaponUuid) :
         this.getSelectedAmmoType(player, weapon.getId());
      
      // If no selected type, use default
      if (selectedAmmoType == null) {
         selectedAmmoType = weapon.getAmmoConfig().getDefaultType();
      }
      
      // Get the AmmoType to match material and customModelData
      AmmoType selectedAmmo = this.plugin.getWeaponManager().getAmmoType(selectedAmmoType);
      if (selectedAmmo == null) {
         // Fallback to old behavior if ammo type not found
         this.removeAmmoAnyType(player, weapon, amount);
         return;
      }
      
      // Remove only ammo of the selected type
      ItemStack[] contents = player.getInventory().getContents();
      for(int i = 0; i < contents.length && amount > 0; i++) {
         ItemStack item = contents[i];
         if (item != null && this.isAmmoItemOfType(item, selectedAmmo)) {
            int toRemove = Math.min(amount, item.getAmount());
            item.setAmount(item.getAmount() - toRemove);
            amount -= toRemove;
         }
      }
   }
   
   // Old method - removes any ammo type compatible with weapon
   public void removeAmmoAnyType(Player player, Weapon weapon, int amount) {
      ItemStack[] var4 = player.getInventory().getContents();
      int var5 = var4.length;

      for(int var6 = 0; var6 < var5; ++var6) {
         ItemStack item = var4[var6];
         if (amount <= 0) {
            break;
         }

         if (item != null && this.isAmmoItemForWeapon(item, weapon)) {
            int toRemove = Math.min(amount, item.getAmount());
            if (toRemove == item.getAmount()) {
               item.setAmount(0);
            } else {
               item.setAmount(item.getAmount() - toRemove);
            }

            amount -= toRemove;
         }
      }

   }
   
   private boolean isAmmoItemOfType(ItemStack item, AmmoType ammoType) {
      if (item == null || !item.hasItemMeta()) {
         return false;
      }
      if (item.getType() != ammoType.getMaterial()) {
         return false;
      }
      try {
         Object meta = item.getItemMeta();
         if (meta == null) {
            return false;
         }
         Class<?> metaClass = meta.getClass();
         Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
         hasCustomModelData.setAccessible(true);
         if (!(Boolean)hasCustomModelData.invoke(meta)) {
            return false;
         }
         Method getCustomModelData = metaClass.getMethod("getCustomModelData");
         getCustomModelData.setAccessible(true);
         Integer cmd = (Integer)getCustomModelData.invoke(meta);
         return cmd != null && cmd == ammoType.getCustomModelData();
      } catch (Exception var7) {
         return false;
      }
   }

   private boolean isAmmoItemForWeapon(ItemStack item, Weapon weapon) {
      if (item != null && item.hasItemMeta()) {
         try {
            Object itemMeta = item.getItemMeta();
            if (itemMeta == null) {
               return false;
            } else {
               Class<?> metaClass = itemMeta.getClass();
               Method hasCustomModelData = metaClass.getMethod("hasCustomModelData");
               hasCustomModelData.setAccessible(true);
               if (!(Boolean)hasCustomModelData.invoke(itemMeta)) {
                  return false;
               } else {
                  Method getCustomModelData = metaClass.getMethod("getCustomModelData");
                  getCustomModelData.setAccessible(true);
                  int cmd = (Integer)getCustomModelData.invoke(itemMeta);
                  Iterator var8 = weapon.getAmmoConfig().getAmmoTypes().iterator();

                  String display;
                  String expected;
                  do {
                     AmmoType ammo;
                     do {
                        do {
                           if (!var8.hasNext()) {
                              return false;
                           }

                           String ammoType = (String)var8.next();
                           ammo = this.plugin.getWeaponManager().getAmmoType(ammoType);
                        } while(ammo == null);
                     } while(ammo.getCustomModelData() != cmd);

                     if (!item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) {
                        return true;
                     }

                     display = ChatColor.stripColor(item.getItemMeta().getDisplayName()).trim();
                     expected = this.stripHexTags(ammo.getName());
                     expected = ChatColor.stripColor(expected).trim();
                  } while(expected.isEmpty() || !display.equalsIgnoreCase(expected));

                  return true;
               }
            }
         } catch (Exception var13) {
            this.plugin.getLogger().warning("Error checking ammo item: " + var13.getMessage());
            return false;
         }
      } else {
         return false;
      }
   }

   private String stripHexTags(String input) {
      return input == null ? "" : input.replaceAll("<#([A-Fa-f0-9]{6})>", "");
   }

   // Old methods using weaponId (deprecated but kept for compatibility)
   public void setSelectedAmmoType(Player player, String weaponId, String ammoId) {
      UUID uuid = player.getUniqueId();
      playerSelectedAmmoTypes.computeIfAbsent(uuid, k -> new HashMap()).put(weaponId, ammoId);
      plugin.debug("Set selected ammo type " + ammoId + " for weapon " + weaponId + " (player: " + player.getName() + ")");
   }

   public String getSelectedAmmoType(Player player, String weaponId) {
      UUID uuid = player.getUniqueId();
      Map<String, String> weaponAmmoMap = playerSelectedAmmoTypes.get(uuid);
      if (weaponAmmoMap == null) {
         return null;
      }
      return weaponAmmoMap.get(weaponId);
   }

   public void clearSelectedAmmoType(Player player, String weaponId) {
      UUID uuid = player.getUniqueId();
      Map<String, String> weaponAmmoMap = playerSelectedAmmoTypes.get(uuid);
      if (weaponAmmoMap != null) {
         weaponAmmoMap.remove(weaponId);
      }
   }
   
   // New methods using weaponUuid (per-instance ammo selection)
   public void setSelectedAmmoTypeForWeapon(Player player, String weaponUuid, String ammoId) {
      UUID uuid = player.getUniqueId();
      playerSelectedAmmoTypes.computeIfAbsent(uuid, k -> new HashMap()).put(weaponUuid, ammoId);
      plugin.debug("Set selected ammo type " + ammoId + " for weapon UUID " + weaponUuid + " (player: " + player.getName() + ")");
   }

   public String getSelectedAmmoTypeForWeapon(Player player, String weaponUuid) {
      UUID uuid = player.getUniqueId();
      Map<String, String> weaponAmmoMap = playerSelectedAmmoTypes.get(uuid);
      if (weaponAmmoMap == null) {
         return null;
      }
      return weaponAmmoMap.get(weaponUuid);
   }

   public void clearSelectedAmmoTypeForWeapon(Player player, String weaponUuid) {
      UUID uuid = player.getUniqueId();
      Map<String, String> weaponAmmoMap = playerSelectedAmmoTypes.get(uuid);
      if (weaponAmmoMap != null) {
         weaponAmmoMap.remove(weaponUuid);
      }
   }
}
