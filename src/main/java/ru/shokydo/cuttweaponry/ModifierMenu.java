package ru.shokydo.cuttweaponry;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public class ModifierMenu implements InventoryHolder {
   private final CuttWeaponry plugin;
   private final Player player;
   private final String gunId;
   private final ItemStack weaponItem;
   private Inventory inventory;
   private Map<Integer, SlotConfig> slotConfigs;

   public ModifierMenu(CuttWeaponry plugin, Player player, String gunId, ItemStack weaponItem) {
      this.plugin = plugin;
      this.player = player;
      this.gunId = gunId;
      this.weaponItem = weaponItem != null ? weaponItem.clone() : null;
      this.slotConfigs = new HashMap();
   }

   public ModifierMenu(CuttWeaponry plugin, Player player, String gunId) {
      this(plugin, player, gunId, player.getInventory().getItemInMainHand());
   }

   public void open() {
      ModifierMenuConfig menuConfig = this.loadMenuConfig();
      String title = this.parsePlaceholders(menuConfig.getName(), this.gunId);
      this.inventory = Bukkit.createInventory(this, menuConfig.getSize(), title);
      this.fillSlots(menuConfig);

      Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         this.player.openInventory(this.inventory);
      }, 1L);
   }

   private ModifierMenuConfig loadMenuConfig() {
      File menusFolder = new File(this.plugin.getDataFolder(), "modifiers/menus");
      if (!menusFolder.exists()) {
         menusFolder.mkdirs();
         this.plugin.debug("Created modifiers/menus folder");
      }

      File menuFile = new File(menusFolder, this.gunId + ".yml");
      if (!menuFile.exists()) {
         this.plugin.debug("Menu file not found: " + menuFile.getAbsolutePath());
         return this.createDefaultMenuConfig();
      } else {
         FileConfiguration menuConfig = YamlConfiguration.loadConfiguration(menuFile);
         // Try to get "menu" section first (old format), otherwise use root section (new format)
         ConfigurationSection section = menuConfig.getConfigurationSection("menu");
         if (section == null) {
            this.plugin.debug("menu section not found, using root section (new format)");
            section = menuConfig;
         }
         if (section == null) {
            this.plugin.debug("No configuration found in " + menuFile.getName());
            return this.createDefaultMenuConfig();
         } else {
            return new ModifierMenuConfig(section);
         }
      }
   }

   private ModifierMenuConfig createDefaultMenuConfig() {
      this.plugin.debug("Using default menu configuration");
      return new ModifierMenuConfig((ConfigurationSection)null);
   }

   private String parsePlaceholders(String text, String gunId) {
      if (text == null) {
         return "";
      } else {
         Weapon weapon = this.plugin.getWeaponManager().getWeapon(gunId);
         String weaponName = weapon != null ? weapon.getName() : gunId;
         int modifierCount = 0;
         ModifierManager.GunModifierConfig gunConfig = this.plugin.getModifierManager().getGunModifierConfig(gunId);
         if (gunConfig != null) {
            Iterator var7 = gunConfig.getModifiers().values().iterator();

            while(var7.hasNext()) {
               String modifierId = (String)var7.next();
               if (modifierId != null && !modifierId.isEmpty()) {
                  ++modifierCount;
               }
            }
         }

         String result = text.replace("%cwp_current_name%", weaponName).replace("%cwp_modifier_count%", String.valueOf(modifierCount));
         result = this.parseColors(result);
         result = this.parseTextShift(result);
         return result;
      }
   }

   private String parseColors(String text) {
      text = text.replace('&', '§');
      Pattern hexPattern = Pattern.compile("<#([A-Fa-f0-9]{6})>|&#([A-Fa-f0-9]{6})>");
      Matcher hexMatcher = hexPattern.matcher(text);
      StringBuffer sb = new StringBuffer();

      while(hexMatcher.find()) {
         String hex = hexMatcher.group(1) != null ? hexMatcher.group(1) : hexMatcher.group(2);
         String minecraftHex = "§x";
         char[] var7 = hex.toCharArray();
         int var8 = var7.length;

         for(int var9 = 0; var9 < var8; ++var9) {
            char c = var7[var9];
            minecraftHex = minecraftHex + "§" + c;
         }

         hexMatcher.appendReplacement(sb, minecraftHex);
      }

      hexMatcher.appendTail(sb);
      return sb.toString();
   }

   private String parseTextShift(String text) {
      Pattern shiftPattern = Pattern.compile("<shift:(-?\\d+)>");
      Matcher matcher = shiftPattern.matcher(text);
      StringBuffer sb = new StringBuffer();

      while(matcher.find()) {
         int shift = Integer.parseInt(matcher.group(1));
         if (shift > 0) {
            String spaces = " ".repeat(shift);
            matcher.appendReplacement(sb, spaces);
         } else if (shift < 0) {
            matcher.appendReplacement(sb, "");
         } else {
            matcher.appendReplacement(sb, "");
         }
      }

      matcher.appendTail(sb);
      return sb.toString();
   }

   private void fillSlots(ModifierMenuConfig menuConfig) {
      Map<String, String> installedModifiers = this.getInstalledModifiers();
      this.plugin.debug("Filling slots for gun: " + this.gunId);
      this.plugin.debug("Installed modifiers: " + String.valueOf(installedModifiers));
      Iterator var3 = menuConfig.getSlots().entrySet().iterator();

      while(var3.hasNext()) {
         Map.Entry<Integer, SlotConfig> entry = (Map.Entry)var3.next();
         int slot = (Integer)entry.getKey();
         SlotConfig slotConfig = (SlotConfig)entry.getValue();
         ItemStack item;
         if ("modifier".equals(slotConfig.getType())) {
            String modifierClass = slotConfig.getModifierClass();
            String modifierId = (String)installedModifiers.get(modifierClass);
            this.plugin.debug("Slot " + slot + " (" + modifierClass + "): modifierId=" + modifierId);
            if (modifierId != null && !modifierId.isEmpty()) {
               Modifier modifier = this.plugin.getModifierManager().getModifier(modifierId);
               if (modifier != null) {
                  this.plugin.debug("Loaded modifier: " + modifier.getName());
                  item = modifier.toItemStack();
               } else {
                  this.plugin.debug("Modifier not found, using placeholder");
                  item = this.createItem(slotConfig);
               }
            } else {
               this.plugin.debug("Slot is empty, using placeholder");
               item = this.createItem(slotConfig);
            }
         } else {
            item = this.createItem(slotConfig);
         }

         this.inventory.setItem(slot, item);
         this.slotConfigs.put(slot, slotConfig);
      }

   }

   private Map<String, String> getInstalledModifiers() {
      Map<String, String> modifiers = new HashMap();
      if (this.weaponItem != null && this.weaponItem.hasItemMeta()) {
         ItemMeta meta = this.weaponItem.getItemMeta();
         Iterator var3 = Arrays.asList("scope", "barrel", "magazine", "muzzle", "stock", "battery", "cooling").iterator();

         while(var3.hasNext()) {
            String slot = (String)var3.next();
            NamespacedKey key = new NamespacedKey(this.plugin, "modifier_" + slot);
            String modifierId = (String)meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
            if (modifierId != null && !modifierId.isEmpty()) {
               modifiers.put(slot, modifierId);
            }
         }

         return modifiers;
      } else {
         this.plugin.debug("getInstalledModifiers: no weapon item");
         return modifiers;
      }
   }

   public void setInstalledModifier(String slot, String modifierId) {
      if (this.weaponItem != null && this.weaponItem.hasItemMeta()) {
         this.plugin.debug("setInstalledModifier: slot=" + slot + ", modifierId=" + modifierId);
         ItemMeta meta = this.weaponItem.getItemMeta();
         NamespacedKey key = new NamespacedKey(this.plugin, "modifier_" + slot);
         if (modifierId != null && !modifierId.isEmpty()) {
            meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, modifierId);
            CuttWeaponry var10000 = this.plugin;
            String var10001 = String.valueOf(key);
            var10000.debug("setInstalledModifier: set " + var10001 + " = " + modifierId);
         } else {
            meta.getPersistentDataContainer().remove(key);
            this.plugin.debug("setInstalledModifier: removed " + String.valueOf(key));
         }

         this.weaponItem.setItemMeta(meta);
         this.updatePlayerWeapon(this.player);
         String checkValue = (String)this.weaponItem.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
         this.plugin.debug("setInstalledModifier: check value = " + checkValue);
      } else {
         this.plugin.debug("setInstalledModifier: no weapon item");
      }
   }

   void updatePlayerWeapon(Player player) {
      if (this.weaponItem != null) {
         ItemStack mainHand = player.getInventory().getItemInMainHand();
         String offHandGunId;
         if (mainHand != null && mainHand.hasItemMeta()) {
            NamespacedKey key = new NamespacedKey(this.plugin, "gun_id");
            String mainHandGunId = (String)mainHand.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
            offHandGunId = (String)this.weaponItem.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
            if (mainHandGunId != null && mainHandGunId.equals(offHandGunId)) {
               player.getInventory().setItemInMainHand(this.weaponItem.clone());
               this.plugin.debug("updatePlayerWeapon: updated main hand");
               return;
            }
         }

         ItemStack offHand = player.getInventory().getItemInOffHand();
         if (offHand != null && offHand.hasItemMeta()) {
            NamespacedKey key = new NamespacedKey(this.plugin, "gun_id");
            offHandGunId = (String)offHand.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
            String menuGunId = (String)this.weaponItem.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
            if (offHandGunId != null && offHandGunId.equals(menuGunId)) {
               player.getInventory().setItemInOffHand(this.weaponItem.clone());
               this.plugin.debug("updatePlayerWeapon: updated off hand");
               return;
            }
         }

         for(int i = 0; i < player.getInventory().getSize(); ++i) {
            ItemStack item = player.getInventory().getItem(i);
            if (item != null && item.hasItemMeta()) {
               NamespacedKey key = new NamespacedKey(this.plugin, "gun_id");
               String itemGunId = (String)item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
               String menuGunId = (String)this.weaponItem.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
               if (itemGunId != null && itemGunId.equals(menuGunId)) {
                  player.getInventory().setItem(i, this.weaponItem.clone());
                  this.plugin.debug("updatePlayerWeapon: updated inventory slot " + i);
                  return;
               }
            }
         }

         this.plugin.debug("updatePlayerWeapon: weapon not found in inventory");
      }
   }
   
   /**
    * Updates the menu's weaponItem from the player's main hand item.
    * This preserves visual presets applied to the player's item.
    */
   void updateWeaponItemFromPlayer(Player player) {
      ItemStack mainHand = player.getInventory().getItemInMainHand();
      if (mainHand != null && mainHand.hasItemMeta() && this.weaponItem != null) {
         NamespacedKey key = new NamespacedKey(this.plugin, "gun_id");
         String mainHandGunId = (String)mainHand.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
         String menuGunId = (String)this.weaponItem.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
         if (mainHandGunId != null && mainHandGunId.equals(menuGunId)) {
            // Copy visual state (material, CMD, display name, lore) from player's item
            // while keeping modifier NBT data in sync
            ItemMeta mainMeta = mainHand.getItemMeta();
            ItemMeta weaponMeta = this.weaponItem.getItemMeta();
            
            // Copy visual properties
            weaponMeta.setDisplayName(mainMeta.getDisplayName());
            weaponMeta.setLore(mainMeta.getLore());
            weaponMeta.setCustomModelData(mainMeta.hasCustomModelData() ? mainMeta.getCustomModelData() : 0);
            
            // Copy modifier NBT data from player's item
            for (NamespacedKey k : mainMeta.getPersistentDataContainer().getKeys()) {
               if (k.getKey().startsWith("modifier_")) {
                  String value = mainMeta.getPersistentDataContainer().get(k, PersistentDataType.STRING);
                  weaponMeta.getPersistentDataContainer().set(k, PersistentDataType.STRING, value);
               }
            }
            
            // Copy visual_preset NBT
            NamespacedKey presetKey = new NamespacedKey(this.plugin, "visual_preset");
            if (mainMeta.getPersistentDataContainer().has(presetKey, PersistentDataType.STRING)) {
               String presetId = mainMeta.getPersistentDataContainer().get(presetKey, PersistentDataType.STRING);
               weaponMeta.getPersistentDataContainer().set(presetKey, PersistentDataType.STRING, presetId);
               this.plugin.debug("updateWeaponItemFromPlayer: copied visual_preset=" + presetId);
            }
            
            // Copy material
            this.weaponItem.setType(mainHand.getType());
            this.weaponItem.setItemMeta(weaponMeta);
            
            this.plugin.debug("updateWeaponItemFromPlayer: updated weaponItem from player's hand");
         }
      }
   }

   private ItemStack createItem(SlotConfig slotConfig) {
      Material material = slotConfig.getMaterial();
      if (material == null) {
         material = Material.GRAY_STAINED_GLASS_PANE;
      }

      ItemStack item = new ItemStack(material);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         if (slotConfig.getName() != null && !slotConfig.getName().isEmpty()) {
            meta.setDisplayName(this.parsePlaceholders(slotConfig.getName(), this.gunId));
         }

         if (slotConfig.getLore() != null && !slotConfig.getLore().isEmpty()) {
            List<String> lore = new ArrayList();
            Iterator var6 = slotConfig.getLore().iterator();

            while(var6.hasNext()) {
               String line = (String)var6.next();
               lore.add(this.parsePlaceholders(line, this.gunId));
            }

            meta.setLore(lore);
         }

         if (slotConfig.getCustomModelData() > 0) {
            meta.setCustomModelData(slotConfig.getCustomModelData());
         }

         NamespacedKey typeKey = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "modifier_slot_type");
         meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, slotConfig.getType());
         if (slotConfig.getModifierClass() != null && !slotConfig.getModifierClass().isEmpty()) {
            NamespacedKey classKey = new NamespacedKey(JavaPlugin.getPlugin(CuttWeaponry.class), "modifier_class");
            meta.getPersistentDataContainer().set(classKey, PersistentDataType.STRING, slotConfig.getModifierClass());
         }

         item.setItemMeta(meta);
      }

      return item;
   }

   public Inventory getInventory() {
      return this.inventory;
   }

   public Player getPlayer() {
      return this.player;
   }

   public String getGunId() {
      return this.gunId;
   }

   public Map<Integer, SlotConfig> getSlotConfigs() {
      return this.slotConfigs;
   }

   public static class ModifierMenuConfig {
      private final String name;
      private final int size;
      private final boolean clearInventory;
      private final Map<Integer, SlotConfig> slots;

      public ModifierMenuConfig(ConfigurationSection section) {
         if (section == null) {
            this.name = "&8Modifications";
            this.size = 27;
            this.clearInventory = true;
            this.slots = new HashMap();
         } else {
            this.name = section.getString("title", section.getString("name", "&8Modifications"));
            this.size = section.getInt("size", 27);
            this.clearInventory = section.getBoolean("clear-inventory", true);
            this.slots = new HashMap();
            ConfigurationSection slotsSection = section.getConfigurationSection("slots");
            if (slotsSection != null) {
               Iterator var3 = slotsSection.getKeys(false).iterator();

               while(var3.hasNext()) {
                  String key = (String)var3.next();
                  ConfigurationSection slotSection = slotsSection.getConfigurationSection(key);
                  if (slotSection != null) {
                     int slotNumber = slotSection.getInt("slot", -1);
                     if (slotNumber >= 0 && slotNumber < 54) {
                        SlotConfig slotConfig = new SlotConfig(slotSection.getString("type", "filler"), slotSection.getString("modifier-class", ""), slotSection.getString("name", ""), slotSection.getStringList("lore"), Material.getMaterial(slotSection.getString("material", "GRAY_STAINED_GLASS_PANE").toUpperCase()), slotSection.getInt("custom_model_data", 0));
                        this.slots.put(slotNumber, slotConfig);
                     }
                  }
               }
            }

         }
      }

      public String getName() {
         return this.name;
      }

      public int getSize() {
         return this.size;
      }

      public boolean isClearInventory() {
         return this.clearInventory;
      }

      public Map<Integer, SlotConfig> getSlots() {
         return this.slots;
      }
   }

   public static class SlotConfig {
      private final String type;
      private final String modifierClass;
      private final String name;
      private final List<String> lore;
      private final Material material;
      private final int customModelData;

      public SlotConfig(String type, String modifierClass, String name, List<String> lore, Material material, int customModelData) {
         this.type = type;
         this.modifierClass = modifierClass;
         this.name = name;
         this.lore = lore;
         this.material = material;
         this.customModelData = customModelData;
      }

      public String getType() {
         return this.type;
      }

      public String getModifierClass() {
         return this.modifierClass;
      }

      public String getName() {
         return this.name;
      }

      public List<String> getLore() {
         return this.lore;
      }

      public Material getMaterial() {
         return this.material;
      }

      public int getCustomModelData() {
         return this.customModelData;
      }
   }
}
